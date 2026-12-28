package az.velum

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

// One small projection shared by the visible bays. The clock advances only
// while the library is visible. No book, toolbar or PDF is recomposed per tick.
@Composable internal fun rememberDaylight(enabled:Boolean,running:Boolean):State<ImageBitmap?> {
 val image=remember(enabled){mutableStateOf<ImageBitmap?>(null)}
 val time=remember{doubleArrayOf(0.0)}
 LaunchedEffect(enabled,running){
  if(!enabled || !running)return@LaunchedEffect
  val field=withContext(Dispatchers.Default){SummerLight()}
  val w=SummerLight.W
  val h=SummerLight.H
  val pool=Array(3){Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888)}
  var slot=0
  var last=0L
  while(isActive){
   val now=withFrameNanos{it}
   if(last!=0L)time[0]+=((now-last)*1e-9).coerceIn(0.0,.1)
   last=now
   val frame=pool[slot]
   slot=(slot+1)%pool.size
   withContext(Dispatchers.Default){
    frame.setPixels(field.render(time[0]),0,w,0,0,w,h)
    frame.prepareToDraw()
   }
   image.value=frame.asImageBitmap()
   // Sleep between updates rather than waking for every high-refresh frame.
   delay((32L-(System.nanoTime()-now)/1_000_000).coerceAtLeast(1L))
  }
 }
 return image
}

@Composable internal fun Daylight(light:State<ImageBitmap?>,modifier:Modifier,row:Int=0){
 Canvas(modifier){
  val rays=light.value?:return@Canvas
  val offset=(row*29)%49
  drawImage(rays,srcOffset=IntOffset(offset,0),srcSize=IntSize(rays.width-offset,rays.height),
   dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),
   filterQuality=FilterQuality.Low,alpha=if(row==0)1f else .79f)
 }
}

// The same canopy illuminates the wood behind the controls and captions.
// Preserve the size of the shadows on taller screens and fade at the rails.
@Composable internal fun CabinetLight(light:State<ImageBitmap?>,modifier:Modifier){
 Canvas(modifier){
  val rays=light.value?:return@Canvas
  val width=size.width.roundToInt().coerceAtLeast(1)
  val bands=(size.height/size.width.coerceAtLeast(1f)*1.28f).roundToInt().coerceIn(1,5)
  for(i in 0 until bands){
   val top=(i*size.height/bands).roundToInt()
   val bottom=((i+1)*size.height/bands).roundToInt()
   val inset=if(i%2==0)0 else 27
   drawImage(rays,srcOffset=IntOffset(inset,0),srcSize=IntSize(rays.width-inset,rays.height),
    dstOffset=IntOffset(0,top),dstSize=IntSize(width,(bottom-top).coerceAtLeast(1)),
    filterQuality=FilterQuality.Low,alpha=.49f)
  }
 }
}
