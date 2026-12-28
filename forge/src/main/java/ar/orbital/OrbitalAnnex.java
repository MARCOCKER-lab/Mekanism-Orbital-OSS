package ar.orbital;

import java.util.*;
import mekanism.common.lib.security.ISecurityTile;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import static ar.orbital.OrbitalStation.*;
import static net.minecraft.core.Direction.*;

/** Dos bocas que no ocupan los ejes de expansión. La cámara de obra permanece
 * fuera del grafo de presión, con la pared original intacta, hasta el ensayo. */
final class OrbitalAnnex {
    private OrbitalAnnex(){}
    static final String TYPE="iss_anexo";
    private static final int BUILD=24_000, TEST=400, MIN_FE=600;
    private static final Map<String,Integer> PARTS=Map.of("iss_nodo",1,"puerta",1);
    record Port(String letter,String module,Direction side){
        String key(){return "issAnnex"+letter;}
        int parentRoom(CompoundTag t){
            for(int i=0;i<t.getInt("rooms");i++)if(module.equals(type(t,i)))return i;
            return -1;
        }
        int room(CompoundTag t){return t.getInt(key()+"Room")-1;}
        boolean draft(CompoundTag t){return t.getBoolean(key())&&room(t)<0;}
        BlockPos source(CompoundTag t){return center(t,parentRoom(t));}
        BlockPos origin(CompoundTag t){return source(t).relative(side,16);}
        BlockPos door(CompoundTag t){return source(t).relative(side,8);}
        String label(boolean en){
            return letter+(side==SOUTH?(en?" · South of west quarters":" · Sur del hábitat oeste"):
                    (en?" · West of the lab":" · Oeste del laboratorio"));
        }
    }
    static final List<Port> ports=List.of(new Port("A","iss_habitat",SOUTH),new Port("B","iss_lab",WEST));
    static String name(CompoundTag t,int i,boolean en){
        String label=en?"Annex":"Anexo";
        for(var port:ports)if(i==port.room(t))return label+" "+port.letter;
        return label;
    }
    static boolean underConstruction(CompoundTag t,BlockPos pos){
        for(var port:ports)if(port.draft(t)){
            var o=port.origin(t);
            var d=pos.subtract(o);
            if(d.getY()>=-3&&d.getY()<=7&&Math.abs(d.getX())<=6&&Math.abs(d.getZ())<=6)return true;
            if(d.getY()>=-2&&d.getY()<=4){
                int back=-d.getX()*port.side.getStepX()-d.getZ()*port.side.getStepZ();
                if(back>6&&back<=10&&Math.abs(d.getX()*port.side.getStepZ()-d.getZ()*port.side.getStepX())<=3)return true;
            }
        }
        return false;
    }
    // Una pila de bloques alcanza para los cuatro paños. Las luces, pasamanos,
    // boca de acceso y anclaje descansan sobre los montantes prefabricados.
    static void frame(Map<BlockPos,String> plan,BlockPos o,Direction axis,BlockPos anchor){
        for(int a=-2;a<=2;a++)for(int b=-1;b<=1;b++){
            plan.put(o.offset(b,5,a),null);
            for(var d:Direction.Plane.HORIZONTAL)if(d!=axis.getOpposite())
                plan.put(o.relative(d,5).relative(d.getClockWise(),a).above(2+b),null);
        }
        plan.put(anchor,"anclaje_mural");
        plan.put(o.offset(-4,0,3),"orb_ranura");
        plan.put(o.offset(4,0,3),"orb_rack_aire");
        plan.put(o.offset(2,-1,2),"orb_estribo");
    }
    private static boolean loaded(ServerLevel l,CompoundTag t,Port port){
        if(l==null||port.parentRoom(t)<0||!OrbitalStation.loaded(l,t,port.parentRoom(t)))return false;
        var o=port.origin(t);
        for(int x=-8;x<=8;x+=8)for(int z=-8;z<=8;z+=8)if(!l.hasChunkAt(o.offset(x,0,z)))return false;
        return true;
    }
    private static BlockPos obstruction(ServerLevel l,CompoundTag t,Port port){
        var socket=port.source(t).relative(port.side,5);
        for(int u=-1;u<=1;u++)for(int y=0;y<=2;y++){
            var p=socket.relative(port.side.getClockWise(),u).above(y);
            var s=l.getBlockState(p);
            if(!s.is(Orbital.block("orb_revestido"))&&!s.is(Orbital.block("cristal_mek")))return p;
        }
        return null;
    }
    // El inventario se cobra una sola vez y recién después de comprobar todo
    // el volumen, incluido el hueco interior. No se carga terreno remoto.
    static String deploy(ServerLevel l,CompoundTag t,Port port,Machine m,boolean creative,boolean en){
        if(!modern(t)||t.getInt("iss")<7||t.getBoolean(port.key())||!loaded(l,t,port))
            return en?"Port unavailable":"Puerto no disponible";
        int parent=port.parentRoom(t);
        if(!sealed(l,t,parent))return en?"Repair the parent module":"Repará el módulo de origen";
        var blocked=obstruction(l,t,port);
        if(blocked!=null)return (en?"Restore the original wall at ":"Restaurá el casco en ")+blocked.toShortString();
        var o=port.origin(t);
        var plan=new LinkedHashMap<BlockPos,String>();
        var dock=new Dock(parent,port.side);
        connect(plan,new ArrayList<>(),port.source(t),dock);
        module(plan,o,t.getInt("rooms"),TYPE,port.side);
        plan.put(o.relative(port.side.getOpposite(),5).above(3),Habitat.plate(port.module));
        if(t.getInt("issWingVersion")==0)plan.keySet().removeIf(q->q.getY()>=o.getY()+7);
        for(var p:plan.keySet()){
            if(!l.getWorldBorder().isWithinBounds(p)||l.isOutsideBuildHeight(p)||!l.isEmptyBlock(p))
                return (en?"Obstruction at ":"Obstáculo en ")+p.toShortString();
        }
        if(!l.getEntities((net.minecraft.world.entity.Entity)null,new AABB(o).inflate(7,7,7).minmax(new AABB(port.door(t)).inflate(3)),
                e->e.isAlive()&&!e.isSpectator()&&e.blocksBuilding).isEmpty())
            return en?"Clear the work area":"Despejá la obra";
        if(t.getInt("issFE")<BUILD)return en?"Requires 24 kFE":"Faltan 24 kFE";
        if(!creative&&!m.store.pay(PARTS))return en?"Load a node and a door":"Cargá un nodo y una puerta";
        Book.inc(t,"issFE",-BUILD);
        var mounts=Set.of("luz","pasamanos","anclaje_mural");
        for(boolean fixtures:new boolean[]{false,true})
            plan.forEach((p,k)->{if(k!=null&&mounts.contains(k)==fixtures)Habitat.place(l,p,k,m.team);});
        Bulkhead.install(l,port.door(t),port.side,m.team);
        t.putBoolean(port.key(),true);
        Book.get(l.getServer()).setDirty();
        return "";
    }
    private static void append(CompoundTag t,Port port){
        int i=t.getInt("rooms");
        int parent=port.parentRoom(t);
        t.putString("issType"+i,TYPE);
        t.putLong("issPos"+i,port.origin(t).asLong());
        t.putInt("issParent"+i,parent);
        t.putInt("rooms",i+1);
        t.putInt(port.key()+"Room",i+1);
        if(!t.contains("issFitoutFrom"))t.putInt("issFitoutFrom",i);
        if(!t.contains("issFairingFrom"))t.putInt("issFairingFrom",i);
        if(t.getInt("issWingVersion")==0&&!t.contains("issFirstSkin"))t.putInt("issFirstSkin",i);
    }
    /** Usa exactamente el detector de fugas que seguirá trabajando después.
     * Copiar sólo topología para no duplicar inventarios ni paquetes en tránsito. */
    static BlockPos hole(ServerLevel l,CompoundTag t,Port port){
        var draft=new CompoundTag();
        int n=t.getInt("rooms");
        draft.putInt("x",t.getInt("x"));draft.putInt("rooms",n);draft.putInt("issLayout",2);
        for(int i=0;i<n;i++){
            draft.putString("issType"+i,type(t,i));
            draft.putLong("issPos"+i,center(t,i).asLong());
            draft.putInt("issParent"+i,parent(t,i));
        }
        append(draft,port);
        var leak=breach(l,draft,n);
        return leak!=null?leak:breach(l,draft,port.parentRoom(t));
    }
    private static void smoke(ServerLevel l,BlockPos leak,BlockPos o){
        var here=Vec3.atCenterOf(leak);
        var v=here.subtract(Vec3.atCenterOf(o.above(2))).normalize();
        for(int k=1;k<=8;k++){
            var q=here.subtract(v.scale(.18*k));
            l.sendParticles(ParticleTypes.CLOUD,q.x,q.y,q.z,0,v.x,v.y,v.z,.09);
        }
        l.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,here.x,here.y,here.z,2,.06,.04,.06,.02);
    }
    static String inspect(ServerLevel l,CompoundTag t,Port port,long now,boolean en){
        if(!port.draft(t)||!loaded(l,t,port))return en?"Move closer to the frame":"Acercate al bastidor";
        if(t.getInt("issFE")<TEST)return en?"Requires 400 FE":"Faltan 400 FE";
        Book.inc(t,"issFE",-TEST);
        String id=port.key();
        t.remove(id+"Pass");t.remove(id+"Leak");
        var hole=hole(l,t,port);
        if(hole!=null){
            t.putLong(id+"Leak",hole.asLong());t.putLong(id+"Smoke",now+400);
            smoke(l,hole,port.origin(t));
            l.playSound(null,hole,Orbital.sounds.get("vent").get(),SoundSource.BLOCKS,.8f,1.2f);
            return (en?"Smoke · Leak at ":"Humo · Fuga en ")+hole.toShortString();
        }
        if(!Bulkhead.closed(l,port.door(t),port.side))return en?"Close and check the hatch":"Cerrá y revisá la compuerta";
        t.putBoolean(id+"Pass",true);
        l.playSound(null,port.origin(t),Orbital.sounds.get("lock").get(),SoundSource.BLOCKS,.7f,1.2f);
        return "";
    }
    static String open(ServerLevel l,CompoundTag t,Port port,boolean en){
        String id=port.key();
        if(!port.draft(t)||!loaded(l,t,port)||!t.getBoolean(id+"Pass"))
            return en?"Run a local smoke test":"Hacé una prueba de humo local";
        int parent=port.parentRoom(t);
        if(!sealed(l,t,parent)||t.getInt("issO2")<400||t.getInt("issFE")<MIN_FE||t.getInt("issFilter")<1)
            return en?"Check parent, 400 O₂, 600 FE and filters":"Revisá origen, 400 O₂, 600 FE y filtro";
        var blocked=obstruction(l,t,port);
        if(blocked!=null)return (en?"Restore wall at ":"Restaurá la pared en ")+blocked.toShortString();
        var leak=hole(l,t,port);
        if(leak!=null||!Bulkhead.closed(l,port.door(t),port.side)){
            t.remove(id+"Pass");
            return leak==null?(en?"Check the hatch":"Revisá la compuerta"):
                    (en?"New leak at ":"Fuga nueva en ")+leak.toShortString();
        }
        var socket=port.source(t).relative(port.side,5);
        for(int i=-1;i<=1;i++)for(int y=0;y<=2;y++)
            for(int s=1;s<=7;s++){
                var pos=socket.relative(port.side,s).relative(port.side.getClockWise(),i).above(y);
                if(s!=3&&!l.getBlockState(pos).getCollisionShape(l,pos).isEmpty())
                    return (en?"Clear the passage at ":"Despejá el paso en ")+pos.toShortString();
            }
        append(t,port);
        Breach.commission(t,port.room(t),port.door(t));
        for(int u=-1;u<=1;u++)for(int y=0;y<=2;y++)
            l.setBlock(socket.relative(port.side.getClockWise(),u).above(y),Blocks.AIR.defaultBlockState(),3);
        var sign=socket.above(3);
        if(l.getBlockState(sign).is(Orbital.block("orb_revestido")))
            l.setBlock(sign,Orbital.block(Habitat.plate(TYPE)).defaultBlockState().setValue(Orient.FACE,port.side.getOpposite()),3);
        markRoute(l,port.source(t),new Dock(parent,port.side));
        t.remove(id+"Pass");t.remove(id+"Smoke");
        Book.get(l.getServer()).setDirty();
        return "";
    }

    private static boolean ready(ServerLevel l,CompoundTag t,Port port){
        int i=port.room(t);
        return i>=0&&loaded(l,t,port)&&t.getInt("issO2")>0&&t.getInt("issFE")>0
                &&t.getInt("issFilter")>0&&Breach.pressurized(t,i)&&sealed(l,t,i);
    }
    private static boolean instrument(ServerLevel l,BlockPos o){
        for(var p:BlockPos.betweenClosed(o.offset(-4,0,-4),o.offset(4,4,4)))
            if(l.getBlockState(p).is(Blocks.BREWING_STAND))return true;
        return false;
    }
    static boolean lab(ServerLevel l,CompoundTag t){
        for(var port:ports)if(ready(l,t,port)&&instrument(l,port.origin(t)))return true;
        return false;
    }
    static boolean panorama(ServerLevel l,CompoundTag t){
        for(var port:ports)if(ready(l,t,port)){
            var o=port.origin(t);
            int glass=0;
            for(int a=-2;a<=2;a++)for(int b=-1;b<=1;b++)
                for(var d:Direction.Plane.HORIZONTAL)if(d!=port.side.getOpposite()){
                    var state=l.getBlockState(o.relative(d,5).relative(d.getClockWise(),a).above(b+2));
                    if((state.is(Tags.Blocks.GLASS)||state.is(Orbital.block("cristal_mek")))&&++glass>=5)return true;
                }
        }
        return false;
    }
    private static boolean member(ServerLevel l,String team,UUID owner){
        if(owner==null)return false;
        if(team.equals("p_"+owner))return true;
        var server=l.getServer();
        var member=server.getPlayerList().getPlayer(owner);
        if(member!=null)return team.equals(Worlds.team(member));
        // El dueño se desconectó pero otra persona del equipo puede seguir en
        // la ISS. La consulta por UUID lee exclusivamente la caché del servidor.
        var cache=server.getProfileCache();
        return cache!=null&&team.startsWith("g_")&&cache.get(owner)
                .map(profile->server.getScoreboard().getPlayersTeam(profile.getName()))
                .map(group->team.equals("g_"+group.getName())).orElse(false);
    }
    static int supply(ServerLevel l,String team,CompoundTag t,Port port){
        int fe=Math.min(4_000,t.getInt("issFE")-120_000);
        if(fe<=0||!ready(l,t,port))return 0;
        var outlet=port.origin(t).offset(2,0,2);
        if(!l.getBlockState(outlet.below()).is(Orbital.block("orb_estribo")))return 0;
        var machine=l.getBlockEntity(outlet);
        if(machine instanceof Machine m){
            if(!team.equals(m.team))return 0;
        }else if(machine instanceof ISecurityTile m&&m.hasSecurity()){
            if(!member(l,team,m.getOwnerUUID()))return 0;
        }else return 0;
        // Usar la misma cara que vería un cable. La máquina decide si tiene
        // lugar, su conversión J/FE y si aisló manualmente la cara inferior.
        int got=machine.getCapability(ForgeCapabilities.ENERGY,DOWN)
                .map(input->input.canReceive()?input.receiveEnergy(fe,false):0).orElse(0);
        Book.inc(t,"issFE",-got);
        return got;
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(!modern(t))return;
        var l=server.getLevel(Orbital.ORBIT);
        OrbitalAnnexSurvey.tick(server,t,time);
        for(var port:ports){
            String id=port.key();
            if(!t.getBoolean(id)||!loaded(l,t,port))continue;
            if(port.draft(t)){
                if(t.contains(id+"Leak")&&t.getLong(id+"Smoke")>time){
                    var p=BlockPos.of(t.getLong(id+"Leak"));
                    if(!l.getBlockState(p).isCollisionShapeFullBlock(l,p))smoke(l,p,port.origin(t));
                    else t.remove(id+"Leak");
                }
            }else if(t.getBoolean(id+"Feed"))t.putInt(id+"Flow",supply(l,team,t,port));
        }
    }
    static boolean panel(ServerPlayer p,BlockPos pos){
        if(p.level().dimension()!=Orbital.ORBIT)return false;
        var book=Book.get(p.server);
        var t=book.teams.getCompound(Worlds.team(p));
        for(var port:ports)if(port.draft(t)&&pos.equals(port.origin(t).offset(4,0,3))){
            boolean en=p.getLanguage().startsWith("en");
            String id=port.key();
            long now=p.server.overworld().getGameTime();
            if(now<t.getLong(id+"Valve"))return true;
            t.putLong(id+"Valve",now+10);
            boolean activate=p.isShiftKeyDown()&&t.getBoolean(id+"Pass");
            String text=activate?open(p.serverLevel(),t,port,en):inspect(p.serverLevel(),t,port,now,en);
            if(text.isEmpty())text=activate?(en?"Pressurizing · 3 s":"Presurizando · 3 s"):
                    (en?"Sealed · Shift + click to pressurize":"Estanco · Mayús + clic para presurizar");
            p.displayClientMessage(Component.literal(text),true);
            book.setDirty();
            return true;
        }
        return false;
    }
    static void show(ProjectBoard b){
        var t=b.t;boolean en=b.english();
        var l=b.p.server.getLevel(Orbital.ORBIT);
        boolean local=b.m.getLevel().dimension()==Orbital.ORBIT;
        if(l==null){b.line(en?"No orbital level":"Dimensión orbital no disponible");return;}
        if(t.getBoolean("iss_centro")&&!modern(t)){
            b.line(en?"Legacy station · Original layout kept":"ISS anterior · Se conserva la distribución");
            b.line(en?"No compatible ports":"Sin puertos compatibles con estos bastidores");
            return;
        }
        if(!local||t.getInt("iss")<7){
            OrbitalAnnexSurvey.show(b,l);
            return;
        }
        b.line("ISS · "+t.getInt("issFE")/1000+" kFE · "+t.getInt("issO2")+" O₂ · "+t.getInt("issFilter")+" s");
        if(ports.stream().anyMatch(port->port.draft(t)))
            b.line(en?"Fit 60 full cubes · 3 walls and the roof":"Cerrá 3 paredes y techo con 60 bloques enteros");
        else if(ports.stream().allMatch(port->port.room(t)>=0))
            b.line(en?"Observation · 5 panes. Lab · Brewing stand.":"Mirador · 5 vidrios. Lab · Soporte para pociones.");
        else b.line(en?"Each frame · 1 ISS node + 1 door + 24 kFE":"Cada bastidor · 1 nodo de la ISS + 1 puerta + 24 kFE");
        for(var port:ports){
            String id=port.key(),s=port.letter+" · ";
            if(port.parentRoom(t)<0){
                b.line(s+(en?"Requires ISS lab":"Falta el laboratorio de la ISS"));continue;
            }
            boolean nearby=loaded(l,t,port);
            var o=port.origin(t);
            if(!t.getBoolean(id)){
                b.line(port.label(en)+(nearby?"":en?" · Out of range":" · Fuera de alcance"));
                if(b.action("build"+port.letter,s+(en?"Deploy frame":"Montar bastidor"),
                        en?"24 kFE from ISS. Put one ISS node and one door into this terminal.":
                        "24 kFE de la ISS. Dejá 1 nodo de la ISS y 1 puerta en esta terminal.",nearby)){
                    String why=deploy(l,t,port,b.m,b.p.isCreative(),en);
                    b.result(why.isEmpty()?(en?"EVA · Frame at ":"EVA · Bastidor en ")+o.toShortString():why);
                }
                continue;
            }
            if(port.draft(t)){
                boolean passed=t.getBoolean(id+"Pass");
                b.line(port.label(en)+" · "+o.toShortString());
                if(!nearby)b.line(en?"Approach the frame in EVA":"Acercate al bastidor con el EVA");
                else if(passed)b.line(en?"Sealed · Ready to pressurize":"Estanco · Listo para presurizar");
                else if(t.contains(id+"Leak"))b.line((en?"Last leak at ":"Última fuga en ")+BlockPos.of(t.getLong(id+"Leak")).toShortString());
                else b.line(en?"EVA · Fill four 5 × 3 panels":"EVA · Completá 4 paños de 5 × 3");
                if(b.action("test"+port.letter,s+(en?"Smoke test":"Ensayo de humo"),
                        en?"400 FE. The first leak vents for 20 s. You can also use the air rack inside the frame.":
                        "400 FE. Marca la primera fuga por 20 s. También podés pulsar el rack de aire dentro del bastidor.",nearby)){
                    String why=inspect(l,t,port,b.time,en);
                    b.result(why.isEmpty()?(en?"Tight seal":"Ensayo estanco"):why);
                }
                if(b.action("open"+port.letter,s+(en?"Pressurize":"Presurizar"),
                        en?"Recheck, connect and pump · 400 O₂ available and 600 FE. Keep the door closed.":
                        "Verificar, conectar y bombear · 400 O₂ disponibles y 600 FE. Cerrá la compuerta.",nearby&&passed)){
                    String why=open(l,t,port,en);
                    b.result(why.isEmpty()?(en?"Pressurizing · 3 s":"Presurizando · 3 s"):why);
                }
                continue;
            }
            boolean safe=ready(l,t,port);
            b.line(s+o.toShortString()+" · "+(!nearby?(en?"No data":"Sin datos"):
                    safe?(en?"Pressurized":"Presurizado"):(en?"No air":"Sin aire")));
            boolean feed=t.getBoolean(id+"Feed");
            int flow=t.getInt(id+"Flow");
            var outlet=o.offset(2,0,2);
            String power=!feed?(en?"Off":"Apagada"):!safe?(en?"Isolated":"Aislada"):
                    flow>0?flow+" FE/s":t.getInt("issFE")<=120000?(en?"Reserve":"En reserva"):
                    l.getBlockEntity(outlet)==null?(en?"Place a machine":"Falta una máquina"):
                    (en?"Check input and owner":"Revisá entrada y dueño");
            b.line((en?"Socket ":"Toma ")+outlet.toShortString()+" · "+power);
            if(b.action("feed"+port.letter,s+(feed?(en?"Unplug":"Cortar FE"):(en?"Power on":"Dar energía")),
                    en?"Place a Mekanism or Orbital machine with a bottom input on the marked tile. 200 FE/t, reserving 120 kFE.":
                    "Poné una máquina Mekanism u Orbital con entrada inferior sobre la marca. 200 FE/t. Reserva 120 kFE.",feed||safe)){
                t.putBoolean(id+"Feed",!feed);
                t.putInt(id+"Flow",0);
                b.result(feed?(en?"Disconnected":"Desconectado"):(en?"Powered":"Toma habilitada"));
            }
        }
        if(b.action("guide",en?"Fit-out guide":"Cómo equipar",
                en?"Add a brewing stand for lenses, five glass panels for surveys, or a machine on the floor socket.":
                "Agregá un soporte para pociones para las lentes, 5 vidrios laterales para imágenes o una máquina en la toma.",true))
            b.result(en?"Lab · Brewing stand. Observation · 5 side windows. Workshop · Power the socket.":
                    "Laboratorio · Soporte para pociones. Mirador · 5 vidrios. Taller · Activá la toma.");
        OrbitalAnnexSurvey.camera(b,l);
    }
}
