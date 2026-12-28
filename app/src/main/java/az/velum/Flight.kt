package az.velum

import kotlin.math.*

fun stage(time:Float,start:Float,end:Float):Float{
 val t=((time-start)/(end-start)).coerceIn(0f,1f)
 return t*t*(3f-2f*t)
}

// One reversible path with zero velocity at both endpoints.
fun travel(t:Float):Float {
 val u=t.coerceIn(0f,1f)
 return u*u*(6f+u*(-8f+3f*u))
}

fun revealStep(current:Float,t:Float,delta:Float,opening:Boolean,ready:Boolean):Float{
 val target=((t-.22f)/.78f).coerceIn(0f,1f)
 return if(opening){
  if(ready)min(target,current+delta/.60f) else current
 }else min(current,target)
}

// The closed book keeps its aspect ratio even while a slow PDF is loading.
// Only the exposed page expands into the remaining screen area.
fun boardAngle(turn:Float)=168f*stage(turn,0f,1f)
data class BookPose(val x:Float,val y:Float,val width:Float,val height:Float,val angle:Float)
fun bookPose(cx:Float,cy:Float,bw:Float,bh:Float,w:Float,h:Float,t:Float,turn:Float):BookPose{
 val lift=travel(t)
 val expand=stage(turn,.18f,1f)
 val k=1f+(min(.79f*w/bw,.81f*h/bh)-1f)*lift
 val width=bw*k*(1-expand)+w*expand
 val height=bh*k*(1-expand)+h*expand
 val x=(cx-w*.5f)*(1-lift)
 val y=(cy-h*.5f)*(1-lift)-h*.1f*lift*(1-lift)
 return BookPose(x,y,width,height,boardAngle(turn))
}
