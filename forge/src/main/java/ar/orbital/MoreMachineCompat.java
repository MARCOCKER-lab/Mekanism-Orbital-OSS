package ar.orbital;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import net.minecraft.SharedConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.AbstractPackResources;
import net.minecraft.server.packs.PackResources;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.minecraft.server.packs.resources.IoSupplier;
import net.minecraftforge.event.AddPackFindersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.resource.ResourcePackLoader;
import org.slf4j.Logger;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Adaptación en memoria de los JSON de MekMM 1.2.1 para Forge 47. */
@Mod.EventBusSubscriber(modid = Orbital.MOD, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class MoreMachineCompat extends AbstractPackResources {
    private static final Logger LOG = LogUtils.getLogger();
    private static final String MOD = "mekmm";
    private static final String PACK = "mekorbital:mekmm_1_2_1";
    private static final String PAINT = "models/block/factory/painting/active";
    private static final Pattern RECIPE = Pattern.compile("recipes/compat/([a-z0-9_]+)/(planting|rolling_mill|stamper)/[a-z0-9_]+\\.json");
    private static final Pattern FACTORY = Pattern.compile("loot_tables/blocks/((?:overclocked|dense|quantum|multiversal|creative)_"
            + "(?:centrifuging|crystallizing|dissolving|lathing|liquifying|oxidizing|painting|pigment_extracting|planting|"
            + "pressurised_reacting|recycling|replicating|rolling_mill|stamping|washing)_factory)\\.json");
    private final PackType type;
    private final Map<ResourceLocation, byte[]> files = new HashMap<>();
    private final byte[] metadata;

    @SubscribeEvent
    public static void addPack(AddPackFindersEvent event) {
        var file = ModList.get().getModFileById(MOD);
        if (file == null || file.getMods().stream().noneMatch(m ->
                MOD.equals(m.getModId()) && "1.2.1".equals(m.getVersion().toString()))) return;
        PackType type = event.getPackType();
        try (var source = ResourcePackLoader.createPackForMod(file)) {
            var resources = new MoreMachineCompat(type, source);
            // Los recursos de mod del cliente se insertan al pie de la lista, debajo de los del jugador.
            var position = type == PackType.CLIENT_RESOURCES ? Pack.Position.BOTTOM : Pack.Position.TOP;
            var pack = Pack.readMetaAndCreate(PACK, Component.literal("Mekanism Orbital · More Machine"),
                    true, id -> resources, type, position, PackSource.BUILT_IN);
            if (pack != null) event.addRepositorySource(accept -> accept.accept(pack));
        }
    }

    private MoreMachineCompat(PackType type, PackResources source) {
        super(PACK, true);
        this.type = type;
        var absent = new ArrayList<String>();
        if (type == PackType.CLIENT_RESOURCES) {
            for (String tier : List.of("basic", "advanced", "elite", "ultimate")) {
                var id = ResourceLocation.fromNamespaceAndPath(MOD, PAINT + "/" + tier + ".json");
                JsonObject model = read(id, source.getResource(type, id));
                if (model != null && model.has("children") && model.get("children").isJsonObject()
                        && matches(model, "loader", "neoforge:composite")) {
                    model.addProperty("loader", "forge:composite");
                    files.put(id, bytes(model));
                }
            }
        } else {
            source.listResources(type, MOD, "recipes/compat", this::recipe);
            if (!ModList.get().isLoaded("evolvedmekanism")) {
                source.listResources(type, MOD, "loot_tables/blocks", (id, stream) -> {
                    var match = FACTORY.matcher(id.getPath());
                    if (!match.matches()) return;
                    var block = ResourceLocation.fromNamespaceAndPath(MOD, match.group(1));
                    if (ForgeRegistries.BLOCKS.containsKey(block) || ForgeRegistries.ITEMS.containsKey(block)) return;
                    JsonObject loot = read(id, stream);
                    if (loot != null && dropsOnly(loot, block)) absent.add(Pattern.quote(id.getPath()));
                });
            }
        }
        JsonObject meta = new JsonObject(), pack = new JsonObject();
        pack.addProperty("pack_format", SharedConstants.getCurrentVersion().getPackVersion(type));
        pack.addProperty("description", "Compatibilidad de More Machine 1.2.1 con Forge");
        meta.add("pack", pack);
        if (!absent.isEmpty()) {
            // Solo se excluyen tablas que apuntan exclusivamente a fábricas inexistentes.
            JsonObject filter = new JsonObject(), exactPaths = new JsonObject();
            exactPaths.addProperty("namespace", "^mekmm$");
            exactPaths.addProperty("path", "^(?:" + String.join("|", absent) + ")$");
            JsonArray block = new JsonArray();
            block.add(exactPaths);
            filter.add("block", block);
            meta.add("filter", filter);
        }
        metadata = bytes(meta);
        LOG.info("MekMM 1.2.1 / {}: {} JSON adaptados a Forge, {} tablas de fábricas ausentes", type, files.size(), absent.size());
    }

    private void recipe(ResourceLocation id, IoSupplier<InputStream> stream) {
        var match = RECIPE.matcher(id.getPath());
        if (!match.matches() || ModList.get().isLoaded(match.group(1))) return;
        JsonObject recipe = read(id, stream);
        if (recipe == null || recipe.has("conditions") || !matches(recipe, "type", MOD + ":" + match.group(2))) return;
        var expected = new JsonObject();
        expected.addProperty("type", "forge:mod_loaded");
        expected.addProperty("modid", match.group(1));
        if (!expected.equals(single(recipe, "forge:conditions"))) return;
        // Forge 47 lee "conditions" antes de intentar resolver los ítems opcionales.
        recipe.add("conditions", recipe.remove("forge:conditions"));
        files.put(id, bytes(recipe));
    }

    private static boolean dropsOnly(JsonObject table, ResourceLocation block) {
        JsonObject pool = single(table, "pools");
        JsonObject drop = pool == null ? null : single(pool, "entries");
        return drop != null && matches(table, "type", "minecraft:block") && matches(drop, "type", "minecraft:item")
                && matches(drop, "name", block.toString());
    }

    private static boolean matches(JsonObject json, String key, String value) {
        return json.has(key) && json.get(key).isJsonPrimitive() && value.equals(json.get(key).getAsString());
    }

    private static JsonObject single(JsonObject json, String key) {
        if (!json.has(key) || !json.get(key).isJsonArray()) return null;
        var array = json.getAsJsonArray(key);
        return array.size() == 1 && array.get(0).isJsonObject() ? array.get(0).getAsJsonObject() : null;
    }

    private static JsonObject read(ResourceLocation id, IoSupplier<InputStream> source) {
        if (source == null) return null;
        try (var reader = new InputStreamReader(source.get(), StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException | RuntimeException error) {
            LOG.warn("No se pudo adaptar {}, se conserva el recurso original", id, error);
            return null;
        }
    }

    private static byte[] bytes(JsonObject json) {
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    @Override public IoSupplier<InputStream> getRootResource(String... path) {
        return path.length == 1 && PACK_META.equals(path[0]) ? () -> new ByteArrayInputStream(metadata) : null;
    }

    @Override public IoSupplier<InputStream> getResource(PackType type, ResourceLocation id) {
        byte[] data = type == this.type ? files.get(id) : null;
        return data == null ? null : () -> new ByteArrayInputStream(data);
    }

    @Override public void listResources(PackType type, String namespace, String path, ResourceOutput output) {
        if (type != this.type || !MOD.equals(namespace)) return;
        String prefix = path.isEmpty() ? "" : path + "/";
        files.forEach((id, data) -> {
            if (id.getPath().startsWith(prefix)) output.accept(id, () -> new ByteArrayInputStream(data));
        });
    }

    @Override public Set<String> getNamespaces(PackType type) {
        return this.type == type ? Set.of(MOD) : Set.of();
    }

    @Override public void close() {}
}
