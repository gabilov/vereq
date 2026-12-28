package az.velum

import org.junit.Assert.*
import org.junit.Test

class LayoutTest {
 @Test fun orientationWinsOnPhonesAndTablets(){
  for((w,h) in listOf(360 to 800,720 to 1280,900 to 1200,1080 to 2400)){
   assertFalse(isLandscape(w,h))
   assertTrue(isLandscape(h,w))
  }
  assertFalse(isLandscape(720,720))
 }
 @Test fun rotationKeepsTheActivePageOnEitherSide(){
  for(count in 1..13)for(page in 0 until count)for(rtl in listOf(true,false)){
   val portrait=group(page,count,isLandscape(800,1280),rtl)
   val pair=group(page,count,isLandscape(1280,800),rtl)
   assertEquals(listOf(page),portrait)
   assertTrue(page in pair)
   assertEquals(if(page==0 || (count%2==0 && page==count-1))1 else 2,pair.size)
   assertEquals(portrait,group(page,count,false,rtl))
  }
 }
 @Test fun countersDescribeThePagesOnScreen(){
  assertEquals("3 / 6",pageCounter(2,6,false))
  assertEquals("2–3 / 6",pageCounter(2,6,true))
  assertEquals("1 / 6",pageCounter(0,6,true))
  assertEquals("6 / 6",pageCounter(5,6,true))
 }
 @Test fun nativeResolutionForEitherOrientation(){
  for((w,h) in listOf(1080 to 2400,2400 to 1080,2000 to 1250,1250 to 2000)){
   assertEquals(1.0,rasterScale(w,h,24L shl 20),0.0)
  }
 }
 @Test fun smallHeapsAndOversizedScreensStayBounded(){
  val budget=12L shl 20
  val scale=rasterScale(4600,2600,budget)
  assertTrue(scale*scale*4600*2600*8<=budget+1)
  assertTrue(scale*4600<=4096)
 }
}
