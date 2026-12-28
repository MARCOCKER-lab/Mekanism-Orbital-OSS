package ar.orbital;

import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import static ar.orbital.CargoDockHoist.*;
import static ar.orbital.CargoDockSupply.*;

final class CargoDockView {
    private CargoDockView(){}
    private static String serial(CompoundTag t,String key){
        return t.hasUUID(key)?t.getUUID(key).toString().substring(0,8).toUpperCase(Locale.ROOT):"·";
    }
    private static String clock(long ticks){
        long s=Math.max(0,ticks+19)/20;
        return s/60+":"+(s%60<10?"0":"")+s%60;
    }
    private static String module(String key,boolean en){
        return switch(key){
            case "huerta" -> en?"Greenhouse":"Huerta";
            case "red_lunar" -> en?"Power grid":"Red";
            case "nodo_lunar" -> en?"Node":"Nodo";
            case "garaje" -> en?"Garage":"Garaje";
            case "radio_lunar" -> "Radio";
            case "planta" -> en?"Water plant":"Planta";
            case "tractor" -> "Tractor";
            case "excavadora" -> en?"Excavator":"Excavadora";
            case "camion" -> en?"Truck":"Camión";
            case "habitat_lunar" -> en?"Habitat":"Hábitat";
            case "lab_lunar" -> "Lab";
            case "taller_lunar" -> en?"Workshop":"Taller";
            case "prospector" -> "Prospector";
            default -> "·";
        };
    }
    private static String manifest(CompoundTag t,long time,boolean en){
        if(!pending(t))return t.hasUUID("dockReceived")?
            (en?"Delivered · ":"Recibido · ")+serial(t,"dockReceived")+"  +"+t.getInt("dockReceivedFE")+" FE":
            (en?"No ISS shipment":"Sin envíos de la ISS");
        var order=t.getCompound("dockShipment");
        String number=serial(order,"id");
        if(order.getBoolean("charging"))return number+(en?" feeding grid · +":" en red · +")+order.getInt("sentFE")+" FE";
        if(order.getBoolean("landed"))return number+(en?" · Empty M-01 output":" · Vaciá salida de M-01");
        long left=order.getLong("depart")-time;
        if(left+FLIGHT<=0)return number+(en?" · At M-01":" · En M-01");
        return number+(left>0?(en?" · Reserved":" · Reservado"):(en?" · In flight":" · En vuelo"))+" · ETA "+clock(left+FLIGHT);
    }
    private static String hoist(CompoundTag t,long time,boolean en){
        return switch(t.getString("dockStatus")){
            case "repair" -> (en?"Check frame · ":"Revisá pórtico · ")+t.getString("dockFault");
            case "range" -> en?"Visit the site of the next module":"Acercate a la zona de ampliación";
            case "asleep" -> en?"Waiting for M-01 to load":"En espera hasta cargar M-01";
            case "supply","pallet" -> (en?"Hoist · ":"Izado · ")+clock(CYCLE+t.getLong("dockStart")-time);
            case "energy" -> en?"Needs 12 kFE beyond life support":"Faltan 12 kFE sobre la reserva vital";
            case "clear" -> (en?"Clear · ":"Despejá · ")+t.getString("dockBlocked");
            case "occupied" -> (en?"Leave the work area · ":"Salí de la zona de obra · ")+t.getString("dockBlocked");
            default -> t.getBoolean("dockPaused")?(en?"Manual unloading":"Descarga manual"):
                (en?"Crane ready · 12 kFE per module":"Grúa lista · 12 kFE por módulo");
        };
    }
    static void show(ProjectBoard b){
        var t=b.t;
        boolean en=b.english(),iss=b.m.kind().equals("terminal_iss");
        if(!t.getBoolean("camp")||!t.contains("site")){
            b.line(en?"Deploy M-01 on the Moon first":"Primero desplegá M-01 en la Luna");
            return;
        }
        if(iss){orbit(b,en);return;}
        if(!b.m.getBlockPos().equals(control(t))){
            b.line(en?"Use M-01 Colony Control":"Usá el Control de colonia de M-01");
            b.line(control(t).toShortString());
            b.line(manifest(t,b.time,en));
            return;
        }
        var site=origin(t);
        b.line((en?"West dock · ":"Muelle oeste · ")+site.toShortString());
        if(!CargoDock.unlocked(t)){
            b.line(en?"Unload your first module manually":"Descargá a mano la primera ampliación");
            b.line(en?"1 · Launch a pallet from Earth":"1 · Enviá un palet desde la Tierra");
            b.line(en?"2 · Return with a crewed Starship":"2 · Volvé en una Starship tripulada");
            b.line(en?"3 · Unload from the flight console":"3 · Descargá en la consola de vuelo");
            return;
        }
        var moon=(ServerLevel)b.m.getLevel();
        var plan=plan(moon,site);
        if(!t.getBoolean("dockBuilt")||!plan.complete()){
            b.line(en?"Build the crane and receiving rack":"Montaje de grúa y depósito");
            if(plan.blocked()!=null){
                b.line((en?"Clear or support · ":"Despejá o calzá · ")+plan.blocked().toShortString());
                b.line(en?"Leave 5 × 5 along the X axis":"Dejá libre un vano de 5 × 5 sobre X");
                return;
            }
            var cost=plan.bill();
            b.line(cost.getOrDefault("grua",0)+(en?" crane · ":" grúa · ")+cost.getOrDefault("estante",0)+(en?" rack":" estante"));
            b.line(cost.getOrDefault("cuna",0)+(en?" cradles · ":" cunas · ")+cost.getOrDefault("estructura",0)+(en?" frames":" estructuras"));
            b.line(en?"Place parts in this terminal's inputs":"Poné las piezas en Entrada de este control");
            boolean enough=b.m.store.missing(cost).isEmpty();
            if(b.action("crane",en?"Install crane":"Montar grúa",en?"Keep the 5 × 5 gantry clear of players":"Dejá libre la zona de montaje de 5 × 5",enough))
                b.result(build(moon,b.m,t)?(en?"Crane connected":"Grúa conectada"):(en?"Clear the frame first":"Despejá el vano y revisá los apoyos"));
            return;
        }
        b.line(hoist(t,b.time,en));
        if(t.contains("cargo"))
            b.line((en?"Pallet ":"Palet ")+serial(t,"cargoId")+" · "+module(t.getString("cargo"),en));
        else b.line((en?"Last pallet ":"Último palet ")+serial(t,"dockLastId")+" · "+module(t.getString("dockLastModule"),en));
        b.line(manifest(t,b.time,en));
        b.line(en?"ISS packages go to Output in M-01":"Envíos de la ISS en Salida de M-01");
        boolean pause=t.getBoolean("dockPaused");
        if(b.action("mode",pause?(en?"Automatic":"Automatizar"):(en?"Pause modules":"Pausar módulos"),
            en?"Switch module unloading. ISS supply packages still arrive.":"Alterná la descarga de módulos. Los suministros de la ISS siguen llegando.",true)){
            t.putBoolean("dockPaused",!pause);
            b.result(pause?(en?"Automatic unloading":"Descarga automática"):(en?"Manual unloading":"Descarga manual"));
        }
        var order=t.getCompound("dockShipment");
        if(order.getBoolean("charging")&&b.action("take"+serial(order,"id"),en?"Disconnect cube":"Retirar cubo",
            en?"Move the remaining charge and the cube to Output.":"Pasá el cubo con su carga restante a Salida.",true))
            b.result(receipt(b.m,t)?(en?"Cube in Output":"Cubo en Salida"):(en?"Clear Output":"Vaciá Salida"));
    }
    private static void orbit(ProjectBoard b,boolean en){
        var t=b.t;
        if(!t.getBoolean("muelle")){b.line(en?"Launch the heavy docking module":"Enviá el muelle pesado a la ISS");return;}
        if(!t.getBoolean("dockBuilt")){b.line(en?"Install the crane at M-01":"Montá la grúa en M-01");return;}
        b.line((en?"ISS dock → M-01 · ":"Muelle ISS → M-01 · ")+t.getInt("issFE")/1000+" kFE");
        b.line(manifest(t,b.time,en));
        if(pending(t)){
            var order=t.getCompound("dockShipment");
            if(due(t,b.time))b.line(hoist(t,b.time,en));
            if(order.getLong("depart")>b.time){
                b.line((en?"Departure in ":"Sale en ")+clock(order.getLong("depart")-b.time));
                if(b.action("early"+serial(order,"id"),en?"Send now":"Adelantar salida",
                    en?"Depart immediately with the reserved shipment.":"Despachá ahora el envío reservado.",true)){
                    order.putLong("depart",b.time);
                    b.result(en?"Departed":"En camino");
                }
            }
            return;
        }
        var item=b.m.store.inventory.getStackInSlot(0);
        b.line(en?"First input · Full shulker box or energy cube":"Entrada 1 · Shulker con carga o cubo de energía");
        b.line(en?"Trip · 96 kFE prepaid · 3:00":"Vuelo · 96 kFE al reservar · 3:00");
        b.line(en?"The cube powers the colony automatically":"El cubo alimenta la colonia automáticamente");
        boolean valid=packed(item),ready=valid&&t.getInt("issFE")>=PRICE;
        b.line(!valid?(en?"Waiting for cargo":"Esperando carga"):ready?(en?"Ready to send":"Listo para envío"):(en?"Low ISS power":"Falta energía en la ISS"));
        int night=BoosterConfig.nightTicks();
        long dusk=b.time+20L*Moon.dayLeft(b.time,Book.site(t),night);
        if(dusk==b.time){
            int dawn=Moon.dawn(b.time,Book.site(t),night);
            if(dawn>=0)dusk+=20L*dawn+night;
        }
        String signature=Integer.toUnsignedString(item.save(new CompoundTag()).hashCode(),36);
        boolean now=b.action("send"+signature,en?"Launch":"Despachar",en?"Send the actual item in slot 1.":"Transferí el objeto de la primera ranura.",ready);
        boolean later=b.action("dusk"+signature,en?"At sunset":"Al ocaso",(en?"Reserve now. Depart in ":"Reservá ahora. Sale en ")+clock(dusk-b.time),ready&&dusk>b.time);
        if(now||later)b.result(dispatch(b.m,t,b.time,now?b.time:dusk)?(en?"Shipment reserved":"Envío reservado"):(en?"Check slot 1":"Revisá Entrada 1"));
    }
}
