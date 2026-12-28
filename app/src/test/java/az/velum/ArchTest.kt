package az.velum

import kotlin.math.*
import org.junit.Assert.*
import org.junit.Test

class ArchTest {
 @Test fun symmetricCrownAndFlatEnds(){
  assertEquals(0f,archStrength(0f),0f)
  assertEquals(1f,archStrength(1f),0f)
  assertEquals(0f,archStrength(2f),0f)
  for(i in 0..200){
   val x=i*.01f
   assertEquals(archStrength(x),archStrength(2f-x),.00001f)
   assertTrue(archStrength(x) in 0f..1f)
  }
 }
 @Test fun horizontalDragStaysLevel(){
  for(i in 0..200)for(top in listOf(true,false)){
   assertEquals(0f,cornerTilt(0f,700f,i*.01f,top),0f)
   assertEquals(0f,settleTilt(0f,i*.005f),0f)
  }
 }
 @Test fun spreadOpensContinuouslyAtDifferentRefreshRates(){
  for(hz in listOf(60,90,120,144)){
   val motion=Settle(0f,2f,0f)
   var last=0f
   for(i in 0..ceil(hz*motion.seconds).toInt()){
    val t=i/(hz*motion.seconds)
    val b=bend(motion.at(t),0f)
    val ridge=b.axis-b.radius
    assertTrue(ridge>=last-.00001f && ridge-last<.075f)
    last=ridge
   }
   assertEquals(1f,last,.00001f)
  }
 }
}
