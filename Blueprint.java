package my.rebutbenteng;

import java.util.Arrays;

/**
 * Reka bentuk arena dalam koordinat relatif (tiada kebergantungan Bukkit).
 * y = 0 ialah lapisan tanah. Separuh barat (x 0..34) dibina, kemudian dicerminkan.
 */
public final class Blueprint {
    public static final int LENGTH = 71, WIDTH = 35, MIN_Y = -3, MAX_Y = 18;
    public static final int HEIGHT = MAX_Y - MIN_Y + 1;
    public static final int MID_X = 35, MID_Z = 17;

    // Titik penting bahagian Merah; Biru = cermin pada x
    public static final int SPAWN_X = 3, SPAWN_Y = 6, SPAWN_Z = 17;
    public static final int CORE_X = 10, CORE_Y = 1, CORE_Z = 17;
    public static final int FORT_MAX_X = 16;
    public static final int LOBBY_Y = 13;

    private final String[] cells = new String[LENGTH * HEIGHT * WIDTH];

    public static int mirrorX(int x) { return LENGTH - 1 - x; }

    public String get(int x, int y, int z) { return cells[index(x, y, z)]; }

    private static int index(int x, int y, int z) {
        return ((y - MIN_Y) * WIDTH + z) * LENGTH + x;
    }

