package ar.orbital;

import net.minecraft.util.FastColor;
import static ar.orbital.WorkshopDisplay.pixel;
import static java.lang.Math.*;

/** Frente local +Z. La cámara ocupa x=4..12, y=3..13, detrás del marco de la máquina. */
final class ReactorDisplay {
    private static final int GRAPHITE=0x292b2d, STEEL=0x797c80, COPPER=0xb46e42;
    private static final int ON=Hull.EMISSIVE|0x68ffc4, WAIT=Hull.EMISSIVE|0xeca755, LIMIT=Hull.EMISSIVE|0xff6747;

    static void render(Hull h,Machine m,double tick){
        boolean batch=m.work>0, powered=m.store.fe>=m.upgrades.cost(Plans.recipes.get("metanacion"));
        // begin() reserva antes del primer pago. Luego live confirma el último tick
        // incluso si el cable aporta justo el consumo y la reserva queda vacía.
        boolean running=batch&&m.live&&!m.paused&&(m.progress>0||powered);
        double f=batch?Hull.clip((running?tick:m.progress)/m.work):0;
        vessel(h,f,running);

        // Cambio de admisión a descarga al mismo tiempo que la bomba de WorkshopEffects.
        double phase=2*f*max(1,round(m.work/70.));
        boolean intake=running&&f<.5, exhaust=running&&f>=.5;
        // Tapar las luces fijas de la miniatura antes de pintar los estados reales.
        pixel(h,1,4.5,15.55,2,7,0x151a20);
        pixel(h,13,4.5,15.55,2,7,0x151a20);
        pipe(h,1.13,0xffffff,m.store.gas[1]>0,intake,phase,true);
        pipe(h,2.09,0xb5c3cf,m.store.gas[2]>0,intake,phase+.4,true);
        pipe(h,13.13,0x49cdbc,m.store.gas[3]>0,exhaust,phase,false);
        pipe(h,14.09,0x3f76e4,m.store.fluid[0]>0,exhaust,phase+.4,false);

        // Indicador de alimentación, avance del lote y calor residual tras la descarga.
        pixel(h,4,1,15.55,8,1,0x162326);
        pixel(h,4,14,15.55,8,1,0x162326);
        int status=running?ON:batch?(powered?WAIT:LIMIT):powered?0x398778:GRAPHITE;
        pixel(h,4.1,1.13,15.64,.73,.74,status);
        pixel(h,5.1,1.19,15.64,6.8*f,.62,running?ON:WAIT);
        pixel(h,4.1,14.19,15.64,7.8*Hull.clip(m.heat/100.),.62,m.heat>88?LIMIT:WAIT);
        pixel(h,4.1+7.8*.88,14.08,15.70,.13,.84,m.heat>88?0xfff9eb:COPPER);
    }

    private static void vessel(Hull h,double f,boolean running){
        double squeeze=Hull.ease((f-.05)/.42)-Hull.ease((f-.53)/.42);
        h.box(8,8,14,4.25,7.55,2.54,GRAPHITE);
        h.box(8,8,14.32,3.6,5.34,2.09,0x15282e);
        for(int side=-1;side<=1;side+=2){
            double x=8+side*2.23;
            h.box(x,8,14,.52,7.44,2.86,STEEL);
            pixel(h,x-.23,4.28,15.47,.16,7.44,0xb1babc);

            // Codos de admisión arriba a la izquierda y descarga abajo a la derecha.
            h.box(8+side*3.16,8-side*2.04,13.96,1.58,.8,.82,COPPER);
            h.box(8+side*3.47,8-side*2.04,13.96,.47,1.19,1.16,STEEL);
            h.box(8,8+side*4.36,14,1.67,1.2,1.86,STEEL);
            h.box(8,8+side*4.72,14,2.53,.48,2.36,GRAPHITE);

            // Dos abrazaderas móviles recorren las guías de la camisa de presión.
            double y=8+side*(3.78-.86*squeeze);
            h.box(8,y,14.22,5.51,.89,3.29,STEEL);
            pixel(h,5.25,y+.24,15.91,5.5,.19,0xbac2c2);
            pixel(h,6.1,y-.29,15.91,3.8,.29,GRAPHITE);
            pixel(h,5.53,y-.22,15.91,.31,.31,GRAPHITE);
            pixel(h,10.16,y-.22,15.91,.31,.31,GRAPHITE);
        }
        // El frente de reacción recorre los cuatro lechos. En pausa queda la
        // posición mecánica del lote reservado, con las resistencias apagadas.
        for(int i=0;i<4;i++){
            double y=9.8-1.2*i;
            double glow=Hull.ease(1-abs(5.2*f-.98-i)/1.32);
            int tint=FastColor.ARGB32.lerp((float)glow,0x207075,0x68ffc4);
            h.box(8,y-.32,15.44,3.8,.24,.24,COPPER);
            pixel(h,6.43,y-.13,15.43,3.14,.47,running?Hull.EMISSIVE|tint:0x245050);
            if(running)pixel(h,6.43,y+.18,15.49,3.14,.16,glow>.65?0xfff9eb:0x32a5af);
        }
    }

    // Las cuatro mirillas indican presencia de fluido en reposo y circulación
    // durante el ciclo. Los depósitos se actualizan de una vez al finalizar.
    private static void pipe(Hull h,double x,int color,boolean stored,boolean flowing,double phase,boolean up){
        int body=FastColor.ARGB32.lerp(flowing?.52f:stored?.33f:.06f,0x10222a,color);
        pixel(h,x,4.5,15.59,.78,7,flowing?Hull.EMISSIVE|body:body);
        pixel(h,x+.06,4.5,15.65,.14,7,stored||flowing?color:0x425157);
        if(!flowing)return;
        for(int i=0;i<2;i++){
            double t=(phase+i*.5)%1;
            double y=4.5+7*(up?t:1-t);
            double bottom=max(4.5,y-.47),top=min(11.5,y+.47);
            pixel(h,x,bottom,15.71,.78,top-bottom,Hull.EMISSIVE|color);
        }
    }
}
