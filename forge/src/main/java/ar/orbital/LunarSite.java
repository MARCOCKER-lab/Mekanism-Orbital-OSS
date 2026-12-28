package ar.orbital;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Reserva de la Starship, independiente del centro del alunizador y de M-01. */
final class LunarSite {
    private LunarSite(){}
    private static final int RANGE=72, NORTH=8, MAX_FILL=32, MAX_VISITS=12;
    private record Candidate(BlockPos center,int score){}

    // Cuatro zapatas de radio 0,48 a ±4,43 m. También apoyar el eje, el
    // elevador frontal, la terminal y los dos lugares de desembarco.
    private static boolean support(int x,int z){
        return x==0&&z==0||Math.abs(x)<=1&&z>=5
            ||Math.abs(x)>=4&&Math.abs(x)<=5&&Math.abs(z)>=4&&Math.abs(z)<=5;
    }

    private static boolean near(BlockPos p,BlockPos center){
        int z=p.getZ()-center.getZ();
        return Math.abs(p.getX()-center.getX())<=7&&z>=-6&&z<=9;
    }

    // Reservar al RV-01 incluso mientras su chunk está descargado. La plaza
    // opcional del R-01 llega 8 m al este y los módulos crecen hacia el norte.
    private static boolean separate(CompoundTag t,BlockPos site,BlockPos center){
        int x=center.getX()-site.getX(),z=center.getZ()-site.getZ();
        return (Math.abs(x)>=17||z>=17)&&!near(site.east(10),center)
            &&(!t.contains("rvPos",Tag.TAG_LONG)||!near(BlockPos.of(t.getLong("rvPos")),center))
            &&(!t.contains("move")||!t.contains("rvGoal",Tag.TAG_LONG)||!near(BlockPos.of(t.getLong("rvGoal")),center));
    }

    static BlockPos choose(ServerLevel moon,CompoundTag t){
        if(moon==null||moon.dimension()!=Orbital.MOON)return null;
        var source=moon.getChunkSource();
        if(!(source.getGenerator() instanceof Moon g))return null;
        BlockPos site=t.contains("site",Tag.TAG_LONG)?Book.site(t):Habitat.landingSite(moon,t.getInt("x"));
        if(!moon.getWorldBorder().isWithinBounds(site))return null;
        if(t.contains("directSite",Tag.TAG_LONG)){
            var saved=BlockPos.of(t.getLong("directSite"));
            if(separate(t,site,saved)&&inspect(moon,saved,t,null))return saved;
        }

        // Calcular cada altura una sola vez con el generador. Los candidatos
        // descartados por pendiente o por distancia no abren chunks.
        int x0=RANGE+6,z0=NORTH+5;
        int[][] heights=new int[2*x0+1][z0+RANGE+9];
        var random=source.randomState();
        for(int x=0;x<heights.length;x++)for(int z=0;z<heights[x].length;z++)
            heights[x][z]=g.getBaseHeight(site.getX()+x-x0,site.getZ()+z-z0,
                Heightmap.Types.WORLD_SURFACE,moon,random);
        List<Candidate> options=new ArrayList<>();
        for(int dz=-NORTH;dz<=RANGE;dz++)for(int dx=-RANGE;dx<=RANGE;dx++){
            int distance=dx*dx+dz*dz;
            if(distance>RANGE*RANGE||!separate(t,site,site.offset(dx,0,dz)))continue;
            int high=Integer.MIN_VALUE,low=Integer.MAX_VALUE,sum=0,count=0;
            for(int x=-6;x<=6;x++)for(int z=-5;z<=(Math.abs(x)<=1?8:5);z++){
                int h=heights[dx+x+x0][dz+z+z0];
                high=Math.max(high,h);low=Math.min(low,h);
                if(support(x,z)){sum+=h;count++;}
            }
            int fill=high*count-sum;
            if(high-low>2||fill>MAX_FILL)continue;
            int score=distance+fill*100+(dx>=17&&dx<=32?0:1800);
            options.add(new Candidate(site.offset(dx,high-site.getY(),dz),score));
        }
        options.sort(Comparator.comparingInt(Candidate::score));
        // Una huella ocupa como máximo cuatro chunks. Acotar las comprobaciones
        // de mundo real aun si otras construcciones taparon todo el valle.
        List<BlockPos> visited=new ArrayList<>();
        for(var option:options){
            var center=option.center();
            if(visited.size()==MAX_VISITS)break;
            if(visited.stream().anyMatch(p->p.closerThan(center,4)))continue;
            visited.add(center);
            List<BlockPos> fill=new ArrayList<>();
            if(!inspect(moon,center,t,fill))continue;
            var soil=Orbital.block("lunar_regolith").defaultBlockState();
            for(var p:fill)moon.setBlock(p,soil,2);
            if(!inspect(moon,center,t,null))return null;
            t.putLong("site",site.asLong());
            t.putLong("directSite",center.asLong());
            Book.get(moon.getServer()).setDirty();
            return center;
        }
        return null;
    }

