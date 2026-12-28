package ar.orbital;

import net.minecraft.world.phys.Vec3;

/** La nave conserva su origen en las zapatas. Cada pasajero sigue el piso móvil del elevador. */
final class LunarAscent {
    static final int ENTER=105, IGNITION=132, LIFTOFF=148;
    private static double phase(double t,double start,double end){return Math.max(0,Math.min(1,(t-start)/(end-start)));}
    private static double step(double t,double start,double end){double a=phase(t,start,end);return a*a*(3-2*a);}
    static double lift(double t){return 1-.78*phase(t,20,92)-.22*phase(t,100,130);}
    static double power(double t){return step(t,IGNITION,LIFTOFF)*(1-step(t,500,600));}
    static double main(double t){return step(t,200,240)*(1-step(t,1000,1150));}
    static double rise(double t){
        // Aceleración vertical antes de pasar a una trepada sostenida, sin el techo de construcción.
        double elapsed=Math.max(0,t-LIFTOFF),burn=Math.min(elapsed,120);
        return .0018*burn*burn+.432*(elapsed-burn);
    }
    static Vec3 point(Vec3 origin,double t){
        return origin.add(0,rise(t),-150*step(t,500,StarshipFlight.END));
    }
    static Vec3 feet(double t,double seat){
        double platform=lift(t);
        double y=11.396-11.175*step(platform,.22,1);
        double z=5.015-1.30*(1-step(platform,0,.22));
        // El pie de la consola está a siete metros al sur y la puerta se abre hacia la plataforma.
        z+=1.0*(1-step(t,0,19));
        double inside=step(t,100,128);
        return new Vec3(seat,y+3.5*step(t,109,145),z*(1-inside));
    }
    static boolean active(Craft c){return c.type().equals("luna_up")&&c.level().dimension()==Orbital.MOON;}
    static boolean outside(Craft c){return active(c)&&c.getEntityData().get(Craft.TIME)<ENTER;}
    static void effects(Craft c,net.minecraft.server.level.ServerLevel l){
        // El sonido de cabina es local. Reservar el sonido externo para observadores próximos.
        int t=c.age;
        String cue=switch(t){case 20->"winch";case 120->"lock";case IGNITION,200->"motor";default->"";};
        if(!cue.isEmpty()&&Orbital.sounds.containsKey(cue)){
            for(var observer:l.players())if(observer.getVehicle()!=c&&observer.distanceToSqr(c)<80*80)
                observer.playNotifySound(Orbital.sounds.get(cue).get(),net.minecraft.sounds.SoundSource.BLOCKS,
                    (float)(Math.min(1,12/Math.max(1,observer.distanceTo(c)))*(t<IGNITION?.5:1)),t==200?.82f:1f);
        }
        // Regolito de la superficie, sin llamaradas de bloque ni fuego ambiental.
        if(t<LIFTOFF-6||t>LIFTOFF+56||t%2!=0)return;
        var soil=l.getBlockState(net.minecraft.core.BlockPos.containing(c.from).below());
        if(soil.isAir())return;
        var speck=new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,soil);
        for(int i=0;i<4;i++){
            double a=i*Math.PI*.5+t*.41,x=Math.sin(a),z=Math.cos(a);
            double r=2.4+(t-LIFTOFF+6)*.058;
            l.sendParticles(speck,c.from.x+x*r,c.from.y+.14,c.from.z+z*r,0,x,.18,z,.34);
        }
    }
}
