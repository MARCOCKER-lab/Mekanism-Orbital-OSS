package ar.orbital;

import java.lang.ref.WeakReference;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Traslado de un control existente. El eje y las piezas de la plataforma quedan donde estaban. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class ControllerMove {
    private ControllerMove(){}
    // La referencia al bloque evita trasladar un reemplazo colocado en las mismas coordenadas.
    private record Pick(WeakReference<Machine> source,long until){}
    private static final Map<Player,Pick> selections=Collections.synchronizedMap(new WeakHashMap<>());
    private static final ThreadLocal<BlockEvent.BreakEvent> moving=new ThreadLocal<>();
    static boolean relocating(BlockEvent.BreakEvent event){return moving.get()==event;}

    @SubscribeEvent(priority=EventPriority.LOWEST)
    public static void use(PlayerInteractEvent.RightClickBlock e){
        Player player=e.getEntity();
        Level level=e.getLevel();
        if(e.getHand()!=InteractionHand.MAIN_HAND||level.dimension()!=Level.OVERWORLD
            ||!player.isShiftKeyDown()||!player.getMainHandItem().is(Orbital.item("paxel"))
            ||e.getUseBlock()==Event.Result.DENY||e.getUseItem()==Event.Result.DENY)return;
        BlockPos clicked=e.getPos();
        var pick=selections.remove(player);
        var selected=pick!=null&&pick.until()>=level.getGameTime()?pick.source().get():null;
        boolean controller=level.getBlockState(clicked).is(Orbital.block("controlador"));
        if(!controller&&selected==null)return;
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        e.setCanceled(true);
        if(!player.canReach(clicked,1.5)||player.isSpectator())return;
        if(controller&&level.getBlockEntity(clicked) instanceof Machine next&&selected!=next){
            if(player instanceof ServerPlayer sp){
                String why=sourceError(sp,next);
                if(!why.isEmpty()){next.warn(sp,why);return;}
                next.warn(sp,"Control seleccionado · Mayús + clic sobre el piso de destino · 60 s");
            }
            selections.put(player,new Pick(new WeakReference<>(next),level.getGameTime()+1200));
        }else if(player instanceof ServerPlayer sp&&selected!=null){
            String message=controller?"Traslado cancelado":e.getFace()!=Direction.UP?"Seleccioná el control y pulsá la cara superior del piso":
                move(sp,selected,clicked.above());
            if(message.isEmpty()&&level.getBlockEntity(clicked.above()) instanceof Machine moved)
                message="Control trasladado · eje en "+Frames.axis(moved).toShortString();
            sp.displayClientMessage(Component.literal("§bOrbital §8· §f"+message),true);
        }
    }

    private static String sourceError(ServerPlayer p,Machine m){
        var l=p.serverLevel();
        var from=m.getBlockPos();
        if(l.dimension()!=Level.OVERWORLD||m.getLevel()!=l||m.isRemoved()||!l.hasChunkAt(from)
            ||l.getBlockEntity(from)!=m||!m.kind().equals("controlador"))return "Control fuera de alcance o retirado";
        if(!p.mayBuild()||p.isSpectator()||!p.isAlive()||!p.getUUID().equals(m.owner)||!l.mayInteract(p,from)
            ||!l.getWorldBorder().isWithinBounds(from))return "Solo el propietario puede trasladar este control";
        if(!l.hasChunksAt(from.offset(-1,0,-1),from.offset(1,0,1)))return "Acercate al control para cargar su entorno";
        if(Frames.reactorSlot(l,from))return "El control del reactor se queda en su estructura";
        for(String key:new String[]{"freqDesk","freqDish"})
            if(m.state.contains(key)&&!l.hasChunkAt(BlockPos.of(m.state.getLong(key))))
                return "Acercate para cargar el escritorio y la parabólica";
        if(m.countdown!=0||m.flight!=0||m.service!=0||m.work!=0||m.progress!=0)
            return "Esperá a que termine el montaje, vuelo o revisión";
        for(var q:l.players())if(q.containerMenu instanceof Panel panel&&panel.machine==m)
            return "Hay un panel abierto en el control";
        var net=Book.get(p.server).teams.getCompound(m.team);
        if(m.state.getBoolean("compact")){
            if(!m.team.startsWith("demo_")||!net.getBoolean("demo")||!net.contains("home")
                ||net.getLong("home")!=from.asLong())return "Revisá la propiedad de la base de prueba";
        }else if(!Worlds.team(p).equals(m.team))return "Volvé al equipo del control";
        if(net.hasUUID("flight_dragon_craft")&&net.getLong("dragonHome")==from.asLong())
            return "Esperá a que termine el vuelo de Dragon";
        return "";
    }

    static String move(ServerPlayer p,Machine source,BlockPos dest){
        String why=sourceError(p,source);
        if(!why.isEmpty())return why;
        var l=p.serverLevel();
        var from=source.getBlockPos();
        var axis=Frames.axis(source);
        var floor=dest.below();
        if(!l.hasChunkAt(axis)||!l.hasChunksAt(dest.offset(-1,0,-1),dest.offset(1,0,1))||l.isOutsideBuildHeight(dest)||l.isOutsideBuildHeight(floor)
            ||!l.getWorldBorder().isWithinBounds(dest)||!l.mayInteract(p,dest)||!l.mayInteract(p,floor)
            ||!p.mayUseItemAt(dest,Direction.UP,p.getMainHandItem()))return "Destino protegido o fuera de la zona cargada";
        double distance=dest.atY(axis.getY()).distSqr(axis);
        if(distance<36||distance>1024||Math.abs(dest.getY()-axis.getY())>12)
            return "Elegí un piso a 6–32 bloques del eje y hasta 12 de desnivel";
        if(Frames.reactorSlot(l,dest))return "Ese espacio pertenece al reactor";
        if(!source.state.getBoolean("compact")&&!dest.equals(axis.south(7))){
            var offset=dest.subtract(axis);
            for(String group:new String[]{"base","portico","torre","linea"})
                if(Frames.shapes.get(group).containsKey(offset))return "Sitio reservado para la estructura de lanzamiento";
        }
        if(source.state.contains("freqPad"))for(int role=1;role<=2;role++){
            var peer=Frequencies.peer(source,role);
            if(peer!=null&&peer.team.equals(source.team)&&peer.state.contains("freqPad")
                &&peer.state.getLong("freqPad")==from.asLong()
                &&peer.getBlockPos().distSqr(dest)>Frequencies.RANGE*Frequencies.RANGE)
                return "Ubicá el control a "+Frequencies.RANGE+" bloques o menos de "+(role==1?"tu escritorio":"la parabólica");
        }
        var support=l.getBlockState(floor);
        if(!support.isFaceSturdy(l,floor,Direction.UP)||support.hasBlockEntity()||!support.getFluidState().isEmpty()
            ||from.equals(floor))return "Usá un apoyo firme, seco y sin máquinas";
        var block=source.getBlockState();
        if(!l.isEmptyBlock(dest)||l.getBlockEntity(dest)!=null||!l.getFluidState(dest).isEmpty()
            ||!l.isUnobstructed(block,dest,CollisionContext.empty()))
            return "Dejá un bloque de aire sobre el apoyo";
        if(moving.get()!=null||l.captureBlockSnapshots||l.restoringBlockSnapshots)return "Esperá un instante y volvé a seleccionar el control";

        var check=new BlockEvent.BreakEvent(l,from,block,p);
        moving.set(check);
        try{
            if(MinecraftForge.EVENT_BUS.post(check))return "Traslado denegado en el origen";
        }finally{moving.remove();}
        if(l.getBlockEntity(from)!=source||!l.isEmptyBlock(dest))return "Cambió el sitio seleccionado";

        // Se prueba el destino vacío antes de tocar el inventario original. Hasta el commit
        // no se notifican los vecinos ni se transmite al cliente una segunda nave.
        int quiet=Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS;
        var target=BlockSnapshot.create(l.dimension(),l,dest);
        if(!l.setBlock(dest,block,quiet))return "No se pudo instalar el control";
        Machine moved=null;
        BlockSnapshot origin=null;
        boolean committed=false;
        try{
            if(ForgeEventFactory.onBlockPlace(p,target,Direction.UP))return "Traslado denegado en el destino";
            if(!(l.getBlockEntity(dest) instanceof Machine next)||!next.kind().equals("controlador")
                ||!sourceError(p,source).isEmpty())return "Cambió el control durante el traslado";
            moved=next;
            origin=BlockSnapshot.create(l.dimension(),l,from);
            var data=source.saveWithoutMetadata().copy();
            empty(source);
            if(!l.setBlock(from,Blocks.AIR.defaultBlockState(),quiet))return "No se pudo retirar el control";
            moved.load(data);
            moved.state.putLong("padAxis",axis.asLong());
            committed=true;
        }finally{
            if(!committed){
                if(moved!=null)empty(moved);
                target.restore(true,false);
                if(origin!=null){origin.restore(true,false);if(l.getBlockEntity(from) instanceof Machine old)old.sync();}
            }
        }
        var net=Book.data(moved);
        for(String key:new String[]{"home","radioPos","dragonHome"}){
            if(net.contains(key)&&net.getLong(key)==from.asLong())net.putLong(key,dest.asLong());
        }
        Frequencies.moved(moved,from);
        l.markAndNotifyBlock(from,l.getChunkAt(from),block,Blocks.AIR.defaultBlockState(),Block.UPDATE_ALL,Block.UPDATE_LIMIT);
        moved.sync();
        l.markAndNotifyBlock(dest,l.getChunkAt(dest),target.getReplacedBlock(),block,Block.UPDATE_NEIGHBORS,Block.UPDATE_LIMIT);
        moved.sound("click",.45f,1);
        return "";
    }

    // Device.onRemove vacía el inventario al suelo incluso con UPDATE_SUPPRESS_DROPS.
    private static void empty(Machine m){
        for(int i=0;i<m.store.inventory.getSlots();i++)m.store.inventory.setStackInSlot(i,ItemStack.EMPTY);
    }
}
