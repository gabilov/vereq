package az.velum

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SummerLightTest {
 @Test fun noFlashOrObscuredCovers(){
  val field=SummerLight()
  fun strength(c:Int)=(c ushr 24)*(if(c and 255==140)1 else -1)
  val a=field.render(0.0).clone()
  for(n in 0..40){
   val now=field.render(n*.5).clone()
   val next=field.render(n*.5+1.0/30)
   for(i in now.indices){
    assertTrue(abs(strength(now[i]))<=72)
    assertTrue(abs(strength(now[i])-strength(next[i]))<=27)
   }
  }
  assertArrayEquals(a,field.render(0.0))
 }
 @Test fun softEdgesAndIndependentShadows(){
  val f=SummerLight()
  val a=f.render(0.0).clone()
  val b=f.render(3.5)
  assertTrue(a.indices.count{a[it]!=b[it]}>a.size/5)
  for(x in 0 until SummerLight.W){
   assertEquals(0,b[x] ushr 24)
   assertEquals(0,b[b.size-1-x] ushr 24)
  }
 }
}
