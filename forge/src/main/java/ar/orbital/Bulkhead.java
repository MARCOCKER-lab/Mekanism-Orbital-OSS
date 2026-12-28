package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

// Vano de 3 × 3 con dos jambas. Las hojas se guardan dentro de la pared.
// La fase viaja con el estado de cada bloque y solo el centro inferior recibe ticks.
final class Bulkhead extends Block {
    private static final DirectionProperty FACING=BlockStateProperties.HORIZONTAL_FACING;
    private static final IntegerProperty COLUMN=IntegerProperty.create("column",0,4);
    private static final IntegerProperty ROW=IntegerProperty.create("row",0,2);
    private static final IntegerProperty PHASE=IntegerProperty.create("phase",0,11);
    private static final int SHUT=6, PERIOD=12, STEP=3;
    // Arranque y frenado de la hoja. El modelo y su colisión comparten estas cotas.
    private static final int[] TRAVEL={0,2,7,12,17,22,24};

    Bulkhead(Properties properties){
        super(properties.noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
            .isSuffocating((s,l,p)->false));
        registerDefaultState(stateDefinition.any().setValue(FACING,Direction.NORTH)
            .setValue(COLUMN,0).setValue(ROW,1).setValue(PHASE,0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
        builder.add(FACING,COLUMN,ROW,PHASE);
    }

    static void install(ServerLevel level,BlockPos base,Direction outward,String team){
        // Los módulos contiguos comparten puerta. Ampliar la estación conserva su estado.
        if(present(level,base,outward))return;
        // No migrar puertas ya guardadas. Solo los vanos recién construidos
        // se entregan cerrados, salvo que haya alguien en el paso.
        var initial=Orbital.block("compuerta_iss").defaultBlockState().setValue(FACING,outward)
            .setValue(PHASE,occupied(level,base,outward)?0:SHUT);
        var across=outward.getClockWise();
        for(int x=-2;x<=2;x++)for(int y=0;y<3;y++)
            level.setBlock(base.relative(across,x).above(y),initial.setValue(COLUMN,x+2).setValue(ROW,y),UPDATE_ALL);
    }

    private static BlockPos center(BlockState s,BlockPos p){
        return p.below(s.getValue(ROW)).relative(s.getValue(FACING).getClockWise(),2-s.getValue(COLUMN));
    }

    // Una pieza recuperada con el pico adopta la fila, columna y fase de la
    // abertura existente. Nunca sustituye las demás hojas ni suelta piezas extra.
    @Override public BlockState getStateForPlacement(BlockPlaceContext context){
        var level=context.getLevel();
        var pos=context.getClickedPos();
        for(var d:Direction.values()){
            var neighbor=pos.relative(d);
            var s=level.getBlockState(neighbor);
            if(!s.is(this))continue;
            var facing=s.getValue(FACING);
            if(d.getAxis()==facing.getAxis())continue;
            int row=s.getValue(ROW)-d.getStepY();
            int col=s.getValue(COLUMN)+(d==facing.getClockWise()?-1:d==facing.getCounterClockWise()?1:0);
            if(row<0||row>2||col<0||col>4)continue;
            return s.setValue(COLUMN,col).setValue(ROW,row);
        }
        // Permite reconstruir un marco desmontado por completo desde la primera pieza.
        if(level instanceof ServerLevel server&&level.dimension()==Orbital.ORBIT){
            var teams=Book.get(server.getServer()).teams;
            for(String key:teams.getAllKeys()){
                var t=teams.getCompound(key);
                if(!OrbitalStation.modern(t))continue;
                for(int i=1;i<t.getInt("rooms");i++){
                    var facing=OrbitalStation.direction(t,i);
                    var side=facing.getClockWise();
                    var base=OrbitalStation.gate(t,i);
                    var gap=pos.subtract(base);
                    int offset=gap.getX()*side.getStepX()+gap.getZ()*side.getStepZ();
                    if(gap.getY()<0||gap.getY()>2||Math.abs(offset)>2||
                        gap.getX()*facing.getStepX()+gap.getZ()*facing.getStepZ()!=0)continue;
                    // Puede quedar una pieza de la puerta al otro lado de un
                    // boquete. Preservar su fase también al reparar en diagonal.
                    for(int x=-2;x<=2;x++)for(int y=0;y<3;y++){
                        var q=base.relative(side,x).above(y);
                        if(!level.hasChunkAt(q))continue;
                        var part=level.getBlockState(q);
                        if(part.is(this)&&part.getValue(FACING)==facing&&center(part,q).equals(base))
                            return part.setValue(COLUMN,offset+2).setValue(ROW,gap.getY());
                    }
                    return defaultBlockState().setValue(FACING,facing).setValue(COLUMN,offset+2).setValue(ROW,gap.getY());
                }
            }
        }
        return level.isClientSide?defaultBlockState():null;
    }
    @Override public void onPlace(BlockState s,Level level,BlockPos pos,BlockState old,boolean moved){
        super.onPlace(s,level,pos,old,moved);
        int p=s.getValue(PHASE);
        if(!level.isClientSide&&!old.is(this)&&p!=0&&p!=SHUT)
            level.scheduleTick(center(s,pos),this,STEP);
    }

    // Se puede consultar desde cualquiera de los dos módulos. Si falta una pieza
    // o hay una hoja desfasada, la conexión pierde la garantía de estanqueidad.
    private static int phase(Level level,BlockPos base,Direction outward){
        if(!level.hasChunkAt(base))return -1;
        var root=level.getBlockState(base);
        if(!(root.getBlock() instanceof Bulkhead)||root.getValue(FACING).getAxis()!=outward.getAxis())return -1;
        var facing=root.getValue(FACING);
        int step=root.getValue(PHASE);
        for(int x=-2;x<=2;x++){
            var col=base.relative(facing.getClockWise(),x);
            if(!level.hasChunkAt(col))return -1;
            for(int y=0;y<3;y++){
                var s=level.getBlockState(col.above(y));
                if(!s.is(root.getBlock())||s.getValue(FACING)!=facing||s.getValue(COLUMN)!=x+2||
                    s.getValue(ROW)!=y||s.getValue(PHASE)!=step)return -1;
            }
        }
        return step;
    }
    static boolean present(Level level,BlockPos base,Direction outward){return phase(level,base,outward)>=0;}
    static boolean closed(Level level,BlockPos base,Direction outward){return phase(level,base,outward)==SHUT;}
    static boolean open(Level level,BlockPos base,Direction outward){return phase(level,base,outward)==0;}

    // Las nueve hojas dan al módulo vecino. Quitarlas impide cerrar, pero no
    // crea un conducto al exterior. Sólo los montantes forman parte del casco.
    static BlockPos exteriorBreach(Level level,BlockPos base,Direction outward){
        var side=outward.getClockWise();
        for(int x=-2;x<=2;x+=4){
            var column=base.relative(side,x);
            if(!level.hasChunkAt(column))continue;
            for(int y=0;y<3;y++){
                var pos=column.above(y);
                if(!level.getBlockState(pos).isCollisionShapeFullBlock(level,pos))return pos;
            }
        }
        return null;
    }

    private static AABB passage(BlockPos base,Direction outward){
        var side=outward.getClockWise();
        return new AABB(base).expandTowards(0,2,0).inflate(Math.abs(side.getStepX()),0,Math.abs(side.getStepZ()));
    }
    private static boolean occupied(ServerLevel level,BlockPos base,Direction outward){
        var inside=level.getEntities((Entity)null,passage(base,outward),e->e.isAlive()&&!e.isSpectator());
        for(var e:inside)
            if(e instanceof LivingEntity||e instanceof Craft||e.blocksBuilding||e.isVehicle())return true;
        // Una pieza desprendida por la propia fuga no debe impedir el aislamiento.
        // Conservar la pila y el lado del que provino al despejar la corredera.
        boolean x=outward.getAxis()==Direction.Axis.X;
        for(var e:inside)if(e instanceof ItemEntity||e instanceof ExperienceOrb){
            double offset=x?e.getX()-base.getX()-.5:e.getZ()-base.getZ()-.5;
            double slide=Math.copySign(.51+e.getBbWidth()*.5,offset)-offset;
            double dx=x?slide:0,dz=x?0:slide;
            if(level.noCollision(e,e.getBoundingBox().move(dx,0,dz)))
                e.setPos(e.getX()+dx,e.getY(),e.getZ()+dz);
        }
        return false;
    }
    private static void sound(ServerLevel level,BlockPos base,String name,float pitch){
        float volume=switch(name){case "click"->.34f;case "lock"->.55f;default->.76f;};
        level.playSound(null,base.above(),Orbital.sounds.get(name).get(),SoundSource.BLOCKS,volume,pitch);
    }
    private static void move(ServerLevel level,BlockPos base,int next){
        var root=level.getBlockState(base);
        var across=root.getValue(FACING).getClockWise();
        var state=root.setValue(PHASE,next);
        for(int x=-2;x<=2;x++)for(int y=0;y<3;y++)
            level.setBlock(base.relative(across,x).above(y),state.setValue(COLUMN,x+2).setValue(ROW,y),
                UPDATE_CLIENTS|UPDATE_KNOWN_SHAPE);
        if(next==0||next==SHUT)sound(level,base,"lock",next==SHUT?.84f:1.2f);
        else level.scheduleTick(base,root.getBlock(),STEP);
    }

    // Solicitud única tanto para el pulsador como para el aislamiento de emergencia.
    static boolean close(ServerLevel level,BlockPos base,Direction outward){
        int p=phase(level,base,outward);
        if(p<0)return false;
        if(p>0&&p<=SHUT)return true;
        if(occupied(level,base,outward))return false;
        // Si la alarma interrumpe una apertura, invertir el motor en la misma
        // posición. Ambas fases tienen idéntica geometría y caja de colisión.
        sound(level,base,"open",1.14f);
        move(level,base,p==0?1:PERIOD-p);
        return true;
    }
    static void advance(ServerLevel level,BlockPos base){
        if(!level.hasChunkAt(base))return;
        var root=level.getBlockState(base);
        if(!(root.getBlock() instanceof Bulkhead))return;
        var facing=root.getValue(FACING);
        int p=phase(level,base,facing);
        if(p==0||p==SHUT)return;
        if(p<0){
            // Un borde puede estar en otro chunk. No cargarlo ni reconstruir piezas rotas.
            if(!level.hasChunkAt(base.relative(facing.getClockWise(),2))||
               !level.hasChunkAt(base.relative(facing.getClockWise(),-2)))
                level.scheduleTick(base,root.getBlock(),20);
            return;
        }
        if(p<SHUT&&occupied(level,base,facing)){
            sound(level,base,"open",1.24f);
            move(level,base,(PERIOD-p+1)%PERIOD);
        }else move(level,base,(p+1)%PERIOD);
    }
    @Override public void tick(BlockState state,ServerLevel level,BlockPos pos,RandomSource random){
        if(state.getValue(COLUMN)==2&&state.getValue(ROW)==0)advance(level,pos);
    }

    @Override public InteractionResult use(BlockState state,Level l,BlockPos pos,Player player,InteractionHand hand,BlockHitResult hit){
        if(!(l instanceof ServerLevel level))return InteractionResult.SUCCESS;
        var base=center(state,pos);
        var facing=state.getValue(FACING);
        int p=phase(level,base,facing);
        String msg;
        if(p<0)msg="§cCompuerta incompleta · revisá hojas y montantes";
        else if(p==0){
            if(close(level,base,facing)){
                sound(level,base,"click",.95f);
                msg="§eCerrando la compuerta";
            }
            else{sound(level,base,"click",.7f);msg="§ePaso ocupado · despejá el umbral";}
        }else if(p==SHUT){
            if(!Breach.canOpen(level,base,player))return InteractionResult.CONSUME;
            sound(level,base,"click",1.16f);
            sound(level,base,"open",1.23f);
            move(level,base,SHUT+1);
            msg="§bAbriendo · para cerrar, tocá el mando del marco";
        }else msg="§eCompuerta en movimiento";
        player.displayClientMessage(Component.literal(msg),true);
        return InteractionResult.CONSUME;
    }

    @Override public VoxelShape getShape(BlockState state,BlockGetter level,BlockPos pos,CollisionContext context){
        int col=state.getValue(COLUMN);
        if(col==0||col==4)return Shapes.block();
        var direction=state.getValue(FACING);
        boolean alongX=direction.getAxis()==Direction.Axis.Z;
        if(direction==Direction.SOUTH||direction==Direction.WEST)col=4-col;
        int p=state.getValue(PHASE),width=TRAVEL[Math.min(p,PERIOD-p)];
        int left=Math.min(16,width-(col-1)*16),right=Math.min(16,width-(3-col)*16);
        VoxelShape a=left<=0?Shapes.empty():alongX?box(0,0,5,left,16,11):box(5,0,0,11,16,left);
        VoxelShape b=right<=0?Shapes.empty():alongX?box(16-right,0,5,16,16,11):box(5,0,16-right,11,16,16);
        return Shapes.or(a,b);
    }
    @Override public boolean isPathfindable(BlockState s,BlockGetter l,BlockPos p,PathComputationType type){
        return type!=PathComputationType.WATER&&s.getValue(PHASE)==0&&s.getValue(COLUMN)>0&&s.getValue(COLUMN)<4;
    }
}
