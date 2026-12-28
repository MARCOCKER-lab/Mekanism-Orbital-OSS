package ar.orbital;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;

import static ar.orbital.StarshipFlight.*;
import static java.lang.Math.*;

/** Las dos etapas usan el origen del puente de mando de la misma entidad.
 * La pose se reconstruye a partir del reloj del servidor, incluso al reconectar. */
final class StarshipExterior {
    private StarshipExterior(){}
    private static final double SHIP_FOOT=-18, BOOSTER_HEIGHT=26;
    record Departure(double time,double rise){}

    static Departure launch(Machine m,double time,float partial,boolean crew){
        // Los paquetes de la torre llegan cada diez ticks. Antes del traspaso
        // usamos el mismo reloj y la misma interpolación que el renderer de Craft.
        // La búsqueda queda acotada al eje de este vehículo, entre los dos orígenes.
        if(crew&&m.getLevel()!=null&&time<HANDOFF+90){
            var seat=Frames.axis(m).above(45);
            var corridor=new AABB(seat).expandTowards(0,rise(HANDOFF+120),0);
            for(Craft c:m.getLevel().getEntitiesOfClass(Craft.class,corridor)){
                if(!c.type().equals("luna_down")||c.getEntityData().get(Craft.TIME)<0)continue;
                if(abs(c.getX()-seat.getX()-.5)>.5||abs(c.getZ()-seat.getZ()-.5)>.5)continue;
                double t=DragonDisplay.clock(c,partial);
                double lift=Mth.lerp(partial,c.yOld,c.getY())-seat.getY();
                double blend=Hull.ease((t-HANDOFF+65)/45);
                return new Departure(t,Mth.lerp(blend,rise(t),lift));
            }
        }
        // Una misión automática no tiene pasajeros ni entidad a la que transferirla.
        return new Departure(time,rise(time));
    }

    static void render(Hull h,MultiBufferSource buf,double time,boolean orbit){
        // El reloj de un pasajero en espera puede seguir interpolándose unos ticks.
        // La dimensión de la entidad es la condición necesaria para la separación.
        double t=orbit?max(EARTH_END,time):min(EARTH_END,time);
        double free=max(0,t-SPLIT);
        h.at(0,0,0);
        h.pitch(pitch(t));
        boosterPose(h,free);
        h.heavy(false,1800,boost(t)>0);
        h.back();
        h.at(0,SHIP_FOOT,0);
        h.heavy(true,1800,false);
        h.back();
        // El cambio a material translúcido termina el buffer de geometría opaca.
        if(boost(t)>0){
            boosterPose(h,free);
            StarshipPlasma.booster(h,buf,t);
            h.back();
        }
        if(thrust(t)>0){
            h.at(0,SHIP_FOOT,0);
            StarshipPlasma.ship(h,buf,t);
            h.back();
        }
        h.back();
    }

    private static void boosterPose(Hull h,double free){
        // Los eyectores liberan el anillo sin giro inicial. A los dos segundos
        // hay catorce metros libres para encender la etapa superior. La velocidad
        // longitudinal es continua entre la expulsión y la aceleración de B.
        double burn=max(0,free-(IGNITION-SPLIT));
        double drop=burn==0?free*free*(.0125-.00009375*free):14+burn*(.55+.0025*burn);
        double drift=free<=60?.0025*free*free:9+.30*(free-60);
        // Super Heavy pivota alrededor de su propio centro, sin arrastrar el
        // adaptador a través de las campanas de la nave que acaba de soltar.
        h.at(drift,SHIP_FOOT-BOOSTER_HEIGHT*.5-drop,-.5*drift);
        h.pitch(-24*Hull.ease((free-22)/110));
        h.pose.translate(0,-BOOSTER_HEIGHT*.5,0);
    }
}
