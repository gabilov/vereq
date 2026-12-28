package az.velum

import androidx.test.platform.app.InstrumentationRegistry
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class RestoreTest {
 @Test fun reopen()=runBlocking {
  val c=InstrumentationRegistry.getInstrumentation().targetContext
  val name="test-restore.db"
  fun db()=Room.databaseBuilder(c,Library::class.java,name).build()
  c.deleteDatabase(name)
  val book=Book("fixture","content://fixture","Synthetic",7,true,4,crop=.05f)
  val mark=Mark("fixture",4,true,"Əla")
  val highlight=Highlight("test",book.id,5,.13f,.32f,.52f,.36f,2,"Bu hissəyə bax")
  val first=db()
  first.shelf().save(book);first.shelf().save(mark);first.shelf().save(highlight);first.close()
  val second=db()
  assertEquals(book,second.shelf().books().first().single())
  assertEquals(mark,second.shelf().marks(book.id).first().single())
  assertEquals(highlight,second.shelf().highlights(book.id).first().single())
  val edit=highlight.copy(shade=1,note="Düzəliş")
  second.shelf().save(edit)
  assertEquals(edit,second.shelf().highlights(book.id).first().single())
  second.shelf().remove(book)
  assertTrue(second.shelf().highlights(book.id).first().isEmpty())
  assertTrue(second.shelf().marks(book.id).first().isEmpty())
  second.close()
  c.deleteDatabase(name)
  Unit
 }
}
