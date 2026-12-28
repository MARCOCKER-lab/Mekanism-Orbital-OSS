package ar.orbital;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import java.util.*;
import static java.lang.Math.abs;
import static net.minecraft.core.Direction.*;

/** Estación modular. La posición y el padre de cada entrega se guardan por equipo. */
final class OrbitalStation {
    private static final int SPAN=16, HALF=SPAN/2, ROOF=5;
    private static final int[] BUNKS={-3,-1,1,3};
    private static final String WINDOW="cristal_mek", WALL="orb_revestido";
    private OrbitalStation(){}

    static boolean modern(CompoundTag t){return t.getInt("issLayout")==2;}
    static String type(CompoundTag t,int i){return t.getString("issType"+i);}
    static int parent(CompoundTag t,int i){return i<=0?-1:t.getInt("issParent"+i);}
    static BlockPos center(CompoundTag t,int i){return i<=0?Book.iss(t):BlockPos.of(t.getLong("issPos"+i));}
    // No trasladar máquinas ni sus inventarios al ampliar una estación de una partida anterior.
    private static boolean newFitout(CompoundTag t,int i){
        return t.contains("issFitoutFrom")&&i>=t.getInt("issFitoutFrom");
    }
    private static BlockPos workstation(BlockPos o,String kind){
        return switch(kind){
            case "iss_centro" -> o.offset(-2,0,-3);
            case "iss_radio" -> o.offset(-3,0,-4);
            case "iss_habitat" -> o.offset(BUNKS[0],0,-4);
            case "iss_nodo","iss_cupula","muelle" -> o.offset(-4,0,3);
            default -> o.offset(-3,0,-2);
        };
    }
    static BlockPos station(CompoundTag t,int i){
        var o=center(t,i);
        return newFitout(t,i)?workstation(o,type(t,i)):o.offset(i==0?-1:-3,0,i==0?-1:-2);
    }
    static BlockPos anchor(CompoundTag t,int i){return anchor(center(t,i),i,type(t,i));}
    private static BlockPos anchor(BlockPos o,int i,String kind){
        // El vano ocupa tres bloques. En la cúpula sólo el montante es opaco.
        int edge=radius(i)-1;
        return o.offset(kind.equals("iss_cupula")?edge:kind.equals(OrbitalAnnex.TYPE)?-3:-2,1,edge);
    }
    static BlockPos eva(CompoundTag t){return Book.iss(t).offset(6,0,3);}
    static Direction direction(CompoundTag t,int i){
        var a=center(t,parent(t,i));var b=center(t,i);
        return i==0?NORTH:getNearest(b.getX()-a.getX(),0,b.getZ()-a.getZ());
    }
    static BlockPos gate(CompoundTag t,int i){return center(t,i).relative(direction(t,i).getOpposite(),HALF);}
    private static int radius(int i){return i==0?6:5;}
    private static int extent(int i,Direction d){return i==0&&d==NORTH?4:radius(i);}

    record Dock(int parent,Direction axis){}
    private static Dock dock(CompoundTag t,String kind){
        int n=t.getInt("rooms");
        if(n==0)return kind.equals("iss_centro")?new Dock(-1,NORTH):null;
        // Eje sur panorámico, producción al oeste y acople al este. El norte queda libre para Dragon.
        if(n==1)return kind.equals("iss_nodo")?new Dock(0,SOUTH):null;
        if(n==2)return kind.equals("iss_reciclaje")?new Dock(0,WEST):null;
        if(n==3||n==4)return kind.equals("iss_habitat")?new Dock(1,n==3?WEST:EAST):null;
        if(n==5)return kind.equals("iss_esclusa")?new Dock(0,EAST):null;
        return switch(kind){
            case "iss_radio" -> new Dock(2,NORTH);
            case "iss_lab" -> new Dock(2,WEST);
            case "iss_cupula" -> new Dock(1,SOUTH);
            case "muelle" -> new Dock(5,NORTH);
            case "iss_habitat" -> {
                int west=3,east=4;
                for(int i=6;i<n;i++)if(type(t,i).equals(kind)){
                    if(direction(t,i)==WEST)west=i;else east=i;
                }
                yield west<=east?new Dock(west,WEST):new Dock(east,EAST);
            }
            case "iss_nodo" -> {
                int tail=4;
                for(int i=6;i<n;i++)if(type(t,i).equals(kind))tail=i;
                yield new Dock(tail,SOUTH);
            }
            default -> null;
        };
    }
    private static boolean socket(int i,String k,Direction d,Direction axis){
        return switch(i){
            case 0 -> d!=NORTH;
            case 1 -> d!=NORTH;
            case 2 -> d==NORTH||d==WEST;
            case 3 -> d==WEST;
            case 4 -> d==EAST||d==SOUTH;
            case 5 -> d==NORTH;
            default -> k.equals("iss_nodo")&&d==SOUTH||k.equals("iss_habitat")&&d==axis;
        };
    }

