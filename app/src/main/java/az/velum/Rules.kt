package az.velum

fun group(page:Int,count:Int,spread:Boolean,rtl:Boolean=false):List<Int>{
 val p=page.coerceIn(0,count-1)
 if(!spread || p==0)return listOf(p)
 val first=p-(1-p%2)
 return listOf(first,first+1).filter{it<count}.let{if(rtl)it.reversed() else it}
}
fun step(p:Int,n:Int,spread:Boolean,dir:Int):Int? {
 val current=group(p,n,spread)
 val next=if(dir>0)current.last()+1 else current.first()-1
 return if(next in 0 until n) group(next,n,spread).first() else null
}
fun finishTurn(distance:Float,speed:Float,cancel:Boolean=false)=
 !cancel && speed > -0.75f && (distance>.38f || distance>.035f && speed>.8f)

class Budget<K,V:Any>(private val bytes:Long,private val size:(V)->Int) {
 private val items=LinkedHashMap<K,V>(8,.75f,true)
 private var used=0L
 @Synchronized operator fun get(key:K)=items[key]
 @Synchronized fun put(key:K,value:V){
  items.put(key,value)?.let{used-=size(it)}
  used+=size(value)
  val it=items.values.iterator()
  while(used>bytes && it.hasNext()){used-=size(it.next());it.remove()}
 }
 @Synchronized fun clear(){items.clear();used=0}
}

// Distances are expressed in leaf widths. On the reversed straight part of a
// cylindrical bend a point travels 2*d - PI*r along the normal to the crease.
// Solve for the crease, so the corner travels by exactly the finger displacement.
data class Bend(val axis:Float,val radius:Float,val slope:Float)
fun bend(dx:Float,dy:Float):Bend{
 val x=dx.coerceIn(0f,2f)
 val y=dy.coerceIn(0f,minOf(x*.84f,kotlin.math.sqrt(x*(2f-x))*.87f))
 if(x<.00001f)return Bend(0f,0f,0f)
 val length=kotlin.math.hypot(x,y)
 val nx=x/length
 val pi=Math.PI.toFloat()
 // Soft saturation keeps the crease velocity continuous as the spine takes tension.
 val cap=.052f+.029f*x*(2f-x)
 val available=(2*nx-length).coerceAtLeast(0f)/pi
 val radius=cap*kotlin.math.tanh(length*.255f/cap)*kotlin.math.tanh(available/cap)
 return Bend(((length+pi*radius)/(2*nx)).coerceAtMost(1f),radius,y/x)
}
fun stackFraction(page:Int,count:Int,rtl:Boolean):Float{
 val f=page.toFloat()/maxOf(1,count-1)
 return if(rtl)1-f else f
}

// One unit is the width of the leaf. A full turn moves its corner two units.
// A cubic Hermite segment carries the release velocity into the settle, then
// comes to rest with zero velocity. A bounded tangent prevents overshoot.
class Settle(val from: Float, val end: Float, speed: Float) {
    private val span = kotlin.math.abs(end - from)
    private val velocity = (speed * kotlin.math.sign(end - from)).coerceIn(0f, 9f)
    val seconds = ((.155f + .16f * span) / (1f + .076f * velocity)).coerceIn(.11f, .475f)
    private val tangent = (velocity * seconds / span.coerceAtLeast(.001f)).coerceAtMost(2.6f)

    fun at(fraction: Float): Float {
        val t = fraction.coerceIn(0f, 1f)
        val u = 1f - t
        return from + (end - from) * (t * t * (3f - 2f*t) + tangent * t * u * u)
    }
}

// Rate-independent smoothing of sparse touch samples. Snap the last fraction
// of a pixel rather than continuously scheduling frames while the finger rests.
fun follow(value: Float, target: Float, dt: Float): Float {
    if (kotlin.math.abs(value-target) < .00035f) return target
    return value + (target - value) * (1f - kotlin.math.exp(-dt.coerceAtLeast(0f) / .007f))
}

