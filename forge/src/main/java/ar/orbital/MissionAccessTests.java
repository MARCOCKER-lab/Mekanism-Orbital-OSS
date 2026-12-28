package ar.orbital;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Orbital.MOD)
@PrefixGameTestTemplate(false)
public final class MissionAccessTests {
    @GameTest(template="empty")
    public static void countdownRoles(GameTestHelper h){
        var level=h.getLevel();
        var pos=new BlockPos(2,2,2);
        h.setBlock(pos,Orbital.block("controlador"));
        var pad=(Machine)h.getBlockEntity(pos);
        String suffix=UUID.randomUUID().toString().substring(0,8);
        var pilot=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Fly"+suffix)){
            @Override public boolean isCreative(){return true;}
        };
        var mate=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Co"+suffix));
        var other=new FakePlayer(level,new GameProfile(UUID.randomUUID(),"Ext"+suffix));
        var score=level.getScoreboard();
        var group=score.addPlayerTeam("mo"+suffix);
        var book=Book.get(level.getServer());
        String team="g_"+group.getName(),demo="demo_"+UUID.randomUUID();
        int next=book.next;
        try{
            score.addPlayerToTeam(pilot.getScoreboardName(),group);
            score.addPlayerToTeam(mate.getScoreboardName(),group);
            pad.claim(pilot);
            pad.vehicle="falcon_carga";
            pad.mission="repetidor";
            pad.locked=false;
            h.assertTrue(pad.allowed(other)&&!Worlds.flightPermission(pad,other,pad.mission).isEmpty(),
                "Una consola pública permitió iniciar la misión de otro equipo");
            h.assertTrue(Worlds.flightPermission(pad,mate,pad.mission).isEmpty(),"El equipo no puede enviar la carga");
            pad.operator=pilot.getUUID();
            pad.countdown=500;
            pad.state.putLong("remoteDesk",pad.getBlockPos().east(100).asLong());
            // Los jugadores de prueba no figuran en PlayerList. Simular primero la presencia del operador.
            h.assertTrue(Worlds.holdsCountdown(pad,pilot,pilot)&&!Worlds.holdsCountdown(pad,mate,pilot),
                "Un compañero le quitó una cuenta activa al operador");
            h.assertTrue(!Worlds.flightPermission(pad,other,"abortar").isEmpty(),
                "Un tercero obtuvo el mando tras la desconexión del operador");
            h.assertTrue(Worlds.flightPermission(pad,mate,"abortar").isEmpty(),"Sin relevo tras la desconexión");
            Worlds.action(pad,mate,"abortar");
            h.assertTrue(pad.countdown==0&&!pad.state.contains("remoteDesk")&&pad.vehicle.equals("falcon_carga")
                &&!Worlds.flightPermission(pad,mate,"abortar").isEmpty(),"La cancelación no liberó el vuelo");
            pad.team=demo;
            pad.state.putBoolean("compact",true);
            book.read(demo).putBoolean("demo",true);
            h.assertTrue(Worlds.flightPermission(pad,pilot,"repetidor").isEmpty()
                &&Worlds.flightPermission(pad,pilot,"luna").isEmpty(),"El propietario no puede probar su /mek");
            h.assertTrue(!Worlds.flightPermission(pad,mate,"repetidor").isEmpty(),
                "Un compañero tomó el control de una prueba privada");
        }finally{
            score.removePlayerTeam(group);
            book.teams.remove(team);
            book.teams.remove(demo);
            book.next=next;
            book.setDirty();
            h.setBlock(pos,net.minecraft.world.level.block.Blocks.AIR);
        }
        h.succeed();
    }
}
