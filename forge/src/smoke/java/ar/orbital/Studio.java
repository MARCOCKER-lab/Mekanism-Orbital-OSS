package ar.orbital;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.ForgeHooksClient;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import org.lwjgl.opengl.GL11;

import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayDeque;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static java.lang.Math.*;

/** Rodaje en el mundo descartable de ClientSmoke. MEKORBITAL_STUDIO=all o una lista separada por comas. */
final class Studio {
    interface Scene {
        String name();
        int seconds();
        void start(MinecraftServer server,ServerPlayer p) throws Exception;
        // Un cuadro puede repetirse mientras se prepara el plano. Las acciones únicas
        // de la escena deben conservar su estado hasta que se reciba la respuesta.
        boolean shot(Studio studio,double seconds,float partial) throws Exception;
        // Liberar monturas locales incluso en cuadros de espera.
        default void afterRender(Studio studio) throws Exception {}
    }
    private interface Operation {void run(ServerPlayer p) throws Exception;}
    private static final int WIDTH=1280, HEIGHT=720, FPS=24;
    private static final long TIMEOUT=TimeUnit.SECONDS.toNanos(120);
    private static Studio session;
    final Minecraft mc;
    final MinecraftServer server;
    final UUID id;
    int frame;

    private final int oldFov,oldDistance;
    private final double oldScale;
    private final boolean oldBob,oldHide;
    private final CameraType oldType;
    private final boolean preview=Boolean.getBoolean("mekorbital.prueba")||"1".equals(System.getenv("MEKORBITAL_PRUEBA"));
    private final int stride=preview?12:1;
    private final ByteBuffer rgba=ByteBuffer.allocateDirect(WIDTH*HEIGHT*4);
    private final byte[] pixels=new byte[rgba.capacity()];
    private final ArrayDeque<Scene> queue=new ArrayDeque<>();
    private final AtomicInteger pending=new AtomicInteger();
    private volatile Throwable failure;
    private volatile ResourceKey<Level> destination;
    private volatile long lastFrameAt=System.nanoTime();
    private Scene scene;
    private ClientLevel world;
    private ArmorStand camera;
    private PanelScreen panel;
    private int frames,written,lastCut,settle;
    private boolean submitted,rendering,record,stopped;
    private Process encoder;
    private OutputStream pipe;
    private File temporary,target;

    private Studio(Minecraft mc,MinecraftServer server,UUID id){
        this.mc=mc;this.server=server;this.id=id;
        oldFov=mc.options.fov().get();
        oldDistance=mc.options.renderDistance().get();
        oldScale=mc.getWindow().getGuiScale();
        oldType=mc.options.getCameraType();
        oldHide=mc.options.hideGui;
        oldBob=mc.options.bobView().get();
    }

