package az.velum

import android.view.MotionEvent
import android.view.View
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.viewinterop.AndroidView
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.*

private val fingerInput=booleanPreferencesKey("penFinger")
private val penLevel=intPreferencesKey("penLevel")
private val deviceFallback=booleanPreferencesKey("penFallback")
private val penColor=intPreferencesKey("penColor")
private val penWeight=intPreferencesKey("penWeight")
private val shades=listOf(0xff202126.toInt(),0xff1e52ae.toInt(),0xffa5243c.toInt(),0xff147465.toInt(),0xff733c9a.toInt())
private val names=listOf(R.string.graphite,R.string.ocean,R.string.cherry,R.string.forest,R.string.plum)

class PenSession(val book:String,private val dao:Shelf){
 private data class Edit(val batch:List<PenLine>,val add:Boolean)
 private val undo=mutableStateListOf<Edit>()
 private val redo=mutableStateListOf<Edit>()
 var lines by mutableStateOf(emptyList<PenLine>())
  private set
 var ready by mutableStateOf(false)
  private set
 suspend fun load(pages:List<Int>){
  lines=writes.async{dao.lines(book,pages)}.await()
  ready=true
 }
 val canUndo get()=undo.isNotEmpty()
 val canRedo get()=redo.isNotEmpty()
 private fun apply(batch:List<PenLine>,add:Boolean){
  lines=if(add)(lines+batch).sortedBy{it.created} else lines-batch.toSet()
  writes.launch{if(add)dao.storeLines(batch) else dao.deleteLines(batch)}
 }
 fun change(batch:List<PenLine>,add:Boolean){
  apply(batch,add);redo.clear();undo.add(Edit(batch,add))
 }
 fun step(back:Boolean){
  val from=if(back)undo else redo
  if(from.isEmpty())return
  val e=from.removeAt(from.lastIndex)
  apply(e.batch,if(back)!e.add else e.add)
  (if(back)redo else undo).add(e)
 }
}

