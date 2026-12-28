package az.velum

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.unit.*
import kotlin.math.*

val LocalRooms=staticCompositionLocalOf<ImageBitmap?>{null}
val gold=Color(0xffe5c18a)
private val black=Color.Black

fun DrawScope.material(atlas:ImageBitmap?,tile:Int,rect:Rect,strip:Boolean=false){
 if(atlas==null || rect.width<1 || rect.height<1)return
 val n=atlas.width/2
 val edge=n-6
 val aspect=rect.width/rect.height
 val sw=if(strip)edge else min(edge,(edge*aspect).roundToInt()).coerceAtLeast(1)
 val sh=if(strip)66 else min(edge,(edge/aspect).roundToInt()).coerceAtLeast(1)
 val u=when(tile){1->0;3->edge-sw;else->(edge-sw)/2}
 val v=when(tile){1,3->0;2->edge-sh;else->(edge-sh)/2}
 drawImage(atlas,IntOffset((tile%2)*n+3+u,(tile/2)*n+3+v),IntSize(sw,sh),
  IntOffset(rect.left.roundToInt(),rect.top.roundToInt()),IntSize(rect.width.roundToInt(),rect.height.roundToInt()),filterQuality=FilterQuality.Medium)
}

fun DrawScope.binding(pageCount:Int){
 val w=size.width;val h=size.height
 val d=(2f+sqrt(pageCount.toFloat())*.29f).coerceAtMost(13f).dp.toPx().coerceAtMost(w*.15f)
 val path=Path().apply{
  moveTo(w,0f);lineTo(w+d,d*.55f);lineTo(w+d,h-d*.45f);lineTo(w,h);close()
 }
 drawPath(path,Brush.horizontalGradient(listOf(Color(0xff897352),Color(0xffffeaca),Color(0xffb69565),wood),w,w+d))
 var offset=1.dp.toPx()
 while(offset<d){
  drawLine(wood.copy(.35f),Offset(w+offset,offset*.55f),Offset(w+offset,h-offset*.45f),.45.dp.toPx())
  offset+=1.dp.toPx()
 }
 drawRect(Brush.horizontalGradient(0f to black.copy(.52f),.028f to ivory.copy(.22f),.058f to black.copy(.22f),.086f to black.copy(.04f),.14f to Color.Transparent,.95f to Color.Transparent,1f to black.copy(.19f)))
 drawLine(ivory.copy(.36f),Offset.Zero,Offset(w,0f),1.dp.toPx())
 drawLine(black.copy(.54f),Offset(0f,h),Offset(w,h),1.dp.toPx())
}

data class Lift(val rect:Rect,val image:ImageBitmap)

fun Modifier.drawBinding(n:Int)=drawWithContent{drawContent();binding(n)}

// Render beneath the bitmap. Neither the binding nor a stack covers PDF pixels.
@Composable fun PageBlock(sheet:Sheet,book:Book,spread:Boolean,turn:Turn,active:Boolean){
 Canvas(Modifier.fillMaxSize()){
  if(!active)return@Canvas
  val sx=size.width/sheet.bitmap.width
  val sy=size.height/sheet.bitmap.height
  val a=sheet.area
  val left=a.left*sx;val right=a.right*sx
  val top=a.top*sy;val bottom=a.bottom*sy
  val next=step(book.page,book.pages,spread,turn.dir) ?: book.page
  val fraction=stackFraction(book.page,book.pages,book.rtl)
  val blend=if(turn.phase==Phase.Forward)1f else 0f
  val f=fraction+(stackFraction(next,book.pages,book.rtl)-fraction)*blend
  val depth=(3.8f+sqrt(book.pages.toFloat())*.24f).coerceAtMost(9f).dp.toPx()
  val l=depth*f;val r=depth*(1f-f)
  for(i in 12 downTo 1){
   val gap=i.dp.toPx()
   drawRoundRect(Color.Black.copy(.052f),Offset(left-l-gap,top-gap*.5f+depth*.45f),
    Size(right-left+l+r+2*gap,bottom-top+gap*1.55f),CornerRadius(gap))
  }
  fun stack(sign:Int,x:Float,d:Float){
   if(d<.25f)return
   val outer=x+sign*d
   val start=min(x,outer)
   val shades=listOf(Color(0xff796144),Color(0xffdbc6a0),Color(0xfff3e8cf),Color(0xff9b805e))
   drawRect(Brush.horizontalGradient(if(sign>0)shades else shades.reversed(),start,start+d),Offset(start,top),Size(d,bottom-top))
   var n=1f
   while(n<d){
    drawLine(Color(0xff5e442e).copy(.5f),Offset(x+n*sign,top),Offset(x+n*sign,bottom),.65f)
    n+=1.65f
   }
   drawLine(Color(0xff4d2716),Offset(outer,top),Offset(outer,bottom),1.dp.toPx())
  }
  stack(-1,left,l);stack(1,right,r)
  // Mirror the paper layers and carry the binding through both edges.
  val rim=min(top,size.height-bottom).coerceIn(0f,4.dp.toPx())
  fun edge(y:Float,up:Boolean){
   if(rim<=0f)return
   val tones=listOf(Color(0xffeee4ce),Color(0xffcab899),Color(0xfff6ebd5),
    Color(0xffb59e7c),Color(0xff72563f))
   val offset=Offset(left-l,y)
   val edgeSize=Size(right-left+l+r,rim)
   drawRect(Brush.verticalGradient(if(up)tones.reversed() else tones,y,y+rim),offset,edgeSize)
   if(spread && left<size.width/2 && right>size.width/2){
    val radius=(right-left)*.065f
    val mid=size.width/2
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent,wood.copy(.39f),Color.Transparent),
      mid-radius,mid+radius),offset,edgeSize)
   }
  }
  edge(top-rim,true)
  edge(bottom,false)
 }
}

// Narrow optical falloff where the two leaves meet. No opaque rule over print.
@Composable fun Gutter(sheet:Sheet){
 Canvas(Modifier.fillMaxSize()){
  val a=sheet.area
  val sx=size.width/sheet.bitmap.width
  val sy=size.height/sheet.bitmap.height
  val mid=size.width/2
  val radius=leafWidth(a.left,a.right,sheet.bitmap.width.toFloat(),true)*.14f*sx
  val start=mid-radius
  val end=mid+radius
  // A wider hollow on the left, a narrow warm seam, then reflected light.
  val shade=Color(0xff39271b)
  val light=Color(0xfffff6dd)
  val gradient=Brush.horizontalGradient(
   0f to Color.Transparent,.18f to light.copy(.045f),.34f to shade.copy(.055f),
   .445f to shade.copy(.16f),.493f to shade.copy(.32f),.5f to shade.copy(.43f),
   .514f to shade.copy(.24f),.58f to shade.copy(.105f),.72f to shade.copy(.025f),
   .85f to light.copy(.04f),1f to Color.Transparent,startX=start,endX=end)
  drawRect(gradient,Offset(a.left*sx,a.top*sy),Size(a.width()*sx,a.height()*sy))
 }
}
