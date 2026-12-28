package ar.orbital;

import java.util.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;

/** Menú de proyectos por puesto de trabajo. Solo se construye en el servidor.
 * Tu clase define static void show(ProjectBoard b). Un único método por proyecto.
 * b.line("...") hasta 6 renglones superiores (aprox 54 caracteres, hover sin cortar).
 * b.action("id", "Nombre", "Consejo o coste", habilitada) devuelve true SOLO al confirmar
 * una acción disponible. Validá los requisitos y mutá únicamente en ese if. Hasta 12 acciones
 * por página, paginadas si hace falta. b.result("Listo") muestra estado inferior. No precisa
 * sincronización manual. Se solicita al abrir y cada segundo. ID ASCII <=30 sin '/'.
 * Para tics de mundo definí (si hace falta) en tu misma clase
 * static void tick(net.minecraft.server.MinecraftServer server,String team,CompoundTag t,long time)
 * que invocaré cada 20 ticks desde Worlds; indicámelo. No edites Wire, Panel o Worlds sin acordar.
 */
final class ProjectBoard {
    final Machine m;
    final ServerPlayer p;
    final CompoundTag t;
    final long time;
    final List<String> lines=new ArrayList<>();
    record Action(String id,String name,String hint,boolean enabled){}
    final List<Action> actions=new ArrayList<>();
    private final String requested;
    String message="",detail="";
    boolean used;
    ProjectBoard(Machine m,ServerPlayer p,String key){
        this.m=m;this.p=p;t=Book.data(m);time=p.server.overworld().getGameTime();requested=key;
    }
    void line(String s){if(lines.size()<6)lines.add(s);}
    boolean action(String id,String name,String hint,boolean enabled){
        if(actions.size()>=48)return false;
        actions.add(new Action(id,name,hint,enabled));
        if(!enabled||used||!id.equals(requested)||id.isBlank())return false;
        used=true;return true;
    }
    void result(String text){message=text;}
    boolean english(){return p.getLanguage().startsWith("en");}
}
