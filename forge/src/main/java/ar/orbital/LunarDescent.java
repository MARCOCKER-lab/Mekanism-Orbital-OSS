package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Descenso propulsado en la Luna. El reloj empieza al entrar en la dimensión. */
final class LunarDescent {
    static final int BRAKE=0, APPROACH=420, VERTICAL=840, TOUCH=1140, END=1200;
    private static final int STEADY=TOUCH-60;
    private static final double TOUCH_RATE=.5/20; // bloques por tick

    private LunarDescent(){}

    // Tiempo efectivo que resta al frenar desde velocidad unitaria hasta cero.
    // Integrar una rampa cúbica mantiene continuas velocidad y aceleración entre fases.
    private static double braking(int t,int start,int stop){
        if(t<=start)return .5*(start+stop)-t;
        if(t>=stop)return 0;
        double u=(stop-t)/(double)(stop-start);
        return (stop-start)*u*u*u*(1-.5*u);
    }

    private static double lateral(int t){
        return 2.8*braking(t,BRAKE,APPROACH)+.8*braking(t,APPROACH,VERTICAL);
    }

    private static double vertical(int t){
        return 2.7*braking(t,BRAKE,APPROACH)+1.4*braking(t,APPROACH,VERTICAL)
            +.5*braking(t,VERTICAL,STEADY);
    }

    static Vec3 position(Craft c){return position(c.from,c.to,c.age);}

    static Vec3 position(Vec3 from,Vec3 to,int age){
        if(age<=BRAKE)return from;
        if(age>=TOUCH)return to;
        // Ajustar al espacio real disponible, incluso en viajes guardados con otra distancia.
        // La deriva cesa 15 s antes del contacto. Los últimos 3 s son a 0,5 m/s.
        double drift=lateral(age)/lateral(BRAKE);
        double height=from.y-to.y;
        double rate=Math.min(TOUCH_RATE,height/TOUCH);
        double y=rate*(TOUCH-age)+(height-rate*TOUCH)*vertical(age)/vertical(BRAKE);
        return to.add((from.x-to.x)*drift,y,(from.z-to.z)*drift);
    }

    // Primer polvo a unos 30 m. Aumenta con la proximidad al suelo y cesa al cortar.
    static double dust(double height){
        if(height<=0||height>=30)return 0;
        double u=1-height/30;
        return u*u*(3-2*u);
    }

    static void effects(Craft c){
        if(c.age>=TOUCH||(c.age&1)!=0||!(c.level() instanceof ServerLevel level)
            ||!c.extra.getBoolean("arrival")||level.dimension()!=Orbital.MOON)return;
        boolean heavy=c.type().equals("luna_down");
        if(!heavy&&!c.type().equals("lander_down"))return;
        double intensity=dust(c.getY()-c.to.y);
        int count=(int)Math.ceil(intensity*(heavy?8:5));
        // El chorro barre el suelo en una capa radial. Variar los radios y los azimuts
        // en cada pulso evita dibujar un aro fijo alrededor de las patas.
        for(int i=0;i<count;i++){
            double angle=c.age*1.199981615+i*2*Math.PI/count;
            double dx=Math.cos(angle),dz=Math.sin(angle);
            double radius=(heavy?4.1:1.95)+.85*Math.sin(c.age*.71+i*4.3);
            double x=c.getX()+radius*dx,z=c.getZ()+radius*dz;
            int bx=(int)Math.floor(x),bz=(int)Math.floor(z);
            var chunk=level.getChunkSource().getChunkNow(bx>>4,bz>>4);
            if(chunk==null)continue;
            int y=chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,bx&15,bz&15);
            if(Math.abs(y+1-c.to.y)>3)continue;
            var floor=chunk.getBlockState(new BlockPos(bx,y,bz));
            if(!Orbital.terrain.contains(Orbital.key(floor.getBlock())))continue;
            // Con cantidad cero el paquete transmite un vector de salida individual.
            if((c.age/2+i)%3==0){
                double speed=.27+.35*intensity;
                level.sendParticles(ParticleTypes.CLOUD,x,y+1.12,z,0,dx*speed,-.008,dz*speed,1);
            }else{
                var grains=new BlockParticleOption(ParticleTypes.BLOCK,floor);
                level.sendParticles(grains,x,y+1.06,z,0,1.5*dx,.03,1.5*dz,1);
            }
        }
    }
}
