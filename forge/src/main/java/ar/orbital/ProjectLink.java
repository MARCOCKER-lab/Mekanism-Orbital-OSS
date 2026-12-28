package ar.orbital;

import java.util.*;
import java.util.function.Consumer;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.network.*;

/** El cliente pide una vista. Nunca envía posiciones, inventarios ni precios. */
final class ProjectLink {
    record Task(String id,String es,String en,String desc,String help,Consumer<ProjectBoard> run){
        String label(boolean english){return english?en:es;}
    }
    static final Task NIGHT=new Task("night","Noche lunar","Lunar night",
        "Reservas, huerta y amanecer","Reserves, crops and dawn",LunarReport::show);
    static final Task MAP=new Task("thermal","Mapa térmico","Thermal map",
        "Compará lecturas y buscá cuevas","Compare scans and find caves",LunarThermal::show);
    static final Task CONVOY=new Task("convoy","Ruta del hielo","Ice route",
        "Recorrido, carga y autonomía","Route, cargo and range",LunarConvoy::show);
    static final Task CARGO=new Task("dock","Muelle de carga","Cargo dock",
        "Grúa, depósito y entregas","Crane, storage and deliveries",CargoDock::show);
    static final Task OPTICS=new Task("lens","Óptica","Optics",
        "Vidrio de impacto y lentes","Impact glass and lenses",OrbitalOptics::show);
    static final Task RADIO=new Task("radio","Radioastronomía","Radio astronomy",
        "Triangulá desde la cara oculta","Observe from the far side",OrbitalOptics::show);
    static final Task YARD=new Task("yard","Astillero","Shipyard",
        "Captura y servicio de satélites","Capture and service satellites",OrbitalYard::show);
    static final Task ANNEX=new Task("annex","Ampliar la ISS","Expand the ISS",
        "Hábitats y control de presión","Habitats and pressure checks",OrbitalAnnex::show);
    static final Task SCOPE=new Task("scope","Telescopio","Telescope",
        "Espejos, alineación y lectura","Optics, alignment and readings",OrbitalScope::show);

    static List<Task> tasks(Machine m){
        Level l=m.getLevel();if(l==null)return List.of();
        boolean moon=l.dimension()==Orbital.MOON,orbit=l.dimension()==Orbital.ORBIT;
        return switch(m.kind()){
            case "terminal_lunar"->moon?List.of(NIGHT,MAP,CARGO,CONVOY,OPTICS):List.of();
            case "cultivos","banco_energia"->moon?List.of(NIGHT):List.of();
            case "garaje_lunar"->moon?List.of(CONVOY):List.of();
            case "terminal_iss"->orbit?List.of(YARD,ANNEX,OPTICS,SCOPE,MAP,CARGO,CONVOY):List.of();
            case "puesto_radio"->moon?List.of(RADIO,MAP,SCOPE):orbit?List.of(YARD,ANNEX,MAP):List.of(MAP,SCOPE);
            case "escritorio"->l.dimension()==Level.OVERWORLD?List.of(ANNEX,CONVOY,SCOPE):List.of();
            default->List.of();
        };
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        if(t.getBoolean("camp")||t.getBoolean("iss_centro")){
            CargoDock.tick(server,team,t,time);
            OrbitalOptics.tick(server,team,t,time);
        }
        if(t.getBoolean("camp")||t.getBoolean("iss_centro")||t.hasUUID("rv"))
            LunarThermal.tick(server,team,t,time);
        OrbitalYard.tick(server,team,t,time);
        LunarConvoy.tick(server,team,t,time);
        if(t.getBoolean("iss_centro")){
            OrbitalAnnex.tick(server,team,t,time);
            OrbitalScope.tick(server,team,t,time);
        }
    }

