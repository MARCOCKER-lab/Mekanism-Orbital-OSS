package ar.orbital;

/**
 * Cada boca, rampa y galería se resuelve dentro de un único chunk, dejando una
 * pared exterior. Nunca se perforan chunks vecinos, ni siquiera al actualizar
 * un mundo donde la mitad de la zona ya estaba generada.
 */
record LunarThermalPit(int lipX, int lipZ, int dx, int dz, int bed) {
    static final int CELL = 128;

    // getBaseHeight consulta columnas contiguas. No retener niveles ni chunks en la caché.
    private record Last(long seed, int x0, int z0, LunarThermalPit pit) {}
    private static final ThreadLocal<Last> last = new ThreadLocal<>();

    private static long lottery(int i, int j, long seed) {
        return LunarGeology.mix(seed ^ (i * 0x06ebd43753ce9675L) ^ (j * 0xb27ee713636a074bL));
    }
    private static int start(int cell, long roll, int shift) {
        return cell * CELL + 16 * (1 + (int)((roll >>> shift) % 6));
    }
    static LunarThermalPit at(int x, int z, long seed) {
        int i = Math.floorDiv(x, CELL), j = Math.floorDiv(z, CELL);
        long r = lottery(i, j, seed);
        int x0 = start(i, r, 2), z0 = start(j, r, 32);
        if ((x & ~15) != x0 || (z & ~15) != z0) return null;
        return candidate(seed, x0, z0, r);
    }
    static LunarThermalPit inCell(int i, int j, long seed) {
        long r = lottery(i, j, seed);
        return candidate(seed, start(i, r, 2), start(j, r, 32), r);
    }
    private static LunarThermalPit candidate(long seed, int x0, int z0, long r) {
        Last old = last.get();
        if (old != null && old.seed == seed && old.x0 == x0 && old.z0 == z0) return old.pit;
        LunarThermalPit found = create(seed, x0, z0, r);
        last.set(new Last(seed, x0, z0, found));
        return found;
    }
    private static LunarThermalPit create(long seed, int x0, int z0, long r) {
        // Respetar la franja de alunizaje, los cimientos y el descenso en todos los equipos.
        if (Math.abs(Math.floorMod(x0 + 1024, 2048) - 1024) <= 80 && Math.abs(z0) <= 96) return null;
        var geology = new LunarGeology(x0, z0, 16, seed);
        var heights = new int[256];
        choose:
        for (int n = 0; n < 4; n++) {
            int d = ((int)r + n) & 3;
            int dx = d == 0 ? 1 : d == 2 ? -1 : 0;
            int dz = d == 1 ? 1 : d == 3 ? -1 : 0;
            int lipX = x0 + (dx > 0 ? 1 : dx < 0 ? 14 : 7);
            int lipZ = z0 + (dz > 0 ? 1 : dz < 0 ? 14 : 7);
            int bed = LunarGeology.height(lipX, lipZ, seed) - 6;
            var pit = new LunarThermalPit(lipX, lipZ, dx, dz, bed);
            for (int u = 0; u < 14; u++) for (int v = -4; v <= 4; v++) {
                int ceiling = pit.ceiling(u, v);
                if (ceiling == 0) continue;
                int x = lipX + dx * u - dz * v, z = lipZ + dz * u + dx * v;
                int slot = (x - x0) * 16 + (z - z0);
                int h = heights[slot];
                if (h == 0) h = heights[slot] = LunarGeology.height(x, z, seed);
                // Escalones de un bloque y techo de roca continua, sin pozos ciegos.
                int floor = pit.floor(u);
                if (h < floor || (u >= 7 && h < ceiling + 1) || (u < 7 && h > floor + 10)) continue choose;
                var materials = geology.column(x, z, h);
                if (materials == null) continue;
                for (int y = floor - 1; y < Math.min(h, ceiling + 1); y++) {
                    // Conservar intacta toda veta que intersecte la excavación.
                    if (materials[y] != null) continue choose;
                }
            }
            return pit;
        }
        return null;
    }
    // El tramo al cielo ocupa u=1..6. Al final se abre una cámara ensanchada.
    private int floor(int u) { return bed + Math.max(0, 6 - u); }
    private int ceiling(int u, int v) {
        if (u < 0 || u > 13) return 0;
        int center = u >= 9 ? 1 : 0;
        int half = switch (u) {
            case 2, 3, 7, 8, 9, 13 -> 2;
            case 10, 11, 12 -> 3;
            default -> 1;
        };
        int edge = Math.abs(v - center);
        if (edge > half) return 0;
        if (u < 7) return 256;
        return bed + (edge == half ? 3 : half == 3 ? 5 : 4);
    }
    private int along(int x, int z) { return (x - lipX) * dx + (z - lipZ) * dz; }
    private int across(int x, int z) { return (z - lipZ) * dx - (x - lipX) * dz; }
    int surface(int x, int z, int h) {
        int u = along(x, z);
        return ceiling(u, across(x, z)) == 256 ? floor(u) : h;
    }
    boolean hollow(int x, int y, int z) {
        int u = along(x, z);
        return y >= floor(u) && y < ceiling(u, across(x, z));
    }
    boolean sheltered(int x, int y, int z) {
        return along(x, z) >= 7 && hollow(x, y, z);
    }
    int x() { return lipX + 6 * dx; }
    int z() { return lipZ + 6 * dz; }
}
