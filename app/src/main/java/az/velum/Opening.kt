package az.velum

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlin.math.*

private fun Lift.pose(w:Float,h:Float,t:Float,u:Float)=
 bookPose(rect.center.x,rect.center.y,rect.width,rect.height,w,h,t,u)

fun Modifier.bookWindow(lift:Lift?,amount:()->Float,reveal:()->Float)=if(lift==null)this else graphicsLayer{
 val p=lift.pose(size.width,size.height,amount(),reveal())
 scaleX=p.width/size.width;scaleY=p.height/size.height
 translationX=p.x;translationY=p.y
 clip=true
 shadowElevation=20.dp.toPx()*stage(amount(),0f,.4f)*(1-stage(reveal(),.48f,1f))
}

fun Modifier.readerFit(lift:Lift?,amount:()->Float,reveal:()->Float)=if(lift==null)this else graphicsLayer{
 val p=lift.pose(size.width,size.height,amount(),reveal())
 val x=p.width/size.width;val y=p.height/size.height
 scaleX=max(x,y)/x
 scaleY=max(x,y)/y
}

// The shadow stays on the paper. Move a cached penumbra with the projected edge.
@Composable fun BoardShadow(lift:Lift,rtl:Boolean,amount:()->Float,reveal:()->Float){
 BoxWithConstraints(Modifier.fillMaxSize()){
  val w=constraints.maxWidth.toFloat();val h=constraints.maxHeight.toFloat()
  Canvas(Modifier.fillMaxSize().graphicsLayer{
   val p=lift.pose(w,h,amount(),reveal())
   val rad=p.angle*PI.toFloat()/180f
   val edge=max(0f,cos(rad))*p.height*lift.rect.width/lift.rect.height/p.width
   val side=if(rtl)-1f else 1f
   scaleX=side
   translationX=side*(edge-.84f)*w
   alpha=stage(reveal(),0f,.18f)*(1-stage(reveal(),.50f,.94f))
  }){
   drawRect(Brush.horizontalGradient(0f to Color.Transparent,.74f to Color(0x1628150b),
    .84f to Color(0x6528150b),.90f to Color(0x2628150b),1f to Color.Transparent))
  }
 }
}

// The hinge travels with the page but the rigid board is free to swing
// outside it. Keep the two faces separate so cover text never flips.
@Composable fun Opening(lift:Lift,book:Book,amount:()->Float,reveal:()->Float){
 val r=lift.rect
 val density=LocalDensity.current
 val side=if(book.rtl)-1f else 1f
 val pivot=TransformOrigin(if(book.rtl)1f else 0f,.5f)
 BoxWithConstraints(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){
  val w=constraints.maxWidth.toFloat();val h=constraints.maxHeight.toFloat()
  Box(Modifier.requiredSize(with(density){r.width.toDp()},with(density){r.height.toDp()})
   .graphicsLayer{
    val p=lift.pose(w,h,amount(),reveal())
    scaleX=p.height/r.height;scaleY=scaleX
    translationX=p.x+side*(r.width*scaleX-p.width)*.5f
    translationY=p.y
   }.graphicsLayer{
    transformOrigin=pivot
    cameraDistance=max(size.width,size.height)*5.8f
    rotationY=-side*boardAngle(reveal())
   }){
   Canvas(Modifier.fillMaxSize().graphicsLayer{
    alpha=if(boardAngle(reveal())<90f)1f else 0f
   }){
    drawRect(ivory)
    drawImage(lift.image,dstSize=IntSize(size.width.roundToInt(),size.height.roundToInt()),filterQuality=FilterQuality.Low)
    binding(book.pages)
   }
   Canvas(Modifier.fillMaxSize().graphicsLayer{
    alpha=if(boardAngle(reveal())>=90f)1f else 0f
   }){
    drawRect(Color(0xff674331))
    val d=size.minDimension*.038f
    drawRect(Color(0xffead7b5),Offset(d,d),Size(size.width-2*d,size.height-2*d))
    drawRect(brass,Offset(1.6f*d,1.6f*d),Size(size.width-3.2f*d,size.height-3.2f*d),style=Stroke(d*.10f))
   }
   Canvas(Modifier.fillMaxSize().graphicsLayer{
    val angle=boardAngle(reveal())
    alpha=sin(angle*PI.toFloat()/180f)
    scaleX=side
   }){
    drawRect(Brush.horizontalGradient(0f to Color(0x8222120a),.09f to Color(0x3522120a),
     .78f to Color(0x1322120a),1f to Color(0x49fff2d4)))
   }
  }
 }
}

@Composable fun BlockOpeningTouches(){
 Box(Modifier.fillMaxSize().pointerInput(Unit){
  awaitPointerEventScope{while(true)awaitPointerEvent().changes.forEach{it.consume()}}
 })
}
