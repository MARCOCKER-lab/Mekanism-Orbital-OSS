package ar.orbital;

import com.mojang.logging.LogUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import mekanism.api.chemical.gas.GasStack;
import mekanism.client.gui.GuiUtils;
import mekanism.client.gui.element.GuiInnerScreen;
import mekanism.client.gui.element.progress.ProgressType;
import mekanism.client.jei.ChemicalStackRenderer;
import mekanism.client.jei.MekanismJEI;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.drawable.IDrawableAnimated;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import static mezz.jei.api.recipe.RecipeIngredientRole.INPUT;
import static mezz.jei.api.recipe.RecipeIngredientRole.OUTPUT;

/** JEI descubre esta clase del lado cliente. Nada del mod base tiene que cargarla. */
@JeiPlugin
public final class JeiOrbital implements IModPlugin {
    private final List<Station> stations=new ArrayList<>();

    @Override public ResourceLocation getPluginUid(){return Orbital.id("taller");}

    @Override public void onRuntimeAvailable(mezz.jei.api.runtime.IJeiRuntime runtime){
        var ingredients=runtime.getIngredientManager();
        var type=mezz.jei.api.constants.VanillaTypes.ITEM_STACK;
        var legacy=Orbital.LEGACY_EVA.get();
        if(ingredients.getAllIngredients(type).stream().anyMatch(stack->stack.is(legacy)))
            ingredients.removeIngredientsAtRuntime(type,List.of(new ItemStack(legacy)));
    }

    @Override public void registerCategories(IRecipeCategoryRegistration registry){
        stations.clear();
        var helper=registry.getJeiHelpers().getGuiHelper();
        for(String id:List.of("laminador","banco","bastidor","compactador","fundidor_hielo","nucleo","controlador")){
            Station station=new Station(id,helper);
            if(!station.jobs.isEmpty()){
                stations.add(station);
                registry.addRecipeCategories(station);
            }
        }
    }

    @Override public void registerRecipes(IRecipeRegistration registry){
        for(Station station:stations)registry.addRecipes(station.type,station.jobs);
        LogUtils.getLogger().info("Orbital JEI · {} categories · {} recipes",stations.size(),stations.stream().mapToInt(s->s.jobs.size()).sum());
        registry.addItemStackInfo(stack("banco",1),hint("frame_setup"),hint("baseline"));
        registry.addItemStackInfo(stack("controlador",1),hint("oxygen"));
        registry.addItemStackInfo(stack("nucleo",1),hint("methane"));
        registry.addItemStackInfo(stack("kit_retorno",1),Component.translatable("mekorbital.flight.unlock"),
                Component.translatable("mekorbital.flight.kit_next"),hint("spares"));
    }

    @Override public void registerRecipeCatalysts(IRecipeCatalystRegistration registry){
        for(Station station:stations){
            registry.addRecipeCatalyst(stack(station.machine,1),station.type);
            if(station.id.equals("bastidor")){
                registry.addRecipeCatalyst(stack("soporte",1),station.type);
                registry.addRecipeCatalyst(stack("cuna",1),station.type);
            }
        }
    }

    private static ItemStack stack(String key,int amount){return new ItemStack(Orbital.item(key),amount);}
    private static Component hint(String id){return Component.translatable("mekorbital.jei."+id);}

    // Las CNC, el PRC y las recetas de mesa y horno ya tienen categorías nativas.
    // El controlador fabrica vehículos en el mundo, sin colocar ítems ficticios en la salida.
    static List<Plans.Job> jobs(String id){
        if(id.equals("bastidor"))return Plans.jobs("banco").stream().filter(Plans.Job::frame).toList();
        if(id.equals("banco"))return Plans.jobs(id).stream().filter(j->!j.frame()).toList();
        if(!id.equals("controlador"))return Plans.jobs(id);
        var jobs=new ArrayList<Plans.Job>();
        for(var j:Plans.jobs(id)){
            if(!j.id().equals("reapilar"))jobs.add(j);
            else{
                // El historial de cada etapa puede exigir repuestos extra. El precio definitivo
                // se calcula en el controlador, con su recibo persistente de la revisión.
                jobs.add(new Plans.Job(j.id(),j.mode(),1,BoosterConfig.repairTicks(),BoosterConfig.repairFE(),BoosterConfig.repairParts()));
                jobs.add(new Plans.Job("overhaul",j.mode(),1,BoosterConfig.overhaulTicks(),BoosterConfig.repairFE(),BoosterConfig.overhaulParts()));
            }
        }
        for(String key:List.of("torre_mk2","kit_retorno"))
            jobs.add(new Plans.Job(key,"obra",1,0,0,BoosterShop.installCost(key)));
        return List.copyOf(jobs);
    }

    private static final class Station implements IRecipeCategory<Plans.Job> {
        private static final int WIDTH=162;
        final String id,machine;
        final RecipeType<Plans.Job> type;
        final List<Plans.Job> jobs;
        final IDrawable icon,slot,track,arrow,blank;
        final boolean pad;
        final int columns,rows,top,footer;

