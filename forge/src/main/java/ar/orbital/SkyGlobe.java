package ar.orbital;

import java.util.ArrayList;
import java.util.SplittableRandom;

import static java.lang.Math.*;

/** Texturas propias en longitud y latitud. Sólo cambia el muestreo al girar la Tierra. */
final class SkyGlobe {
    private static final int WIDTH = 256, MASK = WIDTH - 1;
    private final int[] surface = new int[WIDTH * WIDTH / 2];
    private final int[] night = new int[surface.length];
    private final int[] clouds = new int[surface.length];

    // Siluetas simplificadas para conservar costas legibles a 40 píxeles.
    private static final int[][] CONTINENTS = {
        {-168,66,-153,71,-125,69,-99,75,-68,75,-80,60,-55,53,-76,39,-81,24,-85,31,-97,26,-90,18,-81,9,-84,7,-105,20,-125,47,-132,57,-150,60},
        {-81,9,-69,12,-51,4,-49,-1,-35,-6,-40,-20,-51,-30,-65,-46,-67,-56,-75,-52,-72,-20,-81,-5},
        {-73,78,-42,84,-18,79,-22,67,-45,59,-57,65},
        {-17,14,-13,28,-5,36,12,37,32,31,43,12,51,11,42,-4,36,-20,24,-35,16,-33,12,-14,8,3,-10,5},
        {-9,36,-9,43,2,49,13,54,5,60,22,71,48,68,61,72,104,76,136,71,175,67,165,55,146,56,133,40,119,24,109,20,105,8,96,18,88,22,77,8,68,24,58,26,49,15,36,30,34,41,23,38,12,44,5,43},
        {112,-23,128,-14,140,-17,144,-11,154,-27,148,-38,128,-32,114,-35},
        {96,4,107,-3,119,6,121,-4,113,-8,103,-6},
        {131,-2,148,-5,151,-10,136,-8},
        {129,31,141,44,144,42,138,34},
        {-8,51,-4,59,1,52},
        {43,-24,48,-13,50,-18,46,-26}
    };

    private static boolean land(double x,double y){
        if(y < -71 + 5*sin(x*.06))return true;
        for(int[] p:CONTINENTS){
            boolean hit=false;
            for(int i=0,j=p.length-2;i<p.length;j=i,i+=2){
                if((p[i+1]>y)!=(p[j+1]>y) && x<p[i]+(p[j]-p[i])*(y-p[i+1])/(p[j+1]-p[i+1]))hit=!hit;
            }
            if(hit)return true;
        }
        return false;
    }

    SkyGlobe(){
        var rng = new SplittableRandom(0x4f5242);
        for(int i=0;i<surface.length;i++){
            double u=((i&MASK)+.5)*2*PI/WIDTH-PI,v=((i/WIDTH)+.5)*2*PI/WIDTH-PI/2;
            double variation=sin(15*u+5*v)+cos(17*v-8*u)+.5*sin(35*u+24*v);
            double lon=toDegrees(u)+variation, lat=toDegrees(v)+rng.nextDouble(-.75,.75);
            boolean solid=land(lon,lat);
            boolean ice=abs(lat)>72+variation*2;
            boolean desert=abs(abs(lat)-24)<6+variation*2 && (lon>-18||lon< -90);
            int biome=abs(lat)<15 ? 0x429279 : 0x74a573;
            int sea=variation>.9 ? 0x196ba7 : 0x15569a;
            surface[i]=ice ? 0xd8ecfa : solid ? (desert ? 0xcba87a : biome) : sea;
            boolean city=solid&&!ice&&!desert&&abs(lat)<57&&rng.nextInt(17)==0;
            night[i]=city ? 0xe6a259 : solid ? 0x11223b : 0x08152e;
            double band=sin(23*v+1.9*sin(8*u+3*v)+.55*cos(19*u-v))+cos(6*u+13*v)+.38*variation;
            clouds[i]=band>1.45 ? 226 : band>1.08 ? 121 : 0;
        }
    }

    record Pixel(float x,float y,float z,int index,int rock) {}
    // Proyección de una esfera. Las normales, longitudes y cráteres se calculan una sola vez.
    static Pixel[] disc(int radius){
        var grid=new ArrayList<Pixel>();
        for(int y=-radius;y<radius;y++)for(int x=-radius;x<radius;x++){
            double a=(x+.5)/radius,b=(y+.5)/radius,q=a*a+b*b;
            if(q>1)continue;
            double z=sqrt(1-q);
            int u=(int)((atan2(a,z)+PI)*WIDTH/(2*PI));
            int v=(int)((asin(b)+PI/2)*WIDTH/(2*PI));
            grid.add(new Pixel((float)a,(float)b,(float)z,v*WIDTH+u,rock(a,b)));
        }
        return grid.toArray(Pixel[]::new);
    }

    private static final double[][] CRATERS={
        {-.43,.27,.29},{.33,.34,.18},{.59,.05,.15},{-.07,.1,.13},
        {.24,-.12,.1},{-.29,-.25,.08},{-.14,-.61,.08},{.6,-.32,.05}
    };
    private static int rock(double a,double b){
        double terrain=sin(10*a+3*b)+cos(11*b-4*a)+.5*sin(25*a-17*b);
        for(var crater:CRATERS){
            double dx=a-crater[0],dy=b-crater[1],r=crater[2];
            double d=(dx*dx+dy*dy)/(r*r)+.14*terrain;
            if(d<.82)return dy<0 ? 0x777889 : 0x5b6071;
            if(d<1.14)return dy>0 ? 0xdadbe4 : 0x9295a3;
        }
        return terrain>.95 ? 0xc2c5ce : terrain<-.85 ? 0x9499a9 : 0xaaaebc;
    }

    private static int mix(int a,int b,int alpha){
        int inv=256-alpha;
        return ((((a&0xff00ff)*inv+(b&0xff00ff)*alpha)>>>8)&0xff00ff)
            | ((((a&0xff00)*inv+(b&0xff00)*alpha)>>>8)&0xff00);
    }
    private static int weight(double value){
        return (int)(256*max(0,min(1,value)));
    }
    static int moon(Pixel p,double light){
        return mix(0x111625,p.rock,weight(.045+max(0,light+.09)*.88));
    }
    // Longitud en pasos de 1/256 de texel para que las costas y luces no salten cada 5 s.
    static int offset(long ticks,long period){
        return (int)(floorMod(ticks,period)*WIDTH*256/period);
    }
    private static int sample(int[] palette,int index,int offset){
        int row=index&~MASK,lon=index+(offset>>8);
        return mix(palette[row|(lon&MASK)],palette[row|((lon+1)&MASK)],offset&255);
    }
    int earth(Pixel p,double light,int spin,int wind){
        int cloud=sample(clouds,p.index,spin+wind);
        int day=mix(sample(surface,p.index,spin),0xfafcff,cloud);
        int dark=mix(sample(night,p.index,spin),0x455779,cloud/4);
        int sun=weight(.22+2.8*light);
        int lit=mix(dark,day,weight(.42*sun/256+.6*max(0,light)));
        // La línea azul del limbo se atenúa también al entrar en eclipse.
        if(p.z>.52)return lit;
        int rim=mix(0x284b83,0x95e4ff,sun);
        return mix(lit,rim,weight((.52-p.z)*(.52-p.z)*4));
    }
}