    // El casco ocupa un octógono. Un cuello presurizado une los dos extremos del mamparo.
    private static boolean footprint(int i,int x,int z){
        int r=radius(i);
        return abs(x)<=r&&z>=-extent(i,NORTH)&&z<=r&&abs(x)+abs(z)<=2*r-1;
    }
    private static Direction face(int i,int x,int z){
        int r=radius(i);
        return x==r?EAST:x==-r?WEST:z==r?SOUTH:z==-extent(i,NORTH)?NORTH:null;
    }
    private static int across(Direction d,int x,int z){return d.getStepX()==0?x:z;}
    private static boolean neck(int y,int side){return y>=-1&&y<=3&&abs(side)<=2;}
    private static boolean aperture(int y,int side){return y>=0&&y<=2&&abs(side)<=1;}

    static int roomAt(CompoundTag t,BlockPos p){
        if(!modern(t))return -1;
        int h=p.getY()-Book.iss(t).getY();
        if(h< -1||h>ROOF)return -1;
        for(int i=0;i<t.getInt("rooms");i++){
            var o=center(t,i);
            int x=p.getX()-o.getX(),z=p.getZ()-o.getZ();
            if(footprint(i,x,z))return i;
            if(i==0)continue;
            var d=direction(t,i);
            int back=-x*d.getStepX()-z*d.getStepZ();
            int a=parent(t,i);
            if(back>radius(i)&&back<SPAN-extent(a,d)&&neck(h,across(d,x,z)))return back>HALF?a:i;
        }
        return -1;
    }
    static boolean contains(CompoundTag t,BlockPos p){
        if(!modern(t))return false;
        if(roomAt(t,p)>=0||OrbitalAnnex.underConstruction(t,p))return true;
        var o=Book.iss(t);
        int sets=t.getInt("powerSets");
        boolean original=t.getInt("issWingVersion")==0;
        if(original?oldWing(o,p,sets):StationWings.contains(o,p,sets))return true;
        int y=p.getY()-o.getY();
        if(y< -3||y>8)return false;
        int coated=original?(t.contains("issFirstSkin")?t.getInt("issFirstSkin"):t.getInt("rooms")):0;
        for(int i=0;i<t.getInt("rooms");i++){
            var offset=p.subtract(center(t,i));
            if(i<coated){
                if(type(t,i).equals("iss_radio")&&offset.getX()==-2&&offset.getZ()==0&&y>=6&&y<=7)return true;
                if(type(t,i).equals("muelle")&&offset.getX()>=6&&offset.getX()<=16&&offset.getZ()==0&&y==0)return true;
                continue;
            }
            Direction d=direction(t,i);
            boolean fairing=t.contains("issFairingFrom")&&i>=t.getInt("issFairingFrom");
            if((!original||offset.getY()<7||type(t,i).equals("iss_radio"))&&skin(type(t,i),d,newFitout(t,i),fairing).containsKey(offset))return true;
            if(i>0&&offset.getX()*d.getStepX()+offset.getZ()*d.getStepZ()==-HALF){
                var side=d.getClockWise();
                int u=offset.getX()*side.getStepX()+offset.getZ()*side.getStepZ();
                if(collar(parent(t,i),d,u,y))return true;
            }
        }
        return false;
    }

