package ar.orbital;

import java.util.Optional;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.SleepingTimeCheckEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Descanso local en las dos piezas de una litera presurizada. */
@Mod.EventBusSubscriber(modid=Orbital.MOD)
public final class Bunk extends Orbital.Fitting {
    Bunk(String key){
        super(key);
        registerDefaultState(defaultBlockState().setValue(BedBlock.FACING,Direction.NORTH).setValue(BedBlock.OCCUPIED,false));
    }
    static boolean part(String key){return "litera".equals(key)||"orb_pie_litera".equals(key);}
    // Igual que en la cama vanilla, FACING va de los pies a la almohada.
    static BlockPos head(BlockState state,BlockPos pos){
        return state.is(Orbital.block("litera"))?pos:pos.relative(state.getValue(BedBlock.FACING));
    }
    static BlockPos other(BlockState state,BlockPos pos){
        var facing=state.getValue(BedBlock.FACING);
        return pos.relative(state.is(Orbital.block("litera"))?facing.getOpposite():facing);
    }

    // Las dos mitades representan un solo objeto, incluso al copiar el pie en creativo.
    @Override public ItemStack getCloneItemStack(BlockGetter level,BlockPos pos,BlockState state){
        return new ItemStack(Orbital.item("litera"));
    }
    @Override public PushReaction getPistonPushReaction(BlockState state){return PushReaction.BLOCK;}
    @Override public BlockState getStateForPlacement(BlockPlaceContext ctx){
        var state=super.getStateForPlacement(ctx);
        if(state==null)return null;
        // BlockItem comprueba la colisión de la cabecera. El pie tampoco puede
        // materializarse encima de un tripulante que esté en el pasillo.
        var foot=other(state,ctx.getClickedPos());
        var bottom=Orbital.block("orb_pie_litera").defaultBlockState().setValue(BedBlock.FACING,state.getValue(BedBlock.FACING));
        return ctx.getLevel().isUnobstructed(bottom,foot,CollisionContext.empty())?state:null;
    }

    // LivingEntity.stopSleeping lee la propiedad FACING directamente al buscar dónde levantarse.
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> states){
        states.add(BedBlock.FACING,BedBlock.OCCUPIED);
    }
    @Override public boolean isBed(BlockState state,BlockGetter level,BlockPos pos,Entity user){return true;}
    @Override public Direction getBedDirection(BlockState state,LevelReader level,BlockPos pos){return state.getValue(BedBlock.FACING);}
    @Override public Optional<Vec3> getRespawnPosition(BlockState state,EntityType<?> type,LevelReader level,
                                                        BlockPos pos,float angle,LivingEntity entity){
        return Optional.empty();
    }
    @Override public void setBedOccupied(BlockState state,Level level,BlockPos pos,LivingEntity user,boolean occupied){
        if(level.isClientSide)return;
        var head=head(state,pos);
        for(var q:new BlockPos[]{pos,other(state,pos)}){
            if(!level.hasChunkAt(q))continue;
            var current=level.getBlockState(q);
            if(current.getBlock() instanceof Bunk&&current.getValue(BedBlock.FACING)==state.getValue(BedBlock.FACING)
                &&head(current,q).equals(head)&&current.getValue(BedBlock.OCCUPIED)!=occupied)
                level.setBlock(q,current.setValue(BedBlock.OCCUPIED,occupied),Block.UPDATE_CLIENTS);
        }
    }

    private static BlockPos pairedFoot(ServerLevel level,BlockPos head){
        if(!level.hasChunkAt(head))return null;
        var top=level.getBlockState(head);
        if(!top.is(Orbital.block("litera")))return null;
        var foot=other(top,head);
        if(!level.hasChunkAt(foot))return null;
        var bottom=level.getBlockState(foot);
        return bottom.is(Orbital.block("orb_pie_litera"))&&bottom.getValue(BedBlock.FACING)==top.getValue(BedBlock.FACING)?foot:null;
    }
    private static boolean clear(ServerLevel level,BlockPos pos){
        var state=level.getBlockState(pos);
        return state.getFluidState().isEmpty()&&state.getCollisionShape(level,pos).isEmpty();
    }

    /** Devuelve el diagnóstico del bloqueo, o null si ya se puede recargar la pechera. */
    static String rest(ServerPlayer p,BlockPos head){
        var level=p.serverLevel();
        var foot=pairedFoot(level,head);
        if(foot==null)return "Litera incompleta · revisá las dos mitades.";
        if(!level.mayInteract(p,head)||!level.mayInteract(p,foot))return "Litera fuera de tu zona de acceso.";
        // Una desconexión brusca puede dejar occupied en el chunk. La autoridad es el durmiente real.
        var area=new AABB(head).minmax(new AABB(foot)).inflate(.5);
        if(!level.getEntitiesOfClass(LivingEntity.class,area,e->e.isSleeping()&&
            e.getSleepingPos().filter(q->q.equals(head)||q.equals(foot)).isPresent()).isEmpty())
            return "La litera está ocupada.";
        if(!CabinInteraction.breathable(p,head,foot,true))return "Litera sin soporte vital · revisá presión, O₂, filtros y energía.";
        if(p.isShiftKeyDown())return null;
        if(p.getSleepTimer()>0)return "Esperá a terminar de levantarte.";
        if(p.isOnFire()||p.isFallFlying()||p.isInWater()||p.isInLava())return "Ponete a salvo antes de descansar.";
        var facing=level.getBlockState(head).getValue(BedBlock.FACING);
        if(!clear(level,head.above())||!clear(level,foot.above())||
            BedBlock.findStandUpPosition(p.getType(),level,head,facing,p.getYRot()).isEmpty())
            return "Despejá la litera y dejá un lugar para levantarte.";
        var denied=ForgeEventFactory.onPlayerSleepInBed(p,Optional.of(head));
        if(denied!=null)return denied.getMessage()==null?"Descanso bloqueado.":denied.getMessage().getString();
        Microgravity.release(p);
        p.fallDistance=0;
        // startSleeping sincroniza la pose, la cámara y el botón para levantarse sin fijar respawn.
        p.startSleeping(head.immutable());
        p.awardStat(Stats.SLEEP_IN_BED);
        CriteriaTriggers.SLEPT_IN_BED.trigger(p);
        return null;
    }

    @SubscribeEvent
    public static void restTime(SleepingTimeCheckEvent event){
        if(!(event.getEntity() instanceof ServerPlayer p)||!p.isSleeping())return;
        var level=p.serverLevel();
        if(level.dimension()!=Orbital.ORBIT&&level.dimension()!=Orbital.MOON)return;
        var head=event.getSleepingLocation().orElse(null);
        if(head==null||!(level.getBlockState(head).getBlock() instanceof Bunk))return;
        int ticks=p.getSleepTimer();
        var foot=pairedFoot(level,head);
        boolean safe=foot!=null&&!p.isOnFire()&&!p.isSpectator()
            &&clear(level,head.above())&&clear(level,foot.above())
            &&CabinInteraction.breathable(p,head,foot,ticks%5==0);
        if(!safe)p.displayClientMessage(Component.literal("§eLitera · descanso interrumpido. Revisá el módulo."),true);
        // Player.tick consulta este evento al incrementar sleepCounter. Despertar al llegar a
        // 100 impide que el siguiente ServerLevel.tick contabilice sueño profundo y salte el día.
        event.setResult(safe&&ticks<100?Event.Result.ALLOW:Event.Result.DENY);
    }
}
