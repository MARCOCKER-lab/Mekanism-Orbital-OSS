package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Entity;
import java.util.List;

/** La misma cabina lleva la tripulación desde el acceso hasta el cambio de dimensión. */
final class DragonAccess {
    private DragonAccess(){}
    static String check(Machine m,ServerPlayer p){
        if(p==null||p.level()!=m.getLevel()||!p.isAlive()||p.isSpectator()||p.isSleeping())return "Falta el piloto";
        if(m.state.hasUUID("boarding")){
            return p.getVehicle() instanceof Craft c&&c.getUUID().equals(m.state.getUUID("boarding"))
                &&c.team.equals(m.team)&&c.type().equals(Launch.light(m.vehicle)?"dragon_up":"luna_down")?"":"Embarque interrumpido";
        }
        if(p.isPassenger())return "Bajá del vehículo para embarcar";
        if(p.position().distanceTo(Vec3.atCenterOf(Frames.axis(m)))>12&&p.distanceToSqr(Vec3.atCenterOf(m.getBlockPos()))>36)
            return "Acercate al acceso de la torre";
        return "";
    }
    private static double smooth(int t,int a,int b){
        double q=Math.min(1,Math.max(0,(t-a)/(double)(b-a)));return q*q*(3-2*q);
    }
    static Vec3 origin(Craft c){
        return new Vec3(c.extra.getDouble("gateX"),c.extra.getDouble("gateY"),c.extra.getDouble("gateZ"));
    }
    private static void enter(Craft c,ServerPlayer p,int tick){
        var start=p.position();
        c.extra.putDouble("gateX",start.x);c.extra.putDouble("gateY",start.y);c.extra.putDouble("gateZ",start.z);
        c.extra.putFloat("gateYaw",p.getYRot());c.extra.putFloat("gatePitch",p.getXRot());
        c.setPos(start);c.noPhysics=true;c.age=tick;c.getEntityData().set(Craft.TIME,tick);
    }
    static void returnGate(Craft c,ServerPlayer p){
        enter(c,p,-DragonBoarding.COUNTDOWN-DragonBoarding.TRANSIT);
        p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition().add(0,0,-6));
    }
    static boolean begin(Machine m,ServerPlayer p){
        var l=p.serverLevel();
        boolean lunar=!Launch.light(m.vehicle);
        var c=Craft.spawn(l,m.team,lunar?"luna_down":"dragon_up",Frames.axis(m).above(lunar?45:15));
        if(!c.isAddedToWorld())return false;
        enter(c,p,-600);
        c.extra.putLong("access",m.getBlockPos().asLong());
        m.state.putUUID("boarding",c.getUUID());
        for(var q:Craft.passengers(p,m.team,c.type(),Book.data(m))){
            q.closeContainer();q.fallDistance=0;q.setDeltaMovement(Vec3.ZERO);
            q.getPersistentData().remove("moWallAnchor");
            if(!q.startRiding(c,true)&&q==p){abort(m);return false;}
        }
        c.extra.putInt("passengers",c.getPassengers().size());
        m.sound("click",.65f,1.06f);
        return true;
    }
    static void abort(Machine m){
        if(!m.state.hasUUID("boarding"))return;
        if(m.getLevel() instanceof ServerLevel l&&l.getEntity(m.state.getUUID("boarding")) instanceof Craft c&&c.age<=0){
            for(var q:List.copyOf(c.getPassengers())){
                q.stopRiding();q.fallDistance=0;
                if(q instanceof ServerPlayer sp){
                    Vec3 pos=origin(c);
                    sp.teleportTo(l,pos.x,pos.y,pos.z,sp.getYRot(),0);
                }
            }
            c.discard();
        }
        m.state.remove("boarding");
    }
    static void launch(Machine m,CompoundTag t){
        var c=(Craft)m.pilot().getVehicle();
        m.state.remove("boarding");c.extra.remove("access");
        c.extra.putUUID("flight",c.getUUID());
        c.to=Vec3.atBottomCenterOf(Book.iss(t));t.putLong("dragonHome",m.getBlockPos().asLong());
        t.putUUID("flight_dragon",c.getUUID());t.putUUID("flight_dragon_craft",c.getUUID());
        for(var q:c.getPassengers())if(q instanceof ServerPlayer sp)Craft.remember(sp,c);
        Book.get(m.getLevel().getServer()).setDirty();
    }
    static void move(Craft c,Vec3 pos,int tick,float yaw,float pitch){
        c.setPos(pos);c.age=tick;c.getEntityData().set(Craft.TIME,tick);
        for(Entity e:c.getPassengers()){
            if(e instanceof ServerPlayer p){
                p.fallDistance=0;
                // Guiar la vista sólo al cambiar de dirección. Se puede mirar alrededor durante el vuelo.
                if(tick%3==0&&((c.type().equals("dragon_up")&&(tick< -540||tick>=-444&&tick< -411||tick>=-338&&tick< -300))
                    ||(c.type().equals("dragon_down")&&tick<=-DragonBoarding.COUNTDOWN))){
                    var eye=net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES;
                    p.lookAt(eye,p.getEyePosition().add(Vec3.directionFromRotation(pitch,yaw).scale(12)));
                }
            }
        }
    }
    static void lift(Machine m,int tick){
        if(!(m.pilot()!=null&&m.pilot().getVehicle() instanceof Craft c&&m.state.hasUUID("boarding")
            &&c.getUUID().equals(m.state.getUUID("boarding"))))return;
        var a=c.from.add(0,-14,0);
        var start=origin(c);var door=a.add(6.5,0,0);
        Vec3 pos;
        if(tick< -530){
            var corner=a.add(6.5,0,Math.max(2,Math.min(7,start.z-a.z)));
            pos=tick< -555?start.lerp(corner,smooth(tick,-600,-555)):corner.lerp(door,smooth(tick,-555,-530));
        }else if(tick< -415)pos=door.add(0,15.15*smooth(tick,-530,-415),0);
        else if(tick< -335)pos=a.add(6.5-4.95*smooth(tick,-415,-335),15.15-.52*smooth(tick,-354,-335),0);
        else pos=c.from.add(1.55*(1-smooth(tick,-335,-305)),.63*(1-smooth(tick,-335,-305)),0);
        float yaw=(float)(180+net.minecraft.util.Mth.wrapDegrees(c.extra.getFloat("gateYaw")-180)*(1-smooth(tick,-600,-542))
            -90*smooth(tick,-444,-414)-90*smooth(tick,-335,-305));
        move(c,pos,tick,yaw,(float)(c.extra.getFloat("gatePitch")*(1-smooth(tick,-600,-542))));
        if(tick==-530||tick==-415||tick==-205||tick==-120)cue(c,"lock",.63f);
        if(tick==-525||tick==-202)cue(c,"vent",.6f);
    }
    private static void cue(Craft c,String key,float volume){
        c.level().playSound(null,c.blockPosition(),Orbital.sounds.get(key).get(),SoundSource.PLAYERS,volume,1);
    }
    static void departure(Craft c){
        int tick=c.age+1;
        final int seated=-DragonBoarding.COUNTDOWN;
        double u=smooth(tick,seated-DragonBoarding.TRANSIT,seated);
        var seat=tick>=seated?c.from:origin(c).lerp(c.from,u);
        float yaw=tick<seated?180:0;
        move(c,seat,tick,yaw,0);
        if(tick==seated)cue(c,"lock",.48f);
        if(tick==-DragonBoarding.CLOSE)DragonBoarding.seal(c);
        if(tick==-38)cue(c,"vent",.58f);
    }
}
