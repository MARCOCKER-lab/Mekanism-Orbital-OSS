package ar.orbital;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.event.ForgeEventFactory;

final class TestPad {
    private static final Map<BlockPos,String> STARSHIP=plan(4),FALCON=plan(2);

    // La superficie exterior queda a la misma altura que los pies del jugador.
    // La cara superior del refractario queda en -1 y la de los apoyos en +1.
    private static Map<BlockPos,String> plan(int radius){
        var plan=new LinkedHashMap<BlockPos,String>();
        int r=radius+1;
        for(int x=-r;x<=r;x++)for(int z=-r;z<=r;z++){
            int d=x*x+z*z;
            if(d>(r+.5)*(r+.5))continue;
            boolean chamber=d<(radius-.5)*(radius-.5);
            boolean contact=d==radius*radius||radius==4&&Math.abs(x)==3&&Math.abs(z)==3;
            if(chamber)plan.put(new BlockPos(x,-2,z),"refractario");
            plan.put(new BlockPos(x,-1,z),chamber?"aire":"hormigon");
            plan.put(new BlockPos(x,0,z),contact?"apoyo":"aire");
        }
        plan.put(new BlockPos(0,-1,7),"hormigon");
        plan.put(new BlockPos(0,0,7),"controlador");
        return Collections.unmodifiableMap(plan);
    }

    static String check(Machine m){
        boolean falcon=m.state.getBoolean("compactFalcon");
        var net=Book.get(m.getLevel().getServer()).teams.getCompound(m.team);
        if(!m.state.getBoolean("compact")||!m.team.startsWith("demo_")||!m.kind().equals("controlador")
            ||!net.getBoolean("demo")||!net.contains("home")||net.getLong("home")!=m.getBlockPos().asLong())
            return "Esta base no pertenece a la prueba";
        if(!m.vehicle.isEmpty()&&!m.vehicle.equals(falcon?"falcon_carga":"pesada"))return "Vehículo incompatible con los apoyos";
        var o=Frames.axis(m);
        for(var e:(falcon?FALCON:STARSHIP).entrySet()){
            var q=o.offset(e.getKey());
            if(m.state.contains("padAxis")&&e.getKey().getX()==0&&e.getKey().getZ()==7)continue;
            if(!Frames.matches(m.getLevel(),q,e.getValue())){
                String key=e.getValue().equals("hormigon")?"hormigón gris claro":e.getValue();
                return (key.equals("aire")?"Despejá ":"Revisá "+key+" · ")+q.toShortString();
            }
        }
        return "";
    }

    private static CommandSyntaxException error(String why){
        return new SimpleCommandExceptionType(Component.literal("Orbital · "+why)).create();
    }

    private static boolean soil(BlockState s){
        return s.is(BlockTags.DIRT)||s.is(BlockTags.BASE_STONE_OVERWORLD)||s.is(Blocks.SAND)
            ||s.is(Blocks.RED_SAND)||s.is(Blocks.GRAVEL)||s.is(Blocks.CLAY)||s.is(Blocks.SNOW_BLOCK);
    }
    private static boolean clear(BlockState s){
        return s.isAir()||s.is(Blocks.GRASS)||s.is(Blocks.FERN)||s.is(Blocks.DEAD_BUSH);
    }
    private static boolean walkable(BlockState s){
        return clear(s)||s.is(Blocks.TALL_GRASS)||s.is(Blocks.LARGE_FERN);
    }

