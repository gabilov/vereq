package az.velum

import android.content.Context
import android.graphics.*
import android.os.Build
import android.view.*
import java.util.UUID
import kotlin.math.*

internal fun penSignal(tool:Int,buttons:Int):Int=when{
 tool==MotionEvent.TOOL_TYPE_ERASER->R.string.detect_rear
 tool==MotionEvent.TOOL_TYPE_FINGER->R.string.detect_finger
 tool!=MotionEvent.TOOL_TYPE_STYLUS->R.string.detect_unknown
 buttons and (MotionEvent.BUTTON_STYLUS_PRIMARY or MotionEvent.BUTTON_STYLUS_SECONDARY)!=0->R.string.detect_button
 else->R.string.detect_tip
}

private fun brush()=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeCap=Paint.Cap.ROUND}
private fun segment(canvas:Canvas,paint:Paint,a:Tip,b:Tip,base:Float){
 val radius=nibWidth(base,(a.pressure+b.pressure)*.5f)*.5f
 paint.strokeWidth=2*radius
 if(a.x==b.x && a.y==b.y)canvas.drawCircle(a.x,a.y,radius,paint)
 else canvas.drawLine(a.x,a.y,b.x,b.y,paint)
}

private fun onPaper(line:PenLine,map:PageMap,w:Int,h:Int)=decodeTips(line.samples).map{
 Tip((map.full.l+it.x*map.full.w)*w,(map.full.t+it.y*map.full.h)*h,it.pressure)
}
fun drawPen(canvas:Canvas,map:PageMap,line:PenLine,w:Int,h:Int){
 val paint=brush().apply{color=line.color}
 val pts=onPaper(line,map,w,h)
 for(i in pts.indices)segment(canvas,paint,pts[max(0,i-1)],pts[i],line.weight*map.full.w*w)
}

data class PenTools(val color:Int,val dp:Float,val erase:Boolean,val fingers:Boolean,
 val strength:Int,val fallback:Boolean)

