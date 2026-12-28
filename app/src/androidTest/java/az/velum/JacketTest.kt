package az.velum

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class JacketTest {
 @Test fun customCoverSurvivesReloadAndResetPreservesOriginal(){
  val context=InstrumentationRegistry.getInstrumentation().targetContext
  val id=UUID.randomUUID().toString()
  val source=Bitmap.createBitmap(800,360,Bitmap.Config.ARGB_8888)
  source.eraseColor(Color.BLUE)
  try{
   context.cover(id).outputStream().use{source.compress(Bitmap.CompressFormat.JPEG,90,it)}
   val original=context.cover(id).readBytes()
   source.eraseColor(Color.RED)
   val frame=JacketFrame(1f,0f,0f).move(900f,200f,800,360,1f)
   assertEquals(560f,frame.x,0f)
   assertEquals(0f,frame.y,0f)
   context.writeJacket(id,source,frame)
   val saved=requireNotNull(context.readCover(id))
   assertEquals(480,saved.width)
   assertEquals(720,saved.height)
   assertTrue(Color.red(saved.getPixel(10,10))>245)
   assertTrue(Color.blue(context.readCover(id,true)!!.getPixel(10,10))>245)
   context.writeJacket(id,null,frame)
   assertFalse(context.jacket(id).exists())
   assertArrayEquals(original,context.cover(id).readBytes())
   assertTrue(Color.blue(context.readCover(id)!!.getPixel(10,10))>245)
  }finally{
   context.jacket(id).delete()
   context.cover(id).delete()
  }
 }
}
