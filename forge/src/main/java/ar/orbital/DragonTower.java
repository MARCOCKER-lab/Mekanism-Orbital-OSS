package ar.orbital;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Acceso de tripulación. El origen es el centro de la plataforma, sobre el hormigón. */
final class DragonTower {
    private static final double SHAFT=6.5, FLOOR=15.15, PIN=5.42, HINGE=-1.04;
    private static final int FRAME=0x33383e, JOINT=0x191e24, STEEL=0x606973, SILVER=0x98a3ab,
        TRIM=0xd0d7dc, GREEN=EMISSIVE|0x67edbc, LAMP=EMISSIVE|0xfff9eb, WARN=EMISSIVE|0xfda538;

    private DragonTower(){}

    // Los paquetes del controlador llegan cada segundo de cuenta atrás.
    static double clock(Machine pad,double flight){
        if(pad.countdown<=0)return flight>0?flight:-600;
        double dt=pad.getLevel()==null?0:pad.getLevel().getGameTime()-pad.receivedAt+Minecraft.getInstance().getFrameTime();
        return min(0,-pad.countdown+min(20,max(0,dt)));
    }

    private static double between(double t,double a,double b){return ease((t-a)/(b-a));}
    static double door(double t){return 1-between(t,-280,-205);}
    static double car(double t){return FLOOR*(between(t,-530,-415)-between(t,-255,-140));}
    static double retract(double t){return between(t,-200,-170);}
    static double swing(double t){return between(t,-170,-120);}

    static void draw(Hull h,double t){
        h.at(SHAFT,0,0);
        tower(h,t);
        lift(h,t);
        h.back();
        h.at(PIN,FLOOR,HINGE);
        h.turn(-90*swing(t));
        h.at(-PIN,0,-HINGE);
        arm(h,t);
        h.at(1.43*retract(t),0,0);
        room(h,t);
        h.back();h.back();h.back();
    }

    private static void tower(Hull h,double t){
        // La caja tiene dos aberturas. Se entra desde el sur y se sale al oeste.
        for(int side=-1;side<=1;side+=2){
            for(int end=-1;end<=1;end+=2){
                double x=.81*side,z=.96*end;
                h.box(x,.105,z,.253,.21,.43,JOINT);
                h.box(x,.253,z,.225,.086,.35,SAFETY);
                h.box(x,9.08,z,.172,17.78,.183,FRAME);
                h.box(x+side*.087,9.08,z,.051,17.78,.08,STEEL);
                h.box(x,17.87,z,.27,.19,.28,JOINT);
            }
            // Los carriles de la cabina llegan al cabezal del motor.
            h.box(.50*side,9.05,-.978,.087,17.82,.076,SILVER);
            h.box(.50*side,9.05,-1.054,.135,17.82,.079,FRAME);
            h.box(.5*side,17.78,1.025,.17,.07,.079,t<-200?GREEN:WARN);
            h.box(-1.034,FLOOR+.53,side*.784,.113,1.08,.126,JOINT);
            h.box(-.918,FLOOR+.946,side*.876,.251,.122,.157,STEEL);
        }
        for(int bay=0;bay<5;bay++){
            double bottom=bay*3.03;
            for(int s=-1;s<=1;s+=2){
                double z=s*.96,x=s*.81;
                h.box(0,bottom+3,z,1.83,.15,.218,STEEL);
                h.box(x,bottom+3,0,.202,.15,1.87,STEEL);
                h.box(x,bottom+3,.96,.24,.255,.246,FRAME);
                h.box(x,bottom+3,1.09,.115,.044,.042,AL);
                // Una diagonal por paño alterna la carga, sin cruzar el acceso.
                double angle=(bay%2==0?1:-1)*s;
                if(s<0||bay!=0){
                    h.at(0,bottom+1.50,z);
                    h.pose.mulPose(Axis.ZP.rotationDegrees((float)(angle*29)));
                    h.box(0,0,0,.106,3.29,.103,FRAME);
                    h.back();
                }
                h.at(x,bottom+1.50,0);h.pitch(angle*33);
                h.box(0,0,0,.094,3.53,.121,FRAME);
                h.back();
            }
        }
        // Poleas, carcasa y remate. Se distinguen los cables del ascensor de las guías fijas.
        h.box(0,17.765,.947,1.68,.223,.145,FRAME);
        h.box(0,17.98,0,2.02,.23,2.31,JOINT);
        h.box(0,18.25,0,1.87,.37,2.11,STEEL);
        h.box(0,18.49,0,2,.13,2.24,TRIM);
        h.box(0,18.27,1.069,1.45,.22,.055,JOINT);
        for(int i=-2;i<=2;i++)h.box(i*.24,18.27,1.102,.15,.106,.028,SILVER);
        for(int s=-1;s<=1;s+=2){
            h.box(s*.8,18.60,-.91,.164,.14,.164,FRAME);
            h.box(s*.8,18.704,-.91,.105,.085,.105,t<-200?GREEN:WARN);
        }
        // Placa fija y doble rodamiento del brazo, solidarios con el montante norte.
        h.box(-.94,FLOOR-.19,0,.54,.22,2.05,FRAME);
        h.box(-.96,FLOOR-.056,0,.34,.111,1.75,STEEL);
        h.at(PIN-SHAFT,FLOOR,HINGE);
        h.tube(-.45,2.96,.113,.113,JOINT);
        for(int i=0;i<2;i++){
            double a=i==0?-.32:2.35;
            h.box(.133,a,.053,.46,.237,.29,FRAME);
            h.tube(a-.105,.21,.192,.192,SILVER);
            h.tube(a-.031,.062,.201,.201,SAFETY);
        }
        h.back();
    }

