package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** Reloj común de la ida. El cambio de dimensión no reinicia la secuencia de separación. */
final class StarshipFlight {
    static final int HANDOFF=160, EARTH_END=840, BOOST_END=1090, SPLIT=1140, IGNITION=1180, THRUST_END=1740, END=1800;
    private StarshipFlight(){}
    private static double ease(double t){
        t=Math.max(0,Math.min(1,t));return t*t*(3-2*t);
    }
    static double rise(double time){
        double t=Math.max(0,Math.min(EARTH_END,time)-60);
        return .002*t*t;
    }
    static double pitch(double time){return -90*ease((time-EARTH_END)/255);}
    static double boost(double time){
        return ease((time-1)/54)*(1-ease((time-BOOST_END+40)/40));
    }
    static double thrust(double time){
        return ease((time-IGNITION)/23)*(1-ease((time-THRUST_END+40)/40));
    }
    // Una trayectoria por equipo, fuera de los muelles de la ISS y de la estación lunar.
    static BlockPos insertion(ServerLevel orbit,CompoundTag t){
        return new BlockPos(Book.iss(t).getX()+512,Math.min(174,orbit.getMaxBuildHeight()-102),-320);
    }
    static Vec3 orbitPosition(Vec3 from,double time){
        double u=Math.max(0,Math.min(END,time)-EARTH_END);
        // Al transferir a órbita se cambia la escala. Primero se alinea la nave
        // con la trayectoria y, tras el corte, conserva la velocidad por inercia.
        double turn=Math.min(1,u/255);
        double arc=turn*Math.PI*.5;
        double coast=Math.max(0,u-255);
        double v=.36, radius=255*v/(Math.PI*.5);
        double burn=Math.max(0,Math.min(time,THRUST_END)-IGNITION);
        double extra=.00065*burn*burn+.0013*burn*Math.max(0,time-THRUST_END);
        return from.add(0,radius*Math.sin(arc),-radius*(1-Math.cos(arc))-coast*v-extra);
    }
}
