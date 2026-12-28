package ar.orbital;
import net.minecraft.world.item.ItemStack;

import net.minecraft.client.gui.*;
import mekanism.client.gui.GuiMekanism;
import mekanism.client.gui.GuiUtils;
import mekanism.client.gui.element.GuiElement;
import mekanism.client.gui.element.GuiInsetElement;
import mekanism.client.gui.element.GuiUpArrow;
import mekanism.client.gui.element.progress.*;
import mekanism.common.inventory.container.slot.SlotOverlay;
import mekanism.client.SpecialColors;
import mekanism.client.render.MekanismRenderer;
import net.minecraft.resources.ResourceLocation;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.bar.*;
import mekanism.client.gui.element.tab.GuiEnergyTab;
import mekanism.common.MekanismLang;
import mekanism.common.util.UnitDisplayUtils.EnergyUnit;
import mekanism.common.util.text.EnergyDisplay;
import mekanism.client.gui.element.button.MekanismButton;
import mekanism.client.gui.element.slot.*;
import mekanism.client.gui.element.text.BackgroundType;
import mekanism.client.gui.element.text.GuiTextField;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import java.util.*;
import java.util.List;
import java.util.regex.Pattern;

final class PanelScreen extends GuiMekanism<Panel> {
    final Machine m;
    int tab,scroll,index;
    GuiTextField search;
    private List<String> filtered;
    String tip="";
    static final int ink=0xff262b2a,soft=0xff393f3d,sea=0xff198059,white=0xfff4f9f9,deep=0xff182d28,cyan=0xff72ffc2;
    private static final Pattern SEPARATORS=Pattern.compile("[\\p{M}\\s._·-]+");
    private static final java.text.NumberFormat NUMBER=java.text.NumberFormat.getIntegerInstance(Locale.forLanguageTag("es-AR"));
    static String number(int n){return NUMBER.format(n);}
    static String number(long n){return NUMBER.format(n);}
    static String time(int ticks){
        if(ticks<1200)return (ticks%20==0?String.valueOf(ticks/20):String.valueOf(ticks/20.0).replace('.',','))+" s";
        return ticks/1200+" min"+(ticks%1200==0?"":" "+time(ticks%1200));
    }
    private enum View { BANK, PROCESS, FLIGHT, STATION }
    private final View view;
    private final Inventory inventory;
    final SideView sides=new SideView();
    final UpgradeView upgrades=new UpgradeView();
    boolean storage,tuning;
    boolean remote;
    final StationView.Link link=new StationView.Link();
    final ProjectView projects=new ProjectView();
    public int dial=-1;
    MaterialView materials;
    private record Bounds(int x,int y,int w,int h){
        boolean contains(double px,double py){return px>=x&&px<x+w&&py>=y&&py<y+h;}
    }
    private Bounds wheel;
    private final Map<Bounds,MekanismButton> buttons=new HashMap<>();
    private final Map<Bounds,Runnable> clicks=new HashMap<>();
    private final List<GuiSlot> slots=new ArrayList<>();
    private final List<GuiElement> processElements=new ArrayList<>();
    private String[] lastPowerFrame;
    private int networkFE=-1;
    private boolean stationPower(){
        // Al abrir el depósito o configurar caras se inspecciona el bloque local.
        if(storage||sides.open||networkCapacity()<=0)return false;
        if(lastPowerFrame!=m.display){
            lastPowerFrame=m.display;
            networkFE=colony()?StationView.colonyEnergy(m.display):StationView.stationEnergy(m.display);
        }
        return networkFE>=0;
    }
    private int shownEnergy(){
        if(!stationPower())return m.store.fe;
        int forecast=colony()&&!tuning&&materials==null&&!upgrades.open?projects.forecastPower(this):-1;
        return forecast>=0?forecast:networkFE;
    }
    private boolean colony(){return m.kind().equals("terminal_lunar");}
    private int networkCapacity(){return m.state.getInt(colony()?"baseCapacity":"issCapacity");}
    private int shownCapacity(){return stationPower()?networkCapacity():m.upgrades.capacity();}
    private String powerTip(){
        return (stationPower()?(colony()?"Reserva de la colonia · ":"Red de la ISS · "):"")+
            energyValue(shownEnergy())+" / "+energyValue(shownCapacity())+" "+energyUnit();
    }
    <E extends GuiElement> E widget(E element){
        processElements.add(element);
        return addRenderableWidget(element);
    }
    <E extends GuiElement> E sideWidget(E element){return addRenderableWidget(element);}
    private int frequencyWidth(){return sides.inside()?68:87;}
    void control(int x,int y,int w,int h){
        var bounds=new Bounds(x,y,w,h);
        buttons.computeIfAbsent(bounds,key->addRenderableWidget(new MekanismButton(this,x,y,w,h,Component.empty(),()->{
            var click=clicks.get(key);
            if(click!=null)click.run();
        },null)));
    }
    private boolean compactBank(){return view==View.BANK&&tab==0&&materials==null&&!projects.visible();}
    private String bankPlan="";
    private boolean picking;
    private int family;
    private static final String[] FAMILIES={"Todo","Vuelo","ISS","Luna","Base"};
    private static final int[] FAMILY_X={7,40,78,103,136,171};
    private static int family(String id){
        return switch(id){
            case "mamparo","cofia","tanque_aux","cisterna","capsula","kit_retorno","descensor"->1;
            case "iss_centro","iss_reciclaje","iss_esclusa","iss_cupula","viga","ala","casco","telescopio"->2;
            case "m01","r01","rv01","bastidor_lunar","nodo_lunar","red_lunar","huerta","garaje","tractor"->3;
            default->4;
        };
    }
    private GuiVerticalPowerBar bankPower;
    private GuiProgress bankProgress;
    private boolean compactProcess(){return m.store.compact()&&tab==0&&materials==null&&!storage&&!projects.visible();}
    private boolean compactPress(){return m.former()&&compactProcess();}
    private Plans.Job activeJob(){
        return m.former()&&m.work==0?m.store.forming():Plans.current(m.kind(),m.recipe,m.work);
    }
    // El servidor sigue operando en FE. Mekanism recibe joules y elige la unidad del cliente al dibujar.
    private static EnergyDisplay displayEnergy(long fe){
        return EnergyDisplay.of(EnergyUnit.FORGE_ENERGY.convertFrom(fe));
    }
    static String energy(long fe){
        // Los déficits del pronóstico tienen signo. FloatingLong solo admite cantidades positivas.
        return (fe<0?"−":"")+displayEnergy(Math.abs(fe)).getTextComponent().getString();
    }
    static String energy(long stored,long capacity){
        return EnergyDisplay.of(EnergyUnit.FORGE_ENERGY.convertFrom(stored),
            EnergyUnit.FORGE_ENERGY.convertFrom(capacity)).getTextComponent().getString();
    }
    static String energyUnit(){
        return Component.translatable(EnergyUnit.getConfigured().getTranslationKey()).getString();
    }
    private static final java.text.DecimalFormat ENERGY_NUMBER=new java.text.DecimalFormat("#,##0.####",
        java.text.DecimalFormatSymbols.getInstance(Locale.forLanguageTag("es-AR")));
    // Sin prefijos ni redondeo para los umbrales exactos y las barras con la unidad en el título.
    static String energyValue(long fe){
        var unit=EnergyUnit.getConfigured();
        if(unit==EnergyUnit.FORGE_ENERGY)return number(fe);
        var value=unit.convertTo(EnergyUnit.FORGE_ENERGY.convertFrom(Math.abs(fe)));
        return (fe<0?"−":"")+ENERGY_NUMBER.format(new java.math.BigDecimal(value.toString()));
    }
    private static ResourceLocation art(String name){return new ResourceLocation("mekanism","gui/"+name+".png");}
    private void tabs(){
        addRenderableWidget(new GuiEnergyTab(this,()->{
            var j=BoosterShop.job(m,activeJob());
            int cost=m.live&&m.work>0&&j!=null?m.upgrades.cost(j):0;
            return List.of(MekanismLang.USING.translate(displayEnergy(cost)),
                MekanismLang.NEEDED.translate(displayEnergy(Math.max(0,shownCapacity()-shownEnergy()))));
        })).move(0,imageHeight-166);
        boolean inside=getLeft()<26;
        if(compactBank())sideWidget(new GuiInsetElement<Void>(art("button/auto_toggle"),this,null,-26,34,26,18,true){
            @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_CONFIGURATION);}
            @Override public void onClick(double x,double y,int b){if(b==0)send("loop");}
            @Override public void renderToolTip(GuiGraphics g,int x,int y){
                displayTooltips(g,x,y,Component.literal("Repetir el último lote · "+(m.loop?"Sí":"No")));
            }
        });
        if(compactProcess()&&m.kind().equals("nucleo"))sideWidget(new GuiInsetElement<Void>(art("button/inventory"),this,null,-26,34,26,18,true){
            @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_CONFIGURATION);}
            @Override public void onClick(double x,double y,int b){if(b==0&&menu.getCarried().isEmpty())selectTab(2);}
            @Override public void renderToolTip(GuiGraphics g,int x,int y){displayTooltips(g,x,y,Component.literal("Construir reactor"));}
        });
        int right=inside?221:imageWidth;
        if(m.redstoneControl())sideWidget(new GuiInsetElement<Void>(art("redstone_control_disabled"),this,null,right,
                inside?0:imageHeight-29,26,18,false){
            @Override protected ResourceLocation getOverlay(){
                return art("redstone_control_"+switch(m.store.redstone){case 1->"high";case 2->"low";default->"disabled";});
            }
            @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_REDSTONE_CONTROL);}
            @Override public void onClick(double x,double y,int button){send(button==1?"rs-":"rs+");}
            @Override public void renderToolTip(GuiGraphics g,int x,int y){
                String mode=switch(m.store.redstone){case 1->"Señal alta";case 2->"Señal baja";default->"Desactivado";};
                displayTooltips(g,x,y,Component.literal("Control de redstone · "+mode));
            }
        });
        sideWidget(new GuiInsetElement<Void>(art("public"),this,null,inside?192:right,inside?0:34,26,18,false){
            @Override protected ResourceLocation getOverlay(){return art(m.locked?"private":"public");}
            @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_SECURITY);}
            @Override public void onClick(double x,double y,int b){if(b==0)send("lock");}
            @Override public void renderToolTip(GuiGraphics g,int x,int y){
                displayTooltips(g,x,y,Component.literal(m.locked?"Acceso restringido":"Acceso público"));
            }
        });
        if(!m.store.compact()&&view!=View.BANK)sideWidget(new GuiInsetElement<Void>(art("button/inventory"),this,null,inside?163:-26,inside?0:62,26,18,!inside){
            @Override protected void colorTab(GuiGraphics g){MekanismRenderer.color(g,SpecialColors.TAB_CONFIGURATION);}
            @Override public void onClick(double x,double y,int b){
                if(b!=0||!menu.getCarried().isEmpty()||remote)return;
                if(storage)storage=false;else{upgrades.close();openStorage();}
            }
            @Override public void renderToolTip(GuiGraphics g,int x,int y){
                displayTooltips(g,x,y,Component.literal(storage?"Volver":"Entradas y salidas"));
            }
        });
    }
    @Override protected void addGuiElements(){
        dynamicSlots=false;
        buttons.clear();slots.clear();processElements.clear();clicks.clear();
        super.addGuiElements();
        for(var slot:menu.slots){
            if(slot==menu.upgradeInput||slot==menu.upgradeOutput)continue;
            SlotType style=slot.index>=27&&slot.index<36?SlotType.OUTPUT:SlotType.NORMAL;
            if(view==View.BANK&&slot.index<27)style=SlotType.INPUT;
            if(m.store.compact())style=switch(slot.index){case 0->SlotType.INPUT;case 1->SlotType.EXTRA;case 72->SlotType.POWER;default->style;};
            var frame=new GuiSlot(style,this,slot.x-1,slot.y-1);
            if(style==SlotType.POWER)frame.with(SlotOverlay.POWER);
            slots.add(addElement(frame));
        }
        GuiBar.IBarInfoHandler bar=new GuiBar.IBarInfoHandler(){
            public double getLevel(){return Math.min(1,shownEnergy()/(double)Math.max(1,shownCapacity()));}
            public Component getTooltip(){return Component.literal(powerTip());}
        };
        tabs();
        sides.init(this);
        upgrades.init(this);
        if(compactBank()){
            bankPower=addRenderableWidget(new GuiVerticalPowerBar(this,bar,179,16,109));
            bankProgress=addRenderableWidget(new GuiProgress((IProgressInfoHandler)()->m.work>0?(double)m.progress/m.work:0,ProgressType.BAR,this,121,104));
            initBank();
            return;
        }
        if(compactPress()){
            addRenderableWidget(new GuiVerticalPowerBar(this,bar,164,15));
            addRenderableWidget(new GuiUpArrow(this,68,38));
            addRenderableWidget(new GuiProgress((IProgressInfoHandler)()->m.work>0?(double)m.progress/m.work:0,ProgressType.BAR,this,86,38));
            return;
        }
        if(compactProcess()){
            addRenderableWidget(new GuiVerticalPowerBar(this,bar,164,15));
            CompactMachines.init(this);
            return;
        }
        if(getLeft()>=26)addRenderableWidget(new GuiHorizontalPowerBar(this,bar,129,17,64));
        control(253,5,56,16);
        control(220,121,61,16);
        if(m.former())return;
        projects.init(this);
        if(view==View.FLIGHT||m.kind().equals("escritorio")){
            control(39,5,frequencyWidth(),16);
            FrequencyView.init(this);
        }
        if(view!=View.STATION)MaterialView.init(this);
        if(!Frames.groups(m).isEmpty()){
            for(int i=0;i<BoosterView.groups(m).size();i++)control(8,64+21*i,111,19);
            control(123,192,186,22);
            if(view==View.FLIGHT)control(8,192,111,22);
        }
        switch(view){
            case BANK->control(8,26,115,16);
            case FLIGHT->{
                control(8,26,98,15);control(110,26,98,15);control(212,26,97,15);
                FlightView.init(this);
            }
            case STATION->StationView.init(this);
            case PROCESS->{
                if(m.kind().equals("nucleo")){control(8,26,57,15);control(68,26,57,15);}
                if(!m.store.compact())ProcessView.init(this);
            }
        }
    }
    private void initBank(){
        search=addRenderableWidget(new GuiTextField(this,7,16,123,16){
            @Override public void drawBackground(GuiGraphics g,int x,int y,float partial){
                super.drawBackground(g,x,y,partial);
                if(getText().isEmpty()&&!isTextFieldFocused())
                    g.drawString(getFont(),"Buscar pieza",getRelativeX()+4,getRelativeY()+4,0xffaebfba,false);
            }
        });
        search.setBackground(BackgroundType.DIGITAL);
        search.setTextColor(cyan);
        search.setMaxLength(48);
        search.setEnterHandler(()->{if(!filtered.isEmpty())choose(index);});
        search.setResponder(this::filter);
        filter(search.getText());
        if(!bankPlan.isEmpty())index=Math.max(0,filtered.indexOf(bankPlan));
        control(7,16,123,16);control(133,16,36,16);
        control(7,100,51,18);control(61,100,53,18);
        for(int n=0;n<FAMILIES.length;n++)control(FAMILY_X[n],35,FAMILY_X[n+1]-FAMILY_X[n]-2,14);
        control(173,51,15,15);control(173,127,15,15);
    }
    static final Map<String,String> actions=new HashMap<>();
    static {
        String[] a={"base=Plataforma","radio=Red local","portico=Pórtico","torre=Torre","linea=Línea Falcon","banco=Bastidor","nucleo=Reactor",
        "repetidor=Repetidor","abortar=ABORTAR","crew=Embarcar · Dragon","robot=Enviar RV-01",
        "luna=Tierra → Luna","regreso_directo=Luna → Tierra",
        "pesada=Starship","reapilar=Reapilar etapas","falcon_carga=Falcon de carga","falcon_dragon=Falcon con Dragon",
        "reposicion_a=Reponer Super Heavy","reposicion_b=Reponer Starship","estreno_dragon=Integrar Dragon","revuelo_carga=Reutilizar · carga","revuelo_dragon=Reutilizar · Dragon","enlace=Estado del enlace","muestra1=RV-01 · planicie","muestra2=RV-01 · borde","muestra3=RV-01 · sombra","informe=Validar informe","mapa=Historial del rover","observar=Telescopio","imagen=Vista cenital","pulso=Pulso de luz","espectro=Espectro de radio",
        "volver_tierra=Regresar en Dragon","activar_l01=Desplegar L-01","volver_iss=Regreso a ISS","descender=Descender en cápsula",
        "ascenso=Ascender a Starship","desplegar=Desplegar M-01","descargar=Descargar módulo","analizar=Analizar 3 muestras","cimientos=Instalar cimientos",
        "ensayo=Ensayo de autonomía","independizar=Certificar colonia","desacoplar=Retirar M-01","avisar=Transmitir a Tierra","plantar=Instalar bandeja","recargar=Cargar flota",
        "ruta=Marcar ruta","extraer=Extraer y descargar","revisar=Revisión del hábitat","agua_lunar_mb=Agua de hielo","metanacion=Metanación"};
        for(String line:a){String[] e=line.split("=");actions.put(e[0],e[1]);}
    }
    PanelScreen(Panel menu,Inventory inv,Component title){
        super(menu,inv,title);m=menu.machine;imageWidth=m.store.compact()?176:316;imageHeight=m.store.compact()?166:224;
        inventory=inv;
        view=switch(m.kind()){
            case "banco"->View.BANK;
            case "controlador"->View.FLIGHT;
            default->Plans.jobs(m.kind()).isEmpty()?View.STATION:View.PROCESS;
        };
        tab=view==View.STATION||!m.vehicle.isEmpty()||m.state.getBoolean("compact")||m.state.getBoolean("away")?1:0;
    }
    void openStorage(){
        if(search!=null)search.setFocused(false);
        sides.close();
        materials=null;
        tuning=false;
        if(view==View.BANK){picking=false;tab=0;storage=false;}else storage=true;
    }
    private boolean frequencyControl(){
        return (view==View.FLIGHT||m.kind().equals("escritorio"))&&!m.state.getBoolean("compact");
    }
    void preview(Plans.Job job){
        if(search!=null)search.setFocused(false);
        sides.close();
        materials=new MaterialView(job,inventory);
        tuning=false;
    }
    void scrollZone(int x,int y,int w,int h){wheel=new Bounds(x,y,w,h);}
    void icon(GuiGraphics g,String key,int count,int x,int y){
        var stack=new ItemStack(Orbital.item(key));
        g.renderItem(stack,leftPos+x,topPos+y);
        if(count>1)g.renderItemDecorations(font,stack,leftPos+x,topPos+y,""+count);
    }
    void send(String k){Wire.CHANNEL.sendToServer(new Wire.Press(menu.containerId,k));}
    void rect(GuiGraphics g,int x,int y,int w,int h,int c){g.fill(leftPos+x,topPos+y,leftPos+x+w,topPos+y+h,c);}
    void panel(GuiGraphics g,int x,int y,int w,int h){
        GuiUtils.renderBackgroundTexture(g,GuiInnerScreen.SCREEN,GuiInnerScreen.SCREEN_SIZE,GuiInnerScreen.SCREEN_SIZE,
                leftPos+x,topPos+y,w,h,256,256);
    }
    void word(GuiGraphics g,String text,int x,int y,int w,int color){
        if(font.width(text)>w){
            if(over(x,y-1,w,11))tip=text;
            text=font.plainSubstrByWidth(text,w-font.width("…"))+"…";
        }
        g.drawString(font,text,leftPos+x,topPos+y,color,false);
    }
    int mx,my;
    boolean over(int x,int y,int w,int h){return mx>=x&&mx<x+w&&my>=y&&my<y+h;}
    void button(GuiGraphics g,String s,int x,int y,int w,int h,boolean active,Runnable cb){
        boolean hov=over(x,y,w,h);
        var bounds=new Bounds(x,y,w,h);
        clicks.put(bounds,cb);
        var b=buttons.get(bounds);
        if(b!=null){
            // El borde DIGITAL de Mekanism tiene el centro transparente.
            if(active)rect(g,x,y,w,h,deep);
            b.visible=true;b.setButtonBackground(active?GuiElement.ButtonBackground.DIGITAL:GuiElement.ButtonBackground.DEFAULT);
            int color=active?(hov?white:cyan):hov?deep:white;
            b.setMessage(Component.literal(s).withStyle(style->style.withColor(color&0xffffff)));
        }
        if(hov&&font.width(s)>w-4)tip=s;
    }
    String label(String key){
        if(key.equals("torre_mk2"))return BoosterView.label();
        if(tab!=0&&actions.containsKey(key))return actions.get(key);
        return recipeName(key);
    }
    String recipeName(String key){
        if(Orbital.items.containsKey(key))return Orbital.item(key).getDescription().getString();
        return actions.getOrDefault(key,key);
    }
    static String normalized(String name){
        return SEPARATORS.matcher(java.text.Normalizer.normalize(name.toLowerCase(Locale.ROOT),java.text.Normalizer.Form.NFD)).replaceAll("");
    }
    private void choose(int i){
        if(i<0||i>=filtered.size())return;
        index=i;bankPlan=filtered.get(i);
        picking=false;
        search.setFocused(false);
    }
    void closePlans(){picking=false;if(search!=null)search.setFocused(false);}
    private void openPlans(){
        picking=true;family=0;
        search.setText("");
        filter("");
        if(!bankPlan.isBlank())index=Math.max(0,filtered.indexOf(bankPlan));
        scroll=index/5*5;
        search.setVisible(true);search.visible=true;search.setFocused(true);
    }
    private void filter(String text){
        String query=normalized(text).replace("mekorbital:","");
        filtered=Plans.jobs(m.kind()).stream().map(Plans.Job::id)
            .filter(k->family==0||family(k)==family)
            .filter(k->query.isEmpty()||normalized(k).contains(query)||normalized(recipeName(k)).contains(query)).toList();
        if(tab==0)index=scroll=0;
    }
    private boolean available(String k){
        // Al iniciar se reservan las etapas. Mantener su fila hasta que termine el montaje.
        if(m.work>0&&k.equals(m.recipe))return true;
        return switch(k){
            case "pesada"->!m.state.getBoolean("soloB")&&!m.state.getBoolean("soloA")&&!m.state.getBoolean("pair");
            case "reapilar"->m.state.getBoolean("pair");
            case "reposicion_b"->m.state.getBoolean("soloA");
            case "reposicion_a"->m.state.getBoolean("soloB");
            case "falcon_carga","falcon_dragon"->!m.state.getBoolean("first");
            case "revuelo_carga","estreno_dragon"->m.state.getBoolean("first");
            case "revuelo_dragon"->m.state.getBoolean("first")&&m.state.getBoolean("returned");
            default->true;
        };
    }
    private List<String> lastJobs=List.of();
    List<String> rows(){
        if(remote)return link.options();
        if(tab!=0)return tab==1?Worlds.actions(m):BoosterView.groups(m);
        if(filtered!=null)return filtered;
        var stream=Plans.jobs(m.kind()).stream().map(Plans.Job::id).filter(this::available);
        if(m.state.getBoolean("soloB"))stream=stream.sorted(Comparator.comparingInt(k->k.equals("reposicion_a")?0:1));
        if(m.state.getBoolean("pair"))stream=stream.sorted(Comparator.comparingInt(k->k.equals("reapilar")?0:1));
        var jobs=stream.toList();
        if(!jobs.equals(lastJobs)&&index>=0&&index<lastJobs.size()){
            index=Math.max(0,jobs.indexOf(lastJobs.get(index)));
            scroll=Math.max(0,Math.min(jobs.size()-5,Math.min(index,Math.max(scroll,index-4))));
        }
        lastJobs=jobs;
        return jobs;
    }
    void selectTab(int t){
        if(t==tab)return;
        if(search!=null)search.setFocused(false);
        tab=t;scroll=0;index=0;picking=false;
    }
    void move(int n){
        int size=rows().size();
        scroll=Math.max(0,Math.min(Math.max(0,size-5),scroll+n));
        int selected=Math.max(scroll,Math.min(index,scroll+4));

        index=selected;
    }
    String status(){
        if(m.status.equals("Fabricando · "+m.recipe))return "Fabricando · "+recipeName(m.recipe);
        if(m.status.startsWith("Falta ")&&m.status.contains(" × ")){
            int start=m.status.indexOf(" × ")+3;
            String key=m.status.substring(start);
            if(Orbital.items.containsKey(key)||Plans.raw.containsKey(key)||key.equals("luz"))
                return m.status.substring(0,start)+Orbital.item(key).getDescription().getString();
        }
        return m.status;
    }
    private int inInventory(String key){
        var item=Orbital.item(key);
        int n=0;
        // El inventario principal incluye la barra rápida y excluye el equipo puesto.
        for(var stack:inventory.items)if(stack.is(item)&&Stores.material(stack))n+=stack.getCount();
        return n;
    }
    private ItemStack output(){
        for(int i=27;i<36;i++){
            var stack=m.store.inventory.getStackInSlot(i);
            if(!stack.isEmpty())return stack;
        }
        return ItemStack.EMPTY;
    }
    private void bank(GuiGraphics g){
        String name="Banco de integración";
        word(g,name,(194-font.width(name))/2,5,180,ink);
        boolean running=m.work>0;
        if(bankPlan.isEmpty()&&Plans.get("banco",m.recipe)!=null)bankPlan=m.recipe;
        var job=Plans.get("banco",running?m.recipe:bankPlan);
        button(g,picking?"Cerrar":"Obra",133,16,36,16,false,()->{
            if(picking){picking=false;search.setFocused(false);}else selectTab(2);
        });
        bankPower.visible=bankProgress.visible=!picking;
        menu.bankInputs=job==null?0:job.needs().size();
        if(picking){
            for(int n=0;n<FAMILIES.length;n++){
                int category=n;
                button(g,FAMILIES[n],FAMILY_X[n],35,FAMILY_X[n+1]-FAMILY_X[n]-2,14,n==family,()->{
                    family=category;filter(search.getText());
                });
            }
            int total=filtered.size();
            panel(g,7,51,163,92);
            if(total==0)word(g,"Sin coincidencias",16,84,140,white);
            int focus=index;
            for(int i=0;i<5&&scroll+i<total;i++){
                int k=scroll+i,y=52+i*18;
                var j=Plans.get("banco",filtered.get(k));
                boolean hover=over(8,y,161,18);
                if(hover)focus=k;
                if(hover||k==index)rect(g,8,y,161,18,hover?0xff245346:0xff17342c);
                else if(i%2==1)rect(g,8,y,161,18,0xff222323);
                icon(g,j.id(),j.count(),9,y+1);
                String label=recipeName(j.id());
                word(g,label,28,y+5,139,hover||k==index?cyan:white);
                if(hover&&font.width(label)>138)tip=label;
            }
            if(scroll>0)button(g,"▲",173,51,15,15,false,()->{scroll-=5;index=scroll;});
            if(scroll+5<total)button(g,"▼",173,127,15,15,false,()->{scroll+=5;index=scroll;});
            if(total>0){
                String page=(scroll/5+1)+"/"+((total+4)/5);
                word(g,page,180-font.width(page)/2,92,20,soft);
                var j=Plans.get("banco",filtered.get(Math.min(focus,total-1)));
                String duration=time(m.upgrades.ticks(j));
                word(g,j.frame()?"Requiere bastidor":"Sin bastidor",8,148,116,ink);
                word(g,duration,169-font.width(duration),148,55,ink);
                int i=0;
                panel(g,7,160,163,54);
                for(var part:j.needs().entrySet()){
                    int x=8+(i%9)*18,y=161+(i/9)*18;i++;
                    icon(g,part.getKey(),part.getValue(),x,y);
                    if(over(x,y,17,17))tip=part.getValue()+" × "+new ItemStack(Orbital.item(part.getKey())).getHoverName().getString()+sourceHint(part.getKey());
                }
            }
            return;
        }else{
            String plan=job==null?"Elegir plano":recipeName(job.id());
            String shortName=font.width(plan)>101?font.plainSubstrByWidth(plan,95)+"…":plan;
            button(g,shortName+" ▾",7,16,123,16,true,()->{if(!running)openPlans();});
            if(over(7,16,123,16))tip=running?status():plan+"\nBuscar otro plano";
            if(job==null){
                panel(g,8,48,161,30);
                word(g,"Seleccioná un plano",17,53,148,cyan);
                word(g,"para ver sus materiales",17,65,148,white);
            }else if(!running){
                int i=0;
                for(var part:job.needs().entrySet()){
                    int miss=part.getValue()-m.store.count(part.getKey());
                    if(miss<=0)continue;
                    while(i<27&&menu.getSlot(i).hasItem())i++;
                    if(i>=27)break;
                    slots.get(i).visible=false;
                    var ghost=menu.getSlot(i++);
                    int x=ghost.x,y=ghost.y;
                    menu.bankInputs=Math.max(i,menu.bankInputs);
                    rect(g,x-1,y-1,18,18,0xff8b4242);
                    rect(g,x,y,16,16,0xff8b8b8b);
                    icon(g,part.getKey(),miss,x,y);
                    rect(g,x,y,16,16,0x70868686);
                    if(over(x,y,16,16))tip="Falta "+miss+" × "+new ItemStack(Orbital.item(part.getKey())).getHoverName().getString()+sourceHint(part.getKey());
                }
            }
            for(int i=0;i<27;i++){
                var slot=menu.getSlot(i);
                slots.get(i).visible=slot.hasItem()||slot.isActive()&&(job==null||running);
            }
            if(job!=null){
                boolean simple=menu.bankInputs<=3;
                for(int i=3;simple&&i<27;i++)simple=!menu.getSlot(i).hasItem();
                if(simple){
                    String label=running?status():m.store.missing(job.needs());
                    if(label.isBlank())label=m.blocked()?"Bloqueado por redstone":m.store.fe<m.upgrades.cost(job)?"Falta energía":"Listo para iniciar";
                    panel(g,8,76,161,16);
                    word(g,label,13,80,152,cyan);
                    String cost=time(m.upgrades.ticks(job))+"  ·  "+energy(m.upgrades.cost(job))+"/t";
                    word(g,cost,(176-font.width(cost))/2,38,161,ink);
                }
            }
            if(running||m.paused){
                button(g,m.paused?"Seguir":"Pausa",7,100,51,18,m.paused,()->send("pause"));
            }else button(g,"Cargar",7,100,51,18,false,()->{if(job!=null)preview(job);else openPlans();});
            if(over(7,100,51,18)&&!running&&!m.paused)tip="Revisar los materiales de tu inventario";
            if(running){
                panel(g,61,100,53,18);
                word(g,(100*m.progress/m.work)+" %",72,105,38,cyan);
            }else{
                boolean ready=job!=null&&!m.paused&&m.store.missing(job.needs()).isEmpty()&&m.store.fe>=m.upgrades.cost(job)&&!m.blocked();
                button(g,"Iniciar",61,100,53,18,ready,()->{if(job==null)openPlans();else if(!m.paused)send("make/"+job.id());});
            }
            if(job!=null&&over(61,100,86,18)){
                String msg=running?status():m.store.missing(job.needs());
                tip=job.count()+" × "+recipeName(job.id())+"\n"+time(m.upgrades.ticks(job))+" · "+energy(m.upgrades.cost(job))+"/t"+(msg.isEmpty()?"":"\n"+msg);
            }
            if(job!=null&&!menu.getSlot(27).hasItem()){
                slots.get(27).visible=false;
                rect(g,151,100,18,18,0xff464966);
                rect(g,152,101,16,16,0xff8b8b8b);
                icon(g,job.id(),job.count(),152,101);
                rect(g,152,101,16,16,0x70868686);
                if(over(151,100,18,18))tip="Salida · "+job.count()+" × "+recipeName(job.id());
            }
        }
        word(g,inventory.getDisplayName().getString(),8,127,156,ink);
    }
    String sourceHint(String key){
        var cnc=Plans.cnc.get(key);
        if(cnc!=null){
            String machine=switch(cnc.machine()){
                case "rolling_mill"->"Laminadora CNC";
                case "lathe"->"Torno CNC";
                case "stamper"->"Estampadora CNC";
                default->"More Machine";
            };
            String hint="\n"+machine+" · "+cnc.amount()+" × "+Orbital.item(cnc.material()).getDescription().getString();
            if("mekanism:steel_casing".equals(cnc.mold()))hint+="\nMolde · "+Orbital.item("carcasa").getDescription().getString();
            return hint;
        }
        var job=Plans.recipes.get(key);
        if(job==null)return "";
        if(Plans.rolling.contains(job.mode()))return "\nFabricá en la conformadora de casco.";
        return switch(job.mode()){
            case "banco","bastidor"->"\nBuscá «"+recipeName(key)+"» en el banco.";
            case "mesa"->"\nUsá la mesa de trabajo.";
            case "horno"->"\nUsá el horno.";
            case "compactador"->"\nUsá el compactador.";
            default->"";
        };
    }
    private void header(GuiGraphics g){
        String caption=switch(m.kind()){
            case "laminador"->"Conformadora";
            case "banco"->"Banco de integración";
            case "controlador"->BoosterView.tr("control");
            case "escritorio"->"Enlace orbital";
            case "terminal_lunar"->"M-01";
            case "terminal_iss"->"ISS";
            case "banco_energia"->"Banco FE";
            case "puesto_radio"->"Radio";
            case "garaje_lunar"->"Garaje";
            default->title.getString();
        };
        if(frequencyControl()&&!storage&&materials==null&&!sides.open){
            if(projects.available()&&!tuning)projects.shortcut(this,g,true);
            else {
                word(g,view==View.FLIGHT?"Vuelo":"Radio",8,9,30,ink);
                if(over(8,6,30,14))tip=title.getString();
            }
            int channel=m.state.getInt("frequency");
            int width=frequencyWidth();
            String label=channel>0?BoosterView.tr("link",FrequencyView.digits(channel)):BoosterView.tr("frequency");
            if(font.width(label)>width-4)label=BoosterView.tr("short_link",FrequencyView.digits(channel));
            button(g,tuning?BoosterView.tr("back_button"):label,39,5,width,16,tuning||channel==0,()->{
                if(remote)link.close(this);
                tuning=!tuning;
                dial=-1;
                menu.checked="";
            });
            if(over(39,5,width,16))tip=tuning?BoosterView.tr("back_hint"):
                (channel>0?BoosterView.tr("link",FrequencyView.digits(channel)):BoosterView.tr("untuned"))+"\n"+BoosterView.tr("sync");
        }else{
            int width=upgrades.inside()?80:sides.inside()?99:119;
            if(font.width(caption)>width&&view==View.BANK)caption="Integración";
            if(projects.available()&&!storage&&!sides.open&&!upgrades.open){
                projects.shortcut(this,g,false);
                if(width>=90)word(g,caption,68,9,width-60,ink);
            }else{
                word(g,caption,8,9,width,ink);
                if(over(8,6,width,14))tip=title.getString();
            }
        }
        String fe=energy(shownEnergy());
        if(getLeft()>=26)word(g,fe,Math.max(129,193-font.width(fe)),6,72,ink);
        if(getLeft()>=26&&over(129,5,72,11))tip=powerTip();
        boolean back=storage||sides.open||remote;
        if(back)button(g,BoosterView.tr("back_button"),253,5,56,16,true,()->{
            if(upgrades.open)upgrades.close();
            else if(sides.open)sides.close();
            else if(remote)link.close(this);
            else if(menu.getCarried().isEmpty())storage=false;
        });
        rect(g,7,23,302,1,0xff939393);
    }
    private void navigation(GuiGraphics g){
        switch(view){
            case BANK->button(g,"Volver al banco",8,26,115,16,true,()->selectTab(0));
            case FLIGHT->FlightView.tabs(this,g);
            case PROCESS->{
                boolean reactor=m.kind().equals("nucleo");
                if(reactor){
                    button(g,"Taller",8,26,57,15,tab==0,()->selectTab(0));
                    button(g,"Obra",68,26,57,15,tab==2,()->selectTab(2));
                }
                int left=reactor?129:8;
                panel(g,left,26,309-left,15);
                word(g,status(),left+4,30,256-left,white);
                if(m.work>0)word(g,100*m.progress/m.work+" %",270,30,37,cyan);
                if(over(left,26,309-left,15))tip=status()+(m.work>0?"\n"+time(m.progress)+" / "+time(m.work):"");
            }
            case STATION->{}
        }
    }
    private void storage(GuiGraphics g){
        word(g,"Inventario",8,30,90,ink);
        word(g,"Mayús + clic para mover una pila",106,30,204,soft);
        word(g,"Entrada",28,51,160,ink);
        word(g,"Salida",224,51,70,ink);
        word(g,"→",202,86,13,soft);
        button(g,"Retirar",220,121,61,16,false,()->send("collect"));
        if(over(220,121,61,16))tip="Pasá todas las salidas a tu inventario.";
        word(g,"Tu inventario",28,130,160,ink);
        panel(g,202,143,99,74);
        word(g,"Estado",207,149,89,cyan);
        int y=162;
        for(var line:font.split(Component.literal(status()),89)){
            if(y>=210)break;
            g.drawString(font,line,leftPos+207,topPos+y,white,false);
            y+=11;
        }
        if(over(202,143,99,74))tip=status();
    }
    private String lastGroup="";
    private boolean lastLinked;
    private long lastCheck;
    private String task="",location="";
    private int done,total;
    private final Map<String,Integer> remaining=new LinkedHashMap<>();
    private void review(String group){
        var level=m.getLevel();
        long tick=level.getGameTime();
        boolean linked=group.equals("radio")&&m.state.getBoolean("linked");
        if(group.equals(lastGroup)&&lastLinked==linked&&tick>=lastCheck&&tick-lastCheck<10)return;
        lastGroup=group;lastCheck=tick;lastLinked=linked;
        var origin=Frames.axis(m);
        remaining.clear();task="";location="";done=total=0;
        for(var e:Frames.shapes.get(group).entrySet()){
            var pos=origin.offset(Frames.offset(m,group,e.getKey()));
            String key=e.getValue();
            boolean piece=!key.equals("aire");
            if(piece)total++;
            if(linked||Frames.matches(level,pos,key)||Frames.extension(level,pos,group,e.getKey())
                ||m.state.contains("padAxis")&&Frames.movedSlot(m,group,e.getKey())){if(piece)done++;continue;}
            boolean loaded=level.hasChunk(pos.getX()>>4,pos.getZ()>>4);
            if(piece&&loaded)remaining.merge(key,1,Integer::sum);
            if(task.isEmpty()){
                task=!loaded?"Zona sin cargar":!piece||!level.getBlockState(pos).isAir()?"Despejá el espacio":
                    "Pieza · "+Orbital.item(key).getDescription().getString();
                location=pos.toShortString();
            }
        }
    }
    private void construction(GuiGraphics g){
        var groups=rows();
        if(groups.isEmpty())return;
        MaterialView.planLink(this,g,groups.get(index));
        for(int i=0;i<groups.size();i++){
            int row=i;
            button(g,label(groups.get(i)),8,64+21*i,111,19,index==i,()->index=row);
        }
        String group=groups.get(index);
        if(BoosterView.construction(this,g,group))return;
        review(group);
        panel(g,123,46,186,141);
        word(g,label(group),129,52,108,white);
        String progress=done+" / "+total;
        word(g,progress,302-font.width(progress),52,78,cyan);
        rect(g,129,65,173,3,0xff405850);
        if(total>0)rect(g,129,65,173*done/total,3,sea);
        word(g,task.isEmpty()?"Estructura completa":task,129,74,173,task.isEmpty()?cyan:0xffffbc8b);
        word(g,location,129,86,173,white);
        int i=0;
        for(var e:remaining.entrySet()){
            if(i>=4)break;
            String key=e.getKey();
            int y=102+20*i++,need=e.getValue(),have=inInventory(key);
            icon(g,key,1,129,y);
            String name=Orbital.item(key).getDescription().getString();
            word(g,name,149,y+4,104,white);
            String numbers=have+" / "+need;
            word(g,numbers,Math.max(255,303-font.width(numbers)),y+4,48,have>=need?cyan:0xffffbc8b);
            if(over(126,y,180,18))tip=name+"\nEn tu inventario · "+have+"\nPor colocar · "+need;
        }
        if(!task.isEmpty()){
            word(g,"Usá las piezas de",8,189,112,ink);
            word(g,"tu inventario.",8,202,112,ink);
        }else if(group.equals("radio")){
            if(lastLinked)word(g,"Frecuencia "+FrequencyView.digits(m.state.getInt("frequency")),8,198,112,ink);
            else{
                word(g,"Conectá los tres",8,189,112,ink);
                word(g,"equipos de radio.",8,202,112,ink);
            }
        }
        if(task.isEmpty()&&group.equals("radio")&&!lastLinked){
            button(g,"Abrir frecuencia",123,192,186,22,true,()->{tuning=true;dial=-1;menu.checked="";});
            if(over(123,192,186,22))tip="Sincronizá la red local con el controlador.";
        }else if(task.isEmpty())word(g,lastLinked?"Red sincronizada":"Montaje terminado",133,198,163,ink);
        else{
            button(g,"Construir",123,192,186,22,true,()->{lastGroup="";send("build/"+group);});
            if(over(123,192,186,22))tip="Colocá hasta 32 piezas por vez desde tu inventario.\n"+task+" · "+location;
        }
    }
    @Override protected void drawForegroundText(GuiGraphics g,int x,int y){}
    @Override protected void renderBg(GuiGraphics g,float partial,int x,int y){
        mx=x-leftPos;my=y-topPos;tip="";wheel=null;
        if(sides.open)upgrades.close();

        super.renderBg(g,partial,x,y);
        clicks.clear();
        buttons.values().forEach(b->b.visible=false);
        if(view==View.FLIGHT&&m.state.getBoolean("compact")&&tab!=1)selectTab(1);
        if(!frequencyControl())tuning=false;
        menu.picking=compactBank()&&picking;
        menu.full=compactBank()?!picking:storage;
        menu.process=compactProcess();
        for(int i=0;i<slots.size();i++)slots.get(i).visible=menu.getSlot(i).isActive();
        processElements.forEach(element->element.visible=menu.process);
        if(search!=null){
            boolean searching=compactBank()&&picking&&!upgrades.open;
            search.visible=searching;search.setVisible(searching);
            if(!searching&&search.isTextFieldFocused())search.setFocused(false);
        }
        if(compactBank()){bank(g);return;}
        if(compactPress()){
            word(g,"Conformadora",(176-font.width("Conformadora"))/2,5,160,ink);
            word(g,inventory.getDisplayName().getString(),8,73,158,ink);
            if(over(86,37,25,11)){
                var j=activeJob();
                tip=j==null?"Colocá los dos materiales":new ItemStack(Orbital.item(j.id())).getHoverName().getString()+
                    " · "+(m.work>0?time(m.progress)+" / "+time(m.work):time(m.upgrades.ticks(j)))+
                    "\n"+(m.work>0||m.blocked()||m.store.fe<m.upgrades.cost(j)?status():m.store.missing(j.needs()));
            }
            if(over(63,16,18,18)&&menu.getSlot(0).getItem().isEmpty())tip="Entrada principal · chapa para panel o aleación infundida para larguero";
            if(over(63,52,18,18)&&menu.getSlot(1).getItem().isEmpty())tip="Entrada secundaria · aleación infundida para panel o chapa para larguero";
            if(over(38,34,18,18)&&menu.getSlot(72).getItem().isEmpty())tip="Descargar batería";
            return;
        }
        if(compactProcess()){CompactMachines.draw(this,g);return;}
        header(g);
        if(storage){storage(g);return;}
        if(tuning){FrequencyView.draw(this,g);return;}
        if(materials!=null){materials.draw(this,g);return;}
        if(projects.visible()){projects.draw(this,g);return;}
        navigation(g);
        int size=rows().size();
        if(index>=size||index<0){index=0;scroll=0;}
        scroll=Math.max(0,Math.min(scroll,size-5));
        if(tab==2){construction(g);return;}
        switch(view){
            case BANK->bank(g);
            case PROCESS->ProcessView.draw(this,g);
            case FLIGHT->FlightView.draw(this,g);
            case STATION->StationView.draw(this,g);
        }
    }
    @Override public boolean mouseClicked(double x,double y,int button){
        if(compactBank()&&picking&&!upgrades.open){
            int dx=(int)(x-leftPos)-8,dy=(int)(y-topPos)-52;
            if(dx>=0&&dx<161&&dy>=0&&dy<90){
                if(button==0)choose(scroll+dy/18);
                return true;
            }
            if(!search.isMouseOver(x,y))search.setFocused(false);
            else if(button==1){search.setText("");search.setFocused(true);return true;}
        }
        return super.mouseClicked(x,y,button);
    }
    @Override public boolean mouseScrolled(double x,double y,double delta){
        if(upgrades.open||sides.open)return super.mouseScrolled(x,y,delta);
        if(compactProcess())return true;
        if(tuning)return FrequencyView.scroll(this,x-leftPos,y-topPos,delta);
        if(materials!=null){
            if(delta!=0)materials.turn(delta>0?-1:1);
            return true;
        }
        if(!storage&&delta!=0){
            int step=delta>0?-1:1;
            if(wheel!=null&&wheel.contains(x-leftPos,y-topPos)){move(step);return true;}
            if(compactBank()&&picking){
                scroll=Math.max(0,Math.min((Math.max(0,filtered.size()-1)/5)*5,scroll+step*5));index=scroll;
                return true;
            }
        }
        return super.mouseScrolled(x,y,delta);
    }
    @Override public boolean keyPressed(int key,int scan,int modifiers){
        if(picking&&!upgrades.open&&compactBank()&&!filtered.isEmpty()&&(key==264||key==265)){
            index=Math.max(0,Math.min(filtered.size()-1,index+(key==264?1:-1)));
            scroll=index/5*5;return true;
        }
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&upgrades.open){upgrades.close();return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&compactBank()&&picking){picking=false;search.setFocused(false);return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&sides.open){sides.close();return true;}
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&(tuning||materials!=null)){
            sides.close();tuning=false;dial=-1;materials=null;menu.checked="";
            return true;
        }
        if(key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&remote){link.close(this);return true;}
        if(!storage&&key==org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE&&projects.back(this))return true;
        return super.keyPressed(key,scan,modifiers);
    }
    @Override public void render(GuiGraphics g,int x,int y,float partial){
        if(view==View.BANK&&compactBank()!=(imageWidth==194)){
            search=null;filtered=null;
            imageWidth=compactBank()?194:316;imageHeight=compactBank()?220:224;
            init(minecraft,width,height);
        }
        if(m.store.compact()&&compactProcess()!=(imageWidth==176)){
            imageWidth=compactProcess()?176:316;imageHeight=compactProcess()?166:224;
            init(minecraft,width,height);
        }
        super.render(g,x,y,partial);
        if(getWindowHovering(x,y)==null&&!tip.isBlank())g.renderTooltip(font,font.split(Component.literal(tip),Math.min(220,width/2-14)),x,y);
    }
}

