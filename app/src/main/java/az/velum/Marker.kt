package az.velum

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import java.util.UUID
import kotlin.math.*

private val colorNames=listOf(R.string.honey,R.string.rose,R.string.mint,R.string.lilac)

@Composable private fun Palette(selected:Int,pick:(Int)->Unit){
 Row(verticalAlignment=Alignment.CenterVertically){
  markerColors.forEachIndexed{i,tint->
   val label=s(colorNames[i])
   Box(Modifier.size(48.dp).selectable(i==selected,role=Role.RadioButton){pick(i)}
    .semantics{contentDescription=label},contentAlignment=Alignment.Center){
    Box(Modifier.size(32.dp).background(Color(tint),CircleShape)
     .border(if(i==selected)2.dp else 1.dp,if(i==selected)wood else wood.copy(.12f),CircleShape),
     contentAlignment=Alignment.Center){if(i==selected)Text("✓",color=ink)}
   }
  }
 }
}

@Composable fun MarkerLayer(book:String,sheet:Sheet,items:List<Highlight>,edit:(Highlight)->Unit,done:()->Unit){
 var shade by remember{mutableIntStateOf(0)}
 var top by remember{mutableStateOf(true)}
 var hint by remember{mutableStateOf(true)}
 var area by remember(sheet){mutableStateOf<Region?>(null)}
 Box(Modifier.fillMaxSize()){
  Canvas(Modifier.fillMaxSize().pointerInput(sheet,shade,items){
   awaitEachGesture{
    val down=awaitFirstDown()
    down.consume()
    val w=size.width.toFloat();val h=size.height.toFloat()
    val x=down.position.x/w;val y=down.position.y/h
    val map=sheet.maps.firstOrNull{it.visible.contains(x,y)} ?: return@awaitEachGesture
    val a=map.pdfX(x);val b=map.pdfY(y)
    val pad=7.dp.toPx()/h
    var draft:Region?=null
    var cancel=false
    hint=false
    do{
     val e=awaitPointerEvent()
     if(e.changes.size!=1 || e.changes.first().isConsumed){cancel=true;break}
     val p=e.changes.first()
     p.consume()
     if(abs(p.position.x-down.position.x)>viewConfiguration.touchSlop){
      val c=map.pdfX(p.position.x/w)
      val y2=p.position.y/h
      val line=abs(y2-y)<2*pad
      val t=map.pdfY(if(line)y-pad else min(y,y2))
      val bottom=map.pdfY(if(line)y+pad else max(y,y2))
      draft=Region(min(a,c),t,max(a,c),bottom)
      area=map.project(draft)
     }
    }while(p.pressed)
    area=null
    if(!cancel){
     val rect=draft
     if(rect!=null && rect.w>0 && rect.h>0)
      edit(Highlight(UUID.randomUUID().toString(),book,map.page,rect.l,rect.t,rect.r,rect.b,shade))
     else items.lastOrNull{it.page==map.page && a in it.x0..it.x1 && b in it.y0..it.y1}?.let(edit)
    }
   }
  }){
   area?.let{r->drawRect(Color(markerColors[shade]).copy(.48f),Offset(r.l*size.width,r.t*size.height),
    androidx.compose.ui.geometry.Size(r.w*size.width,r.h*size.height))}
  }
  Column(Modifier.align(if(top)Alignment.TopCenter else Alignment.BottomCenter).padding(vertical=6.dp),
   horizontalAlignment=Alignment.CenterHorizontally){
   Surface(shape=RoundedCornerShape(28.dp),color=ivory,shadowElevation=5.dp){
    Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal=4.dp),verticalAlignment=Alignment.CenterVertically){
     Palette(shade){shade=it}
     val label=s(R.string.move_palette)
     IconButton({top=!top;hint=false},Modifier.semantics{contentDescription=label}){Text(if(top)"↓" else "↑",fontSize=22.sp)}
     Action(R.string.finish_ink,done)
    }
   }
   if(hint)Text(s(R.string.marker_hint),Modifier.padding(6.dp).background(ivory,RoundedCornerShape(14.dp)).padding(10.dp),
    color=wood,fontSize=13.sp)
  }
 }
}

@Composable fun InkDialog(item:Highlight,existing:Boolean,save:(Highlight)->Unit,remove:()->Unit,close:()->Unit){
 var shade by remember(item){mutableIntStateOf(item.shade)}
 var note by remember(item){mutableStateOf(item.note)}
 Dialog(close){
  Surface(shape=RoundedCornerShape(24.dp),color=ivory){
   Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp)){
    Text(s(R.string.edit_ink)+" · "+(item.page+1),fontFamily=FontFamily.Serif,fontSize=21.sp,color=wood)
    Palette(shade){shade=it}
    OutlinedTextField(note,{note=it},Modifier.fillMaxWidth(),label={Text(s(R.string.optional_note))},maxLines=5)
    Row(Modifier.fillMaxWidth().padding(top=8.dp),horizontalArrangement=Arrangement.End){
     Action(R.string.cancel,close)
     Button({save(item.copy(shade=shade,note=note.trim()))}){Text(s(R.string.save))}
    }
    if(existing)TextButton(remove){Text(s(R.string.delete_ink),color=Color(0xff953f37))}
   }
  }
 }
}

@Composable fun InkIndex(items:List<Highlight>,jump:(Int)->Unit,edit:(Highlight)->Unit){
 if(items.isEmpty())return
 Text(s(R.string.ink_list),fontFamily=FontFamily.Serif,fontSize=20.sp,modifier=Modifier.padding(vertical=10.dp))
 items.forEach{item->
  Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
   Box(Modifier.size(16.dp).background(Color(markerColors[item.shade]),CircleShape))
   TextButton({jump(item.page)},Modifier.weight(1f)){
    Text("${item.page+1}  "+item.note.ifEmpty{s(colorNames[item.shade])},maxLines=3)
   }
   Action(R.string.edit_ink){edit(item)}
  }
 }
}
