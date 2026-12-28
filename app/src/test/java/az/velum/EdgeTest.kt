package az.velum

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class EdgeTest {
 @Test fun matchingEdgesInBookOnlyMode(){
  for(h in listOf(720,1080,1238,1281,2400)){
   val rim=paperRim(h,20f)
   assertTrue(rim in 1..8)
   assertEquals(rim.toFloat(),(h-(h-2f*rim))/2,0f)
   assertEquals(0,paperRim(h,0f))
  }
 }
 @Test fun tiltedLeafStaysWithinBothEdges(){
  for(h in listOf(.45f,.88f,1.17f,1.82f,2.5f))for(gap in listOf(0f,.003f,.012f,.08f,.19f)){
   for(i in 0..100)for(j in 0..10){
    val projection=projectTurn(i*.02f,j*.09f,h,gap)
    val b=projection.bend
    val nx=1f/hypot(1f,b.slope)
    val r=max(.0001f,b.radius)
    for(row in 0..18){
     val t=row/18f
     val d=max(0f,(b.axis-h*(1-t)*b.slope)*nx)
     val lift=(d-r*sin(min(PI.toFloat(),d/r))+max(0f,d-PI.toFloat()*r))*nx*b.slope
     val projected=gap+t*h-lift*(projection.upperScale*(1-t)+t)
     assertTrue(projected>=-.0001f && projected<=gap+h+.0001f)
    }
   }
  }
 }
 @Test fun diagonalMotionSurvivesRemovalOfGap(){
  for(gap in listOf(0f,.01f)){
   val p=projectTurn(1f,.3f,1.2f,gap)
   assertTrue(p.bend.slope>.05f)
   assertEquals(Bend(1f,0f,0f),projectTurn(2f,.3f,1.2f,gap).bend)
  }
 }
}
