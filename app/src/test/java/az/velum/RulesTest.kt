package az.velum

import org.junit.Assert.*
import org.junit.Test

class RulesTest {
 @Test fun bounds(){
  assertNull(step(0,1,true,1))
  assertNull(step(0,5,false,-1))
  assertNull(step(4,5,true,1))
  assertEquals(listOf(4),group(99,5,false))
 }
 @Test fun spread(){
  assertEquals(listOf(0),group(0,6,true))
  assertEquals(listOf(5),group(5,6,true))
  assertEquals(listOf(4,3),group(4,5,true,true))
  assertEquals(3,step(5,6,true,-1))
 }
 @Test fun restoration(){
  for(n in 1..100)for(p in 0 until n){
   for(pair in listOf(true,false))for(rtl in listOf(true,false))
    assertTrue(p in group(p,n,pair,rtl))
  }
 }
 @Test fun walk(){
  for(n in 1..100){
   val visited=mutableListOf<Int>()
   var p:Int?=0
   while(p!=null){visited+=group(p,n,true);p=step(p,n,true,1)}
   assertEquals((0 until n).toList(),visited)
  }
 }
 @Test fun release(){
  assertFalse(finishTurn(.05f,0f))
  assertTrue(finishTurn(.51f,0f))
  assertTrue(finishTurn(.1f,2f))
  assertFalse(finishTurn(.6f,-1f))
  assertFalse(finishTurn(.8f,2f,true))
 }
 @Test fun byteEviction(){
  val b=Budget<Int,String>(5){it.length}
  b.put(1,"aa");b.put(2,"bb");assertEquals("aa",b[1])
  b.put(3,"ccc");assertNull(b[2]);assertEquals("aa",b[1])
  b.put(2,"abcdef");assertNull(b[2])
  b.clear();assertNull(b[1])
 }
}

class PhysicsTest {
 @Test fun cornerFollowsFinger(){
  for(i in 1..100){
   val x=i/100f; val y=x*.39f
   val b=bend(x,y)
   val nx=1f/kotlin.math.hypot(b.slope,1f)
   val distance=2f*b.axis*nx-Math.PI.toFloat()*b.radius
   assertEquals(x,distance*nx,.0001f)
   assertEquals(y,distance*nx*b.slope,.0001f)
  }
 }
 @Test fun spineRemainsFixed(){
  for(i in -10..220)for(j in -10..130){
   val b=bend(i*.01f,j*.01f)
   assertTrue(b.axis in 0f..1f)
   assertTrue(b.radius in 0f.. .1f)
   assertTrue(b.slope>=0)
  }
  assertEquals(Bend(1f,0f,0f),bend(2f,0f))
 }
 @Test fun stackReverses(){
  assertEquals(0f,stackFraction(0,6,false),.0001f)
  assertEquals(1f,stackFraction(5,6,false),.0001f)
  assertEquals(.2f,stackFraction(4,6,true),.0001f)
 }
}
