package ar.orbital;

import java.util.*;
import mekanism.common.block.transmitter.BlockUniversalCable;
import mekanism.common.tile.transmitter.TileEntityUniversalCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * La línea local sigue existiendo al descargar la zona. Persistimos posiciones y
 * caras abiertas, nunca energía pendiente. Una sola búsqueda desde la colonia
 * resuelve bifurcaciones, cortes y anillos sin contar dos veces un captador.
 */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class LunarGrid {
    static final int OUTPUT=200;
    private static final int MAX_WIRES=4096, MAX_POSTS=8, RADIUS=6;
    private static final String DATA="lunarGrid";
    private static final Direction[] FACES=Direction.values();
    private static final Direction[] ARMS={Direction.NORTH,Direction.EAST,Direction.SOUTH,Direction.WEST};
    private static final int ALL=15, SOCKET=256;
    private final ServerLevel level;
    private final String team;
    private final BlockPos center;
    private final Map<Long,LevelChunk> chunks=new HashMap<>();
    private final Map<BlockPos,Integer> roots,wires,posts;
    private final Set<BlockPos> powered=new HashSet<>();
    private BlockPos fault;
    private LevelChunk departing;
    private final CompoundTag state;

    private LunarGrid(ServerLevel level,CompoundTag t,String team){
        this.level=level;this.team=team;center=Book.site(t).north(12);
        state=t.getCompound(DATA);
        roots=previous("roots",64);
        wires=previous("wires",MAX_WIRES);
        posts=previous("posts",MAX_POSTS);
        if(state.contains("cut"))fault=BlockPos.of(state.getLong("cut"));
    }

    private Map<BlockPos,Integer> previous(String name,int max){
        var map=new LinkedHashMap<BlockPos,Integer>();
        var keys=state.getLongArray(name);
        var masks=state.getIntArray(name+"Mask");
        for(int i=0;i<Math.min(Math.min(keys.length,masks.length),max);i++)
            map.put(BlockPos.of(keys[i]),masks[i]);
        return map;
    }

    private void remember(String name,Map<BlockPos,Integer> map){
        var keys=new long[map.size()];var masks=new int[keys.length];int i=0;
        for(var entry:map.entrySet()){
            keys[i]=entry.getKey().asLong();
            masks[i++]=entry.getValue();
        }
        state.putLongArray(name,keys);state.putIntArray(name+"Mask",masks);
    }

    // No pedir tickets, generar terreno ni reactivar una máquina descargada.
    private LevelChunk chunk(BlockPos p){
        int x=p.getX()>>4,z=p.getZ()>>4;
        if(departing!=null)return departing.getPos().x==x&&departing.getPos().z==z?departing:null;
        long key=ChunkPos.asLong(x,z);
        if(!chunks.containsKey(key))chunks.put(key,level.getChunkSource().getChunkNow(x,z));
        return chunks.get(key);
    }
    private boolean bank(Machine m){
        return !m.isRemoved()&&team.equals(m.team)&&m.kind().equals("banco_energia");
    }
    private static int bit(Direction d){return 1<<d.ordinal();}
    private static boolean enabled(Machine m,Direction side){
        return SideConfig.enabled(m,ForgeCapabilities.ENERGY,side);
    }
    private boolean near(BlockPos pos){return center.distSqr(pos)<=RADIUS*RADIUS;}

    // El mismo pasamuros admite un tendido de Orbital. Solo identifica el
    // origen del grafo. Los FE que envía Mekanism ya se acreditan en LunarFeed.
    private int inlet(Machine port,CompoundTag t,int previous){
        var desk=Habitat.control(t);
        if(departing!=null||chunk(desk)==null)return previous;
        if(t.getBoolean("frontControl")){
            if(chunk(desk.north())==null||chunk(desk.north().east())==null
                    ||chunk(LunarFeed.corner(desk))==null)return previous;
        }else if(chunk(desk.west())==null)return previous;
        var path=LunarFeed.path(port);
        if(path==null)return -1;
        var core=path.core(port);
        if(core==null||!enabled(core,path.rear()))return 0;
        int mask=0;
        for(var face:FACES)if(path.face(face)&&enabled(port,face))mask|=bit(face);
        return mask;
    }

    /** Los bancos locales reciben además el suministro industrial de Mekanism.
     * La energía importada se descuenta del depósito físico y no se proyecta
     * como generación solar futura en el pronóstico. */
    private void intake(CompoundTag t){
        var previous=new HashMap<>(roots);
        roots.keySet().removeIf(p->!near(p)||chunk(p)!=null);
        for(int cx=(center.getX()-RADIUS)>>4;cx<=(center.getX()+RADIUS)>>4;cx++)
            for(int cz=(center.getZ()-RADIUS)>>4;cz<=(center.getZ()+RADIUS)>>4;cz++){
                var part=chunk(new BlockPos(cx<<4,0,cz<<4));
                if(part==null)continue;
                for(var be:part.getBlockEntities().values()){
                    if(!(be instanceof Machine m)||!near(m.getBlockPos()))continue;
                    if(m.kind().equals("puerto_fe")&&m.team.equals(team)&&!m.isRemoved()){
                        int faceMask=inlet(m,t,previous.getOrDefault(m.getBlockPos(),-1));
                        if(faceMask>=0)roots.put(m.getBlockPos(),faceMask);
                        continue;
                    }
                    if(!bank(m))continue;
                    int mask=0;
                    for(var d:FACES)if(enabled(m,d))mask|=bit(d);
                    if(roots.size()<64)roots.put(m.getBlockPos(),mask);
                    if(departing!=null)continue;
                    int amount=Math.min(m.store.fe,LunarNight.capacity(t)-t.getInt("baseFE"));
                    if(amount>0&&m.consume(amount))Book.inc(t,"baseFE",amount);
                }
            }
    }

    private int cable(BlockPos p){
        var part=chunk(p);
        if(part==null)return wires.getOrDefault(p,-1);
        if(!(part.getBlockEntities().get(p) instanceof TileEntityUniversalCable tile)||tile.isRemoved())return -1;
        int mask=0;
        for(var side:FACES)if(tile.getTransmitter().canConnect(side))mask|=bit(side);
        return mask;
    }

    /** Cuatro alas a la altura del banco, una por cara lateral, toma inferior.
     * Los brazos pueden cruzar el borde del chunk. Cada uno recuerda por
     * separado presencia y cielo para no taparlo o destaparlo al alejarse. */
    private void inspect(BlockPos p){
        if(near(p)||posts.size()>=MAX_POSTS&&!posts.containsKey(p))return;
        int mask=posts.getOrDefault(p,0);
        var part=chunk(p);
        if(part!=null){
            if(!(part.getBlockEntities().get(p) instanceof Machine m)||!bank(m)){
                posts.remove(p);return;
            }
            mask=enabled(m,Direction.DOWN)?mask|SOCKET:mask&~SOCKET;
        }else if(!posts.containsKey(p))return;
        for(int i=0;i<ARMS.length;i++){
            var wing=p.relative(ARMS[i]);
            var c=chunk(wing);
            if(c==null)continue;
            mask&=~(17<<i);
            if(c.getBlockState(wing).is(Orbital.block("ala_solar"))){
                mask|=1<<i;
                if(c.getHeight(Heightmap.Types.WORLD_SURFACE,wing.getX()&15,wing.getZ()&15)<=wing.getY())
                    mask|=16<<i;
            }
        }
        if((mask&ALL)!=0)posts.put(p,mask);else posts.remove(p);
    }

    private void refreshKnown(){
        // Conservar tramos aislados para restaurarlos aun si al reparar un
        // corte ya no están cargados el origen o el otro extremo.
        for(var iter=wires.entrySet().iterator();iter.hasNext();){
            var entry=iter.next();var p=entry.getKey();
            if(chunk(p)==null)continue;
            int current=cable(p);
            if(current<0){iter.remove();fault=p;}
            else{
                if((entry.getValue()&~current)!=0)fault=p;
                entry.setValue(current);
            }
        }
        for(var p:new ArrayList<>(posts.keySet()))inspect(p);
    }

    private void discover(){
        refreshKnown();
        var queue=new ArrayDeque<BlockPos>();
        for(var p:roots.keySet())queue.add(p);
        for(var p:wires.keySet())if(chunk(p)!=null)queue.add(p);
        for(long key:state.getLongArray("placed")){
            var p=BlockPos.of(key);int mask=cable(p);
            if(mask>=0&&!wires.containsKey(p)&&wires.size()<MAX_WIRES){
                wires.put(p,mask);queue.add(p);
            }
        }
        state.remove("placed");
        while(!queue.isEmpty()){
            var from=queue.remove();
            if(wires.containsKey(from))inspect(from.above());
            if(wires.size()>=MAX_WIRES)continue;
            for(var d:FACES){
                var p=from.relative(d);
                if(wires.containsKey(p))continue;
                int mask=cable(p);
                if(mask<0)continue;
                wires.put(p,mask);queue.add(p);
                if(wires.size()>=MAX_WIRES)break;
            }
        }
    }

    private void trace(){
        var queue=new ArrayDeque<>(roots.keySet());
        while(!queue.isEmpty()){
            var from=queue.remove();
            int outputs=roots.getOrDefault(from,wires.getOrDefault(from,0));
            for(var d:FACES){
                if((outputs&bit(d))==0)continue;
                var p=from.relative(d);
                if((wires.getOrDefault(p,0)&bit(d.getOpposite()))!=0&&powered.add(p))queue.add(p);
            }
        }
    }

    private String issue(BlockPos p,int mask){
        if((mask&ALL)!=ALL)return "Faltan alas · "+p.toShortString();
        if((mask&SOCKET)==0)return "Puerto inferior cerrado · "+p.toShortString();
        if(roots.isEmpty())return "Falta banco a 6 m de M-01";
        if(!powered.contains(p.below())||(wires.getOrDefault(p.below(),0)&bit(Direction.UP))==0)
            return "Corte · "+(fault!=null?fault:p.below()).toShortString();
        for(int i=0;i<ARMS.length;i++)
            if((mask&(16<<i))==0)return "Techo · "+p.relative(ARMS[i]).toShortString();
        if(Moon.polar(p.getZ())&&p.getY()<64)return "Sombra polar · "+p.toShortString();
        return "";
    }

    // El estado se comparte entre jugadores que pueden usar idiomas distintos.
    static String faultText(String fault,boolean english){
        if(!english)return fault;
        return fault.replace("Faltan alas","Missing wings")
            .replace("Puerto inferior cerrado","Bottom port closed")
            .replace("Falta banco a 6 m de M-01","Place a bank within 6 m of M-01")
            .replace("Corte ·","Line break ·")
            .replace("Techo ·","Obstruction ·")
            .replace("Sombra polar","Polar shadow")
            .replace("Tope de "+MAX_WIRES+" cables","Cable limit reached ("+MAX_WIRES+")");
    }

    private void pulse(BlockPos p,boolean rising,long time){
        if(chunk(p)==null||level.players().isEmpty()||!rising&&time%40!=0)return;
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,p.getX()+.5,p.getY()+1.05,p.getZ()+.5,
                            rising?12:2,.20,.04,.20,.025);
        if(rising){
            level.playSound(null,p,Orbital.sounds.get("signal").get(),SoundSource.BLOCKS,.45f,1.07f);
            for(var side:ARMS){
                var arm=p.relative(side);
                level.sendParticles(ParticleTypes.END_ROD,arm.getX()+.5,arm.getY()+.68,arm.getZ()+.5,
                                    4,.23,.02,.23,.016);
            }
        }
    }

    private void persist(){
        if(fault!=null)state.putLong("cut",fault.asLong());else state.remove("cut");
        remember("roots",roots);remember("wires",wires);remember("posts",posts);
    }

    private int update(CompoundTag t,long time){
        intake(t);
        discover();
        trace();
        var open=new ArrayList<BlockPos>();
        String first="";
        for(var entry:posts.entrySet()){
            var p=entry.getKey();
            var problem=issue(p,entry.getValue());
            if(!problem.isEmpty()){
                if(first.isEmpty())first=problem;
                continue;
            }
            open.add(p);
        }
        if(open.size()==posts.size())fault=null;
        if(first.isEmpty()&&wires.size()>=MAX_WIRES)first="Tope de "+MAX_WIRES+" cables";
        persist();
        if(!roots.isEmpty()||!wires.isEmpty()||!posts.isEmpty())state.putLongArray("watched",new ArrayList<>(chunks.keySet()));
        else state.remove("watched");
        state.putLong("center",center.asLong());
        state.remove("dirty");
        state.putLongArray("open",open.stream().mapToLong(BlockPos::asLong).toArray());
        t.put(DATA,state);
        t.putInt("gridTotal",posts.size());
        t.putInt("gridOnline",open.size());
        t.putString("gridFault",first);
        return solar(t,time,open,this);
    }

    private static int solar(CompoundTag t,long time,List<BlockPos> open,LunarGrid visible){
        var state=t.getCompound(DATA);
        var lit=new ArrayList<Long>();
        String where="";int soon=-1;
        for(var p:open){
            if(Moon.sun(time,p.getX(),p.getZ(),p.getY())){
                lit.add(p.asLong());
                if(visible!=null)visible.pulse(p,!contains(state.getLongArray("lit"),p),time);
            }else{
                int eta=Moon.dawn(time,p,BoosterConfig.nightTicks());
                if(eta>=0&&(soon<0||eta<soon)){soon=eta;where=p.toShortString();}
            }
        }
        state.putLongArray("lit",lit);
        t.putInt("gridFeed",lit.size()*OUTPUT);
        t.putInt("gridNext",soon);t.putString("gridNextPos",where);
        return lit.size()*OUTPUT;
    }

    private static boolean offline(ServerLevel level,CompoundTag t){
        var state=t.getCompound(DATA);
        if(!state.contains("watched")||state.contains("dirty")||state.contains("placed")
                ||state.getLong("center")!=Book.site(t).north(12).asLong())return false;
        for(long pos:state.getLongArray("watched"))
            if(level.getChunkSource().getChunkNow(ChunkPos.getX(pos),ChunkPos.getZ(pos))!=null)return false;
        return true;
    }

    static int tick(ServerLevel level,CompoundTag t,String team,long time){
        if(level==null||!t.getBoolean("camp")||team.isEmpty())return 0;
        // Tras viajar a otra dimensión solo cambia el Sol. El coste depende
        // de los pocos sectores y captadores, no de los miles de cables.
        if(offline(level,t))return solar(t,time,online(t),null);
        return new LunarGrid(level,t,team).update(t,time);
    }

    static List<BlockPos> online(CompoundTag t){
        return Arrays.stream(t.getCompound(DATA).getLongArray("open")).limit(MAX_POSTS).mapToObj(BlockPos::of).toList();
    }

    static int feed(CompoundTag t,long time){
        int count=0;
        for(long key:t.getCompound(DATA).getLongArray("open")){
            var p=BlockPos.of(key);
            if(Moon.sun(time,p.getX(),p.getZ(),p.getY()))count++;
        }
        return Math.min(MAX_POSTS,count)*OUTPUT;
    }

    private static boolean contains(long[] keys,BlockPos p){
        return contains(keys,p.asLong());
    }
    private static boolean contains(long[] keys,long value){
        for(long key:keys)if(key==value)return true;
        return false;
    }

    // Una rotura y un viaje dimensional pueden ocurrir en el mismo segundo.
    // Forge emite Unload antes de retirar los bloques con entidad. Releer solo
    // ese sector evita guardar la conexión anterior hasta la próxima visita.
    @SubscribeEvent
    public static void beforeUnload(ChunkEvent.Unload event){
        if(!(event.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON
                ||!(event.getChunk() instanceof LevelChunk part)||!level.getServer().isSameThread()
                ||!level.getServer().isRunning())return;
        var book=Book.get(level.getServer());
        for(var team:book.teams.getAllKeys()){
            var t=book.teams.getCompound(team);
            if(!t.getBoolean("camp")||!t.contains(DATA)
                    ||!contains(t.getCompound(DATA).getLongArray("watched"),part.getPos().toLong()))continue;
            var grid=new LunarGrid(level,t,team);
            grid.departing=part;
            grid.intake(t);
            grid.refreshKnown();
            grid.persist();
            grid.state.putBoolean("dirty",true);
            book.setDirty();
        }
    }

    // Permite comenzar el tendido en el cráter y volver hacia la base. La
    // colocación solo señala dónde buscar. Se valida el bloque real después.
    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void onPlace(BlockEvent.EntityPlaceEvent event){
        if(!(event.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON
                ||!(event.getPlacedBlock().getBlock() instanceof BlockUniversalCable)
                ||!(event.getEntity() instanceof ServerPlayer player))return;
        var book=Book.get(player.server);
        var t=book.teams.getCompound(Worlds.team(player));
        if(!t.getBoolean("camp"))return;
        var state=t.getCompound(DATA);
        var placed=state.getLongArray("placed");
        if(placed.length>=256||contains(placed,event.getPos()))return;
        var next=Arrays.copyOf(placed,placed.length+1);
        next[placed.length]=event.getPos().asLong();
        state.putLongArray("placed",next);
        t.put(DATA,state);book.setDirty();
    }

    // La inspección de un ala no intercepta ni configurar ni tender más cable.
    @SubscribeEvent
    public static void inspectWing(PlayerInteractEvent.RightClickBlock event){
        if(!(event.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON
                ||event.getHand()!=InteractionHand.MAIN_HAND||!event.getItemStack().isEmpty()
                ||!(event.getEntity() instanceof ServerPlayer p)
                ||!level.getBlockState(event.getPos()).is(Orbital.block("ala_solar")))return;
        String team=Worlds.team(p);
        var t=Book.get(p.server).teams.getCompound(team);
        if(!t.getBoolean("camp"))return;
        var grid=new LunarGrid(level,t,team);
        for(var d:ARMS){
            var post=event.getPos().relative(d);
            var part=grid.chunk(post);
            if(part==null||!(part.getBlockEntities().get(post) instanceof Machine m)||!grid.bank(m))continue;
            grid.inspect(post);grid.trace();
            boolean en=p.getLanguage().startsWith("en");
            String message=grid.near(post)?(en?"Move the array beyond 6 m from M-01":"Alejá el captador más de 6 m de M-01"):
                faultText(grid.issue(post,grid.posts.getOrDefault(post,0)),en);
            if(message.isEmpty()){
                int eta=Moon.dawn(level.getGameTime(),post,BoosterConfig.nightTicks());
                message=Moon.sun(level.getGameTime(),post.getX(),post.getZ(),post.getY())?
                    OUTPUT+(en?" FE/t · online":" FE/t · conectado"):(en?"Light in ":"Luz en ")+eta/60+" min "+eta%60+" s";
            }
            p.displayClientMessage(Component.literal("§bM-01 §8· §f"+message),true);
            event.setCancellationResult(InteractionResult.SUCCESS);event.setCanceled(true);
            break;
        }
    }
}

