package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import mekanism.additions.common.registries.AdditionsBlocks;
import mekanism.api.text.EnumColor;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.PlayLevelSoundEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Sólo en -Psmoke. Se ejecuta en el hilo de servidor tras desplegar y equipar el EVA. */
public final class AirlockCheck {
    private final ServerPlayer p;
    private final ServerLevel level;
    private final CompoundTag team;
    private final BlockPos base,inner,outer;
    private final List<String> sounds=new ArrayList<>();

    private AirlockCheck(ServerPlayer p,CompoundTag team){
        this.p=p;this.level=p.serverLevel();this.team=team;
        base=Book.site(team).north(12);inner=base.south(Airlock.INNER);outer=base.south(Airlock.OUTER);
    }
    static void run(ServerPlayer p,CompoundTag team){
        var check=new AirlockCheck(p,team);
        var mode=p.gameMode.getGameModeForPlayer();
        boolean flying=p.getAbilities().flying;
        var start=p.position();var velocity=p.getDeltaMovement();
        var helmet=p.getItemBySlot(EquipmentSlot.HEAD);
        var chest=p.getItemBySlot(EquipmentSlot.CHEST);
        MinecraftForge.EVENT_BUS.register(check);
        try{
            p.setGameMode(GameType.SURVIVAL);
            check.require(p.gameMode.isSurvival()&&Airlock.ready(p),"charged EVA in survival");
            check.at(2.5);
            check.lighting();
            for(String key:List.of("o2","fe","filter")){
                var empty=chest.copy();empty.getOrCreateTag().putInt(key,0);
                p.setItemSlot(EquipmentSlot.CHEST,empty);check.click(check.inner);
                check.require(check.gate()==0&&check.bothClosed(),"exit denied with empty "+key);
            }
            p.setItemSlot(EquipmentSlot.CHEST,chest);
            p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);
            check.click(check.inner);
            check.require(check.gate()==0&&check.bothClosed(),"exit denied without EVA");
            check.cross(true); // El ingreso de emergencia no exige un traje en buen estado.
            p.setItemSlot(EquipmentSlot.HEAD,helmet);
            check.cross(false);
            check.faults(helmet);
            check.require(check.bothClosed()&&check.gate()==0&&Airlock.ready(p),"idle and ready");
            System.out.println("ORBITAL AIRLOCK BOTH DIRECTIONS PASSED");
        }finally{
            MinecraftForge.EVENT_BUS.unregister(check);
            p.setItemSlot(EquipmentSlot.HEAD,helmet);
            p.setItemSlot(EquipmentSlot.CHEST,chest);
            p.setGameMode(mode);p.getAbilities().flying=flying;p.onUpdateAbilities();
            p.teleportTo(start.x,start.y,start.z);p.setDeltaMovement(velocity);
        }
    }
    @SubscribeEvent public void sound(PlayLevelSoundEvent.AtPosition e){
        if(e.getLevel()!=level||e.getSource()!=SoundSource.BLOCKS||e.getSound()==null||e.getNewVolume()<=0)return;
        var id=e.getSound().value().getLocation();
        if(Orbital.MOD.equals(id.getNamespace()))sounds.add(id.getPath());
    }
    private int gate(){return team.getInt("gate");}
    private boolean bothClosed(){return Airlock.closed(level,inner)&&Airlock.closed(level,outer);}
    private boolean open(BlockPos pos){return level.isEmptyBlock(pos)&&level.isEmptyBlock(pos.above());}
    private void require(boolean pass,String label){
        if(!pass)throw new IllegalStateException("AIRLOCK "+label+" pos="+p.position()+
            " gate="+gate()+" elapsed="+team.getInt("gateTicks")+" sounds="+sounds);
    }
    private void at(double z){
        p.setPos(base.getX()+.5,base.getY(),base.getZ()+z);
        require(level.noCollision(p,p.getBoundingBox()),"free approach "+z);
    }
    private void walk(double z){
        double target=base.getZ()+z;
        p.move(MoverType.SELF,new Vec3(0,0,target-p.getZ()));
        require(Math.abs(p.getZ()-target)<.001&&level.noCollision(p,p.getBoundingBox()),"walk to "+z);
    }
    private void lighting(){
        var lamp=AdditionsBlocks.GLOW_PANELS.get(EnumColor.WHITE).getBlock();
        for(int z:new int[]{-2,0,2,4,5}){
            var floor=base.south(z);
            var light=floor.above(2);
            var state=level.getBlockState(light);
            require(state.is(lamp)&&state.getValue(BlockStateProperties.FACING)==Direction.DOWN
                &&state.canSurvive(level,light)&&state.getLightEmission(level,light)==15,"ceiling lamp "+z);
            require(open(floor),"two full blocks of headroom "+z);
        }
        var light=base.south(4).above(2);
        var cap=light.above();
        var original=level.getBlockState(cap);
        try{
            level.setBlock(light,Blocks.AIR.defaultBlockState(),3);
            require(Airlock.sealed(level,base),"lamp is not a pressure seal");
            level.setBlock(cap,Blocks.AIR.defaultBlockState(),3);
            require(!Airlock.sealed(level,base)&&Airlock.find(level,light.below(2))==null,"recess breach");
            Habitat.overhead(level,light);
            require(level.isEmptyBlock(light),"reject hanging lamp without support");
            level.setBlock(light,original,3);
            require(Airlock.sealed(level,base),"old solid ceiling");
        }finally{
            level.setBlock(light,Blocks.AIR.defaultBlockState(),3);
            level.setBlock(cap,original,3);
            Habitat.overhead(level,light);
        }
        require(Airlock.sealed(level,base)&&level.getBlockState(light).is(lamp),"recess restored");
        System.out.println("ORBITAL AIRLOCK LIGHTING PASSED lamps=5 recessed=2 clearHeight=2");
    }
    private void click(BlockPos door){
        var side=p.getZ()>door.getZ()+.5?Direction.SOUTH:Direction.NORTH;
        var hit=new BlockHitResult(Vec3.atCenterOf(door).add(0,0,.5*side.getStepZ()),side,door,false);
        var result=p.gameMode.useItemOn(p,level,p.getMainHandItem(),InteractionHand.MAIN_HAND,hit);
        require(result.consumesAction(),"right click "+door);
    }
    private void advance(int ticks){
        for(int i=0;i<ticks;i+=Airlock.STEP){
            Airlock.tick(level,team);
            require(Airlock.sealed(level,base),"interlock");
            require(level.noCollision(p,p.getBoundingBox()),"door collision");
        }
    }
    private void cross(boolean inward){
        var from=inward?outer:inner;var to=inward?inner:outer;
        sounds.clear();at(inward?7.5:2.5);
        click(inward?from.above():from);
        require(gate()==1&&open(from)&&Airlock.closed(level,to),"entry");
        walk(inward?6.5:3.5);advance(160);
        require(gate()==1&&open(from),"occupied threshold after 8 seconds");
        walk(inward?5.85:4.15);advance(4);
        require(gate()==1&&open(from),"shoulder clear of moving leaves");
        walk(5);advance(4);
        require(gate()==2&&bothClosed()&&Worlds.air(p),"sealed breathing space");
        p.move(MoverType.SELF,new Vec3(0,0,inward?-3:3));
        require(p.getZ()>base.getZ()+4&&p.getZ()<base.getZ()+6,"physical interlock");
        walk(5);click(to);advance(36);
        require(gate()==2&&bothClosed()&&sounds.equals(List.of("open","lock","cycle")),"2 s decontamination");
        advance(4);
        require(team.getInt("gateTicks")==40&&sounds.equals(List.of("open","lock","cycle","vent")),"pressure starts at 40");
        // Recargar el progreso desde el mismo formato que usa SavedData.
        var saved=Book.get(p.server).save(new CompoundTag()).copy();
        var loaded=Book.load(saved).read(Worlds.team(p));
        require(loaded.getInt("gate")==2&&loaded.getBoolean("inward")==inward&&loaded.getInt("gateTicks")==40,"saved cycle");
        team.remove("gate");team.remove("gateTicks");team.remove("inward");team.merge(loaded);
        advance(56);
        require(gate()==2&&bothClosed(),"pressure held through tick 96");
        advance(4);
        require(gate()==3&&open(to)&&Airlock.closed(level,from),"destination at tick 100");
        walk(inward?3.5:6.5);advance(16);
        require(gate()==3&&open(to),"occupied exit");
        walk(inward?2.5:7.5);advance(4);
        require(gate()==0&&bothClosed(),"automatic reset");
        require(sounds.equals(List.of("open","lock","cycle","vent","open","lock")),"sound sequence");
        System.out.println("AIRLOCK "+(inward?"IN":"OUT")+" 40+60 ticks "+sounds);
    }
    private void faults(ItemStack helmet){
        click(outer);advance(160);
        require(gate()==0&&bothClosed(),"abandoned entry");
        at(2.5);click(inner);walk(5);advance(4);advance(80);
        p.setItemSlot(EquipmentSlot.HEAD,ItemStack.EMPTY);advance(4);
        require(gate()==2&&bothClosed()&&team.getBoolean("inward")&&team.getInt("gateTicks")==40,"EVA loss");
        advance(56);require(bothClosed(),"full emergency pressure interval");
        advance(4);require(open(inner)&&Airlock.closed(level,outer),"emergency return");
        p.setItemSlot(EquipmentSlot.HEAD,helmet);
        click(outer.above());advance(4);
        require(gate()==2&&bothClosed()&&!team.getBoolean("inward"),"reverse from chamber");
        advance(48);level.setBlock(outer.above(),Blocks.AIR.defaultBlockState(),3);advance(4);
        require(gate()==1&&bothClosed(),"broken leaf invalidates cycle");
        advance(4);advance(96);require(gate()==2&&bothClosed(),"replacement cycle");
        advance(4);walk(7.5);advance(12);
        require(gate()==0&&bothClosed(),"exit following interruption");
        level.setBlock(inner.above(),Blocks.STONE.defaultBlockState(),3);advance(4);
        require(level.getBlockState(inner.above()).is(Blocks.STONE),"preserve obstruction");
        level.setBlock(inner.above(),Blocks.AIR.defaultBlockState(),3);advance(4);
        require(bothClosed(),"idle leaf repair");
        var wall=base.south(4).east();var original=level.getBlockState(wall);
        try{
            level.setBlock(wall,Blocks.IRON_BARS.defaultBlockState(),3);
            require(!Airlock.sealed(level,base)&&Airlock.find(level,base.south(4))==null,"porous wall");
        }finally{level.setBlock(wall,original,3);}
        p.setPos(outer.getX()+.5,outer.getY(),outer.getZ()+.5);
        Airlock.rescue(new PlayerEvent.PlayerLoggedInEvent(p));
        require(level.noCollision(p,p.getBoundingBox())&&Worlds.air(p)&&p.blockPosition().equals(base.south(5)),"rejoin in gate");
        click(inner);advance(4);advance(100);walk(2.5);advance(12);
    }
}
