package ar.orbital;

import mekanism.api.MekanismAPI;
import mekanism.api.chemical.gas.*;
import mekanism.common.registration.impl.FluidDeferredRegister;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.*;
import net.minecraft.world.level.block.state.*;
import net.minecraft.world.level.block.state.properties.*;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.*;
import net.minecraftforge.eventbus.api.*;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.*;
import java.util.*;
import java.util.function.Supplier;

@Mod(Orbital.MOD)
public final class Orbital {
    public static final String MOD="mekorbital";
    static ResourceLocation id(String key){return ResourceLocation.fromNamespaceAndPath(MOD,key);}
    static final ResourceKey<Level> ORBIT=ResourceKey.create(Registries.DIMENSION,id("orbit"));
    static final ResourceKey<Level> MOON=ResourceKey.create(Registries.DIMENSION,id("moon"));
    static final DeferredRegister<Block> BLOCKS=DeferredRegister.create(ForgeRegistries.BLOCKS,MOD);
    static final DeferredRegister<Item> ITEMS=DeferredRegister.create(ForgeRegistries.ITEMS,MOD);
    // Comprobante temporal para inventarios anteriores. No forma parte del catálogo.
    static final RegistryObject<Item> LEGACY_EVA=ITEMS.register("canje_eva",EvaMigration::new);
    static final DeferredRegister<MenuType<?>> MENUS=DeferredRegister.create(ForgeRegistries.MENU_TYPES,MOD);
    static final DeferredRegister<BlockEntityType<?>> TILES=DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES,MOD);
    static final DeferredRegister<EntityType<?>> ENTITIES=DeferredRegister.create(ForgeRegistries.ENTITY_TYPES,MOD);
    static final DeferredRegister<CreativeModeTab> TABS=DeferredRegister.create(Registries.CREATIVE_MODE_TAB,MOD);
    static final DeferredRegister<Gas> GASES=DeferredRegister.create(MekanismAPI.GAS_REGISTRY_NAME,MOD);
    static final DeferredRegister<SoundEvent> SOUNDS=DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,MOD);
    static final FluidDeferredRegister LIQUIDS=new FluidDeferredRegister(MOD);
    static final DeferredRegister<com.mojang.serialization.Codec<? extends net.minecraft.world.level.chunk.ChunkGenerator>> GENERATORS=
        DeferredRegister.create(Registries.CHUNK_GENERATOR,MOD);
    static final Map<String,RegistryObject<Block>> blocks=new LinkedHashMap<>();
    static final Map<String,RegistryObject<Item>> items=new LinkedHashMap<>();
    static final Map<String,RegistryObject<SoundEvent>> sounds=new HashMap<>();
    // Materiales que se obtienen en puestos de trabajo, sin receta de inventario.
    static final List<String> specialItems=List.of("preforma_lunar","lente_orbital");
    static final List<String> soundIds=List.of("cabin","thrust","weld","cycle","lock","radio","alarm","countdown","count_tick","count_final","start","settle","engine","signal","vent","motor","scan","click","open","leak","descent","capture","winch");
    static final List<String> machines=List.of("laminador","banco","controlador","escritorio","nucleo","compactador","fundidor_hielo",
        "terminal_iss","terminal_lunar","terminal_nave","reciclador","cultivos","garaje_lunar","baliza_rv","esclusa","puesto_radio","planta_lunar","banco_energia","parabola","puerto_fe","puerto_fluido","puerto_gas","puerto_datos");
    static final List<String> terrain=List.of("lunar_regolith","lunar_megaregolith","mare_basalt","highland_anorthosite","impact_breccia","impact_glass","ice_rich_regolith","lunar_bedrock",
        "lunar_ilmenite","lunar_bauxite","lunar_osmium","lunar_copper","lunar_tin","lunar_gold");
    static final List<String> parts=List.of("soporte","cuna","revestimiento","estructura","puerto_calor",
        "cabezal","riel","grua","estante","mesa_giratoria","escaner","pavimento","refractario","apoyo","baliza","brazo_torre","almohadilla","umbilical","pasarela","revision","colector","adaptador_ligero","erector","carro",
        "antena","panel_blanco","casco_iss","ventana","suelo","litera","pasamanos","anclaje_mural","bandera","placa","cimiento","ala_solar","radiador","huella","rueda_malla","panel_azul","manta_blanca","bastidor","vidrio_mirador","bus_datos","cargador","luz_cabina","cultivo","puerta_estanca","asiento",
        "orb_truss_iss","orb_ala_oro","orb_ala_azul","orb_radiador_iss","orb_larguero","orb_giro_iss","compuerta_iss","orb_pie_litera","orb_rack_orbita","orb_rack_terreno","orb_rack_enlace","orb_rack_circuito","orb_rack_muestras","orb_rack_viveres","orb_rodillos","orb_matriz","orb_cabezal","orb_viga","orb_columna","orb_central","orb_consola","orb_chasis","orb_piso_guia","orb_techo_luz","orb_montante","orb_izquierdo","orb_derecho","orb_borde_oeste","orb_borde_este","orb_soporte_solar","orb_pilar_solar","orb_nucleo_solar","orb_estribo","orb_cubierta_frontal","orb_techo_lunar","orb_revestido","orb_rack_aire","orb_rack_ciencias","orb_rack_datos","orb_tobera_luz","orb_modulo01","orb_modulo02","orb_modulo03","orb_modulo04","orb_modulo05","orb_modulo06","orb_modulo07","orb_modulo08","orb_modulo09","orb_acceso","orb_nodo_puerta","orb_marca_m01","orb_marca_iss","orb_ventana_lunar","orb_ranura","orb_guia_cable","orb_base_rover","orb_toma_rover","orb_plataforma_lunar","orb_botonera","orb_valvula","orb_celosia","orb_patin","orb_panel_orbital","orb_pasarela_lunar","orb_luz_ruta","orb_pie_lunar","orb_casco_rover","orb_fuste","orb_baliza_lunar","orb_plataforma_aux","orb_oreja_oeste","orb_oreja_este","orb_aro_oeste","orb_aro_este","orb_cupula_lunar","orb_letrero","orb_aerador","orb_admision");
    static final RegistryObject<BlockEntityType<Machine>> MACHINE=TILES.register("maquina",()->BlockEntityType.Builder.of(Machine::new,
        machines.stream().map(Orbital::block).toArray(Block[]::new)).build(null));
    static final RegistryObject<MenuType<Panel>> MENU=MENUS.register("panel",()->IForgeMenuType.create((id,inv,buf)->
        new Panel(id,inv,(Machine) inv.player.level().getBlockEntity(buf.readBlockPos()))));
    static final RegistryObject<EntityType<Craft>> CRAFT=ENTITIES.register("vehiculo",()->EntityType.Builder.<Craft>of(Craft::new,MobCategory.MISC)
        .sized(1.8f,1.4f).clientTrackingRange(16).updateInterval(2).fireImmune().build("mekorbital:vehiculo"));
    static final RegistryObject<CreativeModeTab> TAB=TABS.register("orbital",()->CreativeModeTab.builder()
        .title(Component.literal("Mekanism Orbital")).icon(()->new ItemStack(item("escritorio")))
        .displayItems((params,out)->Catalog.display(out)).build());
    static boolean internal(String key){
        return key.equals("compuerta_iss")||key.equals("luz")||key.equals("luz_cabina")||key.startsWith("orb_")||Set.of("terminal_nave","terminal_iss","terminal_lunar","baliza_rv","huella","cultivo","lunar_bedrock").contains(key);
    }
    static Block block(String key){
        if(key.equals("hormigon"))return Blocks.LIGHT_GRAY_CONCRETE;
        if(key.equals("carcasa"))return mekanism.common.registries.MekanismBlocks.STEEL_CASING.getBlock();
        if(key.equals("cristal_mek"))return mekanism.common.registries.MekanismBlocks.STRUCTURAL_GLASS.getBlock();
        return blocks.get(key).get();
    }
    static Item item(String key){
        if(key.equals("luz")||key.equals("paxel"))return ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(key.equals("luz")?"mekanismadditions:white_glow_panel":"mekanismtools:steel_paxel"));
        if(items.containsKey(key))return items.get(key).get();
        Item value=ForgeRegistries.ITEMS.getValue(ResourceLocation.parse(Plans.input(key)));
        return value==null?Items.AIR:value;
    }
    static String key(Block b){return ForgeRegistries.BLOCKS.getKey(b).getPath();}
    static Component name(String key){
        return Component.translatable("orbital."+key);
    }
    public Orbital(FMLJavaModLoadingContext context) {
        BoosterConfig.register(context);
        var bus=context.getModEventBus();
        GENERATORS.register("moon",()->Moon.CODEC);GENERATORS.register(bus);
        for(String k:machines)registerBlock(k,()->new Device(k));
        for(String k:terrain)registerBlock(k,()->new Block(k.equals("lunar_bedrock")?BlockBehaviour.Properties.of().strength(-1,3600000):
            Set.of("lunar_ilmenite","lunar_bauxite","lunar_osmium","lunar_copper","lunar_tin","lunar_gold").contains(k)?BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(3f,3f).requiresCorrectToolForDrops().sound(SoundType.STONE):
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).strength(k.contains("regolith")?0.8f:2f).sound(k.contains("regolith")?SoundType.SAND:SoundType.STONE)));
        for(String k:parts)registerBlock(k,()->switch(k){
            case "compuerta_iss" -> new Bulkhead(BlockBehaviour.Properties.of().strength(4,12).sound(SoundType.METAL).noOcclusion());
            case "riel" -> new AssemblyRail();
            case "cultivo" -> new GreenhouseLights();
            default -> Bunk.part(k)?new Bunk(k):new Fitting(k);
        });
        var keys=new ArrayList<>(Plans.itemKeys());
        keys.addAll(specialItems);
        for(String k:keys){
            if(items.containsKey(k))continue;
            items.put(k,ITEMS.register(k,()->part(k)));
        }
        for(String k:List.of("carbon_dioxide","methane","precursor"))
            GASES.register(k,()->new Gas(GasBuilder.builder().tint(k.equals("methane")?0x49cdbc:k.equals("precursor")?0xf5b42a:0xb5c3cf)));
        LIQUIDS.register("methane",r->r.tint(0xff5edbd4));
        LIQUIDS.register("aviation_fuel",r->r.tint(0xffffb653));
        for(String k:soundIds)
            sounds.put(k,SOUNDS.register(k,()->SoundEvent.createVariableRangeEvent(id(k))));
        BLOCKS.register(bus);ITEMS.register(bus);TILES.register(bus);MENUS.register(bus);
        TABS.register(bus);ENTITIES.register(bus);GASES.register(bus);LIQUIDS.register(bus);SOUNDS.register(bus);
        Wire.init();
        MinecraftForge.EVENT_BUS.register(Worlds.class);
        MinecraftForge.EVENT_BUS.register(MekCommands.class);
        MinecraftForge.EVENT_BUS.addListener(Orbital::retiredMappings);
    }
    private static Item part(String key){
        if(!specialItems.contains(key)&&!key.equals("kit_retorno"))return Gear.create(key);
        return new Item(new Item.Properties()){
            @Override public void appendHoverText(ItemStack stack,Level level,List<Component> tip,TooltipFlag flag){
                String prefix="mekorbital.tip."+key;
                tip.add(Component.translatable(prefix+".source").withStyle(net.minecraft.ChatFormatting.GRAY));
                tip.add(Component.translatable(prefix+".cost").withStyle(net.minecraft.ChatFormatting.GRAY));
                tip.add(Component.translatable(prefix+".use").withStyle(net.minecraft.ChatFormatting.AQUA));
            }
        };
    }
    // En partidas anteriores el enlace de radio ocupaba un bloque adicional.
    private static void retiredMappings(MissingMappingsEvent event){
        ResourceLocation old=id("mastil");
        for(var entry:event.getMappings(Registries.BLOCK,MOD))if(entry.getKey().equals(old))entry.ignore();
        for(var entry:event.getMappings(Registries.ITEM,MOD)){
            if(entry.getKey().equals(old))entry.ignore();
            else if(entry.getKey().equals(id("traje_eva")))entry.remap(LEGACY_EVA.get());
        }
    }
    static void registerBlock(String k,Supplier<Block> maker){
        var ref=BLOCKS.register(k,maker);
        blocks.put(k,ref);
        items.put(k,ITEMS.register(k,()->new BlockItem(ref.get(),new Item.Properties())));
    }

    static final class Device extends BaseEntityBlock {
        final String type;
        Device(String type){super(Properties.of().strength(4,12).sound(SoundType.METAL).noOcclusion());this.type=type;registerDefaultState(defaultBlockState().setValue(Orient.FACE,Orient.initial(type,true)));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(Orient.FACE);}
        @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(Orient.FACE,rotation.rotate(state.getValue(Orient.FACE)));}
        @Override public BlockState mirror(BlockState state,Mirror mirror){return state.setValue(Orient.FACE,mirror.mirror(state.getValue(Orient.FACE)));}

        public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx){
            var s=defaultBlockState().setValue(Orient.FACE,ctx.getHorizontalDirection().getOpposite());
            BlockPos obstacle=Volumes.obstacle(type,ctx.getLevel(),ctx.getClickedPos(),s,ctx.getPlayer());
            if(obstacle==null)return s;
            if(ctx.getPlayer()!=null)ctx.getPlayer().displayClientMessage(Component.translatable("mekorbital.device.obstacle",obstacle.toShortString()),true);
            return null;
        }
        public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
            return Orient.shape(s,Volumes.collision(type));
        }
        public RenderShape getRenderShape(BlockState state){return RenderShape.MODEL;}
        public BlockEntity newBlockEntity(BlockPos pos,BlockState state){return new Machine(pos,state);}
        public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l,BlockState s,BlockEntityType<T> t){
            if(l.isClientSide||type.startsWith("puerto_"))return null;
            if(type.equals("parabola"))return createTickerHelper(t,MACHINE.get(),Frequencies::dishTick);
            return createTickerHelper(t,MACHINE.get(),Machine::tick);
        }
        public void setPlacedBy(Level l,BlockPos pos,BlockState s,LivingEntity who,ItemStack stack){
            if(!l.isClientSide && who instanceof Player p && l.getBlockEntity(pos) instanceof Machine m){
                m.claim(p);Volumes.install(type,l,pos,s);
            }
        }
        private static void warn(ServerPlayer player,String key){
            player.displayClientMessage(Component.literal("§bOrbital §8· §f").append(Component.translatable(key)),true);
        }
        public InteractionResult use(BlockState state,Level l,BlockPos pos,Player p,InteractionHand h,BlockHitResult hit){
            if(p instanceof ServerPlayer sp && l.getBlockEntity(pos) instanceof Machine m){
                Machine core=type.startsWith("puerto_")?m.connected():m;
                if(type.equals("parabola")){
                    if(!m.allowed(p)){warn(sp,"mekorbital.device.reserved");return InteractionResult.CONSUME;}
                    m.warn(sp,Frequencies.status(m));
                    return InteractionResult.CONSUME;
                }
                if(core==null)warn(sp,"mekorbital.device.unlinked");
                else if(!core.allowed(p))warn(sp,"mekorbital.device.reserved");
                else if(!core.service(sp,h)) {
                    core.refresh(sp);
                    NetworkHooks.openScreen(sp,core,core.getBlockPos());
                }
            }
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        public boolean hasAnalogOutputSignal(BlockState state){return true;}
        public int getAnalogOutputSignal(BlockState s,Level l,BlockPos pos){
            return l.getBlockEntity(pos) instanceof Machine m ? m.signal():0;
        }
        public void onRemove(BlockState s,Level l,BlockPos p,BlockState n,boolean move){
            if(!s.is(n.getBlock()) && !l.isClientSide && l.getBlockEntity(p) instanceof Machine m){
                if(type.equals("cultivos")&&l instanceof net.minecraft.server.level.ServerLevel sl)
                    GreenhouseLights.update(m,Book.get(sl.getServer()).teams.getCompound(m.team),false);
                m.drop();Volumes.remove(type,l,p,s);
            }
            super.onRemove(s,l,p,n,move);
        }
    }
    static class Fitting extends Block {
        // Base, horquilla, eje, reductor y los dos escalones de la antorcha inclinada.
        private static final net.minecraft.world.phys.shapes.VoxelShape WELDER=net.minecraft.world.phys.shapes.Shapes.or(
            Block.box(0,0,0,16,3.5,16),
            Block.box(1,3.5,4,4,12.75,14),Block.box(12,3.5,4,15,12.75,14),
            Block.box(.25,7.5,6.5,15.75,12.5,12.5),
            Block.box(4.75,7,6,11.25,14.1,15.5),
            Block.box(5.25,5.75,3,10.75,11.25,7),
            Block.box(6.5,5,1,9.5,8.75,4)).optimize();
        final String key;
        Fitting(String k){super(properties(k));key=k;registerDefaultState(defaultBlockState().setValue(Orient.FACE,Orient.initial(k,false)));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){builder.add(Orient.FACE);}
        @Override public BlockState rotate(BlockState state,Rotation rotation){return state.setValue(Orient.FACE,rotation.rotate(state.getValue(Orient.FACE)));}
        @Override public BlockState mirror(BlockState state,Mirror mirror){return state.setValue(Orient.FACE,mirror.mirror(state.getValue(Orient.FACE)));}

        static Properties properties(String k){
            // Partidas antiguas guardaban las rodadas como bloques. Conservamos el ID
            // sin estorbar a la construcción, al raycast ni al cálculo de superficie.
            if(k.equals("huella"))return Properties.of().air().noCollission().noOcclusion().replaceable().noLootTable();
            Properties p=Properties.of().strength(2.5f,8f).sound(SoundType.METAL).noOcclusion();
            if(Set.of("bandera","cultivo","pasamanos","anclaje_mural","antena","bus_datos").contains(k))p.noCollission();
            if(Set.of("luz_cabina","baliza","orb_techo_luz","orb_tobera_luz","orb_baliza_lunar","orb_luz_ruta").contains(k))p.lightLevel(s->14);
            if(k.equals("cultivo"))p.lightLevel(s->s.getValue(BlockStateProperties.LIT)?15:0);
            if(k.equals("orb_toma_rover"))p.lightLevel(s->8);
            if(Set.of("orb_estribo","orb_fuste","orb_cubierta_frontal","orb_casco_rover").contains(k))p.lightLevel(s->5);
            if(k.equals("orb_guia_cable")||k.equals("orb_luz_ruta"))p.noCollission();
            return p;
        }
        @Override public RenderShape getRenderShape(BlockState s){
            return "huella".equals(key)?RenderShape.INVISIBLE:super.getRenderShape(s);
        }
        public net.minecraft.world.phys.shapes.VoxelShape getShape(BlockState s,BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
            if("huella".equals(key))return net.minecraft.world.phys.shapes.Shapes.empty();
            return Orient.shape(s,originalShape(s,l,p,c));
        }
        private net.minecraft.world.phys.shapes.VoxelShape originalShape(BlockState s,BlockGetter l,BlockPos p,net.minecraft.world.phys.shapes.CollisionContext c){
            if("anclaje_mural".equals(key))return Block.box(3,3,11,13,13,16);
            if("cabezal".equals(key))return WELDER;
            if("orb_guia_cable".equals(key))return Block.box(0,0,4,16,3,12);
            if("orb_luz_ruta".equals(key))return Block.box(4,0,4,12,16,12);
            if("orb_soporte_solar".equals(key)||"orb_pilar_solar".equals(key)||"orb_pie_lunar".equals(key))return Block.box(4,0,4,12,16,12);
            if("orb_techo_lunar".equals(key))return Block.box(0,0,0,16,9,16);
            if("orb_panel_orbital".equals(key))return Block.box(0,0,7,16,16,9);
            if("orb_ala_oro".equals(key)||"orb_ala_azul".equals(key)||"orb_radiador_iss".equals(key))return Block.box(0,7,0,16,9,16);
            if("orb_larguero".equals(key))return Block.box(6,6,0,10,10,16);
            if("ala_solar".equals(key))return Block.box(0,6,0,16,10,16);
            if("bandera".equals(key))return Block.box(0,0,6,16,26,10);
            if("bus_datos".equals(key))return Block.box(0,0,0,16,1,16);
            if("litera".equals(key)||"orb_pie_litera".equals(key))return Block.box(0,0,0,16,key.equals("litera")?11:10,16);
            if("asiento".equals(key))return Block.box(0,0,0,16,6,16);
            if("pasamanos".equals(key))return net.minecraft.world.phys.shapes.Shapes.or(Block.box(1,5,11,15,9,14),Block.box(1,4,12,5,11,16),Block.box(11,4,12,15,11,16));
            return super.getShape(s,l,p,c);
        }
        @Override public BlockState getStateForPlacement(net.minecraft.world.item.context.BlockPlaceContext ctx){
            if(key.equals("orb_pie_litera"))return null;
            Direction face=ctx.getHorizontalDirection().getOpposite();
            if(Orient.wall(key)){
                if(ctx.getClickedFace().getAxis().isHorizontal())face=ctx.getClickedFace();
                var anchor=ctx.getClickedPos().relative(face.getOpposite());
                if(!ctx.getLevel().getBlockState(anchor).isFaceSturdy(ctx.getLevel(),anchor,face))return null;
            }
            if(key.equals("litera")){
                var level=ctx.getLevel();var q=ctx.getClickedPos().relative(face.getOpposite());
                if(!level.hasChunkAt(q)||!level.isEmptyBlock(q)||!level.getWorldBorder().isWithinBounds(q)
                    ||ctx.getPlayer()!=null&&!level.mayInteract(ctx.getPlayer(),q))return null;
            }
            return defaultBlockState().setValue(Orient.FACE,face);
        }
        @Override public BlockState updateShape(BlockState s,Direction side,BlockState neighbor,LevelAccessor level,BlockPos pos,BlockPos other){
            if(Orient.wall(key)&&side==s.getValue(Orient.FACE).getOpposite()&&!neighbor.isFaceSturdy(level,other,side.getOpposite()))
                return Blocks.AIR.defaultBlockState();
            return super.updateShape(s,side,neighbor,level,pos,other);
        }
        @Override public void onRemove(BlockState old,Level level,BlockPos pos,BlockState next,boolean moving){
            if(!level.isClientSide&&!old.is(next.getBlock())&&(key.equals("litera")||key.equals("orb_pie_litera"))){
                boolean head=key.equals("litera");var q=Bunk.other(old,pos);
                var other=level.getBlockState(q);
                if(other.is(Orbital.block(head?"orb_pie_litera":"litera"))&&other.getValue(Orient.FACE)==old.getValue(Orient.FACE))
                    level.removeBlock(q,false);
            }
            super.onRemove(old,level,pos,next,moving);
        }
        public void setPlacedBy(Level l,BlockPos pos,BlockState s,LivingEntity who,ItemStack stack){
            if(!l.isClientSide&&key.equals("litera")){
                var foot=Bunk.other(s,pos);
                if(l.isEmptyBlock(foot))l.setBlock(foot,Orbital.block("orb_pie_litera").defaultBlockState().setValue(Orient.FACE,s.getValue(Orient.FACE)),3);
            }
            if(who instanceof ServerPlayer sp && "bandera".equals(key)&&l.dimension()==MOON)Worlds.award(sp,"bandera");
        }
        public InteractionResult use(BlockState s,Level l,BlockPos pos,Player p,InteractionHand h,BlockHitResult hit){
            if(key.equals("puerta_estanca")){
                if(p instanceof ServerPlayer sp){
                    var exit=s.getValue(Orient.FACE);
                    if((p.getX()-pos.getX()-.5)*exit.getStepX()+(p.getZ()-pos.getZ()-.5)*exit.getStepZ()>0)exit=exit.getOpposite();
                    var base=l.getBlockState(pos.below());
                    BlockPos to=(base.is(this)&&base.getValue(Orient.FACE)==s.getValue(Orient.FACE)?pos.below():pos).relative(exit);
                    if(l.getBlockState(to).isAir()&&l.getBlockState(to.above()).isAir()){
                        sp.teleportTo(to.getX()+.5,to.getY(),to.getZ()+.5);
                        if(l.dimension()==ORBIT){
                            Microgravity.release(sp);
                            Microgravity.stop(sp);
                        }
                        l.playSound(null,pos,sounds.get("vent").get(),net.minecraft.sounds.SoundSource.BLOCKS,.6f,1);
                    }
                }
                return InteractionResult.sidedSuccess(l.isClientSide);
            }
            return CabinInteraction.use(key,l,pos,p,h,hit);
        }
    }
}

