package ar.orbital;

import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import static ar.orbital.CargoDockHoist.*;

/** Una sola grúa por equipo. El manifiesto y las reservas viajan en Book,
 * no en la entidad del cohete ni en un chunk que deba mantenerse cargado. */
final class CargoDock {
    private CargoDock(){}
    static boolean unlocked(CompoundTag t){
        return t.getBoolean("camp")&&(t.hasUUID("dockLastId")||t.getInt("banks")>0
            ||t.getInt("trucks")>0||t.getInt("modules")>1);
    }

    static boolean register(CompoundTag t,String key,UUID launch,long time){
        if(!Book.surface(key)||!t.getString("cargo").isBlank())return false;
        t.putString("cargo",key);
        t.putUUID("cargoId",launch);
        t.putLong("cargoSince",time);
        t.remove("dockRetry");t.remove("dockBlocked");
        return true;
    }
    // También se usa al abrir la bodega de una partida anterior al manifiesto numerado.
    private static UUID id(CompoundTag t){
        if(!t.hasUUID("cargoId"))t.putUUID("cargoId",UUID.randomUUID());
        return t.getUUID("cargoId");
    }
    static void complete(CompoundTag t){
        if(t.getString("cargo").isBlank())return;
        t.putUUID("dockLastId",id(t));t.putString("dockLastModule",t.getString("cargo"));
        Book.inc(t,"dockCount",1);
        t.putString("aboard","");
        t.remove("cargo");t.remove("cargoId");t.remove("cargoSince");
        t.remove("dockRetry");t.remove("dockBlocked");
    }

    private static void stop(CompoundTag t,Machine core){
        if(!t.hasUUID("dockMoving"))return;
        t.remove("dockMoving");t.remove("dockStart");
        if(core!=null)animate(core,0);
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!t.getBoolean("camp")||!t.getBoolean("dockBuilt")||!t.contains("site"))return;
        boolean supply=CargoDockSupply.due(t,time);
        String key=t.getString("cargo");
        boolean pallet=Book.surface(key)&&!t.getBoolean("dockPaused");
        if(!supply&&!pallet&&!t.hasUUID("dockMoving"))return;
        ServerLevel moon=server.getLevel(Orbital.MOON);
        if(moon==null)return;
        var core=terminal(moon,t,team);
        if(core==null){t.putString("dockStatus","asleep");stop(t,null);return;}
        var frame=plan(moon,origin(t));
        if(!frame.complete()){
            stop(t,core);
            t.putString("dockStatus","repair");
            t.putString("dockFault",frame.problem().toShortString());
            return;
        }
        advance(moon,t,team,core,time,supply,pallet,key);
    }

    static void advance(ServerLevel moon,CompoundTag t,String team,Machine core,long time,
                        boolean supply,boolean pallet,String key){
        var shipment=t.getCompound("dockShipment");
        if(supply&&shipment.getBoolean("landed")){
            CargoDockSupply.unload(core,t);
            supply=false;
        }
        if(!supply&&!pallet){stop(t,core);t.remove("dockStatus");return;}
        // Terminar la carga en movimiento antes de tomar una segunda entrega.
        boolean box=supply&&(!pallet||!t.hasUUID("dockMoving")||!t.getUUID("dockMoving").equals(id(t)));
        UUID load=box?shipment.getUUID("id"):id(t);
        if(!box){
            if(!LunarNight.spare(t,COST)){stop(t,core);t.putString("dockStatus","energy");return;}
            if(!ready(moon,t,key)){stop(t,core);t.putString("dockStatus","range");return;}
            if(t.getLong("dockRetry")>time){t.putString("dockStatus","clear");return;}
        }
        var occupant=occupied(moon,t,box?"":key);
        if(occupant!=null){
            stop(t,core);t.putString("dockStatus","occupied");
            t.putString("dockBlocked",occupant.toShortString());return;
        }
        t.putString("dockStatus",box?"supply":"pallet");
        if(!t.hasUUID("dockMoving")||!load.equals(t.getUUID("dockMoving"))){
            t.putUUID("dockMoving",load);t.putLong("dockStart",time);
            core.state.putLong("dockOrigin",origin(t).asLong());
            animate(core,time);core.sound("winch",.55f,.95f);
            return;
        }
        if(time-t.getLong("dockStart")<CYCLE)return;
        stop(t,core);
        t.remove("dockStatus");
        if(box){CargoDockSupply.unload(core,t);return;}
        if(!Habitat.addLunar(moon,t,key,team)){
            t.putString("dockStatus","clear");
            t.putString("dockBlocked",t.getString("obstruction"));
            t.putLong("dockRetry",time+300);
            return;
        }
        Book.inc(t,"baseFE",-COST);complete(t);
        core.sound("lock",.7f,1f);
    }

    static void show(ProjectBoard b){CargoDockView.show(b);}
}
