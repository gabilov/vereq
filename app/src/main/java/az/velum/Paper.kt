package az.velum

import android.content.*
import android.graphics.*
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.system.*
import java.io.*
import java.util.UUID
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.*

fun Context.cover(id:String)=File(filesDir,"$id.jpg")
fun Context.privatePdf(id:String)=File(filesDir,"$id.pdf")
fun Context.descriptor(b:Book)=if(b.copy) ParcelFileDescriptor.open(privatePdf(b.id),ParcelFileDescriptor.MODE_READ_ONLY)
 else contentResolver.openFileDescriptor(Uri.parse(b.uri),"r") ?: throw FileNotFoundException()

class Problem(val msg:Int):IOException()
data class Source(val uri:Uri,val name:String,val bytes:Long,val local:Boolean)

fun Context.details(uri:Uri):Source {
 if(uri.scheme!="content")throw Problem(R.string.access)
 var name="PDF"
 var bytes=-1L
 runCatching {
  contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE),null,null,null)?.use {
   if(it.moveToFirst()){
    name=it.getString(0)?.substringBeforeLast('.')?.take(200)?.ifBlank{"PDF"} ?: name
    if(!it.isNull(1))bytes=it.getLong(1)
   }
  }
 }
 return Source(uri,name,bytes,uri.authority in setOf("com.android.externalstorage.documents","com.android.providers.downloads.documents","com.android.providers.media.documents","media"))
}

