package az.velum

import org.junit.Assert.*
import org.junit.Test

class CornerTest {
 @Test fun bothUpperCornersFollowPageBounds(){
  fun top(x:Float,y:Float)=upperCorner(x,y,120f,50f,1080f,650f)
  assertTrue(top(127f,98f))
  assertTrue(top(1040f,83f))
  assertFalse(top(600f,82f))
  assertFalse(top(1060f,584f))
 }
 @Test fun verticalMotionIsMirrored(){
  for(delta in -500..500 step 10){
   assertEquals(cornerTilt(delta.toFloat(),600f,.7f,true),
    cornerTilt(-delta.toFloat(),600f,.7f,false),.00001f)
  }
  assertTrue(cornerTilt(160f,600f,.5f,true)>cornerTilt(0f,600f,.5f,true))
 }
 @Test fun upperCornerBendsWithinLowerEdge(){
  for(x in 1..199)for(room in listOf(0f,.01f,.08f)){
   val projection=projectTurn(x*.01f,cornerTilt(230f,600f,x*.01f,true),1.2f,room)
   val b=projection.bend
   val nx=1f/kotlin.math.hypot(1f,b.slope)
   val r=b.radius.coerceAtLeast(.0001f)
   for(row in 0..18){
    val t=row/18f
    val d=((b.axis-1.2f*t*b.slope)*nx).coerceAtLeast(0f)
    val angle=minOf(Math.PI.toFloat(),d/r)
    val rise=(d-r*kotlin.math.sin(angle)+maxOf(0f,d-Math.PI.toFloat()*r))*nx*b.slope
    val y=t*1.2f+rise*(1-t+projection.upperScale*t)
    assertTrue(y in 0f..(1.2001f+room))
   }
  }
 }
}
