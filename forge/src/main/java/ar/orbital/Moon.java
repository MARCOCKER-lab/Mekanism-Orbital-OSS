package ar.orbital;

import com.mojang.serialization.Codec;
import net.minecraft.core.*;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.*;
import net.minecraft.world.level.biome.*;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.*;
import net.minecraft.world.level.levelgen.*;
import net.minecraft.world.level.levelgen.blending.Blender;
import java.util.*;
import java.util.concurrent.*;

public final class Moon extends ChunkGenerator {
    public static final Codec<Moon> CODEC=Biome.CODEC.fieldOf("biome").xmap(Moon::new,g->g.biome).codec();
    private final Holder<Biome> biome;
    public Moon(Holder<Biome> biome){super(new FixedBiomeSource(biome));this.biome=biome;}
    protected Codec<? extends ChunkGenerator> codec(){return CODEC;}
    public void applyCarvers(WorldGenRegion a,long seed,RandomState r,BiomeManager b,StructureManager s,ChunkAccess c,GenerationStep.Carving g){}
    public void buildSurface(WorldGenRegion a,StructureManager s,RandomState r,ChunkAccess c){}
    public void spawnOriginalMobs(WorldGenRegion r){}
    public int getGenDepth(){return 256;}
    public int getMinY(){return 0;}
    public int getSeaLevel(){return 0;}
    public void addDebugScreenInfo(List<String> out,RandomState state,BlockPos p){out.add("Orbital / Luna · "+height(p.getX(),p.getZ(),salt(state)));}
    static long salt(RandomState state){return state.getOrCreateRandomFactory(Orbital.id("relieve")).at(0,0,0).nextLong();}
    static int height(int x,int z,long seed){return LunarGeology.height(x,z,seed);}
    static boolean polar(int z){return Math.abs(Math.floorMod(z+512,1024)-512)>375;}
    static boolean far(int x){return Math.abs(Math.floorMod(x+1024,2048)-1024)>512;}
    // Siempre gameTime, compartido por dimensiones. Dormir en Tierra cambia dayTime.
    static int phase(long time,int x,int nightTicks){
        int cycle=nightTicks*2;
        return (Math.floorMod(time,cycle)+(int)((long)Math.floorMod(x,2048)*nightTicks/1024))%cycle;
    }
    static boolean sun(long time,int x,int z,int h){
        return sun(time,x,z,h,BoosterConfig.nightTicks());
    }
    static boolean sun(long time,int x,int z,int h,int nightTicks){
        return !(polar(z)&&h<64)&&phase(time,x,nightTicks)<nightTicks;
    }
    static int dayLeft(long time,BlockPos pos,int nightTicks){
        if(polar(pos.getZ())&&pos.getY()<64)return 0;
        return Math.max(0,nightTicks-phase(time,pos.getX(),nightTicks)+19)/20;
    }
    static int dawn(long time,BlockPos pos,int nightTicks){
        if(polar(pos.getZ())&&pos.getY()<64)return -1;
        return (nightTicks*2-phase(time,pos.getX(),nightTicks)+19)/20;
    }
    private BlockState layer(int x,int y,int z,int h,long seed,LunarGeology.Material[] geology,LunarThermalPit pit){
        if(y>=h||pit!=null&&pit.hollow(x,y,z))return Blocks.AIR.defaultBlockState();
        if(y==0)return Orbital.block("lunar_bedrock").defaultBlockState();
        if(geology!=null&&geology[y]!=null){
            var material=geology[y];
            return material==LunarGeology.Material.FISSURE?Blocks.AIR.defaultBlockState():Orbital.block(material.id).defaultBlockState();
        }
        long column=LunarGeology.mix(Math.floorDiv(x,5)*31991L+Math.floorDiv(z,5)*10949L+seed);
        int depth=h-y;
        String k=depth<=3?"lunar_regolith":depth<11?"lunar_megaregolith":h<=68?"mare_basalt":"highland_anorthosite";
        if(depth<=3&&h<=60)k="mare_basalt";
        if(depth<=3&&h>81)k="highland_anorthosite";
        if((column&15)==0&&depth<6)k="impact_breccia";
        if((column&127)==1&&depth<=2)k="impact_glass";
        if(polar(z)&&h<64&&(column&3)==0&&depth>=2&&depth<=6)k="ice_rich_regolith";
        return Orbital.block(k).defaultBlockState();
    }
    public int getBaseHeight(int x,int z,Heightmap.Types t,LevelHeightAccessor world,RandomState r){
        long seed=salt(r);int h=height(x,z,seed);
        var pit=LunarThermalPit.at(x,z,seed);
        return pit==null?h:pit.surface(x,z,h);
    }
    public NoiseColumn getBaseColumn(int x,int z,LevelHeightAccessor world,RandomState r){
        long seed=salt(r);int h=height(x,z,seed);var a=new BlockState[256];
        var geology=new LunarGeology(x,z,1,seed).column(x,z,h);
        var pit=LunarThermalPit.at(x,z,seed);
        for(int i=0;i<a.length;i++)a[i]=layer(x,i,z,h,seed,geology,pit);
        return new NoiseColumn(0,a);
    }
    public CompletableFuture<ChunkAccess> fillFromNoise(Executor e,Blender b,RandomState r,StructureManager s,ChunkAccess c){
        var pos=new BlockPos.MutableBlockPos();
        long seed=salt(r);
        var area=new LunarGeology(c.getPos().getMinBlockX(),c.getPos().getMinBlockZ(),16,seed);
        var pit=LunarThermalPit.at(c.getPos().getMinBlockX(),c.getPos().getMinBlockZ(),seed);
        for(int x=c.getPos().getMinBlockX();x<=c.getPos().getMaxBlockX();x++)
            for(int z=c.getPos().getMinBlockZ();z<=c.getPos().getMaxBlockZ();z++){
                int h=height(x,z,seed);
                var geology=area.column(x,z,h);
                for(int y=0;y<h;y++)c.setBlockState(pos.set(x,y,z),layer(x,y,z,h,seed,geology,pit),false);
            }
        Heightmap.primeHeightmaps(c,EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG,Heightmap.Types.OCEAN_FLOOR_WG));
        return CompletableFuture.completedFuture(c);
    }
}
