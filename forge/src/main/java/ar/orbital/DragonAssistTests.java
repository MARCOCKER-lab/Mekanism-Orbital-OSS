package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import static ar.orbital.DragonAssist.*;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class DragonAssistTests {
    enum Run { AUTOMATIC, ALIGN, RETRY_DOCK, CANCEL, DISCONNECT }
    @GameTest(template="empty")
    public static void dragonAssist(GameTestHelper h){
        var orbit=h.getLevel().getServer().getLevel(Orbital.ORBIT);
        h.assertTrue(orbit!=null,"Falta la dimensión orbital");
        for(var run:Run.values()){
            var pilot=new FakePlayer(orbit,new GameProfile(UUID.randomUUID(),"DragonPilot"));
            var mate=new FakePlayer(orbit,new GameProfile(UUID.randomUUID(),"DragonMate"));
            var c=new Craft(Orbital.CRAFT.get(),orbit);
            c.getEntityData().set(Craft.TYPE,"dragon_up");
            c.getEntityData().set(Craft.NAV,Craft.APPROACH);
            c.extra.putBoolean("arrival",true);
            c.to=new Vec3(32.5,128,32.5);
            var finalPos=c.to.add(0,0,-Craft.port("dragon_up"));
            c.from=finalPos.add(0,0,-220);
            c.age=OFFER-1;
            c.setPos(finalPos.add(0,0,-14));
            try{
                h.assertTrue(pilot.startRiding(c,true)&&mate.startRiding(c,true),"Embarque de los dos tripulantes");
                var take=new Toggle(c.getId(),true);
                toggle(pilot,take);
                c.advance();
                toggle(mate,take);
                toggle(pilot,new Toggle(c.getId()+1,true));
                c.advance();
                h.assertTrue(c.getEntityData().get(Craft.DRAGON_TRIM)==0,"Se aceptó un mando sin permiso");
                if(run!=Run.AUTOMATIC)toggle(pilot,take);
                // El segundo asiento no debe mover la cápsula.
                mate.setPlayerInput(1,1,false,false);
                boolean back=false,retry=false,lock=false,released=false,restored=false;
                int elapsed=0;
                while(c.age<CONTACT&&elapsed++<820){
                    var before=c.position();
                    if(c.age==1420){
                        if(run==Run.CANCEL)toggle(pilot,new Toggle(c.getId(),false));
                        if(run==Run.DISCONNECT)pilot.stopRiding();
                    }
                    if(run==Run.ALIGN&&c.age>=1400){
                        int scan=c.getEntityData().get(Craft.DRAGON_TRIM);
                        int x=x(scan),y=y(scan);
                        pilot.setPlayerInput(Math.abs(x)>45?-Integer.signum(x):0,
                            Math.abs(y)>45?-Integer.signum(y):0,false,false);
                    }
                    c.advance();
                    int bits=c.getEntityData().get(Craft.DRAGON_TRIM);
                    int stage=stage(bits);
                    h.assertTrue(c.position().distanceTo(before)<.10,run+" · salto de posición en "+c.age);
                    h.assertTrue(Math.abs(c.getX()-c.to.x-x(bits)*.001)<.001&&Math.abs(c.getY()-c.to.y-y(bits)*.001)<.001,
                        run+" · la retícula no mide la posición en "+c.age);
                    back|=stage==BACK;
                    retry|=stage==RETRY;
                    released|=stage==RELEASED;
                    lock|=stage==CENTER;
                    if(stage==BACK&&!restored&&retreatLeft(bits)==60){
                        var saved=c.saveWithoutId(new CompoundTag());
                        c.ejectPassengers();
                        c=new Craft(Orbital.CRAFT.get(),orbit);
                        c.load(saved);
                        h.assertTrue(pilot.startRiding(c,true)&&mate.startRiding(c,true),"Restaurar pasajeros durante retroceso");
                        restored=true;
                    }
                }
                h.assertTrue(c.age==CONTACT&&c.position().distanceTo(finalPos)<.001&&mate.getVehicle()==c,
                    run+" · no se alcanzó el puerto");
                h.assertTrue((run==Run.ALIGN)==lock&&released==(run==Run.CANCEL||run==Run.DISCONNECT),
                    run+" · modo de acople incorrecto");
                h.assertTrue(back==(run==Run.RETRY_DOCK)&&back==retry&&back==restored,run+" · reintento perdido");
                h.assertTrue(elapsed==CONTACT-OFFER-1+(back?300:0),run+" · tiempo de vuelo "+elapsed);
            }finally{
                c.ejectPassengers();
                c.discard();
            }
        }
        h.succeed();
    }
}
