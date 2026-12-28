package ar.orbital;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerPlayer;

/** El equipo conserva los barridos. El sector y el blanco seleccionado son privados
 * de cada operador. La vista remota sólo usa el relieve, nunca solicita chunks. */
final class LunarThermal {
    static final int GRID=21, PITCH=24, WIDTH=GRID*PITCH, HALF=WIDTH/2, PRICE=4000;
    private static final int[] DX={0,1,0,-1,0}, DZ={0,0,1,0,-1};
    private static final String FOUND="thermalOpen", CLOSED="thermalBlocked";
    private static final String PAGE="moThermalPage", SELECT="moThermalSelect", MODE="moThermalMode";
    record Point(int x,int z,int radius,int state){}
    private static long seed(ServerLevel level){return Moon.salt(level.getChunkSource().randomState());}

    static boolean inTube(ServerLevel moon,BlockPos p){
        if(moon.dimension()!=Orbital.MOON||!(moon.getChunkSource().getGenerator() instanceof Moon))return false;
        var pit=LunarThermalPit.at(p.getX(),p.getZ(),seed(moon));
        return pit!=null&&pit.sheltered(p.getX(),p.getY(),p.getZ())&&!moon.canSeeSky(p);
    }
    static int radius(boolean paired,boolean camera,boolean lens,int quality){
        int r=paired?28:46;
        if(camera)r-=10;
        if(lens)r/=2;
        return Math.max(5,r-2*Math.min(3,Math.max(0,quality)));
    }
    static int estimate(int coord,int radius){return Math.floorDiv(coord+radius/2,radius)*radius;}
    private static int cell(int d){return Math.floorDiv(d+HALF,PITCH);}
    private static int index(int dx,int dz){return cell(dz)*GRID+cell(dx);}
    private static boolean inside(int d){return d>=-HALF&&d<HALF;}

    // Un relieve expuesto pierde más calor que la pared baja de un cráter. La
    // radiometría es una simulación de juego, no una medida de laboratorio.
    static byte[] capture(long salt,long time,int x0,int z0){
        byte[] frame=new byte[GRID*GRID];
        for(int j=0;j<GRID;j++)for(int i=0;i<GRID;i++){
            int x=x0+(i-GRID/2)*PITCH,z=z0+(j-GRID/2)*PITCH;
            int h=LunarGeology.height(x,z,salt);
            int grain=(int)(LunarGeology.mix(salt+31L*x-139L*z)&7);
            int variation=Math.max(0,Math.min(40,81-h+grain));
            frame[j*GRID+i]=(byte)(Moon.sun(time,x,z,h)?255-variation:variation);
        }
        return frame;
    }
    private static boolean has(CompoundTag n,String key){return n.getByteArray(key).length==GRID*GRID;}
    private static boolean marked(CompoundTag t,String key,long mark){
        for(long x:t.getLongArray(key))if(mark==x)return true;
        return false;
    }
    private static void mark(CompoundTag t,String key,long value){
        long[] old=t.getLongArray(key);
        int size=Math.min(127,old.length);
        long[] updated=new long[size+1];
        System.arraycopy(old,old.length-size,updated,0,size);
        updated[size]=value;
        t.putLongArray(key,updated);
    }
    private static long position(LunarThermalPit pit){return BlockPos.asLong(pit.x(),pit.bed(),pit.z());}