    private void set(int x, int y, int z, String block) { cells[index(x, y, z)] = block; }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, String block) {
        for (int x = x1; x <= x2; x++)
            for (int y = y1; y <= y2; y++)
                for (int z = z1; z <= z2; z++) set(x, y, z, block);
    }

    private static String stone(int a, int b) {
        return Math.floorMod(a * 31 + b * 17 + a * b, 7) < 2 ? "mossy_stone_bricks" : "stone_bricks";
    }

    public static Blueprint create(boolean netherHalf) {
        Blueprint b = new Blueprint();
        Arrays.fill(b.cells, "air");
        b.ground();
        b.perimeter();
        b.fortress();
        b.bridgeLane();
        b.trenchLane();
        b.midfield();
        b.shrine();
        b.balcony();
        b.watchtower(1);
        b.watchtower(31);
        b.mirror();
        b.outpost();
        b.lobby();
        if (netherHalf) b.netherHalf();
        b.connect();
        return b;
    }

    private void ground() {
        fill(0, MIN_Y, 0, MID_X, -1, WIDTH - 1, "dirt");
        fill(0, MIN_Y, 0, MID_X, MIN_Y, WIDTH - 1, "stone");
        fill(0, 0, 0, MID_X, 0, WIDTH - 1, "grass_block");
        fill(1, 0, 1, FORT_MAX_X, 0, WIDTH - 2, "stone_bricks");
        fill(17, 0, MID_Z - 1, MID_X, 0, MID_Z + 1, "dirt_path");
    }

    private void perimeter() {
        for (int x = 0; x <= MID_X; x++)
            for (int z = 0; z < WIDTH; z++) {
                set(x, MAX_Y, z, "barrier");
                if (x != 0 && z != 0 && z != WIDTH - 1) continue;
                for (int y = -2; y <= 9; y++) set(x, y, z, stone(x + z, y));
                for (int y = 10; y < MAX_Y; y++) set(x, y, z, "barrier");
            }
    }

    private void fortress() {
        int w = FORT_MAX_X;
        for (int z = 1; z <= WIDTH - 2; z++) {
            for (int y = 1; y <= 6; y++) set(w, y, z, stone(z, y));
            set(w, 5, z, "red_terracotta");
            if (z % 2 == 1) set(w, 7, z, "stone_bricks");
        }
        for (int z : new int[]{1, 9, 13, 21, 25, 33}) {
            fill(w, 1, z, w, 7, z, "stripped_dark_oak_log");
            set(w, 8, z, "red_banner[rotation=12]");
        }
        // Pintu utama (7 lebar)
        fill(w, 1, 14, w, 4, 20, "air");
        fill(w, 5, 14, w, 5, 20, "red_concrete");
        for (int z : new int[]{11, 23}) set(w + 1, 4, z, "red_wall_banner[facing=east]");
        // Tiang warna di dinding belakang
        for (int z : new int[]{6, 28}) fill(0, 2, z, 0, 7, z, "red_wool");
        for (int z : new int[]{2, 9, 25, 32}) set(w - 1, 1, z, "lantern");
    }

    /** Laluan kiri (utara): parit cetek dengan jambatan kayu. */
    private void bridgeLane() {
        fill(17, 0, 2, 20, 0, 8, "air");
        fill(17, -1, 2, 20, -1, 8, "coarse_dirt");
        fill(17, 0, 4, 20, 0, 6, "spruce_planks");
        for (int x = 17; x <= 20; x++) {
            set(x, 1, 3, "spruce_fence");
            set(x, 1, 7, "spruce_fence");
            set(x, 0, 3, "spruce_planks");
            set(x, 0, 7, "spruce_planks");
        }
        fill(FORT_MAX_X, 1, 4, FORT_MAX_X, 3, 6, "air");
    }

    /** Laluan kanan (selatan): parit dalam berbumbung yang menembusi bawah tembok. */
    private void trenchLane() {
        fill(13, -1, 28, 21, 0, 30, "air");
        fill(13, -2, 28, 21, -2, 30, "gravel");
        fill(14, 1, 28, 20, 1, 30, "dark_oak_planks");
        fill(FORT_MAX_X, 1, 28, FORT_MAX_X, 1, 30, "stripped_dark_oak_log");
        for (int z = 28; z <= 30; z++) {
            set(12, -1, z, "cobblestone_stairs[facing=west]");
            set(12, 0, z, "air");
            set(11, 0, z, "cobblestone_stairs[facing=west]");
            set(22, -1, z, "cobblestone_stairs[facing=east]");
            set(22, 0, z, "air");
            set(23, 0, z, "cobblestone_stairs[facing=east]");
        }
        fill(17, -1, 29, 17, -1, 29, "lantern");
    }

    private void midfield() {
        // Sungai kering dan jambatan kecil
        fill(23, 0, 9, 25, 0, 25, "air");
        fill(23, -1, 9, 25, -1, 25, "gravel");
        fill(23, 0, MID_Z - 1, 25, 0, MID_Z + 1, "oak_planks");
        // Adang kayu
        for (int z : new int[]{10, 11, 12, 22, 23, 24}) {
            set(21, 1, z, "stripped_dark_oak_log[axis=z]");
            if (z % 2 == 0) set(21, 2, z, "spruce_fence");
        }
        // Timbunan jerami
        for (int z : new int[]{10, 23}) {
            fill(27, 1, z, 28, 1, z + 1, "hay_block");
            set(27, 2, z, "hay_block");
        }
        // Tong berlindung di sayap
        for (int z : new int[]{4, 30}) {
            set(31, 1, z, "barrel[facing=up]");
            set(31, 1, z + 1, "barrel[facing=up]");
            set(31, 2, z, "barrel[facing=up]");
        }
    }

    private void shrine() {
        fill(CORE_X - 2, 0, CORE_Z - 1, CORE_X, 0, CORE_Z + 1, "gold_block");
        set(CORE_X - 1, 1, CORE_Z, "beacon");
        set(CORE_X - 1, 2, CORE_Z, "red_stained_glass");
        set(CORE_X - 2, 1, CORE_Z, "red_stained_glass");
        set(CORE_X - 1, 1, CORE_Z - 1, "red_stained_glass");
        set(CORE_X - 1, 1, CORE_Z + 1, "red_stained_glass");
        set(CORE_X, CORE_Y, CORE_Z, "light_weighted_pressure_plate");
    }

    private void balcony() {
        fill(1, 5, 11, 5, 5, 23, "dark_oak_planks");
        for (int z : new int[]{11, 23}) fill(5, 1, z, 5, 4, z, "stripped_dark_oak_log");
        for (int z = 11; z <= 23; z++) set(5, 6, z, "dark_oak_fence");
        for (int x = 1; x <= 4; x++) {
            set(x, 6, 11, "dark_oak_fence");
            set(x, 6, 23, "dark_oak_fence");
        }
        // Dua bukaan lompat dengan pad lendir di bawah
        for (int z : new int[]{13, 21}) {
            fill(5, 6, z - 1, 5, 6, z + 1, "air");
            fill(6, 0, z - 1, 7, 0, z + 1, "slime_block");
        }
        fill(1, 6, SPAWN_Z - 1, 1, 8, SPAWN_Z + 1, "red_wool");
    }

    private void watchtower(int z0) {
        for (int x : new int[]{25, 27})
            for (int z : new int[]{z0, z0 + 2}) fill(x, 1, z, x, 4, z, "stripped_dark_oak_log");
        fill(26, 1, z0 + 1, 26, 4, z0 + 1, "stripped_dark_oak_log");
        fill(25, 5, z0, 27, 5, z0 + 2, "spruce_planks");
        fill(25, 1, z0 + 1, 25, 5, z0 + 1, "ladder[facing=west]");
        for (int z : new int[]{z0, z0 + 2}) {
            set(25, 6, z, "spruce_fence");
            set(27, 6, z, "spruce_fence");
        }
        set(27, 6, z0 + 1, "spruce_fence");
    }

    private void mirror() {
        for (int x = 0; x < MID_X; x++)
            for (int y = MIN_Y; y <= MAX_Y; y++)
                for (int z = 0; z < WIDTH; z++) set(mirrorX(x), y, z, mirrorBlock(get(x, y, z)));
    }

    /** Tukar arah timur/barat dan warna pasukan. */
    public static String mirrorBlock(String s) {
        if (s.startsWith("red_")) s = "blue_" + s.substring(4);
        if (s.contains("facing=east")) return s.replace("facing=east", "facing=west");
        if (s.contains("facing=west")) return s.replace("facing=west", "facing=east");
        if (s.contains("rotation=12")) return s.replace("rotation=12", "rotation=4");
        return s;
    }

    private void outpost() {
        int cx = MID_X, cz = MID_Z;
        for (int dx = -5; dx <= 5; dx++)
            for (int dz = -5; dz <= 5; dz++) {
                if (dx * dx + dz * dz > 30) continue;
                set(cx + dx, 1, cz + dz, "stone_bricks");
                set(cx + dx, 2, cz + dz, dx * dx + dz * dz > 18 ? "chiseled_stone_bricks" : "polished_andesite");
            }
        fill(cx - 1, 1, cz - 1, cx + 1, 1, cz + 1, "iron_block");
        set(cx, 2, cz, "beacon");
        for (int sx : new int[]{-1, 1})
            for (int sz : new int[]{-1, 1}) {
                set(cx + 3 * sx, 3, cz + 3 * sz, "barrel[facing=up]");
                set(cx + 2 * sx, 3, cz + 3 * sz, "stone_brick_wall");
                set(cx + 3 * sx, 3, cz + 2 * sz, "stone_brick_wall");
            }
        for (int o = -1; o <= 1; o++) {
            ramp(cx - 7, cz + o, 1, 0, "east");
            ramp(cx + 7, cz + o, -1, 0, "west");
            ramp(cx + o, cz - 7, 0, 1, "south");
            ramp(cx + o, cz + 7, 0, -1, "north");
        }
    }

    private void ramp(int x, int z, int dx, int dz, String facing) {
        String stair = "stone_brick_stairs[facing=" + facing + "]";
        set(x, 1, z, stair);
        set(x + dx, 1, z + dz, "stone_bricks");
        set(x + dx, 2, z + dz, stair);
    }

    private void lobby() {
        int y = LOBBY_Y - 1;
        fill(MID_X - 4, y, MID_Z - 4, MID_X + 4, y, MID_Z + 4, "glass");
        for (int d = -4; d <= 4; d++)
            for (int h = 1; h <= 3; h++) {
                set(MID_X + d, y + h, MID_Z - 4, "barrier");
                set(MID_X + d, y + h, MID_Z + 4, "barrier");
                set(MID_X - 4, y + h, MID_Z + d, "barrier");
                set(MID_X + 4, y + h, MID_Z + d, "barrier");
            }
    }

    /** Separuh Merah (barat) bertema Nether. Hanya rupa blok berubah, bentuk kekal sama. */
    private void netherHalf() {
        for (int x = 0; x < MID_X; x++)
            for (int y = MIN_Y; y <= MAX_Y; y++)
                for (int z = 0; z < WIDTH; z++) set(x, y, z, netherBlock(get(x, y, z)));
    }

    /** Tiada blok yang mencederakan atau memperlahankan pemain, supaya kedua-dua pihak adil. */
    public static String netherBlock(String s) {
        int split = s.indexOf('[');
        String name = split < 0 ? s : s.substring(0, split);
        String props = split < 0 ? "" : s.substring(split);
        String nether = switch (name) {
            case "stone_bricks" -> "polished_blackstone_bricks";
            case "mossy_stone_bricks" -> "cracked_polished_blackstone_bricks";
            case "chiseled_stone_bricks" -> "chiseled_polished_blackstone";
            case "polished_andesite" -> "polished_blackstone";
            case "stone_brick_wall" -> "polished_blackstone_brick_wall";
            case "stone_brick_stairs" -> "polished_blackstone_brick_stairs";
            case "cobblestone_stairs" -> "blackstone_stairs";
            case "stripped_dark_oak_log" -> "stripped_crimson_stem";
            case "spruce_planks", "oak_planks", "dark_oak_planks" -> "crimson_planks";
            case "spruce_fence", "dark_oak_fence" -> "crimson_fence";
            case "grass_block" -> "crimson_nylium";
            case "dirt", "coarse_dirt", "stone" -> "netherrack";
            case "dirt_path" -> "blackstone";
            case "gravel" -> "soul_soil";
            case "hay_block" -> "nether_wart_block";
            case "lantern" -> "soul_lantern";
            default -> name;
        };
        return nether + props;
    }

    /** Sambungkan pagar dan tembok kerana blok diletak tanpa kemas kini fizik. */
    private void connect() {
        String[] names = {"north", "south", "west", "east"};
        int[][] dirs = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
        String[] source = cells.clone();
        for (int y = MIN_Y; y <= MAX_Y; y++)
            for (int z = 1; z < WIDTH - 1; z++)
                for (int x = 1; x < LENGTH - 1; x++) {
                    String s = source[index(x, y, z)];
                    boolean fence = s.endsWith("_fence"), wall = s.endsWith("_wall");
                    if (!fence && !wall) continue;
                    StringBuilder props = new StringBuilder();
                    for (int i = 0; i < 4; i++) {
                        String n = source[index(x + dirs[i][0], y, z + dirs[i][1])];
                        boolean join = n.endsWith("_fence") || n.endsWith("_wall") || n.startsWith("barrel")
                                || n.endsWith("bricks") || n.contains("_log") || n.contains("_stem");
                        if (props.length() > 0) props.append(',');
                        props.append(names[i]).append('=')
                             .append(fence ? String.valueOf(join) : (join ? "low" : "none"));
                    }
                    set(x, y, z, s + "[" + props + "]");
                }
    }
}
