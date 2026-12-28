package ar.orbital;

import net.minecraft.client.renderer.MultiBufferSource;
import static java.lang.Math.*;

/** Tomas integradas en el revestimiento. Los pulsos cortos se ven por pares opuestos. */
final class GasValves {
    private static void frame(Hull h,int i){
        h.at(0,0,0);
        h.turn(60+90*i);
        // Las dos salidas del lado térmico atraviesan también el espesor de las losetas.
        h.at(0,10.46,(i==1||i==2)?4.635:4.562);
    }
    static void fittings(Hull h){
        for(int i=0;i<4;i++){
            frame(h,i);
            // Disco de inspección, rebaje térmico y abertura oscura, sin campanas externas.
            h.pitch(90);
            h.tube(-.16,.179,.283,.263,0x393f46);
            h.tube(.019,.014,.234,.223,0x8e969c);
            h.tube(.033,.012,.163,.154,0x212329);
            h.tube(.045,.004,.107,.107,0x11161b);
            h.back();h.back();
        }
    }
    static void pulse(Hull h,MultiBufferSource buffers,double time,double power){
        if(power<=0)return;
        int group=(int)floor(time/22);
        double u=time-22*group;
        if(u>=10)return;
        double opening=Hull.ease(u/1.6)*Hull.ease((10-u)/5);
        for(int i=group&1;i<4;i+=2){
            frame(h,i);h.at(0,0,.108);h.pitch(-56);
            StarshipPlasma.gas(h,buffers,time,i*PI/2,u,opening*power);
            h.back();h.back();h.back();
        }
    }
}
