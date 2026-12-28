package ar.orbital;

import java.util.*;
import java.util.concurrent.CompletionException;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.nbt.visitors.CollectFields;
import net.minecraft.nbt.visitors.FieldSelector;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.phys.Vec3;

/** Canales de telemetría privados por equipo y plataforma. Los recursos viajan por las capacidades de la máquina. */
final class Frequencies {
    static final int RANGE=160;
    static final int TRACK_FE=800; // Un ciclo de un segundo, 40 FE/t.
    private static final int RESERVE_CAPACITY=TRACK_FE*3600, DESK_MIN=800;
    private static final TicketType<ChunkPos> VIEW=TicketType.create("mekorbital_radio",
        Comparator.comparingLong(ChunkPos::toLong),120);
    private static final String[] KIND={"controlador","escritorio","parabola"};
    private static final String[] KEY={"freqPad","freqDesk","freqDish"};
    private static final String[] NAME={"controlador","escritorio","parabólica"};
    private static int band(Machine m){return m.state.getInt("frequency");}
    static boolean device(Machine m){
        return !m.state.getBoolean("compact")&&(m.kind().equals(KIND[0])||m.kind().equals(KIND[1])||m.kind().equals(KIND[2]));
    }
    private static Machine at(Level l,BlockPos pos,int role){
        if(l==null||!l.hasChunkAt(pos))return null;
        return l.getBlockEntity(pos) instanceof Machine m&&!m.isRemoved()&&m.kind().equals(KIND[role])&&device(m)?m:null;
    }
    private static BlockPos home(Machine m){
        if(m.kind().equals(KIND[0]))return m.getBlockPos();
        if(m.state.contains(KEY[0]))return BlockPos.of(m.state.getLong(KEY[0]));
        return m.getBlockPos().west(m.kind().equals(KIND[2])?9:0).south().below();
    }
    private static BlockPos standard(Machine pad,int i){
        return i==0?pad.getBlockPos():Frames.axis(pad).offset(i==2?9:0,1,6);
    }
    private static BlockPos pos(Machine pad,int i){
        return i>0&&pad.state.contains(KEY[i])?BlockPos.of(pad.state.getLong(KEY[i])):standard(pad,i);
    }
    static Machine peer(Machine m,int role){
        var pad=at(m.getLevel(),home(m),0);
        return pad==null?null:at(m.getLevel(),pos(pad,role),role);
    }
    static boolean inRange(Machine pad,Machine device){
        return inRange(pad.getBlockPos(),device.getBlockPos());
    }
    private static boolean inRange(BlockPos p,BlockPos q){
        return p.distSqr(q)<=RANGE*RANGE;
    }
    // Un ticket de nivel FULL sólo permite consultar los bloques. El vuelo usa
    // sus propios tickets de simulación. No explorar terreno para buscar equipos.
    private static boolean existing(ServerLevel l,ChunkPos chunk){
        var cache=l.getChunkSource();
        if(cache.getChunkNow(chunk.x,chunk.z)==null){
            var fields=new CollectFields(new FieldSelector(StringTag.TYPE,"Status"),
                new FieldSelector(IntTag.TYPE,"xPos"),new FieldSelector(IntTag.TYPE,"zPos"));
            try{cache.chunkScanner().scanChunk(chunk,fields).join();}
            catch(CompletionException ignored){return false;}
            if(fields.getMissingFieldCount()!=0||!(fields.getResult() instanceof CompoundTag data)
                ||data.getInt("xPos")!=chunk.x||data.getInt("zPos")!=chunk.z
                ||ChunkStatus.byName(data.getString("Status"))!=ChunkStatus.FULL)return false;
            l.getChunk(chunk.x,chunk.z);
        }
        cache.addRegionTicket(VIEW,chunk,0,chunk);
        return true;
    }
    private static boolean accessible(ServerLevel l,BlockPos q,ServerPlayer player){
        return !l.isOutsideBuildHeight(q)&&l.getWorldBorder().isWithinBounds(q)
            &&(player==null||l.mayInteract(player,q));
    }
    private static boolean operator(Machine m,ServerPlayer player){
        return m!=null&&m.team.equals(Worlds.team(player))&&m.allowed(player)
            &&(!m.team.startsWith("p_")||m.owner==null||player.getUUID().equals(m.owner))
            &&accessible(player.serverLevel(),m.getBlockPos(),player);
    }
    private static boolean local(Machine source,ServerPlayer player){
        return player!=null&&player.isAlive()&&!player.isSpectator()&&source!=null&&!source.isRemoved()
            &&source.getLevel()==player.serverLevel()&&player.level().dimension()==Level.OVERWORLD
            &&player.distanceToSqr(Vec3.atCenterOf(source.getBlockPos()))<=64
            &&operator(source,player)
            &&at(source.getLevel(),source.getBlockPos(),source.kind().equals(KIND[1])?1:0)==source;
    }
    // La única dirección aceptada es la guardada al sincronizar. Comprobar los
    // límites y la dirección de vuelta antes de abrir el siguiente extremo.
    private static Machine restore(Machine source,ServerPlayer player){
        if(!local(source,player))return null;
        return restoreLinked(source,player.serverLevel(),player);
    }
    private static Machine restoreLinked(Machine source,ServerLevel l,ServerPlayer player){
        int role=source.kind().equals(KIND[1])?1:0;
        for(String key:KEY)if(!source.state.contains(key,Tag.TAG_LONG))return null;
        var p=home(source);
        if(source.state.getLong(KEY[role])!=source.getBlockPos().asLong()||!inRange(p,source.getBlockPos())
            ||!accessible(l,p,player)||!existing(l,new ChunkPos(p)))return null;
        var pad=at(l,p,0);
        if(!available(pad,source.team,player)||!pos(pad,role).equals(source.getBlockPos())||!same(pad,pad))return null;
        var axis=Frames.axis(pad);
        if(!inRange(p,axis))return null;
        for(int i=1;i<=2;i++){
            var q=pos(pad,i);
            if(!inRange(p,q)||!accessible(l,q,player)||!existing(l,new ChunkPos(q)))return null;
            var part=at(l,q,i);
            if(!available(part,source.team,player))return null;
            if(i==2)for(int x=(q.getX()-1)>>4;x<=(q.getX()+1)>>4;x++)
                for(int z=(q.getZ()-1)>>4;z<=(q.getZ()+1)>>4;z++)
                    if((x!=(q.getX()>>4)||z!=(q.getZ()>>4))&&!existing(l,new ChunkPos(x,z)))return null;
        }
        return pad;
    }
    static Machine remotePad(Machine desk,ServerPlayer player){
        if(desk==null||desk.isRemoved()||!desk.kind().equals(KIND[1])||band(desk)<1||band(desk)>9999)return null;
        var pad=restore(desk,player);
        if(!operator(pad,player)||!operator(peer(desk,2),player)||!check(desk).isEmpty())return null;
        // Recuperar sólo los sectores que ocupará la verificación de este vehículo.
        // Las piezas faltantes las diagnostica Frames.structure durante la previa.
        if(!pad.vehicle.isEmpty()&&pad.countdown==0&&pad.flight==0){
            var chunks=new HashSet<ChunkPos>();
            var axis=Frames.axis(pad);
            for(String group:Launch.light(pad.vehicle)?List.of("base","linea"):List.of("base","portico","torre"))
                for(var offset:Frames.shapes.get(group).keySet())chunks.add(new ChunkPos(axis.offset(offset)));
            for(var chunk:chunks)existing(player.serverLevel(),chunk);
            if(!local(desk,player)||peer(desk,0)!=pad||!operator(pad,player)
                ||!operator(peer(desk,2),player)||!check(desk).isEmpty())return null;
        }
        return pad;
    }
    private static boolean base(Machine dish){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++){
            var q=dish.getBlockPos().offset(x,-1,z);
            if(!Frames.matches(dish.getLevel(),q,"carcasa"))return false;
        }
        return true;
    }
    private static boolean same(Machine device,Machine pad){
        if(!pad.team.equals(device.team)||band(pad)!=band(device)||!inRange(pad,device))return false;
        for(int i=0;i<3;i++)
            if(!device.state.contains(KEY[i],Tag.TAG_LONG)||device.state.getLong(KEY[i])!=pos(pad,i).asLong())return false;
        return true;
    }
    static String check(Machine m){
        return check(m,false);
    }
    // La reserva de radio sigue funcionando en órbita si la instalación está descargada.
    static boolean reserve(Machine desk,String team){
        return desk.kind().equals("escritorio")&&team.equals(desk.team)&&band(desk)>0&&check(desk,true).isEmpty();
    }
    private static String check(Machine m,boolean cached){
        if(!device(m)||band(m)<1||band(m)>9999)return "Frecuencia → Sincronizar";
        var l=m.getLevel();
        BlockPos p=home(m);
        if(!l.hasChunkAt(p))return cached?"":"Acercate al controlador";
        var pad=at(l,p,0);
        if(pad==null||!same(pad,pad)||!same(m,pad))return "Revisá la frecuencia del controlador";
        for(int i=1;i<=2;i++){
            var q=pos(pad,i);
            if(!l.hasChunkAt(q)){if(cached)continue;return "Sector sin cargar · "+NAME[i];}
            var part=at(l,q,i);
            if(part==null)return "Falta "+NAME[i]+" · Sincronizar";
            if(!same(part,pad)||m.kind().equals(KIND[i])&&part!=m)return "Revisá frecuencia · "+NAME[i];
            if(i==2&&!base(part)&&(!cached||l.hasChunksAt(q.offset(-1,-1,-1),q.offset(1,0,1))))
                return "Falta la base 3×3 de la parabólica";
            if(cached&&i==2&&!l.canSeeSky(q.above(8)))return "Parabólica obstruida";
        }
        return "";
    }
    static String ready(Machine source){
        String problem=check(source);
        if(!problem.isEmpty())return problem;
        // En una cuenta iniciada en la plataforma el piloto ya cerró la ventana.
        if(source.countdown>0&&!source.state.contains("remoteDesk")&&source.getLevel() instanceof ServerLevel l)
            restoreLinked(source,l,null);
        var desk=peer(source,1);
        var dish=peer(source,2);
        if(desk.store.fe<DESK_MIN)return "Escritorio sin FE";
        if(!source.getLevel().canSeeSky(dish.getBlockPos().above(8)))return "Parabólica obstruida";
        return powered(desk,dish,network(source))?"":"Sin energía de radio · alimentá la parabólica";
    }

    private static boolean available(Machine m,String team,ServerPlayer player){
        return m!=null&&(m.team.equals(team)||m.team.isEmpty()&&m.owner==null&&player!=null)
            &&(player==null||m.allowed(player)&&player.serverLevel().mayInteract(player,m.getBlockPos()));
    }
    // Sólo el botón hace una búsqueda en chunks ya cargados. En ticks normales se leen tres posiciones.
    private static Machine find(Machine origin,int role,String team,ServerPlayer player,int channel){
        var l=origin.getLevel();var center=origin.getBlockPos();
        Machine candidate=null;int best=0;boolean tie=false;
        for(int x=(center.getX()-RANGE)>>4;x<=((center.getX()+RANGE)>>4);x++)
        for(int z=(center.getZ()-RANGE)>>4;z<=((center.getZ()+RANGE)>>4);z++){
            var chunk=l.getChunkSource().getChunkNow(x,z);
            if(chunk==null)continue;
            for(var be:chunk.getBlockEntities().values()){
                if(!(be instanceof Machine m)||!m.kind().equals(KIND[role])||!device(m)
                    ||!team.equals(m.team)||!available(m,team,player)||!inRange(origin,m))continue;
                if(role==2&&!base(m))continue;
                if(role>0&&m.state.contains(KEY[0])&&!home(m).equals(center))continue;
                if(role==0&&m.state.contains(KEY[1])&&!pos(m,1).equals(center)){
                    var p=pos(m,1);
                    if(!l.hasChunkAt(p)||at(l,p,1)!=null)continue;
                }
                int rank=band(m)==channel?2:band(m)==0?1:0;
                if(rank>best){best=rank;candidate=m;tie=false;}
                else if(rank==best)tie=true;
            }
        }
        return tie?null:candidate;
    }
    static String sync(Machine source,ServerPlayer player,int channel){
        if(channel<1||channel>9999)return "Elegí un canal de 1 a 9999";
        var l=source.getLevel();
        if(l==null||l.isClientSide||l.dimension()!=Level.OVERWORLD||!device(source)
            ||source.kind().equals(KIND[2]))return "Usá el escritorio o el controlador";
        String team=player==null?source.team:Worlds.team(player);
        if(player!=null&&(player.level()!=l||!available(source,team,player)))return "Solo el equipo propietario puede sintonizar";
        if(source.state.contains(KEY[0])&&player!=null)restore(source,player);
        var pad=at(l,home(source),0);
        if(pad==null&&!source.kind().equals(KIND[0]))pad=find(source,0,team,player,channel);
        if(!available(pad,team,player)||!inRange(pad,source))return "Acercá un controlador de tu equipo";
        if((pad.countdown>0||pad.flight>0)&&!(player==null&&pad.recoverRadio&&band(pad)==0))return "Esperá a que termine el vuelo";
        Machine[] group={pad,null,null};
        for(int i=1;i<3;i++){
            var q=pos(pad,i);
            if(!l.hasChunkAt(q)&&pad.state.contains(KEY[i]))return "Acercate a "+NAME[i]+" para vincular";
            var m=at(l,q,i);
            if(i==1&&source!=pad){
                if(m!=null&&m!=source)return "El controlador ya tiene escritorio";
                m=source;
            }
            if(m==null)m=find(pad,i,team,player,channel);
            if(m==null)return "Buscá un único "+NAME[i]+" a "+RANGE+" bloques o menos";
            if(!available(m,team,player))return "Otro equipo · "+NAME[i];
            if(!inRange(pad,m))return "Fuera de alcance · "+NAME[i];
            if(m.state.contains(KEY[0])&&!home(m).equals(pad.getBlockPos()))
                return "Ya vinculado · "+NAME[i];
            if(i==2&&!base(m))return "Faltan carcasas bajo la parábola · 3×3";
            group[i]=m;
        }
        // Validación completa antes de cambiar una frecuencia o reclamar los bloques de la demo.
        for(var m:group){
            if(player!=null&&m.team.isEmpty()&&m.owner==null)m.claim(player);
            m.state.putInt("frequency",channel);
            for(int i=0;i<3;i++)m.state.putLong(KEY[i],group[i].getBlockPos().asLong());
        }
        for(var m:group){refresh(m);m.sync();}
        return "";
    }
    static void opened(Machine m,ServerPlayer p){
        if(!device(m)||m.kind().equals(KIND[2])||!m.team.equals(Worlds.team(p)))return;
        restore(m,p);
        if(refresh(m))m.sync();
        // Sólo adoptar la instalación original sin propietario. Los cambios manuales se respetan.
        var pad=at(m.getLevel(),home(m),0);
        if(pad==null)return;
        var desk=at(m.getLevel(),pos(pad,1),1);
        var dish=at(m.getLevel(),pos(pad,2),2);
        if(desk==null||dish==null||m!=pad&&m!=desk)return;
        if(band(pad)==band(desk)&&band(desk)==band(dish)
                &&(band(m)==0||pad.team.isEmpty()||desk.team.isEmpty()||dish.team.isEmpty()))
            sync(m,p,Math.max(1,band(m)));
    }
    static void moved(Machine pad,BlockPos previous){
        if(!device(pad)||!pad.state.contains(KEY[0]))return;
        pad.state.putLong(KEY[0],pad.getBlockPos().asLong());
        var moved=new ArrayList<Machine>();
        moved.add(pad);
        for(int i=1;i<=2;i++){
            var part=at(pad.getLevel(),pos(pad,i),i);
            if(part!=null&&part.team.equals(pad.team)&&home(part).equals(previous)){
                part.state.putLong(KEY[0],pad.getBlockPos().asLong());moved.add(part);
            }
        }
        for(var part:moved){refresh(part);part.sync();}
    }
    static void press(Machine m,ServerPlayer player,String action){
        int channel;
        try{channel=Integer.parseInt(action.substring(5));}catch(NumberFormatException ignored){return;}
        if(!device(m)||channel<1||channel>9999||!Worlds.team(player).equals(m.team))return;
        long tick=m.getLevel().getGameTime();
        if(m.lastTune==tick)return;
        m.lastTune=tick;
        String error;
        if(action.startsWith("sync/"))error=sync(m,player,channel);
        else{
            var pad=peer(m,0);
            if(pad!=null&&(pad.countdown>0||pad.flight>0))error="Hay un vuelo en curso";
            else{m.state.putInt("frequency",channel);error="";}
        }
        m.tuneNote=error.isEmpty()?(action.startsWith("sync/")?"3 equipos sincronizados":"Canal local actualizado")+" · "+channel:error;
        m.tuneUntil=tick+80;
        refresh(m);
        if(error.isEmpty())m.sound("click",.36f,1.14f);
        m.warn(player,m.tuneNote);
    }
    // Se calcula en acciones explícitas o en el tick del bloque, nunca al
    // serializar un sector que aún está entrando en la lista de simulación.
    private static boolean refresh(Machine m){
        var view=new CompoundTag();
        snapshot(m,view);
        if(view.equals(m.lastTuning))return false;
        m.lastTuning=view;
        return true;
    }
    private static void snapshot(Machine m,CompoundTag t){
        if(!device(m))return;
        t.putInt("frequency",band(m));
        if(m.kind().equals(KIND[2]))return;
        long tick=m.getLevel().getGameTime();
        String issue=check(m);
        t.putBoolean("linked",issue.isEmpty());
        t.putString("tuneNote",m.tuneUntil>tick?m.tuneNote:issue.isEmpty()?"Red local sincronizada":issue);
        Machine pad=at(m.getLevel(),home(m),0);
        for(int i=0;i<3;i++){
            var part=m.kind().equals(KIND[i])?m:pad==null?null:at(m.getLevel(),pos(pad,i),i);
            if(part==null||!part.team.equals(m.team))continue;
            if(i==2){
                t.putBoolean("dishSky",part.getLevel().canSeeSky(part.getBlockPos().above(8)));
                t.putInt("dishFE",part.store.fe);
                t.putBoolean("dishActive",part.live);
                if(issue.isEmpty())t.putBoolean("dishPowered",powered(peer(m,1),part,network(m)));
            }
            t.putInt(KEY[i]+"Band",band(part));
            t.putLong(KEY[i],part.getBlockPos().asLong());
        }
    }
    private static CompoundTag network(Machine m){
        return Book.get(m.getLevel().getServer()).teams.getCompound(m.team);
    }
    private static boolean powered(Machine desk,Machine dish,CompoundTag net){
        return desk!=null&&dish!=null&&(long)dish.store.fe+Math.max(0,net.getInt("radioFE"))
                +Math.max(0,desk.store.fe-DESK_MIN)>=TRACK_FE;
    }
    static String status(Machine dish){
        String issue=check(dish);
        if(issue.isEmpty()&&!dish.getLevel().canSeeSky(dish.getBlockPos().above(8)))issue="Cielo tapado";
        if(issue.isEmpty()){
            var desk=peer(dish,1);
            issue=dish.live?"Seguimiento · 40 FE/t":powered(desk,dish,network(dish))?"En espera":"Sin FE · cable en el pie";
        }
        return "Canal "+band(dish)+" · "+dish.store.fe+" FE · "+issue;
    }
    // El escritorio marca un único ciclo pagado por red. La estación orbital
    // reutiliza esa lectura y sólo recurre a la reserva al descargar la base.
    private static boolean track(Machine desk,Machine dish,long time){
        var pad=peer(desk,0);
        if(pad==null||dish==null||!check(desk).isEmpty()
                ||!dish.getLevel().canSeeSky(dish.getBlockPos().above(8)))return false;
        var net=Book.data(desk);
        boolean relay=net.getInt("repetidor")>0&&net.getBoolean("radio");
        if(!relay&&pad.countdown<=0&&pad.flight<=0&&!net.hasUUID("flight_dragon_craft")&&!net.hasUUID("flight_luna_craft"))return false;
        if(paid(net,time))return net.getLong("radioPos")==desk.getBlockPos().asLong();
        if(!powered(desk,dish,net))return false;
        // La energía del cable del pie tiene prioridad. El excedente del
        // escritorio alimenta el respaldo para cuando la Tierra no se simula.
        int direct=Math.min(TRACK_FE,dish.store.fe);
        int backup=Math.max(0,net.getInt("radioFE"));
        int target=relay?RESERVE_CAPACITY:TRACK_FE-direct;
        int transfer=Math.min(Math.max(0,target-backup),Math.max(0,desk.store.fe-DESK_MIN));
        if(direct>0)dish.consume(direct);
        if(transfer>0)desk.consume(transfer);
        net.putInt("radioFE",backup+transfer-(TRACK_FE-direct));
        net.putLong("radioPos",desk.getBlockPos().asLong());
        net.putLong("radioTick",time);
        net.putLong("radioPaid",time);
        return true;
    }
    private static boolean paid(CompoundTag net,long time){
        return net.contains("radioPaid",Tag.TAG_LONG)&&net.getLong("radioPaid")==time;
    }
    static boolean radio(ServerLevel earth,String team,CompoundTag net,long time){
        if(paid(net,time))return true;
        if(net.getInt("radioFE")<TRACK_FE||!net.contains("radioPos",Tag.TAG_LONG))return false;
        var pos=BlockPos.of(net.getLong("radioPos"));
        if(earth.hasChunkAt(pos)&&(!(earth.getBlockEntity(pos) instanceof Machine desk)||!reserve(desk,team)))return false;
        Book.inc(net,"radioFE",-TRACK_FE);
        net.putLong("radioPaid",time);
        return true;
    }
    static void dishTick(Level l,BlockPos pos,BlockState state,Machine dish){
        // Si quitaron el escritorio o se descargó su sector, el motor no
        // puede quedar animado indefinidamente con la última lectura.
        if(dish.live&&l.getGameTime()-dish.state.getLong("lastTrack")>20){
            dish.live=false;dish.sync();
        }
    }
    static void tick(Machine m){
        if(!device(m)||m.team.isEmpty()||m.getLevel().dimension()!=Level.OVERWORLD)return;
        var l=m.getLevel();
        if(l.getGameTime()%60==0&&m.state.contains(KEY[0])&&l instanceof ServerLevel server){
            // El montaje puede durar media hora con el escritorio fuera de la vista.
            if(m.kind().equals(KIND[0])&&m.work>0&&!m.paused&&m.store.fe>0)restoreLinked(m,server,null);
            else for(var player:server.players())if(player.containerMenu instanceof Panel panel&&panel.machine==m){
                restore(m,player);break;
            }
        }
        if(m.kind().equals("escritorio")){
            boolean was=m.live;
            var dish=peer(m,2);
            m.live=track(m,dish,l.getGameTime());
            if(dish!=null&&dish.team.equals(m.team)&&home(dish).equals(home(m))){
                if(m.live)dish.state.putLong("lastTrack",l.getGameTime());
                if(dish.live!=m.live){dish.live=m.live;dish.sync();}
            }
            if(was!=m.live)m.sync();
        }
        if(refresh(m))m.sync();
    }
}