    /** Revalidación sin movimientos de tierra antes de tocar o despegar. */
    static boolean clear(ServerLevel moon,BlockPos center){
        if(moon==null||center==null||moon.dimension()!=Orbital.MOON)return false;
        return inspect(moon,center,null,null);
    }

    private static boolean owns(ServerLevel moon,BlockPos center,String team){
        var data=Book.get(moon.getServer()).teams.getCompound(team);
        return data.contains("directSite",Tag.TAG_LONG)&&data.getLong("directSite")==center.asLong();
    }

    private static boolean inspect(ServerLevel moon,BlockPos center,CompoundTag t,List<BlockPos> fill){
        var min=center.offset(-6,0,-5);
        var max=center.offset(6,0,8);
        if(moon.isOutsideBuildHeight(center.below(4))||moon.isOutsideBuildHeight(center.above(30))
            ||!moon.getWorldBorder().isWithinBounds(min)||!moon.getWorldBorder().isWithinBounds(max))return false;
        // La telemetría del rover puede haber cambiado durante el descenso,
        // antes de que su entidad vuelva a estar disponible en el servidor.
        var teams=Book.get(moon.getServer()).teams;
        for(String key:teams.getAllKeys()){
            var data=teams.getCompound(key);
            if(data.contains("rvPos",Tag.TAG_LONG)&&near(BlockPos.of(data.getLong("rvPos")),center))return false;
        }
        for(int cx=min.getX()>>4;cx<=(max.getX()>>4);cx++)
            for(int cz=min.getZ()>>4;cz<=(max.getZ()>>4);cz++)moon.getChunk(cx,cz);
        var console=center.south(7);
        Machine panel=moon.getBlockEntity(console) instanceof Machine m&&m.kind().equals("terminal_nave")
            &&owns(moon,center,m.team)&&(t==null||teams.getCompound(m.team)==t)?m:null;
        boolean parked=t==null&&panel!=null&&panel.state.getBoolean("directLanded");
        var hull=new AABB(min.below(2),center.offset(7,moon.getMaxBuildHeight()-center.getY(),6));
        var ramp=new AABB(center.offset(-1,-2,6),center.offset(2,3,9));
        for(var e:moon.getEntitiesOfClass(Entity.class,hull.minmax(ramp),e->e.isAlive()&&!e.isSpectator())){
            if(e.getRootVehicle() instanceof Craft c&&(c.type().equals("luna_down")||c.type().equals("luna_up"))
                &&owns(moon,center,c.team))continue;
            if(hull.intersects(e.getBoundingBox()))return false;
            if(ramp.intersects(e.getBoundingBox())&&!(parked&&e instanceof ServerPlayer p
                &&panel.team.equals(Worlds.team(p))))return false;
        }

        for(int x=-6;x<=6;x++)for(int z=-5;z<=(Math.abs(x)<=1?8:5);z++){
            var feet=center.offset(x,0,z);
            // WORLD_SURFACE incluye también líquidos, cables y bloques sin colisión.
            int y=moon.getHeight(Heightmap.Types.WORLD_SURFACE,feet.getX(),feet.getZ());
            if(y==feet.getY()+1&&(feet.equals(console)&&panel!=null
                ||moon.getBlockState(feet).is(Orbital.block("huella"))))y--;
            int drop=feet.getY()-y;
            if(drop<0||drop>2)return false;
            var floor=feet.below(drop+1);
            var block=moon.getBlockState(floor);
            if(!Habitat.natural(moon,floor)||!block.isFaceSturdy(moon,floor,Direction.UP)
                ||!block.getFluidState().isEmpty())return false;
            if(!support(x,z)||drop==0)continue;
            // Nunca rebajar ni reemplazar un bloque. Sólo completar con regolito
            // sobre la superficie natural intacta que predijo el generador.
            if(fill==null||fill.size()+drop>MAX_FILL)return false;
            var source=moon.getChunkSource();
            if(source.getGenerator().getBaseHeight(feet.getX(),feet.getZ(),Heightmap.Types.WORLD_SURFACE,
                moon,source.randomState())!=y)return false;
            for(int dy=drop;dy>0;dy--)fill.add(feet.below(dy));
        }
        return true;
    }
}
