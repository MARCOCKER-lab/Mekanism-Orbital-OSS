package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public class FrequencyTests {
    @GameTest(template="empty")
    public static void frequency(GameTestHelper h){
        var base=Frames.shapes.get("base");
        var radio=Frames.shapes.get("radio");
        h.assertTrue("controlador".equals(base.get(new BlockPos(0,0,7))),"missing launch controller");
        for(int x:new int[]{-3,-2,-1,1,2,3})
            h.assertTrue("hormigon".equals(base.get(new BlockPos(x,0,7))),"mandatory port at "+x);
        h.assertFalse(radio.containsValue("bus_datos"),"radio still consumes cable");
        for(String old:List.of("puerto_datos","bus_datos"))
            h.assertTrue(!Catalog.featured.contains(old)&&!Catalog.searchableParts().contains(old),"obsolete part "+old);
        h.assertTrue(Plans.get("banco","puerto_datos")==null&&Plans.current("banco","puerto_datos",60)!=null,
            "retired port recipe or pending legacy order");

        // La antena excede la plantilla de 6 × 6. Usar espacio libre lejos del ensayo de lanzamiento.
        var l=h.getLevel();
        var axis=h.absolutePos(new BlockPos(0,0,-112)).atY(190);
        var team="frequency-"+UUID.randomUUID();
        var placed=new ArrayList<BlockPos>();
        try{
            place(h,placed,axis.south(7),"controlador",team);
            radio.forEach((offset,kind)->place(h,placed,axis.offset(offset),kind,team));
            var pad=(Machine)l.getBlockEntity(axis.south(7));
            var desk=(Machine)l.getBlockEntity(axis.offset(0,1,6));
            var dish=(Machine)l.getBlockEntity(axis.offset(9,1,6));
            h.assertFalse(Frequencies.check(pad).isEmpty(),"unassigned radio accepted");
            pair(h,pad,1,pad,desk,dish);
            for(var device:List.of(pad,desk,dish)){
                var saved=device.saveWithoutMetadata().copy();
                device.state.remove("frequency");
                device.load(saved);
            }
            linked(h,1,pad,desk,dish);
            desk.state.putInt("frequency",42);
            h.assertFalse(Frequencies.check(pad).isEmpty(),"different channel accepted");
            pair(h,desk,9999,pad,desk,dish);

            for(int invalid:new int[]{-1,10000}){
                h.assertFalse(Frequencies.sync(pad,null,invalid).isEmpty(),"invalid channel "+invalid);
                linked(h,9999,pad,desk,dish);
            }
            dish.team=team+"-other";
            h.assertFalse(Frequencies.check(pad).isEmpty(),"foreign antenna accepted");
            var previous=List.of(pad.state.copy(),desk.state.copy(),dish.state.copy());
            h.assertFalse(Frequencies.sync(pad,null,135).isEmpty(),"foreign antenna retuned");
            h.assertTrue(previous.equals(List.of(pad.state,desk.state,dish.state)),"partial write on rejected sync");
            dish.team=team;
            linked(h,9999,pad,desk,dish);

            energy(h,pad,desk,dish);
            l.removeBlock(dish.getBlockPos(),false);
            h.assertFalse(Frequencies.check(pad).isEmpty(),"lost antenna still connected");
            installDish(h,placed,pad.getBlockPos().east(161),team);
            h.assertFalse(Frequencies.sync(pad,null,135).isEmpty(),"out-of-range antenna accepted");
            var moved=installDish(h,placed,pad.getBlockPos().east(100),team);
            pair(h,pad,135,pad,desk,moved);
            l.removeBlock(moved.getBlockPos().below().east().south(),false);
            h.assertFalse(Frequencies.check(pad).isEmpty(),"incomplete 3x3 foundation accepted");
        }finally{
            for(int i=placed.size()-1;i>=0;i--)l.removeBlock(placed.get(i),false);
        }
        h.succeed();
    }

    private static void energy(GameTestHelper h,Machine pad,Machine desk,Machine dish){
        var level=h.getLevel();
        var net=Book.data(desk);
        var cable=dish.getCapability(ForgeCapabilities.ENERGY,Direction.EAST).orElseThrow(IllegalStateException::new);
        int cost=Frequencies.TRACK_FE;
        long now=level.getGameTime();
        desk.store.fe=800;
        h.assertFalse(Frequencies.ready(pad).isEmpty(),"unpowered radio accepted at preflight");
        h.assertTrue(cable.receiveEnergy(cost,true)==cost&&dish.store.fe==0&&!cable.canExtract(),"simulated dish charge");
        h.assertTrue(cable.receiveEnergy(cost,false)==cost&&Frequencies.ready(pad).isEmpty(),"powered antenna not ready");
        Frequencies.tick(desk);
        h.assertTrue(!dish.live&&dish.store.fe==cost&&desk.store.fe==800,"idle antenna drew power");
        pad.countdown=600;
        Frequencies.tick(desk);
        h.assertTrue(desk.live&&dish.live&&dish.store.fe==0&&desk.store.fe==800,"tracking must use the dish cable first");
        net.putInt("radioFE",cost);
        h.assertTrue(Frequencies.radio(level,desk.team,net,now)&&net.getInt("radioFE")==cost,"double charge for a single cycle");
        h.assertTrue(Frequencies.radio(level,desk.team,net,now+20)&&net.getInt("radioFE")==0,"radio backup unavailable");
        net.remove("radioPaid");
        Frequencies.tick(desk);
        h.assertTrue(!desk.live&&!dish.live,"empty antenna still tracking");
        desk.store.fe+=cost;
        Frequencies.tick(desk);
        h.assertTrue(dish.live&&desk.store.fe==800&&net.getInt("radioFE")==0,"desk reserve did not cover missing FE");
        pad.countdown=0;
        Book.get(level.getServer()).teams.remove(desk.team);
    }

    @GameTest(template="empty")
    public static void remoteRadio(GameTestHelper h){
        var l=h.getLevel();
        var player=new FakePlayer(l,new GameProfile(UUID.randomUUID(),"OrbitalRadio"));
        var team=Worlds.team(player);
        var p=h.absolutePos(new BlockPos(0,0,-112)).atY(210);
        var placed=new ArrayList<BlockPos>();
        try{
            h.assertTrue(Frequencies.RANGE==160,"unexpected radio range");
            place(h,placed,p,"controlador",team);
            var pad=(Machine)l.getBlockEntity(p);
            var dish=installDish(h,placed,p.west(160),team);
            place(h,placed,p.east(161),"escritorio",team);
            var distant=(Machine)l.getBlockEntity(p.east(161));
            h.assertTrue(Frequencies.inRange(pad,dish)&&!Frequencies.inRange(pad,distant),"range boundary");
            h.assertFalse(Frequencies.sync(pad,null,50).isEmpty(),"out-of-range desk accepted");
            var q=p.offset(60,0,80);
            place(h,placed,q,"escritorio",team);
            var desk=(Machine)l.getBlockEntity(q);
            h.assertTrue(q.distSqr(p)==10000,"100-block diagonal");
            player.setPos(Vec3.atCenterOf(q).add(0,0,2));
            for(var part:List.of(pad,desk,dish))part.claim(player);
            pair(h,desk,50,pad,desk,dish);
            for(var part:List.of(pad,desk,dish)){
                var data=part.saveWithoutMetadata().copy();
                part.state.remove("freqPad");
                part.load(data);
            }
            h.assertTrue(Frequencies.remotePad(desk,player)==pad,"remote link after save/load");
            h.assertTrue(Frequencies.remotePad(desk,null)==null,"missing operator accepted");
            player.setPos(Vec3.atCenterOf(q).add(9,0,0));
            h.assertTrue(Frequencies.remotePad(desk,player)==null,"operator away from desk");
            player.setPos(Vec3.atCenterOf(q).add(0,0,2));
            for(var part:List.of(pad,desk,dish)){
                part.team=team+"-foreign";
                h.assertTrue(Frequencies.remotePad(desk,player)==null,"foreign "+part.kind()+" accepted");
                part.team=team;
                part.owner=UUID.randomUUID();
                h.assertTrue(Frequencies.remotePad(desk,player)==null,"different personal owner on "+part.kind());
                part.owner=player.getUUID();
                part.state.putInt("frequency",51);
                h.assertTrue(Frequencies.remotePad(desk,player)==null,"mismatched channel on "+part.kind());
                part.state.putInt("frequency",50);
                for(var key:List.of("freqPad","freqDesk","freqDish")){
                    long original=part.state.getLong(key);
                    part.state.putLong(key,BlockPos.of(original).above().asLong());
                    h.assertTrue(Frequencies.remotePad(desk,player)==null,"stale "+key+" on "+part.kind());
                    part.state.putLong(key,original);
                }
            }
            h.assertTrue(Frequencies.remotePad(desk,player)==pad,"link not restored");
            l.removeBlock(q,false);
            place(h,placed,q,"escritorio",team);
            h.assertTrue(Frequencies.remotePad(desk,player)==null,"removed desk accepted");
            h.assertTrue(Frequencies.remotePad((Machine)l.getBlockEntity(q),player)==null,"replacement inherited link");
        }finally{
            for(int i=placed.size()-1;i>=0;i--)l.removeBlock(placed.get(i),false);
        }
        h.succeed();
    }

    private static void place(GameTestHelper h,List<BlockPos> placed,BlockPos pos,String kind,String team){
        var l=h.getLevel();
        l.getChunkAt(pos);
        h.assertTrue(l.isEmptyBlock(pos),"radio test space occupied at "+pos);
        placed.add(pos);
        Habitat.place(l,pos,kind,team);
    }

    private static Machine installDish(GameTestHelper h,List<BlockPos> placed,BlockPos pos,String team){
        for(int x=-1;x<=1;x++)for(int z=-1;z<=1;z++)
            place(h,placed,pos.offset(x,-1,z),"carcasa",team);
        place(h,placed,pos,"parabola",team);
        return (Machine)h.getLevel().getBlockEntity(pos);
    }

    private static void pair(GameTestHelper h,Machine source,int channel,Machine pad,Machine desk,Machine dish){
        String problem=Frequencies.sync(source,null,channel);
        h.assertTrue(problem.isEmpty(),source.kind()+" sync "+channel+" · "+problem);
        linked(h,channel,pad,desk,dish);
    }

    private static void linked(GameTestHelper h,int channel,Machine pad,Machine desk,Machine dish){
        for(var device:List.of(pad,desk,dish))
            h.assertTrue(device.state.getInt("frequency")==channel,"wrong channel on "+device.kind());
        String problem=Frequencies.check(pad);
        h.assertTrue(problem.isEmpty(),"link "+channel+" · "+problem);
    }
}
