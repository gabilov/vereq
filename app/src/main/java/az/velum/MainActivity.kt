package az.velum

import android.content.*
import android.content.res.Configuration
import android.net.Uri
import android.os.Bundle
import android.text.format.Formatter
import androidx.activity.*
import androidx.activity.compose.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.*
import androidx.core.view.*
import androidx.datastore.preferences.core.*
import java.util.Locale
import kotlinx.coroutines.*

val LocalLanguage=staticCompositionLocalOf<Context>{error("Missing language context")}
@Composable fun s(@androidx.annotation.StringRes id:Int)=LocalLanguage.current.getString(id)
val ivory=Color(0xFFF6F0E3)
val ink=Color(0xFF25231F)
val brass=Color(0xFFAD854A)
val wood=Color(0xFF38271F)
val statuses=listOf(R.string.later,R.string.now,R.string.done)
val last=stringPreferencesKey("open")
val english=booleanPreferencesKey("en")
val reduced=booleanPreferencesKey("reduce")
val rustle=booleanPreferencesKey("paper")
val haptic=booleanPreferencesKey("haptic")
val ambience=booleanPreferencesKey("ambient")
val volume=floatPreferencesKey("volume")
val light=floatPreferencesKey("brightness")
val scene=intPreferencesKey("environment")
val compact=booleanPreferencesKey("list")
@OptIn(ExperimentalCoroutinesApi::class)
val writes=CoroutineScope(SupervisorJob()+Dispatchers.IO.limitedParallelism(1))

