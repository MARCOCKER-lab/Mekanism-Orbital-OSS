package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraftforge.registries.ForgeRegistries;

/** Sólo la carga visible y las posiciones mecánicas. No sincroniza el inventario ni el historial. */
final class YardVisualSync {
    private YardVisualSync(){}
    static void add(Machine m,CompoundTag team,CompoundTag view){
        if(m.kind().equals("controlador")){
            String build=m.work>0?m.recipe:m.vehicle;
            if(!Launch.light(build)||Launch.dragon(build))return;
            boolean confirmed=m.flight>0||m.countdown>0;
            String cargo=confirmed?m.mission:freight(m);
            if(!cargo.isBlank())view.putString("yardCargo",cargo);
            if(cargo.equals("repetidor")||cargo.equals("espia")){
                var launch=confirmed&&m.state.hasUUID("launch")?m.state.getUUID("launch"):null;
                view.putInt("yardSerial",OrbitalYard.previewId(team,launch));
            }
            return;
        }
        if(!m.kind().equals("terminal_iss")||m.getLevel().dimension()!=Orbital.ORBIT)return;
        if(!m.getBlockPos().equals(OrbitalStation.station(team,0)))return;
        CompoundTag y=team.getCompound("yard");
        if(y.getInt("plotId")>0&&y.getLong("plotUntil")>m.getLevel().getGameTime()&&y.contains("plotDome")){
            var chart=new CompoundTag();
            chart.putLong("dome",y.getLong("plotDome"));
            chart.putLong("until",y.getLong("plotUntil"));
            chart.putLong("at",y.getLong("plotAt"));
            chart.putInt("id",y.getInt("plotId"));
            chart.putString("service",y.getString("plotService"));
            view.put("yardPlot",chart);
        }
        BlockPos at=OrbitalYard.arm(team);
        if(at==null)return;
        CompoundTag out=new CompoundTag();
        out.putLong("arm",at.asLong());
        String service=y.getString("service");
        BlockPos offset=OrbitalYard.OFFSETS.get(service);
        if(offset!=null)out.putLong("track",Book.iss(team).offset(offset).subtract(at).asLong());
        out.putString("phase",y.getString("phase"));
        out.putString("service",service);
        if(y.contains("target"))out.putString("target",y.getString("target"));
        out.putLong("start",y.getLong("start"));out.putLong("end",y.getLong("end"));
        out.putInt("id",y.getInt("id"));out.putInt("pins",y.getInt("pins"));
        out.putBoolean("instrument",y.getBoolean("instrument"));
        view.put("yardView",out);
    }
    private static String freight(Machine m){
        if(m.state.getBoolean("compactFalcon"))return "repetidor";
        for(int i=0;i<27;i++){
            var slot=m.store.inventory.getStackInSlot(i);
            if(slot.isEmpty())continue;
            var key=ForgeRegistries.ITEMS.getKey(slot.getItem());
            if(key==null||!Orbital.MOD.equals(key.getNamespace()))continue;
            String item=key.getPath();
            if(item.equals("rv01"))return "robot";
            if(Launch.compatible("falcon_carga",item))return item;
        }
        return "";
    }
}
