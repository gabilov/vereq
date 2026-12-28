package az.velum

import org.junit.Assert.*
import org.junit.Test

class FlightTest {
 @Test fun reversibleWithoutOvershoot(){
  assertEquals(0f,travel(0f),0f)
  assertEquals(1f,travel(1f),0f)
  for(i in 1..120)assertTrue(travel(i/120f)>=travel((i-1)/120f))
 }
 @Test fun latePageRevealsGraduallyAndBackNeverFlashes(){
  var a=revealStep(0f,1f,.03f,true,false)
  assertEquals(0f,a,0f)
  a=revealStep(a,1f,.03f,true,true)
  assertTrue(a>0f && a<.1f)
  assertEquals(a,revealStep(a,.9f,.03f,false,true),0f)
  repeat(20){a=revealStep(a,1f,.03f,true,true)}
  assertEquals(1f,a,0f)
  assertEquals(0f,revealStep(a,0f,.03f,false,true),0f)
 }
 @Test fun closedCoverFitsAndReaderLandsExactly(){
  for(w in listOf(720f,1920f)){
   fun pose(t:Float,u:Float)=bookPose(190f,700f,220f,340f,w,1080f,t,u)
   val start=pose(0f,0f)
   assertEquals(190f,start.x+w/2,.001f)
   assertEquals(340f,start.height,.001f)
   val waiting=pose(1f,0f)
   assertEquals(220f/340f,waiting.width/waiting.height,.001f)
   assertTrue(waiting.width<w && waiting.height<1080f)
   assertEquals(w,pose(1f,1f).width,0f)
   assertEquals(1080f,pose(1f,1f).height,0f)
   assertEquals(168f,pose(1f,1f).angle,0f)
  }
 }
}
