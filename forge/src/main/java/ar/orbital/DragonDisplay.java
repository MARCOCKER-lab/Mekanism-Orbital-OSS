package ar.orbital;

import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.level.Level;
import static ar.orbital.DragonReturn.*;
import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Representación exterior de Dragon. Sólo consume los datos de la entidad de vuelo. */
final class DragonDisplay {
    private DragonDisplay(){}

    // TIME se replica cada cinco ticks. Extrapolar como máximo ese intervalo
    // evita tirones en las telas sin avanzar la animación si se congela el vuelo.
    private static final WeakHashMap<Craft,Clock> clocks=new WeakHashMap<>();
    private static final class Clock {
        int age=Integer.MIN_VALUE,at;
        double read(Craft c,float partial){
            int reported=c.getEntityData().get(Craft.TIME);
            if(age!=reported){at=c.tickCount;age=reported;}
            return age+(c.getEntityData().get(Craft.NAV)==Craft.BLOCKED?0:min(5,max(0,c.tickCount-at+partial)));
        }
    }
    private static double step(double tick,double start,double end){return ease((tick-start)/(end-start));}

    static void hatch(Hull h,double opened){
        FalconHull.trunk(h);
        FalconHull.capsule(h,0,clip(opened),0);
    }

    static void moored(Hull h){orbit(h,false,1800);}

    static double clock(Craft c,float partial){
        return clocks.computeIfAbsent(c,k->new Clock()).read(c,partial);
    }

    static void render(Hull h,Craft c,float partial){
        double t=clock(c,partial);
        boolean back=c.type().equals("dragon_down");
        if(c.level().dimension()==Orbital.ORBIT)orbit(h,back,t);
        else if(back)descent(h,t,water(c));
        else{
            double u=step(t,700,1800);
            h.at(0,1.15*u,-.45*u);h.pitch(90*u);
            FalconHull.trunk(h);
            FalconHull.capsule(h,step(t,490,625),0,0);
            h.back();
        }
    }

    private static void orbit(Hull h,boolean away,double t){
        double free=away?step(t,UNDOCK,TRUNK):0;
        double orient=away?step(t,CONE+48,ORBIT_END):0;
        double open=away?1-step(t,CONE,CONE+44):1;
        // Puerto en +Z. El plano de la corona queda a 2,50 m del origen.
        if(away&&t>TRUNK){
            // El tronco sigue en su trayectoria original cuando la cápsula cambia de actitud.
            double s=t-TRUNK,coast=s*step(s,0,38);
            h.at(coast*.057,1.05-coast*.026,-.45-.078*s);
            h.pitch(90);h.turn(s*.21);h.pitch(s*.16);
            FalconHull.trunk(h);h.back();
        }
        h.at(0,1.15-.10*free-1.05*orient,-.45*(1-orient));
        h.pitch(90-106*orient);
        h.at(0,-FalconHull.SHIELD*orient,0);
        if(!away||t<=TRUNK)FalconHull.trunk(h);
        double port=away?1-step(t,-44,-20):step(t,1740,1795);
        FalconHull.capsule(h,open,0,0,port);
        if(away&&t>BURN&&t<BURN_END){
            double u=step(t,BURN,BURN+17)*(1-step(t,BURN_END-17,BURN_END));
            for(int i=0;i<4;i++){
                h.at(0,0,0);h.turn(i*90+45);h.at(0,2.53,.78);h.pitch(15);
                h.tube(0,.067,.052,.081,DARK);
                h.tube(.067,.17*u,.063,.054,EMISSIVE|0xe1ffff);
                h.tube(.067+.17*u,(.59+.072*sin(t*.61+i))*u,.054,.001,EMISSIVE|0x78bcde);
                h.back();h.back();
            }
        }
        h.back();h.back();
    }