    record Snapshot(int menu,String id,String status,String detail,List<String> lines,List<ProjectBoard.Action> actions){
        private static String limit(String s,int max){
            if(s==null)return "";
            return s.length()>max?s.substring(0,max-1)+"…":s;
        }
        void write(FriendlyByteBuf buf){
            buf.writeVarInt(menu);buf.writeUtf(id,24);
            buf.writeUtf(limit(status,384),384);buf.writeUtf(limit(detail,1024),1024);
            buf.writeByte(lines.size());
            for(String line:lines)buf.writeUtf(limit(line,384),384);
            buf.writeByte(actions.size());
            for(var a:actions){
                buf.writeUtf(limit(a.id(),32),32);buf.writeUtf(limit(a.name(),112),112);
                buf.writeUtf(limit(a.hint(),384),384);buf.writeBoolean(a.enabled());
            }
        }
        static Snapshot read(FriendlyByteBuf buf){
            int menu=buf.readVarInt();String id=buf.readUtf(24),status=buf.readUtf(384),detail=buf.readUtf(1024);
            List<String> lines=new ArrayList<>();List<ProjectBoard.Action> actions=new ArrayList<>();
            int n=buf.readUnsignedByte();if(n>6)throw new IllegalArgumentException("lines");
            for(int i=0;i<n;i++)lines.add(buf.readUtf(384));
            int size=buf.readUnsignedByte();if(size>48)throw new IllegalArgumentException("actions");
            for(int i=0;i<size;i++)actions.add(new ProjectBoard.Action(buf.readUtf(32),buf.readUtf(112),buf.readUtf(384),buf.readBoolean()));
            return new Snapshot(menu,id,status,detail,lines,actions);
        }
    }
    private static final class Client {
        static void receive(Snapshot data){
            var player=net.minecraft.client.Minecraft.getInstance().player;
            if(player!=null&&player.containerMenu instanceof Panel menu&&menu.containerId==data.menu)menu.project=data;
        }
    }
    static void register(){
        Wire.CHANNEL.messageBuilder(Snapshot.class,6,NetworkDirection.PLAY_TO_CLIENT)
            .encoder(Snapshot::write).decoder(Snapshot::read)
            .consumerMainThread((data,ctx)->Client.receive(data)).add();
    }
    private static void reply(ServerPlayer p,Snapshot data){
        Wire.CHANNEL.send(PacketDistributor.PLAYER.with(()->p),data);
    }
    static boolean authorized(Machine m,ServerPlayer p){
        return p.isAlive()&&!p.isSpectator()&&m.allowed(p)&&m.getLevel()==p.level()
            &&!m.team.isEmpty()&&m.team.equals(Worlds.team(p));
    }
    static void request(Panel panel,ServerPlayer p,String text){
        Machine m=panel.machine;
        if(!panel.stillValid(p))return;
        int slash=text.indexOf('/');
        String id=slash<0?text:text.substring(0,slash),op=slash<0?"":text.substring(slash+1);
        Task task=tasks(m).stream().filter(x->x.id.equals(id)).findFirst().orElse(null);
        if(task==null)return;
        long now=p.server.overworld().getGameTime();
        if(op.isEmpty()){
            if(panel.projectAt>=0&&now-panel.projectAt<2)return;
            panel.projectAt=now;
        }else{
            if(panel.projectCommandAt>=0&&now-panel.projectCommandAt<3)return;
            panel.projectCommandAt=now;
        }
        boolean en=p.getLanguage().startsWith("en");
        if(!authorized(m,p)){
            reply(p,new Snapshot(panel.containerId,id,en?"Crew access only":"Solo el equipo de la misión","",List.of(),List.of()));return;
        }
        if(m.kind().equals("escritorio")){
            String why=Frequencies.check(m);
            if(!why.isBlank()){
                reply(p,new Snapshot(panel.containerId,id,en?"Synchronize mission control and dish":why,"",List.of(),List.of()));return;
            }
        }
        ProjectBoard b=new ProjectBoard(m,p,op);
        task.run.accept(b);
        String message=b.message;
        if(!op.isEmpty()){
            if(b.used){
                m.setChanged();Book.get(p.server).setDirty();
                b=new ProjectBoard(m,p,"");task.run.accept(b);
            }else message=en?"Unavailable. Check the requirements.":"Acción no disponible. Revisá los requisitos.";
        }
        reply(p,new Snapshot(panel.containerId,id,message,b.detail,b.lines,b.actions));
    }
}
