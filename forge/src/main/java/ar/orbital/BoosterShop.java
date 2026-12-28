package ar.orbital;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** El equipo se instala en el controlador. La receta de montaje se cotiza por nave,
 * sin modificar el catálogo global ni los montajes antiguos que ya se pagaron. */
final class BoosterShop {
    private BoosterShop(){}
    private static final String TOWER="torre_mk2", KIT="kit_retorno";
    private static final String TICKS="boosterJobTicks", FE="boosterJobFE", PARTS="boosterJobParts";

    static Map<String,Integer> installCost(String id){
        return switch(id){
            case TOWER -> Plans.recipes.get(TOWER).needs();
            case KIT -> Map.of(KIT,1);
            default -> Map.of();
        };
    }

    // La pantalla puede prever estos bloqueos. El servidor verifica además la obra física.
    static String installCheck(Machine m,String id){
        if(!m.kind().equals("controlador")||!TOWER.equals(id)&&!KIT.equals(id))return "Obra no válida";
        if(m.state.getBoolean("compact"))return "Requiere la torre completa";
        if(!BoosterRecovery.unlocked(m))return "Completá un vuelo tripulado a la Luna";
        if(TOWER.equals(id)){
            if(BoosterRecovery.mk2(m))return "Torre Mk2 instalada";
        }else{
            if(!BoosterRecovery.mk2(m))return "Instalá primero la Torre Mk2";
            if(BoosterRecovery.kit(m))return "Kit de retorno instalado";
        }
        if(m.work>0||m.countdown>0||m.flight>0||m.service>0||m.state.getBoolean("away"))
            return "Esperá a que se libere la plataforma";
        if(Launch.light(m.vehicle))return "La línea Falcon está ocupada";
        return "";
    }

    static String install(Machine m,ServerPlayer player,String id){
        if(!(m.getLevel() instanceof ServerLevel level)||m.isRemoved())return "Controlador fuera de servicio";
        if(player!=null&&(!m.allowed(player)||!player.mayBuild()||player.level()!=level
            ||!level.mayInteract(player,m.getBlockPos())))return "Sin permiso de obra";
        String error=installCheck(m,id);
        if(!error.isEmpty())return error;
        error=Frames.check(m,"torre",null);
        if(!error.isEmpty())return error;
        // El carro de transferencia se apoya en ambas columnas del pórtico.
        error=Frames.check(m,"portico",null);
        if(!error.isEmpty())return error;
        if(player==null||!player.isCreative()){
            Map<String,Integer> cost=installCost(id);
            if(!m.store.pay(cost))return m.store.missing(cost)+" · entrada del controlador";
        }
        m.state.putBoolean(TOWER.equals(id)?"towerMk2":"boosterKit",true);
        m.sound("lock",.75f,1);
        m.sync();
        return "";
    }

    static Plans.Job job(Machine m,Plans.Job base){
        if(base==null)return null;
        var s=m.state;
        if(base.id().equals("pesada")||base.id().equals("reposicion_a")){
            if(m.work<=0||!base.id().equals(m.recipe))return base;
            // Los montajes previos a los 33 motores ya estaban pagados. Al
            // desarmarlos sólo se restituyen los seis antiguos y, si aplica, los tres de la nave.
            int old=base.id().equals("pesada")?9:6;
            int paid=s.getCompound(PARTS).getInt("motor");
            return base.paidMotors(paid>0&&paid<=base.needs().get("motor")?paid:old);
        }
        if(!"reapilar".equals(base.id()))return base;
        if(s.getInt(TICKS)>0&&s.contains(PARTS,Tag.TAG_COMPOUND)&&s.contains(FE,Tag.TAG_INT)){
            CompoundTag receipt=s.getCompound(PARTS);
            var bill=new LinkedHashMap<String,Integer>();
            for(String key:receipt.getAllKeys())bill.put(key,receipt.getInt(key));
            return new Plans.Job(base.id(),base.mode(),base.count(),s.getInt(TICKS),s.getInt(FE),bill);
        }
        if(!BoosterRecovery.caught(m))return base;
        boolean overhaul=BoosterRecovery.overhaul(m);
        var bill=new LinkedHashMap<>(overhaul?BoosterConfig.overhaulParts():BoosterConfig.repairParts());
        if(BoosterRecovery.spares(m)){
            int motors=BoosterConfig.sparesMotors(),grids=BoosterConfig.sparesFins();
            if(motors>0)bill.merge("motor",motors,Integer::sum);
            if(grids>0)bill.merge("superficie",grids,Integer::sum);
        }
        int ticks=overhaul?BoosterConfig.overhaulTicks():BoosterConfig.repairTicks();
        return new Plans.Job(base.id(),base.mode(),base.count(),ticks,BoosterConfig.repairFE(),bill);
    }

    // Tras descontar las piezas, la duración, la potencia y el reintegro por desarme
    // quedan fijos aunque el servidor se reinicie con otra configuración.
    static void reserve(Machine m,Plans.Job job){
        if(job.id().equals("pesada")||job.id().equals("reposicion_a")){
            var receipt=new CompoundTag();
            receipt.putInt("motor",job.needs().get("motor"));
            m.state.put(PARTS,receipt);
            return;
        }
        if(!"reapilar".equals(job.id())||!BoosterRecovery.caught(m))return;
        var receipt=new CompoundTag();
        job.needs().forEach(receipt::putInt);
        m.state.put(PARTS,receipt);
        m.state.putInt(TICKS,job.ticks());
        m.state.putInt(FE,job.cost());
    }

    static void clear(Machine m){
        m.state.remove(PARTS);
        m.state.remove(TICKS);
        m.state.remove(FE);
    }
}
