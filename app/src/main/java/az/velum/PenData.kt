package az.velum

import java.nio.ByteBuffer
import java.util.Base64
import kotlin.math.*

data class Tip(val x:Float,val y:Float,val pressure:Float)

// Page-relative coordinates keep handwriting anchored through zoom and crop.
fun encodeTips(points:List<Tip>):String {
 val bytes=ByteBuffer.allocate(points.size*5)
 for(p in points){
  bytes.putShort((p.x.coerceIn(0f,1f)*65535).roundToInt().toShort())
  bytes.putShort((p.y.coerceIn(0f,1f)*65535).roundToInt().toShort())
  bytes.put((p.pressure.coerceIn(0f,1f)*255).roundToInt().toByte())
 }
 return Base64.getEncoder().encodeToString(bytes.array())
}
fun decodeTips(data:String):List<Tip>{
 val b=ByteBuffer.wrap(Base64.getDecoder().decode(data))
 return List(b.remaining()/5){
  Tip((b.short.toInt() and 65535)/65535f,(b.short.toInt() and 65535)/65535f,(b.get().toInt() and 255)/255f)
 }
}
fun nibWidth(base:Float,pressure:Float)=base*(.46f+1.12f*sqrt(pressure.coerceIn(0f,1f)))
fun nearSegment(x:Float,y:Float,ax:Float,ay:Float,bx:Float,by:Float,r:Float):Boolean{
 val dx=bx-ax;val dy=by-ay
 val t=(((x-ax)*dx+(y-ay)*dy)/(dx*dx+dy*dy).coerceAtLeast(.00001f)).coerceIn(0f,1f)
 val u=x-ax-t*dx;val v=y-ay-t*dy
 return u*u+v*v<=r*r
}

// The eraser sweeps a capsule between samples, including fast crossings.
fun sweptHit(x0:Float,y0:Float,x1:Float,y1:Float,a:Tip,b:Tip,r:Float):Boolean{
 if(max(x0,x1)+r<min(a.x,b.x) || min(x0,x1)-r>max(a.x,b.x) ||
    max(y0,y1)+r<min(a.y,b.y) || min(y0,y1)-r>max(a.y,b.y))return false
 val dx=x1-x0;val dy=y1-y0
 val sx=b.x-a.x;val sy=b.y-a.y
 val d=dx*sy-dy*sx
 if(d!=0f){
  val t=((a.x-x0)*sy-(a.y-y0)*sx)/d
  val u=((a.x-x0)*dy-(a.y-y0)*dx)/d
  if(t in 0f..1f && u in 0f..1f)return true
 }
 return nearSegment(x1,y1,a.x,a.y,b.x,b.y,r) || nearSegment(x0,y0,a.x,a.y,b.x,b.y,r) ||
  nearSegment(a.x,a.y,x0,y0,x1,y1,r) || nearSegment(b.x,b.y,x0,y0,x1,y1,r)
}
