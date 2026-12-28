package ar.orbital;

import ar.orbital.LunarGeology.Material;
import java.util.*;

/** Prueba de LunarGeology en Java 17, sin iniciar Minecraft. Ver ProbarMenas.ps1. */
public final class MuestreoLunar {
    private static final int SIZE = 768;
    private static final long[] SALTS = {0, 1, -1, 423291L, Long.MIN_VALUE, Long.MAX_VALUE};
    private static final Set<Material> IMPACT = EnumSet.of(Material.COPPER, Material.TIN, Material.GOLD);
    private static final Map<Material, Stats> totals = new EnumMap<>(Material.class);
    private static int oreChunks, impactChunks, boundaryColumns, crossings, singleChecks, mixedCraters;

    private static class Stats {
        int blocks, top, exposed, min = Integer.MAX_VALUE, max;
        void add(int depth, boolean visible) {
            blocks++;
            if (depth == 1) top++;
            if (visible) exposed++;
            min = Math.min(min, depth);
            max = Math.max(max, depth);
        }
    }

    private static void check(boolean ok, String msg) {
        if (!ok) throw new AssertionError(msg);
    }

    private record Crater(int cell, int i, int j) {}

    // Reconstruye la huella del relieve, sin usar el sorteo de las vetas.
    private static boolean inCrater(long seed, int x, int z, Material ore, Map<Crater, Set<Material>> minerals) {
        boolean inside = false;
        for (int cell : new int[]{28, 56, 112}) {
            int gx = Math.floorDiv(x, cell), gz = Math.floorDiv(z, cell);
            for (int i = gx - 1; i <= gx + 1; i++) for (int j = gz - 1; j <= gz + 1; j++) {
                long a = LunarGeology.mix(i * 2685821657736338717L + j * 501125321L + cell + seed);
                if ((a & 7) < 4) continue;
                double dx = x - cell * (i + ((a >>> 16) & 255) / 256.0);
                double dz = z - cell * (j + ((a >>> 32) & 255) / 256.0);
                double r = cell * (.19 + ((a >>> 8) & 255) / 1024.0);
                if (dx * dx + dz * dz > r * r) continue;
                minerals.computeIfAbsent(new Crater(cell, i, j), k -> EnumSet.noneOf(Material.class)).add(ore);
                inside = true;
            }
        }
        return inside;
    }

    private static boolean openFace(int x, int y, int z, int h, long seed) {
        return y == h - 1 || y >= LunarGeology.height(x + 1, z, seed)
                || y >= LunarGeology.height(x - 1, z, seed)
                || y >= LunarGeology.height(x, z + 1, seed) || y >= LunarGeology.height(x, z - 1, seed);
    }

    private static boolean sameOre(int x, int y, int z, Material expected, long seed) {
        Material[] other = new LunarGeology(x, z, 1, seed).column(x, z, LunarGeology.height(x, z, seed));
        return other != null && other[y] == expected;
    }

    private static void sample(long seed, int x0, int z0) {
        var reference = new LunarGeology(x0, z0, SIZE, seed);
        var minerals = new HashMap<Crater, Set<Material>>();
        int hits = 0, exposed = 0;
        for (int a = x0; a < x0 + SIZE; a += 16) for (int b = z0; b < z0 + SIZE; b += 16) {
            var chunk = new LunarGeology(a, b, 16, seed);
            boolean hasOre = false, hasImpact = false;
            for (int x = a; x < a + 16; x++) for (int z = b; z < b + 16; z++) {
                int h = LunarGeology.height(x, z, seed);
                Material[] col = chunk.column(x, z, h);
                if (!Arrays.equals(col, reference.column(x, z, h)))
                    throw new AssertionError("Área y chunk discrepan en " + seed + " " + x + "," + z);
                boolean edge = x == a || x == a + 15 || z == b || z == b + 15;
                if (edge) boundaryColumns++;
                if (edge || col != null) {
                    singleChecks++;
                    if (!Arrays.equals(col, new LunarGeology(x, z, 1, seed).column(x, z, h)))
                        throw new AssertionError("Columna y chunk discrepan en " + seed + " " + x + "," + z);
                }
                if (col == null) continue;
                for (int y = 0; y < col.length; y++) {
                    Material ore = col[y];
                    if (ore == null) continue;
                    check(y >= 4 && y < h, "Depósito fuera del terreno");
                    boolean impact = IMPACT.contains(ore);
                    if (!impact) check(h - y >= 10, "Grieta o veta profunda en la superficie");
                    if (ore == Material.FISSURE) continue;
                    hasOre = true;
                    boolean visible = openFace(x, y, z, h, seed);
                    totals.computeIfAbsent(ore, k -> new Stats()).add(h - y, visible);
                    if (!impact) continue;
                    if (!inCrater(seed, x, z, ore, minerals))
                        throw new AssertionError("Mena fuera de cráter en " + seed + " " + x + "," + y + "," + z);
                    hasImpact = true;
                    hits++;
                    if (visible) exposed++;
                    if (x == a + 15 && sameOre(x + 1, y, z, ore, seed)) crossings++;
                    if (z == b + 15 && sameOre(x, y, z + 1, ore, seed)) crossings++;
                }
            }
            if (hasOre) oreChunks++;
            if (hasImpact) impactChunks++;
        }
        mixedCraters += (int) minerals.values().stream().filter(m -> m.size() >= 2).count();
        System.out.printf("Sal %20d  menas de impacto %4d  expuestas %3d%n", seed, hits, exposed);
    }

    public static void main(String[] args) {
        Locale.setDefault(Locale.ROOT);
        // Son las sales del relieve que recibe LunarGeology, no semillas para /seed.
        for (int n = 0; n < SALTS.length; n++)
            sample(SALTS[n], -SIZE / 2 + n * 160, -SIZE / 2 - n * 176);
        int columns = SALTS.length * SIZE * SIZE, chunks = columns / 256;
        int surface = 0;
        for (Material m : Material.values()) {
            if (m == Material.FISSURE) continue;
            Stats s = totals.get(m);
            check(s != null && s.blocks > 0, "Falta " + m);
            System.out.printf("%-16s %6d bloques  profundidad %2d..%2d  arriba %3d  expuestos %3d%n",
                    m.id, s.blocks, s.min, s.max, s.top, s.exposed);
            surface += s.top;
            if (IMPACT.contains(m)) check(s.top > 0, "Sin afloramientos de " + m);
        }
        System.out.printf("%d columnas, %d chunks, %d bordes, %d controles columna por columna%n",
                columns, chunks, boundaryColumns, singleChecks);
        System.out.printf("Chunks con menas %d, con las nuevas %d (%.3f%%), superficie ocupada %.5f%%%n",
                oreChunks, impactChunks, 100.0 * impactChunks / chunks, 100.0 * surface / columns);
        System.out.printf("Cruces de veta nueva por borde %d, cráteres con varias menas nuevas %d%n",
                crossings, mixedCraters);
        check(crossings > 0 && mixedCraters > 0, "Muestra sin cruces o sin cráteres variados");
        // Límites de regresión amplios para que siga habiendo que buscar los recursos.
        check(impactChunks < chunks / 10 && surface < columns / 1000, "Demasiado mineral expuesto");
        check(totals.get(Material.GOLD).blocks < totals.get(Material.TIN).blocks, "Oro demasiado abundante");
    }
}
