package ar.orbital;

import net.minecraft.core.*;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import java.util.*;

final class Frames {
    static final Map<String,LinkedHashMap<BlockPos,String>> shapes=new LinkedHashMap<>();
    static void add(String group,int x,int y,int z,String block){
        var p=new BlockPos(x,y,z);
        if(shapes.computeIfAbsent(group,k->new LinkedHashMap<>()).put(p,block)!=null)
            throw new IllegalStateException(group+" "+p);
    }
    static {
        for(int z=-7;z<=7;z++)for(int x=-7;x<=7;x++){
            int r=Math.max(Math.abs(x),Math.abs(z));
            add("base",x,-2,z,r<=4?"refractario":"estructura");
            add("base",x,-1,z,r<=4||Math.abs(z)<=2?"aire":"estructura");
            String top;
            if(r<=3)top="aire";
            else if(r==4&&(x==0||z==0||Math.abs(x)==Math.abs(z)))top="apoyo";
            else if(z==7&&x==0)top="controlador";
            else if(Math.abs(x)==7&&Math.abs(z)==7)top="baliza";
            else top="hormigon";
            add("base",x,0,z,top);
        }
        for(int x:new int[]{-8,24})for(int z:new int[]{-8,8})for(int y=0;y<61;y++)add("portico",x,y,z,"estructura");
        for(int z:new int[]{-8,8})for(int x=-8;x<=24;x++)add("portico",x,61,z,"riel");
        for(int x:new int[]{-8,24})for(int y=0;y<44;y++)add("portico",x,y,-7,"riel");
        for(int i=0;i<12;i++)add("portico",i*2-4,0,-9,"estante");
        add("portico",16,0,0,"mesa_giratoria");add("portico",16,0,2,"mesa_giratoria");
        add("portico",16,0,4,"cuna");add("portico",16,0,5,"escaner");
        add("portico",16,0,6,"grua");
        add("portico",15,0,6,"cabezal");add("portico",17,0,6,"cabezal");
        for(int y=0;y<58;y++){
            for(int x=-13;x<=-9;x++)for(int z=-2;z<=2;z++){
                boolean cx=(x==-13||x==-9),cz=Math.abs(z)==2;
                if(cx&&cz||y%4==0&&(cx||cz))add("torre",x,y,z,"estructura");
            }
            for(int z:new int[]{-1,1})add("torre",-8,y,z,"riel");
        }
        for(int z:new int[]{-2,2}){
            add("torre",-8,28,z,"brazo_torre");add("torre",-8,29,z,"almohadilla");
            add("torre",-8,20,z,"umbilical");
        }
        add("torre",-11,0,0,"grua");add("torre",-11,1,0,"cuna");
        add("torre",-11,2,0,"revision");add("torre",-11,3,0,"pasarela");
        for(int x=-3;x<=3;x++)for(int z=-3;z<=3;z++)add("linea",x,0,z,"aire");
        for(int x:new int[]{-2,2})for(int z=10;z<45;z++)add("linea",x,0,z,"riel");
        add("linea",0,0,10,"erector");add("linea",0,0,11,"adaptador_ligero");
        add("linea",0,0,12,"carro");add("linea",0,0,13,"cuna");add("linea",0,0,30,"cuna");
        add("linea",1,0,12,"cabezal");add("linea",-1,0,12,"cabezal");
        for(int x=8;x<=10;x++)for(int z=5;z<=7;z++)add("radio",x,0,z,"carcasa");
        add("radio",9,1,6,"parabola");
        add("radio",0,1,6,"escritorio");
        for(int x=-1;x<=1;x++)for(int z=-2;z<=0;z++)if(x!=0||z!=0)add("banco",x,0,z,x==0&&z==-1?"cuna":"soporte");
        // Núcleo en la cara frontal para poder conectar las tuberías y consultar la GUI.
        for(int y=-1;y<=1;y++)for(int z=-2;z<=0;z++)for(int x=-1;x<=1;x++){
            String v=Math.abs(x)==1&&Math.abs(y)==1&&z!=-1?"estructura":"revestimiento";
            if(x==0&&y==0&&z==0)continue;
            if(x==0&&y==0&&z==-1)v="controlador";
            else if(y==0&&z==-1)v="puerto_gas";
            else if(x==0&&y==0&&z==-2)v="puerto_gas";
            else if(x==0&&z==-1&&y!=0)v=y>0?"puerto_fe":"puerto_fluido";
            else if(x==1&&y==0&&z==0)v="puerto_calor";
            add("nucleo",x,y,z,v);
        }
    }
    static void place(ServerLevel level,BlockPos at,String group,BlockPos local,String key,String team){
        if(key.equals("aire"))return;
        if(key.equals("riel"))level.setBlock(at,AssemblyRail.profile(group,local),3);
        else Habitat.place(level,at,key,team);
    }
    static BlockPos axis(Machine m){
        if(!m.kind().equals("controlador"))return m.getBlockPos();
        return m.state.contains("padAxis")?BlockPos.of(m.state.getLong("padAxis")):m.getBlockPos().north(7);
    }
    // El taller crece detrás del frente de la máquina. El cohete conserva su
    // propio eje aunque se cambie de lugar o de orientación el control remoto.
    private static boolean workshop(String group){
        return group.equals("banco")||group.equals("nucleo");
    }
    static BlockPos offset(Machine m,String group,BlockPos local){
        return workshop(group)?Orient.offset(m.getBlockState(),local):local;
    }
    static boolean reactorSlot(Level level,BlockPos pos){
        for(var dir:Direction.Plane.HORIZONTAL){
            var q=pos.relative(dir);
            var state=level.getBlockState(q);
            if(state.is(Orbital.block("nucleo"))&&q.offset(Orient.offset(state,new BlockPos(0,0,-1))).equals(pos))return true;
        }
        return false;
    }
    static boolean movedSlot(Machine m,String group,BlockPos relative){
        if(!"base".equals(group)||!relative.equals(new BlockPos(0,0,7))||!m.state.contains("padAxis"))return false;
        var q=axis(m).offset(relative);
        return !m.getBlockPos().equals(q)&&(matches(m.getLevel(),q,"aire")||matches(m.getLevel(),q,"hormigon"));
    }
    // Las instalaciones previas pueden conservar sus tuberías sobre las seis tomas.
    static final Map<BlockPos,String> extensions=Map.of(
        new BlockPos(-3,0,7),"puerto_fluido",new BlockPos(-2,0,7),"puerto_fluido",
        new BlockPos(-1,0,7),"puerto_fluido",new BlockPos(1,0,7),"puerto_fe",
        new BlockPos(2,0,7),"puerto_gas",new BlockPos(3,0,7),"puerto_datos");
    // Invertir la plantilla una sola vez. El puerto puede mirar hacia cualquier
    // lado, pero debe ocupar una toma válida según la orientación del núcleo.
    record PortSlot(String core,BlockPos local,BlockPos relative){}
    private static final Map<String,List<PortSlot>> ports=new HashMap<>();
    static {
        for(var turn:Rotation.values())shapes.get("nucleo").forEach((local,key)->{
            if(key.startsWith("puerto_"))ports.computeIfAbsent(key,k->new ArrayList<>())
                .add(new PortSlot("nucleo",local,local.rotate(turn)));
        });
        extensions.forEach((local,key)->ports.computeIfAbsent(key,k->new ArrayList<>())
            .add(new PortSlot("controlador",local,local.north(7))));
    }
    static List<PortSlot> slots(String port){return ports.getOrDefault(port,List.of());}
    static boolean extension(Level l,BlockPos p,String group,BlockPos relative){
        if(!group.equals("base")||!l.hasChunkAt(p))return false;
        String type=extensions.get(relative);
        return type!=null&&l.getBlockState(p).is(Orbital.block(type));
    }
    static List<String> groups(Machine m){
        return switch(m.kind()){
            case "banco","nucleo"->List.of(m.kind());
            case "controlador"->List.of("base","radio","linea","portico","torre");
            default->List.of();
        };
    }
    static boolean matches(Level l,BlockPos p,String k){
        if(!l.hasChunkAt(p))return false;
        var state=l.getBlockState(p);
        return k.equals("aire")?state.isAir():state.is(Orbital.block(k))||
            k.equals("hormigon")&&(state.is(Orbital.block("pavimento"))||state.is(Blocks.GRAY_CONCRETE));
    }
    static String check(Machine m,String group,ServerPlayer build){
        Level l=m.getLevel();
        if(group.equals("radio")&&Frequencies.check(m).isEmpty())return "";
        BlockPos origin=axis(m);
        int added=0;
        for(var e:shapes.get(group).entrySet()){
            BlockPos p=origin.offset(offset(m,group,e.getKey()));
            String k=e.getValue();
            if(movedSlot(m,group,e.getKey()))continue;
            if(k.equals("controlador")&&group.equals("base")&&!p.equals(m.getBlockPos()))return "Liberá la posición anterior · "+p.toShortString();
            if(matches(l,p,k)||extension(l,p,group,e.getKey()))continue;
            String where=k+" · "+p.toShortString();
            if(build==null||k.equals("aire")||!l.hasChunkAt(p)||!l.getBlockState(p).isAir()||l.isOutsideBuildHeight(p))return "Revisá "+where;
            if(!build.mayBuild()||!l.mayInteract(build,p)||!l.getWorldBorder().isWithinBounds(p))return "Sin acceso · "+where;
            // Descontar el insumo solo después de colocar la pieza y validar el evento.
            ItemStack stack=ItemStack.EMPTY;
            for(ItemStack slot:build.getInventory().items)if(slot.is(Orbital.item(k))){stack=slot;break;}
            if(build.isCreative())stack=new ItemStack(Orbital.item(k));
            if(stack.isEmpty())return "Traé "+where;
            var part=k.equals("riel")?AssemblyRail.profile(group,e.getKey()):Orbital.block(k).defaultBlockState();
            if(workshop(group))part=Orient.part(m.getBlockState(),part);
            var blocked=Volumes.obstacle(k,l,p,part,build);
            if(blocked!=null)return "Despejá "+blocked.toShortString();
            if(!l.isUnobstructed(part,p,net.minecraft.world.phys.shapes.CollisionContext.empty()))return "Ocupado · "+where;
            var snap=net.minecraftforge.common.util.BlockSnapshot.create(l.dimension(),l,p);
            if(!l.setBlockAndUpdate(p,part))return "Obstrucción · "+where;
            if(net.minecraftforge.event.ForgeEventFactory.onBlockPlace(build,snap,Direction.UP)){
                snap.restore(true,true);return "Construcción denegada · "+where;
            }
            if(l.getBlockEntity(p) instanceof Machine placed){
                placed.claim(build);Volumes.install(k,l,p,placed.getBlockState());
            }
            if(!build.isCreative())stack.shrink(1);
            if(++added>=32)return "32 piezas colocadas · "+group;
        }
        return "";
    }
    static String structure(Machine m,Plans.Job job){
        if(job.frame())return check(m,"banco",null);
        if(job.mode().equals("reactor"))return check(m,"nucleo",null);
        if(job.vehicle()){
            for(String group:List.of("base",job.mode())){
                String error=check(m,group,null);if(!error.isEmpty())return error;
            }
            String link=Frequencies.check(m);
            if(!link.isEmpty())return link;
            if(job.mode().equals("portico")&&!job.id().equals("desechable"))return check(m,"torre",null);
        }
        return "";
    }
    static String clear(Machine m,boolean light){
        var l=m.getLevel();var o=axis(m);
        int r=light?1:4;
        if(o.getY()+64>=l.getMaxBuildHeight())return "Falta altura para la grúa";
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            if(x*x+z*z>(r+.5)*(r+.5))continue;
            var b=o.offset(x,1,z);
            if(!l.hasChunkAt(b)||l.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,b.getX(),b.getZ())>b.getY())
                return "Cielo obstruido · "+b.toShortString();
        }
        return "";
    }
}
