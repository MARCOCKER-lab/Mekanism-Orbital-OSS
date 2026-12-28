package ar.orbital;

import mekanism.common.tile.TileEntityBoundingBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.ToolActions;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Equipos de enlace y módulo de descenso que queda junto al RV-01. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class LunarRelay {
    private LunarRelay(){}
    private static final int RANGE=32, CAPACITY=100000;
    private static final String FIXED="Equipo de misión · usá el panel para operarlo";
    private static final String TOOL="Usá un pico o un paxel para desmontar esta pieza";

    private static boolean loaded(Level level,BlockPos pos){
        return level.getChunkSource().hasChunk(pos.getX()>>4,pos.getZ()>>4);
    }

    static String restriction(Level level,BlockPos pos,BlockState state,Player player){
        if(player.isCreative()||level.dimension()!=Orbital.MOON&&level.dimension()!=Orbital.ORBIT)return "";
        // Las partes externas de la parábola son bloques auxiliares de Mekanism.
        if(state.hasBlockEntity()&&level.getBlockEntity(pos) instanceof TileEntityBoundingBlock part
                &&part.getMainTile() instanceof Machine core)state=core.getBlockState();
        var block=state.getBlock();
        if(block instanceof Orbital.Device device){
            if(Orbital.internal(device.type))return FIXED;
            if(!device.type.equals("parabola")&&!device.type.equals("puesto_radio")&&!device.type.equals("puerto_fe"))return "";
        }else if(block instanceof Orbital.Fitting part){
            switch(part.key){
                case "orb_baliza_lunar","orb_toma_rover" -> {return FIXED;}
                case "antena","orb_cupula_lunar","ala_solar","orb_soporte_solar","orb_pilar_solar",
                     "orb_nucleo_solar","orb_panel_orbital","orb_ala_azul","orb_ala_oro",
                     "orb_giro_iss","orb_larguero","orb_truss_iss","orb_radiador_iss" -> {}
                default -> {return "";}
            }
        }else return "";
        var tool=player.getMainHandItem();
        return tool.is(ItemTags.PICKAXES)||tool.is(Orbital.item("paxel"))
            ||tool.canPerformAction(ToolActions.PICKAXE_DIG)?"":TOOL;
    }

    // Frenar la animación en el cliente. El servidor también valida las roturas
    // solicitadas por otras herramientas que no pasan por el clic izquierdo.
    @SubscribeEvent public static void hit(PlayerInteractEvent.LeftClickBlock e){
        var level=e.getLevel();
        if(level.dimension()!=Orbital.MOON&&level.dimension()!=Orbital.ORBIT)return;
        if(e.getAction()==PlayerInteractEvent.LeftClickBlock.Action.ABORT||!loaded(level,e.getPos()))return;
        var reason=restriction(level,e.getPos(),level.getBlockState(e.getPos()),e.getEntity());
        if(reason.isEmpty())return;
        e.setCanceled(true);
        if(level.isClientSide&&e.getAction()==PlayerInteractEvent.LeftClickBlock.Action.START)
            e.getEntity().displayClientMessage(Component.literal("§e"+reason),true);
    }

    @SubscribeEvent public static void protect(BlockEvent.BreakEvent e){
        if(e.getLevel() instanceof ServerLevel level&&!restriction(level,e.getPos(),e.getState(),e.getPlayer()).isEmpty())
            e.setCanceled(true);
    }

    private static Craft rover(ServerLevel moon,Machine m,CompoundTag t){
        if(!t.hasUUID("rv")||!(moon.getEntity(t.getUUID("rv")) instanceof Craft c))return null;
        return c.isAlive()&&c.type().equals("rv01")&&c.team.equals(m.team)?c:null;
    }

    // La consulta periódica del panel no fuerza la carga de la última posición.
    static String[] summary(ServerLevel moon,Machine m,CompoundTag t){
        var c=rover(moon,m,t);
        var point=c!=null?c.blockPosition():t.contains("rvPos",Tag.TAG_LONG)?BlockPos.of(t.getLong("rvPos")):null;
        String battery=c!=null?"RV-01 · "+c.battery()+" FE":t.hasUUID("rv")?"RV-01 sin respuesta":"Sin RV-01 asignado";
        String where=point==null?"Sin posición":(c==null?"Última · ":"Pos. · ")+point.toShortString();
        return new String[]{battery,where,(t.getBoolean("signal")?"Enlace":"Sin enlace")+" · Muestras "+t.getInt("samples")+"/3"};
    }

    static String charge(ServerLevel moon,Machine m,CompoundTag t){
        var c=rover(moon,m,t);
        if(c==null)return "RV-01 sin respuesta · revisá la última posición";
        if(Vec3.atBottomCenterOf(m.getBlockPos()).distanceToSqr(c.position())>RANGE*RANGE)
            return "RV-01 fuera del radio de "+RANGE+" m";
        if(c.battery()>=CAPACITY)return "RV-01 · batería completa";
        int amount=Math.min(m.store.fe,CAPACITY-c.battery());
        if(amount<=0||!m.consume(amount))return "Conectá energía a la baliza";
        c.energy(c.battery()+amount);
        m.display=summary(moon,m,t);
        m.sync();
        m.sound("radio",.35f,1.1f);
        return "RV-01 · +"+amount+" FE · "+c.battery()+" / "+CAPACITY+" FE";
    }

    @SubscribeEvent(priority=EventPriority.LOW) public static void use(PlayerInteractEvent.RightClickBlock e){
        var p=e.getEntity();var level=e.getLevel();var pos=e.getPos();
        if(level.dimension()!=Orbital.MOON||e.getHand()!=InteractionHand.MAIN_HAND||!p.isShiftKeyDown()
            ||!p.getMainHandItem().isEmpty()||p.isSpectator()||!p.isAlive()||e.getUseBlock()==Event.Result.DENY
            ||!loaded(level,pos)||!level.getBlockState(pos).is(Orbital.block("baliza_rv")))return;
        e.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        e.setCanceled(true);
        if(!(p instanceof ServerPlayer sp)||!sp.canReach(pos,0)||!level.mayInteract(sp,pos)
            ||!level.getWorldBorder().isWithinBounds(pos)||!(level.getBlockEntity(pos) instanceof Machine m))return;
        if(!m.allowed(sp)||!m.team.equals(Worlds.team(sp))){
            m.warn(sp,"Usá la baliza de tu equipo");return;
        }
        m.warn(sp,charge(sp.serverLevel(),m,Book.get(sp.server).teams.getCompound(m.team)));
    }
}
