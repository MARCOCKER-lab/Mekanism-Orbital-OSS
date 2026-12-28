package ar.orbital;

import net.minecraft.core.BlockPos;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.commands.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.*;
import static net.minecraft.commands.Commands.*;

public final class MekCommands {
    private static final Map<String,String> WORKS=Map.of(
        "base","Plataforma","portico","Pórtico","torre","Torre con captura",
        "linea","Línea Falcon","radio","Red de radio");
    private static int say(CommandSourceStack s,String msg){
        return say(s,Component.literal(msg));
    }
    private static int say(CommandSourceStack s,Component msg){
        s.sendSuccess(()->Component.literal("§3[Mek] §bOrbital §8· §f").append(msg),false);
        return 1;
    }
    private static int help(CommandSourceStack s){
        return say(s,"estado · inspeccionar · estacion · luna · radio\n"+
            "receta <pieza u obra> · base, radio, portico, torre y linea"+
            (s.hasPermission(2)?"\n§bPruebas en terreno llano · starship · falcon9\nVisita en creativo · estacion visitar · estacion volver":"")+
            "\n§7Usá un paxel de acero sobre una máquina para ver el diagnóstico.");
    }
    private static int works(CommandSourceStack s,String group){
        // La torre ya incluye la captura. Los puertos y el control se cuentan solo en la base.
        var counts=new LinkedHashMap<String,Integer>();
        for(String key:Frames.shapes.get(group).values())if(!key.equals("aire"))counts.merge(key,1,Integer::sum);
        var msg=Component.literal(WORKS.get(group)+" · "+counts.values().stream().mapToInt(Integer::intValue).sum()+" bloques\n");
        int i=0;
        for(var e:counts.entrySet()){
            if(i++>0)msg.append(" · ");
            msg.append(e.getValue()+" × ").append(Orbital.block(e.getKey()).getName());
        }
        return say(s,msg);
    }
    static void inspect(ServerPlayer p,Machine m){
        if(!m.allowed(p)){m.warn(p,"Acceso reservado al equipo");return;}
        var s=p.createCommandSourceStack();
        say(s,m.getDisplayName().getString()+" · "+m.getBlockPos().toShortString()+"\n"+m.status+" · "+m.store.fe+" FE · "+m.progress+"/"+m.work+" ticks");
        if(m.state.getBoolean("compact")&&Book.data(m).getBoolean("demo")){
            String check=TestPad.check(m);
            say(s,"Base de prueba · "+(check.isEmpty()?"§aCompleta":check));
            return;
        }
        for(String group:Frames.groups(m)){
            String check=Frames.check(m,group,null);
            p.sendSystemMessage(Component.literal("§7"+group+"  "+(check.isBlank()?"§aCompleto":"§e"+check)));
        }
    }
    private static String partName(String key){
        return switch(key){
            case "luz"->"Panel luminoso blanco (Mekanism Additions)";
            case "laminadora_cnc"->"Laminadora CNC";
            case "laminador"->"Conformadora de casco";
            case "banco"->"Banco de integración";
            case "soporte"->"Soporte";
            case "cuna"->"Cuna estructural";
            case "torre_mk2"->"Torre Mk2";
            case "kit_retorno"->"Kit de retorno de Super Heavy";
            case "superficie"->"Superficie";
            case "motor"->"Unidad motriz";
            case "guia"->"Guía";
            case "reserva"->"Reserva";
            case "arnes"->"Arnés";
            case "actuador"->"Actuador";
            case "almohadilla"->"Almohadilla";
            case "escaner"->"Escáner";
            case "bancada"->"Bancada";
            case "loseta"->"Loseta";
            case "sello"->"Junta de sellado";
            case "aporte"->"Aporte de soldadura";
            case "orejetas"->"Orejetas";
            case "caja"->"Caja de control";
            case "acero"->"Lingote de acero";
            case "osmio"->"Lingote de osmio";
            case "chapa"->"Chapa de acero";
            case "panel"->"Panel curvo";
            case "larguero"->"Larguero de acero";
            case "infundida"->"Aleación infundida";
            case "separador"->"Separador de osmio";
            case "hormigon"->"Hormigón gris claro";
            case "revestimiento"->"Revestimiento";
            case "minecraft:iron_trapdoor"->"Trampilla de hierro";
            case "mekanism:steel_casing"->"Carcasa de acero";
            default->key;
        };
    }
    private static String serviceLine(String kind,int ticks,Map<String,Integer> parts){
        var line=new StringBuilder("\n§b").append(kind).append(" · ").append(ticks/20).append(" s§r\n");
        parts.forEach((key,n)->line.append(n).append(" × ").append(partName(key)).append("  "));
        return line.toString();
    }
    private static String restack(){
        return "Super Heavy recuperado · Taller · "+BoosterConfig.repairFE()+" FE/t"+
            serviceLine("Reapilar",BoosterConfig.repairTicks(),BoosterConfig.repairParts())+
            serviceLine("Reapilar con reacondicionamiento cada "+BoosterConfig.life()+" vuelos",
                BoosterConfig.overhaulTicks(),BoosterConfig.overhaulParts())+
            "\nCada "+BoosterConfig.sparesEvery()+" vuelos sumá "+BoosterConfig.sparesMotors()+
            " × Unidad motriz y "+BoosterConfig.sparesFins()+" × Superficie.";
    }
    private static String machining(Plans.Cnc route){
        String machine=switch(route.machine()){
            case "rolling_mill"->"Laminadora CNC";
            case "lathe"->"Torno CNC";
            case "stamper"->"Estampadora CNC";
            default->route.machine();
        };
        return machine+" · More Machine (mekmm:cnc_"+route.machine()+")\n"+
            route.amount()+" × "+partName(route.material())+" → "+route.count()+" × "+partName(route.id())+
            (route.mold()==null?"":"\nMolde reutilizable · "+partName(route.mold()));
    }
    private static LiteralArgumentBuilder<CommandSourceStack> branch(String root){
        var node=literal(root).executes(c->help(c.getSource()));
        String prefix=root.equals("orbital")?"/mek orbital":"/"+root;
        var summon=literal("invocar").requires(s->s.hasPermission(2))
            .executes(c->say(c.getSource(),prefix+" invocar <starship|falcon9> · En terreno llano, en la Tierra"));
        for(String vehicle:new String[]{"starship","falcon9"}){
            var cmd=literal(vehicle).requires(s->s.hasPermission(2)).executes(c->{
                var s=c.getSource();return say(s,TestPad.summon(s.getPlayerOrException(),vehicle.equals("falcon9")));
            });
            node.then(cmd);summon.then(cmd);
        }
        node.then(summon);
        node.then(literal("estacion")
            .then(literal("visitar").requires(s->s.hasPermission(2)).executes(c->StationVisit.go(c.getSource(),c.getSource().getPlayerOrException())))
            .then(literal("volver").requires(s->s.hasPermission(2)).executes(c->StationVisit.back(c.getSource(),c.getSource().getPlayerOrException()))));
        node.then(literal("ayuda").executes(c->help(c.getSource())));
        node.then(literal("receta").then(argument("pieza",StringArgumentType.word()).suggests((c,b)->
            SharedSuggestionProvider.suggest(Stream.of(Plans.ordered.stream(),WORKS.keySet().stream(),Stream.of("hormigon"))
                .flatMap(ids->ids).distinct(),b)).executes(c->{
            var s=c.getSource();String id=StringArgumentType.getString(c,"pieza");
            String group=switch(id){
                case "plataforma"->"base";
                case "linea_ligera"->"linea";
                case "captura"->"torre";
                default->id;
            };
            if(WORKS.containsKey(group))return works(s,group);
            if(id.equals("reapilar"))return say(s,restack());
            if(id.equals("hormigon"))return say(s,"8 × Hormigón gris claro · Mesa de trabajo\n"+
                "4 × Arena · 4 × Grava · 1 × Tinte gris claro\nPoné el polvo de hormigón en contacto con agua para endurecerlo.");
            var j=Plans.recipes.get(id);
            if(j==null){s.sendFailure(Component.literal("Pieza desconocida · Usá Tab para ver las opciones"));return 0;}
            if(Plans.cnc.containsKey(id))return say(s,machining(Plans.cnc.get(id)));
            if(Plans.hulls.contains(id))j=Plans.flat(j);
            String station=Plans.rolling.contains(j.mode())?"Conformadora de casco":j.frame()?"Banco con bastidor":switch(j.mode()){
                case "portico"->"Control de lanzamiento · Pórtico";
                case "linea"->"Control de lanzamiento · Línea Falcon";
                case "banco"->"Banco de integración";
                case "mesa"->"Mesa de trabajo";
                case "reactor"->"Reactor de metanación";
                case "obra"->"Obra";
                default->j.mode();
            };
            StringBuilder msg=new StringBuilder(j.count()+" × "+partName(id)+" · "+station);
            if(j.cost()>0)msg.append(" · ").append(j.ticks()/20.0).append(" s · ").append(j.cost()).append(" FE/t");
            msg.append('\n');
            j.needs().forEach((key,n)->msg.append(n).append(" × ").append(partName(key)).append("  "));
            if(id.equals("torre_mk2"))msg.append("\nTras el primer alunizaje tripulado, completá la torre y el pórtico, cargá los insumos en el controlador y abrí Obra.");
            if(id.equals("kit_retorno"))msg.append("\nInstalalo en Obra después de mejorar la torre a Mk2. Reservá ").append(BoosterConfig.fuelPercent()).append("% extra de metano y LOX.");
            if(id.equals("metanacion"))msg.append("2.000 H₂ + 1.000 CO₂ → 1.000 CH₄ + 500 mB de agua");
            return say(s,msg.toString());
        })));
        node.then(literal("inspeccionar").executes(c->{
            var p=c.getSource().getPlayerOrException();
            if(p.pick(6,0,false) instanceof BlockHitResult hit){
                var be=p.level().getBlockEntity(hit.getBlockPos());
                if(be instanceof mekanism.common.tile.TileEntityBoundingBlock proxy)be=proxy.getMainTile();
                if(be instanceof Machine m){inspect(p,m);return 1;}
            }
            return say(c.getSource(),"Apuntá a una máquina de Orbital");
        }));
        for(String k:new String[]{"estado","luna","estacion","radio"})node.then(literal(k).executes(c->{
            var s=c.getSource();var p=s.getPlayerOrException();var t=Book.get(p.server).read(Worlds.team(p));
            String why=t.getBoolean("directLanded")?"Starship en la Luna · terminal "+BlockPos.of(t.getLong("directSite")).south(7).toShortString():
                t.hasUUID("directLaunch")?"Vuelo lunar en curso":"Tierra → Luna · Starship y Super Heavy · EVA, filtro"+(t.getBoolean("camp")?"":" y M-01");
            String line=switch(k){
                case "radio"->t.getInt("repetidor")+" repetidores · "+(t.getBoolean("signal")?"Enlace activo":"Sin enlace")+" · reserva "+t.getInt("radioFE")/800+" s · "+t.getString("rvStatus");
                case "estacion"->"ISS "+t.getInt("iss")+"/7 · "+t.getInt("issFE")+" FE · O₂ "+t.getInt("issO2")+" · "+(Book.station(t)?"Habitable":"Revisá la estación");
                case "luna"->"RV-01 "+t.getInt("samples")+"/3 · L-01 "+(t.getBoolean("l01")?"en órbita":"sin desplegar")+"\n"+why;
                default->"ISS "+t.getInt("iss")+"/7 · "+t.getInt("repetidor")+" repetidores · muestras "+t.getInt("samples")+"/3 · módulos lunares "+t.getInt("modules");
            };
            return say(s,line);
        }));
        return node;
    }
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void commands(RegisterCommandsEvent e){
        var dispatcher=e.getDispatcher();
        var parent=dispatcher.getRoot().getChild("mek");
        if(parent!=null&&parent.getChild("orbital")==null)parent.addChild(branch("orbital").build());
        dispatcher.register(branch("mekorbital"));
    }
}
