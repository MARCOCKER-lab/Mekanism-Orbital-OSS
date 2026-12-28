package ar.orbital;

import java.util.*;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.api.math.FloatingLong;
import mekanism.common.entity.EntityRobit;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import static ar.orbital.OrbitalYard.*;

/** Selección privada del operador. La reserva, las piezas y el trabajo pertenecen a la estación. */
final class OrbitalYardDesk {
    private OrbitalYardDesk(){}
    private static final FloatingLong ROBIT_WORK=FloatingLong.create(2000L);
    static String name(String key,boolean en){
        if(!en)return label(key);
        return switch(key){
            case "repetidor"->"Relay";
            case "termica"->"Thermal camera";
            case "espia"->"Earth observer";
            default->"Offline";
        };
    }
    private static String step(String phase,boolean en){
        return switch(phase){
            case "hold"->en?"Reserved":"Reserva";
            case "reach"->en?"Approach":"Aproximación";
            case "eva"->en?"Secure both latches":"Fijá los dos anclajes";
            case "fold"->en?"Folding arrays":"Plegando paneles";
            case "dock"->en?"Docked":"Acoplado";
            case "refit"->en?"Refit":"Cambio de instrumento";
            case "release"->en?"Deploying":"Desplegando paneles";
            default->en?"In service":"En servicio";
        };
    }
    static String remaining(long ticks){
        long sec=(Math.max(0,ticks)+19)/20;
        return sec/60+":"+(sec%60<10?"0":"")+sec%60;
    }
    static int pick(ServerPlayer p,CompoundTag t){
        var choices=p.getPersistentData();
        int id=choices.getInt("moYardChoice");
        if(id<=0||id>fleet(t).size()||choices.getInt("moYardX")!=t.getInt("x"))return 1;
        return id;
    }
    static void select(ServerPlayer p,CompoundTag t,int id){
        p.getPersistentData().putInt("moYardChoice",id);
        p.getPersistentData().putInt("moYardX",t.getInt("x"));
    }
    static void show(ProjectBoard b){
        boolean en=b.english();
        if(b.p.level().dimension()!=Orbital.ORBIT||!b.m.team.equals(Worlds.team(b.p))
                ||!Set.of("terminal_iss","puesto_radio").contains(b.m.kind())){
            b.line(en?"Use a console aboard your ISS.":"Usá una consola en tu ISS.");return;
        }
        var t=b.t;var list=fleet(t);var y=yard(t);
        String state=y.getString("phase");
        int id=state.isEmpty()?pick(b.p,t):y.getInt("id");
        if(list.isEmpty()||id<1||id>list.size()){
            b.line(en?"No satellites in service":"Flota sin satélites en servicio");
            b.line(en?"Launch a relay or observer on a Falcon 9.":"Enviá un repetidor u observador en Falcon 9.");return;
        }
        var sat=list.getCompound(id-1);
        String key=sat.getString("service");boolean last=key.equals("repetidor")&&t.getInt("repetidor")==1;
        var base=arm(t);boolean ready=intact(b.p.serverLevel(),base);
        long now=b.time;
        String title=serial(id)+" · "+name(key,en)+" · "+sat.getInt("flights")+(en?" flights":" vuelos");
        b.line(title);
        if(state.isEmpty()){
            long start=approach(now,id);
            b.line((en?"Next pass · ":"Próximo paso · ")+(start==now?(en?"in range":"en alcance"):remaining(start-now))
                    +" · ISS "+t.getInt("issFE")/1000+" kFE");
            b.line(last?(en?"Last relay. Capture interrupts radio coverage.":"Último repetidor. Al retirarlo se corta el enlace.")
                    :(en?"Active relays · ":"Repetidores activos · ")+t.getInt("repetidor"));
            String log=y.getString("log");
            b.line(base==null?(en?"Deliver the dock on a Falcon 9.":"Enviá el muelle en Falcon 9.")
                    :!ready?(en?"Check crane and frames at ":"Revisá grúa y bastidores en ")+base.toShortString()
                    :!log.isEmpty()&&!en?log:(en?"Dock ready · auto 48 / EVA 32 kFE":"Muelle libre · brazo 48 / EVA 32 kFE"));
            if(list.size()>1){
                if(b.action("prev"+id,en?"Previous":"Anterior",en?"Select previous satellite":"Elegí el satélite anterior",true))
                    select(b.p,t,id==1?list.size():id-1);
                if(b.action("next"+id,en?"Next":"Siguiente",en?"Select next satellite":"Elegí el próximo satélite",true))
                    select(b.p,t,id==list.size()?1:id+1);
            }
            String alert=last?(en?"Last relay. All links go offline. ":"Último repetidor. Te quedás sin enlace. "):"";
            for(boolean manual:new boolean[]{false,true}){
                String help=manual?(en?"32 kFE. Go EVA to latch both mounts in 120 s.":"32 kFE. Salí con el EVA y fijá ambos anclajes en 120 s.")
                    :(en?"48 kFE at next pass. The arm captures the satellite.":"48 kFE al próximo paso. El brazo lo recoge sin piloto.");
                if(b.action((manual?"eva":"auto")+id,manual?(en?"EVA capture":"Captura EVA"):(en?"Use arm":"Usar brazo"),alert+help,ready)){
                    if(reserve(t,id,manual,now)){
                        select(b.p,t,id);b.result(en?"Approach reserved":"Aproximación reservada");
                    }
                }
            }
            if(t.getBoolean("iss_cupula")){
                if(b.action("view"+id,en?"Project track":"Proyectar ruta",en?"Track for 15 s on the south window of the cupola.":"Ruta por 15 s en la ventana sur de la cúpula.",true)){
                    OrbitalYardEva.plot(b.p,t,y,id,now);
                    b.result(en?"Cupola · manual selects, sneak reserves":"Cúpula · manual para elegir, agachate para reservar");
                }
            }
        }else{
            String stage=step(state,en);
            b.line(stage+(state.equals("dock")?"":" · "+remaining(y.getLong("end")-now))+" · ISS "+t.getInt("issFE")/1000+" kFE");
            if(state.equals("hold")){
                b.line(y.getBoolean("manual")?(en?"EVA · take the airlock and head for the crane.":"EVA · salí por la esclusa y buscá la grúa.")
                    :(en?"Arm locked on target · you can leave.":"Brazo programado · podés irte."));
                b.line(last?(en?"Last relay. Launch another to keep coverage.":"Último repetidor. Enviá otro para mantener cobertura.")
                    :(en?"The instrument stays live until approach.":"El servicio sigue activo hasta la aproximación."));
                if(b.action("cancel"+id,en?"Cancel":"Cancelar",en?"Release the window at no cost.":"Liberá la ventana sin gastar FE.",true)){
                    phase(y,"",now,0);b.result(en?"Slot released":"Reserva cancelada");
                }
            }else if(state.equals("dock")){
                b.line(ready?(en?"Refit from terminal inputs · 24 kFE":"Reequipá desde la entrada del puesto · 24 kFE")
                    :(en?"Check the dock arm before servicing.":"Revisá el brazo del muelle para continuar."));
                refit(b,y,key,id,ready);
                boolean prepaid=y.getBoolean("prepaid");
                b.line(prepaid?(en?"Release paid":"Salida pagada"):(en?"Release · 12 kFE":"Soltar satélite · 12 kFE"));
                if(b.action("out"+id,en?"Release":"Soltar",en?"Deploy and restore service.":"Desplegá paneles y restablecé el servicio.",
                    ready&&(prepaid||t.getInt("issFE")>=RELEASE))){
                    if(!prepaid)Book.inc(t,"issFE",-RELEASE);
                    phase(y,"release",now,200);b.result(en?"Deploying":"Iniciando despliegue");
                }
            }else if(state.equals("eva")&&base!=null){
                b.line((en?"Right-click frames with an empty hand.":"Clic derecho con mano vacía en los bastidores."));
                b.line("A "+base.west().toShortString()+" "+((y.getInt("pins")&1)>0?"✓":"·")+"   B "+base.west(3).toShortString()+" "+((y.getInt("pins")&2)>0?"✓":"·"));
            }else{
                b.line(state.equals("refit")?(en?"Installing ":"Instalando ")+name(y.getString("target"),en)
                        :(en?"Automatic operation. The arm has control.":"Maniobra automática a cargo del brazo."));
                b.line((en?"Active relays · ":"Repetidores activos · ")+t.getInt("repetidor"));
            }
        }
        if(base!=null){
            if(!y.getBoolean("instrument")){
                b.line((en?"EVA · use Sensors at ":"EVA · usá Sensores en ")+base.west(2).toShortString());
                b.line(en?"Second frame west of crane. Enables thermal.":"2.º bastidor al oeste de la grúa · habilita térmica");
            }else if(!y.getBoolean("calibrated")){
                b.line(en?"Installed. Test the sensor · 4 kFE":"Sensor instalado. Probalo · 4 kFE");
                if(b.action("test",en?"Test":"Probar sensor",en?"Enable thermal camera assembly.":"Calibrá la referencia para la cámara térmica.",ready&&t.getInt("issFE")>=4000)){
                    Book.inc(t,"issFE",-4000);y.putBoolean("calibrated",true);
                    b.result(en?"Sensor calibrated":"Sensor calibrado");
                }
            }else{
                b.line(thermal(t)?(en?"Thermal camera online":"Cámara térmica en línea")
                    :(en?"Calibrated · fit camera to a docked satellite":"Calibrado · equipá la cámara con el satélite acoplado"));
                b.line((en?"Crane · ":"Grúa · ")+base.toShortString());
            }
        }
        var history=sat.getList("history",Tag.TAG_STRING);
        if(!history.isEmpty()){
            var journal=new StringJoiner(" → ");
            for(int i=0;i<history.size();i++)journal.add(name(history.getString(i),en));
            if(b.action("log"+id,en?"Log":"Historial",journal.toString(),true))b.result(journal.toString());
        }
    }
    static Map<String,Integer> bill(String service){
        return switch(service){
            case "termica"->Map.of("sensores",1,"escaner",1);
            case "repetidor"->Map.of("antena",2,"receptor",1);
            case "espia"->Map.of("catalejo",1,"actuador",2);
            default->throw new IllegalArgumentException(service);
        };
    }
    private static String materials(String key,boolean en){
        return switch(key){
            case "termica"->en?"Sensors + scanner":"Sensores + escáner";
            case "repetidor"->en?"2 antennas + receiver":"2 antenas + receptor";
            default->en?"Spyglass + 2 actuators":"Catalejo + 2 actuadores";
        };
    }
    private static EntityRobit assistant(ServerPlayer p){
        for(var bot:p.serverLevel().getEntitiesOfClass(EntityRobit.class,new AABB(p.blockPosition()).inflate(4))){
            if(bot.isAlive()&&p.getUUID().equals(bot.getOwnerUUID())&&bot.distanceToSqr(p)<=16
                &&!bot.getEnergyContainer().extract(ROBIT_WORK,Action.SIMULATE,AutomationType.INTERNAL).smallerThan(ROBIT_WORK))return bot;
        }
        return null;
    }
    private static void refit(ProjectBoard b,CompoundTag y,String current,int id,boolean ready){
        var store=b.m.store;boolean en=b.english();
        for(String service:SERVICES){
            if(service.equals(current))continue;
            var bill=bill(service);
            boolean calibrated=!service.equals("termica")||y.getBoolean("calibrated");
            String cost=materials(service,en);
            boolean possible=ready&&calibrated&&store.missing(bill).isEmpty();
            for(boolean auto:new boolean[]{false,true}){
                if(auto&&!service.equals(y.getString("template")))continue;
                var bot=auto?assistant(b.p):null;
                int energy=REFIT+(auto&&!y.getBoolean("prepaid")?RELEASE:0);
                String label=auto?"Robit · "+name(service,en):name(service,en);
                String hint=cost+" · "+energy/1000+" kFE";
                if(!calibrated)hint+=en?" · Test external sensor first.":" · Probá primero el sensor exterior.";
                if(auto)hint+=en?" · Your Robit within 4 m, 2 kJ. Automatic release.":" · Tu Robit a 4 m con 2 kJ. Salida automática.";
                if(b.action((auto?"bot":"fit")+service+id,label,hint,possible&&b.t.getInt("issFE")>=energy&&(!auto||bot!=null))){
                    if(!store.pay(bill))return;
                    Book.inc(b.t,"issFE",-energy);
                    y.putBoolean("autoRelease",auto);
                    if(bot!=null){
                        bot.getEnergyContainer().extract(ROBIT_WORK,Action.EXECUTE,AutomationType.INTERNAL);
                        y.putBoolean("prepaid",true);
                    }
                    y.putString("target",service);phase(y,"refit",b.time,400);
                    b.result(en?"Fitting instrument · 20 s":"Montando instrumento · 20 s");
                }
            }
        }
    }
}