@Composable fun MainActivity.PenDesk(session:PenSession,sheet:Sheet,opt:Preferences,finish:()->Unit){
 var surface by remember{mutableStateOf<PenView?>(null)}
 var erase by remember{mutableStateOf(false)}
 var top by remember{mutableStateOf(true)}
 var testing by remember{mutableStateOf(false)}
 var settings by remember{mutableStateOf(false)}
 var route by remember{mutableIntStateOf(R.string.pen_wait)}
 val gearLabel=s(R.string.settings)
 val color=(opt[penColor]?:1).coerceIn(shades.indices)
 val width=(opt[penWeight]?:1).coerceIn(0,2)
 val level=(opt[penLevel]?:1).coerceIn(0,3)
 val tools=PenTools(shades[color],listOf(1.2f,2.25f,4.4f)[width],erase,opt[fingerInput]==true,
  if(opt[haptic]==false)0 else level,opt[deviceFallback]!=false)
 Box(Modifier.fillMaxSize()){
  key(sheet){
   AndroidView(factory={PenView(it,sheet,session).also{v->surface=v}},
    modifier=Modifier.fillMaxSize(),update={v->
     v.tools=tools
     v.route={route=it}
    })
  }
  Surface(Modifier.align(if(top)Alignment.TopCenter else Alignment.BottomCenter)
   .safeDrawingPadding().padding(4.dp).widthIn(max=560.dp),shape=RoundedCornerShape(18.dp),
   color=ivory,shadowElevation=6.dp){
   Column(horizontalAlignment=Alignment.CenterHorizontally){
    Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
     val undo=s(R.string.pen_undo);val redo=s(R.string.pen_redo);val move=s(R.string.move_palette)
     IconButton({session.step(true);surface?.refresh()},Modifier.semantics{contentDescription=undo},enabled=session.canUndo){Text("↶",fontSize=24.sp)}
     IconButton({session.step(false);surface?.refresh()},Modifier.semantics{contentDescription=redo},enabled=session.canRedo){Text("↷",fontSize=24.sp)}
     FilterChip(erase,{erase=!erase},{Text(s(R.string.rubber))})
     IconButton({settings=true}){Text("⚙",fontSize=21.sp,modifier=Modifier.semantics{contentDescription=gearLabel})}
     IconButton({top=!top},Modifier.semantics{contentDescription=move}){Text(if(top)"↓" else "↑",fontSize=20.sp)}
     Action(R.string.finish_ink,finish)
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),verticalAlignment=Alignment.CenterVertically){
     shades.forEachIndexed{i,c->
      val label=s(names[i])
      IconButton({set(penColor,i);erase=false},Modifier.semantics{contentDescription=label;selected=i==color && !erase}){
       Box(Modifier.size(28.dp).background(Color(c),CircleShape),contentAlignment=Alignment.Center){
        if(i==color && !erase)Text("✓",color=Color.White)
       }
      }
     }
     val sizeLabel=s(R.string.nib)
     IconButton({set(penWeight,(width+1)%3);erase=false},Modifier.semantics{contentDescription="$sizeLabel ${width+1}/3"}){
      Box(Modifier.size((7+width*5).dp).background(ink,CircleShape))
     }
    }
    Text(s(if(tools.strength==0)R.string.pen_quiet else route),fontSize=12.sp,color=wood,
     modifier=Modifier.padding(start=10.dp,end=10.dp,bottom=5.dp))
   }
  }
 }
 if(testing){
  var result by remember{mutableIntStateOf(R.string.detect_wait)}
  AlertDialog(onDismissRequest={testing=false},title={Text(s(R.string.detect_title))},text={
   Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)){
    Text(s(R.string.detect_help))
    Box(Modifier.fillMaxWidth().height(100.dp).background(ivory,RoundedCornerShape(16.dp))
      .border(1.dp,wood,RoundedCornerShape(16.dp)),contentAlignment=Alignment.Center){
     Text(s(R.string.detect_here),color=wood)
     AndroidView(factory={context->object:View(context){
      override fun onTouchEvent(event:MotionEvent):Boolean{
       if(event.actionMasked==MotionEvent.ACTION_DOWN){
        parent?.requestDisallowInterceptTouchEvent(true)
        result=penSignal(event.getToolType(0),event.buttonState)
       }else if(event.actionMasked==MotionEvent.ACTION_MOVE && event.getToolType(0)==MotionEvent.TOOL_TYPE_ERASER){
        result=R.string.detect_rear
       }
       return true
      }
     }},modifier=Modifier.matchParentSize())
    }
    Text(s(result),style=MaterialTheme.typography.bodyMedium)
   }
  },dismissButton={Action(R.string.detect_clear){result=R.string.detect_wait}},
    confirmButton={Action(R.string.ok){testing=false}})
 }else if(settings)AlertDialog(onDismissRequest={settings=false},title={Text(s(R.string.hand))},text={
  Column(Modifier.verticalScroll(rememberScrollState())){
   Action(R.string.detect_title){testing=true}
   Text(s(R.string.pen_help))
   Toggle(R.string.fingers,tools.fingers){set(fingerInput,it)}
   HorizontalDivider()
   Text(s(R.string.pen_feedback),style=MaterialTheme.typography.titleMedium)
   Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
    listOf(R.string.pen_off,R.string.soft,R.string.normal,R.string.strong).forEachIndexed{i,res->
     FilterChip(i==level,{set(penLevel,i);route=R.string.pen_wait},{Text(s(res))})
    }
   }
   if(opt[haptic]==false)Text(s(R.string.pen_master))
   Toggle(R.string.pen_fallback,tools.fallback){set(deviceFallback,it);route=R.string.pen_wait}
   Text(s(R.string.pen_limit),style=MaterialTheme.typography.bodySmall)
  }
 },confirmButton={Action(R.string.ok){settings=false}})
}
