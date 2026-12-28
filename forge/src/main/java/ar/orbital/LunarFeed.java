package ar.orbital;

import mekanism.common.integration.energy.forgeenergy.ForgeStrictEnergyHandler;
import mekanism.common.block.transmitter.BlockUniversalCable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.energy.IEnergyStorage;

/** Pasamuros de M-01. Delega directamente en la reserva de equipo, sin batería intermedia. */
final class LunarFeed implements IEnergyStorage {
    private final Machine port,terminal;
    private final Direction side;

    private LunarFeed(Machine port,Machine terminal,Direction side){
        this.port=port;this.terminal=terminal;this.side=side;
    }

    static BlockPos corner(BlockPos control){return control.offset(2,0,-1);}

    // Solo lo llama el constructor de M-01 en una sala que acaba de verificar.
    // La cara este queda libre cuando la colonia crece hacia el norte.
    static void install(ServerLevel level,BlockPos control,String team){
        var pos=corner(control);
        if(!level.getBlockState(pos).is(Orbital.block("orb_montante")))return;
        Habitat.place(level,pos,"puerto_fe",team);
        level.setBlock(pos,level.getBlockState(pos).setValue(Orient.FACE,Direction.EAST),3);
    }

    static boolean expansion(ServerLevel level,BlockPos control,CompoundTag t){
        var pos=corner(control).north();
        if(!(level.getBlockState(pos).getBlock() instanceof BlockUniversalCable))return true;
        t.putString("obstruction","Cable en "+pos.toShortString()+" · pasalo a la cara este del puerto FE");
        return false;
    }

    private static LevelChunk chunk(Level level,BlockPos p){
        return level.getChunkSource().getChunkNow(p.getX()>>4,p.getZ()>>4);
    }

    private static boolean skin(Level level,BlockPos p,String type){
        var part=chunk(level,p);
        return part!=null&&part.getBlockState(p).is(Orbital.block(type));
    }

    /** El tramo empotrado atraviesa únicamente las placas opacas del mamparo.
     * Un montaje exterior permite actualizar partidas antiguas sin perforarlo. */
    record Path(CompoundTag t,BlockPos control,Direction rear,boolean outside){
        boolean face(Direction side){
            return side==null||side==rear||rear==Direction.NORTH&&side==Direction.EAST;
        }

        Machine core(Machine port){
            var level=port.getLevel();
            var part=chunk(level,control);
            if(part==null||!(part.getBlockEntities().get(control) instanceof Machine desk)
                    ||desk.isRemoved()||!desk.kind().equals("terminal_lunar")||!port.team.equals(desk.team))return null;
            var plate=control.relative(rear);
            if(!skin(level,plate,"orb_revestido"))return null;
            if(rear==Direction.NORTH&&(!skin(level,plate.east(),"orb_derecho")
                    ||outside&&!skin(level,corner(control),"orb_montante")))return null;
            return desk;
        }
    }

    static Path path(Machine port){
        if(!(port.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON
                ||!port.kind().equals("puerto_fe")||port.team.isEmpty())return null;
        var t=Book.get(level.getServer()).teams.getCompound(port.team);
        if(!t.getBoolean("camp"))return null;
        var desk=Habitat.control(t);var pos=port.getBlockPos();
        if(!t.getBoolean("frontControl"))
            return pos.equals(desk.west(2))?new Path(t,desk,Direction.WEST,true):null;
        var embedded=corner(desk);
        if(pos.equals(embedded))return new Path(t,desk,Direction.NORTH,false);
        return pos.equals(embedded.east())&&skin(level,embedded,"orb_montante")
            ?new Path(t,desk,Direction.NORTH,true):null;
    }

    static void changed(Machine terminal,Direction side,int channel){
        if(!(terminal.getLevel() instanceof ServerLevel level)||level.dimension()!=Orbital.MOON
                ||!terminal.kind().equals("terminal_lunar")||channel>=0&&channel!=SideConfig.ENERGY)return;
        var pos=terminal.getBlockPos();
        if(side==Direction.WEST)notify(level,pos.west(2));
        if(side==Direction.NORTH){
            notify(level,corner(pos));notify(level,corner(pos).east());
        }
    }

    private static void notify(ServerLevel level,BlockPos pos){
        if(skin(level,pos,"puerto_fe"))level.updateNeighborsAt(pos,Orbital.block("puerto_fe"));
    }

    @SuppressWarnings("unchecked")
    static <T> T bridge(Machine port,Machine terminal,Capability<T> token,Direction side){
        var feed=new LunarFeed(port,terminal,side);
        if(token==ForgeCapabilities.ENERGY)return (T)feed;
        return (T)new ForgeStrictEnergyHandler(feed);
    }

    private CompoundTag connected(){
        if(port.isRemoved()||terminal.isRemoved())return null;
        var path=path(port);
        if(path==null||!path.face(side)||path.core(port)!=terminal
                ||!SideConfig.enabled(terminal,ForgeCapabilities.ENERGY,path.rear()))return null;
        if(side==null){
            if(!SideConfig.enabled(port,ForgeCapabilities.ENERGY,path.rear())
                    &&(path.rear()==Direction.WEST||!SideConfig.enabled(port,ForgeCapabilities.ENERGY,Direction.EAST)))return null;
        }else if(!SideConfig.enabled(port,ForgeCapabilities.ENERGY,side))return null;
        return path.t();
    }

    @Override public int receiveEnergy(int amount,boolean simulate){
        if(amount<=0)return 0;
        var t=connected();
        if(t==null||t.getInt("nightMode")==4)return 0;
        int accepted=Math.min(amount,Math.max(0,LunarNight.capacity(t)-t.getInt("baseFE")));
        if(accepted>0&&!simulate){
            Book.inc(t,"baseFE",accepted);
            Book.get(port.getLevel().getServer()).setDirty();
        }
        return accepted;
    }
    @Override public int getEnergyStored(){var t=connected();return t==null?0:t.getInt("baseFE");}
    @Override public int getMaxEnergyStored(){var t=connected();return t==null?0:LunarNight.capacity(t);}
    @Override public boolean canReceive(){var t=connected();return t!=null&&t.getInt("nightMode")!=4;}
    @Override public boolean canExtract(){return false;}
    @Override public int extractEnergy(int amount,boolean simulate){return 0;}
}

