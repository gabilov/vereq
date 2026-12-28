package az.velum

import android.content.Context
import android.graphics.*
import android.opengl.*
import android.opengl.GLES20.*
import android.os.*
import android.view.TextureView
import java.nio.*
import kotlinx.coroutines.CompletableDeferred
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.*

data class Fold(val front:Sheet,val dest:Sheet,val sign:Int,val fromTop:Boolean,val spread:Boolean,val travel:Float,val slope:Float,val token:Turn,val vintage:Boolean,val ticket:CompletableDeferred<Unit>,val final:Boolean)

// The TextureView participates in normal Compose clipping and overlays. All EGL
// operations, including uploads, are confined to one thread. Coalesce input.
class CurlView(context:Context,val fallback:()->Unit):TextureView(context),TextureView.SurfaceTextureListener {
 private val worker=HandlerThread("VereqGL",Process.THREAD_PRIORITY_DISPLAY).apply{start()}
 private val queue=Handler(worker.looper)
 private var engine:Mesh?=null
 private val pendingUploads=LinkedHashSet<Bitmap>() // GL thread only, before EGL is ready
 private val scheduled=AtomicBoolean()
 @Volatile private var frame:Fold?=null
 @Volatile private var surface:SurfaceTexture?=null
 @Volatile private var submitted:Fold?=null
 @Volatile private var disposed=false

 private fun schedule(){
  if(!disposed && scheduled.compareAndSet(false,true))queue.post(render)
 }

 // A busy GPU consumes only the latest input, never a backlog of old positions.
 private val render=Runnable {
  scheduled.set(false)
  val st=surface ?: return@Runnable
  if(disposed)return@Runnable
  try{
   val mesh=engine ?: Mesh(st).also{engine=it}
   for(bitmap in pendingUploads){
    if(frame!=null)break
    mesh.prepare(bitmap)
   }
   pendingUploads.clear()
   val f=frame ?: return@Runnable
   if(f===submitted)return@Runnable
   mesh.paint(f)
   submitted=f
   mesh.present()
  }catch(e:Exception){
   engine?.close();engine=null
   if(st===surface && !disposed)post{fallback()}
  }
 }
 init{isOpaque=false;surfaceTextureListener=this}
 fun drawFold(f:Fold){
  frame=f
  schedule()
 }
 fun clearFold(){
  frame=null
  submitted=null
 }
 fun prepare(bitmap:Bitmap){
  if(disposed)return
  queue.post {
   if(disposed || frame!=null)return@post
   val mesh=engine
   if(mesh!=null)mesh.prepare(bitmap)
   else {
    pendingUploads.add(bitmap)
    if(pendingUploads.size>3)pendingUploads.remove(pendingUploads.first())
   }
  }
 }
 override fun onSurfaceTextureAvailable(st:SurfaceTexture,w:Int,h:Int){surface=st;schedule()}
 override fun onSurfaceTextureSizeChanged(st:SurfaceTexture,w:Int,h:Int){submitted=null;schedule()}
 override fun onSurfaceTextureUpdated(st:SurfaceTexture){
  val f=submitted ?: return
  if(f.ticket!==frame?.ticket || f.token.first!==f.ticket)return
  if(!f.ticket.isCompleted){
   f.token.ready=true
   f.ticket.complete(Unit)
  }
  if(f.final)f.token.last.complete(Unit)
 }
 override fun onSurfaceTextureDestroyed(st:SurfaceTexture):Boolean{
  surface=null;submitted=null
  if(!queue.post{engine?.close();engine=null;st.release()})return true
  return false
 }
 fun dispose(){
  disposed=true;clearFold()
  queue.post{pendingUploads.clear();engine?.close();engine=null}
  worker.quitSafely()
 }
}