    static void sweep(CompoundTag n,long salt,int x0,int z0,long time,boolean day,boolean camera,boolean lens){
        n.putByteArray(day?"day":"night",capture(salt,time,x0,z0));
        if(day)return;
        // No se descartan registros anteriores si el terminador cruza el mapa.
        Set<Long> dots=new LinkedHashSet<>();
        for(long mark:n.getLongArray("dots"))dots.add(mark);
        int cell=LunarThermalPit.CELL;
        for(int i=Math.floorDiv(x0-HALF,cell);i<=Math.floorDiv(x0+HALF-1,cell);i++)
            for(int j=Math.floorDiv(z0-HALF,cell);j<=Math.floorDiv(z0+HALF-1,cell);j++){
                var pit=LunarThermalPit.inCell(i,j,salt);
                if(pit!=null&&inside(pit.x()-x0)&&inside(pit.z()-z0)
                        &&!Moon.sun(time,pit.x(),pit.z(),pit.bed()+6))dots.add(position(pit));
            }
        n.putLongArray("dots",dots.stream().mapToLong(Long::longValue).toArray());
        if(camera)n.putBoolean("camera",true);
        if(lens)n.putBoolean("lens",true);
    }
    static List<Point> points(CompoundTag t,CompoundTag n,int x0,int z0,int radius){
        Set<Long> list=new LinkedHashSet<>();
        for(long v:n.getLongArray("dots"))list.add(v);
        for(long v:t.getLongArray(FOUND))list.add(v);
        List<Point> points=new ArrayList<>();
        for(long mark:list){
            int x=BlockPos.getX(mark),z=BlockPos.getZ(mark);
            if(!inside(x-x0)||!inside(z-z0))continue;
            int state=marked(t,FOUND,mark)?1:marked(t,CLOSED,mark)?2:0;
            if(state==1)points.add(new Point(x,z,0,state));
            else {
                int ax=Math.max(x0-HALF,Math.min(x0+HALF-1,estimate(x,radius)));
                int az=Math.max(z0-HALF,Math.min(z0+HALF-1,estimate(z,radius)));
                points.add(new Point(ax,az,radius,state));
            }
        }
        return points;
    }
    // Un carácter por píxel, sin semilla, UUID ni coordenadas precisas sin confirmar.
    static String image(CompoundTag n,int mode,List<Point> points,int x0,int z0){
        byte[] a=n.getByteArray("day"),b=n.getByteArray("night");
        if(mode!=1&&a.length!=GRID*GRID||mode!=0&&b.length!=GRID*GRID)return "";
        StringBuilder pixels=new StringBuilder(GRID*GRID);
        for(int i=0;i<GRID*GRID;i++){
            // En el terminador las dos pasadas pueden haber visto la misma fase.
            // Señalarlas como incompletas evita confundir sombra con un tubo.
            if(mode==2&&((a[i]&255)<128||(b[i]&255)>=128)){pixels.append('!');continue;}
            int k=switch(mode){
                case 0->a[i]&255;
                case 1->b[i]&255;
                default->255-Math.abs((a[i]&255)-(b[i]&255));
            };
            pixels.append((char)('A'+k/8));
        }
        for(var p:points)if(p.state!=2&&(mode!=0||p.state==1)){
            int k=index(p.x-x0,p.z-z0);
            pixels.setCharAt(k,mode==0?'Z':mode==1?'U':'V');
        }
        return pixels.toString();
    }
    private static int dist(BlockPos a,int x,int z){return Math.max(Math.abs(a.getX()-x),Math.abs(a.getZ()-z));}
    static void show(ProjectBoard b){
        var moon=b.p.server.getLevel(Orbital.MOON);
        if(moon==null||!(moon.getChunkSource().getGenerator() instanceof Moon))return;
        var t=b.t;
        var user=b.p.getPersistentData();
        int page=Math.floorMod(user.getInt(PAGE),DX.length);
        int x0=t.getInt("x")+DX[page]*WIDTH,z0=DZ[page]*WIDTH;
        var n=t.getCompound("thermal"+page);
        boolean day=Moon.sun(b.time,x0,z0,70),baseline=has(n,"day"),cold=has(n,"night"),pair=baseline&&cold;
        boolean camera=OrbitalYard.thermal(t),lens=OrbitalOptics.enhanced(t),signal=t.getBoolean("signal");
        boolean local=b.m.getLevel().dimension()==Orbital.MOON,station=b.m.getLevel().dimension()==Orbital.ORBIT;
        String pool=local?"baseFE":station?"issFE":"";
        int available=pool.isEmpty()?b.m.store.fe:t.getInt(pool);
        int why=!local&&!camera?1:!local&&!signal?2:available<PRICE?3:0;
        if(b.action("capture","","",why==0)){
            if(pool.isEmpty()){if(!b.m.consume(PRICE))return;}else Book.inc(t,pool,-PRICE);
            sweep(n,seed(moon),x0,z0,b.time,day,camera&&signal,lens);
            t.put("thermal"+page,n);
            boolean both=has(n,"day")&&has(n,"night");
            if(both)t.putBoolean("thermalPair",true);
            user.putInt(MODE,both?2:day?0:1);
            user.putInt(SELECT,0);
            b.m.sound("scan",.40f,1.08f);
            b.result(b.english()?"Scan saved for your crew.":"Barrido guardado para el equipo.");
            return;
        }
        if(b.action("sector","","",true)){
            user.putInt(PAGE,(page+1)%DX.length);
            user.putInt(SELECT,0);
            return;
        }
        int mode=pair?Math.floorMod(user.getInt(MODE),3):cold?1:0;
        if(b.action("layer","","",pair)){user.putInt(MODE,(mode+1)%3);return;}
        int r=radius(pair,n.getBoolean("camera"),n.getBoolean("lens"),OrbitalOptics.radioQuality(t,b.time));
        var points=points(t,n,x0,z0,r);
        int selected=points.isEmpty()?0:Math.floorMod(user.getInt(SELECT),points.size());
        if(b.action("next","","",points.size()>1)){
            user.putInt(SELECT,(selected+1)%points.size());
            if(mode==0&&cold)user.putInt(MODE,pair?2:1);
            return;
        }
        var target=points.isEmpty()?new Point(x0,z0,0,-1):points.get(selected);
        boolean rover=t.hasUUID("rv")&&t.contains("rvPos");
        BlockPos pos=BlockPos.of(t.getLong("rvPos"));
        int distance=rover?dist(pos,target.x,target.z):0;
        boolean moving=t.contains("move");
        boolean command=rover&&signal&&!moving&&target.state==0;
        if(b.action("rover","","",command)){
            t.putLong("rvGoal",BlockPos.asLong(target.x,0,target.z));t.putString("move","termica");t.putInt("rvWait",0);
            t.putString("rvStatus","RV-01 · "+target.x+" / "+target.z);
            b.result(b.english()?"RV-01 on the way.":"RV-01 en camino.");
            return;
        }
        if(b.action("stop","","",rover&&signal&&t.getString("move").equals("termica"))){
            t.remove("move");t.putString("rvStatus","RV-01 · "+pos.toShortString());return;
        }
        int mask=(baseline?1:0)|(cold?2:0)|(day?4:0)|(rover?8:0)|(signal?16:0)|(moving?32:0)
                |(t.getString("move").equals("termica")?64:0)|(n.getBoolean("camera")?128:0)|(n.getBoolean("lens")?256:0);
        b.detail=page+","+x0+","+z0+","+mode+","+mask+","+why+","+selected+","+points.size()+","
                +target.x+","+target.z+","+target.radius+","+target.state+","+pos.getX()+","+pos.getZ()+","+distance+","
                +OrbitalOptics.radioQuality(t,b.time)+","+available+";"+image(n,mode,points,x0,z0);
        if(rover&&moving)b.line(t.getString("rvStatus"));
    }

