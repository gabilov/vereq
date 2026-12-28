package az.velum

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.layout.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.*
import kotlin.math.*

@Composable fun Cover(b:Book,modifier:Modifier,onReady:(Lift)->Unit){
 val c=LocalContext.current
 val cover by produceState<ImageBitmap?>(null,b.id,b.uri){value=withContext(Dispatchers.IO){
  c.readCover(b.id)?.asImageBitmap()
 }}
 Box(modifier.padding(horizontal=13.dp),contentAlignment=Alignment.BottomCenter){
  cover?.let{bitmap->
   Image(bitmap,b.title,Modifier.aspectRatio(bitmap.width.toFloat()/bitmap.height,matchHeightConstraintsFirst=true)
    .onGloballyPositioned{coords->onReady(Lift(Rect(coords.positionInRoot(),coords.size.toSize()),bitmap))}
    .drawBehind{
     val h=12.dp.toPx()
     drawOval(Brush.radialGradient(listOf(Color.Black.copy(.84f),Color.Transparent),Offset(size.width/2,size.height),size.width*.68f),
      Offset(-size.width*.16f,size.height-h/2),Size(size.width*1.36f,h))
     drawRect(Brush.horizontalGradient(listOf(Color(0xff48240f).copy(.44f),Color.Transparent),size.width,size.width+h*2),
      Offset(size.width,h*.5f),Size(h*2,size.height-h*.5f))
    }.drawBinding(b.pages),contentScale=ContentScale.Fit)
  } ?: Box(Modifier.fillMaxHeight(.96f).aspectRatio(.66f).background(stain.copy(.78f)).drawBinding(b.pages),contentAlignment=Alignment.Center){
   Text("V",color=linen,fontFamily=FontFamily.Serif,fontSize=24.sp)
  }
 }
}
private val linen=Color(0xfffff5df)