// Keep Android's historical stylus samples and the physical pointer ID.
// Finger contacts never interrupt an active pen, including palm contacts.
class PenView(context:Context,val sheet:Sheet,val session:PenSession):View(context){
 lateinit var tools:PenTools
 var route:(Int)->Unit={}
 private val feel=PenPulse(this)
 private val paint=brush()
 private val points=ArrayList<Tip>()
 private val erased=linkedSetOf<PenLine>()
 private val cached=mutableMapOf<String,List<Tip>>()
 private var layer:Bitmap?=null
 private var page:PageMap?=null
 private var pointer=-1
 private var erasing=false
 private var stylus=false
 private var base=1f
 private var shade=0
 private var outside=false
 private val radius=10f*resources.displayMetrics.density
 private val cursor=Paint(Paint.ANTI_ALIAS_FLAG).apply{style=Paint.Style.STROKE}
 private var ring:PointF?=null
 private var previous:PointF?=null
 override fun onHoverEvent(e:MotionEvent):Boolean{
  if(pointer>=0)return super.onHoverEvent(e)
  val rear=e.getToolType(0)==MotionEvent.TOOL_TYPE_ERASER
  ring=if(rear && e.actionMasked!=MotionEvent.ACTION_HOVER_EXIT)PointF(e.x,e.y) else null
  invalidate()
  return rear || super.onHoverEvent(e)
 }
 private fun rebuild(){
  val target=layer?:return
  target.eraseColor(Color.TRANSPARENT)
  val c=Canvas(target)
  for(line in session.lines){
   if(line in erased)continue
   val map=sheet.maps.firstOrNull{it.page==line.page}?:continue
   val path=cached.getOrPut(line.id){onPaper(line,map,width,height)}
   paint.color=line.color
   c.save()
   clip(c,map)
   for(i in path.indices)segment(c,paint,path[max(0,i-1)],path[i],line.weight*map.full.w*width)
   c.restore()
  }
  invalidate()
 }
 fun refresh(){abort();cached.clear();rebuild()}
 override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
  if(w<=0 || h<=0)return
  layer=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)
  refresh()
 }
 override fun onDetachedFromWindow(){
  pointer=-1;layer=null;cached.clear()
  super.onDetachedFromWindow()
 }
 private fun clip(c:Canvas,m:PageMap){
  val v=m.visible
  c.clipRect(v.l*width,v.t*height,v.r*width,v.b*height)
 }
 override fun onDraw(c:Canvas){
  layer?.let{c.drawBitmap(it,0f,0f,null)}
  ring?.let{
   cursor.color=Color.WHITE
   cursor.strokeWidth=radius*.34f
   c.drawCircle(it.x,it.y,radius,cursor)
   cursor.color=0xff71482c.toInt()
   cursor.strokeWidth=radius*.15f
   c.drawCircle(it.x,it.y,radius,cursor)
  }
  val map=page?:return
  c.save()
  clip(c,map)
  paint.color=shade
  for(i in points.indices)segment(c,paint,points[max(0,i-1)],points[i],base)
  c.restore()
 }
 private fun abort(){
  previous=null;ring=null
  pointer=-1;points.clear();page=null
  if(erased.isNotEmpty()){erased.clear();rebuild()}
  invalidate()
 }
 private fun sample(x:Float,y:Float,pressure:Float,initial:Boolean=false){
  val m=page?:return
  if(outside)return
  val v=m.visible
  if(!v.contains(x/width,y/height)){
   if(erasing){previous=null;ring=null}else outside=true
   return
  }
  if(erasing){
   val from=previous?:PointF(x,y)
   previous=PointF(x,y)
   ring=previous
   val r=radius
   var hit=false
   for(line in session.lines){
    if(line.page!=m.page || line in erased)continue
    val path=cached[line.id]?:continue
    val radius=r+line.weight*m.full.w*width*.5f
    for(i in path.indices){
     val a=path[max(0,i-1)];val b=path[i]
     if(sweptHit(from.x,from.y,x,y,a,b,radius)){erased.add(line);hit=true;break}
    }
   }
   if(hit){feel.sample(x,y,.9f,true);rebuild()}
   return
  }
  val last=points.lastOrNull()
  val p=if(!stylus).42f else if(pressure<=0)last?.pressure?:.25f else pressure.coerceIn(.02f,1f)
  if(last!=null && abs(last.x-x)+abs(last.y-y)<.45f)return
  points.add(Tip(x,y,p))
  if(stylus || initial)feel.sample(x,y,p,initial)
 }
 private fun finish(){
  val m=page?:return
  if(erasing && erased.isNotEmpty()){
   session.change(erased.toList(),false)
   for(line in erased)cached.remove(line.id)
   erased.clear()
  }else if(points.isNotEmpty()){
   val normalized=points.map{Tip(m.pdfX(it.x/width),m.pdfY(it.y/height),it.pressure)}
   val line=PenLine(UUID.randomUUID().toString(),session.book,m.page,shade,
    base/(m.full.w*width),encodeTips(normalized),System.currentTimeMillis())
   session.change(listOf(line),true)
   cached[line.id]=points.toList()
   layer?.let{
    val c=Canvas(it)
    clip(c,m)
    paint.color=shade
    for(i in points.indices)segment(c,paint,points[max(0,i-1)],points[i],base)
   }
  }
  abort()
 }
 override fun onTouchEvent(e:MotionEvent):Boolean{
  val action=e.actionMasked
  val i=e.actionIndex
  if(action==MotionEvent.ACTION_CANCEL){abort();return true}
  if(action==MotionEvent.ACTION_DOWN || action==MotionEvent.ACTION_POINTER_DOWN){
   val tool=e.getToolType(i)
   val pen=tool==MotionEvent.TOOL_TYPE_STYLUS || tool==MotionEvent.TOOL_TYPE_ERASER
   if(pointer>=0 && (stylus || !pen))return true
   if(!pen && !tools.fingers)return true
   abort()
   val x=e.getX(i);val y=e.getY(i)
   page=sheet.maps.firstOrNull{it.visible.contains(x/width,y/height)}?:return true
   pointer=e.getPointerId(i);stylus=pen;outside=false
   val signal=penSignal(tool,e.buttonState)
   erasing=tools.erase || signal==R.string.detect_rear || signal==R.string.detect_button
   base=tools.dp*resources.displayMetrics.density
   shade=tools.color
   if(pen)requestUnbufferedDispatch(e)
   feel.start(e,pen,tools.strength,tools.fallback)
   sample(x,y,e.getPressure(i),true)
   route(feel.route)
   invalidate()
   return true
  }
  if(pointer<0)return true
  val index=e.findPointerIndex(pointer)
  if(index<0){abort();return true}
  // Some digitizers only identify the eraser after contact.
  if(!erasing && e.getToolType(index)==MotionEvent.TOOL_TYPE_ERASER){
   points.clear()
   erasing=true
  }
  if(action==MotionEvent.ACTION_POINTER_UP && e.getPointerId(i)!=pointer)return true
  if(action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_POINTER_UP || action==MotionEvent.ACTION_MOVE){
   if(Build.VERSION.SDK_INT>=33 && e.flags and MotionEvent.FLAG_CANCELED!=0){abort();return true}
   for(n in 0 until e.historySize)sample(e.getHistoricalX(index,n),e.getHistoricalY(index,n),e.getHistoricalPressure(index,n))
   sample(e.getX(index),e.getY(index),e.getPressure(index))
   if(action!=MotionEvent.ACTION_MOVE)finish()
   invalidate()
  }
  return true
 }
}