    private static double attitude(double t,boolean sea){
        double sway=(3.0*sin(t*.104)+1.3*sin(t*.043))*step(t,DROGUES,DROGUES+70)*(1-step(t,TOUCH-70,TOUCH));
        double pitch=-16*(1-step(t,210,DROGUES+50))+sway;
        if(t>=TOUCH&&sea)pitch=7*sin((t-TOUCH)*.154)*exp((TOUCH-t)*.032)*(1-step(t,END-22,END));
        return pitch;
    }

    private static void descent(Hull h,double t,boolean sea){
        double pitch=attitude(t,sea);
        h.at(0,0,0);h.pitch(pitch);h.at(0,-FalconHull.SHIELD,0);
        FalconHull.capsule(h,0,step(t,END-20,END-2),step(t,58,DROGUES-25));
        h.back();h.back();
        double a=toRadians(pitch);
        if(t>=DROGUES&&t<MAINS+65)
            for(int i=0;i<2;i++)canopy(h,t,i,true,a,sea);
        if(t>=MAINS&&t<END)
            for(int i=0;i<4;i++)canopy(h,t,i,false,a,sea);
    }

    // La transparencia se emite una vez terminado el casco opaco, nunca en la cámara de cabina.
    static void entryGlow(Hull h,Craft c,float partial,MultiBufferSource buf){
        if(c.level().dimension()!=Level.OVERWORLD||c.getEntityData().get(Craft.NAV)!=Craft.DESCENT)return;
        double t=clock(c,partial),heat=step(t,29,150)*(1-step(t,234,DROGUES-33));
        if(heat<=0)return;
        double pitch=attitude(t,false);
        h.at(0,0,0);h.pitch(pitch);
        DragonPlasma.draw(h.pose.last(),buf,t,heat,pitch);
        h.back();
    }

    // Las bandas alternan entre paños. Las cintas de carga parten de la
    // cápsula y se bifurcan antes de tocar el dobladillo de cada gajo.
    private static final double[] RADII={1,.99,.944,.791,.57,.31,.115};
    private static final double[] HEIGHTS={0,.064,.32,.595,.777,.873,.907};
    private static final int CORD=0xb8b4a8,STRAP=0xac9980;
    private static void canopy(Hull h,double t,int i,boolean drogue,double pitch,boolean sea){
        double dt=t-(drogue?DROGUES:MAINS)-i*(drogue?1.9:2.7);
        if(dt<=0)return;
        double angle=drogue?i*PI:PI/4+i*PI/2,dx=cos(angle),dz=sin(angle);
        double deploy=step(dt,0,drogue?14:19);
        double inflate=drogue?step(dt,10,69):
            .29*step(dt,12,49)+.42*step(dt,52,87)+.29*step(dt,89,120);
        double drop=t-(drogue?MAINS:TOUCH+12),fall=step(drop,0,drogue?61:82);
        // Recoger las velas antes de dejar el modelo estacionado en la costa.
        double fold=drogue?0:step(t,TOUCH+61,END-1);
        if(fold>=1)return;
        double radius=(drogue?1.41:3.02)*(.035*deploy+.965*inflate)*(1-.43*fall)*(1-fold);
        double span=(drogue?2.2:4.95)+.14*sin(t*.064+i*2);
        double spread=.83+(span-.83)*deploy+(drogue?4.4:1.74)*fall;
        double base=1.54+deploy*((drogue?5.25:8.86)+.25*cos(t*.071+i*1.6));
        double top=base*(1-fall)+(drogue?base+4.2:sea?.31:.121)*fall;
        double height=(drogue?1.4:3.07)*deploy*(.57+.43*inflate)*(1-.968*fall)*(1-fold);
        // Raíz solidaria al hombro del casco incluso durante su oscilación.
        double sy=2.42-FalconHull.SHIELD,sz=1.006*dz;
        double x0=1.006*dx,y0=sy*cos(pitch)-sz*sin(pitch),z0=sy*sin(pitch)+sz*cos(pitch);
        double x=spread*dx+.19*deploy*sin(.029*t)+.17*fall,y=top,z=spread*dz+.29*deploy*cos(.032*t);
        double riser=.27*deploy;
        double ax=x0+(x-x0)*riser,ay=y0+(y-y0)*riser,az=z0+(z-z0)*riser;
        if(drop<=0){
            h.box(x0,y0,z0,.09,.08,.09,STRAP);
            line(h,x0,y0,z0,ax,ay,az,.036,STRAP);
        }else{
            // Tras el corte las cuerdas ya no arrastran la cápsula.
            ax+=(x-ax)*fall;az+=(z-az)*fall;
            ay+=(top-ay)*fall;
        }
        ax+=(x-ax)*fold;ay+=(y-ay)*fold;az+=(z-az)*fold;
        int n=drogue?12:20;
        for(int g=0;g<n;g++){
            double a=g*TAU/n,u=cos(a),v=sin(a);
            double rimY=y+fall*(1-fold)*.103*sin(g*2+i);
            line(h,ax,ay,az,x+u*radius,rimY,z+v*radius,drogue?.012:.017,CORD);
        }
        h.at(x,y,z);
        sail(h,radius,height,n,i,t,fall*(1-fold),drogue);
        h.back();
    }