    static void run(Minecraft mc,MinecraftServer server,UUID id){
        if(session!=null)return;
        var studio=session=new Studio(mc,server,id);
        MinecraftForge.EVENT_BUS.addListener(studio::tick);
        MinecraftForge.EVENT_BUS.addListener(studio::render);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,studio::position);
        try{
            studio.select(System.getenv("MEKORBITAL_STUDIO"));
            mc.options.renderDistance().set(12);
            mc.options.bobView().set(false);
            studio.next();
        }catch(Throwable error){studio.failure=error;}
    }

    private void select(String requested){
        var scenes=new LinkedHashMap<String,Scene>();
        for(Scene s:new Scene[]{new FalconFilm(),new IssFilm(),new LunaFilm(),new DragonFilm()}){
            if(s.seconds()<=0||scenes.put(s.name(),s)!=null)throw new IllegalArgumentException("Escena inválida "+s.name());
        }
        String list=requested.trim().toLowerCase(Locale.ROOT);
        if(list.equals("all"))queue.addAll(scenes.values());
        else {
            // El amanecer es una historia independiente, fuera de la serie de vuelos.
            scenes.put("amanecer",new DawnFilm());
            for(String entry:list.split(",",-1)){
                var s=scenes.get(entry.trim());
                if(s==null||queue.contains(s))throw new IllegalArgumentException("Escena desconocida o repetida "+entry);
                queue.add(s);
            }
        }
    }

    private void next(){
        boolean reset=scene!=null;
        scene=queue.remove();
        frames=Math.multiplyExact(FPS,scene.seconds());
        frame=written=settle=0;lastCut=-1;
        world=null;camera=null;panel=null;
        player(CameraType.FIRST_PERSON,false);
        mc.options.fov().set(54);
        mc.getWindow().setGuiScale(2);
        lastFrameAt=System.nanoTime();
        System.out.println("STUDIO PREPARE "+scene.name()+" seconds="+scene.seconds()+" stride="+stride);
        submit(p->{
            server.overworld().getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,server);
            if(reset){
                p.closeContainer();
                p.stopRiding();
                if(!p.isCreative())p.setGameMode(GameType.CREATIVE);
                p.teleportTo(server.overworld(),.5,-56.99,9.5,180,3);
                p.setDeltaMovement(Vec3.ZERO);
                p.fallDistance=0;
            }
            scene.start(server,p);
        });
    }

    // La tarea usa el jugador actual del servidor, incluso después de un traslado.
    // Se descarta también el render en el que se encoló, aunque termine enseguida.
    void command(Consumer<ServerPlayer> op){submit(op::accept);}
    private void submit(Operation op){
        submitted=true;
        pending.incrementAndGet();
        server.execute(()->{
            try{
                if(failure!=null)return;
                var p=server.getPlayerList().getPlayer(id);
                if(p==null||!server.isSingleplayer()||server.getPlayerCount()!=1)
                    throw new IllegalStateException("Se requiere el mundo de rodaje local con un solo jugador");
                op.run(p);
                destination=p.level().dimension();
            }catch(Throwable error){failure=error;}
            finally{pending.decrementAndGet();}
        });
    }

    boolean cut(int second){
        if(lastCut!=second){
            System.out.println("STUDIO SHOT "+scene.name()+" "+second+"s @ "+frame);
            lastCut=second;
            settle=max(settle,6);
        }
        return settle==0;
    }
    void player(CameraType type,boolean hud){
        if(mc.getCameraEntity()!=mc.player)mc.setCameraEntity(mc.player);
        mc.options.setCameraType(type);
        mc.options.hideGui=!hud;
    }
    void panel(PanelScreen screen){panel=screen;}

    // El observador vive sólo en el cliente, sin alta en el mundo ni avatar duplicado.
    // Tanto el ojo como el objetivo se expresan en coordenadas absolutas.
    void view(double x,double y,double z,double tx,double ty,double tz){
        if(camera==null){
            camera=new ArmorStand(mc.level,x,y,z);
            camera.setNoGravity(true);
        }
        if(mc.getCameraEntity()!=camera)mc.setCameraEntity(camera);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui=true;
        float yaw=(float)toDegrees(atan2(x-tx,tz-z));
        float pitch=(float)toDegrees(atan2(y-ty,hypot(x-tx,z-tz)));
        double feet=y-camera.getEyeHeight();
        camera.setPos(x,feet,z);
        camera.xo=camera.xOld=x;camera.yo=camera.yOld=feet;camera.zo=camera.zOld=z;
        camera.setYRot(yaw);camera.yRotO=yaw;
        camera.setXRot(pitch);camera.xRotO=pitch;
        camera.yHeadRot=camera.yHeadRotO=yaw;
    }
    // Si la escena elige el exterior con F5, se conserva la posición del trípode
    // sin el retroceso automático. La cámara normal del piloto mantiene su órbita.
    private void position(ViewportEvent.ComputeCameraAngles event){
        if(!stopped&&camera!=null&&event.getCamera()==mc.gameRenderer.getMainCamera()
            &&event.getCamera().getEntity()==camera)event.getCamera().setPosition(camera.getEyePosition());
    }

    private void render(TickEvent.RenderTickEvent event){
        if(stopped||frame>=frames)return;
        try{
            if(event.phase==TickEvent.Phase.START){
                if(failure!=null)return;
                record=false;
                if(pending.get()!=0||mc.level==null||mc.player==null||mc.getOverlay()!=null||mc.screen!=null)return;
                if(destination!=null&&destination!=mc.level.dimension())return;
                destination=null;
                if(world!=mc.level){
                    world=mc.level;
                    camera=null;
                    player(CameraType.FIRST_PERSON,false);
                    settle=48;
                }
                var chunk=mc.player.chunkPosition();
                if(!world.hasChunk(chunk.x,chunk.z))return;
                mc.gui.getChat().clearMessages(false);
                mc.getToasts().clear();
                panel=null;
                submitted=false;
                rendering=true;
                boolean ready=scene.shot(this,frame/(double)FPS,event.renderTickTime);
                if(submitted)return;
                if(settle>0){settle--;return;}
                record=ready;
            }else if(rendering){
                rendering=false;
                scene.afterRender(this);
                if(!record||submitted||failure!=null)return;
                record=false;
                if(mc.level!=world||mc.screen!=null||mc.getOverlay()!=null)return;
                var buffer=mc.getMainRenderTarget();
                if(buffer.width!=WIDTH||buffer.height!=HEIGHT)throw new IOException("Framebuffer "+buffer.width+"×"+buffer.height);
                if(encoder==null)open();
                buffer.bindWrite(false);
                if(panel!=null)drawPanel();
                rgba.clear();
                GL11.glReadPixels(0,0,WIDTH,HEIGHT,GL11.GL_RGBA,GL11.GL_UNSIGNED_BYTE,rgba);
                rgba.get(pixels);
                pipe.write(pixels);
                lastFrameAt=System.nanoTime();
                written++;
                frame+=stride;
            }
        }catch(Throwable error){failure=error;}
    }

    private void drawPanel(){
        RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT,Minecraft.ON_OSX);
        var view=RenderSystem.getModelViewStack();
        view.pushPose();
        try{
            view.setIdentity();
            view.translate(0,0,1000-ForgeHooksClient.getGuiFarPlane());
            RenderSystem.applyModelViewMatrix();
            var gui=new GuiGraphics(mc,mc.renderBuffers().bufferSource());
            panel.renderWithTooltip(gui,-1,-1,0);
            gui.flush();
        }finally{
            view.popPose();
            RenderSystem.applyModelViewMatrix();
        }
    }

    private void open() throws IOException {
        String name=scene.name()+(preview?"-prueba":"-film");
        temporary=new File(mc.gameDirectory,name+".partial.mp4");
        target=new File(mc.gameDirectory,name+".mp4");
        String ffmpeg=System.getProperty("mekorbital.ffmpeg",System.getenv().getOrDefault("FFMPEG","ffmpeg"));
        encoder=new ProcessBuilder(ffmpeg,"-hide_banner","-loglevel","warning","-y","-f","rawvideo",
            "-pixel_format","rgba","-video_size",WIDTH+"x"+HEIGHT,"-framerate",""+FPS,"-i","pipe:0","-an",
            "-vf","vflip,scale=out_color_matrix=bt709:out_range=tv,format=yuv420p",
            "-c:v","libopenh264","-profile:v","high","-b:v","18M","-g","24","-threads","2",
            "-allow_skip_frames","0","-colorspace","bt709","-color_primaries","bt709","-color_trc","bt709",
            "-movflags","+faststart",temporary.getAbsolutePath()).redirectError(ProcessBuilder.Redirect.INHERIT).start();
        pipe=encoder.getOutputStream();
        // Si FFmpeg deja de leer, write() bloquea el hilo de render y los ClientTick.
        Process active=encoder;
        Thread guard=new Thread(()->{
            try{
                while(!active.waitFor(5,TimeUnit.SECONDS)){
                    if(System.nanoTime()-lastFrameAt>TIMEOUT){
                        active.destroyForcibly();
                        break;
                    }
                }
            }catch(InterruptedException ignored){Thread.currentThread().interrupt();}
        },"Orbital Studio · FFmpeg");
        guard.setDaemon(true);
        guard.start();
        System.out.println("STUDIO START "+target);
    }

    private void finish() throws IOException,InterruptedException {
        pipe.close();
        if(!encoder.waitFor(45,TimeUnit.SECONDS)||encoder.exitValue()!=0)
            throw new IOException("No se pudo finalizar "+target.getName());
        if(written*stride!=frames||temporary.length()<1024)throw new IOException("Captura incompleta");
        Files.move(temporary.toPath(),target.toPath(),StandardCopyOption.REPLACE_EXISTING);
        System.out.println("ORBITAL FILM PASSED "+target.getName()+" frames="+written+" bytes="+target.length());
        pipe=null;
        encoder=null;
    }

    private void tick(TickEvent.ClientTickEvent event){
        if(stopped||event.phase!=TickEvent.Phase.END)return;
        try{
            if(failure!=null)throw failure;
            if(frame<frames){
                if(System.nanoTime()-lastFrameAt<TIMEOUT)return;
                throw new IOException("Dos minutos sin cuadros. Pendientes="+pending.get()+" destino="+destination);
            }
            finish();
            if(!queue.isEmpty()){next();return;}
            System.out.println("ORBITAL STUDIO PASSED");
        }catch(Throwable error){
            System.err.println("ORBITAL STUDIO FAILED "+(scene==null?"selección":scene.name())+" frame="+frame);
            error.printStackTrace();
        }
        stopped=true;
        if(encoder!=null&&encoder.isAlive())encoder.destroyForcibly();
        try{
            player(oldType,!oldHide);
            mc.options.fov().set(oldFov);
            mc.options.renderDistance().set(oldDistance);
            mc.options.bobView().set(oldBob);
            mc.getWindow().setGuiScale(oldScale);
            if(mc.level!=null){mc.level.disconnect();mc.clearLevel();}
        }finally{mc.stop();}
    }
}
