package az.velum

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class LeafTest {
 @Test fun geometryUsesPhysicalEdgeOnBothSides(){
  assertEquals(320f,leafWidth(280f,920f,1200f,true),.01f)
  assertEquals(320f,leafWidth(600f,920f,1200f,true),.01f)
  assertEquals(320f,leafWidth(280f,600f,1200f,true),.01f)
  assertEquals(640f,leafWidth(280f,920f,1200f,false),.01f)
 }
 @Test fun upperEdgeStaysOnScreenDuringDiagonalDrag(){
  for(h in listOf(.4f,.8f,1.33f,1.65f,2.3f))for(gap in listOf(0f,.02f,.075f,.1f,.3f)){
   for(i in 0..200)for(j in 0..30){
    val b=visibleBend(i*.01f,j*.03f,h,gap)
    val nx=1f/hypot(1f,b.slope)
    val d=max(0f,(b.axis-h*b.slope)*nx)
    val r=max(.0001f,b.radius)
    val angle=min(PI.toFloat(),d/r)
    val lift=(d-r*sin(angle)+max(0f,d-PI.toFloat()*r))*nx*b.slope
    assertTrue(lift<=gap+.0001f)
   }
  }
 }
 @Test fun diagonalLiftReachesBeyondBookAndReturnsFlat(){
  val bend=visibleBend(1.2f,.48f,1.5f,.086f)
  assertTrue(bend.slope>0 && bend.axis>bend.slope*1.5f+PI*bend.radius)
  assertEquals(Bend(1f,0f,0f),visibleBend(2f,.8f,1.5f,.086f))
 }
}