class MainActivity:ComponentActivity(){
 private var incoming by mutableStateOf<List<Uri>>(emptyList())
 private var active by mutableStateOf(false)
 var document:Document?=null
 override fun onStart(){super.onStart();active=true}
 override fun onStop(){active=false;super.onStop()}
 override fun onTrimMemory(level:Int){super.onTrimMemory(level);document?.trim()}
 @Suppress("DEPRECATION")
 private fun receive(i:Intent){
  incoming=when(i.action){
   Intent.ACTION_VIEW->listOfNotNull(i.data)
   Intent.ACTION_SEND->listOfNotNull(i.getParcelableExtra<Uri>(Intent.EXTRA_STREAM))
   Intent.ACTION_SEND_MULTIPLE->i.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM).orEmpty()
   else->emptyList()
  }.filter{it.scheme=="content"}.distinct()
 }
 override fun onNewIntent(intent:Intent){super.onNewIntent(intent);receive(intent)}
 override fun onCreate(savedInstanceState:Bundle?){
  super.onCreate(savedInstanceState)
  enableEdgeToEdge(statusBarStyle=SystemBarStyle.dark(0),navigationBarStyle=SystemBarStyle.dark(0))
  if(savedInstanceState==null)receive(intent)
  setContent {
   val options by prefs.data.collectAsState(null)
   val opt=options ?: return@setContent
   val config=LocalConfiguration.current
   val local=remember(config,opt[english]){
    android.view.ContextThemeWrapper(this@MainActivity,R.style.Vereq).apply{applyOverrideConfiguration(Configuration(config).apply{setLocale(Locale.forLanguageTag(if(opt[english]==true)"en" else "az"))})}
   }
   val atlas by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null){
    value=withContext(Dispatchers.IO){android.graphics.BitmapFactory.decodeResource(resources,R.drawable.rooms)?.asImageBitmap()}
   }
   CompositionLocalProvider(LocalRooms provides atlas,LocalLanguage provides local,LocalContext provides local,LocalConfiguration provides local.resources.configuration){
    MaterialTheme(colorScheme=lightColorScheme(primary=Color(0xff795326),onPrimary=Color.White,
     surface=ivory,onSurface=ink,background=ivory,secondaryContainer=Color(0xffe9d6b2))){
     Home(opt)
    }
   }
  }
 }
 fun <T>set(key:Preferences.Key<T>,v:T){writes.launch{applicationContext.prefs.edit{it[key]=v}}}
 fun bars(hide:Boolean){
  WindowCompat.getInsetsController(window,window.decorView).apply{
   systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
   if(hide)hide(WindowInsetsCompat.Type.systemBars()) else show(WindowInsetsCompat.Type.systemBars())
  }
 }
 fun brightness(value:Float){window.attributes=window.attributes.apply{screenBrightness=value}}
 @Composable fun Home(opt:Preferences){
  val dao=remember{Library.get(this).shelf()}
  val all by remember{dao.books()}.collectAsState(null)
  val books=all ?: return
  var reading by remember{mutableStateOf(books.find{it.id==opt[last]})}
  var old by remember{mutableStateOf<Book?>(null)}
  var sources by remember{mutableStateOf(emptyList<Source>())}
  var error by remember{mutableIntStateOf(0)}
  var copying by remember{mutableStateOf<Job?>(null)}
  var message by remember{mutableStateOf("")}
  var external by remember{mutableStateOf(false)}
  val scope=rememberCoroutineScope()
  val context=LocalContext.current
  fun saveBook(b:Book){writes.launch{dao.save(b)}}
  val shelfState=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
  var shelfOrder by remember{mutableStateOf<List<Book>?>(null)}
  var origin by remember{mutableStateOf<Lift?>(null)}
  val amount=remember{mutableFloatStateOf(0f)}
  val reveal=remember{mutableFloatStateOf(0f)}
  val prepared=remember{mutableStateOf(false)}
  var transition by remember{mutableStateOf<Pair<Book,Boolean>?>(null)}
  fun open(b:Book?){
   val animate=opt[reduced]!=true && android.animation.ValueAnimator.areAnimatorsEnabled() && origin!=null
   if(animate){
    if(b!=null){shelfOrder=books;amount.floatValue=0f;reveal.floatValue=0f;prepared.value=false}
    transition=(b ?: reading)?.let{it to (b!=null)}
   }else{transition=null;origin=null;shelfOrder=null}
   reading=b?.copy(recent=System.currentTimeMillis(),status=if(b.status==0)1 else b.status)
   reading?.let{saveBook(it)}
   set(last,b?.id.orEmpty())
  }
  fun prepare(list:List<Uri>,fromOutside:Boolean){
   external=fromOutside
   scope.launch {
    try{sources=withContext(Dispatchers.IO){list.distinct().map{details(it)}}}
    catch(e:Exception){error=R.string.access}
   }
  }
  val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){prepare(it,false)}
  val link=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){prepare(listOfNotNull(it),false)}
  LaunchedEffect(incoming){
   if(incoming.isNotEmpty()){old=null;prepare(incoming,true);incoming=emptyList()}
  }
  Box(Modifier.fillMaxSize().background(wood)){
   val book=reading ?: transition?.first
   if(book==null || transition!=null){
    shelfState.SaveableStateProvider("library"){
    val ordered=if(transition!=null)shelfOrder ?: books else books
    LibraryScreen(ordered,opt,{old=null;picker.launch(arrayOf("application/pdf"))},::open,{origin=it},::saveBook,
     {writes.launch{erase(it)}},{old=it;link.launch(arrayOf("application/pdf"))},active && sources.isEmpty() && copying==null && error==0,transition?.first?.id, {lift->
       if(transition?.second==false && origin?.rect!=lift.rect)origin=lift
     })
    }
    if(transition!=null)androidx.compose.foundation.Canvas(Modifier.fillMaxSize()){
     drawRect(wood.copy(.54f*stage(amount.floatValue,0f,.48f)))
    }
   }
   if(book!=null){
    BackHandler{if(reading!=null)open(null)}
    if(active)key(book.id,book.uri){
     val lift=if(transition!=null)origin else null
     Box(Modifier.fillMaxSize().bookWindow(lift,{amount.floatValue},{reveal.floatValue})){
      Box(Modifier.fillMaxSize().readerFit(lift,{amount.floatValue},{reveal.floatValue})){
       Reader(book,opt,transition?.second==true,{prepared.value=true},{if(reading!=null){reading=it;saveBook(it)}},{open(null)},{open(null);old=book;link.launch(arrayOf("application/pdf"))})
      }
      if(lift!=null)BoardShadow(lift,book.rtl,{amount.floatValue},{reveal.floatValue})
     }
     if(lift!=null)Opening(lift,book,{amount.floatValue},{reveal.floatValue})
    }
   }
  }
  transition?.let{(_,opening)->
   BlockOpeningTouches()
   LaunchedEffect(transition){
    // A single vsync clock from shelf to page, including a reversal on Back.
    val scale=currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
    val end=if(opening)1f else 0f
    val duration=(if(opening)710f else 520f)*scale
    if(duration>0f){
     var previous=withFrameNanos{it}
     val start=previous
     while(amount.floatValue!=end || reveal.floatValue!=end){
      withFrameNanos{now->
       // Bound a late frame and give a slow PDF a separate soft handoff.
       val delta=(now-previous).coerceIn(0L,25_000_000L)*1e-6f/duration
       previous=now
       amount.floatValue=if(opening)(amount.floatValue+delta).coerceAtMost(1f)
                         else (amount.floatValue-delta).coerceAtLeast(0f)
       reveal.floatValue=revealStep(reveal.floatValue,amount.floatValue,delta,opening,
        prepared.value || now-start>850_000_000L)
      }
     }
    }else {amount.floatValue=end;reveal.floatValue=end}
    transition=null
    if(!opening){origin=null;shelfOrder=null}
   }

  }
  if(sources.isNotEmpty()){
   var offline by remember{mutableStateOf(external || sources.any{!it.local})}
   val items=sources
   AlertDialog(onDismissRequest={sources=emptyList()},title={Text(s(if(old==null)R.string.add else R.string.relink))},text={
    Column(Modifier.verticalScroll(rememberScrollState())){
     items.forEach{Text(it.name+" · "+if(it.bytes<0)s(R.string.unknown) else Formatter.formatFileSize(context,it.bytes))}
     Toggle(R.string.offline,offline){offline=it}
     Text(s(R.string.cost))
    }
   },confirmButton={Button(onClick={
    sources=emptyList()
    val replace=old
    val auto=external
    copying=scope.launch {
     var success:Book?=null
     try{
      for(item in items){
       message=item.name
       try{
        val b=withContext(Dispatchers.IO){add(item,offline,replace){n->
         message=item.name+" · "+Formatter.formatFileSize(context,n)+(if(item.bytes>0)" / "+Formatter.formatFileSize(context,item.bytes) else "")
        }}
        if(success==null)success=b
       }catch(e:CancellationException){throw e}
       catch(e:Problem){error=e.msg;if(auto && e.msg==R.string.duplicate)success=withContext(Dispatchers.IO){dao.find(item.uri.toString())}}
       catch(e:Exception){error=R.string.access}
      }
      if(auto || replace!=null)success?.let{origin=null;open(it)}
     }finally{copying=null}
    }
   }){Text(s(R.string.ok))}},dismissButton={Action(R.string.cancel){sources=emptyList()}})
  }
  copying?.let{job->AlertDialog(onDismissRequest={},text={Column{Text(message);LinearProgressIndicator()}},
   confirmButton={Action(R.string.cancel){job.cancel()}})}
  if(error!=0)AlertDialog(onDismissRequest={error=0},text={Text(s(error))},confirmButton={Action(R.string.ok){error=0}})
 }
}
@Composable fun Action(id:Int,onClick:()->Unit){TextButton(onClick=onClick){Text(s(id))}}
@Composable fun Toggle(id:Int,value:Boolean,onChange:(Boolean)->Unit){
 Row(Modifier.fillMaxWidth().heightIn(min=52.dp),verticalAlignment=Alignment.CenterVertically){
  Text(s(id),Modifier.weight(1f));Switch(value,onChange)
 }
}