fun pdf(fd:ParcelFileDescriptor):PdfRenderer {
 try {
  return PdfRenderer(fd).also{if(it.pageCount<1){it.close();throw Problem(R.string.broken)}}
 }catch(e:Exception){
  fd.close()
  throw Problem(if(e is SecurityException)R.string.locked else R.string.broken)
 }
}
fun Context.release(b:Book){
 if(!b.copy)runCatching{contentResolver.releasePersistableUriPermission(Uri.parse(b.uri),Intent.FLAG_GRANT_READ_URI_PERMISSION)}
 else privatePdf(b.id).delete()
}
fun Context.erase(b:Book){
 Library.get(this).shelf().remove(b)
 release(b)
 cover(b.id).delete()
 jacket(b.id).delete()
}
suspend fun Context.add(s:Source,offline:Boolean,old:Book?,progress:(Long)->Unit):Book {
 val dao=Library.get(this).shelf()
 val existing=dao.find(s.uri.toString())
 if(existing!=null && existing.id!=old?.id)throw Problem(R.string.duplicate)
 val id=old?.id ?: UUID.randomUUID().toString()
 val temp=File(filesDir,"$id.part")
 val thumb=File(filesDir,"$id.thumb")
 var granted=false
 var saved=false
 try {
  val direct=!offline && s.local && runCatching {
   contentResolver.takePersistableUriPermission(s.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)
   granted=true
   contentResolver.openFileDescriptor(s.uri,"r")?.use {
    Os.lseek(it.fileDescriptor,0,OsConstants.SEEK_SET)
   }!=null
  }.getOrDefault(false)
  if(!direct){
   fun checkSpace(need:Long) {
    if(filesDir.usableSpace-8*1024*1024 < need)throw Problem(R.string.space)
   }
   checkSpace(max(s.bytes,0))
   (contentResolver.openInputStream(s.uri)?:throw FileNotFoundException()).use {input->
    temp.outputStream().use {out->
     val block=ByteArray(128*1024)
     var n=0L
     while(true){
      currentCoroutineContext().ensureActive()
      val read=input.read(block)
      if(read<0)break
      if(n%(1024*1024)<block.size){checkSpace(read.toLong());progress(n)}
      out.write(block,0,read)
      n+=read
     }
    }
   }
  }
  val fd=if(direct)contentResolver.openFileDescriptor(s.uri,"r")?:throw FileNotFoundException()
   else ParcelFileDescriptor.open(temp,ParcelFileDescriptor.MODE_READ_ONLY)
  val pages=pdf(fd).use{doc->
   if(old!=null && doc.pageCount!=old.pages)throw Problem(R.string.mismatch)
   doc.openPage(0).use{p->
    val scale=min(360f/p.width,540f/p.height)
    val image=Bitmap.createBitmap(max(1,(p.width*scale).roundToInt()),max(1,(p.height*scale).roundToInt()),Bitmap.Config.ARGB_8888)
    image.eraseColor(Color.WHITE)
    p.render(image,null,null,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    thumb.outputStream().use{image.compress(Bitmap.CompressFormat.JPEG,90,it)}
    image.recycle()
   }
   doc.pageCount
  }
  currentCoroutineContext().ensureActive()
  val book=old?.copy(uri=s.uri.toString(),copy=!direct) ?: Book(id,s.uri.toString(),s.name,pages,!direct)
  if(!direct && !temp.renameTo(privatePdf(id)))throw Problem(R.string.space)
  dao.save(book)
  saved=true
  thumb.renameTo(cover(id))
  if(old!=null && (old.copy!=book.copy || !old.copy && old.uri!=book.uri))release(old)
  return book
 } finally {
  temp.delete(); thumb.delete()
  if(!saved && old?.copy!=true)privatePdf(id).delete()
  if(granted && (!saved || privatePdf(id).exists()) && old?.uri!=s.uri.toString())
   runCatching{contentResolver.releasePersistableUriPermission(s.uri,Intent.FLAG_GRANT_READ_URI_PERMISSION)}
 }
}

data class Frame(val page:Int,val w:Int,val h:Int,val spread:Boolean=false,val rtl:Boolean=false,
 val crop:Float=0f,val width:Boolean=false,val zoom:Float=1f,val x:Float=0f,val y:Float=0f,val inset:Int=0,
 val focus:Boolean=false,val trim:Boolean=false,val highlights:List<Highlight> = emptyList(),val lines:List<PenLine> = emptyList())
data class Sheet(val bitmap:Bitmap,val maxX:Float,val maxY:Float,val area:RectF,val maps:List<PageMap>)

interface Document:Closeable {
 suspend fun draw(frame:Frame):Sheet
 fun trim()
}
class Pages(context:Context,book:Book):Document {
 private val renderer=pdf(context.descriptor(book))
 // Stable physical size across a turn, including foldouts and the lone cover.
 private val aspectRange by lazy {
  val aspects=group(min(1,renderer.pageCount-1),renderer.pageCount,true).map { page ->
   renderer.openPage(page).use { it.width.toFloat()/it.height }
  }
  aspects.min()..aspects.max()
 }
 private val lock=Mutex()
 private val budget=(Runtime.getRuntime().maxMemory()/5).coerceAtMost(96L shl 20)
 private val cache=Budget<Frame,Sheet>(budget){it.bitmap.allocationByteCount}
 private val scratch=java.util.concurrent.atomic.AtomicReference<Bitmap?>()
 private val regions=Budget<Int,Region>(128){1}
 override fun trim(){cache.clear();regions.clear();scratch.getAndSet(null)?.recycle()}
 private fun detect(p:PdfRenderer.Page):Region {
  regions[p.index]?.let{return it}
  val scale=420f/max(p.width,p.height)
  val w=max(1,(p.width*scale).roundToInt());val h=max(1,(p.height*scale).roundToInt())
  val small=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  try{
   small.eraseColor(Color.WHITE)
   p.render(small,null,Matrix().apply{setScale(scale,scale)},PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
   val pixels=IntArray(w*h)
   small.getPixels(pixels,0,w,0,0,w,h)
   return contentBox(pixels,w,h).also{regions.put(p.index,it)}
  }finally{small.recycle()}
 }
 override fun close(){runBlocking{lock.withLock{trim();renderer.close()}}}
 override suspend fun draw(frame:Frame):Sheet=withContext(Dispatchers.IO){
  cache[frame] ?: lock.withLock {
   ensureActive()
   cache[frame] ?: paint(frame).also{ensureActive();cache.put(frame,it)}
  }
 }
 // Render four PDF samples per display pixel, keeping the cache and GL
 // textures at screen size. Never allocate an enlarged full-page bitmap.
 private suspend fun raster(page:PdfRenderer.Page,out:Bitmap,bounds:Rect,matrix:Matrix){
  if(bounds.isEmpty)return
  if(max(out.width,out.height)<=300){
   page.render(out,bounds,matrix,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
   return
  }
  val side=if(budget<24L*1024*1024)320 else 512
  val buffer=scratch.getAndSet(null) ?: try{
   Bitmap.createBitmap(side*2,side*2,Bitmap.Config.ARGB_8888)
  }catch(_:OutOfMemoryError){
   page.render(out,bounds,matrix,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
   return
  }
  try{
   val canvas=Canvas(out)
   val filter=Paint(Paint.FILTER_BITMAP_FLAG)
   val tile=Rect();val dest=Rect();val transform=Matrix()
   for(y in bounds.top until bounds.bottom step side)for(x in bounds.left until bounds.right step side){
    currentCoroutineContext().ensureActive()
    dest.set(x,y,min(x+side,bounds.right),min(y+side,bounds.bottom))
    tile.set(0,0,dest.width()*2,dest.height()*2)
    buffer.eraseColor(Color.WHITE)
    transform.set(matrix)
    transform.postTranslate(-x.toFloat(),-y.toFloat())
    transform.postScale(2f,2f)
    page.render(buffer,tile,transform,PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
    canvas.drawBitmap(buffer,tile,dest,filter)
   }
  }finally{scratch.set(buffer)}
 }
 private suspend fun paint(f:Frame):Sheet {
  val ratio=rasterScale(f.w,f.h,budget)
  val w=max(1,(ratio*f.w).roundToInt())
  val h=max(1,(ratio*f.h).roundToInt())
  val bmp=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  val indices=group(f.page,renderer.pageCount,f.spread,f.rtl)
  val maps=mutableListOf<PageMap>()
  val box=RectF()
  var mx=0f; var my=0f
  val cw=if(f.spread)w/2f else w.toFloat()
  val bound=f.spread && f.zoom==1f
  val gap=(f.inset*ratio).toFloat().coerceIn(0f,min(cw,h.toFloat())*.12f)
  val rim=if(f.focus && bound)paperRim(h,gap) else 0
  val available=if(f.focus)h-2f*rim else if(bound)h-2*max(gap,h*.055f) else h-gap
  val leafAspect=if(f.focus)(cw-gap)/available else if(bound)((cw-gap)/available).coerceIn(aspectRange) else 1f
  val pageW=if(bound)min(cw-gap,available*leafAspect) else cw-gap*2
  val pageH=if(bound && !f.focus)pageW/leafAspect else available
  val paper=Paint().apply{color=Color.WHITE}
  for((i,index) in indices.withIndex()){
   renderer.openPage(index).use{p->
    val right=if(indices.size>1)i==1 else (index==0)!=f.rtl
    val start=if(f.spread && right)cw else 0f
    val crop=if(f.trim && f.crop==0f)detect(p) else Region(f.crop,f.crop,1-f.crop,1-f.crop)
    val sourceW=p.width*crop.w;val sourceH=p.height*crop.h
    val base=if(f.width && !f.spread)cw/sourceW else min(pageW/sourceW,pageH/sourceH)
    val scale=base*f.zoom
    val pw=sourceW*scale;val ph=sourceH*scale
    mx=max(mx,(pw-cw)/2);my=max(my,(ph-h)/2)
    val left=start+(if(bound){if(right)(pageW-pw)/2 else cw-(pageW+pw)/2}else (cw-pw)/2)+f.x.coerceIn(-1f,1f)*max(0f,(pw-cw)/2)
    val top=(h-ph)/2+f.y.coerceIn(-1f,1f)*max(0f,(ph-h)/2)
    val clip=RectF(left,top,left+pw,top+ph)
    if(!clip.intersect(start,0f,start+cw,h.toFloat()))return@use
    val leaf=if(bound){
     val edge=if(right)cw else cw-pageW
     RectF(edge,(h-pageH)/2,edge+pageW,(h+pageH)/2)
    }else if(f.focus && f.zoom==1f)RectF(start,0f,start+cw,h.toFloat()) else clip
    val physical=Rect().also{leaf.round(it)}
    box.union(RectF(physical))
    Canvas(bmp).drawRect(physical,paper)
    val tx=left-p.width*scale*crop.l;val ty=top-p.height*scale*crop.t
    val matrix=Matrix().apply{setScale(scale,scale);postTranslate(tx,ty)}
    val map=PageMap(index,Region(tx/w,ty/h,(tx+p.width*scale)/w,(ty+p.height*scale)/h),
     Region(clip.left/w,clip.top/h,clip.right/w,clip.bottom/h))
    maps.add(map)
    val bounds=Rect().also{clip.round(it)}
    raster(p,bmp,bounds,matrix)
    // Multiply into this private raster so highlights also follow the GL curl.
    if(f.highlights.isNotEmpty()){
     val canvas=Canvas(bmp)
     canvas.clipRect(bounds)
     val brush=Paint(Paint.ANTI_ALIAS_FLAG).apply{xfermode=PorterDuffXfermode(PorterDuff.Mode.MULTIPLY)}
     for(m in f.highlights)if(m.page==index){
      val a=map.project(Region(m.x0,m.y0,m.x1,m.y1))
      val round=min(5f,a.h*h*.22f)
      // Premix pigment with white. MULTIPLY with translucent source would
      // lower destination alpha as well, washing out dark print on white.
      val pigment=markerColors[m.shade]
      fun tint(channel:Int)=255-(255-channel)*55/100
      brush.color=Color.rgb(tint(Color.red(pigment)),tint(Color.green(pigment)),tint(Color.blue(pigment)))
      canvas.drawRoundRect(a.l*w,a.t*h,a.r*w,a.b*h,round,round,brush)
     }
    }
    if(f.lines.isNotEmpty()){
     val canvas=Canvas(bmp)
     canvas.clipRect(bounds)
     for(line in f.lines)if(line.page==index)drawPen(canvas,map,line,w,h)
    }
   }
  }
  return Sheet(bmp,mx/ratio.toFloat(),my/ratio.toFloat(),box,maps)
 }
}