    // La comprobación de presión nunca genera ni carga chunks a distancia.
    static boolean loaded(Level l,CompoundTag t,int i){
        if(i<0||i>=t.getInt("rooms"))return false;
        var o=center(t,i);
        for(int cx=(o.getX()-HALF)>>4;cx<=((o.getX()+HALF)>>4);cx++)
            for(int cz=(o.getZ()-HALF)>>4;cz<=((o.getZ()+HALF)>>4);cz++)
                if(!l.hasChunkAt(new BlockPos(cx<<4,o.getY(),cz<<4)))return false;
        return true;
    }
    private static boolean solid(Level l,BlockPos p){
        var state=l.getBlockState(p);
        return state.isCollisionShapeFullBlock(l,p);
    }
    private static BlockPos neckLeak(Level l,BlockPos o,int i,Direction d,boolean child){
        Direction side=d.getClockWise();
        for(int step=extent(i,d)+1;step<=(child?HALF:HALF-1);step++){
            var c=o.relative(d,step);
            if(step==HALF){
                var gap=Bulkhead.exteriorBreach(l,c,d.getOpposite());
                if(gap!=null)return gap;
            }
            for(int u=-2;u<=2;u++){
                var p=c.relative(side,u);
                if(!solid(l,p.below()))return p.below();
                if(!solid(l,p.above(3)))return p.above(3);
                if(step<HALF&&abs(u)==2)for(int y=0;y<3;y++)if(!solid(l,p.above(y)))return p.above(y);
            }
        }
        return null;
    }
    /** Fuga local. El llamador puede diferenciar un sector descargado mediante loaded(). */
    static BlockPos breach(Level l,CompoundTag t,int i){
        if(!loaded(l,t,i))return null;
        var o=center(t,i);int r=radius(i),openings=0;
        for(int j=1;j<t.getInt("rooms");j++){
            if(j!=i&&parent(t,j)!=i)continue;
            Direction d=j==i?direction(t,j).getOpposite():direction(t,j);
            openings|=1<<d.ordinal();
            var leak=neckLeak(l,o,i,d,j==i);
            if(leak!=null)return leak;
        }
        var p=new BlockPos.MutableBlockPos();
        for(int x=-r;x<=r;x++)for(int z=-extent(i,NORTH);z<=r;z++){
            if(!footprint(i,x,z))continue;
            var d=face(i,x,z);
            boolean opening=d!=null&&(openings&(1<<d.ordinal()))!=0&&abs(across(d,x,z))<=1;
            for(int y=-1;y<=ROOF;y++){
                if(y!=-1&&y!=ROOF&&(d==null||opening&&y<=2))continue;
                p.set(o.getX()+x,o.getY()+y,o.getZ()+z);
                if(!solid(l,p))return p.immutable();
            }
        }
        return null;
    }
    /** El aire se comparte sólo a través de mamparos abiertos e íntegros. */
    static boolean sealed(Level l,CompoundTag t,int i){
        int n=t.getInt("rooms");
        if(i<0||i>=n)return false;
        boolean[] visited=new boolean[n];
        int[] queue=new int[n];queue[0]=i;visited[i]=true;
        for(int at=0,end=1;at<end;at++){
            int a=queue[at];
            // Parchear el casco no restituye el aire mientras la bomba sigue
            // trabajando. En zonas descargadas conservar sólo el último estado.
            if(!Breach.pressurized(t,a)||loaded(l,t,a)&&breach(l,t,a)!=null)return false;
            for(int j=1;j<n;j++){
                int p=parent(t,j);
                if(a!=j&&a!=p)continue;
                int next=a==j?p:j;
                if(visited[next])continue;
                var gate=gate(t,j);var axis=direction(t,j);var across=axis.getClockWise();
                if(l.hasChunkAt(gate.relative(across,-2))&&l.hasChunkAt(gate.relative(across,2))){
                    if(Bulkhead.closed(l,gate,axis))continue;
                }else if(Breach.isolated(t,a)||Breach.isolated(t,next))continue;
                visited[next]=true;queue[end++]=next;
            }
        }
        return true;
    }
    private static boolean blocked(CompoundTag t,BlockPos p){
        t.putString("obstruction",p.toShortString());
        return false;
    }
    static boolean add(ServerLevel l,CompoundTag t,String k,String team){
        t.remove("obstruction");
        var origin=Book.iss(t);
        int i=t.getInt("rooms");
        var plan=new LinkedHashMap<BlockPos,String>();
        Dock entry=null;
        BlockPos o=origin;
        var remove=new ArrayList<BlockPos>();
        if(k.equals("iss_energia")){
            if(i<1)return false;
            int sets=t.getInt("powerSets");
            if(t.getInt("issWingVersion")==0){
                if(sets==0)for(int x:new int[]{-4,4}){
                    var foot=origin.offset(x,ROOF,0);
                    if(!l.getBlockState(foot).is(Orbital.block("orb_techo_luz")))return blocked(t,foot);
                }
                oldWings(plan,origin,sets);
            }else{
                if(!StationWings.canExtend(sets))return blocked(t,origin.east(961));
                for(int x:new int[]{-4,4}){
                    var foot=origin.offset(x,ROOF,0);
                    if(!l.getBlockState(foot).is(Orbital.block("orb_chasis")))return blocked(t,foot);
                    if(!l.getBlockState(foot.above()).is(Orbital.block("orb_celosia")))return blocked(t,foot.above());
                    if(sets>0){
                        var joint=StationWings.joint(origin,sets,Integer.signum(x));
                        if(!l.getBlockState(joint).is(Orbital.block("orb_chasis")))return blocked(t,joint);
                    }
                }
                StationWings.wings(plan,origin,sets);
            }
        }else{
            entry=dock(t,k);
            if(entry==null)return false;
            if(i>0){
                var a=center(t,entry.parent);
                o=a.relative(entry.axis,SPAN);
                if(abs(o.getX()-origin.getX())>960||o.getZ()>208)return blocked(t,o);
                connect(plan,remove,a,entry);
            }
            module(plan,o,i,k,entry.axis);
            // Al salir de una sala se lee el destino, en ambos sentidos.
            if(i>0)plan.put(o.relative(entry.axis.getOpposite(),radius(i)).above(3),Habitat.plate(type(t,entry.parent)));
            // Las salas nuevas bajo los paneles de la primera versión conservan
            // el gálibo de esas alas. La antena de radio está fuera de su plano.
            if(i>0&&t.getInt("issWingVersion")==0&&!k.equals("iss_radio"))
                plan.keySet().removeIf(q->q.getY()-origin.getY()>=7);
        }
        // Reservar también el volumen habitable. Sólo se abre la toma prefabricada del padre.
        for(var p:plan.keySet()){
            if(l.isOutsideBuildHeight(p)||!l.getWorldBorder().isWithinBounds(p)||!l.isEmptyBlock(p))return blocked(t,p);
        }
        for(var p:remove)if(!l.isEmptyBlock(p)&&!l.getBlockState(p).is(Orbital.block(WALL)))return blocked(t,p);
        // Los paneles y las fijaciones comprueban su apoyo al colocarse.
        // Instalar primero el casco, independientemente del orden de las celdas.
        var fixtures=new ArrayList<Map.Entry<BlockPos,String>>();
        for(var e:plan.entrySet()){
            if(e.getValue()==null)continue;
            switch(e.getValue()){
                case "luz","pasamanos","anclaje_mural" -> fixtures.add(e);
                default -> Habitat.place(l,e.getKey(),e.getValue(),team);
            }
        }
        for(var e:fixtures)Habitat.place(l,e.getKey(),e.getValue(),team);
        if(k.equals("iss_energia")){
            Book.inc(t,"powerSets",1);Book.inc(t,"issFE",1200000);
        }else{
            if(i>0){
                Bulkhead.install(l,o.relative(entry.axis.getOpposite(),HALF),entry.axis,team);
                for(var p:remove)if(!l.isEmptyBlock(p))l.setBlock(p,Blocks.AIR.defaultBlockState(),3);
                var a=center(t,entry.parent);
                var sign=a.relative(entry.axis,extent(entry.parent,entry.axis)).above(3);
                if(l.getBlockState(sign).is(Orbital.block(WALL)))Habitat.place(l,sign,Habitat.plate(k),team);
                markRoute(l,a,entry);
                if(t.getInt("issWingVersion")==0&&!t.contains("issFirstSkin"))t.putInt("issFirstSkin",i);
            }
            t.putInt("issLayout",2);t.putInt("issParent"+i,entry.parent);
            t.putLong("issPos"+i,o.asLong());t.putString("issType"+i,k);
            if(i==0||!t.contains("issFitoutFrom"))t.putInt("issFitoutFrom",i);
            if(i==0||!t.contains("issFairingFrom"))t.putInt("issFairingFrom",i);
            Book.inc(t,"rooms",1);
            var q=station(t,i);
            String device=plan.get(q);
            if(Volumes.shape(device)!=null)Volumes.install(device,l,q,l.getBlockState(q));
            if(k.equals("iss_habitat"))OrbitalAnnexSurvey.furnish(l,t,o);
            if(i==0){t.putInt("issWingVersion",1);t.putInt("issFE",1200000);t.putBoolean("seal",true);}
            if(k.equals("iss_habitat")){Book.inc(t,"beds",BUNKS.length);Book.inc(t,"issDormitories",1);}
            if(k.equals("iss_reciclaje")){Book.inc(t,"issO2",12000);Book.inc(t,"issFilter",3600);}
        }
        t.putBoolean(k,true);
        if(t.getInt("iss")<7)Book.inc(t,"iss",1);
        OrbitalAnnexSurvey.record(l,t);
        return true;
    }

