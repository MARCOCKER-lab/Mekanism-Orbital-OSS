package ar.orbital;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.network.NetworkDirection;

/** Alineación optativa en el último tramo. El servidor controla el avance
 * axial. Las teclas normales del pasajero gobiernan los dos ejes del plano. */
final class DragonAssist {
    private DragonAssist(){}
    static final int AUTO=0, ARMED=1, FLYING=2, CENTER=3, BACK=4, RETRY=5, RELEASED=6;
    static final int OFFER=1230, START=1350, LAST=1400, GATE=1590, CONTACT=1640;
    static final int TOLERANCE_MM=100;
    private static final int RETREAT_TICKS=120;
    private static final String DATA="dragonAssist";

    // Nunca se aceptan posiciones, velocidades ni tiempos enviados por el cliente.
    record Toggle(int craft,boolean take){}
    static void register(){
        Wire.CHANNEL.messageBuilder(Toggle.class,8,NetworkDirection.PLAY_TO_SERVER)
            .encoder((msg,b)->{b.writeVarInt(msg.craft);b.writeBoolean(msg.take);})
            .decoder(b->new Toggle(b.readVarInt(),b.readBoolean()))
            .consumerMainThread((msg,ctx)->toggle(ctx.get().getSender(),msg)).add();
    }
    static boolean pilot(Craft c,Player p){
        return p.getVehicle()==c&&(c.getPassengers().size()==1||c.seatX(p)<0);
    }
    static boolean manual(int stage){return stage==ARMED||stage==FLYING;}
    static void toggle(ServerPlayer p,Toggle command){
        if(p==null||!p.isAlive()||p.isSpectator()||!(p.getVehicle() instanceof Craft c)
            ||c.getId()!=command.craft||!pilot(c,p)||!c.type().equals("dragon_up")
            ||c.level().dimension()!=Orbital.ORBIT||!c.extra.getBoolean("arrival")
            ||c.getEntityData().get(Craft.NAV)!=Craft.APPROACH)return;
        if(command.take){
            if(c.age<OFFER||c.age>=LAST||c.extra.contains(DATA))return;
            CompoundTag tag=new CompoundTag();
            tag.putUUID("pilot",p.getUUID());
            tag.putInt("stage",ARMED);
            c.extra.put(DATA,tag);
        }else{
            CompoundTag tag=c.extra.getCompound(DATA);
            if(!manual(tag.getInt("stage"))||!tag.hasUUID("pilot")||!tag.getUUID("pilot").equals(p.getUUID()))return;
            release(tag,c.age);
        }
    }
    private static void release(CompoundTag tag,int age){
        tag.putInt("stage",RELEASED);
        tag.putInt("release",age);
    }
    private static double ease(double u){
        u=Math.max(0,Math.min(1,u));
        return u*u*(3-2*u);
    }
    // Los mandos se sueltan de forma progresiva. Al pasar de guiado continuo a
    // control asistido, los propulsores laterales tienen una pequeña deriva.
    private static double axis(CompoundTag tag,String key,double input,double trim){
        double speed=.72*tag.getDouble("v"+key)+.28*.012*input;
        double pos=tag.getDouble(key)+speed+trim;
        if(Math.abs(pos)>.60){
            speed=0;
            pos=Math.copySign(.60,pos);
        }
        tag.putDouble("v"+key,speed);
        tag.putDouble(key,pos);
        return pos;
    }
    private static int mm(double x){return (int)Math.round(1000*x);}
    static boolean aligned(int dx,int dy){return dx*dx+dy*dy<=TOLERANCE_MM*TOLERANCE_MM;}
    static int stage(int scan){return scan&7;}
    static int x(int scan){return scan<<18>>21;}
    static int y(int scan){return scan<<7>>21;}
    static int retreatLeft(int scan){return scan>>>25;}
    private static void scan(Craft c,int stage,double x,double y,int left){
        // Dos enteros con signo de 11 bits en mm y 7 bits restantes de cuenta.
        int bits=stage|((mm(x)&2047)<<3)|((mm(y)&2047)<<14)|(left<<25);
        c.getEntityData().set(Craft.DRAGON_TRIM,bits);
    }

    static Vec3 adjust(Craft c,Vec3 point){
        if(!c.extra.contains(DATA))return point;
        if(c.age>=CONTACT){
            c.extra.remove(DATA);
            c.getEntityData().set(Craft.DRAGON_TRIM,0);
            return point;
        }
        CompoundTag tag=c.extra.getCompound(DATA);
        int stage=tag.getInt("stage");
        double dx=tag.getDouble("x"),dy=tag.getDouble("y");
        if(manual(stage)){
            ServerPlayer driver=null;
            for(var rider:c.getPassengers())if(rider instanceof ServerPlayer p&&pilot(c,p)
                &&p.isAlive()&&!p.isSpectator()&&tag.hasUUID("pilot")&&p.getUUID().equals(tag.getUUID("pilot")))driver=p;
            if(driver==null){
                // Al perder el piloto nunca se leen las teclas del copiloto.
                release(tag,c.age-1);
                stage=RELEASED;
            }else if(c.age>=START){
                if(stage==ARMED){
                    tag.putInt("start",c.age);
                    stage=FLYING;
                    tag.putInt("stage",stage);
                }
                int n=c.age-tag.getInt("start");
                double drift=ease((n+1)/40d)-ease(n/40d);
                long side=c.getUUID().getLeastSignificantBits();
                // Mirando al puerto (+Z), +X es izquierda y +Y arriba.
                dx=axis(tag,"x",driver.xxa,(side&1)==0?.36*drift:-.36*drift);
                dy=axis(tag,"y",driver.zza,(side&2)==0?.24*drift:-.24*drift);
                var border=c.level().getWorldBorder();
                if(!border.isWithinBounds(point.x+dx-.7,point.z)||!border.isWithinBounds(point.x+dx+.7,point.z)){
                    tag.putDouble("x",dx=0);
                    tag.putDouble("vx",0);
                }
                if(c.age==GATE){
                    stage=aligned(mm(dx),mm(dy))?CENTER:BACK;
                    tag.putInt("stage",stage);
                    if(stage==BACK){
                        tag.putDouble("stop",point.z);
                        c.level().playSound(null,c.blockPosition(),Orbital.sounds.get("radio").get(),SoundSource.PLAYERS,.65f,.86f);
                    }
                }
            }
        }
        int left=0;
        if(stage==BACK){
            // Congelar la maniobra antes del contacto. Volver a 5 m y entrar
            // una única vez en automático, conservando cabina, pasajeros y vuelo.
            int n=tag.getInt("back");
            left=RETREAT_TICKS-n;
            double u=ease(n/(double)RETREAT_TICKS);
            double stop=tag.getDouble("stop");
            double hold=Math.max(c.from.z,c.to.z-Craft.port("dragon_up")-5);
            point=new Vec3(point.x,point.y,stop+(hold-stop)*u);
            dx*=1-u;dy*=1-u;
            if(left>0){
                c.age=GATE;
                tag.putInt("back",n+1);
            }else{
                stage=RETRY;
                tag.putInt("stage",stage);
                c.age=1410;
            }
        }else if(stage==CENTER||stage==RELEASED){
            int start=stage==CENTER?GATE:tag.getInt("release");
            double factor=1-ease((c.age-start)/(double)Math.min(60,CONTACT-start));
            dx*=factor;dy*=factor;
        }else if(stage==RETRY){
            dx=dy=0;
        }
        scan(c,stage,dx,dy,left);
        return point.add(dx,dy,0);
    }
}
