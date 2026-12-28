package az.velum

import android.content.Context
import android.os.*
import android.provider.Settings
import android.view.*
import android.media.AudioAttributes

// Only route to the input device that produced the actual pen event.
// A paired pen is not necessarily exposed as a vibrating InputDevice.
@Suppress("DEPRECATION")
class PenPulse(private val view:View){
 private var motor:Vibrator?=null
 private var last=-1000L
 private var lastX=0f
 private var lastY=0f
 private var level=0
 var route=R.string.pen_wait
  private set
 fun start(e:MotionEvent,stylus:Boolean,strength:Int,allowFallback:Boolean){
  level=strength
  motor=null
  val c=view.context
  if(level==0 || !view.isHapticFeedbackEnabled ||
   Settings.System.getInt(c.contentResolver,Settings.System.HAPTIC_FEEDBACK_ENABLED,1)==0){
   route=R.string.pen_quiet
   return
  }
  val device=if(stylus)e.device else null
  motor=runCatching{device?.let{
   if(Build.VERSION.SDK_INT>=31)it.vibratorManager.defaultVibrator else it.vibrator
  }?.takeIf{it.hasVibrator()}}.getOrNull()
  if(motor!=null)route=R.string.pen_direct
  else{
   if(allowFallback)motor=runCatching{
    val v=if(Build.VERSION.SDK_INT>=31)c.getSystemService(VibratorManager::class.java).defaultVibrator
     else c.getSystemService(Vibrator::class.java)
    v.takeIf{it.hasVibrator()}
   }.getOrNull()
   route=if(motor!=null)R.string.pen_tablet else R.string.pen_none
  }
 }
 fun sample(x:Float,y:Float,p:Float,first:Boolean){
  val v=motor?:return
  val now=SystemClock.uptimeMillis()
  if(now-last<(if(first)36 else 94))return
  val threshold=16f*view.resources.displayMetrics.density
  if(!first && (x-lastX)*(x-lastX)+(y-lastY)*(y-lastY)<threshold*threshold)return
  last=now;lastX=x;lastY=y
  try{
   val variable=v.hasAmplitudeControl()
   // With no amplitude control, avoid repeated full-strength tablet buzzes.
   if(!first && !variable)return
   val amp=if(variable)((24+level*27)*(.55f+.65f*p)*(if(first)1f else .52f)).toInt().coerceIn(1,255)
     else VibrationEffect.DEFAULT_AMPLITUDE
   val pulse=VibrationEffect.createOneShot(if(first)5L+level*2 else 5L,amp)
   if(Build.VERSION.SDK_INT>=33)v.vibrate(pulse,VibrationAttributes.createForUsage(VibrationAttributes.USAGE_TOUCH))
   else v.vibrate(pulse,AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION).build())
  }catch(_:RuntimeException){motor=null;route=R.string.pen_none}
 }
}
