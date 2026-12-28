package az.velum

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow

val Context.prefs by preferencesDataStore("velum")

@Entity(indices=[Index("uri",unique=true)])
data class Book(@PrimaryKey val id:String, val uri:String,val title:String,
 val pages:Int,val copy:Boolean,val page:Int=0,val status:Int=0,
 val recent:Long=0,val crop:Float=0f,val width:Boolean=false,
 val spreads:Boolean=true,val rtl:Boolean=false,
 @ColumnInfo(defaultValue="0") val landscapeWidth:Boolean=false)

@Entity(primaryKeys=["book","page"], foreignKeys=[ForeignKey(entity=Book::class,
 parentColumns=["id"],childColumns=["book"],onDelete=ForeignKey.CASCADE)])
data class Mark(val book:String,val page:Int,val folded:Boolean=false,val note:String="")

@Entity(indices=[Index("book","page")],foreignKeys=[ForeignKey(entity=Book::class,
 parentColumns=["id"],childColumns=["book"],onDelete=ForeignKey.CASCADE)])
data class Highlight(@PrimaryKey val id:String,val book:String,val page:Int,
 val x0:Float,val y0:Float,val x1:Float,val y1:Float,val shade:Int,val note:String="")

@Entity(indices=[Index("book","page")],foreignKeys=[ForeignKey(entity=Book::class,
 parentColumns=["id"],childColumns=["book"],onDelete=ForeignKey.CASCADE)])
data class PenLine(@PrimaryKey val id:String,val book:String,val page:Int,val color:Int,
 val weight:Float,val samples:String,val created:Long)

@Dao interface Shelf {
 @Query("SELECT * FROM PenLine WHERE book=:book AND page IN (:pages) ORDER BY created,rowid")
 fun lines(book:String,pages:List<Int>):List<PenLine>
 @Query("SELECT DISTINCT page FROM PenLine WHERE book=:book ORDER BY page")
 fun writtenPages(book:String):Flow<List<Int>>
 @Upsert fun storeLines(lines:List<PenLine>)
 @Delete fun deleteLines(lines:List<PenLine>)
 @Query("select * from Highlight where book=:book order by page,y0,x0")
 fun highlights(book:String):Flow<List<Highlight>>
 @Upsert fun save(h:Highlight)
 @Delete fun remove(h:Highlight)
 @Query("select * from Book order by recent desc, rowid desc") fun books():Flow<List<Book>>
 @Query("select * from Mark where book=:id order by page") fun marks(id:String):Flow<List<Mark>>
 @Upsert fun save(b:Book)
 @Upsert fun save(m:Mark)
 @Delete fun remove(b:Book)
 @Query("select * from Book where uri=:uri") fun find(uri:String):Book?
}
@Database(entities=[Book::class,Mark::class,Highlight::class,PenLine::class],version=4,autoMigrations=[AutoMigration(from=1,to=2),AutoMigration(from=2,to=3),AutoMigration(from=3,to=4)])
abstract class Library:RoomDatabase(){
 abstract fun shelf():Shelf
 companion object {
  @Volatile private var singleton:Library?=null
  fun get(c:Context)= singleton ?: synchronized(this){
   singleton ?: Room.databaseBuilder(c.applicationContext,Library::class.java,"shelf.db").build().also{singleton=it}
  }
 }
}

val paperOnly=androidx.datastore.preferences.core.booleanPreferencesKey("paperOnly")
val smartTrim=androidx.datastore.preferences.core.booleanPreferencesKey("smartTrim")
