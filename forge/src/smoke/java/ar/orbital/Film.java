package ar.orbital;

import com.mojang.blaze3d.systems.RenderSystem;
import mekanism.api.Action;
import mekanism.api.AutomationType;
import mekanism.common.tile.prefab.TileEntityProgressMachine;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import static java.lang.Math.*;

/** Rodaje exclusivo de runClient -Psmoke -Pfilm. No se incluye en el mod distribuido. */
final class Film {
    private static final int WIDTH=1280, HEIGHT=720, FPS=24;
    private static final String DESTINATION="luna";
    private static final BlockPos CONTROL=new BlockPos(0,-57,7);
    private static final BlockPos ORIGIN=CONTROL.north(7), PRESS=ORIGIN.offset(8,0,9), BENCH=ORIGIN.offset(12,0,9);
    private static Film session;
    private final Minecraft mc;
    private final int oldFov;
    private final double oldScale;
    private final boolean oldBob,oldHide;
    private final CameraType oldType;
    private final boolean preview=Boolean.getBoolean("mekorbital.prueba")||"1".equals(System.getenv("MEKORBITAL_PRUEBA"));
    private final boolean recovery=Boolean.getBoolean("mekorbital.captura")||"1".equals(System.getenv("MEKORBITAL_CAPTURA"));
    private final int frames=(recovery?28:108)*FPS;
    private final int stride=preview?12:1;
    private final ByteBuffer rgba=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] frameBytes=new byte[rgba.capacity()];
    private volatile boolean ready;
    private volatile Throwable failure;
    private int frame, warmup, lastCut=-1, settle, written;
    private long lastFrameAt=System.nanoTime();
    private boolean record, done, stopped;
    private ArmorStand camera;
    private Process encoder;
    private OutputStream pipe;
    private File temporary, target;
    private CompoundTag pressStart, pressRunning, pressEnd, benchStart, radio, emptyPad, assembly, mission;
    private List<ItemStack> kit;
    private String preflight;
    private PanelScreen screen;
    private CompoundTag displayed;

    private Film(Minecraft mc){
        this.mc=mc;
        oldFov=mc.options.fov().get();
        oldBob=mc.options.bobView().get();
        oldHide=mc.options.hideGui;
        oldType=mc.options.getCameraType();
        oldScale=mc.getWindow().getGuiScale();
    }

    static void run(Minecraft mc,MinecraftServer server,UUID id){
        if(session!=null)return;
        Film film=session=new Film(mc);
        mc.options.hideGui=true;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.fov().set(54);
        mc.options.bobView().set(false);
        mc.getWindow().setGuiScale(2);
        mc.getToasts().clear();
        MinecraftForge.EVENT_BUS.addListener(film::render);
        MinecraftForge.EVENT_BUS.addListener(film::finish);
        server.execute(()->{
            try{
                film.stage(server,server.getPlayerList().getPlayer(id));
                film.ready=true;
            }catch(Throwable ex){film.failure=ex;}
        });
    }

    // Se filma en una partida desechable de Demo. Los carteles y la línea de Falcon
    // tapan los tres frentes CNC. No se modifica la plantilla de la demo jugable.
    private void stage(MinecraftServer server,ServerPlayer player){
        ServerLevel level=server.overworld();
        level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
        Demo.create(server,player,CONTROL);
        for(BlockPos p:List.of(ORIGIN.offset(-2,0,9),ORIGIN.offset(2,0,9),ORIGIN.offset(6,0,10),
                ORIGIN.offset(14,0,10),ORIGIN.offset(18,0,10)))level.removeBlock(p,false);
        for(BlockPos p:Frames.shapes.get("linea").keySet())if(p.getZ()>=10)level.removeBlock(ORIGIN.offset(p),false);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
        Machine press=(Machine)level.getBlockEntity(PRESS);
        Machine bench=(Machine)level.getBlockEntity(BENCH);
        Machine control=(Machine)level.getBlockEntity(CONTROL);
        Machine desk=(Machine)level.getBlockEntity(CONTROL.north().above());
        desk.refresh(player);
        if(recovery){
            player.teleportTo(level,.5,260,.5,180,0);
            System.out.println("FILM DEMO READY · regreso de Starship");
            return;
        }
        supply(level,5,"acero",16,false);
        supply(level,4,"osmio",8,false);
        supply(level,3,"chapa",16,true);

        // Datos de menús obtenidos en el servidor. El panel se fabrica con los
        // insumos de Demo y con el mismo ticker que en una partida normal.
        press.refresh(player);
        pressStart=press.saveWithoutMetadata();
        start(press,"panel",player);
        pressRunning=press.saveWithoutMetadata();
        int limit=press.work;
        for(int i=0;i<limit;i++)Machine.tick(level,PRESS,press.getBlockState(),press);
        if(!press.store.inventory.getStackInSlot(27).is(Orbital.item("panel")))
            throw new IllegalStateException("No salió el panel curvo");
        pressEnd=press.saveWithoutMetadata();

        loadInputs(bench,"mamparo");
        bench.refresh(player);
        benchStart=bench.saveWithoutMetadata();
        start(bench,"mamparo",player);
        limit=bench.work;
        for(int i=0;i<limit;i++)Machine.tick(level,BENCH,bench.getBlockState(),bench);
        if(!bench.store.inventory.getStackInSlot(27).is(Orbital.item("mamparo")))
            throw new IllegalStateException("No salió el mamparo");

        // Primer vuelo tripulado de Starship con Super Heavy. La demo coloca
        // al piloto junto al controlador, donde debe pasar el prevuelo.
        if(!control.vehicle.equals("pesada")||control.store.count("filtro")!=1||control.store.count("m01")!=1)
            throw new IllegalStateException("La demo lunar necesita Starship con Super Heavy, un filtro y una M-01");
        control.refresh(player);
        radio=desk.getUpdateTag().copy();
        preflight=Launch.check(control,player,DESTINATION);
        if(!preflight.isEmpty())throw new IllegalStateException("Prevuelo · "+preflight);
        mission=control.saveWithoutMetadata().copy();
        player.teleportTo(level,.5,260,.5,180,0);
        control.recipe=control.vehicle="";
        control.status="En espera";
        contribute(control,player);
        control.refresh(player);
        assembly=control.saveWithoutMetadata().copy();
        start(control,"pesada",player);
        if(control.work!=36000)throw new IllegalStateException("Duración inesperada del montaje");
        // Restaurar la nave precargada de la demo. La interpolación temporal de
        // cada plano se realiza en la copia de cliente, sin acelerar el servidor.
        control.load(mission);
        control.sync();
        System.out.println("FILM DEMO READY · panel / mamparo / pesada");
    }

    // Instantáneas de un único aporte real en la partida descartable. El menú
    // de rodaje podrá mostrar el antes y el después sin reenviar la orden.
    private void contribute(Machine control,ServerPlayer player){
        var job=Plans.get("controlador","pesada");
        var items=player.getInventory().items;
        var saved=List.copyOf(items);
        try{
            loadInputs(control,job.id());
            for(int i=0;i<items.size();i++){
                items.set(i,i<27?control.store.inventory.getStackInSlot(i):ItemStack.EMPTY);
                if(i<27)control.store.inventory.setStackInSlot(i,ItemStack.EMPTY);
            }
            kit=items.stream().map(ItemStack::copy).toList();
            emptyPad=control.saveWithoutMetadata().copy();
            int moved=control.loadInputs(player,job);
            if(moved!=job.needs().values().stream().mapToInt(Integer::intValue).sum()
                ||!control.store.missing(job.needs()).isEmpty()||items.stream().anyMatch(s->!s.isEmpty()))
                throw new IllegalStateException("Aporte incompleto · "+moved);
            control.status="Insumos listos";
            System.out.println("FILM INVENTORY PASSED · "+moved+" piezas transferidas");
        }finally{
            for(int i=0;i<items.size();i++)items.set(i,saved.get(i));
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }

    // Las CNC trabajan en tiempo real durante la panorámica. Las texturas
    // activas y el consumo de los lotes los controla More Machine.
    private static void supply(ServerLevel level,int x,String item,int count,boolean die){
        var tile=(TileEntityProgressMachine<?>)level.getBlockEntity(ORIGIN.offset(x,0,9));
        var slots=tile.getInventorySlots(null);
        var input=new ItemStack(Orbital.item(item),count);
        if(!slots.get(0).insertItem(input,Action.EXECUTE,AutomationType.EXTERNAL).isEmpty())
            throw new IllegalStateException("CNC · entrada de "+item);
        if(die&&!slots.get(1).insertItem(new ItemStack(Orbital.item("carcasa")),Action.EXECUTE,AutomationType.EXTERNAL).isEmpty())
            throw new IllegalStateException("CNC · molde de revestimiento");
        var energy=tile.getEnergyContainers(null).get(0);
        energy.insert(energy.getMaxEnergy(),Action.EXECUTE,AutomationType.EXTERNAL);
    }

    private static void start(Machine m,String id,ServerPlayer player){
        String error=m.begin(Plans.get(m.kind(),id),player);
        if(!error.isEmpty())throw new IllegalStateException(id+" · "+error);
    }
    private static void loadInputs(Machine m,String id){
        for(int i=0;i<27;i++)m.store.inventory.setStackInSlot(i,ItemStack.EMPTY);
        int slot=0;
        for(var e:Plans.get(m.kind(),id).needs().entrySet()){
            int remaining=e.getValue();
            while(remaining>0){
                ItemStack stack=new ItemStack(Orbital.item(e.getKey()));
                if(stack.isEmpty()||slot>=27)throw new IllegalStateException("Entrada de "+id+" · "+e.getKey());
                stack.setCount(min(stack.getMaxStackSize(),remaining));
                m.store.inventory.setStackInSlot(slot++,stack);
                remaining-=stack.getCount();
            }
        }
    }

    private void render(TickEvent.RenderTickEvent event){
        if(done||failure!=null||!ready)return;
        try{
            if(event.phase==TickEvent.Phase.START){
                record=false;
                if(mc.level==null||mc.player==null||mc.getOverlay()!=null||mc.screen!=null)return;
                if(!(mc.level.getBlockEntity(CONTROL) instanceof Machine control)
                    ||!(mc.level.getBlockEntity(PRESS) instanceof Machine press)
                    ||!(mc.level.getBlockEntity(BENCH) instanceof Machine bench))return;
                if(camera==null){
                    camera=new ArmorStand(mc.level,0,0,0);
                    camera.setNoGravity(true);
                    mc.setCameraEntity(camera);
                }
                mc.options.hideGui=true;
                mc.getToasts().clear();
                double seconds=frame/(double)FPS;
                if(recovery)returnShot(control,seconds,event.renderTickTime);
                else shot(control,press,bench,seconds,event.renderTickTime);
                if(++warmup<72)return;
                if(settle>0){settle--;return;}
                if(encoder==null)open();
                record=true;
            }else if(record){
                record=false;
                if(screen!=null){
                    // Al final del render ya se retiró la matriz de la interfaz.
                    // Restaurar su profundidad durante el dibujo del menú aislado.
                    RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT,Minecraft.ON_OSX);
                    var view=RenderSystem.getModelViewStack();
                    view.pushPose();
                    try{
                        view.setIdentity();
                        view.translate(0,0,1000-ForgeHooksClient.getGuiFarPlane());
                        RenderSystem.applyModelViewMatrix();
                        var gui=new GuiGraphics(mc,mc.renderBuffers().bufferSource());
                        screen.renderWithTooltip(gui,-1,-1,0);
                        gui.flush();
                    }finally{
                        view.popPose();
                        RenderSystem.applyModelViewMatrix();
                    }
                }
                capture();
                lastFrameAt=System.nanoTime();
                written++;
                frame+=stride;
                if(frame>=frames)done=true;
            }
        }catch(Throwable ex){failure=ex;}
    }

    private void finish(TickEvent.ClientTickEvent event){
        if(event.phase!=TickEvent.Phase.END||stopped)return;
        if(!done&&failure==null){
            if(System.nanoTime()-lastFrameAt<TimeUnit.SECONDS.toNanos(120))return;
            failure=new IOException("El cliente lleva dos minutos sin producir cuadros");
        }
        stopped=true;
        try{
            if(pipe!=null)pipe.close();
            if(failure!=null)throw failure;
            if(!encoder.waitFor(45,TimeUnit.SECONDS)||encoder.exitValue()!=0)
                throw new IOException("No se pudo finalizar el MP4");
            if(written*stride!=frames||temporary.length()<1024)throw new IOException("Captura incompleta");
            Files.move(temporary.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);
            System.out.println("ORBITAL FILM PASSED "+target.getName()+" frames="+written+" bytes="+target.length());
        }catch(Throwable ex){
            System.err.println("ORBITAL FILM FAILED");
            ex.printStackTrace();
        }finally{
            if(encoder!=null&&encoder.isAlive())encoder.destroyForcibly();
            mc.setCameraEntity(mc.player);
            mc.options.fov().set(oldFov);
            mc.options.bobView().set(oldBob);
            mc.options.hideGui=oldHide;
            mc.options.setCameraType(oldType);
            mc.getWindow().setGuiScale(oldScale);
            if(mc.level!=null){mc.level.disconnect();mc.clearLevel();}
            mc.stop();
        }
    }

    private void open() throws IOException {
        var buffer=mc.getMainRenderTarget();
        if(buffer.width!=WIDTH||buffer.height!=HEIGHT)throw new IOException("Framebuffer "+buffer.width+"×"+buffer.height);
        String name=(recovery?"regreso":"orbital")+(preview?"-prueba":"-film");
        temporary=new File(mc.gameDirectory,name+".partial.mp4");
        target=new File(mc.gameDirectory,name+".mp4");
        encoder=new ProcessBuilder(System.getProperty("mekorbital.ffmpeg","ffmpeg"),"-hide_banner","-loglevel","warning",
            "-y","-f","rawvideo","-pixel_format","rgba","-video_size",WIDTH+"x"+HEIGHT,"-framerate",""+FPS,
            "-i","pipe:0","-an","-vf","vflip,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p",
            "-c:v","libopenh264","-profile:v","high","-b:v","18M","-g","24","-threads","2",
            "-allow_skip_frames","0","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
            "-movflags","+faststart",temporary.getAbsolutePath()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        pipe=encoder.getOutputStream();
        System.out.println("FILM START "+target+" stride="+stride);
    }
    private void capture() throws IOException {
        mc.getMainRenderTarget().bindWrite(false);
        rgba.clear();
        GL11.glReadPixels(0,0,WIDTH,HEIGHT,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,rgba);
        rgba.get(frameBytes);
        pipe.write(frameBytes);
    }

    // Cada cambio de cámara deja reconstruir la visibilidad de los chunks.
    // No avanzan ni el montaje ni el reloj de la película en esos cuadros.
    private void cut(int second){
        if(lastCut==second)return;
        System.out.println("FILM SHOT "+second+"s @ "+frame);
        lastCut=second;
        settle=5;
        screen=null;
        displayed=null;
    }
    private static double ease(double t){return Hull.ease(t);}

    // X y Z del mundo. Las alturas se miden desde la base de la plataforma.
    // El observador existe únicamente en el cliente. No mueve el mouse ni el avatar.
    private void view(double x,double y,double z,double tx,double ty,double tz){
        float yaw=(float)toDegrees(atan2(x-tx,tz-z));
        float pitch=(float)toDegrees(atan2(y-ty,hypot(x-tx,z-tz)));
        double feet=CONTROL.getY()+y-camera.getEyeHeight();
        camera.setPos(x,feet,z);
        camera.xo=x;camera.yo=feet;camera.zo=z;
        camera.setYRot(yaw);camera.yRotO=yaw;
        camera.setXRot(pitch);camera.xRotO=pitch;
        camera.yHeadRot=camera.yHeadRotO=yaw;
    }
    private void orbit(double x,double radius,double angle,double eye,double focus){
        double a=toRadians(angle);
        view(x+sin(a)*radius,eye,.5+cos(a)*radius,x,focus,.5);
    }
    private static void work(Machine m,String id,double fraction){
        m.recipe=id;
        m.live=fraction>=0;m.paused=false;
        m.receivedAt=m.getLevel().getGameTime()+1;
        m.work=m.live?Plans.get(m.kind(),id).ticks():0;
        m.progress=max(0,min(m.work-1,(int)(fraction*m.work)));
    }
    private static void assemble(Machine m,double time){
        m.recipe="pesada";
        m.vehicle=time>=1800?"pesada":"";
        m.live=false;m.paused=false;m.countdown=0;m.flight=0;
        m.work=time<0||time>=1800?0:36000;
        m.progress=m.work==0?0:min(35999,(int)round(time*20));
        m.receivedAt=m.getLevel().getGameTime();
    }
    private void panel(Machine source,CompoundTag tag,String selection,int tab){
        if(displayed==tag)return;
        var m=new Machine(source.getBlockPos(),source.getBlockState());
        m.load(tag);
        m.setLevel(mc.level);
        var inventory=tag==emptyPad?new Inventory(mc.player):mc.player.getInventory();
        if(tag==emptyPad)for(int i=0;i<kit.size();i++)inventory.items.set(i,kit.get(i).copy());
        screen=new PanelScreen(new Panel(1,inventory,m),inventory,m.getDisplayName());
        screen.init(mc,mc.getWindow().getGuiScaledWidth(),mc.getWindow().getGuiScaledHeight());
        screen.selectTab(tab);
        if(tag==mission){
            screen.getMenu().checked=selection;
            screen.getMenu().preflight=preflight;
        }
        if(selection!=null){
            var rows=screen.rows();
            int index=rows.indexOf(selection);
            if(index<0)throw new IllegalStateException("Falta la fila "+selection);
            screen.index=index;
            // El rótulo marca la primera fila visible. Mantener el destino
            // lunar en esa posición aunque se agreguen otros recorridos.
            screen.scroll=tag==mission?min(index,max(0,rows.size()-5)):max(0,index-4);
            if(tag==mission)System.out.println("FILM MISSION "+selection+" row="+(1+index-screen.scroll));
        }
        displayed=tag;
    }

    // El reloj de Portico avanza a 20 ticks/s. El contacto de los pernos
    // ocurre en f=2200 (cuadro 336). Solo se dirige el observador, la nave
    // y los brazos siguen la animación normal del controlador del juego.
    private void returnShot(Machine m,double s,float partial){
        assemble(m,1800);
        m.mission=DESTINATION;
        m.state.putBoolean("compact",false);
        double flight=1920+s*20;
        m.flight=frame==14*FPS?2200:(int)round(flight-partial);
        if(s<7){
            // Desde el este se ven simultáneamente las dos mordazas.
            cut(0);
            double u=ease(s/7);
            view(11.9-.5*u,36.6-2.7*u,9.3-4.9*u,-4.1+1.5*u,28.8,.5);
        }else if(s<9){
            // Referencia amplia antes de entrar al detalle de la captura.
            cut(7);
            double u=(s-7)/5;
            double focus=10.7+170.3*(1-ease((flight-1800)/400))+11-15*(1-u)*(1-u);
            view(32-12*u,focus+12-5*u,57-19*u,-1,focus,.5);
        }else if(s<12){
            // Volver al eje de apertura. La nave baja entre las dos horquillas
            // sin que su casco tape la mordaza opuesta.
            cut(9);
            double u=ease((s-9)/3);
            view(19.7-2.9*u,34.2-3.3*u,.8+2.3*u,.5,29.1,.5);
        }else if(s<18){
            // Primer plano en el perno sur. La cámara queda firme durante
            // la amortiguación para que se aprecie el recorrido del carro.
            cut(12);
            double u=ease((s-12)/6);
            double focus=29.1+1.78*(1-ease((s-12)/2))-9.08*ease((flight-2250)/70);
            view(9.5-3.8*u,focus+1.45-1.3*u,13.2-2.4*u,-.15,focus,5.35);
        }else{
            // Apoyo, liberación y retirada de los brazos, con la torre en cuadro.
            cut(18);
            double u=ease((s-18)/10);
            double focus=12.8+9.08*(1-ease((flight-2250)/70))+2.25*ease((s-21.5)/3.3);
            view(19-9*u,18.2-5*u,35+1.2*u,-1.75+1.25*u,focus,.5);
        }
    }

    private void shot(Machine m,Machine press,Machine bench,double s,float partial){
        work(press,"panel",s>=12&&s<18?(s-12)/6:-1);
        work(bench,"mamparo",s>=22&&s<27?(s-22)/5:-1);
        assemble(m,s<5||s>=90?1800:-1);
        if(s>=94)m.mission=DESTINATION;
        if(s<5){
            cut(0);
            double u=ease(s/5);
            view(31-12*u,36-10*u,66-4*u,-9,26,4);
        }else if(s<12){
            cut(5);
            double u=ease((s-5)/7);
            view(5.8-2.6*u,1.45-.24*u,11.97-.11*u,5.36-1.72*u,.47,9.6);
        }else if(s<22){
            if(s<18)cut(12);
            else{
                cut(18);
                panel(press,s<19.6?pressStart:s<21.15?pressRunning:pressEnd,"panel",0);
                if(displayed==pressRunning){
                    screen.m.progress=(int)(screen.m.work*(s-19.6)/1.55);
                    screen.m.store.fe=pressRunning.getInt("fe")-screen.m.progress*Plans.get("laminador","panel").cost();
                }
            }
            double u=ease((s-12)/6);
            view(10.15-1.18*u,1.95-.3*u,13.73-.35*u,8.5,.76,9.95);
        }else if(s<32){
            if(s<27)cut(22);
            else{
                cut(27);
                panel(bench,benchStart,null,0);
                String term="mamparo".substring(0,max(0,min(7,(int)floor((s-27.7)*4)+1)));
                if(!term.equals(screen.search.getText()))screen.search.setText(term);
            }
            double u=ease((s-22)/5);
            view(14.2-2.23*u,2.88-.44*u,13.51+.25*u,12.5,1.31,8.78);
        }else if(s<34){
            cut(32);
            double u=ease((s-32)/2);
            view(-1.2+1.9*u,2.67-.36*u,11.94-.37*u,.5,1.02,7.43);
        }else if(s<35.25){
            cut(34);
            double u=ease((s-34)/1.25);
            view(16-1.2*u,6.8-.67*u,16-.45*u,9.5,4.55,6.5);
        }else if(s<37){
            cut(35);
            Machine desk=(Machine)mc.level.getBlockEntity(CONTROL.north().above());
            panel(desk,radio,null,1);
            screen.tuning=s>=36;
            view(1.5,2.3,11.5,.5,1.16,7.5);
        }else if(s<42){
            cut(37);
            panel(m,s<40.5?emptyPad:assembly,"pesada",0);
            if(s>=38.5&&s<40.5&&screen.materials==null)screen.preview(Plans.get("controlador","pesada"));
            view(1.5,2.3,11.5,.5,1.16,7.5);
        }else if(s<46){
            cut(42);
            double u=(s-42)/4;
            assemble(m,120*u);
            view(23-14*u,32-15*u,-24+10*u,2-1.5*u,.4,.5);
        }else if(s<52){
            cut(46);
            double t=5*(s-46),u=ease(t/30);
            assemble(m,240+t);
            double center=11+2.7*(1-ease((t-24)/6))+6.8*(1-ease(t/8));
            orbit(.5,20-7.5*u,75-16*u-44*ease((t-12)/12),center+6.5-3*u,center-.85);
        }else if(s<58){
            cut(52);
            double u=(s-52)/6,a=PI*u,b=a-.36;
            assemble(m,270+20*u);
            view(.5+9.85*sin(b),10.3-.55*u,.5+9.85*cos(b),.5+4.46*sin(a),8.65,.5+4.46*cos(a));
        }else if(s<63){
            cut(58);
            double u=(s-58)/5;
            assemble(m,290+10*u);
            double angle=toRadians(26-36*u),r=5.15-1.12*u;
            view(.5+r*sin(angle),30.4-5.3*ease(1.3*u),.5+r*cos(angle),
                .5+1.45*sin(angle),12.4,.5+1.45*cos(angle));
        }else if(s<66){
            cut(63);
            // Seguir la segunda unidad desde el almacén oriental. El ojo queda
            // entre la parábola y el gato diagonal, con el carro a la vista.
            double t=10*(s-63),track=ease((t-3)/17),up=ease((t-20)/7.5);
            assemble(m,510+t);
            view(10.95-4.75*track,4.55-2.04*track,2.52+2.13*track,
                 6.70-3.30*ease((t-5)/15),2.22+.87*up,-1.34+1.84*ease((t-1)/4));
        }else if(s<68){
            cut(66);
            double u=(s-66)/2;
            assemble(m,660+120*u);
            orbit(.5,15.5,18+10*u,31.7,24.3);
        }else if(s<74){
            cut(68);
            double u=(s-68)/6;
            assemble(m,780+360*u);
            orbit(16.5,29.5-1.5*u,20-40*u,16+9*u,8.5+10.9*u);
        }else if(s<79){
            cut(74);
            double u=(s-74)/5;
            assemble(m,1140+180*u);
            orbit(16.5,15.8-1.1*u,17-30*u,28.2-2*u,23.1);
        }else if(s<83){
            cut(79);
            double u=(s-79)/4;
            assemble(m,1320+240*u);
            orbit(16.5,33,164+25*u,16.8,11.1);
        }else if(s<88){
            cut(83);
            double u=(s-83)/5;
            assemble(m,1560+90*u);
            view(20-9.5*u,36-2*u,84-3*u,7.9-6.4*u,29.5+u,.5);
        }else if(s<90){
            cut(88);
            double u=s-88;
            // Encastre, retirada del aparejo y barrido de la unión ya cerrada.
            assemble(m,u<1?1650+30*u:u<1.25?1680+240*(u-1):1740+24*(u-1.25));
            orbit(.5,14+u,18+6*u,29.7-.4*u,27.5);
        }else if(s<94){
            cut(90);
            panel(m,mission,DESTINATION,1);
            view(1.5,2.3,11.5,.5,1.16,7.5);
        }else if(s<97){
            cut(94);
            double u=(s-94)/3;
            m.countdown=(int)ceil(60*(1-u));
            view(23-5*u,13-3*u,65-3*u,.5,24.3,.5);
            if(settle<=0&&frame%FPS==0)for(int side:new int[]{-1,1})for(int k=0;k<18;k++)
                mc.level.addParticle(ParticleTypes.CLOUD,true,.5+side*4,CONTROL.getY()+1.1,.5,
                    .08*side+.04*cos(k),.025+.023*sin(6*k),.087*sin(k));
        }else{
            double tick=1+20*(s-97);
            m.flight=max(1,(int)round(tick-partial));
            if(s<100){
                cut(97);
                double u=(s-97)/3;
                orbit(.5,21+3*u,-16+9*u,3.45+u,4.55);
            }else{
                cut(100);
                double u=(s-100)/8,rise=Launch.rise((int)round(tick));
                view(18+7*u,13+rise*.61,73-u,.5,23+.85*rise,.5);
            }
        }
    }
}