private class Mesh(st:SurfaceTexture){
 private val display=EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
 private val context:EGLContext
 private val surface:EGLSurface
 private val program:Int
 private val textures=IntArray(3)
 private val images=arrayOfNulls<Bitmap>(3)
 private val age=LongArray(3)
 private var counter=0L
 private val maxSize:Int
 private val bounds:Int
 private val curl:Int
 private val aged:Int
 private val ratio:Int
 private val pair:Int
 private val arch:Int
 private val upperScale:Int
 private val layer:Int
 private val buffers=IntArray(2)
 private var viewW=0
 private var viewH=0
 private val nx=144
 private val ny=72
 private val verts=ByteBuffer.allocateDirect(((nx+1)*(ny+1)+4)*8).order(ByteOrder.nativeOrder()).asFloatBuffer()
 private val indices=ByteBuffer.allocateDirect(nx*ny*12).order(ByteOrder.nativeOrder()).asShortBuffer()
 init{
  check(EGL14.eglInitialize(display,null,0,null,0))
  val out=arrayOfNulls<EGLConfig>(1)
  val attrs=intArrayOf(EGL14.EGL_RENDERABLE_TYPE,4,EGL14.EGL_SURFACE_TYPE,4,EGL14.EGL_RED_SIZE,8,
   EGL14.EGL_GREEN_SIZE,8,EGL14.EGL_BLUE_SIZE,8,EGL14.EGL_ALPHA_SIZE,8,EGL14.EGL_DEPTH_SIZE,16,EGL14.EGL_NONE)
  check(EGL14.eglChooseConfig(display,attrs,0,out,0,1,IntArray(1),0))
  context=EGL14.eglCreateContext(display,out[0],EGL14.EGL_NO_CONTEXT,intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION,2,EGL14.EGL_NONE),0)
  surface=EGL14.eglCreateWindowSurface(display,out[0],st,intArrayOf(EGL14.EGL_NONE),0)
  check(EGL14.eglMakeCurrent(display,surface,surface,context))
  program=glCreateProgram()
  fun attach(type:Int,src:String){
   val shader=glCreateShader(type)
   glShaderSource(shader,src);glCompileShader(shader)
   glAttachShader(program,shader);glDeleteShader(shader)
  }
  attach(GL_VERTEX_SHADER,vertex);attach(GL_FRAGMENT_SHADER,fragment)
  glBindAttribLocation(program,0,"pos")
  glLinkProgram(program)
  val ok=IntArray(1);glGetProgramiv(program,GL_LINK_STATUS,ok,0);check(ok[0]==1)
  glUseProgram(program)
  fun loc(name:String)=glGetUniformLocation(program,name)
  arch=loc("arch")
  upperScale=loc("upperScale")
  bounds=loc("bounds");curl=loc("curl");aged=loc("aged")
  ratio=loc("ratio");pair=loc("pair");layer=loc("layer")
  glUniform1i(loc("front"),0);glUniform1i(loc("dest"),1)
  glGetIntegerv(GL_MAX_TEXTURE_SIZE,ok,0);maxSize=ok[0]
  glGenTextures(3,textures,0)
  for(id in textures){
   glBindTexture(GL_TEXTURE_2D,id)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE)
   glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
  }
  for(y in 0..ny)for(x in 0..nx){
   verts.put(x.toFloat()/nx).put(y.toFloat()/ny)
   if(x<nx && y<ny){
    val a=y*(nx+1)+x
    for(j in intArrayOf(a,a+1,a+nx+1,a+nx+1,a+1,a+nx+2))indices.put(j.toShort())
   }
  }
  verts.put(floatArrayOf(0f,0f,1f,0f,0f,1f,1f,1f))
  verts.flip();indices.flip()
  glGenBuffers(2,buffers,0)
  glBindBuffer(GL_ARRAY_BUFFER,buffers[0])
  glBufferData(GL_ARRAY_BUFFER,verts.capacity()*4,verts,GL_STATIC_DRAW)
  glBindBuffer(GL_ELEMENT_ARRAY_BUFFER,buffers[1])
  glBufferData(GL_ELEMENT_ARRAY_BUFFER,indices.capacity()*2,indices,GL_STATIC_DRAW)
  glEnableVertexAttribArray(0);glVertexAttribPointer(0,2,GL_FLOAT,false,0,0)
  glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL)
  glClearColor(0f,0f,0f,0f)
 }

 // The front and both neighbours share the same three texture names, even
 // when the destination becomes the new front or the user reverses direction.
 private fun texture(bitmap:Bitmap):Int {
  var slot=images.indexOfFirst{it===bitmap}
  if(slot<0){
   slot=0
   for(i in 1..2)if(age[i]<age[slot])slot=i
   check(max(bitmap.width,bitmap.height)<=maxSize)
   glBindTexture(GL_TEXTURE_2D,textures[slot])
   val old=images[slot]
   if(old!=null && old.width==bitmap.width && old.height==bitmap.height)
    GLUtils.texSubImage2D(GL_TEXTURE_2D,0,0,0,bitmap)
   else GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0)
   check(glGetError()==GL_NO_ERROR)
   images[slot]=bitmap
  }
  age[slot]=++counter
  return textures[slot]
 }
 fun prepare(bitmap:Bitmap) {
  try {
   texture(bitmap)
   glFlush()
  }catch(_:RuntimeException){
   // The required render retries the upload and handles a graphics fallback.
  }
 }
 fun paint(f:Fold){
  val a=f.front.bitmap
  if(viewW!=a.width || viewH!=a.height){
   val tmp=IntArray(1)
   fun dimension(attr:Int):Int{EGL14.eglQuerySurface(display,surface,attr,tmp,0);return tmp[0]}
   glViewport(0,0,dimension(EGL14.EGL_WIDTH),dimension(EGL14.EGL_HEIGHT))
   viewW=a.width;viewH=a.height
  }
  glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
  val frontId=texture(a)
  val destId=texture(f.dest.bitmap)
  glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,frontId)
  glActiveTexture(GL_TEXTURE1);glBindTexture(GL_TEXTURE_2D,destId)
  val box=f.front.area
  val width=leafWidth(box.left,box.right,a.width.toFloat(),f.spread)
  val left=if(f.spread){if(f.sign>0).5f else .5f-width/a.width}else box.left/a.width
  val right=if(f.spread)left+width/a.width else box.right/a.width
  val clearance=if(f.fromTop)a.height-box.bottom else box.top
  val projection=projectTurn(f.travel,f.slope,box.height()/width,(clearance-1f)/width)
  val shape=projection.bend
  glUniform1f(arch,archStrength(f.travel))
  glUniform1f(upperScale,projection.upperScale)
  glUniform4f(bounds,left,right,box.top/a.height,box.bottom/a.height)
  glUniform4f(curl,shape.axis,shape.radius,if(f.fromTop)-shape.slope else shape.slope,f.sign.toFloat())
  glUniform1f(aged,if(f.vintage)1f else 0f)
  glUniform1f(ratio,a.height.toFloat()/a.width)
  glUniform1f(pair,if(f.spread)1f else 0f)
  // A quad is sufficient for the flat destination. Only the bending sheet
  // needs the tessellated mesh. Draw it first for early depth rejection.
  glUniform1f(layer,1f)
  glDrawElements(GL_TRIANGLES,indices.capacity(),GL_UNSIGNED_SHORT,0)
  glUniform1f(layer,0f)
  glDrawArrays(GL_TRIANGLE_STRIP,(nx+1)*(ny+1),4)
 }
 fun present(){check(EGL14.eglSwapBuffers(display,surface))}
 fun close(){
  EGL14.eglMakeCurrent(display,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_SURFACE,EGL14.EGL_NO_CONTEXT)
  EGL14.eglDestroySurface(display,surface);EGL14.eglDestroyContext(display,context)
  EGL14.eglReleaseThread();EGL14.eglTerminate(display)
 }
}

