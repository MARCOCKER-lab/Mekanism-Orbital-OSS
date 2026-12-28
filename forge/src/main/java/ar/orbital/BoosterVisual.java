package ar.orbital;

import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;

import static ar.orbital.Hull.*;
import static java.lang.Math.*;

/** Equipamiento Mk2. Todas las poses se derivan del controlador que tiene la
 * matrícula. No se crean entidades temporales ni se corre un reloj por cliente. */
final class BoosterVisual {
    private BoosterVisual(){}
    private static final int STEEL=0x657682, BRONZE=0xbc6939, OK=0x73ffd2, WAIT=0xffd377;
    private static final double PIN_A=22.1, LEAD=2200-BoosterRecovery.CAPTURE;
    private static double step(double f,double a,double b){return ease((f-a)/(b-a));}

    static double time(Machine m,double age){
        // No anticipar el resultado de la captura mientras llega el paquete.
        double f=BoosterRecovery.ticks(m)+min(5,age);
        return switch(BoosterRecovery.phase(m)){
            case BOOSTBACK,LANDING -> min(f,BoosterRecovery.CAPTURE);
            case CAUGHT,LOST -> min(f,BoosterRecovery.PARKED);
            default -> 0;
        };
    }

    static double approachB(double flight,double booster,boolean lunar){
        // Al regresar de la Luna el piloto puede haber tardado horas. En un
        // vuelo de carga programado los dos carros comparten el mismo minuto.
        if(lunar||booster==0||flight<=1800||flight>=2110)return flight;
        return 1900+210*clip((flight-2000)/110);
    }

    static CatchProfile.Rig rig(double a,boolean abort){
        double f=a+LEAD;
        if(abort){
            // Abortó en la aproximación final. No cerrar los seguros ni
            // acompañar con el carro un descenso que nunca tuvo lugar.
            double y=CatchProfile.TOWER_PARK;
            return new CatchProfile.Rig(y+(PIN_A+9.7-y)*(1-step(a,1860,1940)),0,
                1-step(a,1820,1860),1-step(a,1770,1830),1-step(a,1720,1770),0);
        }
        var b=CatchProfile.rig(f,false);
        // El perno de A es 3,1 m más alto. Se conserva el mismo amortiguador,
        // la misma compresión y la misma posición de reposo que con Starship.
        double lift=(PIN_A-CatchProfile.PIN)*(step(f,1900,1930)-step(f,2422,2480));
        return new CatchProfile.Rig(b.rail()+lift,b.offset(),b.elbow(),b.reach(),b.close(),b.latch());
    }

    /** Dos carros solidarios de traslación. Pasan por detrás del reflector
     * de radio, por encima de los dos alimentadores de las campanas. */
    record Tow(double x,double y,double z,double clamp,double carriage){}
    static final Tow FREE=new Tow(0,0,0,0,21.7), STORED=new Tow(16,0,0,0,16);

    private static Tow shuttle(double p,double lift,double clamp){
        double s=sin(PI*p);
        return new Tow(16*p,3.3*lift,-1.9*s*s,clamp,16*p);
    }
    static Tow park(double f){
        if(f<=1800)return FREE;
        if(f<1870)return new Tow(0,0,0,0,21.7*(1-step(f,1800,1870)));
        if(f>=2076)return STORED;
        return shuttle(step(f,1934,2034),step(f,1908,1934)-step(f,2034,2058),
            step(f,1870,1908)-step(f,2058,2076));
    }
    static Tow assemble(double seconds){
        if(seconds<=56)return STORED;
        if(seconds>=144)return FREE;
        if(seconds>=109)return new Tow(0,0,0,0,21.7*step(seconds,109,144));
        return shuttle(1-step(seconds,66,90),step(seconds,61,66)-step(seconds,90,98),
            step(seconds,56,61)-step(seconds,98,109));
    }

    static void rails(Hull h,Tow tow){
        for(int s=-1;s<=1;s+=2){
            // Vigas de alma llena entre las columnas existentes del pórtico.
            h.at(8,11.80,s*8);
            h.box(0,0,0,32,.56,.32,STEEL);
            h.box(0,.34,0,32,.14,.59,AL);
            h.box(0,-.34,0,32,.14,.59,DARK);
            for(int i=-15;i<=15;i+=3){
                h.box(i,0,0,.13,.56,.47,DARK);
                h.box(i,.04,s*.24,.095,.24,.044,SAFETY);
            }
            h.back();

            int lamp=tow.clamp>=1?OK:tow.clamp>0?WAIT:0x478789;
            h.at(tow.carriage,11.8,s*8);
            h.box(0,0,0,2.94,1.13,.86,DARK);
            h.box(0,0,s*.43,2.57,.79,.17,STEEL);
            h.box(0,0,s*.53,1.68,.48,.08,DARK);
            h.box(0,.63,0,2.16,.18,.97,SAFETY);
            for(int k=-1;k<=1;k+=2){
                // Marca II y doble cilindro telescópico por bancada.
                h.box(k*.13,0,s*.58,.123,.34,.044,lamp);
                h.box(k*1.19,0,s*.524,.32,.36,.055,BRONZE);
                h.box(k*.68,.83+tow.y*.50,0,.29,.79+tow.y,.31,AL);
                h.box(k*.68,.95+tow.y*.25,0,.48,.65+tow.y*.5,.54,STEEL);
                h.box(k*.68,1.19+tow.y*.5,0,.54,.13,.60,DARK);
            }
            h.at(0,1.65+tow.y,0);
            double reach=.69+tow.clamp*(3.48-s*tow.z-.69);
            h.box(0,0,0,2.06,.89,.90,DARK);
            h.box(0,0,s*.45,1.19,.13,.049,lamp);
            for(int k=-1;k<=1;k+=2){
                h.box(k*.68,0,-s*reach*.5,.31,.45,reach,AL);
                h.box(k*.68,0,-s*reach*.26,.42,.56,reach*.52,DARK);
                h.box(k*.68,0,-s*reach*.51,.45,.59,.06,SAFETY);
            }
            h.at(0,0,-s*reach);
            h.box(0,0,s*.31,2.05,1.26,.4,STEEL);
            h.box(0,0,s*.52,1.25,.26,.068,DARK);
            h.box(0,0,s*.56,.88,.11,.025,lamp);
            for(int k=-1;k<=1;k+=2)
                h.box(k*.68,0,s*.025,.4,.94,.36,DARK);
            h.at(0,0,-s*4.52);
            for(int k=-1;k<=1;k+=2){
                h.arc(k*.49-.17,.34,4.57,4.57,DARK,s*PI*.5-.265,.53,false);
                h.arc(k*.49-.08,.16,4.65,4.65,BRONZE,s*PI*.5-.265,.53,false);
            }
            h.back();h.back();h.back();h.back();
        }
    }