        Station(String id,IGuiHelper helper){
            this.id=id;
            pad=id.equals("controlador");
            machine=id.equals("bastidor")?"banco":id;
            type=RecipeType.create(Orbital.MOD,"taller/"+id,Plans.Job.class);
            jobs=JeiOrbital.jobs(id);
            columns=pad?8:6;
            int max=jobs.stream().mapToInt(j->j.needs().size()).max().orElse(0);
            rows=Math.max(1,(max+columns-1)/columns);
            top=pad?17:2;
            footer=top+18*rows+2;
            icon=helper.createDrawableItemStack(stack(id.equals("bastidor")?"cuna":machine,1));
            slot=helper.getSlotDrawable();
            var flow=ProgressType.SMALL_RIGHT;
            track=helper.drawableBuilder(flow.getTexture(),0,0,flow.getWidth(),flow.getHeight())
                    .setTextureSize(flow.getTextureWidth(),flow.getTextureHeight()).build();
            arrow=helper.drawableBuilder(flow.getTexture(),flow.getOverlayX(false),flow.getOverlayY(false),flow.getWidth(),flow.getHeight())
                    .setTextureSize(flow.getTextureWidth(),flow.getTextureHeight()).buildAnimated(50,IDrawableAnimated.StartDirection.LEFT,false);
            blank=helper.createBlankDrawable(WIDTH,footer+17);
        }

        @Override public RecipeType<Plans.Job> getRecipeType(){return type;}
        @Override public Component getTitle(){
            if(pad)return hint("assembly");
            if(id.equals("bastidor"))return hint("frame");
            return Orbital.item(machine).getDescription();
        }
        @Override public IDrawable getIcon(){return icon;}
        // Las primeras versiones de JEI 15 todavía requieren este método.
        @SuppressWarnings("removal")
        @Override public IDrawable getBackground(){return blank;}
        @Override public int getWidth(){return WIDTH;}
        @Override public int getHeight(){return footer+17;}
        @Override public ResourceLocation getRegistryName(Plans.Job job){return Orbital.id("taller/"+id+"/"+job.id());}

        private int center(){return top+9*rows;}
        private static void gas(IRecipeLayoutBuilder layout,RecipeIngredientRole role,int x,int y,int key,int amount){
            var slot=layout.addSlot(role,x,y);
            slot.setCustomRenderer(MekanismJEI.TYPE_GAS,new ChemicalStackRenderer<GasStack>(amount,16,16));
            slot.addIngredient(MekanismJEI.TYPE_GAS,new GasStack(Stores.chemical(key),amount));
        }
        private static void water(IRecipeLayoutBuilder layout,int x,int y,int amount){
            var slot=layout.addSlot(OUTPUT,x,y);
            slot.setFluidRenderer(amount,false,16,16);
            slot.addFluidStack(Stores.liquid(0),amount);
        }

        @Override public void setRecipe(IRecipeLayoutBuilder layout,Plans.Job job,IFocusGroup focus){
            int mid=center()-8;
            if(id.equals("nucleo")){
                gas(layout,INPUT,10,mid,1,2000);
                gas(layout,INPUT,44,mid,2,1000);
                gas(layout,OUTPUT,102,mid,3,1000);
                water(layout,136,mid,500);
                return;
            }
            int size=job.needs().size(),i=0;
            int y=top+1+9*(rows-(size+columns-1)/columns);
            for(Map.Entry<String,Integer> part:job.needs().entrySet()){
                int count=Math.min(columns,size-(i/columns)*columns);
                int x=(pad?10:3)+9*(columns-count)+18*(i%columns);
                var in=layout.addSlot(INPUT,x,y+18*(i/columns));
                in.setBackground(slot,-1,-1);
                in.addItemStack(stack(part.getKey(),part.getValue()));
                ++i;
            }
            if(pad)return;
            if(id.equals("fundidor_hielo"))water(layout,142,mid,job.count());
            else{
                var out=layout.addSlot(OUTPUT,142,mid);
                out.setBackground(slot,-1,-1);
                out.addItemStack(stack(job.id(),job.count()));
            }
        }

        private static void strip(GuiGraphics g,int y,Component text){
            GuiUtils.renderBackgroundTexture(g,GuiInnerScreen.SCREEN,GuiInnerScreen.SCREEN_SIZE,GuiInnerScreen.SCREEN_SIZE,
                    0,y,WIDTH,16,256,256);
            var font=Minecraft.getInstance().font;
            g.drawCenteredString(font,text,WIDTH/2,y+4,0xff8cffc4);
        }
        private static void tank(GuiGraphics g,int x,int y){
            g.fill(x-1,y-1,x+17,y+17,0xff23322e);
            g.fill(x,y,x+16,y+16,0xff435954);
        }
        private void flow(GuiGraphics g,int x,int y){
            int left=x-track.getWidth()/2,top=y-track.getHeight()/2;
            track.draw(g,left,top);
            arrow.draw(g,left,top);
        }
        @Override public void draw(Plans.Job job,IRecipeSlotsView slots,GuiGraphics g,double mouseX,double mouseY){
            int cy=center();
            if(pad)strip(g,0,hint(job.id()));
            else if(id.equals("nucleo")){
                for(int x:new int[]{10,44,102,136})tank(g,x,cy-8);
                var font=Minecraft.getInstance().font;
                for(int x:new int[]{35,127})g.drawCenteredString(font,"+",x,cy-4,0xffd5fff2);
                flow(g,81,cy);
            }else{
                g.fill(139,cy-11,161,cy+11,0xff277753);
                if(id.equals("fundidor_hielo"))tank(g,142,cy-8);
                flow(g,124,cy);
            }
            if(job.mode().equals("obra"))strip(g,footer,hint("install"));
            else{
                int ticks=job.ticks();
                String duration=ticks%1200==0?ticks/1200+" min":ticks%20==0?ticks/20+" s":ticks/20f+" s";
                strip(g,footer,Component.translatable("mekorbital.jei.cost",duration,job.cost()));
            }
        }
    }
}
