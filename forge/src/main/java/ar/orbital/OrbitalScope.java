package ar.orbital;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import static ar.orbital.OrbitalScopeFrame.*;

/** El primer telescopio conserva su misión independiente. Cada Falcon posterior
 * entrega un lote plegado de la misma familia. El inventario y los cierres son del equipo. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class OrbitalScope {
    private OrbitalScope(){}
    private static final String FRAME="scopeFrame", FACES="scopeFaces", WINGS="scopeWings", RAD="scopeRad",
        FOCUS="scopeFocus", LOADS="scopeLoads", SCAN="scopeScan", MAP="scopeMap";
    private static final Map<String,Integer> KIT=Map.of("viga",1,"radiador",2);
    private static final int INSTALL=12000, LOCK=1000, RESERVE=12000;

    // Worlds.deliver confirma el recibo UUID una sola vez. Las partidas previas
    // ya traen el indicador telescopio y no vuelven a pagar el satélite inicial.
    static void delivery(CompoundTag t){
        if(t.getBoolean("telescopio"))Book.inc(t,LOADS,1);
    }
    static int supply(CompoundTag t){
        return Math.max(0,Math.min(t.getInt(LOADS),2)*3-Integer.bitCount(t.getInt(FACES)&FULL));
    }
    static boolean ready(CompoundTag t){
        return t.getBoolean(FRAME)&&t.getInt(FACES)==FULL&&t.getInt(RAD)==3&&t.getBoolean(FOCUS);
    }
    private static boolean extended(CompoundTag t){return t.getInt(WINGS)==FULL;}
    private static int sector(CompoundTag t){return Math.floorMod(t.getInt("scopeSector"),OrbitalScopeSurvey.SECTORS.length);}
    private static boolean power(CompoundTag t,int fe){return t.getInt("issFE")>=RESERVE+fe;}
    private static boolean linked(ServerPlayer p,CompoundTag t){return p.level().dimension()==Orbital.ORBIT||t.getBoolean("signal");}

    static void show(ProjectBoard b){
        var t=b.t;boolean en=b.english();
        boolean local=b.m.getLevel().dimension()==Orbital.ORBIT;
        boolean demo=t.getBoolean("visit")&&b.p.isCreative();
        if(!linked(b.p,t)){b.line((en?"No station link. Check satellite coverage.":"Sin enlace con la ISS. Revisá la cobertura."));return;}
        int loads=t.getInt(LOADS);
        b.line((en?"Telescope · ":"Telescopio · ")+Math.min(loads,3)+(en?"/3 crates · ISS ":"/3 lotes · ISS ")+t.getInt("issFE")/1000+" kFE");
        if(!t.getBoolean(FRAME)){
            b.line((en?"Falcon 9 · first Telescope stays in orbit.":"Falcon 9 · carga Telescopio. El 1.º queda en órbita."));
            b.line((en?"Flights 2 and 3 each carry 3 mirror segments.":"El 2.º y 3.º traen 3 sectores cada uno."));
            b.line((en?"Flight 4 carries 12 folded extension mirrors.":"El 4.º pliega 12 espejos de ampliación."));
            if(!OrbitalStation.modern(t)||t.getInt("iss")<7){
                b.line((en?"Complete a modular ISS with an EVA airlock.":"Completá una ISS modular con salida EVA."));return;
            }
            if(!local){b.line((en?"Use the ISS terminal to mount the telescope.":"Armá el telescopio en la terminal de la ISS."));return;}
            b.line((en?"Terminal input · 1 truss and 2 radiators.":"Depósito de esta terminal · 1 viga y 2 radiadores."));
            String need=b.m.store.missing(KIT);
            boolean can=loads>0&&power(t,INSTALL)&&need.isEmpty();
            b.line(loads==0?(en?"Send folded segments from Earth.":"Enviá un lote plegado desde la Tierra."):!need.isEmpty()?(en?"Missing truss or radiators":need):
                !power(t,INSTALL)?(en?"Charge the ISS to 24 kFE.":"Reservá 24 kFE en la ISS."):(en?"Ready · east habitat support.":"Listo · anclaje en el hábitat este."));
            if(b.action("mount",(en?"Mount truss":"Montar viga"),(en?"Install 6 pivots and folded radiators · 12 kFE":"Instala las 6 rótulas con los radiadores cerrados · 12 kFE"),can)){
                String error=assemble(b.p.serverLevel(),center(t),Map.of(),current(t),en);
                if(!error.isEmpty()){b.result(error);return;}
                b.m.store.pay(KIT);Book.inc(t,"issFE",-INSTALL);t.putBoolean(FRAME,true);
                b.m.sound("radio",.5f,1);b.result((en?"Truss mounted. Put on an EVA suit and exit via the airlock.":"Viga extendida. Salí por la esclusa con el traje EVA."));
            }
            if(b.action("practice",(en?"EVA drill":"Ensayo EVA"),(en?"Creative tour only · frame and 3 practice crates":"Solo visita creativa · 3 lotes de práctica y estructura"),demo&&loads==0)){
                String error=assemble(b.p.serverLevel(),center(t),Map.of(),current(t),en);
                if(!error.isEmpty()){b.result(error);return;}
                t.putInt(LOADS,3);t.putBoolean(FRAME,true);
                b.result((en?"Creative tour · put on an EVA suit and exit via the airlock.":"Visita creativa · salí por la esclusa con el traje EVA."));
            }
            return;
        }
        var o=center(t);
        if(!local&&t.getBoolean("scopeDamaged")){b.line(en?"Check mirror supports from the ISS.":"Revisá los soportes desde la ISS.");return;}
        if(local&&!intact(b.p.serverLevel(),o,current(t))){
            repair(b,o);return;
        }
        int faces=t.getInt(FACES),wings=t.getInt(WINGS),rad=t.getInt(RAD);
        if(faces!=FULL||rad!=3){
            b.line((en?"EVA · pivots under the mirror at ":"EVA · rótulas bajo el espejo en ")+o.below().toShortString());
            b.line((en?"Right-click each side with an empty hand.":"Clic derecho con la mano vacía desde cada lado."));
            b.line((en?"Segments ":"Sectores ")+Integer.bitCount(faces)+(en?"/6 · available ":"/6 · disponibles ")+supply(t)+(en?" · 1 kFE each":" · 1 kFE c/u"));
            if(faces!=FULL)b.line(supply(t)>0?(en?"Remaining · ":"Pendientes · ")+missing(faces,en):(en?"Send another Telescope payload by Falcon 9.":"Enviá otra carga Telescopio en Falcon 9."));
            else b.line((en?"Radiators ":"Radiadores ")+Integer.bitCount(rad)+(en?"/2 · deploy on both sides.":"/2 · accioná ambos lados."));
            b.line((en?"Truss hinges · ":"Bisagras en la viga · ")+o.offset(0,-2,-6).toShortString());
            return;
        }
        if(!t.getBoolean(FOCUS)){
            b.line((en?"Guide star · Vega · ":"Estrella guía · Vega · ")+(extended(t)?18:6)+(en?" facets":" facetas"));
            int dx=t.getInt("scopeAz"),dy=t.getInt("scopeEl");
            b.detail="a,"+dx+","+dy+",0,0";
            b.line((en?"Offset · H ":"Centrado · H ")+dx+" V "+dy+(en?" · target 0/0":" · meta 0/0"));
            b.line((en?"Center Vega in the reticle.":"Centrá Vega en la retícula."));
            b.line((en?"Lock focus · 1 kFE":"Fijá el foco · 1 kFE"));
            if(!local){b.line((en?"Align the instrument from the ISS.":"Alineá el instrumento desde la ISS."));return;}
            trim(b,"az","Horizontal",dx,"scopeAz");trim(b,"el","Vertical",dy,"scopeEl");
            if(b.action("lock",(en?"Lock focus":"Fijar foco"),(en?"Lock the mirror on Vega":"Bloqueá el espejo sobre Vega"),dx==0&&dy==0&&power(t,LOCK))){
                t.putBoolean(FOCUS,true);Book.inc(t,"issFE",-LOCK);b.m.sound("radio",.58f,1.2f);b.result((en?"Focus locked":"Foco calibrado"));
            }
            return;
        }
        int sector=sector(t);
        var target=OrbitalScopeSurvey.aim(t,sector);
        b.line((extended(t)?(en?"18 facets · 8 m":"18 facetas · 8 m"):(en?"6 facets · 32 m":"6 facetas · 32 m"))+" · "+OrbitalScopeSurvey.label(sector,en)+" · X "+target.getX()+"  Z "+target.getZ());
        boolean busy=t.contains(SCAN);
        if(busy)b.detail="s,"+t.getCompound(SCAN).getInt("done")+",0,0,0";
        if(busy)b.line((en?"Scan ":"Barrido ")+t.getCompound(SCAN).getInt("done")+"/16 · "+status(t,en));
        else if(t.contains(MAP)){
            var prior=t.getCompound(MAP);
            OrbitalScopeSurvey.report(prior,en,b).forEach(b::line);
        }
        else b.line((en?"Choose a 128 × 128 m area near the base.":"Elegí una zona de 128 × 128 m junto a la base."));
        if(!extended(t))b.line(loads<3?(en?"Falcon 9 · send expansion crate.":"Falcon 9 · enviá la ampliación."):(en?"EVA · outer ring ":"EVA · corona exterior ")+Integer.bitCount(wings)+"/6.");
        else b.line((en?"Prediction · inspect the terrain.":"Predicción · verificá el terreno."));
        if(b.action("sector",(en?"Next area":"Cambiar zona"),(en?"Center and 8 sectors around the lunar site":"Centro y 8 sectores vecinos al sitio lunar"),!busy))t.putInt("scopeSector",(sector+1)%9);
        if(b.action("scan",(en?"Expose for 16 s":"Exponer 16 s"),(en?"80 FE/t · pauses below 12 kFE. Predicts original terrain.":"80 FE/t · pausa por debajo de 12 kFE. Predicción sobre relieve original."),!busy&&power(t,1600))){
            OrbitalScopeSurvey.start(t,sector,extended(t));t.putString("scopeStatus","Inicio");
            b.result((en?"Scan started. You can close this terminal.":"Barrido en curso. Podés cerrar la terminal."));
        }
        if(b.action("stop",(en?"Cancel":"Cancelar"),(en?"Keep the last complete exposure":"Conservá la última exposición completa"),busy)){
            t.remove(SCAN);b.result((en?"Exposure canceled":"Exposición cancelada"));
        }
    }
    private static void trim(ProjectBoard b,String id,String label,int value,String key){
        boolean en=b.english();
        if(b.action(id+"m",label+" −",(en?"Decrease by one step":"Corregí un paso hacia el negativo"),value>-3))b.t.putInt(key,value-1);
        if(b.action(id+"p",label+" +",(en?"Increase by one step":"Corregí un paso hacia el positivo"),value<3))b.t.putInt(key,value+1);
    }
    private static String missing(int mask,boolean en){
        StringBuilder labels=new StringBuilder();
        for(int i=0;i<6;i++)if((mask&(1<<i))==0)labels.append(OrbitalScopeSurvey.label(i+1+(i+1)/3,en)).append(" ");
        return labels.toString().trim();
    }
    private static void repair(ProjectBoard b,BlockPos o){
        boolean en=b.english();var l=b.p.serverLevel();var before=current(b.t);
        int n=0;
        for(var iter=before.entrySet().iterator();iter.hasNext();){
            var e=iter.next();var q=o.offset(e.getKey());
            if(!l.hasChunkAt(q)){b.line((en?"Move closer to ":"Acercate a ")+q.toShortString()+(en?" to inspect the frame.":" para revisar la estructura."));return;}
            if(l.getBlockState(q).is(Orbital.block(e.getValue())))continue;
            if(!l.isEmptyBlock(q)){b.line((en?"Clear space at ":"Despejá la pieza en ")+q.toShortString());return;}
            if(n++==0)b.line((en?"First damage at ":"Primer daño en ")+q.toShortString());
            iter.remove();
        }
        if(n==0){b.line((en?"Check the rib at ":"Revisá la costilla en ")+o.offset(ROOT).toShortString());return;}
        var bill=Map.of("panel_blanco",n);b.line((en?"Terminal input · ":"Depósito de terminal · ")+n+(en?" white panels":" paneles blancos"));
        if(b.action("repair",(en?"Repair":"Reparar"),(en?"1 white panel per missing piece · 1 kFE":"1 panel blanco por cada pieza perdida · 1 kFE"),b.m.store.missing(bill).isEmpty()&&power(b.t,LOCK))){
            String error=assemble(l,o,before,current(b.t),en);
            if(!error.isEmpty()){b.result(error);return;}
            b.t.remove("scopeDamaged");b.m.store.pay(bill);Book.inc(b.t,"issFE",-LOCK);b.result((en?"Instrument repaired":"Instrumento reparado"));
        }
    }

    static boolean observe(ServerPlayer p,CompoundTag t,long time){
        boolean en=p.getLanguage().startsWith("en");
        if(!ready(t))return false;
        if(!linked(p,t)){p.sendSystemMessage(Component.literal((en?"No station link":"Sin enlace con la ISS")));return true;}
        if(t.contains(MAP)){
            String report=String.join("\n",OrbitalScopeSurvey.report(t.getCompound(MAP),en));
            p.sendSystemMessage(Component.literal(report+(en?"\nPredicted geology · ISS archive":"\nGeología estimada · archivo de la ISS")));
        }else p.sendSystemMessage(Component.literal((en?"ISS · open Projects → Telescope to start scanning.":"ISS · Abrí Proyectos → Telescopio para iniciar el barrido.")));
        t.putLong("observation",time);
        return true;
    }

    private static String status(CompoundTag t,boolean en){
        var s=t.getString("scopeStatus");
        if(!en)return s;
        return switch(s){
            case "Inicio"->"Starting";
            case "Alineá el espejo"->"Check the mirror";
            case "Pausa · reserva eléctrica"->"Paused · low energy";
            case "Sin relieve lunar"->"No lunar terrain";
            default->"Exposing";
        };
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!t.getBoolean(FRAME))return;
        var l=server.getLevel(Orbital.ORBIT);
        if(l==null)return;
        var o=center(t);
        if(!ready(t)||!extended(t)&&t.getInt(LOADS)>=3)guide(l,o,t);
        if(!t.contains(SCAN))return;
        var moon=server.getLevel(Orbital.MOON);
        int cost=20*OrbitalScopeSurvey.DRAW;
        if(l.hasChunkAt(o.offset(-5,0,-10))&&l.hasChunkAt(o.offset(5,0,4))&&l.hasChunkAt(o.offset(5,0,-10))&&l.hasChunkAt(o.offset(-5,0,4))){
            t.putBoolean("scopeDamaged",!intact(l,o,current(t)));
        }
        if(!ready(t)||t.getBoolean("scopeDamaged")){t.putString("scopeStatus","Alineá el espejo");return;}
        if(!power(t,cost)){t.putString("scopeStatus","Pausa · reserva eléctrica");return;}
        if(moon==null||!OrbitalScopeSurvey.advance(moon,t,time)){t.putString("scopeStatus","Sin relieve lunar");return;}
        Book.inc(t,"issFE",-cost);
        t.putString("scopeStatus",t.contains(SCAN)?"Captando":"Mapa listo");
    }
    private static void guide(ServerLevel l,BlockPos o,CompoundTag t){
        if(!l.hasChunkAt(o)||l.getEntitiesOfClass(ServerPlayer.class,new AABB(o).inflate(36)).isEmpty())return;
        int face=t.getInt(FACES),rad=t.getInt(RAD);
        if(face!=FULL&&supply(t)>0)for(int i=0;i<6;i++){
            if((face&(1<<i))==0)mark(l,o.offset(PINS[i]));
        }else if(face==FULL&&rad!=3)for(int i=0;i<2;i++){
            if((rad&(1<<i))==0)mark(l,o.offset(COOLERS[i]));
        }else if(ready(t)&&t.getInt(LOADS)>=3&&!t.contains(SCAN))for(int i=0;i<6;i++){
            if((t.getInt(WINGS)&(1<<i))==0)mark(l,o.offset(PINS[i]));
        }
    }
    private static void mark(ServerLevel l,BlockPos q){
        l.sendParticles(ParticleTypes.END_ROD,q.getX()+.5,q.getY()-.16,q.getZ()+.5,2,.12,.06,.12,.008);
    }

    @SubscribeEvent(priority=EventPriority.LOW)
    public static void fit(PlayerInteractEvent.RightClickBlock e){
        if(!(e.getEntity() instanceof ServerPlayer p)||e.getLevel().dimension()!=Orbital.ORBIT
                ||e.getHand()!=InteractionHand.MAIN_HAND||!e.getItemStack().isEmpty()||e.getUseBlock()==Event.Result.DENY
                ||p.isSpectator()||!p.isAlive()||p.isPassenger())return;
        var l=p.serverLevel();var q=e.getPos();
        if(!p.canReach(q,0)||!l.mayInteract(p,q)||!l.hasChunkAt(q)||!l.getBlockState(q).is(Orbital.block(HUB)))return;
        var book=Book.get(p.server);
        var t=book.teams.getCompound(Worlds.team(p));
        if(!t.getBoolean(FRAME))return;
        var o=center(t);
        int pin=-1;
        for(int i=0;i<8;i++)if(q.equals(o.offset(i<6?PINS[i]:COOLERS[i-6])))pin=i;
        if(pin<0)return;
        e.setCancellationResult(InteractionResult.SUCCESS);e.setCanceled(true);
        boolean en=p.getLanguage().startsWith("en");
        if(!Airlock.ready(p)){p.displayClientMessage(Component.literal((en?"Equip a charged EVA suit":"Equipá el traje EVA cargado")),true);return;}
        String message=install(l,o,t,pin,en);
        p.displayClientMessage(Component.literal(message),true);
        book.setDirty();
    }

    static String install(ServerLevel l,BlockPos o,CompoundTag t,int pin){return install(l,o,t,pin,false);}
    static String install(ServerLevel l,BlockPos o,CompoundTag t,int pin,boolean en){
        if(pin<0||pin>=8||!t.getBoolean(FRAME))return en?"Mount the truss first":"Montá la viga";
        int inner=t.getInt(FACES),rad=t.getInt(RAD),outer=t.getInt(WINGS);
        int bit=1<<(pin%6);
        boolean cooling=pin>=6;
        BlockPos pos=o.offset(cooling?COOLERS[pin-6]:PINS[pin]);
        if(!power(t,LOCK))return (en?"Charge the ISS to 13 kFE":"Reservá 13 kFE en la ISS");
        if(cooling){
            if(inner!=FULL)return (en?"Install all 6 mirror segments first":"Instalá primero los seis sectores del espejo");
            if((rad&bit)!=0)return (en?"Radiator already extended":"Radiador ya extendido");
            rad|=bit;
        }else if((inner&bit)==0){
            if(supply(t)==0)return (en?"Send another Telescope payload by Falcon 9":"Enviá otra carga Telescopio con Falcon 9");
            inner|=bit;
        }else{
            if(inner!=FULL)return (en?"Segment installed · remaining ":"Sector instalado · faltan ")+missing(inner,en);
            if(rad!=3)return (en?"Deploy both radiators on the truss":"Extendé los dos radiadores sobre la viga");
            if(!t.getBoolean(FOCUS))return (en?"Align the mirror at the terminal":"Alineá el espejo en la terminal");
            if(t.contains(SCAN))return (en?"Wait for the exposure to finish":"Esperá al final de la exposición");
            if(t.getInt(LOADS)<3)return (en?"Send the Falcon 9 expansion crate":"Falta el lote de ampliación por Falcon 9");
            if((outer&bit)!=0)return (en?"Extension installed":"Ampliación instalada");
            outer|=bit;
        }
        String why=assemble(l,o,current(t),plan(inner,outer,rad),en);
        if(!why.isEmpty())return why;
        Book.inc(t,"issFE",-LOCK);t.putInt(FACES,inner);t.putInt(RAD,rad);
        if((rad==3&&cooling)||(outer==FULL&&t.getInt(WINGS)!=FULL)){
            t.putBoolean(FOCUS,false);t.putInt("scopeAz",outer==FULL?1:-2);t.putInt("scopeEl",outer==FULL?-2:1);
        }
        t.putInt(WINGS,outer);
        l.playSound(null,pos,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.55f,cooling?.68f:1.15f);
        if(rad==3&&!t.getBoolean(FOCUS))return (en?"Align the mirror at the ISS terminal":"Alineá el espejo desde la terminal de la ISS");
        return cooling?(en?"Radiator secured · one left":"Radiador fijado · falta uno"):outer!=0?(en?"Extension ":"Extensión ")+Integer.bitCount(outer)+"/6":
            inner==FULL?(en?"Mirror assembled. Deploy truss radiators.":"Espejo armado. Desplegá los radiadores en la viga."):(en?"Segment ":"Sector ")+OrbitalScopeSurvey.label(pin+1+(pin+1)/3,en)+" · "+Integer.bitCount(inner)+"/6";
    }
}
