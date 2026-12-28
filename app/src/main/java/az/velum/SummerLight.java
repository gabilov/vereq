package az.velum;

import java.util.Arrays;
import java.util.Random;
import static java.lang.Math.*;

/** Optical transmission through a moving canopy, projected onto a fixed window. */
public final class SummerLight {
    public static final int W=256, H=148;
    private static final int BRANCHES=19, LEAVES=13;
    private final float[] window=new float[W*H], sky=new float[W*H];
    private final float[] soft=new float[W*H];
    private final int[] argb=new int[W*H];
    private final Leaf[] leaves=new Leaf[BRANCHES*LEAVES];
    private final float[] bx=new float[BRANCHES], by=new float[BRANCHES];
    private static class Leaf {
        float x,y,r,angle,phase,aspect;
    }
    private static float ease(float t){
        t=max(0,min(1,t));
        return t*t*(3-2*t);
    }
    public SummerLight(){
        // Window jambs and the narrow shadow of the muntin remain stationary.
        for(int y=0;y<H;y++)for(int x=0;x<W;x++){
            float d=x-y*.82f;
            float aperture=ease((d+84)/43)*ease((176-d)/52);
            float glass=.32f+.68f*ease((abs(d-64)-3)/10);
            float rim=ease(y/18f)*ease((H-1-y)/16f)*ease(x/12f)*ease((W-1-x)/12f);
            window[y*W+x]=rim*aperture*glass*(.98f-.24f*x/W);
        }
        Random rng=new Random(614);
        for(int b=0;b<BRANCHES;b++){
            bx[b]=(b%5)*53+4+rng.nextFloat()*26;
            by[b]=(b/5)*41+3+rng.nextFloat()*23;
            for(int k=0;k<LEAVES;k++){
                Leaf l=leaves[b*LEAVES+k]=new Leaf();
                float a=rng.nextFloat()*6.283f;
                float r=5+27*rng.nextFloat();
                l.x=r*(float)cos(a);l.y=.76f*r*(float)sin(a);
                l.r=8+rng.nextFloat()*9;
                l.aspect=.42f+.29f*rng.nextFloat();
                l.angle=a+.62f*rng.nextFloat();
                l.phase=6.28f*rng.nextFloat();
            }
        }
    }
    // Soft penumbra, wider for leaves farther from the receiving surface.
    private void shade(float x,float y,float a,float radius,float aspect,float density){
        float ux=(float)cos(a)/radius,uy=(float)sin(a)/radius;
        int x0=max(0,(int)(x-radius)),x1=min(W-1,(int)(x+radius));
        int y0=max(0,(int)(y-radius)),y1=min(H-1,(int)(y+radius));
        for(int j=y0;j<=y1;j++){
            float v=j-y;
            for(int i=x0;i<=x1;i++){
                float u=i-x;
                float p=u*ux+v*uy,q=(v*ux-u*uy)/aspect;
                float f=1-p*p-q*q;
                if(f>0)sky[j*W+i]*=1-density*ease(f*1.12f);
            }
        }
    }
    // Reuses its output. Call only from the rendering coroutine.
    public int[] render(double seconds){
        Arrays.fill(sky,1f);
        for(int b=0;b<BRANCHES;b++){
            double t=.68*seconds-bx[b]*.005-by[b]*.002;
            double gust=.5+.5*sin(.384*t+.71*sin(.173*t));
            double air=.26+.74*gust*gust;
            double wind=air*(sin(t*1.04)+.32*sin(t*1.83+.67*b));
            float x=bx[b]+(float)(10*wind+3.8*sin(.68*t+b));
            float y=by[b]+(float)(3.4*wind+2.6*sin(.85*t+.91*b));
            float angle=(float)(.14*wind+.087*sin(1.22*t+b));
            float c=(float)cos(angle),s=(float)sin(angle);
            for(int k=0;k<LEAVES;k++){
                Leaf l=leaves[b*LEAVES+k];
                float flutter=(float)(air*sin(t*(1.62+.14*k)+l.phase));
                float px=x+c*l.x-s*l.y+1.7f*flutter;
                float py=y+s*l.x+c*l.y+1.2f*flutter;
                shade(px,py,l.angle+angle+.25f*flutter,l.r,l.aspect+.075f*flutter,b%3==0?.54f:.76f);
            }
        }
        // The sun has a finite angular diameter. Integrate neighbouring rays
        // horizontally and vertically before applying the window aperture.
        for(int i=0;i<sky.length;i++){
            soft[i]=i<2 || i>=sky.length-2 ? sky[i] :
                (sky[i-2]+4*sky[i-1]+6*sky[i]+4*sky[i+1]+sky[i+2])*.0625f;
        }
        for(int i=0;i<argb.length;i++){
            float visible=i<2*W || i>=sky.length-2*W ? soft[i] :
                (soft[i-2*W]+4*soft[i-W]+6*soft[i]+4*soft[i+W]+soft[i+2*W])*.0625f;
            float light=(visible-.49f)*window[i];
            int opacity=round(abs(light)*(light>0?133:109));
            argb[i]=(opacity<<24)|(light>0?0xffdc8c:0x231727);
        }
        return argb;
    }
}
