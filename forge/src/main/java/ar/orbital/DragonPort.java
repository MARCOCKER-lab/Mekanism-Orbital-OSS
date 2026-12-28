package ar.orbital;

import com.mojang.math.Axis;
import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Adaptador del mamparo norte. El eje es el de DragonDisplay.moored, a 1,15 m del piso. */
final class DragonPort {
    private DragonPort(){}
    private static final int SHELL=0xdce2e3, EDGE=0x94a1a7, STEEL=0x69757e,
        TRACK=0x393f46, RUBBER=0x191e24, DEEP=0x0e161b, LAMP=0xfff9eb, READY=0x73ffd2,
        AMBER=0xffd377, SHADE=0x4b555c;
    private static final int N=24;
    private static final double[] X=new double[N+1],Y=new double[N+1];
    static {
        for(int i=0;i<=N;i++){X[i]=cos(TAU*i/N);Y[i]=sin(TAU*i/N);}
    }

    // Perfil de revolución alrededor de Z. Usar los mismos vértices en juntas y biseles.
    private static void band(Hull h,double r,double z,double R,double Z,int color){
        double length=hypot(R-r,Z-z);
        if(length<1e-7)return;
        double nz=(R-r)/length,radial=(z-Z)/length;
        for(int i=0;i<N;i++){
            double nx=(X[i]+X[i+1])*.5*radial,ny=(Y[i]+Y[i+1])*.5*radial;
            h.dot(X[i]*r,Y[i]*r,z,nx,ny,nz,color);
            h.dot(X[i]*R,Y[i]*R,Z,nx,ny,nz,color);
            h.dot(X[i+1]*R,Y[i+1]*R,Z,nx,ny,nz,color);
            h.dot(X[i+1]*r,Y[i+1]*r,z,nx,ny,nz,color);
        }
    }

    static void draw(Hull h,boolean docked,double opening){
        double u=clip(opening);
        int signal=u>0&&u<1?AMBER:docked?READY:STEEL;
        h.at(0,1.15,-4.5);h.turn(180);
        // La corona de la nave termina en z=-4,50. Los salientes se apoyan
        // por fuera de su radio para no atravesar el aro ni sus ocho pestillos.
        if(!docked){
            band(h,0,.007,.46,.007,DEEP);
            band(h,.46,.007,.46,.044,RUBBER);
            band(h,.46,.044,.605,.044,AL);
            band(h,.605,.044,.63,.011,STEEL);
        }
        band(h,docked?.607:.63,.011,.717,.011,TRACK);
        band(h,.717,.011,.754,.077,STEEL);
        band(h,.754,.077,.795,.077,RUBBER);
        band(h,.795,.077,.838,.099,WHITE);
        band(h,.838,.099,.998,.099,SHELL);
        band(h,.998,.099,1.073,.033,EDGE);
        band(h,1.073,.033,1.088,-.002,TRACK);
        for(int i=0;i<12;i++){
            h.at(0,0,0);h.pose.mulPose(Axis.ZP.rotationDegrees(30*i));
            h.box(0,.915,.1,.094,.092,.014,STEEL);
            h.box(0,.915,.108,.046,.046,.009,TRACK);
            if(i%3==0){
                h.box(0,.778,.091,.186,.074,.02,RUBBER);
                h.box(0,.778,.104,.125,.031,.009,signal);
            }
            h.back();
        }
        h.back();

        h.at(0,1.15,-3.5);
        // El fondo permanece detrás de las hojas incluso con la estación vacía.
        band(h,0,.005,.418,.005,DEEP);
        if(u>0){
            // El reborde iluminado y los travesaños dejan ver el conducto al abrirse las hojas.
            for(int i=0;i<4;i++){
                double r=.196+.057*i,z=.006+i*.001;
                band(h,r,z,r+.02,z,i==0?READY:TRACK);
                for(int s:new int[]{-1,1})h.box(s*(r+.01),0,z+.00055,.016,.077,.0008,LAMP);
            }
            h.box(0,.065,.010,.215,.042,.003,STEEL);
            h.box(0,-.014,.010,.174,.098,.003,RUBBER);
            h.box(0,-.096,.010,.166,.023,.003,AL);
        }
        band(h,.418,.005,.451,.007,docked?EDGE:SHADE);
        band(h,.451,.007,.515,.009,TRACK);
        band(h,.515,.009,.643,.013,SHADE);
        band(h,.643,.013,.671,.081,RUBBER);
        band(h,.671,.081,.735,.123,EDGE);
        band(h,.735,.123,.79,.123,WHITE);
        band(h,.79,.123,.811,.092,TRACK);
        band(h,.811,.092,.969,.092,SHELL);
        band(h,.969,.092,1.043,.039,STEEL);
        band(h,1.043,.039,1.059,-.002,TRACK);
        for(int i=0;i<8;i++){
            h.at(0,0,0);h.pose.mulPose(Axis.ZP.rotationDegrees(45*i));
            double release=.042*ease(u*5);
            h.box(0,.882,.097,.164,.137,.025,EDGE);
            h.box(0,.867+release,.116,.116,.104,.024,TRACK);
            h.box(0,.851+release,.13,.078,.037,.011,i%2==0?signal:AL);
            h.back();
        }
        double gap=.007+.652*ease((u-.16)/.84);
        if(gap<.658){
            leaf(h,-1,gap);leaf(h,1,gap);
        }
        // Indicador de presencia sobre el eje de la escotilla.
        h.box(0,1.231,.024,.86,.208,.048,STEEL);
        h.box(0,1.231,.052,.794,.154,.028,DEEP);
        for(int i=-1;i<=1;i++)h.box(.232*i,1.231,.069,.174,.057,.012,docked?signal:i==0?AMBER:TRACK);
        h.back();
    }