    private static void lift(Hull h,double t){
        double y=car(t),length=17.9-y-2.36;
        double entry=between(t,-531,-519)-between(t,-140,-125);
        double exit=1-between(t,-423,-412)+between(t,-281,-262);
        h.at(0,y,0);
        h.box(0,-.057,0,1.61,.126,1.79,JOINT);
        h.box(0,.014,0,1.56,.023,1.70,STEEL);
        h.box(0,2.294,0,1.51,.132,1.69,FRAME);
        h.box(0,2.21,0,.79,.053,1.08,LAMP);
        h.box(0,.49,-.818,1.49,.96,.106,TRIM);
        h.box(0,.937,-.757,1.5,.105,.086,FRAME);
        h.box(.752,.49,0,.074,.96,1.61,STEEL);
        h.box(.725,.937,0,.089,.113,1.57,SAFETY);
        h.box(-.779,1.16,.776,.119,2.26,.178,FRAME);
        for(int s=-1;s<=1;s+=2){
            h.box(s*.5,2.36+length*.5,0,.038,length,.038,SILVER);
            h.box(s*.5,1.18,-.909,.197,2.30,.085,JOINT);
            h.box(s*.687,1.16,-.796,.14,2.26,.15,FRAME);
            h.box(.709,1.16,s*.738,.094,2.26,.135,FRAME);
            h.box(s*.735,.042,0,.050,.032,1.58,SAFETY);
            h.box(.62*s,.037,.752,.203,.022,.074,entry>.95?WARN:GREEN);
        }
        h.box(0,.58,-.756,.54,.38,.045,JOINT);
        for(int i=0;i<5;i++)h.box(.095*i-.19,.58,-.724,.060,.16,.027,5*y/FLOOR>i?GREEN:STEEL);
        // Barreras telescópicas. Nunca hay una barra a la altura de los ojos.
        gate(h,entry);
        h.at(0,0,0);h.turn(-90);gate(h,exit);h.back();
        h.back();
        // El desembarco tiene una barrera propia mientras no hay cabina en el piso.
        h.at(-.24,FLOOR,0);h.turn(-90);gate(h,1-between(t,-424,-408)+between(t,-290,-262));h.back();
    }

    private static void gate(Hull h,double close){
        if(close<.001)return;
        for(int s=-1;s<=1;s+=2){
            double span=.728*close;
            h.box(s*(.73-span*.5),.843,.79,span,.093,.068,SAFETY);
            h.box(s*(.73-span*.5),.476,.79,span,.061,.064,STEEL);
            h.box(s*(.73-span),.66,.79,.054,.476,.078,FRAME);
        }
    }