    static void stage(Hull h,Machine m,Tow tow,double seconds,boolean fire){
        h.at(tow.x,tow.y,tow.z);
        h.heavy(false,seconds,fire);
        if(seconds>=780&&BoosterRecovery.mk2(m))plate(h,m);
        h.back();
    }

    // Perfil de retorno desde el horizonte del lado este. El primer impulso
    // compensa el desplazamiento lateral antes del frenado vertical.
    record Path(double x,double y,double z,double bank,double pitch,double power){}
    static Path path(double t,boolean abort){
        if(abort){
            double u=max(0,t-BoosterRecovery.CAPTURE);
            double depart=step(u,92,186);
            return new Path(104*depart,9.70+.0085*u*u,-56*depart,
                -27*step(u,80,144),-14*step(u,80,144),.39+.61*step(u,0,11));
        }
        double slide=1-step(t,1170,1590);
        double y=CatchProfile.height(t+LEAD)+180*(1-step(t,1140,1365));
        double turn=1-step(t,1180,1510);
        double brake=step(t,1160,1200)*(1-step(t,1380,1438));
        double land=step(t,1440,1472)*(1-.61*step(t,1610,1720))*(1-step(t,1720,1727));
        return new Path(116*slide,y,-46*slide,43*turn,22*turn,.86*brake+land);
    }

    static void recover(Hull h,MultiBufferSource buf,Machine m,Tow tow,double t){
        boolean abort=BoosterRecovery.phase(m)==BoosterRecovery.Phase.LOST;
        if(abort&&t>=1920)return;
        if(t>=1840&&!abort){
            stage(h,m,tow,1800,false);
            return;
        }
        Path p=path(t,abort);
        h.at(p.x,p.y+13,p.z);
        h.pose.mulPose(Axis.ZP.rotationDegrees((float)p.bank));
        h.pitch(p.pitch);
        h.pose.translate(0,-13,0);
        h.heavy(false,1800,p.power>0);
        plate(h,m);
        // Última emisión: pedir el material traslúcido termina el lote opaco.
        if(p.power>0){
            for(int i=0;i<6;i++){
                double a=TAU*i/6;
                h.at(2.9*cos(a),-.65,2.9*sin(a));
                StarshipPlasma.jet(h,buf,t,a,.78,min(20,max(.1,p.y-1)),p.power,0);
                h.back();
            }
        }
        h.back();
    }

    // Matrícula y vuelos grabados en una plaqueta sobre la chapa. Los dígitos
    // son parte del casco y se ven también a distancia, sin carteles flotantes.
    private static final int[] HEX={
        0x7b6f,0x2c97,0x73e7,0x73cf,0x5bc9,0x79cf,0x79ef,0x7292,
        0x7bef,0x7bcf,0x7bed,0x6bae,0x7927,0x6b6e,0x79e7,0x79e4
    };
    private static void plate(Hull h,Machine m){
        String id=BoosterRecovery.serial(m);
        if(id.length()!=6)return;
        // Placa de serie a babor, entre dos soldaduras.
        h.at(0,9.6,0);h.turn(-20);
        for(int side=-1;side<=1;side+=2)
            h.box(side*1.27,0,4.29,.29,.89,.34,DARK);
        h.box(0,0,4.48,3.18,1.08,.17,STEEL);
        h.box(0,0,4.575,3.09,.95,.07,DARK);
        h.box(0,.387,4.617,2.92,.073,.025,SAFETY);
        for(int i=0;i<6;i++){
            int d=Character.digit(id.charAt(i),16);
            if(d>=0)glyph(h,(i-1)*.324,.127,HEX[d],AL,.068);
        }
        glyph(h,-1.296,.127,0x79cf,OK,.068);
        glyph(h,-.972,.127,0x5bed,OK,.068);
        h.box(-.648,.127,4.618,.156,.055,.033,STEEL);
        int n=BoosterRecovery.flights(m);
        for(int i=0;i<3;i++,n/=10)glyph(h,.193-i*.193,-.247,HEX[Math.floorMod(n,10)],OK,.044);
        for(int s=-1;s<=1;s+=2)h.box(s*.773,-.253,4.621,.66,.034,.029,STEEL);
        h.back();
    }
    private static void glyph(Hull h,double x,double y,int mask,int color,double pitch){
        for(int i=0;i<15;i++){
            if((mask&(1<<(14-i)))==0)continue;
            h.box(x+(i%3-1)*pitch,y+(2-i/3)*pitch,4.626,pitch,pitch,.022,color);
        }
    }
}
