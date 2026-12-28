package az.velum

import android.graphics.*
import android.graphics.pdf.PdfDocument
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID

class RasterTest {
 @Test fun tileEdgesAndSpreadOrder()=runBlocking {
  val context=InstrumentationRegistry.getInstrumentation().targetContext
  val book=Book(UUID.randomUUID().toString(),"content://fixture","Tiles",3,true)
  val file=context.privatePdf(book.id)
  try{
   val pdf=PdfDocument()
   try{
    for(i in 0..2){
     val p=pdf.startPage(PdfDocument.PageInfo.Builder(640,720,i+1).create())
     val ink=Paint().apply{color=if(i==2)Color.BLUE else Color.RED}
     p.canvas.drawRect(12f,100f,622f,132f,ink)
     p.canvas.drawRect(310f,90f,327f,700f,ink)
     pdf.finishPage(p)
    }
    file.outputStream().use{pdf.writeTo(it)}
   }finally{pdf.close()}
   Pages(context,book).use { pages ->
    val spreadSheet=pages.draw(Frame(1,1280,720,true,inset=20,focus=true))
    assertEquals(8f,spreadSheet.area.top,0f)
    assertEquals(712f,spreadSheet.area.bottom,0f)
    for(y in listOf(8,711))assertEquals(Color.WHITE,spreadSheet.bitmap.getPixel(550,y))
    val single=pages.draw(Frame(1,640,720,focus=true))
    assertEquals(0f,single.area.top,0f)
    assertEquals(720f,single.area.bottom,0f)
    for(spread in listOf(false,true)){
     val sheet=pages.draw(Frame(1,if(spread)1280 else 640,720,spread))
     val bitmap=sheet.bitmap
     for(map in sheet.maps){
      val rect=map.full
      fun x(px:Int) = ((rect.l+px/640f*rect.w)*bitmap.width).toInt()
      fun y(py:Int) = ((rect.t+py/720f*rect.h)*bitmap.height).toInt()
      val expected=if(map.page==2) Color.BLUE else Color.RED
      for(dx in listOf(14,319,320,511,512,620))
       assertEquals(expected,bitmap.getPixel(x(dx),y(110)))
      for(dy in listOf(319,320,511,512,680)){
       assertEquals(expected,bitmap.getPixel(x(315),y(dy)))
       assertEquals(Color.WHITE,bitmap.getPixel(x(520),y(dy)))
      }
     }
     if(spread)assertEquals(listOf(1,2),sheet.maps.map{it.page})
    }
   }
  }finally{file.delete()}
 }
}