    // Dos hojas cautivas. El borde de cada una se recorta contra el paso
    // circular al deslizarse, sin invadir la consola ni el pasillo.
    private static void leaf(Hull h,int side,double gap){
        double r=.659,a=acos(gap/r);
        for(int i=0;i<12;i++){
            double t0=a*(i/6.0-1),t1=a*((i+1)/6.0-1);
            double y0=r*sin(t0),y1=r*sin(t1);
            int tone=side>0?SHELL:0xd2dadd;
            h.dot(side*gap,y0,.047,0,0,1,tone);
            h.dot(side*r*cos(t0),y0,.047,0,0,1,tone);
            h.dot(side*r*cos(t1),y1,.047,0,0,1,tone);
            h.dot(side*gap,y1,.047,0,0,1,tone);
        }
        double height=r*sin(a),width=min(.032,r-gap);
        h.box(side*(gap+width*.5),0,.049,width,2*height,.014,STEEL);
        double left=min(.11,.622-gap);
        if(left>.002){
            double x=side*(gap+.023+left*.5);
            h.box(x,0,.058,left,.325,.016,TRACK);
            h.box(x,0,.075,left*.51,.218,.028,AL);
            h.box(x,.121,.076,left*.53,.026,.023,SAFETY);
        }
    }

    // La cámara avanza por la esclusa mientras la pared física sigue sellando
    // el módulo. La proyección conserva el ángulo aparente de cada aro al ojo.
    private static double plane(double d){return -.054-.001*d;}
    private static double apparent(double radius,double d){return -plane(d)*radius/d;}
    private static void rail(Hull h,double r,double a,double R,double b){
        // Carriles sólidos en las juntas de los paños, delante del revestimiento.
        for(int i=3;i<N;i+=6){
            double u=X[i],v=Y[i];
            h.dot((u-.054*v)*r,(v+.054*u)*r,plane(a)+.00008,-u,-v,0,SHADE);
            h.dot((u+.054*v)*r,(v-.054*u)*r,plane(a)+.00008,-u,-v,0,SHADE);
            h.dot((u+.054*v)*R,(v-.054*u)*R,plane(b)+.00008,-u,-v,0,SHADE);
            h.dot((u-.054*v)*R,(v+.054*u)*R,plane(b)+.00008,-u,-v,0,SHADE);
        }
    }
    static double crossing(double tick){
        return ease(1+(tick+DragonBoarding.COUNTDOWN)/DragonBoarding.TRANSIT);
    }
    static void tunnel(Hull h,double tick){
        double travel=4.4*crossing(tick);
        double depth=.9-travel;
        double end=depth+4.3;
        // Costillas del adaptador, junta de captura y revestimiento de Dragon.
        for(int i=0;i<6;i++){
            double a=depth+i*.5,b=a+.5;
            if(b<=.085)continue;
            double r=i<2?.643-.091*i:.461;
            double R=i<2?r-.091:r;
            double f=max(.085,a),v=min(b,f+.037);
            double start=apparent(r+(R-r)*(f-a)*2,f),rim=apparent(r+(R-r)*(v-a)*2,v);
            band(h,rim,plane(v),start,plane(f),a<.085?STEEL:i==2?READY:i%2==0?LAMP:TRACK);
            double far=apparent(R,b);
            band(h,far,plane(b),rim,plane(v),i==2?TRACK:i%2==0?EDGE:STEEL);
            if(i!=2&&b>v)rail(h,rim,v,far,b);
        }
        double last=depth+3;
        double f=max(.085,last);
        double finish=apparent(.89,end);
        double lip=apparent(.461+.429*(f-last)/1.30,f);
        band(h,finish,plane(end),lip,plane(f),SHELL);
        rail(h,lip,f,finish,end);
        // Respaldo acolchado y barras luminosas de la cabina vista desde el acople.
        double scale=-plane(end)/end;
        h.at(0,0,plane(end));
        h.pose.scale((float)scale,(float)scale,(float)scale);
        band(h,0,0,.836,0,SHADE);
        band(h,.836,0,.89,0,EDGE);
        for(int i=-1;i<=1;i+=2){
            h.box(i*.303,-.053,.005,.513,.914,.009,TRACK);
            h.box(i*.303,.026,.014,.427,.876,.009,RUBBER);
            h.box(i*.303,.342,.024,.306,.192,.01,STEEL);
            for(int s=-1;s<=1;s+=2){
                h.box(i*.303+s*.194,-.069,.024,.037,.565,.01,EDGE);
                h.at(i*.303+s*.071,.082,.025);
                h.pose.mulPose(Axis.ZP.rotationDegrees(-18*s));
                h.box(0,0,0,.048,.323,.009,SHADE);
                h.back();
            }
            h.box(i*.303,-.101,.025,.34,.041,.01,SHADE);
            h.box(i*.303,-.101,.033,.084,.076,.012,EDGE);
            h.box(i*.303,-.101,.042,.049,.039,.01,SAFETY);
            h.box(i*.303,-.355,.026,.337,.076,.009,TRACK);
            h.box(i*.641,.07,.015,.028,.456,.013,LAMP);
            h.box(i*.303,-.51,.02,.145,.024,.018,READY);
        }
        h.back();
    }
}