@Composable fun MainActivity.LibraryScreen(books:List<Book>,opt:Preferences,add:()->Unit,open:(Book)->Unit,
 lift:(Lift?)->Unit,save:(Book)->Unit,remove:(Book)->Unit,link:(Book)->Unit,
 foreground:Boolean,flying:String?,reposition:(Lift)->Unit){
 val context=LocalContext.current
 val oak by produceState<ImageBitmap?>(null){
  value=withContext(Dispatchers.IO){BitmapFactory.decodeResource(context.resources,R.drawable.oak,BitmapFactory.Options().apply{inSampleSize=2})?.asImageBitmap()}
 }
 val motion=opt[reduced]!=true && android.animation.ValueAnimator.areAnimatorsEnabled()
 val places=remember{mutableMapOf<String,Lift>()}
 val editLabel=s(R.string.edit)
 var query by rememberSaveable{mutableStateOf("")}
 var filter by rememberSaveable{mutableIntStateOf(-1)}
 var alpha by rememberSaveable{mutableStateOf(false)}
 val list=opt[compact]==true
 var selected by rememberSaveable{mutableStateOf<String?>(null)}
 val versions=remember{mutableStateMapOf<String,Int>()}
 val shown=books.filter{(filter<0 || it.status==filter)&&it.title.contains(query,true)}.let{if(alpha)it.sortedBy{b->b.title.lowercase()}else it}
 val daylight=rememberDaylight(motion,foreground && flying==null && selected==null)
 val focus=LocalFocusManager.current
 Box(Modifier.fillMaxSize().background(stain).safeDrawingPadding()){
  Cabinet(oak,Modifier.fillMaxSize())
  CabinetLight(daylight,Modifier.fillMaxSize())
  BoxWithConstraints(Modifier.fillMaxSize()){
   val columns=if(list)1 else max(1,(maxWidth/158.dp).toInt())
   val rows=shown.chunked(columns)
   val high=(maxWidth/columns*1.04f).coerceIn(160.dp,240.dp)
   val state=rememberLazyListState()
   LazyColumn(Modifier.fillMaxSize(),state){
    item{
     Box(Modifier.fillMaxWidth().padding(horizontal=14.dp).heightIn(min=60.dp),contentAlignment=Alignment.Center){
      Row(Modifier.fillMaxWidth().padding(horizontal=44.dp),verticalAlignment=Alignment.CenterVertically){
       Box(Modifier.weight(1f)){BrassRule()}
       Image(androidx.compose.ui.res.painterResource(R.drawable.fold),null,Modifier.size(48.dp))
       Text(s(R.string.app_name),Modifier.padding(end=12.dp),fontFamily=FontFamily.Serif,fontSize=29.sp,maxLines=1,
        letterSpacing=.6.sp,color=parchment)
       Box(Modifier.weight(1f)){BrassRule()}
      }
      TextButton({set(english,opt[english]!=true)},Modifier.align(Alignment.CenterEnd),
       contentPadding=PaddingValues(8.dp)){Text(if(opt[english]==true)"AZ" else "EN",color=gilt,fontSize=13.sp)}
     }
    }
    if(books.isEmpty()){
     item{
      Box(Modifier.fillMaxWidth().height(276.dp),contentAlignment=Alignment.Center){
       Bay(oak,Modifier.fillMaxSize())
       Daylight(daylight,Modifier.fillMaxSize())
       Column(horizontalAlignment=Alignment.CenterHorizontally){
        Image(androidx.compose.ui.res.painterResource(R.drawable.fold),null,Modifier.size(90.dp))
        Text(s(R.string.empty),color=parchment,fontFamily=FontFamily.Serif,fontSize=23.sp,
         style=MaterialTheme.typography.titleLarge.copy(shadow=Shadow(stain,Offset(1f,2f),6f)))
        Button(add,Modifier.padding(top=16.dp),shape=RoundedCornerShape(8.dp),
         colors=ButtonDefaults.buttonColors(gilt,stain)){Text(s(R.string.add))}
       }
      }
     }
    }else{
     item{
      Row(Modifier.fillMaxWidth().padding(horizontal=21.dp),verticalAlignment=Alignment.CenterVertically){
       val search=s(R.string.search)
       val shape=RoundedCornerShape(8.dp)
       BasicTextField(query,{query=it},Modifier.weight(1f).heightIn(min=48.dp).semantics{contentDescription=search},
        textStyle=MaterialTheme.typography.bodyMedium.copy(color=parchment),singleLine=true,cursorBrush=SolidColor(gilt),
        keyboardOptions=KeyboardOptions(imeAction=ImeAction.Search),keyboardActions=KeyboardActions(onSearch={focus.clearFocus()}),
        decorationBox={field->
         Row(Modifier.padding(vertical=4.dp).background(Color.Black.copy(.22f),shape).border(1.dp,gilt.copy(.44f),shape)
          .padding(horizontal=12.dp),verticalAlignment=Alignment.CenterVertically){
          LibraryIcon(null,gilt)
          Box(Modifier.weight(1f).padding(start=10.dp)){if(query.isEmpty())Text(search,color=parchment.copy(.78f),fontSize=14.sp,maxLines=1);field()}
         }
        })
       Spacer(Modifier.width(10.dp))
       Button(add,shape=shape,colors=ButtonDefaults.buttonColors(gilt,stain),
        contentPadding=PaddingValues(horizontal=14.dp)){Text("+  "+s(R.string.add),fontWeight=FontWeight.SemiBold)}
      }
      Row(Modifier.fillMaxWidth().padding(horizontal=15.dp).horizontalScroll(rememberScrollState()).widthIn(min=maxWidth-30.dp),horizontalArrangement=Arrangement.SpaceEvenly){
       (listOf(R.string.all)+statuses).forEachIndexed{i,id->
        val active=filter==i-1
        TextButton({filter=i-1},contentPadding=PaddingValues(horizontal=8.dp)){
         Text(s(id),fontSize=13.sp,color=if(active)gilt else parchment,fontWeight=if(active)FontWeight.Bold else FontWeight.Normal,
          modifier=Modifier.drawBehind{if(active)drawLine(gilt,Offset(0f,size.height+4.dp.toPx()),Offset(size.width,size.height+4.dp.toPx()),2.dp.toPx(),StrokeCap.Round)})}
       }
      }
      BrassRule()
      Row(Modifier.fillMaxWidth().padding(horizontal=15.dp).horizontalScroll(rememberScrollState()).widthIn(min=maxWidth-30.dp),
       horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
       if(books.first().recent>0 && filter<0 && query.isBlank()){
        val b=books.first()
        TextButton({lift(places[b.id]);open(b)}){Text(s(R.string.resume)+"  ›",color=gilt,fontWeight=FontWeight.SemiBold)}
       }
       Spacer(Modifier.width(12.dp))
       TextButton({alpha=!alpha}){Text(s(if(alpha)R.string.title else R.string.recent),color=parchment,fontSize=13.sp)}
       TextButton({set(compact,!list)}){
        LibraryIcon(!list,gilt)
        Spacer(Modifier.width(6.dp))
        Text(s(if(list)R.string.shelf else R.string.list),color=parchment,fontSize=13.sp)
       }
      }
     }
     items(rows.size){row->
      Box(Modifier.fillMaxWidth()){
       if(!list)Box(Modifier.fillMaxWidth().height((high+22.dp)/.88f)){
        Bay(oak,Modifier.fillMaxSize())
       }
       Row(Modifier.fillMaxWidth().padding(horizontal=14.dp)){
        repeat(columns){col->
         val book=rows[row].getOrNull(col)
         if(book==null)Spacer(Modifier.weight(1f))
         else key(book.id,versions[book.id]){
          DisposableEffect(book.id){onDispose{places.remove(book.id)}}
          val ready:(Lift)->Unit={place->
           places[book.id]=place
           if(flying==book.id)reposition(place)
          }
          val visible=Modifier.graphicsLayer{this.alpha=if(flying==book.id)0f else 1f}
          Column(Modifier.weight(1f).clickable{lift(places[book.id]);open(book)}){
           if(!list){
            Cover(book,Modifier.fillMaxWidth().padding(top=22.dp).height(high).then(visible),ready)
            Spacer(Modifier.height((high+22.dp)*.137f+7.dp))
           }
           Row(Modifier.heightIn(min=if(list)98.dp else 70.dp),verticalAlignment=Alignment.CenterVertically){
            if(list)Cover(book,Modifier.size(82.dp,80.dp).then(visible),ready)
            Column(Modifier.weight(1f).padding(horizontal=5.dp,vertical=4.dp)){
             Text(book.title,Modifier.fillMaxWidth(),fontFamily=FontFamily.Serif,fontWeight=FontWeight.Bold,
              fontSize=16.sp,lineHeight=20.sp,color=parchment,textAlign=if(list)TextAlign.Start else TextAlign.Center)
             if(book.recent>0){
              Canvas(Modifier.fillMaxWidth().padding(horizontal=8.dp).padding(top=7.dp).height(2.dp)){
               drawRect(gilt.copy(.22f))
               drawRect(gilt,size=Size(size.width*(book.page+1)/book.pages,size.height))
              }
             }
             Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically){
              Text("${book.page+1} / ${book.pages}  ·  "+s(statuses[book.status]),Modifier.weight(1f),
               color=parchment.copy(.87f),fontSize=12.sp,lineHeight=16.sp,textAlign=if(list)TextAlign.Start else TextAlign.Center)
              IconButton({selected=book.id}){Text("•••",color=gilt,modifier=Modifier.semantics{contentDescription=editLabel+" "+book.title})}
             }
            }
           }
          }
         }
        }
       }
       if(!list)Daylight(daylight,Modifier.fillMaxWidth().height((high+22.dp)/.88f),row)
      }
      if(list)BrassRule()
     }
    }
   }
  }
 }
 books.firstOrNull{it.id==selected}?.let{b->
  EditBook(b,{selected=null},{versions[b.id]=(versions[b.id]?:0)+1;save(it)},{remove(b)},{link(b)})
 }
}
@Composable private fun EditBook(b:Book,close:()->Unit,save:(Book)->Unit,remove:()->Unit,link:()->Unit){
 val context=LocalContext.current
 val scope=rememberCoroutineScope()
 var title by rememberSaveable{mutableStateOf(b.title)}
 var status by rememberSaveable{mutableIntStateOf(b.status)}
 var confirm by remember{mutableStateOf(false)}
 var working by remember{mutableStateOf(false)}
 var error by remember{mutableStateOf(false)}
 var reset by remember{mutableStateOf(false)}
 var custom by remember{mutableStateOf(false)}
 var draft by remember{mutableStateOf<android.graphics.Bitmap?>(null)}
 var zoom by remember{mutableFloatStateOf(1f)}
 var frame by remember{mutableStateOf(JacketFrame(1f,0f,0f))}
 val preview by produceState<ImageBitmap?>(null,reset){
  val result=withContext(Dispatchers.IO){context.jacket(b.id).exists() to context.readCover(b.id,reset)?.asImageBitmap()}
  custom=result.first
  value=result.second
 }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
  if(uri!=null)scope.launch{
   working=true
   try{
    val image=withContext(Dispatchers.IO){context.pickJacket(uri)}
    zoom=1f
    frame=JacketFrame(1f,0f,0f).move(0f,0f,image.width,image.height,zoom)
    draft=image;reset=false;error=false
   }catch(e:Exception){error=true}finally{working=false}
  }
 }
 AlertDialog(containerColor=linen,onDismissRequest={if(!working)close()},title={Text(s(if(confirm)R.string.remove else R.string.edit))},text={
  if(confirm)Text(s(R.string.warning))else Column(Modifier.verticalScroll(rememberScrollState())){
   val image=draft
   if(image!=null){
    Canvas(Modifier.align(Alignment.CenterHorizontally).size(124.dp,186.dp)
     .pointerInput(image){detectDragGestures{change,delta->
      change.consume()
      frame=frame.move(delta.x*480/size.width,delta.y*720/size.height,image.width,image.height,zoom)
     }}){
     val previewSize=size
     drawContext.canvas.nativeCanvas.apply{
      save();clipRect(0f,0f,previewSize.width,previewSize.height);scale(previewSize.width/480,previewSize.height/720)
      frame.paint(this,image);restore()
     }
    }
    Text(s(R.string.jacket_hint),fontSize=12.sp)
    Slider(zoom,{zoom=it;frame=frame.move(0f,0f,image.width,image.height,it)},valueRange=1f..3f)
   }else preview?.let{Image(it,null,Modifier.align(Alignment.CenterHorizontally).height(120.dp))}
   if(working)LinearProgressIndicator() else {
    Action(R.string.choose_jacket){picker.launch(arrayOf("image/*"))}
    if(image!=null || (custom && !reset))Action(R.string.reset_jacket){draft=null;reset=true;error=false}
   }
   if(error)Text(s(R.string.jacket_error),color=MaterialTheme.colorScheme.error)
   OutlinedTextField(title,{title=it},label={Text(s(R.string.title))})
   statuses.forEachIndexed{i,id->Row(verticalAlignment=Alignment.CenterVertically){RadioButton(i==status,{status=i});Text(s(id))}}
   if(!working){
    Action(R.string.relink){close();link()}
    Action(R.string.remove){confirm=true}
   }
  }
 },confirmButton={if(!working)Action(if(confirm)R.string.remove else R.string.save){
  if(confirm){remove();close()} else scope.launch{
   working=true
   try{
    if(reset || draft!=null)withContext(Dispatchers.IO){context.writeJacket(b.id,draft,frame)}
    save(b.copy(title=title.trim().ifEmpty{b.title},status=status));close()
   }catch(e:Exception){error=true}finally{working=false}
  }
 }},dismissButton={if(!working)Action(R.string.cancel){close()}})
}
