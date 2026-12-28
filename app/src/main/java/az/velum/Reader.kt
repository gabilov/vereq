package az.velum

import android.animation.ValueAnimator
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.input.pointer.*
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.datastore.preferences.core.Preferences
import kotlinx.coroutines.*
import kotlin.math.*

@Composable fun MainActivity.Reader(b:Book,opt:Preferences,opening:Boolean,onPrepared:()->Unit,save:(Book)->Unit,back:()->Unit,link:()->Unit){
 val audio=remember{Audio(applicationContext)}
 val touch=remember{TouchFeedback(applicationContext)}
 val feedback by rememberUpdatedState(feedbackOptions(opt))
 DisposableEffect(Unit){
  val oldStream=volumeControlStream
  volumeControlStream=android.media.AudioManager.STREAM_MUSIC
  onDispose{volumeControlStream=oldStream}
 }
 DisposableEffect(audio){onDispose{audio.close()}}
 LaunchedEffect(opt){audio.apply(opt)}
 val focus=opt[paperOnly]!=false
 val trim=opt[smartTrim]!=false
 val environment=if(focus)5 else opt[scene] ?: 0
 val dao=remember{Library.get(this).shelf()}
 val marks by remember{dao.marks(b.id)}.collectAsState(emptyList())
 val highlights by remember(b.id){dao.highlights(b.id)}.collectAsState(emptyList())
 val latestInk by rememberUpdatedState(highlights)
 val byPage=remember(highlights){highlights.groupBy{it.page}}
 var writing by remember{mutableStateOf(false)}
 var marking by remember{mutableStateOf(false)}
 var editing by remember{mutableStateOf<Highlight?>(null)}
 var chrome by remember{mutableStateOf(false)}
 var panel by remember{mutableIntStateOf(0)}
 var error by remember{mutableIntStateOf(0)}
 var doc by remember{mutableStateOf<Document?>(null)}
 var attempt by remember{mutableIntStateOf(0)}
 LaunchedEffect(attempt){
  var opened:Document?=null
  try{
   withContext(Dispatchers.IO){opened=Pages(applicationContext,b)}
   document=opened;doc=opened
   awaitCancellation()
  }catch(e:CancellationException){throw e}
  catch(e:Exception){error=(e as? Problem)?.msg ?: R.string.access}
  finally{document=null;doc=null;opened?.let{writes.launch{it.close()}}}
 }
 DisposableEffect(Unit){onDispose{bars(false);brightness(-1f)}}
 DisposableEffect(chrome,focus){
  val insets=androidx.core.view.WindowCompat.getInsetsController(window,window.decorView)
  insets.isAppearanceLightStatusBars=chrome || focus
  insets.isAppearanceLightNavigationBars=chrome || focus
  bars(!chrome)
  onDispose{insets.isAppearanceLightStatusBars=false;insets.isAppearanceLightNavigationBars=false}
 }
 LaunchedEffect(opt[light]){brightness(opt[light] ?: -1f)}
 val mark=marks.find{it.page==b.page} ?: Mark(b.id,b.page)
 fun update(m:Mark){writes.launch{dao.save(m)}}
 val latest by rememberUpdatedState(b)
 fun jump(p:Int){if(p in 0 until b.pages)save(latest.copy(page=p,recent=System.currentTimeMillis()))}
 BackHandler(chrome){chrome=false}
 BackHandler(writing){writing=false}
 BackHandler(marking){marking=false}
 BoxWithConstraints(Modifier.fillMaxSize()){
  val landscape=isLandscape(constraints.maxWidth,constraints.maxHeight)
  // A manual close-up lasts only until rotation or leaving this book.
  var fitWidth by remember(b.id,landscape){mutableStateOf(false)}
  val spread=landscape && !fitWidth
  if(focus)Box(Modifier.fillMaxSize().background(Color.White)) else Scene(environment,Modifier.fillMaxSize())
  val margin=when(environment){5->0;1,2,3->14;else->10}
  BoxWithConstraints(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)){
   val w=constraints.maxWidth;val h=constraints.maxHeight
   val d=doc
   if(d!=null && w>0 && h>0)key(w,h,d,fitWidth,b.crop,spread,b.rtl,focus,trim){
    var zoom by remember(b.page){mutableFloatStateOf(1f)}
    var x by remember(b.page){mutableFloatStateOf(0f)}
    var y by remember(b.page){mutableFloatStateOf(if(fitWidth)1f else 0f)}
    val nearby=remember(b.page,spread,b.pages){
     listOfNotNull(b.page,step(b.page,b.pages,spread,-1),step(b.page,b.pages,spread,1))
      .flatMap{group(it,b.pages,spread)}.distinct()
    }
    val pen=remember(b.id,nearby){PenSession(b.id,dao)}
    LaunchedEffect(pen){pen.load(nearby)}
    fun linesFor(page:Int):List<PenLine>{
     if(writing)return emptyList()
     val group=group(page,b.pages,spread)
     return pen.lines.filter{it.page in group}
    }
    fun inkFor(page:Int)=group(page,b.pages,spread,b.rtl).flatMap{byPage[it].orEmpty()}
    val frame=Frame(b.page,w,h,spread,b.rtl,b.crop,fitWidth,zoom,x,y,with(androidx.compose.ui.platform.LocalDensity.current){(if(focus && spread)10 else margin).dp.roundToPx()},focus,trim,inkFor(b.page),linesFor(b.page))
    val turn=remember(b.page){Turn()}
    var shown by remember{mutableStateOf<Pair<Frame,Sheet>?>(null)}
    var target by remember(b.page){mutableStateOf<Sheet?>(null)}
    var direction by remember{mutableIntStateOf(1)}
    val scope=rememberCoroutineScope()
    var glFailed by remember{mutableStateOf(false)}
    val simple=glFailed || opt[reduced]==true || !ValueAnimator.areAnimatorsEnabled()
    var renderer by remember{mutableStateOf<CurlView?>(null)}
    val next=step(b.page,b.pages,spread,turn.dir)
    val current=shown?.second
    fun destination(p:Int)=frame.copy(page=p,highlights=inkFor(p),lines=linesFor(p),zoom=1f,x=0f,y=if(fitWidth)1f else 0f)
    LaunchedEffect(frame){
     try{
      val image=d.draw(frame)
      if(opening)withContext(Dispatchers.Default){image.bitmap.prepareToDraw()}
      shown=frame to image
      if(opening)onPrepared()
     }catch(e:CancellationException){throw e}
     catch(e:Exception){if(shown?.first!=frame)error=R.string.broken}
    }
    // Do not restart the first PDF render when the GL surface is attached.
    LaunchedEffect(frame,shown,opening,renderer,byPage,writing,pen.ready){
     if(writing || opening || zoom!=1f || shown?.first!=frame || current==null)return@LaunchedEffect
     try{
      renderer?.prepare(current.bitmap)
      for(dir in listOf(direction,-direction)){
       yield()
       step(b.page,b.pages,spread,dir)?.let{
        val neighbor=d.draw(destination(it))
        renderer?.prepare(neighbor.bitmap)
       }
      }
     }catch(e:CancellationException){throw e}
     catch(e:Exception){if(shown?.first!=frame)error=R.string.broken}
    }
    val busy=turn.phase!=Phase.Idle
    LaunchedEffect(busy,turn.dir,b.page){
     target=null
     if(busy && next!=null)try{target=d.draw(destination(next))}
     catch(e:CancellationException){throw e}
     catch(e:Exception){turn.reset();error=R.string.broken}
    }
    LaunchedEffect(turn,turn.phase,target,simple,renderer){
     val phase=turn.phase
     val gl=renderer
     val dest=target
     val commit=phase==Phase.Forward
     if(phase==Phase.Idle){gl?.clearFold();return@LaunchedEffect}
     if(phase==Phase.Return && (!turn.ready || simple)){
      gl?.clearFold();turn.reset();return@LaunchedEffect
     }
     if(dest==null || current==null)return@LaunchedEffect
     if(!simple){
      if(gl==null)return@LaunchedEffect
      val sign=if(b.rtl)-turn.dir else turn.dir
      val ticket=turn.first
      val draw={x:Float,y:Float,final:Boolean->
       gl.drawFold(Fold(current,dest,sign,turn.fromTop,spread,x,y,turn,environment==4,ticket,final))
      }
      if(phase==Phase.Drag)turn.drag(draw)
      else turn.settle(commit,draw)
     }else if(phase==Phase.Drag)return@LaunchedEffect
     if(phase!=turn.phase)return@LaunchedEffect
     if(commit && next!=null){
      direction=turn.dir
      shown=destination(next) to dest
      jump(next)
      if(feedback.paper>0f)audio.turn()
      touch.pulse(feedback.strength)
     }
     gl?.clearFold()
     turn.reset()
    }
    val readyForInput by rememberUpdatedState(shown?.first?.page==b.page)
    fun start(dir:Int,auto:Boolean,fromTop:Boolean=false){
     if(writing || marking || turn.phase!=Phase.Idle || !readyForInput || step(b.page,b.pages,spread,dir)==null)return
     turn.fromTop=fromTop
     turn.dir=dir;turn.phase=if(auto)Phase.Forward else Phase.Drag
    }
    val nextLabel=s(R.string.next);val prevLabel=s(R.string.prev);val controlLabel=s(R.string.controls)
    val sheetState by rememberUpdatedState(current)
    val turnSign=if(b.rtl)-1 else 1
    val earSize=with(androidx.compose.ui.platform.LocalDensity.current){48.dp.roundToPx()}
    val ear=current?.let{
     val edge=if(b.rtl)it.area.left else it.area.right
     IntOffset(((edge*w/it.bitmap.width).roundToInt()-if(b.rtl)0 else earSize).coerceIn(0,max(0,w-earSize)),
      (it.area.top*h/it.bitmap.height).roundToInt().coerceIn(0,max(0,h-earSize)))
    }
    val liveEar by rememberUpdatedState(ear)
    val toggleFold by rememberUpdatedState({update(mark.copy(folded=!mark.folded))})
    Box(Modifier.fillMaxSize().semantics{
     contentDescription=controlLabel+" ${b.page+1} / ${b.pages}"
     onClick{chrome=!chrome;true}
     customActions=listOf(CustomAccessibilityAction(nextLabel){start(1,true);true},CustomAccessibilityAction(prevLabel){start(-1,true);true})
    }.pointerInput(b.page,writing){
     if(writing)return@pointerInput
     var pending:Job?=null
     var lastTap=0L
     awaitEachGesture{
      val down=awaitFirstDown()
      if(turn.phase!=Phase.Idle)return@awaitEachGesture
      val hitEar=liveEar?.let{
       down.position.x-it.x in 0f..earSize.toFloat() && down.position.y-it.y in 0f..earSize.toFloat()
      }==true
      val fromTop=hitEar || sheetState?.let{
       val a=it.area
       upperCorner(down.position.x,down.position.y,a.left*w/it.bitmap.width,a.top*h/it.bitmap.height,
        a.right*w/it.bitmap.width,a.bottom*h/it.bitmap.height)
      }==true
      if(hitEar)pending?.cancel()
      val tracker=VelocityTracker()
      tracker.addPosition(down.uptimeMillis,down.position)
      var multi=false;var moved=false;var canceled=false
      val leaf=sheetState?.let{w*leafWidth(it.area.left,it.area.right,it.bitmap.width.toFloat(),spread)/it.bitmap.width} ?: w.toFloat()
      var sign=1
      var event:PointerEvent
      do{
       event=awaitPointerEvent()
       val point=event.changes.first()
       if(event.changes.any{it.isConsumed}){canceled=true;break}
       val delta=point.position-down.position
       tracker.addPosition(point.uptimeMillis,point.position)
       if(event.changes.size>1){multi=true;turn.reset();pending?.cancel()}
       if(delta.getDistance()>viewConfiguration.touchSlop){moved=true;pending?.cancel()}
       if(multi || zoom>1.001f || (fitWidth && abs(delta.y)>abs(delta.x) && turn.phase==Phase.Idle)){
        val prev=zoom
        zoom=(zoom*event.calculateZoom()).coerceIn(1f,6f)
        val pan=event.calculatePan()
        val sheet=sheetState
        if(sheet!=null){
         val mx=sheet.maxX; val my=sheet.maxY
         if(mx>0)x=(x+pan.x/mx).coerceIn(-1f,1f)
         if(my>0)y=(y+pan.y/my).coerceIn(-1f,1f)
        }
        if(zoom==1f && prev>1f){x=0f;y=if(fitWidth)1f else 0f}
       }else if(moved && !multi){
        if(turn.phase==Phase.Idle && (fromTop || down.position.y>h*.45f) && abs(delta.x)>viewConfiguration.touchSlop){
         sign=if(down.position.x>w*.5f)1 else -1
         start(sign*turnSign,false,fromTop)
        }
        if(turn.phase==Phase.Drag){
         val dx=(-sign*delta.x/leaf.coerceAtLeast(1f)).coerceIn(0f,1.98f)
         turn.move(dx,cornerTilt(delta.y,leaf,dx,fromTop))
        }
       }
       event.changes.forEach{it.consume()}
      }while(event.changes.any{it.pressed})
      if(turn.phase==Phase.Drag){
       val speed=-sign*tracker.calculateVelocity().x/(leaf*if(spread)2f else 1f)
       turn.speed=speed*(if(spread)2f else 1f)
       turn.phase=if(finishTurn(turn.distance*(if(spread).5f else 1f),speed,canceled))Phase.Forward else Phase.Return
      }else if(!moved && !multi && !canceled){
       if(hitEar){
        lastTap=0L
        toggleFold()
       }else if(down.uptimeMillis-lastTap<300 && pending?.isActive==true){
        pending?.cancel();zoom=if(zoom>1f)1f else 2.5f
        val px=down.position.x/(if(spread)w/2f else w.toFloat())
        x=if(zoom>1f)(1-2*(px%1f)).coerceIn(-1f,1f) else 0f
        y=if(zoom>1f)(1-2*down.position.y/h).coerceIn(-1f,1f) else if(fitWidth)1f else 0f
       }else{
        lastTap=down.uptimeMillis
        pending=scope.launch{
         delay(290)
         if(latest.page!=b.page)return@launch
         val pos=down.position.x/w
         val py=down.position.y/h
         val map=sheetState?.maps?.firstOrNull{it.visible.contains(pos,py)}
         if(map!=null){
          val hit=latestInk.lastOrNull{it.page==map.page && map.pdfX(pos) in it.x0..it.x1 && map.pdfY(py) in it.y0..it.y1}
          if(hit!=null){editing=hit;return@launch}
         }
         if(zoom>1f || pos in .23f.. .77f)chrome=!chrome else start(if(pos>.5f)turnSign else -turnSign,true,fromTop)
        }
       }
      }
     }
    },contentAlignment=Alignment.Center){
     if(current==null)CircularProgressIndicator(color=ivory) else {
      val destination=target
      val curling=!simple && busy && destination!=null
      PageBlock(if(curling && turn.ready)destination else current,b,spread,turn,zoom==1f && (environment!=5 && !fitWidth || focus && spread))
      Image(current.bitmap.asImageBitmap(),null,Modifier.fillMaxSize().graphicsLayer{
       alpha=if(curling && turn.ready)0f else 1f
      },contentScale=androidx.compose.ui.layout.ContentScale.FillBounds,filterQuality=if(current.bitmap.width==w && current.bitmap.height==h)FilterQuality.None else FilterQuality.High,colorFilter=if(environment==4)ColorFilter.tint(Color(0xffffefcb),BlendMode.Modulate) else null)
      if(spread && zoom==1f && (!curling || !turn.ready))Gutter(current)
      Box(Modifier.fillMaxSize()){
      if(!simple && !opening){
       LaunchedEffect(turn,curling){
        if(curling){delay(4500);if(!turn.ready)glFailed=true}
       }
       androidx.compose.ui.viewinterop.AndroidView(
        factory={CurlView(it){glFailed=true}.also{v->renderer=v}},
        modifier=Modifier.fillMaxSize().graphicsLayer{alpha=if(curling && turn.ready)1f else .0001f},
        onRelease={it.dispose();if(renderer===it)renderer=null},update={})
      }
      }
     }
    }
    val foldLabel=s(if(mark.folded)R.string.unfold else R.string.fold)
    if(ear!=null){
     val folded=mark.folded
     val amount by animateFloatAsState(if(folded)1f else 0f,
      animationSpec=if(simple)snap() else tween(245),label="dogear")
     Box(Modifier.graphicsLayer{alpha=if(busy)0f else 1f}
      .offset{ear}.size(48.dp).semantics{
       contentDescription=foldLabel
       role=Role.Button
       if(!busy)onClick{toggleFold();true} else disabled()
      }){
      Box(Modifier.fillMaxSize()){
       Canvas(Modifier.align(if(b.rtl)Alignment.TopStart else Alignment.TopEnd)
        .size(29.dp).graphicsLayer{scaleX=if(b.rtl)-1f else 1f}){
        val extent=(15f+11f*amount).dp.toPx()
        val start=size.width-extent
        val paper=Path().apply{
         moveTo(start,0f)
         lineTo(size.width-extent*amount,extent*amount)
         lineTo(size.width,extent)
         close()
        }
        if(amount>.5f){
         val shadow=Path().apply{
          moveTo(start,0f);lineTo(start-2.dp.toPx(),extent+3.dp.toPx());lineTo(size.width,extent);close()
         }
         drawPath(shadow,Color.Black.copy((amount-.5f)*.39f))
        }
        drawPath(paper,Brush.linearGradient(
         if(amount>.5f)listOf(Color(0xff755532),gold,ivory,Color(0xffc19355)) else listOf(wood.copy(.25f),brass.copy(.64f)),
         Offset(start,extent),Offset(size.width,0f)))
        drawLine(ivory,Offset(start,0f),Offset(size.width,extent),.85.dp.toPx())
       }
      }
     }
    }
    if(writing && current!=null && pen.ready && shown?.first==frame){
     PenDesk(pen,current,opt){writing=false}
    }
    if(marking && current!=null)MarkerLayer(b.id,current,highlights,{editing=it},{marking=false})
    if(chrome){
     Surface(Modifier.align(Alignment.TopCenter).fillMaxWidth(),color=ivory){
      Row(Modifier.statusBarsPadding().horizontalScroll(rememberScrollState())){
       Action(R.string.back,back)
       Action(R.string.hand){if(!busy && current!=null){chrome=false;writing=true}}
       Action(R.string.marker){if(!busy){chrome=false;marking=true}}
       if(landscape && fitWidth){
        Action(R.string.open_spread){fitWidth=false;chrome=false}
       }else Action(if(fitWidth)R.string.normal_print else R.string.big_print){fitWidth=!fitWidth;chrome=false}
       Action(R.string.settings){panel=1}
       Action(R.string.marks){panel=2}
       Action(R.string.audio_short){panel=4}
       Action(R.string.original){set(scene,5);set(smartTrim,false);fitWidth=false;save(b.copy(crop=0f));zoom=1f;x=0f;y=0f}
       Action(R.string.close){chrome=false}
      }
     }
     Surface(Modifier.align(Alignment.BottomCenter).fillMaxWidth(),color=ivory){
      Column(Modifier.navigationBarsPadding().padding(horizontal=12.dp)){
       var scrub by remember(b.page){mutableFloatStateOf(b.page.toFloat())}
       var sliding by remember{mutableStateOf(false)}
       if(sliding){
        val preview by produceState<Sheet?>(null,scrub.roundToInt()){
         delay(85);value=runCatching{d.draw(Frame(scrub.roundToInt(),180,240))}.getOrNull()
        }
        preview?.let{Image(it.bitmap.asImageBitmap(),null,Modifier.height(90.dp).align(Alignment.CenterHorizontally))}
       }
       if(b.pages>1)Slider(scrub,{sliding=true;scrub=it},valueRange=0f..(b.pages-1).toFloat(),onValueChangeFinished={sliding=false;jump(scrub.roundToInt())})
       Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.SpaceBetween){
        Action(R.string.prev){start(-1,true)}
        TextButton({panel=3}){Text(pageCounter(scrub.roundToInt(),b.pages,spread))}
        Action(R.string.next){start(1,true)}
       }
      }
     }
    }
   }
  }
 if(panel!=0)Dialog({panel=0}){
  Surface(shape=RoundedCornerShape(18.dp)){Column(Modifier.padding(18.dp)){
   key(panel){Column(Modifier.weight(1f,fill=false).verticalScroll(rememberScrollState())){
   when(panel){
    1->{
     Toggle(R.string.paper_only,focus){set(paperOnly,it)}
     Text(s(R.string.paper_hint),style=MaterialTheme.typography.bodySmall)
     Toggle(R.string.smart_trim,trim && b.crop==0f){set(smartTrim,it);if(it)save(b.copy(crop=0f))}
     OutlinedButton({panel=4},Modifier.fillMaxWidth()){Text(s(R.string.feedback))}
     Environment(opt)
     Row{
      FilterChip(!fitWidth,{fitWidth=false},{Text(s(R.string.fit))})
      FilterChip(fitWidth,{fitWidth=true},{Text(s(R.string.width))})
     }
     Text(s(R.string.spread),style=MaterialTheme.typography.bodySmall)
     Toggle(R.string.rtl,b.rtl){save(b.copy(rtl=it))}
     Text(s(R.string.crop)+" ${(b.crop*100).roundToInt()}%")
     Slider(b.crop,{save(b.copy(crop=it))},valueRange=0f.. .22f)
     Action(R.string.reset){fitWidth=false;save(b.copy(crop=0f))}
     Toggle(R.string.motion,opt[reduced]==true){set(reduced,it)}
     TextButton({set(english,opt[english]!=true)}){Text("AZ / EN")}
    }
    4->FeedbackPanel(opt,audio,touch)
    2->{
     var text by remember{mutableStateOf(mark.note)}
     OutlinedTextField(text,{text=it},label={Text(s(R.string.note)+" ${b.page+1}")})
     Action(R.string.save){update(mark.copy(note=text));panel=0}
     val handPages by remember(b.id){dao.writtenPages(b.id)}.collectAsState(emptyList())
     if(handPages.isNotEmpty()){
      Text(s(R.string.written),style=MaterialTheme.typography.titleMedium)
      Row(Modifier.horizontalScroll(rememberScrollState())){
       handPages.forEach{p->TextButton({jump(p);panel=0;chrome=false}){Text("${p+1}")}}
      }
     }
     var searchNotes by remember{mutableStateOf("")}
     if(highlights.isNotEmpty() || marks.isNotEmpty())OutlinedTextField(searchNotes,{searchNotes=it},singleLine=true,label={Text(s(R.string.find_note))})
     InkIndex(highlights.filter{it.note.contains(searchNotes,true)},{jump(it);panel=0;chrome=false},{editing=it})
     marks.filter{(it.folded||it.note.isNotBlank()) && it.note.contains(searchNotes,true)}.forEach{m->
      TextButton({jump(m.page);panel=0}){Text((if(m.folded)"◢ " else "")+"${m.page+1}  "+m.note)}
     }
    }
    3->{
     var page by remember{mutableStateOf("")}
     OutlinedTextField(page,{page=it.filter(Char::isDigit)},label={Text(s(R.string.page)+" 1–"+b.pages)},keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
     Button({jump(page.toInt()-1);panel=0},enabled=(page.toIntOrNull() ?: 0) in 1..b.pages){Text(s(R.string.goto_page))}
    }
   }
   }}
   Action(R.string.close){panel=0}
  }}
 }
 }
 editing?.let{item->
  InkDialog(item,highlights.any{it.id==item.id},
   {v->writes.launch{dao.save(v)};editing=null},
   {writes.launch{dao.remove(item)};editing=null},{editing=null})
 }
 if(error!=0)AlertDialog(onDismissRequest=back,text={Text(s(error))},confirmButton={Action(R.string.relink,link)},dismissButton={Row{Action(R.string.retry){error=0;attempt++};Action(R.string.back,back)}})
}
