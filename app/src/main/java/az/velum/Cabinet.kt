package az.velum

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.*
import kotlin.math.roundToInt

internal val parchment=Color(0xfffff0d5)
internal val gilt=Color(0xffefc58a)
internal val stain=Color(0xff371f15)
private val edge=Color(0xff26140e)

// Take the stiles, back and lip from a single oak panel. Keep the stiles a
// constant physical width, independently of shelf rows and caption height.
private fun DrawScope.oakPiece(oak:ImageBitmap,l:Float,t:Float,r:Float,b:Float,x:Int,w:Int){
 if(w<=0)return
 val u=(l*oak.width).roundToInt()
 val v=(t*oak.height).roundToInt()
 drawImage(oak,IntOffset(u,v),IntSize((r*oak.width).roundToInt()-u,(b*oak.height).roundToInt()-v),
  IntOffset(x,0),IntSize(w,size.height.roundToInt().coerceAtLeast(1)),filterQuality=FilterQuality.Medium)
}
private fun DrawScope.rail()=10.dp.toPx().roundToInt()

@Composable internal fun Cabinet(oak:ImageBitmap?,modifier:Modifier){
 Canvas(modifier){
  drawRect(stain)
  val r=rail()
  val w=size.width.roundToInt()
  if(oak!=null){
   oakPiece(oak,.045f,.028f,.955f,.824f,r,w-2*r)
   drawRect(Color(0xff29150e).copy(.76f))
   oakPiece(oak,0f,.07f,.036f,.78f,0,r)
   oakPiece(oak,.964f,.07f,1f,.78f,w-r,r)
  }
  drawRect(Brush.horizontalGradient(0f to edge.copy(.48f),.08f to Color.Transparent,
    .92f to Color.Transparent,1f to edge.copy(.48f)))
  drawRect(Brush.verticalGradient(listOf(edge.copy(.36f),Color.Transparent,edge.copy(.30f))))
  for(x in listOf(r.toFloat(),size.width-r)){
   drawLine(gilt.copy(.35f),Offset(x,0f),Offset(x,size.height),.6.dp.toPx())
  }
 }
}

@Composable internal fun Bay(oak:ImageBitmap?,modifier:Modifier){
 Canvas(modifier){
  val r=rail()
  val w=size.width.roundToInt()
  if(oak!=null){
   oakPiece(oak,.036f,0f,.964f,1f,r,w-2*r)
   // Carry the carved moulding over the side rails only at the ledge.
   clipRect(0f,size.height*.824f,size.width,size.height){
    oakPiece(oak,0f,0f,.036f,1f,0,r)
    oakPiece(oak,.964f,0f,1f,1f,w-r,r)
   }
  }
  drawRect(Brush.verticalGradient(0f to edge.copy(.62f),.16f to stain.copy(.37f),
    .8f to stain.copy(.33f),.91f to stain.copy(.24f),1f to edge.copy(.58f)))
  drawLine(gilt.copy(.43f),Offset.Zero,Offset(size.width,0f),1.dp.toPx())
 }
}

@Composable internal fun BrassRule(){
 Canvas(Modifier.fillMaxWidth().padding(horizontal=8.dp).height(1.dp)){
  drawRect(Brush.horizontalGradient(listOf(Color.Transparent,gilt.copy(.55f),Color.Transparent)))
 }
}

@Composable internal fun LibraryIcon(list:Boolean?,color:Color){
 Canvas(Modifier.size(17.dp)){
  val u=size.width/18f
  val line=1.45f*u
  if(list==null){
   drawCircle(color,5.7f*u,Offset(7.4f*u,7.4f*u),style=Stroke(line))
   drawLine(color,Offset(11.6f*u,11.6f*u),Offset(16.5f*u,16.5f*u),line,StrokeCap.Round)
  }else if(list){
   for(i in 0..2){
    val y=(3+6*i)*u
    drawCircle(color,u,Offset(2*u,y))
    drawLine(color,Offset(5*u,y),Offset(17*u,y),line,StrokeCap.Round)
   }
  }else{
   for(i in 0..2) drawRect(color,Offset((2+i*5)*u,(if(i==1)2 else 4)*u),Size(3*u,(if(i==1)12 else 10)*u),style=Stroke(line))
   drawLine(color,Offset(0f,16*u),Offset(18*u,16*u),line)
  }
 }
}