private const val vertex="""
attribute vec2 pos;
uniform vec4 bounds, curl;
uniform float layer, ratio, upperScale, arch;
varying vec2 uv, bow;
varying float angle, dist, spine;
void main(){
 float w=max(.001,bounds.y-bounds.x);
 float side=curl.w;
 float root=side>0.?bounds.x:bounds.y;
 vec2 p=layer<.5?pos:vec2(mix(bounds.x,bounds.y,pos.x),mix(bounds.z,bounds.w,pos.y));
 uv=p;
 vec2 n=normalize(vec2(side,curl.z));
 float r=max(.0001,curl.y)*w;
 float axis=root+side*w*(1.-curl.x);
 // Reflect only the bend and its shadow. PDF texture coordinates stay upright.
 bool fromTop=curl.z<0.;
 float originY=fromTop?bounds.z:bounds.w;
 float d=dot(vec2(p.x-axis,(p.y-originY)*ratio),n);
 dist=d/w;
 spine=abs(p.x-root)/w;
 angle=0.;
 float z=0.;
 bow=vec2(0.);
 if(layer>.5 && d>0.){
  angle=min(3.14159265,d/r);
  float projection=r*sin(angle)-max(0.,d-3.14159265*r);
  vec2 offset=n*(projection-d);
  p+=vec2(offset.x,offset.y*mix(upperScale,1.,fromTop?1.-pos.y:pos.y)/ratio);
  z=r*(1.-cos(angle));
  // A second, broad curve after the tight roll. Parameterise it along the
  // paper, so the free edge stays at the finger even when direction changes.
  float crown=1.57079633*r;
  float span=max(.001,curl.x*w*abs(n.x)-crown);
  float t=clamp((d-crown)/span,0.,1.);
  float strength=arch*smoothstep(.03,.28,span/w);
  float hump=4.*t*(1.-t);
  float lift=strength*hump;
  z+=.155*span*lift;
  bow=vec2(lift,strength*(2.*t-1.)*hump);
  // Foreshorten near the lips. Expand the middle rows of type in perspective.
  // Taper at the display edges instead of clipping the top and bottom lines.
  p.x+=side*span*.058*bow.y;
  float row=2.*pos.y-1.;
  float margin=max(0.,min(p.y,1.-p.y));
  p.y+=.046*lift*row*(bounds.w-bounds.z)*smoothstep(0.,.135,margin);

 }
 gl_Position=vec4(2.*p.x-1.,1.-2.*p.y,.6-layer*.5-z*2.,1.);
}
"""
private const val fragment="""
precision highp float;
uniform sampler2D front,dest;
uniform float layer,pair,aged,arch;
uniform vec4 curl,bounds;
uniform float ratio;
varying vec2 uv, bow;
varying float angle,dist,spine;
void main(){
 vec4 c;
 if(curl.x>=.99999 && curl.y<.00001){
  if(layer>.5)discard;
  c=texture2D(dest,uv);
 }else if(layer<.5){
  bool fixedPage=pair>.5 && (uv.x-.5)*curl.w<0.;
  c=fixedPage?texture2D(front,uv):texture2D(dest,uv);
  float fade=smoothstep(0.,.07,curl.x)*(1.-smoothstep(.87,1.,curl.x));
  float dx=abs(dist-curl.y);
  // Reflect the receiver back onto the underside. Its silhouette casts
  // a soft, finite shadow past the free edge, even across the gutter.
  float w=max(.001,bounds.y-bounds.x);
  vec2 n=normalize(vec2(curl.w,curl.z));
  vec2 src=uv+n*(3.14159265*curl.y-2.*dist)*w/vec2(1.,ratio);
  vec2 outside=max(vec2(bounds.x,bounds.z)-src,src-vec2(bounds.y,bounds.w));
  float edge=max(outside.x,outside.y*ratio)/w;
  float penumbra=.009+.44*curl.y+.034*arch;
  float contact=1.-smoothstep(-.008,penumbra,edge);
  float castShadow=contact*(1.-smoothstep(0.,.04,dist))*.26;
  float soft=exp(-dx/(.025+curl.y*.92+.06*arch));
  c.rgb*=1.-fade*(castShadow+.24*exp(-dx*82.)+.22*soft);
  c.rgb+=vec3(.045)*soft*fade*c.a*(1.-c.rgb);

 }else{
  c=texture2D(front,uv);
  if(angle>1.570796){
   if(pair>.5)c=texture2D(dest,vec2(1.-uv.x,uv.y));
   else {
    float ink=1.-dot(c.rgb,vec3(.25,.58,.17));
    float grain=fract(52.982*fract(dot(floor(uv*1650.),vec2(.06711,.00583))));
    c=vec4(vec3(.987,.963,.907)*(.994+.012*grain-.068*ink),1.)*c.a;
   }
  }
  if(c.a<.01)discard;
  // The free edge also casts onto the portion of the same leaf still flat.
  float shadow=arch*(1.-smoothstep(0.,.095,angle));
  float freeEdge=abs(dist+curl.x*inversesqrt(1.+curl.z*curl.z)-3.141593*curl.y);
  c.rgb*=1.-shadow*.22*exp(-freeEdge*21.);
  float light=(angle-.87)*2.45;
  float shade=1.-.32*sin(angle)-.049*(1.-pair)*exp(-spine*40.);
  float back=smoothstep(1.57,2.95,angle);
  shade-=back*arch*(.12-.117*bow.x+.088*bow.y);
  c.rgb=c.rgb*shade+vec3(.14*exp(-light*light)+.035*bow.x)*c.a;
 }
 // The flat quad has no vertices at the binding. Evaluate the seam from
 // page coordinates per fragment, including where the sheet meets the rim.
 if(pair>.5){
  float u=(uv.x-.5)/max(.001,bounds.y-bounds.x);
  if(abs(u)<.14){
   float t=u/.28+.5;
   float a=t<.5 ?
    (t<.34 ? .055*smoothstep(.18,.34,t) :
     t<.445 ? mix(.055,.16,(t-.34)/.105) :
     t<.493 ? mix(.16,.32,(t-.445)/.048) : mix(.32,.43,(t-.493)/.007)) :
    (t<.514 ? mix(.43,.24,(t-.5)/.014) :
     t<.58 ? mix(.24,.105,(t-.514)/.066) :
     t<.72 ? mix(.105,.025,(t-.58)/.14) : .025*(1.-smoothstep(.72,.85,t)));
   c.rgb=mix(c.rgb,vec3(.224,.153,.106)*c.a,a);
  }
 }
 c.rgb*=mix(vec3(1.),vec3(1.,.937,.796),aged);
 gl_FragColor=c;
}
"""
