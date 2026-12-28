package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Visita separada de la misión. No consume ni desbloquea entregas de la partida. */
final class StationVisit {
    static final String VISIT="moStationVisit";
    static String key(ServerPlayer p){return "visit_"+p.getUUID();}
    static boolean active(ServerPlayer p){return p.level().dimension()==Orbital.ORBIT&&p.getPersistentData().contains(VISIT);}
    private static int fail(CommandSourceStack s,String text){s.sendFailure(Component.literal("ISS · "+text));return 0;}
    static int go(CommandSourceStack source,ServerPlayer p){
        if(!p.isCreative()||p.level().dimension()!=Level.OVERWORLD||p.isPassenger())
            return fail(source,"Iniciá la visita a pie en la Tierra, en creativo.");
        var orbit=p.server.getLevel(Orbital.ORBIT);
        if(orbit==null)return fail(source,"Órbita no disponible.");
        var book=Book.get(p.server);var team=key(p);var t=book.read(team);
        var list=new ArrayList<>(Book.station);
        list.addAll(List.of("iss_radio","iss_lab","iss_cupula","muelle"));
        t.putBoolean("visit",true);
        for(int j=t.getInt("visitDeliveries");j<list.size();j++){
            if(!Habitat.addISS(orbit,t,list.get(j),team))return fail(source,"Zona ocupada en "+t.getString("obstruction"));
            t.putInt("visitDeliveries",j+1);
            book.setDirty();
        }
        var o=Book.iss(t);
        if(!orbit.isEmptyBlock(o)||!orbit.isEmptyBlock(o.above()))return fail(source,"Entrada obstruida.");
        t.putInt("issFE",2400000);t.putInt("issO2",24000);t.putInt("issFilter",7200);
        // Una visita posterior puede encontrar un repetidor en el muelle o una cámara térmica.
        OrbitalYard.rehearsal(t);
        t.putBoolean("radio",true);t.putBoolean("demo",true);
        book.setDirty();
        var home=new CompoundTag();home.putDouble("x",p.getX());home.putDouble("y",p.getY());home.putDouble("z",p.getZ());
        home.putFloat("yaw",p.getYRot());home.putFloat("pitch",p.getXRot());
        p.getPersistentData().put(VISIT,home);
        p.teleportTo(orbit,o.getX()+.5,o.getY()+.01,o.getZ()+.5,0,5);
        p.setDeltaMovement(Vec3.ZERO);
        p.sendSystemMessage(Component.literal("§bISS · Visita en creativo§f\nAl sur, nodo, dormitorios y cúpula. Al oeste, reciclaje y laboratorio. Al este, esclusa y muelle.\nClic derecho en los mandos de las compuertas. §b/mek orbital estacion volver"));
        return 1;
    }
    static int back(CommandSourceStack source,ServerPlayer p){
        if(!active(p)||p.isPassenger())return fail(source,"No estás en una visita libre.");
        var home=p.getPersistentData().getCompound(VISIT);
        var earth=p.server.overworld();
        var here=new Vec3(home.getDouble("x"),home.getDouble("y"),home.getDouble("z"));
        earth.getChunkAt(BlockPos.containing(here));
        while(here.y<earth.getMaxBuildHeight()&&!earth.noCollision(p,p.getBoundingBox().move(here.subtract(p.position()))))here=here.add(0,1,0);
        p.getPersistentData().remove(VISIT);
        p.teleportTo(earth,here.x,here.y,here.z,home.getFloat("yaw"),home.getFloat("pitch"));
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
        p.sendSystemMessage(Component.literal("§bISS · Fin de la visita. Volviste a la Tierra."));
        return 1;
    }
}