    // Sólo una lectura sobre bloques existentes confirma el indicio. En terreno
    // previo a esta versión el mismo lugar puede seguir siendo roca maciza.
    private static boolean open(ServerLevel moon,LunarThermalPit pit){
        var p=new BlockPos(pit.x(),pit.bed(),pit.z());
        var center=p.offset(pit.dx()*4,0,pit.dz()*4);
        return moon.getBlockState(p).getCollisionShape(moon,p).isEmpty()&&moon.isEmptyBlock(p.above())
            &&moon.isEmptyBlock(center.above())&&!moon.isEmptyBlock(center.below())&&!moon.canSeeSky(center);
    }
    private static void ping(ServerLevel moon,CompoundTag t,Craft car){
        var pos=car.blockPosition();
        int cell=LunarThermalPit.CELL;
        long salt=seed(moon);
        for(int i=Math.floorDiv(pos.getX()-25,cell);i<=Math.floorDiv(pos.getX()+25,cell);i++)
            for(int j=Math.floorDiv(pos.getZ()-25,cell);j<=Math.floorDiv(pos.getZ()+25,cell);j++){
                var pit=LunarThermalPit.inCell(i,j,salt);
                if(pit==null||Math.hypot(pos.getX()-pit.x(),pos.getZ()-pit.z())>25||Math.abs(pos.getY()-pit.bed())>30
                        ||moon.getChunkSource().getChunkNow(pit.x()>>4,pit.z()>>4)==null)continue;
                long target=position(pit);
                boolean found=open(moon,pit);
                if(marked(t,FOUND,target)||!found&&marked(t,CLOSED,target))continue;
                mark(t,found?FOUND:CLOSED,target);
                if(found)t.putLong("thermalPit",target);
                if(!found)t.putString("rvStatus","RV-01 · roca maciza");
                else t.putString("rvStatus","RV-01 · "+BlockPos.of(target).toShortString());
                var event=Component.translatable(found?"mekorbital.thermal.ping":"mekorbital.thermal.solid",pit.x(),pit.bed(),pit.z());
                for(ServerPlayer p:moon.getServer().getPlayerList().getPlayers())if(Worlds.team(p).equals(car.team)){
                    if(p.getVehicle()==car){
                        p.playNotifySound(Orbital.sounds.get("scan").get(),SoundSource.PLAYERS,.4f,found?1.23f:.75f);
                        p.displayClientMessage(event,true);
                    }else if(car.type().equals("rv01")&&t.getBoolean("signal"))p.sendSystemMessage(event);
                }
            }
    }
    static void arrived(ServerLevel moon,CompoundTag t,Craft car){
        t.putString("rvStatus","RV-01 · "+car.blockPosition().toShortString());
        ping(moon,t,car);
    }
    static void tick(MinecraftServer server,String team,CompoundTag t,long time){
        var moon=server.getLevel(Orbital.MOON);
        if(moon==null||!(moon.getChunkSource().getGenerator() instanceof Moon))return;
        if(t.hasUUID("rv")&&t.getString("move").equals("termica")&&moon.getEntity(t.getUUID("rv")) instanceof Craft rv
                &&rv.team.equals(team)&&rv.type().equals("rv01"))ping(moon,t,rv);
        for(ServerPlayer p:moon.players())if(p.getVehicle() instanceof Craft c&&c.getFirstPassenger()==p
            &&c.team.equals(team)&&Worlds.team(p).equals(team)&&c.battery()>0
            &&switch(c.type()){case "r01","prospector","camion","tractor"->true;default->false;})ping(moon,t,c);
    }
}