    private static void sail(Hull h,double radius,double height,int n,int id,double t,double fall,boolean drogue){
        for(int j=0;j<n;j++){
            // Dos facetas por gajo, inflado entre costuras. La abertura superior
            // permanece libre durante todo el descenso.
            boolean orange=(j/2%2==0)^drogue;
            double a=TAU*j/n;
            for(int side=0;side<2;side++){
                double start=a+TAU*.5*side/n,end=start+TAU*.5/n;
                double x=cos(start),z=sin(start),X=cos(end),Z=sin(end);
                double puff=.032*(1-fall)+.010*sin(j*4.1+t*.15);
                double lift1=side==0?0:puff,lift2=side==1?0:puff;
                double panel=j+side*.5;
                double fold1=.103*fall*sin(panel*2+id);
                double fold2=.103*fall*sin(((panel+.5)%n)*2+id);
                for(int k=0;k<RADII.length-1;k++){
                    boolean band=k==0||k==5;
                    int color=band?(orange?0xeee9dc:0xd94918):
                        orange?(side==0?0xf06424:0xe55318):(side==0?0xfffcf3:0xe4e7de);
                    double r=radius*RADII[k],s=radius*RADII[k+1],y=height*HEIGHTS[k],Y=height*HEIGHTS[k+1];
                    double nr=Y-y,ny=r-s,len=hypot(nr,ny);
                    if(len<1e-7)continue;
                    nr/=len;ny/=len;
                    double p=k==0?0:lift1,q=k==0?0:lift2;
                    h.dot(x*r*(1+p),y+fold1+p*height,z*r*(1+p),x*nr,ny,z*nr,color);
                    h.dot(x*s*(1+lift1),Y+fold1+lift1*height,z*s*(1+lift1),x*nr,ny,z*nr,color);
                    h.dot(X*s*(1+lift2),Y+fold2+lift2*height,Z*s*(1+lift2),X*nr,ny,Z*nr,color);
                    h.dot(X*r*(1+q),y+fold2+q*height,Z*r*(1+q),X*nr,ny,Z*nr,color);
                }
            }
        }
    }

    private static void line(Hull h,double a,double b,double c,double x,double y,double z,double width,int color){
        double dx=x-a,dy=y-b,dz=z-c,d=hypot(dx,dz),len=hypot(d,dy);
        if(len<.002)return;
        h.at((x+a)*.5,(y+b)*.5,(z+c)*.5);
        h.turn(toDegrees(atan2(dx,dz)));h.pitch(toDegrees(atan2(d,dy)));
        h.box(0,0,0,width,len,width,color);h.back();
    }
}
