package ar.orbital;

import mekanism.additions.common.registries.AdditionsBlocks;
import mekanism.api.text.EnumColor;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.nbt.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.levelgen.Heightmap;
import java.util.*;

final class Habitat {
    static BlockPos control(CompoundTag t){
        var o=Book.site(t).north(12);
        return t.getBoolean("frontControl")?o.north(2):o.offset(-1,0,-1);
    }
    static BlockPos surface(ServerLevel l,int x,int z){
        l.getChunk(x>>4,z>>4);
        return new BlockPos(x,l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,z),z);
    }
    static BlockPos landingSite(ServerLevel l,int x0){
        // Relevar desde el generador, sin abrir todos los chunks de la zona.
        if(!(l.getChunkSource().getGenerator() instanceof Moon g))return surface(l,x0,0);
        var random=l.getChunkSource().randomState();
        var map=Heightmap.Types.MOTION_BLOCKING_NO_LEAVES;
        int best=Integer.MAX_VALUE,xx=x0,zz=0;
        for(int z=-48;z<=48;z+=8)for(int dx=-48;dx<=48;dx+=8){
            int x=x0+dx,y=g.getBaseHeight(x,z,map,l,random),score=Math.abs(dx)+Math.abs(z);
            for(int a=-4;a<=4;a+=2)for(int b=-20;b<=4;b+=2){
                int d=Math.abs(y-g.getBaseHeight(x+a,z+b,map,l,random));
                score+=d*d*(b>=-14?20:2);
            }
            // Preferir una bahía ya nivelada, incluida la salida del R-01. En
            // particular, evitar cortar una trinchera de aparcamiento en la ladera.
            for(int a=6;a<=8;a++)for(int b=-11;b<=-5;b+=2){
                int d=g.getBaseHeight(x+a,z+b,map,l,random)-y;
                score+=d*d*(d>0?42:22);
            }
            if(score<best){best=score;xx=x;zz=z;}
        }
        return surface(l,xx,zz);
    }
    static boolean natural(Level l,BlockPos p){
        var b=l.getBlockState(p);
        return b.isAir()||Orbital.terrain.contains(Orbital.key(b.getBlock()))&&b.is(Orbital.block(Orbital.key(b.getBlock())))||b.is(Orbital.block("huella"));
    }
    private static boolean blocked(CompoundTag t,BlockPos p){
        if(t!=null)t.putString("obstruction",p.toShortString());
        return false;
    }
    // El primer nodo puede tener ya sus patas desplegadas cuando se hormigona el terreno.
    static boolean foundationClear(ServerLevel l,BlockPos center){
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2}){
            var p=center.offset(x,-2,z);
            if(!natural(l,p)&&!l.getBlockState(p).is(Orbital.block("orb_pie_lunar"))&&!l.getBlockState(p).is(Orbital.block("cimiento")))return false;
        }
        return true;
    }
    static void foundations(ServerLevel l,BlockPos center,String team){
        if(!foundationClear(l,center))return;
        for(int x:new int[]{-2,2})for(int z:new int[]{-2,2})place(l,center.offset(x,-2,z),"cimiento",team);
    }
    static void place(ServerLevel l,BlockPos p,String name,String team){
        if(name.equals("luz")){overhead(l,p);return;}
        var b=Orbital.block(name);
        if(!l.getBlockState(p).is(b))l.setBlock(p,b.defaultBlockState(),3);
        if(l.getBlockEntity(p) instanceof Machine m){
            m.team=team;m.locked=true;m.setChanged();
        }
    }
    static void overhead(ServerLevel l,BlockPos p){
        if(!l.isEmptyBlock(p))return;
        // Additions comprueba el apoyo sobre la cara central del techo y quita
        // el panel por sí mismo si se pierde el soporte durante una avería.
        var panel=AdditionsBlocks.GLOW_PANELS.get(EnumColor.WHITE).getBlock().defaultBlockState()
            .setValue(BlockStateProperties.FACING,Direction.DOWN);
        if(panel.canSurvive(l,p))l.setBlock(p,panel,3);
    }
    static String plate(String type){
        return switch(type){
            case "iss_centro"->"orb_modulo01";case "iss_nodo","nodo_lunar"->"orb_modulo02";
            case "iss_reciclaje","planta"->"orb_modulo03";case "iss_habitat","habitat_lunar"->"orb_modulo04";
            case "iss_esclusa"->"orb_modulo05";case "iss_radio","radio_lunar"->"orb_modulo06";
            case "iss_lab","lab_lunar","huerta","taller_lunar"->"orb_modulo07";case "muelle","garaje","ship"->"orb_modulo08";
            case "m01"->"orb_marca_m01";default->"orb_modulo09";
        };
    }
    static boolean room(ServerLevel l,BlockPos o,String type,String team,boolean join){
        return room(l,o,type,team,join,null);
    }
    // Solo se abre el mamparo prefabricado del módulo vecino. La comprobación precede
    // a cualquier escritura para que la misión se pueda reintentar sin perder la carga.
    private static boolean connectionClear(ServerLevel l,BlockPos end,boolean changePlate,CompoundTag t){
        if(!l.isEmptyBlock(end)&&!l.getBlockState(end).is(Orbital.block("orb_revestido")))return blocked(t,end);
        if(!l.isEmptyBlock(end.above())&&!l.getBlockState(end.above()).is(Orbital.block("cristal_mek")))return blocked(t,end.above());
        if(changePlate){
            var p=end.above(2);
            var block=l.getBlockState(p).getBlock();
            String key=Orbital.key(block);
            if(!l.isEmptyBlock(p)&&(!key.startsWith("orb_modulo")||!Orbital.blocks.containsKey(key)||block!=Orbital.block(key)))return blocked(t,p);
        }
        return true;
    }
    private static boolean room(ServerLevel l,BlockPos o,String type,String team,boolean join,CompoundTag t){
        if(join&&!connectionClear(l,o.north(3),true,t))return false;
        boolean dome=type.equals("iss_cupula");
        if(type.equals("m01")){
            var obstruction=Airlock.obstruction(l,o);
            if(obstruction!=null)return blocked(t,obstruction);
            for(var p:List.of(o.above(4).north(2),o.offset(0,4,1)))
                if(!natural(l,p))return blocked(t,p);
            if(!landingClear(l,o,t))return false;
        }
        int zStart=join?-2:-3;
        for(int x=-2;x<=2;x++)for(int z=zStart;z<=3;z++)for(int y=-1;y<=3;y++){
            var p=o.offset(x,y,z);
            if(!natural(l,p))return blocked(t,p);
        }
        for(int x=-2;x<=2;x++)for(int z=zStart;z<=3;z++)for(int y=-1;y<=3;y++){
            var p=o.offset(x,y,z);
            boolean side=Math.abs(x)==2,end=Math.abs(z)==3;
            boolean arch=end||z==0;
            if(dome&&x<0&&Math.abs(z)<3&&(y==-1||x==-2&&y<=1))place(l,p,"cristal_mek",team);
            else if(y==-1){
                // Los umbrales y el centro conservan la guía usada por connected.
                String tile=x==0?"orb_piso_guia":side?"orb_chasis":"suelo";
                if(x==0&&Math.abs(z)==1){
                    if(l.dimension()==Orbital.MOON)tile="orb_fuste";
                    else if(type.equals("iss_centro"))tile=z==1?"orb_cubierta_frontal":"orb_fuste";
                    else if(!type.equals("ship")||z==1)tile="orb_estribo";
                }
                place(l,p,tile,team);
            }
            else if(y==3)place(l,p,side?"orb_"+(arch?"aro_":"oreja_")+(x<0?"oeste":"este"):
                   dome&&!(x==1&&Math.abs(z)==1)?"cristal_mek":arch?"casco_iss":"manta_blanca",team);
            else if(side&&end)place(l,p,"orb_montante",team);
            else if(end&&x==0)place(l,p,y==2?plate(type):y==1?"cristal_mek":"orb_revestido",team);
            else if(end)place(l,p,y==2?"orb_revestido":x>0?"orb_derecho":"orb_izquierdo",team);
            else if(side){
                String v=y==2?(x<0?"orb_borde_oeste":"orb_borde_este"):y==1&&Math.abs(z)<2?"cristal_mek":
                    "orb_revestido";
                place(l,p,v,team);
            }
            else if(!l.getBlockState(p).isAir())l.setBlock(p,Blocks.AIR.defaultBlockState(),3);
        }
        if(dome)for(int z:new int[]{-1,1})overhead(l,o.offset(1,2,z));
        else for(int z:new int[]{-2,0,2})overhead(l,o.offset(0,2,z));
        if(join)place(l,o.offset(0,2,-3),plate(type),team);
        if(l.dimension()==Orbital.MOON){
            for(int x:new int[]{-2,2})for(int z:new int[]{-2,2}){
                var foot=o.offset(x,-2,z);
                for(int y=0;y<18&&l.isEmptyBlock(foot.below(y));y++)place(l,foot.below(y),"orb_pie_lunar",team);
            }
            if(type.equals("m01")){
                // La consola mira a la esclusa. Esta pared permanece entera al ampliar.
                place(l,o.north(3).above(),"orb_revestido",team);
                place(l,o.above(4).north(2),"orb_cupula_lunar",team);
                place(l,o.offset(0,4,1),"orb_baliza_lunar",team);
                for(int s:new int[]{-1,1}){
                    place(l,o.offset(s,1,3),"orb_ventana_lunar",team);
                    place(l,o.offset(2*s,0,3),"orb_revestido",team);
                }
                Airlock.build(l,o,team);
            }
        }
        if(join)for(int y=0;y<=1;y++)l.setBlock(o.offset(0,y,-3),Blocks.AIR.defaultBlockState(),3);
        String station=switch(type){
            case "iss_centro"->"terminal_iss";case "ship"->"terminal_nave";
            case "m01"->"terminal_lunar";case "nodo_lunar"->"orb_ranura";case "huerta"->"cultivos";
            case "garaje"->"garaje_lunar";case "radio_lunar","iss_radio"->"puesto_radio";
            case "planta"->"planta_lunar";case "iss_reciclaje"->"reciclador";
            case "iss_esclusa"->"esclusa";case "iss_lab","lab_lunar"->"banco";
            case "iss_habitat","habitat_lunar"->"litera";
            case "taller_lunar"->"revision";default->"armario";
        };
        if(station.equals("armario"))station=dome?"orb_rack_aire":"orb_rack_datos";
        BlockPos stationPos=dome?o.offset(1,0,-2):type.equals("m01")?o.north(2):o.offset(-1,0,-1);
        place(l,stationPos,station,team);
        if(type.equals("m01")){
            l.setBlock(stationPos,l.getBlockState(stationPos).setValue(Orient.FACE,Direction.SOUTH),3);
            LunarFeed.install(l,stationPos,team);
            var socket=LunarFeed.corner(stationPos);
            exposeInlet(l,socket.east());
            exposeInlet(l,socket.north());
        }
        if(station.equals("litera"))place(l,stationPos.south(),"orb_pie_litera",team);
        if(station.equals("terminal_lunar")){
            var utility=o.offset(1,0,2);
            place(l,utility,"compactador",team);
            l.setBlock(utility,l.getBlockState(utility).setValue(Orient.FACE,Direction.WEST),3);
        }
        if(station.equals("terminal_nave"))place(l,o.offset(1,0,-1),"asiento",team);
        boolean lateral=l.dimension()==Orbital.MOON&&t!=null&&t.getBoolean("frontControl")&&o.equals(Book.site(t).north(19));
        if(type.equals("huerta"))for(int z:new int[]{-2,0,1,2})for(int x:new int[]{-1,1})
            place(l,lateral&&x==-1&&z==2?o.offset(1,0,-1):o.offset(x,0,z),"cultivo",team);
        else {
            if(!dome){
                place(l,o.offset(1,0,type.equals("m01")?1:2),type.equals("iss_lab")||type.equals("lab_lunar")?"orb_rack_ciencias":"orb_rack_aire",team);
                if(!type.equals("m01")&&!lateral)place(l,o.offset(-1,0,2),"orb_rack_datos",team);
            }
            String interior=switch(type){
                case "iss_centro","iss_cupula","ship"->"orb_rack_orbita";
                case "m01","nodo_lunar"->"orb_rack_terreno";
                case "iss_radio","radio_lunar"->"orb_rack_enlace";
                case "iss_reciclaje","iss_esclusa","planta"->"orb_rack_circuito";
                case "iss_lab","lab_lunar"->"orb_rack_muestras";
                case "iss_habitat","habitat_lunar"->"orb_rack_viveres";
                case "iss_nodo","muelle","garaje","taller_lunar"->"orb_ranura";
                default->"orb_rack_ciencias";
            };
            // El umbral de la primera ampliación queda libre de estantes.
            if(dome)place(l,o.offset(1,0,2),interior,team);
            else if(!interior.equals("orb_rack_terreno")&&!lateral)place(l,o.offset(-1,1,2),interior,team);
        }
        if(type.equals("iss_centro")){
            place(l,o.offset(2,0,1),"puerta_estanca",team);
            place(l,o.offset(2,1,1),"puerta_estanca",team);
        }
        return true;
    }
    private static boolean connected(Level l,BlockPos o,int side,int lane){
        boolean lunar=l.dimension()==Orbital.MOON;
        if(lane!=0&&(!lunar||lane!=-1))return false;
        if(lane==0&&lunar&&side>0&&l.getBlockState(o.south(3).above(2)).is(Orbital.block("orb_marca_m01")))
            return Airlock.sealed(l,o);
        // Los módulos de la ISS comparten un mamparo, los lunares tienen dos contiguos.
        var next=o.south(side*(lunar?7:6));
        var floor=next.below();
        if(!l.hasChunkAt(floor)||!l.getBlockState(floor).is(Orbital.block("orb_piso_guia")))return false;
        for(int step=3;step<=(lunar?4:3);step++){
            var p=o.south(side*step).east(lane);
            if(!l.hasChunkAt(p)||!l.getBlockState(p.below()).is(Orbital.block("orb_piso_guia")))return false;
            for(int x:new int[]{-1,1})for(int y=0;y<=1;y++){
                var wall=p.offset(x,y,0);
                if(!l.hasChunkAt(wall)||!l.getBlockState(wall).isCollisionShapeFullBlock(l,wall))return false;
            }
        }
        return true;
    }
    static boolean sealed(Level l,BlockPos o){
        for(int x=-2;x<=2;x++)for(int z=-3;z<=3;z++)for(int y=-1;y<=3;y++){
            if(Math.abs(x)==2||Math.abs(z)==3||y==-1||y==3){
                var p=o.offset(x,y,z);
                if(!l.hasChunkAt(p))return false;
                var state=l.getBlockState(p);
                if(state.isCollisionShapeFullBlock(l,p))continue;
                if(Math.abs(z)==3&&(y==0||y==1)&&state.isAir()&&connected(l,o,Integer.signum(z),x))continue;
                return false;
            }
        }
        return true;
    }
    static boolean inside(BlockPos p,BlockPos o){
        return Math.abs(p.getX()-o.getX())<2&&Math.abs(p.getZ()-o.getZ())<=3&&p.getY()>=o.getY()&&p.getY()<=o.getY()+2;
    }
    private static boolean panels(ServerLevel l,BlockPos origin,String team,CompoundTag t){
        Map<BlockPos,String> plan=new LinkedHashMap<>();
        for(int side:new int[]{-1,1})for(int i=3;i<=23;i++){
            int x=i*side;boolean hinge=i==6||i==15;
            plan.put(origin.offset(x,2,0),hinge?"orb_nucleo_solar":"bastidor");
            if(i>6&&i!=15)for(int y=-6;y<=6;y++)if(y!=0)plan.put(origin.offset(x,2+y,0),"orb_panel_orbital");
            if(i==5)for(int j=1;j<=5;j++)plan.put(origin.offset(x,2,j),"radiador");
        }
        for(var p:plan.keySet())if(!l.isEmptyBlock(p))return blocked(t,p);
        plan.forEach((p,k)->place(l,p,k,team));
        return true;
    }
    static boolean addISS(ServerLevel l,CompoundTag t,String k,String team){
        if(OrbitalStation.modern(t)||(k.equals("iss_centro")&&t.getInt("rooms")==0))
            return OrbitalStation.add(l,t,k,team);
        t.remove("obstruction");
        int room=t.getInt("rooms");
        var base=Book.iss(t);
        if(k.equals("iss_energia")){
            // Las alas nuevas caen entre dos centros de módulo, fuera del brazo del muelle.
            int sets=t.getInt("powerSets");
            if(!panels(l,base.south(sets==0?0:sets*24+3),team,t))return false;
            Book.inc(t,"powerSets",1);Book.inc(t,"issFE",1200000);
        }else if(k.equals("muelle")){
            var o=base.south(room*6);
            for(int i=3;i<=11;i++)if(!l.isEmptyBlock(o.east(i)))return blocked(t,o.east(i));
            if(!room(l,o,k,team,true,t))return false;
            for(int i=3;i<11;i++)place(l,o.east(i),"bastidor",team);
            place(l,o.east(11),"grua",team);Book.inc(t,"rooms",1);
        }else{
            if(!room(l,base.south(room*6),k,team,room>0,t))return false;
            Book.inc(t,"rooms",1);
            if(k.equals("iss_centro")){t.putInt("issFE",1200000);t.putBoolean("seal",true);}
            if(k.equals("iss_habitat"))Book.inc(t,"beds",1);
            if(k.equals("iss_reciclaje")){Book.inc(t,"issO2",12000);Book.inc(t,"issFilter",3600);}
        }
        t.putBoolean(k,true);
        if(t.getInt("iss")<7)Book.inc(t,"iss",1);
        return true;
    }
    static void paving(ServerLevel l,BlockPos walk,String tile,String team){
        for(int dy=0;dy<=2;dy++)if(natural(l,walk.above(dy))&&!l.isEmptyBlock(walk.above(dy)))l.setBlock(walk.above(dy),Blocks.AIR.defaultBlockState(),3);
        if(natural(l,walk.below()))place(l,walk.below(),tile,team);
        for(int j=2;j<14&&l.isEmptyBlock(walk.below(j));j++)place(l,walk.below(j),"cimiento",team);
    }
    static BlockPos buggy(BlockPos o){return o.offset(7,0,3);}
    // Despejar el enchufe a ras del suelo, sin tocar vetas, cables, construcciones
    // ni bloques que los sostengan. Si hay una obra encima se deja todo intacto.
    private static void exposeInlet(ServerLevel l,BlockPos p){
        int rise=l.getHeight(Heightmap.Types.WORLD_SURFACE,p.getX(),p.getZ())-p.getY();
        if(rise<=0||rise>3)return;
        for(int i=0;i<rise;i++){
            var s=l.getBlockState(p.above(i));
            if(!s.isAir()&&!s.is(Orbital.block("lunar_regolith"))&&!s.is(Orbital.block("lunar_megaregolith"))
                &&!s.is(Orbital.block("mare_basalt"))&&!s.is(Orbital.block("highland_anorthosite")))return;
        }
        for(int i=rise-1;i>=0;i--)l.setBlock(p.above(i),Blocks.AIR.defaultBlockState(),3);
    }
    private static boolean landingClear(ServerLevel l,BlockPos o,CompoundTag t){
        var threshold=o.south(Airlock.OUTER+1);
        for(int y=0;y<2;y++)if(!natural(l,threshold.above(y)))return blocked(t,threshold.above(y));
        if(t==null||!t.getBoolean("auto"))return true;
        var bay=buggy(o);
        for(var p:BlockPos.betweenClosed(bay.offset(-1,-1,-2),bay.offset(1,2,1)))
            if(!natural(l,p))return blocked(t,p);
        var volume=new net.minecraft.world.phys.AABB(bay.offset(-1,0,-2),bay.offset(2,3,2));
        for(var entity:l.getEntities((net.minecraft.world.entity.Entity)null,volume,
                e->e.isAlive()&&!e.isSpectator()&&(e instanceof Craft||e instanceof net.minecraft.world.entity.LivingEntity)))
            return blocked(t,entity.blockPosition());
        return true;
    }
    // Corregir sólo desniveles del suelo bajo la huella de la instalación.
    // Conservar la roca visible, el resto del relieve y cualquier obra del jugador.
    private static void grade(ServerLevel l,BlockPos feet,int height){
        for(int y=0;y<height;y++){
            var p=feet.above(y);
            if(!l.isEmptyBlock(p)&&natural(l,p))l.setBlock(p,Blocks.AIR.defaultBlockState(),3);
        }
        var soil=Orbital.block("lunar_regolith").defaultBlockState();
        for(int depth=1;depth<=14&&l.isEmptyBlock(feet.below(depth));depth++)
            l.setBlock(feet.below(depth),soil,3);
    }
    private static void entrance(ServerLevel l,BlockPos o,String team,CompoundTag t){
        // Acompañar el ancho del umbral con el mismo suelo natural de la ladera.
        for(int x=-1;x<=1;x++)grade(l,o.offset(x,0,Airlock.OUTER+1),2);
        if(!t.getBoolean("auto"))return;
        var bay=buggy(o);
        for(var feet:BlockPos.betweenClosed(bay.offset(-1,0,-2),bay.offset(1,0,1))){
            grade(l,feet,3);
            place(l,feet.below(),"orb_base_rover",team);
        }
        // Las ruedas delanteras salen a la superficie, sin chocar con el
        // escalón natural de una depresión ni añadir pavimento de servicio.
        for(var feet:BlockPos.betweenClosed(bay.offset(-1,0,2),bay.offset(1,0,3)))
            if(natural(l,feet)&&natural(l,feet.above())&&natural(l,feet.above(2)))grade(l,feet,3);
        Craft.spawn(l,team,"r01",bay);
        t.remove("auto");
    }
    private static boolean groundSolar(ServerLevel l,BlockPos o,String team,CompoundTag t){
        var battery=o.offset(-1,0,2);
        boolean installed=l.getBlockEntity(battery) instanceof Machine m&&m.kind().equals("banco_energia")&&m.team.equals(team);
        if(!installed&&!l.isEmptyBlock(battery)&&!l.getBlockState(battery).is(Orbital.block("orb_rack_datos")))return blocked(t,battery);
        // Cada ampliación prolonga las alas, sin desarmar las existentes.
        int extra=12*t.getInt("banks");
        for(int s:new int[]{-1,1})for(int i=3;i<=14;i++){
            var p=o.offset(s*(i+extra),0,-7);
            for(int y=-1;y<=2;y++)if(!natural(l,p.above(y)))return blocked(t,p.above(y));
            if(i>=5)for(int z=-2;z<=2;z++){
                var panel=p.offset(0,3,z);
                if(!natural(l,panel))return blocked(t,panel);
            }
        }
        for(int s:new int[]{-1,1}){
            for(int i=3;i<=14;i++){
                var p=o.offset(s*(i+extra),0,-7);
                grade(l,p,3);
                if(i==6||i==10||i==14){
                    place(l,p,"orb_pie_lunar",team);place(l,p.above(),"orb_pilar_solar",team);place(l,p.above(2),"orb_soporte_solar",team);
                }else place(l,p,"orb_guia_cable",team);
                if(i>=5)for(int z=-2;z<=2;z++){
                    var panel=p.offset(0,3,z);
                    if(natural(l,panel))place(l,panel,"ala_solar",team);
                }
                if(i>=5&&i!=6&&i!=10&&i!=14)place(l,p.above(2),"orb_soporte_solar",team);
            }
        }
        if(!installed)place(l,battery,"banco_energia",team);
        return true;
    }
    static boolean addLunar(ServerLevel l,CompoundTag t,String k,String team){
        t.remove("obstruction");
        var base=Book.site(t).north(12);
        if(k.equals("m01")&&t.getBoolean("camp"))return blocked(t,base);
        if(k.equals("red_lunar")){
            if(!groundSolar(l,base,team,t))return false;
            Book.inc(t,"banks",1);Book.inc(t,"baseFE",12000000);
        }else if(List.of("tractor","camion","excavadora","prospector").contains(k)){
            var pos=surface(l,base.getX()+6+t.getInt("trucks")*3,base.getZ());
            Craft.spawn(l,team,k,pos);Book.inc(t,"trucks",1);
        }else {
            int i=t.getInt("modules");
            var o=base.north(i*7);
            // Construir desde el extremo libre para dejar paso al convoy.
            if(i>0){
                var previous=base.north((i-1)*7);
                // El primer paso se desplaza un bloque al oeste del puesto de mando.
                // Las bases anteriores y los demás módulos conservan el paso central.
                boolean lateral=i==1&&t.getBoolean("frontControl");
                var end=previous.north(3).west(lateral?1:0);
                if(lateral){
                    if(!LunarFeed.expansion(l,control(t),t))return false;
                    for(int dy=0;dy<=1;dy++){
                        var p=end.above(dy);
                        if(!l.isEmptyBlock(p)&&!l.getBlockState(p).is(Orbital.block("orb_izquierdo")))return blocked(t,p);
                        if(!l.isEmptyBlock(p.south()))return blocked(t,p.south());
                    }
                    if(!l.getBlockState(end.below()).is(Orbital.block("suelo")))return blocked(t,end.below());
                }else if(!connectionClear(l,end,false,t))return false;
                if(!room(l,o,k,team,false,t))return false;
                for(var p:List.of(end,end.north())){
                    if(lateral)place(l,p.below(),"orb_piso_guia",team);
                    for(int dy=0;dy<=1;dy++)l.setBlock(p.above(dy),Blocks.AIR.defaultBlockState(),3);
                }
            }else if(!room(l,o,k,team,false,t))return false;
            Book.inc(t,"modules",1);
            if(k.equals("m01")){
                t.putBoolean("camp",true);t.putInt("baseO2",12000);t.putInt("baseFE",1200000);
                t.putBoolean("airlock",true);t.putInt("gate",0);t.putInt("gateTicks",0);
                t.putInt("filters",14400);t.putInt("water",6000);
                t.putBoolean("frontControl",true);
                // Un cable colocado antes del despliegue pudo consultar el puerto
                // mientras aún no existía la reserva del equipo. Actualizar ahora.
                if(l.getBlockEntity(control(t)) instanceof Machine desk)
                    LunarFeed.changed(desk,Direction.NORTH,-1);
                entrance(l,base,team,t);
            }
        }
        t.putBoolean(k,true);return true;
    }
}