// Keep a single cylinder (and therefore the printed proportions) across the
// sheet. The bottom corner travels furthest vertically. Near the top the
// inclined axis reduces that travel by 2 * height * slope / (1+slope²).
fun visibleBend(x:Float,y:Float,height:Float,headroom:Float):Bend {
 val room=headroom.coerceAtLeast(0f)
 if(x<=0f || room<=0f)return bend(x,0f)
 // With slope <= .84, the maximum lift of the top corner on the
 // reflected part is <= x²*(1+.84²)/(8*height). On the arc it is <= r*slope.
 val free=kotlin.math.sqrt(8f*height*room/1.706f)
 val weight=if(room<.075f)0f else ((free-x)/(.4f*free).coerceAtLeast(.001f)).coerceIn(0f,1f)
 val soft=room*kotlin.math.tanh(y.coerceAtLeast(0f)/room)
 return bend(x,soft+(y-soft)*weight*weight*(3-2*weight))
}

fun leafWidth(left:Float,right:Float,width:Float,spread:Boolean):Float =
 (if(spread)maxOf(width*.5f-left,right-width*.5f) else right-left).coerceAtLeast(1f)

// Use the reader window, including on tablets and in split-screen mode.
// Stored layout flags from versions through 1.7 must not override rotation.
fun isLandscape(width:Int,height:Int)=width>height

fun pageCounter(page:Int,count:Int,spread:Boolean):String {
 val pages=group(page,count,spread)
 return pages.joinToString("–"){(it+1).toString()}+" / "+count
}

// Prefer native pixels over retaining a third cache entry on high-density
// displays. The visible leaf and its destination must still fit together.
fun rasterScale(width:Int,height:Int,budget:Long):Double =
 minOf(1.0,4096.0/maxOf(width,height),kotlin.math.sqrt(budget.toDouble()/8/width/height))

// The same integer number of raster rows belongs to each edge of the book.
fun paperRim(height:Int,gap:Float):Int =
 kotlin.math.round(minOf(.4f*gap,.012f*height)).toInt().coerceIn(0,height/2)

data class TurnProjection(val bend:Bend,val upperScale:Float)
fun projectTurn(x:Float,y:Float,height:Float,headroom:Float):TurnProjection {
 val room=headroom.coerceAtLeast(0f)
 if(room>=.08f)return TurnProjection(visibleBend(x,y,height,room),1f)
 // Keep diagonal motion at the finger. Reduce the vertical component at
 // the opposite edge only. The bottom tip is the maximum displacement on
 // this cylinder, so linear interpolation keeps every row on screen.
 val limit=minOf(.08f,height*.12f)
 val b=visibleBend(x,y,height,limit)
 val nx=1f/kotlin.math.hypot(1f,b.slope)
 val d=b.axis*nx
 val r=b.radius.coerceAtLeast(.0001f)
 val arc=minOf(Math.PI.toFloat(),d/r)
 val lift=(d-r*kotlin.math.sin(arc)+maxOf(0f,d-Math.PI.toFloat()*r))*nx*b.slope
 return TurnProjection(b,(room/lift.coerceAtLeast(.00001f)).coerceAtMost(1f))
}

// Anchor once on DOWN so reversing direction never flips the sheet vertically.
fun upperCorner(x:Float,y:Float,left:Float,top:Float,right:Float,bottom:Float):Boolean {
 val edge=(right-left)*.3f
 return y<=top+(bottom-top)*.35f && (x<=left+edge || x>=right-edge)
}

fun cornerTilt(deltaY:Float,leaf:Float,travel:Float,fromTop:Boolean):Float {
 val inward=if(fromTop)deltaY else -deltaY
 val vertical=(inward/leaf.coerceAtLeast(1f)).coerceAtLeast(0f)
 // Suppress sensor jitter for a horizontal pull, retain deliberate corner lift.
 return (vertical*vertical/(vertical+.022f)).coerceAtMost(minOf(.92f,travel*.84f))
}

// The free half of a leaf bows most at the gutter, flattening at both ends.
// Keep tilt from a diagonal pull, without introducing a second kick on release.
fun archStrength(travel:Float):Float {
 val x=travel.coerceIn(0f,2f)
 val lift=x*(2f-x)
 return lift*lift
}
fun settleTilt(initial:Float,t:Float):Float {
 val u=t.coerceIn(0f,1f)
 return initial*(1-u*u*(3-2*u))
}
