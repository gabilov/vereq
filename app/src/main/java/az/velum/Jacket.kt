package az.velum

import android.content.Context
import android.graphics.*
import android.media.ExifInterface
import android.net.Uri
import java.io.File
import kotlin.math.max

fun Context.jacket(id:String)=File(filesDir,"$id-jacket.jpg")
fun Context.readCover(id:String,original:Boolean=false):Bitmap? {
 if(!original) jacket(id).takeIf{it.exists()}?.let{BitmapFactory.decodeFile(it.path)?.let{return it}}
 return BitmapFactory.decodeFile(cover(id).path)
}

fun Context.pickJacket(uri:Uri):Bitmap {
 require(uri.scheme=="content")
 fun stream()=requireNotNull(contentResolver.openInputStream(uri))
 val options=BitmapFactory.Options().apply{inSampleSize=1;inJustDecodeBounds=true}
 stream().use{BitmapFactory.decodeStream(it,null,options)}
 require(options.outWidth>0 && options.outHeight>0)
 options.inJustDecodeBounds=false
 while(max(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1)>2048)
  options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
 val bitmap=stream().use{requireNotNull(BitmapFactory.decodeStream(it,null,options))}
 val orientation=runCatching{stream().use{ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION,1)}}.getOrDefault(1)
 val transform=Matrix().apply{
  setRotate(when(orientation){3,4->180f;5,6->90f;7,8->270f;else->0f})
  if(orientation in listOf(2,4,5,7))postScale(-1f,1f)
 }
 return Bitmap.createBitmap(bitmap,0,0,bitmap.width,bitmap.height,transform,true)
}

// Use a single coordinate space for the preview and the offline thumbnail.
data class JacketFrame(val scale:Float,val x:Float,val y:Float){
 fun move(dx:Float,dy:Float,width:Int,height:Int,zoom:Float):JacketFrame {
  val s=max(480f/width,720f/height)*zoom
  val mx=max(0f,(width*s-480)/2)
  val my=max(0f,(height*s-720)/2)
  return JacketFrame(s,(x+dx).coerceIn(-mx,mx),(y+dy).coerceIn(-my,my))
 }
 fun paint(canvas:Canvas,bitmap:Bitmap){
  canvas.drawColor(Color.WHITE)
  canvas.save()
  canvas.translate(240+x,360+y)
  canvas.scale(scale,scale)
  canvas.drawBitmap(bitmap,-bitmap.width*.5f,-bitmap.height*.5f,Paint(Paint.FILTER_BITMAP_FLAG))
  canvas.restore()
 }
}

fun Context.writeJacket(id:String,bitmap:Bitmap?,frame:JacketFrame){
 val target=jacket(id)
 if(bitmap==null){check(!target.exists() || target.delete());return}
 val cropped=Bitmap.createBitmap(480,720,Bitmap.Config.ARGB_8888)
 frame.paint(Canvas(cropped),bitmap)
 val tmp=File.createTempFile("jacket",".tmp",cacheDir)
 try{
  tmp.outputStream().use{check(cropped.compress(Bitmap.CompressFormat.JPEG,94,it))}
  check(tmp.renameTo(target))
 }finally{tmp.delete();cropped.recycle()}
}
