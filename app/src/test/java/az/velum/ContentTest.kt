package az.velum
import org.junit.Assert.*
import org.junit.Test

class ContentTest {
 @Test fun trimAsymmetricMarginsWithoutDroppingFooter(){
  val pixels=IntArray(200*300){-1}
  for(y in 19..188)for(x in 11..123)pixels[y*200+x]=0xff111111.toInt()
  pixels[255*200+114]=0xffbbbbee.toInt()
  val box=contentBox(pixels,200,300)
  assertTrue(box.l<11/200f && box.t<19/300f && box.r>123/200f && box.b>255/300f)
  assertTrue(box.w<.75f && box.h<.9f)
 }
 @Test fun leaveBlankAndFullBleedAlone(){
  for(c in listOf(-1,0xff447755.toInt()))assertEquals(Region(),contentBox(IntArray(600){c},30,20))
 }
 @Test fun markerSurvivesSpreadZoomAndCrop(){
  val a=Region(.21f,.4f,.43f,.45f)
  for(full in listOf(Region(.5f,.1f,.98f,.95f),Region(-.23f,-.8f,2.2f,2.6f),Region())){
   val map=PageMap(2,full,Region())
   val pos=map.project(a)
   assertEquals(a.l,map.pdfX(pos.l),.00001f)
   assertEquals(a.b,map.pdfY(pos.b),.00001f)
  }
 }
 @Test fun markerStopsAtGutter(){
  val map=PageMap(3,Region(.5f,0f,1f,1f),Region(.5f,0f,1f,1f))
  assertEquals(0f,map.pdfX(.2f),0f)
  assertEquals(1f,map.pdfY(1.3f),0f)
 }
}
