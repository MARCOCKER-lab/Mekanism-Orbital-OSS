package ar.orbital;

import java.util.ArrayList;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

/** El adaptador norte permanece estanco. Sólo se abre el acceso a una Dragon acoplada. */
final class DragonBoarding {
    static final int TRANSIT=40, COUNTDOWN=15*20, OPEN=28, CLOSE=60;
    private DragonBoarding(){}
    private static final String HATCH="dragonHatch";
    private static void cue(ServerLevel level,BlockPos at,String name,float gain){
        level.playSound(null,at,Orbital.sounds.get(name).get(),SoundSource.BLOCKS,gain,1);
    }
    private static void sync(ServerLevel l,CompoundTag t){
        Book.get(l.getServer()).setDirty();
        var at=OrbitalStation.station(t,0);
        if(l.hasChunkAt(at)&&l.getBlockEntity(at) instanceof Machine m)m.sync();
    }
    static String toggle(Machine m,ServerPlayer p,CompoundTag t){
        var l=p.serverLevel();
        if(l.dimension()!=Orbital.ORBIT||m.getLevel()!=l||!m.kind().equals("terminal_iss")
            ||!m.getBlockPos().equals(OrbitalStation.station(t,0)))return "Usá la terminal del núcleo de la ISS";
        if(!t.getBoolean("dragon")||t.hasUUID("flight_dragon_craft"))return "Falta Dragon disponible";
        var at=Book.iss(t).north(4).above();
        boolean opening=!t.contains(HATCH);
        if(opening){
            if(!l.getBlockState(at).is(Orbital.block("orb_revestido")))return "Repará el adaptador de Dragon";
            t.putLong(HATCH,l.getGameTime());
        }else t.remove(HATCH);
        sync(l,t);
        p.closeContainer();
        cue(l,at,opening?"vent":"lock",.58f);
        p.displayClientMessage(Component.literal(opening?"§bDragon §7· §fClic derecho en la escotilla circular de la pared norte para subir":"§bDragon §7· §fEscotilla cerrada"),true);
        return "";
    }
    static void use(PlayerInteractEvent.RightClickBlock e){
        var l=e.getLevel();
        if(l.dimension()!=Orbital.ORBIT||e.getHand()!=InteractionHand.MAIN_HAND||e.getFace()!=Direction.SOUTH)return;
        var pos=e.getPos();
        if(!l.getBlockState(pos).is(Orbital.block("orb_revestido")))return;
        // Ambas mitades de la escotilla son utilizables, incluso con un objeto en la mano.
        for(int y=0;y<2;y++){
            var pad=pos.offset(-2,-y,1);
            if(!l.hasChunkAt(pad)||!(l.getBlockEntity(pad) instanceof Machine m)||!m.kind().equals("terminal_iss"))continue;
            e.setCancellationResult(InteractionResult.sidedSuccess(l.isClientSide));e.setCanceled(true);
            if(e.getEntity() instanceof ServerPlayer p){
                String reason=board(p,pos);
                if(!reason.isBlank())p.displayClientMessage(Component.literal("§bDragon §7· §f"+reason),true);
            }
            return;
        }
    }
    static String board(ServerPlayer p,BlockPos wall){
        var l=p.serverLevel();
        if(l.dimension()!=Orbital.ORBIT||p.isPassenger()||p.isSleeping()||!p.isAlive()||p.isSpectator())
            return "Acercate a pie desde el núcleo";
        String team=Worlds.team(p);
        var teams=Book.get(p.server).teams;
        if(!teams.contains(team))return "Puerto de otro equipo";
        var t=teams.getCompound(team);
        if(t.getBoolean("visit"))return "Usá la terminal para terminar la visita";
        var center=Book.iss(t);var port=center.north(4);
        if(!wall.equals(port)&&!wall.equals(port.above()))return "Puerto de otro equipo";
        if(!l.getBlockState(port.above()).is(Orbital.block("orb_revestido"))||
            !(l.getBlockEntity(OrbitalStation.station(t,0)) instanceof Machine console)||!console.team.equals(team)||!console.allowed(p))
            return "Revisá el acople y la terminal del núcleo";
        if(!t.getBoolean("dragon"))return "Sin Dragon acoplada";
        if(!t.contains(HATCH))return "Abrí el acceso con Volver a Tierra en la terminal";
        if(l.getGameTime()-t.getLong(HATCH)<OPEN)return "Esperá que se abra la escotilla";
        if(p.getZ()<port.getZ()+1||p.distanceToSqr(Vec3.atCenterOf(port).add(0,.6,0))>12.25)
            return "Acercate al aro desde el núcleo";
        if(!p.isCreative()&&!Gear.suit(p))return "Equipá el traje completo";
        if(t.hasUUID("flight_dragon_craft")){
            if(!(l.getEntity(t.getUUID("flight_dragon_craft")) instanceof Craft c)||!pending(c)||
                !c.team.equals(team)||c.age>=-CLOSE)return "La escotilla ya está cerrada";
            if(c.age< -COUNTDOWN)return "Esperá a que pase el piloto";
            if(!c.canAddPassenger(p))return "Ambas plazas ocupadas";
            Craft.board(p,c);
            if(p.getVehicle()!=c){Craft.clearRide(p.getPersistentData());return "No se pudo reservar el asiento";}
            p.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES,p.getEyePosition().add(0,0,6));
            c.extra.putInt("passengers",c.getPassengers().size());
        }else{
            Craft.depart(p,team,"dragon_down",port,t);
            if(!(p.getVehicle() instanceof Craft))return "No se pudo acceder a Dragon";
        }
        sync(l,t);
        cue(l,port,"lock",.36f);
        return "";
    }
    static boolean pending(Craft c){
        return c.age<0&&c.type().equals("dragon_down")&&c.level().dimension()==Orbital.ORBIT&&!c.isRemoved();
    }
    static void seal(Craft c){
        var l=(ServerLevel)c.level();var t=Book.get(l.getServer()).read(c.team);
        t.remove(HATCH);sync(l,t);cue(l,Book.iss(t).north(4),"lock",.63f);
    }
    // Al cancelar vuelve la tripulación al lado presurizado. El mismo vehículo
    // sigue acoplado y el equipo puede iniciar otra cuenta con un clic nuevo.
    static void cancel(ServerPlayer leaving,Craft c){
        if(!pending(c)||!(c.level() instanceof ServerLevel l))return;
        var t=Book.get(l.getServer()).read(c.team);
        if(!t.hasUUID("flight_dragon_craft")||!c.getUUID().equals(t.getUUID("flight_dragon_craft")))return;
        var crew=new ArrayList<ServerPlayer>();
        for(var e:c.getPassengers())if(e instanceof ServerPlayer p)crew.add(p);
        if(leaving!=null&&!crew.contains(leaving))crew.add(leaving);
        var origin=Book.iss(t);
        t.remove("flight_dragon_craft");t.remove("flight_dragon");
        t.putBoolean("dragon",true);t.putLong(HATCH,l.getGameTime());
        for(int i=0;i<crew.size();i++){
            var p=crew.get(i);
            Craft.clearRide(p.getPersistentData());p.stopRiding();
            if(!p.isAlive()||p.isRemoved())continue;
            var exit=origin.north(2-i);
            for(var a:new BlockPos[]{exit,origin,origin.south(),origin.east(),origin.west()})
                if(l.isEmptyBlock(a)&&l.isEmptyBlock(a.above())){exit=a;break;}
            p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
            p.teleportTo(l,exit.getX()+.5,exit.getY()+.02,exit.getZ()+.5,180,4);
            p.displayClientMessage(Component.literal("§aSalida cancelada §7· §fDragon sigue acoplada"),true);
        }
        c.discard();sync(l,t);cue(l,origin.north(4),"vent",.45f);
    }
}
