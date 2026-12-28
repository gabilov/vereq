package az.velum

import kotlin.math.*

data class Region(val l:Float=0f,val t:Float=0f,val r:Float=1f,val b:Float=1f){
 val w get()=r-l
 val h get()=b-t
 fun contains(x:Float,y:Float)=x in l..r && y in t..b
}

// Normalized PDF coordinates are independent of raster size, cropping and zoom.
data class PageMap(val page:Int,val full:Region,val visible:Region){
 fun pdfX(x:Float)=((x.coerceIn(visible.l,visible.r)-full.l)/full.w).coerceIn(0f,1f)
 fun pdfY(y:Float)=((y.coerceIn(visible.t,visible.b)-full.t)/full.h).coerceIn(0f,1f)
 fun project(rect:Region)=Region(full.l+rect.l*full.w,full.t+rect.t*full.h,
  full.l+rect.r*full.w,full.t+rect.b*full.h)
}

// Detect nearly white borders only. Keep faint artwork, colored diagrams,
// headers and footers, and leave some air around the detected content.
fun contentBox(pixels:IntArray,w:Int,h:Int):Region {
 var left=w;var top=h;var right=-1;var bottom=-1
 for(y in 0 until h)for(x in 0 until w){
  val c=pixels[y*w+x]
  if((c and 255)<240 || (c shr 8 and 255)<240 || (c shr 16 and 255)<240){
   left=min(left,x);right=max(right,x);top=min(top,y);bottom=max(bottom,y)
  }
 }
 if(right<left || bottom<top)return Region()
 val pad=max(3f,min(w,h)*.025f)
 return Region(((left-pad)/w).coerceIn(0f,.39f),((top-pad)/h).coerceIn(0f,.39f),
  ((right+1+pad)/w).coerceIn(.61f,1f),((bottom+1+pad)/h).coerceIn(.61f,1f))
}

val markerColors=listOf(0xffffd450.toInt(),0xfffb9da0.toInt(),0xff80d3b1.toInt(),0xffb7a2f0.toInt())