    // Sin construir un acceso: los dos bloques delante del control y la salida al sur
    // deben ser transitables. Un escalón natural se puede superar a pie.
    private static boolean access(ServerPlayer p,BlockPos o){
        var l=p.serverLevel();
        int y=o.getY();
        for(int z=8;z<=23;z++){
            var q=o.south(z);
            if(!l.hasChunkAt(q)||!l.getWorldBorder().isWithinBounds(q))return false;
            int ground=l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q.getX(),q.getZ());
            if(Math.abs(ground-y)>(z<=9?0:1))return false;
            y=ground;q=q.atY(y);
            var below=l.getBlockState(q.below());
            if(!soil(below)||!below.isFaceSturdy(l,q.below(),Direction.UP)
                ||!walkable(l.getBlockState(q))||!walkable(l.getBlockState(q.above())))return false;
        }
        return l.getEntities(p,new AABB(o.south(9)).expandTowards(0,1,0),e->!e.isSpectator()&&e.blocksBuilding).isEmpty();
    }

    private static boolean suitable(ServerPlayer p,BlockPos o,Map<BlockPos,String> plan){
        var l=p.serverLevel();
        if(o.getY()+64>=l.getMaxBuildHeight()||o.getY()-2<l.getMinBuildHeight()||o.getY()>p.getBlockY()+30)return false;
        for(var d:plan.keySet()){
            var q=o.offset(d);
            if(!l.hasChunkAt(q)||!l.getWorldBorder().isWithinBounds(q)||!l.mayInteract(p,q))return false;
            var old=l.getBlockState(q);
            if(old.hasBlockEntity()||!old.getFluidState().isEmpty())return false;
            if(d.getY()==0){
                if(!clear(old))return false;
            }else if(!soil(old)){
                // Se admite un desnivel de un bloque si la base sigue apoyada en suelo firme.
                if(d.getY()!=-1||!clear(old)||!soil(l.getBlockState(q.below())))return false;
            }
            if(d.getY()==0&&l.getHeight(Heightmap.Types.WORLD_SURFACE,q.getX(),q.getZ())>q.getY()+1)return false;
        }
        int r=plan==FALCON?3:5;
        var box=new AABB(o).inflate(r,0,r).expandTowards(0,1,7-r);
        return l.getEntities(p,box,e->!e.isSpectator()&&e.blocksBuilding).isEmpty()&&access(p,o);
    }

    private static BlockPos find(ServerPlayer p,Map<BlockPos,String> plan,List<Machine> nearby){
        var l=p.serverLevel();
        var center=p.blockPosition().north(9);
        // Solo chunks cargados. Separar los ejes mantiene libre el cielo de la primera nave.
        for(int r=0;r<=48;r+=4)for(int x=-r;x<=r;x+=4)for(int z=-r;z<=r;z+=4){
            if(Math.max(Math.abs(x),Math.abs(z))!=r)continue;
            var q=center.offset(x,0,z);
            if(!l.hasChunkAt(q)||!l.getWorldBorder().isWithinBounds(q))continue;
            if(nearby.stream().anyMatch(m->tooClose(Frames.axis(m),q)))continue;
            var o=q.atY(l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,q.getX(),q.getZ()));
            if(suitable(p,o,plan))return o;
        }
        return null;
    }

    private static boolean tooClose(BlockPos a,BlockPos b){
        int x=a.getX()-b.getX(),z=Math.abs(a.getZ()-b.getZ());
        int gap=Math.max(0,z-23);
        return x*x+z*z<32*32||x*x+gap*gap<22*22;
    }

    private static Machine place(ServerPlayer p,BlockPos o,Map<BlockPos,String> plan,List<BlockSnapshot> changes) throws CommandSyntaxException{
        var l=p.serverLevel();
        for(var e:plan.entrySet()){
            var q=o.offset(e.getKey());
            var next=e.getValue().equals("aire")?Blocks.AIR:Orbital.block(e.getValue());
            if(l.getBlockState(q).is(next))continue;
            changes.add(BlockSnapshot.create(l.dimension(),l,q));
            if(!l.setBlock(q,next.defaultBlockState(),Block.UPDATE_CLIENTS|Block.UPDATE_KNOWN_SHAPE|Block.UPDATE_SUPPRESS_DROPS))
                throw error("No se pudo colocar la base en "+q.toShortString());
        }
        if(ForgeEventFactory.onMultiBlockPlace(p,List.copyOf(changes),Direction.UP))throw error("Construcción denegada en esta zona");
        if(!(l.getBlockEntity(o.south(7)) instanceof Machine m)||!m.kind().equals("controlador"))
            throw error("No se pudo instalar el controlador");
        m.claim(p);
        return m;
    }

    private static List<Machine> nearby(ServerPlayer p){
        var l=p.serverLevel();var book=Book.get(p.server);
        var machines=new ArrayList<Machine>();
        for(String id:book.teams.getAllKeys()){
            var net=book.teams.getCompound(id);
            if(!net.getBoolean("demo")||!net.contains("home"))continue;
            var home=BlockPos.of(net.getLong("home"));
            if(home.atY(p.getBlockY()).distSqr(p.blockPosition())>112*112||!l.hasChunkAt(home))continue;
            if(l.getBlockEntity(home) instanceof Machine m&&m.team.equals(id)&&m.kind().equals("controlador"))machines.add(m);
        }
        machines.sort(Comparator.comparingDouble(m->m.getBlockPos().distSqr(p.blockPosition())));
        return machines;
    }

    private static boolean reusable(ServerPlayer p,Machine m,boolean falcon){
        if(!p.getUUID().equals(m.owner)||!m.locked||!m.state.getBoolean("compact")||m.state.getBoolean("compactFalcon")!=falcon
            ||m.getBlockPos().distSqr(p.blockPosition())>64*64||!p.serverLevel().mayInteract(p,m.getBlockPos())
            ||m.countdown!=0||m.flight!=0||m.service!=0||m.work!=0||m.progress!=0||m.paused||m.live||m.loop
            ||!m.vehicle.isEmpty()||m.state.getBoolean("away")||!m.state.getBoolean("delivered"))return false;
        for(Direction face:Direction.values())if(m.state.getBoolean("off"+face.ordinal()))return false;
        for(int i=0;i<m.store.inventory.getSlots();i++)if(!m.store.inventory.getStackInSlot(i).isEmpty())return false;
        for(int v:m.store.fluid)if(v!=0)return false;
        for(int v:m.store.gas)if(v!=0)return false;
        return check(m).isEmpty()&&Frames.clear(m,falcon).isEmpty()&&access(p,Frames.axis(m));
    }

    private static String mission(boolean falcon){return falcon?"repetidor":"luna";}

    // La carga se prepara en una red de prueba nueva, sin acreditar satélites,
    // señal ni hitos de exploración en esta red o en la campaña del jugador.
    private static void load(Machine m,boolean falcon,String team){
        var axis=Frames.axis(m);
        m.team=team;m.state=new CompoundTag();m.operator=null;
        if(!axis.equals(m.getBlockPos().north(7)))m.state.putLong("padAxis",axis.asLong());
        m.state.putBoolean("compact",true);m.state.putBoolean("compactFalcon",falcon);
        var net=Book.data(m);net.putBoolean("demo",true);net.putLong("home",m.getBlockPos().asLong());
        net.putLong("radioPos",m.getBlockPos().asLong());
        m.recipe=m.vehicle=falcon?"falcon_carga":"pesada";
        Launch.reserve(m,m.recipe);m.state.putUUID("vehicle",UUID.randomUUID());
        String route=mission(falcon);
        // Cada cohete lleva la reserva para la primera revisión. Conservá el saldo al reutilizar.
        m.store.fe=Math.max(m.store.fe,180000);m.store.fluid[0]=4000;
        m.store.fluid[1]=m.store.fluid[falcon?3:2]=Launch.fuel(m,route)*1000;
        m.store.gas[0]=falcon?0:6000;
        int slot=0;
        for(var part:Launch.manifest(route,net).entrySet())
            m.store.inventory.setStackInSlot(slot++,new ItemStack(Orbital.item(part.getKey()),part.getValue()));
        m.status=falcon?"Falcon 9 · repetidor listo":"Starship · lista para volar a la Luna";
    }

    static String summon(ServerPlayer p,boolean falcon) throws CommandSyntaxException{
        var l=p.serverLevel();
        if(l.dimension()!=Level.OVERWORLD)throw error("Usá el comando en la Tierra");
        if(!p.mayBuild()||p.isSpectator())throw error("Necesitás permiso para construir");
        if(p.isPassenger()||p.isSleeping())throw error("Bajá del vehículo o levantate primero");
        var near=nearby(p);
        var m=near.stream().filter(c->reusable(p,c,falcon)).findFirst().orElse(null);
        var plan=falcon?FALCON:STARSHIP;
        var o=m==null?find(p,plan,near):Frames.axis(m);
        if(o==null)throw error("Buscá terreno natural llano de "+(falcon?"7×7":"11×11")+" con cielo libre y salida a pie hacia el sur");
        var old=m==null?null:m.saveWithoutMetadata();
        var changes=new ArrayList<BlockSnapshot>();
        String team="demo_"+UUID.randomUUID();
        boolean done=false;
        try{
            if(m==null)m=place(p,o,plan,changes);
            load(m,falcon,team);
            // El piloto todavía no está junto al control. El botón de vuelo sí verifica su acceso y equipo.
            String why=Launch.check(m,falcon?p:null,mission(falcon));
            if(!why.isEmpty())throw error(why);
            m.sync();
            var spot=m.state.contains("padAxis")?m.getBlockPos().south(2):o.south(9);
            if(!l.hasChunkAt(spot)||!l.isEmptyBlock(spot)||!l.isEmptyBlock(spot.above())||
                !l.getBlockState(spot.below()).isFaceSturdy(l,spot.below(),Direction.UP))spot=o.south(9);
            p.teleportTo(l,spot.getX()+.5,spot.getY()+.05,spot.getZ()+.5,180,28);
            p.fallDistance=0;done=true;
            return (falcon?"Falcon 9 · Misión → Repetidor → Lanzar":"Starship · Misión → Volar a la Luna")+
                "\nControl en "+m.getBlockPos().toShortString()+" · "+(falcon?
                "Alejate más de 21 bloques del eje antes del encendido.":
                "Embarque automático durante la cuenta. En supervivencia, equipá un traje EVA cargado.");
        }finally{
            if(!done){
                if(m!=null&&old!=null){m.load(old);m.sync();}
                else if(m!=null&&team.equals(m.team)){
                    // La restauración del terreno desmonta el control y soltaría los insumos de prueba.
                    for(int i=0;i<m.store.inventory.getSlots();i++)m.store.inventory.setStackInSlot(i,ItemStack.EMPTY);
                }
                for(int i=changes.size()-1;i>=0;i--)changes.get(i).restore(true,true);
                var book=Book.get(p.server);
                if(book.teams.contains(team)){book.teams.remove(team);book.setDirty();}
            }
        }
    }
}
