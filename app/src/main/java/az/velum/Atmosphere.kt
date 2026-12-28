package az.velum

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.unit.*
import androidx.datastore.preferences.core.Preferences


val scenes=listOf(R.string.classic,R.string.night,R.string.rain,R.string.coffee,R.string.vintage,R.string.minimal)
@Composable fun Scene(i:Int,modifier:Modifier){
 val atlas=LocalRooms.current
 Canvas(modifier.background(if(i==5)Color(0xff141414) else wood)){
  if(i==5)return@Canvas
  material(atlas,if(i==4)0 else i,Rect(Offset.Zero,size))
  val tint=when(i){
   1->Color(0xff060b17).copy(.24f)
   2->Color(0xff133c56).copy(.2f)
   3->Color(0xff442108).copy(.11f)
   4->Color(0xff926131).copy(.46f)
   else->Color(0xff472309).copy(.16f)
  }
  drawRect(tint)
  drawRect(Brush.radialGradient(listOf(Color.Transparent,Color.Black.copy(if(i==1).82f else .44f)),
   Offset(size.width*.47f,size.height*.33f),size.maxDimension*.84f))
  if(i==0)drawRect(Brush.radialGradient(listOf(Color(0xffffc271).copy(.25f),Color.Transparent),
   Offset(size.width*.22f,size.height*.14f),size.maxDimension*.64f))
  if(i==4){
   val rng=kotlin.random.Random(611)
   repeat(950){drawCircle(wood.copy(.11f),rng.nextFloat()*2,Offset(rng.nextFloat()*size.width,rng.nextFloat()*size.height))}
  }
 }
}
@Composable fun MainActivity.Environment(opt:Preferences){
 val selected=if(opt[paperOnly]!=false)-1 else opt[scene] ?: 0
 scenes.chunked(2).forEachIndexed{row,items->
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
   items.forEachIndexed{col,name->
    val i=row*2+col
    Surface({set(scene,i);set(paperOnly,false)},Modifier.weight(1f).padding(vertical=3.dp),shape=RoundedCornerShape(9.dp),
     border=if(selected==i)BorderStroke(3.dp,brass) else null){
     Box(contentAlignment=Alignment.BottomCenter){
      Scene(i,Modifier.fillMaxWidth().height(82.dp))
      Text(s(name),Modifier.background(Color.Black.copy(.55f)).padding(5.dp),color=ivory,fontSize=12.sp)
     }
    }
   }
  }
 }
 Text(s(R.string.brightness))
 Slider((opt[light] ?: .5f).coerceAtLeast(.03f),{set(light,it)},valueRange=.03f..1f)
 Action(R.string.reset){set(light,-1f)}
}