    static void connect(Map<BlockPos,String> plan,List<BlockPos> remove,BlockPos a,Dock dock){
        var d=dock.axis;var side=d.getClockWise();
        int start=extent(dock.parent,d);
        for(int u=-1;u<=1;u++)for(int y=0;y<=2;y++)
            remove.add(a.relative(d,start).relative(side,u).above(y));
        for(int s=start+1;s<SPAN-5;s++)for(int u=-2;u<=2;u++)for(int y=-1;y<=3;y++){
            var q=a.relative(d,s).relative(side,u).above(y);
            String block=null;
            if(y==-1)block=abs(u)==2?"orb_chasis":"suelo";
            else if(y==3)block=s==HALF?"orb_chasis":"casco_iss";
            // Los mandos dan al vano. Cerramos los laterales para que ni en diagonal
            // se vean las jambas a través de un cristal.
            else if(s!=HALF&&abs(u)==2)block=WALL;
            plan.put(q,block);
        }
        var seam=a.relative(d,HALF);
        for(int u=-3;u<=3;u++)for(int y=-2;y<=4;y++)
            if(collar(dock.parent,d,u,y))plan.put(seam.relative(side,u).above(y),abs(u)==3?"casco_iss":"orb_chasis");
    }
    private static boolean collar(int parent,Direction d,int side,int y){
        // La salida EVA del núcleo llega en paralelo al cuello oriental.
        if(parent==0&&d==EAST&&side==3)return false;
        return abs(side)==3&&abs(y-1)<=1||abs(side)<=1&&abs(y-1)==3;
    }
    static void markRoute(ServerLevel l,BlockPos from,Dock dock){
        // No conducir hacia tomas ciegas. La nueva guía sólo aparece al acoplar
        // el vecino y gira la baldosa entera para alinear franjas y flechas.
        var back=dock.axis.getOpposite();
        var guide=Orbital.block("orb_piso_guia").defaultBlockState().setValue(Orient.FACE,back);
        var arrow=Orbital.block("orb_estribo").defaultBlockState().setValue(Orient.FACE,back);
        for(int s=1;s<SPAN;s++){
            var floor=from.relative(dock.axis,s).below();
            var state=l.getBlockState(floor);
            // Respetar los miradores del nodo y la cúpula, el suelo modificado
            // por los jugadores y las averías aún pendientes de reparación.
            if(!state.is(Orbital.block("suelo"))&&!state.is(Orbital.block("casco_iss"))
                    &&!state.is(Orbital.block("orb_chasis"))&&!state.is(Orbital.block("orb_piso_guia")))continue;
            l.setBlock(floor,abs(s-HALF)<=2?arrow:guide,3);
        }
    }
    // Paneles blancos de Additions agrupados de a cuatro, siempre en techo opaco.
    // La cúpula sólo tiene un marco de un bloque alrededor del mirador.
    private static boolean ceilingPanel(String kind,int ax,int z){
        int az=abs(z);
        return switch(kind){
            case "iss_centro" -> (ax==3||ax==4)&&(az==2||az==3);
            case "iss_cupula" -> ax==4&&az<=1||az==4&&ax<=1;
            case "iss_nodo" -> (ax==3||ax==4)&&(z==-1||z==0);
            case "iss_habitat" -> (ax==2||ax==3)&&(z==-2||z==-1);
            default -> (ax==2||ax==3)&&(z==-1||z==0);
        };
    }
    static void module(Map<BlockPos,String> p,BlockPos o,int i,String k,Direction axis){
        int r=radius(i);
        boolean dome=k.equals("iss_cupula"),node=k.equals("iss_nodo");
        for(int x=-r;x<=r;x++)for(int z=-extent(i,NORTH);z<=r;z++){
            if(!footprint(i,x,z))continue;
            int ax=abs(x),az=abs(z),m=Math.max(ax,az);
            var d=face(i,x,z);
            for(int y=-1;y<=ROOF;y++){
                String block=null;
                if(y==-1){
                    boolean dragon=i==0&&x==0&&z<0;
                    block=d!=null||m==0?"orb_chasis":dragon?"orb_piso_guia":m==r-2?"casco_iss":"suelo";
                    if(dome&&(m<=4||z==r&&ax<=3)||node&&m<=1)block=WINDOW;
                }else if(y==ROOF){
                    block=d!=null||m==r-2?"casco_iss":"manta_blanca";
                    if(az==r-1&&ax<r-1)block="orb_chasis";
                    if(ax==r)block="orb_"+(az==0||az==3?"aro_":"oreja_")+(x<0?"oeste":"este");
                    if(dome&&m<=3||node&&m<=2||i==0&&ax<=2&&az<=1)block=WINDOW;
                }else if(d!=null){
                    int u=abs(across(d,x,z));
                    boolean port=socket(i,k,d,axis);
                    block=y==4?(u<r-1?"orb_chasis":"casco_iss"):u>=r-1?"orb_montante":WALL;
                    boolean entry=i>0&&d==axis.getOpposite()||i==5&&d==EAST;
                    if(!port&&!entry&&u<=(dome?2:1)&&y>=1&&y<=(dome?3:2))block=WINDOW;
                    // Sobre la litera, la franja alta mira por encima del módulo vecino.
                    // A la altura de los ojos queda un tabique de privacidad.
                    if(k.equals("iss_habitat")&&d==NORTH&&u<=1){
                        if(y==1||y==2)block=y==2&&u==0?Habitat.plate(k):WALL;
                        if(y==3)block=WINDOW;
                    }
                    if(dome&&d==SOUTH&&u<=3&&y<=3)block=WINDOW;
                    if(i==0&&u==3&&y>=1&&y<=2&&!(d==NORTH&&x<0))block=WINDOW;
                    if(i>0&&d==axis.getOpposite()&&aperture(y,u))block=null;
                    if(i==0&&d==NORTH){
                        // El collar de Dragon se fija a esta placa de 3 × 3. La
                        // escotilla se representa a ras del mamparo, sin abrir
                        // el casco ni tapar el corredor de acceso al desacoplar.
                        if(aperture(y,u))block=u==1&&y!=1?"orb_chasis":WALL;
                        if(u==0&&y==3)block="orb_marca_iss";
                    }
                }else if(y==4&&m==r-1&&ax+az>r){
                    block="casco_iss";
                }else if(y==ROOF-1&&ceilingPanel(k,ax,z)){
                    block="luz";
                }
                p.put(o.offset(x,y,z),block);
            }
        }
        skin(k,axis,true,true).forEach((offset,block)->p.put(o.offset(offset),block));
        if(k.equals(OrbitalAnnex.TYPE))OrbitalAnnex.frame(p,o,axis,anchor(o,i,k));else furnish(p,o,i,k);
        if(dome)for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++){
            var q=o.offset(x,0,z);
            if(p.get(q)!=null)p.put(q.below(),"orb_chasis");
        }
    }

    private static void furnish(Map<BlockPos,String> p,BlockPos o,int i,String k){
        int r=radius(i),a=r-1,b=r-2;
        var main=workstation(o,k);
        // El monitor mira al este. El bastidor trasero lo une al tabique norte
        // sin ocupar el frente de uso ni invadir los pasos entre mamparos.
        if(k.equals("iss_centro")||k.equals("iss_radio")){
            p.put(main,k.equals("iss_centro")?"terminal_iss":"puesto_radio");
            p.put(main.west(),"orb_chasis");
            p.put(main.west().above(),"orb_rack_datos");
        }else if(k.equals("iss_reciclaje")||k.equals("iss_esclusa")){
            p.put(main,k.equals("iss_reciclaje")?"reciclador":"esclusa");
            p.put(main.west(),"orb_chasis");
        }
        String rack=switch(k){
            case "iss_centro","iss_cupula"->"orb_rack_orbita";
            case "iss_radio"->"orb_rack_enlace";
            case "iss_lab"->"orb_rack_muestras";
            case "iss_reciclaje","iss_esclusa"->"orb_rack_circuito";
            case "iss_habitat"->"orb_rack_viveres";
            default->"orb_ranura";
        };
        var data=o.offset(-a,0,b);
        if(k.equals("iss_habitat")||k.equals("iss_lab")){
            // Consola de servicio sobre bancada, al lado de víveres o muestras.
            p.put(data,"orb_chasis");
            p.put(data.above(),"orb_rack_datos");
        }else p.put(data,"orb_rack_datos");
        p.put(o.offset(a,0,i==0?-2:2),"orb_rack_aire");
        var service=o.offset(k.equals("iss_cupula")?-a:-b,0,a);
        p.put(service,WALL);
        p.put(service.above(),rack);
        p.put(anchor(o,i,k),"anclaje_mural");
        switch(k){
            case "iss_centro" -> {
                for(int y=0;y<2;y++)p.put(o.offset(6,y,3),"puerta_estanca");
                p.put(o.offset(6,2,3),WALL);
                for(int s:new int[]{-1,1}){
                    p.put(o.offset(4*s,0,5),"orb_chasis");
                    p.put(o.offset(4*s,1,5),s<0?"orb_rack_orbita":"orb_rack_enlace");
                }
            }
            case "iss_habitat" -> {
                // Almohadas al norte, un bloque libre entre camas y paso común al pie.
                for(int x:BUNKS){
                    var head=o.offset(x,0,-a);
                    p.put(head,"litera");
                    p.put(head.south(),"orb_pie_litera");
                }
            }
            case "iss_reciclaje" -> {
                p.put(o.offset(4,0,-2),"orb_chasis");
                p.put(o.offset(4,1,-2),"orb_rack_ciencias");
            }
            case "iss_lab" -> {
                p.put(main,"banco");
                Frames.shapes.get("banco").forEach((offset,name)->p.put(main.offset(offset),name));
                p.put(o.offset(4,0,-3),"orb_chasis");
                p.put(o.offset(4,1,-3),"orb_rack_ciencias");
            }
            case "iss_radio","iss_nodo" -> {
                p.put(o.offset(3,0,4),"orb_chasis");
                p.put(o.offset(3,1,4),"orb_rack_orbita");
            }
            case "iss_esclusa" -> {
                for(int y=0;y<=1;y++)p.put(o.offset(5,y,0),"puerta_estanca");
                p.put(o.offset(5,2,0),WALL);
                p.put(o.offset(3,0,4),"orb_ranura");
            }
            case "muelle" -> {
                for(int x=2;x<=4;x++)p.put(o.offset(x,0,4),"orb_ranura");
            }
        }
    }

    // Una partida con módulos ramificados anterior a la viga transversal puede
    // tener construcciones sobre sus alas. Se amplía en su propio plano, sin migrarlas.
    private static boolean oldPanel(int x){return x>=12&&x<=35&&(x-12)%8!=7;}
    private static boolean oldWing(BlockPos o,BlockPos p,int sets){
        int x=abs(p.getX()-o.getX()),y=p.getY()-o.getY(),z=p.getZ()-o.getZ();
        if(sets<=0||x>36||y<6||y>19||z<0)return false;
        if(z==0&&(x==0||x==4)&&y<=13||x==0&&y==13&&z<=8*(sets-1))return true;
        return z/8<sets&&(z%8==0&&(y==13||oldPanel(x)&&y>=7)
            ||x>=6&&x<=8&&y==13&&z%8>=1&&z%8<=3);
    }
    private static void oldWings(Map<BlockPos,String> p,BlockPos origin,int sets){
        var hub=origin.offset(0,13,8*sets);
        if(sets==0)for(int s:new int[]{-1,1})for(int y=6;y<=12;y++)p.put(origin.offset(4*s,y,0),"orb_celosia");
        else for(int z=1;z<8;z++)p.put(hub.north(z),"bastidor");
        p.put(hub,"orb_nucleo_solar");
        for(int s:new int[]{-1,1})for(int x=1;x<=36;x++){
            var q=hub.offset(s*x,0,0);
            p.put(q,x==11||x==19||x==27||x==35?"orb_nucleo_solar":"bastidor");
            if(oldPanel(x))for(int y=-6;y<=6;y++)if(y!=0)p.put(q.above(y),"orb_panel_orbital");
            if(x>=6&&x<=8)for(int z=1;z<=3;z++)p.put(q.south(z),"radiador");
        }
    }

    // El revestimiento exterior y los anillos no contienen aire. Los mismos planos
    // sirven para construirlos y para identificar una pieza incluso tras retirarla.
    private record Profile(String kind,Direction axis,boolean eva,boolean fairing){}
    private static final Map<Profile,Map<BlockPos,String>> SKINS=new java.util.concurrent.ConcurrentHashMap<>();
    private static Map<BlockPos,String> skin(String kind,Direction axis,boolean eva,boolean fairing){
        return SKINS.computeIfAbsent(new Profile(kind,axis,eva,fairing),OrbitalStation::barrel);
    }
    private static Map<BlockPos,String> barrel(Profile profile){
        var p=new LinkedHashMap<BlockPos,String>();
        var k=profile.kind;
        boolean core=k.equals("iss_centro"),dome=k.equals("iss_cupula"),node=k.equals("iss_nodo");
        var axis=core?SOUTH:profile.axis;
        var side=axis.getClockWise();
        int radius=core?6:5;
        // Dos costillas transversales ciñen el cilindro. Los extremos son más
        // estrechos y encajan en el collar del tubo de transferencia.
        for(int s=-4;s<=radius-1;s++){
            var section=BlockPos.ZERO.relative(axis,s);
            boolean ring=abs(s)==radius-2;
            int span=radius-1;
            if(abs(s)==radius-1)span--;
            for(int u=-span;u<=span;u++){
                var q=section.relative(side,u);
                int x=q.getX(),z=q.getZ();
                int m=Math.max(abs(x),abs(z));
                boolean hatch=dome?m<=3:core?abs(x)<=2&&abs(z)<=1:node?m<=2:
                        k.equals(OrbitalAnnex.TYPE)?abs(x)<=1&&abs(z)<=2:!profile.fairing&&m==0;
                String plate=ring?"orb_chasis":"manta_blanca";
                if(!hatch){
                    String finish=plate;
                    if(axis.getStepX()==0&&abs(u)==span)
                        finish="orb_"+(ring?"aro_":"oreja_")+(x<0?"oeste":"este");
                    p.put(q.above(6),finish);
                    if(!dome&&abs(u)<=span-2)p.put(q.above(7),plate);
                }
                if(!dome&&(!node||m>1)){
                    p.put(q.below(2),plate);
                    if(abs(u)<=span-2)p.put(q.below(3),plate);
                }
            }
            if(ring)for(int sign:new int[]{-1,1}){
                var beam=section.relative(side,sign*radius);
                for(int y=-1;y<=5;y++){
                    p.put(beam.above(y),"orb_chasis");
                    if(y>=0&&y<=3)p.put(beam.relative(side,sign).above(y),y==2&&s>0?Habitat.plate(k):"casco_iss");
                }
            }
        }
        if(core){
            // Puerto norte a ras de la pared. Nada se proyecta hacia Dragon.
            for(int x:new int[]{-4,4}){
                p.put(new BlockPos(x,5,0),"orb_chasis");
                p.put(new BlockPos(x,6,0),"orb_celosia");
            }
        }else{
            for(int sign:new int[]{-1,1}){
                // La cara que recibe al vecino conserva libre la boca de 5 × 5.
                // En el extremo de observación queda libre todo el campo hacia el nadir.
                if(dome&&sign>0)continue;
                var rim=BlockPos.ZERO.relative(axis,6*sign);
                for(int u=-3;u<=3;u++){
                    var pillar=rim.relative(side,u);
                    if(abs(u)==3)for(int y=0;y<=3;y++)p.put(pillar.above(y),"casco_iss");
                    if(abs(u)<=2){
                        p.put(pillar.above(4),u==0?"orb_marca_iss":"manta_blanca");
                        p.put(pillar.below(2),"orb_chasis");
                        p.put(pillar.relative(axis,-sign).below(2),"orb_chasis");
                    }
                }
            }
        }
        if(dome)for(int sign:new int[]{-1,1})for(int z=-3;z<=3;z++)
            p.put(new BlockPos(sign*5,-2,z),"orb_chasis");
        if(k.equals("iss_radio")){
            p.put(new BlockPos(-2,6,0),"orb_celosia");
            // El travesaño del mástil sobrepasa su celda hacia los cuatro lados.
            // La placa lo eleva por encima de la manta, sin abrir el techo.
            if(profile.fairing)p.put(new BlockPos(-2,7,0),"orb_chasis");
            p.put(new BlockPos(-2,profile.fairing?8:7,0),"antena");
        }
        if(k.equals("muelle"))for(int x=6;x<=16;x++)p.put(new BlockPos(x,0,0),x==16?"grua":"bastidor");
        if(profile.eva){
            // Puntos de reparación sobre los montantes opacos. Dejar libres las
            // bocas de acople y el espacio reservado para Dragon frente al núcleo.
            if(!core)for(int x:new int[]{-4,4})p.put(new BlockPos(x,1,-6),"pasamanos");
            if(core||k.equals("iss_esclusa")){
                // La primera barra queda encima de los dos bloques libres de salida.
                // El larguero nace en la costilla de la estación y sostiene ambas.
                var first=new BlockPos(radius+1,2,core?3:0);
                if(core){
                    // Al conectar la esclusa aparece un cuello al norte. Dejar
                    // libre el paso al sur bajo la ménsula, incluso sin jetpack.
                    p.remove(first.south().below(2));
                    p.remove(first.south().below());
                    p.put(first.south().above(),Habitat.plate(k));
                }
                for(int x=0;x<=2;x++)p.put(first.south().east(x),"orb_chasis");
                p.put(first,"pasamanos");
                p.put(first.east(2),"pasamanos");
            }
        }
        return Collections.unmodifiableMap(p);
    }
}
