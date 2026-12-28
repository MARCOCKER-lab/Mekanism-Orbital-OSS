package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** La cápsula visible y la pieza recuperada para el taller son una sola unidad. */
final class DragonRecovery {
    private DragonRecovery(){}
    private static final String PARKED="parkedDragon";
    private static final String RESERVATION="dragonReservation";

    // Conservamos la entidad de vuelo. La recuperación de un pasajero huérfano
    // también llega por acá, una sola vez por vuelo, aunque la entidad se haya perdido.
    static boolean park(ServerLevel level,CompoundTag team,String key,BlockPos site,Entity vehicle){
        Craft hull=null;
        if(team.hasUUID("flight_dragon_craft")){
            var id=team.getUUID("flight_dragon_craft");
            // La cabina de un pasajero puede no figurar aún en el índice del sector.
            var current=vehicle!=null&&vehicle.getUUID().equals(id)?vehicle:level.getEntity(id);
            if(current instanceof Craft c&&c.level()==level&&c.isAlive()
                &&c.type().equals("dragon_down")&&c.team.equals(key))hull=c;
        }
        if(hull==null){
            hull=Craft.spawn(level,key,"dragon_down",site);
            if(!hull.isAddedToWorld())return false;
            hull.getEntityData().set(Craft.WATER,level.getBlockState(site.below()).is(Blocks.WATER));
            hull.extra.putUUID("flight",team.getUUID("dragonRecoveryFlight"));
            hull.extra.putBoolean("arrival",true);
        }
        hull.to=Vec3.atBottomCenterOf(site);
        rest(hull);
        team.putUUID(PARKED,hull.getUUID());
        return true;
    }

    static void rest(Craft hull){
        hull.age=DragonReturn.END;
        hull.noPhysics=true;
        hull.setNoGravity(true);
        hull.setDeltaMovement(Vec3.ZERO);
        hull.setPos(DragonReturn.position(hull,true));
        hull.getEntityData().set(Craft.TIME,DragonReturn.END);
        hull.getEntityData().set(Craft.NAV,Craft.LANDED);
    }

    // No cargar a la fuerza la costa si otro jugador inició el montaje desde
    // lejos. Un casco descargado ya consumido se retira al volver a su sector.
    static void validate(Craft hull){
        var team=Book.get(hull.level().getServer()).teams.getCompound(hull.team);
        // Si se reconstruyó una cápsula para un pasajero huérfano, también
        // retirar el casco del descenso original cuando se vuelva a cargar.
        String key=hull.parked()?PARKED:"flight_dragon_craft";
        if(!team.hasUUID(key)||!team.getUUID(key).equals(hull.getUUID()))hull.discard();
    }

    static void take(ServerLevel level,CompoundTag team){
        team.putBoolean("returned",false);
        if(!team.hasUUID(PARKED))return; // Compatible con cápsulas de partidas anteriores.
        var found=level.getEntity(team.getUUID(PARKED));
        team.remove(PARKED);
        if(found instanceof Craft hull&&hull.parked())hull.discard();
    }

    // Machine.begin ya validó la estructura y cobró el lote. La pieza está
    // ahora en la línea incluso si el montaje se pausa o se corta la energía.
    static void reserve(Machine pad){
        var team=Book.data(pad);
        if(team.hasUUID("dragonRecoveryFlight"))pad.state.putUUID(RESERVATION,team.getUUID("dragonRecoveryFlight"));
        take(pad.getLevel().getServer().overworld(),team);
    }

    // Si se destruye la línea a mitad del trabajo, se devuelve el lote.
    // No restaurar un vuelo viejo sobre una entrega posterior del mismo equipo.
    static void cancelAssembly(Machine pad){
        if(pad.work<=0||!pad.recipe.equals("revuelo_dragon"))return;
        var team=Book.data(pad);
        if(team.getBoolean("returned")||team.getBoolean("dragon")||team.hasUUID("flight_dragon_craft"))return;
        if(!team.hasUUID("dragonRecoveryFlight")){team.putBoolean("returned",true);return;}
        if(!pad.state.hasUUID(RESERVATION)||!pad.state.getUUID(RESERVATION).equals(team.getUUID("dragonRecoveryFlight")))return;
        team.putBoolean("returned",true);
        var level=pad.getLevel().getServer().overworld();
        var site=BlockPos.of(team.getLong("dragonRecovery"));
        if(level.hasChunkAt(site)&&level.isEmptyBlock(site)&&level.isEmptyBlock(site.above()))
            park(level,team,pad.team,site,null);
    }
}
