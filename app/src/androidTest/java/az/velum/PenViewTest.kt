package az.velum

import android.graphics.*
import android.view.*
import androidx.room.Room
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.*
import org.junit.Test
import org.junit.Assert.*

class PenViewTest {
 @Test fun stylusPressurePalmCancelUndoEraserAndPersistence()=runBlocking {
  val inst=InstrumentationRegistry.getInstrumentation()
  val context=inst.targetContext
  val db=Room.inMemoryDatabaseBuilder(context,Library::class.java).build()
  val dao=db.shelf()
  val book=Book("pen-test","content://test","Synthetic",5,true)
  dao.save(book)
  val session=PenSession(book.id,dao)
  session.load(listOf(1,2))
  inst.runOnMainSync{
   val sheet=Sheet(Bitmap.createBitmap(400,300,Bitmap.Config.ARGB_8888),0f,0f,
    RectF(0f,0f,400f,300f),listOf(PageMap(2,Region(.5f,0f,1f,1f),Region(.5f,0f,1f,1f))))
   val view=PenView(context,sheet,session)
   view.layout(0,0,400,300)
   view.tools=PenTools(Color.BLUE,2f,false,false,0,false)
   fun send(action:Int,x:Float,p:Float,tool:Int=MotionEvent.TOOL_TYPE_STYLUS,buttons:Int=0,y:Float=130f){
    val props=MotionEvent.PointerProperties().apply{id=0;toolType=tool}
    val coords=MotionEvent.PointerCoords().apply{this.x=x;this.y=y;pressure=p}
    val e=MotionEvent.obtain(10,20,action,1,arrayOf(props),arrayOf(coords),0,buttons,1f,1f,0,0,InputDevice.SOURCE_STYLUS,0)
    view.dispatchTouchEvent(e)
    e.recycle()
   }
   send(0,230f,.5f,MotionEvent.TOOL_TYPE_FINGER)
   send(1,230f,.5f,MotionEvent.TOOL_TYPE_FINGER)
   send(0,230f,.2f);send(3,250f,.4f)
   assertTrue(session.lines.isEmpty())
   send(0,230f,.2f);send(2,290f,.85f);send(1,350f,0f)
   val line=session.lines.single()
   assertEquals(2,line.page)
   val points=decodeTips(line.samples)
   assertEquals(.15f,points.first().x,.001f)
   assertTrue(points.last().pressure>points.first().pressure)
   val rear=MotionEvent.TOOL_TYPE_ERASER
   send(0,275f,.5f,rear,y=50f)
   send(2,275f,.5f,rear,y=210f)
   send(1,275f,0f,rear,y=210f)
   assertTrue(session.lines.isEmpty())
   send(0,240f,.4f);send(1,245f,0f)
   assertEquals(Color.BLUE,session.lines.single().color)
   session.step(true);session.step(true);view.refresh()
   assertEquals(line,session.lines.single())
   send(0,265f,.5f,rear);send(3,265f,0f,rear)
   assertEquals(line,session.lines.single())
   assertEquals(R.string.detect_rear,penSignal(rear,0))
   assertEquals(R.string.detect_tip,penSignal(MotionEvent.TOOL_TYPE_STYLUS,0))
   assertEquals(R.string.detect_finger,penSignal(MotionEvent.TOOL_TYPE_FINGER,0))
   send(0,265f,.5f,buttons=MotionEvent.BUTTON_STYLUS_SECONDARY)
   send(1,265f,0f)
   assertTrue(session.lines.isEmpty())
   session.step(true);view.refresh()
   send(0,265f,.5f,buttons=MotionEvent.BUTTON_STYLUS_PRIMARY)
   send(1,265f,0f)
   assertTrue(session.lines.isEmpty())
   session.step(true);view.refresh()
   assertEquals(line,session.lines.single())
   session.step(false);view.refresh()
   assertTrue(session.lines.isEmpty())
   session.step(true);view.refresh()
  }
  val restored=PenSession(book.id,dao)
  restored.load(listOf(2))
  assertEquals(session.lines,restored.lines)
  dao.remove(book)
  assertTrue(dao.lines(book.id,listOf(2)).isEmpty())
  db.close()
 }
}