    private static void arm(Hull h,double t){
        // El pasillo encaja dentro de la sala blanca. Primero se recoge el fuelle
        // para dejar libre el casco. Sólo entonces puede girar el conjunto.
        h.box(4.257,-.099,0,2.342,.192,1.75,FRAME);
        h.box(4.257,-.008,0,2.342,.025,1.62,STEEL);
        h.box(4.257,2.16,0,2.342,.115,1.77,WHITE);
        h.box(4.257,2.084,0,1.84,.041,.26,LAMP);
        for(int s=-1;s<=1;s+=2){
            double z=s*.843;
            h.box(4.257,-.17,z,2.342,.192,.118,JOINT);
            h.box(4.257,.514,z,2.342,1.032,.087,TRIM);
            h.box(4.257,1.941,z,2.342,.351,.094,FRAME);
            h.box(4.257,1.048,s*.815,2.342,.104,.151,JOINT);
            h.box(4.257,1.038,s*.737,2.252,.037,.044,SAFETY);
            h.box(4.257,.014,s*.644,2.31,.023,.049,t<-200?GREEN:WARN);
            for(int i=0;i<3;i++){
                double x=3.19+1.056*i;
                h.box(x,.953,z,.084,2.295,.137,FRAME);
                h.box(x,1.927,s*.917,.046,.107,.026,WHITE);
            }
        }
        h.box(5.319,1.038,-.946,.194,2.522,.205,JOINT);
        h.box(5.307,2.256,0,.245,.124,1.927,STEEL);
    }

    private static void room(Hull h,double t){
        // La escotilla se abre hacia el costado sur. Su hoja queda dentro del
        // receso lateral, a ambos lados del umbral hay 1,07 bloques libres.
        h.box(2.363,-.292,0,1.626,.115,2.286,FRAME);
        h.box(2.363,.029,0,1.626,.04,2.214,AL);
        h.box(2.363,2.311,0,1.626,.112,2.289,WHITE);
        h.box(2.363,2.244,0,1.055,.042,.604,LAMP);
        h.box(1.601,.057,0,.364,.043,.985,FRAME);
        // El faldón de acceso sigue la pendiente del cono sin cubrir su tapa.
        h.box(1.596,2.175,0,.108,.234,2.202,WHITE);
        h.at(1.181,1.965,0);h.pose.mulPose(Axis.ZP.rotationDegrees(16));
        h.box(0,0,0,.884,.082,2.32,TRIM);
        h.box(-.406,-.009,0,.096,.116,2.338,FRAME);
        h.box(.243,-.052,0,.128,.032,.782,LAMP);
        h.back();
        h.box(.837,1.735,0,.088,.177,2.178,JOINT);
        for(int s=-1;s<=1;s+=2){
            h.box(2.363,1.116,s*1.129,1.626,2.364,.108,WHITE);
            h.box(1.373,1.011,s*1.128,.422,2.02,.102,TRIM);
            h.box(1.017,1.251,s*1.128,.33,1.228,.095,TRIM);
            h.box(1.191,.353,s*1.124,.092,.72,.102,FRAME);
            h.box(.847,1.243,s*1.124,.092,1.249,.102,FRAME);
            h.box(.863,1.363,s*.998,.095,.785,.245,JOINT);
            h.box(.871,1.58,s*.844,.084,.348,.114,JOINT);
            h.box(2.363,.118,s*1.085,1.615,.126,.08,STEEL);
            h.box(2.363,-.151,s*1.129,1.626,.417,.149,JOINT);
            h.box(2.363,.488,s*1.197,1.626,.176,.055,FRAME);
            h.box(2.363,.488,s*1.232,1.521,.045,.015,t<-200?GREEN:WARN);
            for(int entry=0;entry<2;entry++){
                double x=1.61+entry*1.506;
                h.box(x,1.112,s*1.139,.131,2.409,.151,TRIM);
                h.box(x,.075,s*.683,.05,.058,.242,SAFETY);
            }
        }
        h.box(2.34,1.538,-1.049,.482,.591,.092,FRAME);
        h.box(2.34,1.539,-.996,.411,.494,.023,JOINT);
        h.box(2.34,1.696,-.976,.315,.054,.026,t<-205?GREEN:WARN);
        h.box(2.34,1.405,-.976,.311,.046,.026,SILVER);
        h.box(2.282,1.549,-.976,.194,.047,.026,TRIM);
    }
}
