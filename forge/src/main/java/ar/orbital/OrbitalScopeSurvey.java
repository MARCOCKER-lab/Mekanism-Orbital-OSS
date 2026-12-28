package ar.orbital;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;

/** Fotometría por franjas. Se consulta el mismo relieve que en la generación sin
 * abrir chunks. El mapa es una predicción, nunca una orden de aparición de mena. */
final class OrbitalScopeSurvey {
    private OrbitalScopeSurvey(){}
    static final int STEPS=16, DRAW=80;
    static final String[] SECTORS={"Base","N","NE","E","SE","S","SO","O","NO"};
    private static final int[] DX={0,0,1,1,1,0,-1,-1,-1}, DZ={0,-1,-1,0,1,1,1,0,-1};
    static String label(int sector,boolean en){return en?SECTORS[sector].replace('O','W'):SECTORS[sector];}
    private static final String[] EN={"","Ilmenite","Bauxite","Osmium","Copper","Tin","Gold"};
    private static final String[] ORES={"","Ilmenita","Bauxita","Osmio","Cobre","Estaño","Oro"};

    static BlockPos aim(CompoundTag t,int sector){
        var center=t.contains("site")?Book.site(t):t.contains("directSite")?BlockPos.of(t.getLong("directSite")):Book.iss(t);
        return center.offset(DX[sector]*128,0,DZ[sector]*128);
    }
    static void start(CompoundTag t,int sector,boolean expanded){
        var scan=new CompoundTag();
        scan.putLong("at",aim(t,sector).asLong());
        scan.putBoolean("expanded",expanded);scan.putInt("sector",sector);
        scan.put("peaks",new ListTag());
        t.put("scopeScan",scan);
    }
    static void step(CompoundTag scan,long seed){
        int index=scan.getInt("done");
        var a=BlockPos.of(scan.getLong("at"));
        int x0=a.getX()-64+32*(index%4),z0=a.getZ()-64+32*(index/4);
        var area=new LunarGeology(x0,z0,32,seed);
        var peaks=scan.getList("peaks",Tag.TAG_COMPOUND);
        for(int x=x0;x<x0+32;x++)for(int z=z0;z<z0+32;z++){
            var col=area.column(x,z,LunarGeology.height(x,z,seed));
            if(col==null)continue;
            for(int y=4;y<col.length;y++){
                var material=col[y];
                if(material==null||material.id==null)continue;
                int kind=material.ordinal();
                if(kind>=ORES.length)continue;
                if(peaks.size()>=128||near(peaks,x,z,kind))continue;
                var point=new CompoundTag();
                point.putInt("kind",kind);point.putInt("x",x);point.putInt("z",z);
                peaks.add(point);
            }
        }
        scan.putInt("done",index+1);
    }
    private static boolean near(ListTag peaks,int x,int z,int kind){
        for(int i=0;i<peaks.size();i++){
            var p=peaks.getCompound(i);
            if(p.getInt("kind")==kind&&Math.abs(x-p.getInt("x"))<=2&&Math.abs(z-p.getInt("z"))<=2)return true;
        }
        return false;
    }
    static boolean advance(ServerLevel moon,CompoundTag t,long time){
        if(!(moon.getChunkSource().getGenerator() instanceof Moon))return false;
        var scan=t.getCompound("scopeScan");
        long seed=moon.getChunkSource().randomState().getOrCreateRandomFactory(Orbital.id("relieve")).at(0,0,0).nextLong();
        step(scan,seed);
        if(scan.getInt("done")>=STEPS){
            scan.putLong("received",time);
            t.put("scopeMap",scan);
            t.remove("scopeScan");
        }
        return true;
    }
    private static String point(CompoundTag p,int grid,boolean en){
        int x=Math.floorDiv(p.getInt("x"),grid)*grid+grid/2;
        int z=Math.floorDiv(p.getInt("z"),grid)*grid+grid/2;
        return (en?EN:ORES)[p.getInt("kind")]+" · X "+x+"  Z "+z+"  ±"+grid/2+" m";
    }
    /** Se compara el mismo par al ampliar el espejo. Una segunda exposición
     * separa los focos aunque en la primera cayeran en un solo elemento angular. */
    static List<String> report(CompoundTag scan){return report(scan,false);}
    static List<String> report(CompoundTag scan,boolean en){return report(scan,en,null);}
    private static String mapPoint(CompoundTag at,BlockPos center,int grid){
        if(at==null)return "-2,-2";
        int x=Math.floorDiv(at.getInt("x"),grid)*grid+grid/2+64-center.getX();
        int z=Math.floorDiv(at.getInt("z"),grid)*grid+grid/2+64-center.getZ();
        return Math.min(127,Math.max(0,x))+","+Math.min(127,Math.max(0,z));
    }
    static List<String> report(CompoundTag scan,boolean en,ProjectBoard detail){
        var out=new ArrayList<String>();
        boolean hi=scan.getBoolean("expanded");
        var points=scan.getList("peaks",Tag.TAG_COMPOUND);
        out.add((en?"Moon · ":"Luna · ")+label(scan.getInt("sector"),en)+" · "+(hi?"18":"6")+(en?" facets · ":" facetas · ")+points.size()+(en?" signals":" señales"));
        if(points.isEmpty()){out.add((en?"No peaks. Try another 128 m area.":"Sin picos. Probá otro sector de 128 m."));return out;}
        int left=0,right=-1,best=Integer.MAX_VALUE;
        var center=BlockPos.of(scan.getLong("at"));
        for(int i=0;i<points.size();i++)for(int j=i+1;j<points.size();j++){
            var a=points.getCompound(i);var b=points.getCompound(j);
            int dx=a.getInt("x")-b.getInt("x"),dz=a.getInt("z")-b.getInt("z");
            int d=dx*dx+dz*dz;
            // Se prioriza un par mixto que sólo el segundo anillo resuelve.
            if(d<8*8||d>=32*32)d+=65536;
            if(a.getInt("kind")==b.getInt("kind"))d+=32768;
            if((a.getInt("x")>>3)==(b.getInt("x")>>3)&&(a.getInt("z")>>3)==(b.getInt("z")>>3))d+=131072;
            if(d<best){best=d;left=i;right=j;}
        }
        var a=points.getCompound(left);var b=right<0?null:points.getCompound(right);
        if(!hi&&b!=null&&best%32768<32*32){
            int x=(a.getInt("x")+b.getInt("x"))>>1,z=(a.getInt("z")+b.getInt("z"))>>1;
            if(detail!=null)detail.detail="m,"+(x+64-center.getX())+","+(z+64-center.getZ())+",-1,-1";
            out.add((en?"Double peak · X ":"Señal doble · X ")+x+"  Z "+z+"  ±16 m");
            out.add((en?"Retry with 18 facets.":"Repetí la toma con 18 facetas."));
        }else{
            if(detail!=null)detail.detail="m,"+mapPoint(a,center,hi?8:32)+","+mapPoint(b,center,hi?8:32);
            out.add("A · "+point(a,hi?8:32,en));
            if(b!=null)out.add("B · "+point(b,hi?8:32,en));
        }
        return out;
    }
}
