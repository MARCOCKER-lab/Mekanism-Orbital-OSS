package ar.orbital;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** El asiento pertenece al jugador y al viaje. La entidad cambia en cada tramo. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class CrewReconnect {
    private CrewReconnect(){}

    static boolean matches(CompoundTag n,Craft c){
        if(!c.isAlive()||c.parked()||!c.team.equals(n.getString("moTeam"))||!c.type().equals(n.getString("moRoute")))return false;
        return n.hasUUID("moFlight")?c.extra.hasUUID("flight")&&n.getUUID("moFlight").equals(c.extra.getUUID("flight"))
            :!c.extra.hasUUID("flight")&&n.hasUUID("moRide")&&c.getUUID().equals(n.getUUID("moRide"));
    }

    static boolean authorized(ServerPlayer p,CompoundTag team,String key){
        var n=p.getPersistentData();
        if(n.hasUUID("moRider")&&!p.getUUID().equals(n.getUUID("moRider")))return false;
        var sector=team.getCompound(key+"_sector");
        if(sector.hasUUID("flight")&&n.hasUUID("moFlight")&&sector.getUUID("flight").equals(n.getUUID("moFlight"))){
            if(!n.getString("moRoute").equals(sector.getString("route")))return false;
            if(sector.getCompound("crew").getBoolean(p.getStringUUID()))return true;
            if(!sector.getBoolean("legacy")||n.hasUUID("moRider"))return false;
        }
        // Las partidas anteriores a la lista de tripulantes sólo guardaban el equipo.
        String id=n.getString("moTeam");
        return n.hasUUID("moRider")||id.equals(Worlds.team(p))||team.getBoolean("demo")&&id.equals(n.getString("moLunarDemo"));
    }

    static void track(ServerPlayer p,Craft c,String key){
        var book=Book.get(p.server);
        var team=book.teams.getCompound(c.team);
        if(!team.hasUUID(key)||!team.getUUID(key).equals(c.extra.getUUID("flight"))
            ||!team.hasUUID(key+"_craft")||!team.getUUID(key+"_craft").equals(c.getUUID()))return;
        var n=p.getPersistentData();
        String home=key.equals("flight_luna")?"directHome":"dragonHome";
        if(team.contains(home,Tag.TAG_LONG))n.putLong("moReturn",team.getLong(home));
        if(key.equals("flight_dragon")&&team.hasUUID("dragonRecoveryFlight")
            &&team.getUUID(key).equals(team.getUUID("dragonRecoveryFlight"))&&team.contains("dragonRecovery",Tag.TAG_LONG))
            n.putLong("moShore",team.getLong("dragonRecovery"));

        // Los dos tripulantes consultan el mismo sector, incluso si el que quedó a
        // bordo cruzó otra frontera dimensional y luego también se desconectó.
        var sector=team.getCompound(key+"_sector");
        if(!sector.hasUUID("flight")||!sector.getUUID("flight").equals(team.getUUID(key))){
            sector=new CompoundTag();
            sector.putUUID("flight",team.getUUID(key));
            sector.putString("route",c.type());
            if(n.hasUUID("moFlight")&&!n.hasUUID("moRider")&&n.getUUID("moFlight").equals(team.getUUID(key)))
                sector.putBoolean("legacy",true);
        }
        var crew=sector.getCompound("crew");
        crew.putBoolean(p.getStringUUID(),true);
        sector.put("crew",crew);
        sector.putUUID("craft",c.getUUID());
        sector.putString("dimension",c.level().dimension().location().toString());
        sector.putLong("chunk",c.chunkPosition().toLong());
        team.put(key+"_sector",sector);
        book.setDirty();
    }

    @SubscribeEvent public static void logout(PlayerEvent.PlayerLoggedOutEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(p.getVehicle() instanceof Craft c)
            ||!c.sealed()||DragonBoarding.pending(c))return; // Worlds.leaveSeat cancela la cuenta.
        if(c.age<0&&c.extra.contains("access",Tag.TAG_LONG)){
            // Ascensor de la torre antes del encendido. Todavía no hay un vuelo.
            var gate=DragonAccess.origin(c);
            p.stopRiding();p.setPos(gate);p.fallDistance=0;p.setDeltaMovement(Vec3.ZERO);
            return;
        }
        var n=p.getPersistentData();
        if(!c.extra.hasUUID("flight")||!matches(n,c))return;
        Craft.remember(p,c);
        // Forge dispara este evento antes de PlayerList.save. Si el último ocupante
        // sigue montado, vanilla guarda la nave en RootVehicle y la quita del mundo.
        // Al desmontarlo, el primero que vuelva puede recuperar la misma entidad.
        p.stopRiding();
        p.setPos(c.position());
    }

    @SubscribeEvent public static void login(PlayerEvent.PlayerLoggedInEvent e){
        if(!(e.getEntity() instanceof ServerPlayer p)||!(p.getVehicle() instanceof Craft c)||!c.sealed())return;
        var n=p.getPersistentData();
        if(!n.hasUUID("moRide")||!n.hasUUID("moFlight"))return;
        // Vanilla puede haber restaurado un RootVehicle anterior a esta versión.
        var team=Book.get(p.server).teams.getCompound(c.team);
        String key="flight_"+c.type().substring(0,c.type().indexOf('_'));
        boolean current=team.hasUUID(key+"_craft")&&team.getUUID(key+"_craft").equals(c.getUUID())
            &&team.hasUUID(key)&&c.extra.hasUUID("flight")&&team.getUUID(key).equals(c.extra.getUUID("flight"));
        if(current&&matches(n,c)&&authorized(p,team,key)){
            Craft.remember(p,c);return;
        }
        p.stopRiding();
        if(!current&&!c.isVehicle()&&matches(n,c)&&n.getUUID("moRide").equals(c.getUUID()))c.discard();
    }

    static void await(ServerPlayer p,CompoundTag team,String key){
        var sector=team.getCompound(key+"_sector");
        if(p.tickCount%4==0&&sector.hasUUID("flight")&&team.getUUID(key).equals(sector.getUUID("flight"))
            &&sector.hasUUID("craft")&&team.getUUID(key+"_craft").equals(sector.getUUID("craft"))
            &&sector.contains("chunk",Tag.TAG_LONG)){
            var pos=new ChunkPos(sector.getLong("chunk"));
            for(var l:p.server.getAllLevels()){
                if(!l.dimension().location().toString().equals(sector.getString("dimension")))continue;
                if(l.getWorldBorder().isWithinBounds(pos))
                    l.getChunkSource().addRegionTicket(TicketType.POST_TELEPORT,pos,2,p.getId());
                break;
            }
        }
        if(p.tickCount%40==0)p.displayClientMessage(Component.literal("§bRecuperando asiento de vuelo…"),true);
    }

    // Una misión posterior puede tener otra plataforma. Desembarcamos con la
    // referencia de la plaza antigua, sin volver a cobrar ni finalizar el vuelo.
    static CompoundTag previous(CompoundTag team,CompoundTag n,String key){
        var old=team.copy();
        old.remove(key+"_craft");
        old.putUUID(key,n.hasUUID("moFlight")?n.getUUID("moFlight"):n.getUUID("moRide"));
        if(n.contains("moReturn",Tag.TAG_LONG))old.putLong(key.equals("flight_luna")?"directHome":"dragonHome",n.getLong("moReturn"));
        if(key.equals("flight_dragon")){
            old.remove("dragonRecoveryFlight");
            if(n.contains("moShore",Tag.TAG_LONG)){
                old.putLong("dragonRecovery",n.getLong("moShore"));
                old.putUUID("dragonRecoveryFlight",old.getUUID(key));
            }
        }
        return old;
    }
}
