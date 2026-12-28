package ar.orbital;

import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Recuperación de una expedición personal tras una muerte fuera de la Tierra. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class OrbitalRescue {
    private OrbitalRescue(){}
    private static final int RETURN=24_000;
    private static final Map<ServerPlayer,Journey> pending=new WeakHashMap<>();

    // Un astronauta desconectado no figura en la lista de jugadores. Por eso se
    // excluyen todos los equipos compartidos, las partidas en LAN y los servidores.
    private static boolean personal(ServerPlayer p){
        var server=p.server;
        return server.isSingleplayer()&&!server.isPublished()&&!server.isHardcore()
            &&server.isSingleplayerOwner(p.getGameProfile())&&p.getTeam()==null
            &&p.gameMode.getGameModeForPlayer()==GameType.SURVIVAL
            &&!p.getPersistentData().hasUUID("moRide");
    }

    // Los identificadores de viaje sobreviven al acople. Los sufijos _craft
    // siguen presentes durante un vuelo activo, incluso si se descargó su entidad.
    record Journey(UUID campaign,UUID dragon,UUID ship,UUID lander){
        static Journey read(CompoundTag t,boolean moon){
            if(t.getBoolean("demo")||!t.hasUUID("id")||!t.getBoolean("iss_centro")||t.getInt("iss")<7
                ||!t.getBoolean("dragon")||t.getBoolean("returned")||!t.hasUUID("flight_dragon")
                ||!t.contains("dragonHome")||t.hasUUID("flight_dragon_craft")
                ||t.hasUUID("flight_ship_craft")||t.hasUUID("flight_lander_craft"))return null;
            boolean trip=t.getBoolean("travelling");
            if(moon!=t.getBoolean("landed")||moon&&(!trip||!t.hasUUID("flight_lander")
                ||!t.getBoolean("transfer")||t.getInt("ascent")!=12))return null;
            if(trip&&(!t.hasUUID("flight_ship")||!t.getBoolean("tanque_aux")
                ||t.getInt("ch4")<RETURN||t.getInt("lox")<RETURN))return null;
            return new Journey(t.getUUID("id"),t.getUUID("flight_dragon"),
                trip?t.getUUID("flight_ship"):null,moon?t.getUUID("flight_lander"):null);
        }

        boolean settle(CompoundTag t,boolean docked){
            if(!equals(read(t,lander!=null)))return false;
            if(ship!=null){
                // El descenso ya descontó los 12 lotes de subida. La carga sin
                // instalar queda en "cargo" y nunca se vuelve a entregar aquí.
                Book.inc(t,"ch4",-RETURN);
                Book.inc(t,"lox",-RETURN);
                t.putInt("ascent",0);
                t.putBoolean("landed",false);
                t.putBoolean("transfer",false);
                t.putBoolean("travelling",false);
                t.remove("aboard");
            }
            if(!docked){
                t.putBoolean("dragon",false);
                t.putBoolean("returned",false);
            }
            return true;
        }
    }

    @SubscribeEvent public static void died(PlayerEvent.Clone event){
        if(!event.isWasDeath()||!(event.getOriginal() instanceof ServerPlayer old)
            ||!(event.getEntity() instanceof ServerPlayer player))return;
        var dimension=old.level().dimension();
        if((dimension!=Orbital.MOON&&dimension!=Orbital.ORBIT)||!personal(old))return;
        var teams=Book.get(old.server).teams;
        var journey=Journey.read(teams.getCompound(Worlds.team(old)),dimension==Orbital.MOON);
        if(journey!=null)pending.put(player,journey);
    }

    @SubscribeEvent public static void respawn(PlayerEvent.PlayerRespawnEvent event){
        if(!(event.getEntity() instanceof ServerPlayer player))return;
        var journey=pending.remove(player);
        if(journey==null||event.isEndConquered())return;
        // Forge dispara el evento antes de reemplazar connection.player. Esperar
        // a que termine la reaparición conserva el inventario y el punto vanilla.
        player.server.tell(new TickTask(player.server.getTickCount(),()->rescue(player,journey)));
    }

    private static void rescue(ServerPlayer p,Journey journey){
        if(!personal(p)||!p.isAlive()||p.isRemoved()||p.isPassenger()||p.connection==null
            ||p.connection.player!=p||!p.connection.isAcceptingMessages()
            ||p.server.getPlayerList().getPlayer(p.getUUID())!=p)return;
        var book=Book.get(p.server);
        String team=Worlds.team(p);
        var t=book.teams.getCompound(team);
        if(!journey.equals(Journey.read(t,journey.lander()!=null)))return;
        var orbit=p.server.getLevel(Orbital.ORBIT);
        var point=orbit==null?null:berth(orbit,t,team,p);
        if(point!=null){
            var terminal=OrbitalStation.station(t,0);
            float yaw=(float)Math.toDegrees(Math.atan2(point.getX()-terminal.getX(),terminal.getZ()-point.getZ()));
            p.teleportTo(orbit,point.getX()+.5,point.getY()+.05,point.getZ()+.5,yaw,35);
        }
        boolean docked=point!=null&&p.level()==orbit&&p.blockPosition().equals(point);
        if(!journey.settle(t,docked))return;
        book.setDirty();
        if(docked){p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);}
        String message=docked?"§bRescate en la ISS · Volvé a Tierra en Dragon desde la terminal."
            :"§eSin acceso seguro a la ISS · Dragon perdida. El puerto quedó libre.";
        if(journey.ship()!=null)message+=" §fStarship consumió 24 lotes para volver.";
        p.displayClientMessage(Component.literal(message),false);
    }

    private static BlockPos berth(ServerLevel l,CompoundTag t,String team,ServerPlayer p){
        if(!Book.station(t)||!Breach.pressurized(t,0))return null;
        var center=Book.iss(t);
        if(!l.getWorldBorder().isWithinBounds(center))return null;
        // El último jugador puede haber dejado la órbita hace horas. Cargar el
        // entorno inmediato antes de verificar el casco evita una falsa fuga.
        for(int x:new int[]{-8,8})for(int z:new int[]{-8,8})l.getChunkAt(center.offset(x,0,z));
        var terminal=OrbitalStation.station(t,0);
        if(!(l.getBlockEntity(terminal) instanceof Machine console)||!console.kind().equals("terminal_iss")
            ||!console.team.equals(team)||!console.allowed(p))return null;
        if(OrbitalStation.modern(t)?!OrbitalStation.sealed(l,t,0):!Habitat.sealed(l,center))return null;
        for(var pos:new BlockPos[]{center,terminal.south(),terminal.east(),terminal.north()}){
            if(!l.getWorldBorder().isWithinBounds(pos)||!l.isEmptyBlock(pos)||!l.isEmptyBlock(pos.above()))continue;
            var floor=l.getBlockState(pos.below());
            if(!floor.isFaceSturdy(l,pos.below(),Direction.UP)||!floor.getFluidState().isEmpty()
                ||floor.is(Blocks.MAGMA_BLOCK)||floor.is(Blocks.CAMPFIRE)||floor.is(Blocks.SOUL_CAMPFIRE))continue;
            var offset=Vec3.atBottomCenterOf(pos).add(0,.05,0).subtract(p.position());
            if(l.noCollision(p,p.getBoundingBox().move(offset)))return pos;
        }
        return null;
    }
}
