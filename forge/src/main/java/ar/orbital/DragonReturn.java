package ar.orbital;

import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;

/** Regreso de Dragon. Relojes locales de cada dimensión a la escala de juego. */
final class DragonReturn {
    static final int UNDOCK=150, TRUNK=560, BURN=700, BURN_END=1020, CONE=1080, ORBIT_END=1400;
    static final int ENTRY=0, DROGUES=400, MAINS=580, TOUCH=1100, END=1200;
    private DragonReturn(){}

    static boolean water(Craft c){return c.getEntityData().get(Craft.WATER);}

    // Integral de smoothstep. Tras la maniobra conserva la velocidad alcanzada.
    // La derivada es continua incluso durante el inflado de cada juego de velas.
    private static double ramp(double tick,int a,int b){
        if(tick<=a)return 0;
        if(tick>=b)return tick-.5*(a+b);
        double u=(tick-a)/(b-a);
        return (b-a)*u*u*u*(1-.5*u);
    }
    private static double descent(int t){
        return 1.14*t-.50*ramp(t,120,DROGUES)-.34*ramp(t,DROGUES,DROGUES+70)
            -.14*ramp(t,MAINS,MAINS+120);
    }
    private static final double DISTANCE=descent(TOUCH);

    static Vec3 position(Craft c,boolean arrival){
        return position(c.from,c.to,c.age,arrival,water(c));
    }

    static Vec3 position(Vec3 from,Vec3 to,int age,boolean arrival,boolean water){
        int t=Math.max(0,Math.min(age,arrival?END:ORBIT_END));
        if(!arrival){
            // Durante el desacople el movimiento se limita al eje del puerto.
            // La bajada comienza lejos del casco y de los paneles de la ISS.
            double away=.058*ramp(t,16,UNDOCK)+.083*ramp(t,UNDOCK,360)
                +.075*ramp(t,BURN,BURN_END);
            double drop=.013*ramp(t,UNDOCK,TRUNK)+.045*ramp(t,BURN,BURN_END);
            return from.add(0,-drop,-away);
        }
        if(t>=TOUCH){
            if(!water)return to;
            // Flotación amortiguada. La cara inferior queda algo sumergida.
            double s=t-TOUCH, decay=Math.exp(-.055*s);
            return to.add(0,-.23+decay*(.23*Math.cos(.22*s)-.145*Math.sin(.22*s)),0);
        }
        // Mantener las fases aunque la altura libre sea menor en una montaña.
        // La deriva converge sobre la zona validada antes del tramo final.
        double remaining=1-descent(t)/DISTANCE;
        double drift=Math.max(0,1-t/(double)(MAINS+120));
        drift*=drift;
        return to.add((from.x-to.x)*drift,(from.y-to.y)*remaining,(from.z-to.z)*drift);
    }

    private static void sound(ServerLevel l,Craft c,SoundEvent event,float volume,float pitch){
        l.playSound(null,c.getX(),c.getY()+1,c.getZ(),event,SoundSource.PLAYERS,volume,pitch);
    }

    // Una sola fuente de audio por etapa, compartida por el piloto y los observadores.
    static void effects(Craft c,boolean arrival){
        if(!(c.level() instanceof ServerLevel l)||!c.type().equals("dragon_down"))return;
        int t=c.age;
        if(!arrival){
            switch(t){
                case 1 -> sound(l,c,Orbital.sounds.get("open").get(),.73f,.88f);
                case 18, UNDOCK -> sound(l,c,Orbital.sounds.get("vent").get(),.50f,1.45f);
                case TRUNK -> sound(l,c,Orbital.sounds.get("lock").get(),1.3f,.72f);
                case BURN -> sound(l,c,Orbital.sounds.get("vent").get(),.86f,.64f);
                case BURN_END -> sound(l,c,Orbital.sounds.get("radio").get(),.58f,.90f);
                case CONE -> sound(l,c,Orbital.sounds.get("motor").get(),.78f,.96f);
                case CONE+44 -> sound(l,c,Orbital.sounds.get("lock").get(),.82f,.92f);
            }
            return;
        }
        switch(t){
            case 1 -> sound(l,c,SoundEvents.ELYTRA_FLYING,.52f,.78f);
            case 115, 225 -> sound(l,c,SoundEvents.FIRECHARGE_USE,.29f,.58f);
            case DROGUES, MAINS -> sound(l,c,SoundEvents.LEASH_KNOT_BREAK,.90f,t==DROGUES?.91f:.72f);
            case DROGUES+12, MAINS+16, MAINS+52 -> sound(l,c,SoundEvents.ENDER_DRAGON_FLAP,
                t<MAINS?.66f:.92f,t<MAINS?1.11f:.79f);
            case DROGUES+70, MAINS+120 -> sound(l,c,SoundEvents.ARMOR_EQUIP_ELYTRA,.78f,.79f);
            case TOUCH -> contact(l,c);
            case TOUCH+12 -> sound(l,c,SoundEvents.LEASH_KNOT_BREAK,.61f,1.13f);
            case TOUCH+48 -> sound(l,c,Orbital.sounds.get("radio").get(),.7f,1f);
            case END-20 -> sound(l,c,Orbital.sounds.get("open").get(),.71f,1.23f);
        }
    }

    private static void contact(ServerLevel l,Craft c){
        double x=c.getX(),y=c.getY()+.1,z=c.getZ();
        if(water(c)){
            sound(l,c,SoundEvents.PLAYER_SPLASH_HIGH_SPEED,1.35f,.75f);
            for(int i=0;i<12;i++){
                double a=i*Math.PI/6,dx=Math.cos(a),dz=Math.sin(a);
                l.sendParticles(ParticleTypes.SPLASH,x+1.55*dx,y,z+1.55*dz,10,.21,.22,.21,.18);
                l.sendParticles(ParticleTypes.CLOUD,x+1.68*dx,y,z+1.68*dz,0,.17*dx,.11,.17*dz,1);
            }
        }else{
            sound(l,c,Orbital.sounds.get("settle").get(),1.05f,.82f);
            var floor=l.getBlockState(c.blockPosition().below());
            if(!floor.isAir())l.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,floor),x,y,z,48,1.25,.05,1.25,.12);
        }
    }
}
