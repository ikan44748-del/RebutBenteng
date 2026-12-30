package my.rebutbenteng;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.block.BlockState;
import org.bukkit.block.TileState;
import org.bukkit.block.data.BlockData;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;

import java.io.*;
import java.util.*;
import java.util.function.IntConsumer;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/** Bina dan undur arena secara berperingkat; snapshot disimpan ke cakera. */
public final class ArenaBuilder {
    private static final int VOLUME = Blueprint.LENGTH * Blueprint.HEIGHT * Blueprint.WIDTH;
    private final RebutBentengPlugin plugin;
    private boolean busy;

    public ArenaBuilder(RebutBentengPlugin plugin) { this.plugin = plugin; }

    public boolean isBusy() { return busy; }

    private File undoFile() { return new File(plugin.getDataFolder(), "undo.dat"); }

    // Indeks susunan: y (bawah ke atas), z, x - sama dengan Blueprint
    private static int x(int i) { return i % Blueprint.LENGTH; }
    private static int z(int i) { return (i / Blueprint.LENGTH) % Blueprint.WIDTH; }
    private static int y(int i) { return i / (Blueprint.LENGTH * Blueprint.WIDTH) + Blueprint.MIN_Y; }

    public void build(Player admin) {
        if (busy || plugin.game().isRunning()) {
            admin.sendMessage(ChatColor.RED + "Tunggu pembinaan atau perlawanan semasa selesai dahulu.");
            return;
        }
        if (undoFile().exists()) {
            admin.sendMessage(ChatColor.RED + "Sudah ada arena. Guna /benteng undomap dahulu supaya snapshot asal tidak hilang.");
            return;
        }
        World world = admin.getWorld();
        Location o = admin.getLocation();
        final int ox = o.getBlockX(), oy = o.getBlockY() - 1, oz = o.getBlockZ();
        if (oy + Blueprint.MIN_Y < world.getMinHeight() || oy + Blueprint.MAX_Y >= world.getMaxHeight()) {
            admin.sendMessage(ChatColor.RED + "Ketinggian di sini tidak sesuai untuk arena.");
            return;
        }
        if (hasTileEntity(world, ox, oy, oz)) {
            admin.sendMessage(ChatColor.RED + "Ada peti/papan tanda dalam kawasan 71x35. Undo tidak boleh pulihkan isinya, pilih tempat lain.");
            return;
        }

        busy = true;
        admin.sendMessage(ChatColor.YELLOW + "Menyimpan snapshot kawasan...");
        BlockData[] before = new BlockData[VOLUME];
        batch(i -> before[i] = world.getBlockAt(ox + x(i), oy + y(i), oz + z(i)).getBlockData(), () -> {
            if (!save(world, ox, oy, oz, before)) {
                busy = false;
                admin.sendMessage(ChatColor.RED + "Gagal menyimpan snapshot. Pembinaan dibatalkan.");
                return;
            }
            admin.sendMessage(ChatColor.YELLOW + "Membina arena Nether lawan Dunia Biasa...");
            Blueprint plan = Blueprint.create(plugin.getConfig().getBoolean("settings.nether-half", true));
            Map<String, BlockData> cache = new HashMap<>();
            batch(i -> {
                BlockData data = cache.computeIfAbsent(plan.get(x(i), y(i), z(i)),
                        s -> Bukkit.createBlockData("minecraft:" + s));
                world.getBlockAt(ox + x(i), oy + y(i), oz + z(i)).setBlockData(data, false);
            }, () -> {
                busy = false;
                writeConfig(world, ox, oy, oz);
                if (admin.isOnline()) {
                    admin.teleport(plugin.game().location("lobby"));
                    admin.sendMessage(ChatColor.GREEN + "Arena siap dan config disimpan. Taip /benteng join, kemudian /benteng start.");
                }
            });
        });
    }

    public void undo(CommandSender sender) {
        if (busy || plugin.game().isRunning()) {
            sender.sendMessage(ChatColor.RED + "Hentikan perlawanan atau tunggu pembinaan selesai dahulu.");
            return;
        }
        if (!undoFile().exists()) {
            sender.sendMessage(ChatColor.RED + "Tiada snapshot untuk diundur.");
            return;
        }
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(
                new GZIPInputStream(new FileInputStream(undoFile()))))) {
            World world = Bukkit.getWorld(in.readUTF());
            if (world == null) {
                sender.sendMessage(ChatColor.RED + "Dunia arena belum dimuatkan.");
                return;
            }
            int ox = in.readInt(), oy = in.readInt(), oz = in.readInt();
            BlockData[] palette = new BlockData[in.readInt()];
            for (int i = 0; i < palette.length; i++) palette[i] = Bukkit.createBlockData(in.readUTF());
            int[] ids = new int[VOLUME];
            for (int i = 0; i < VOLUME; i++) ids[i] = in.readInt();

            busy = true;
            sender.sendMessage(ChatColor.YELLOW + "Memulihkan kawasan asal...");
            batch(i -> world.getBlockAt(ox + x(i), oy + y(i), oz + z(i)).setBlockData(palette[ids[i]], false), () -> {
                busy = false;
                undoFile().delete();
                plugin.getConfig().set("arena", null);
                plugin.saveConfig();
                sender.sendMessage(ChatColor.GREEN + "Kawasan asal sudah dipulihkan.");
            });
        } catch (IOException | IllegalArgumentException e) {
            sender.sendMessage(ChatColor.RED + "Snapshot rosak: " + e.getMessage());
        }
    }

    private void batch(IntConsumer work, Runnable done) {
        int perTick = Math.max(100, plugin.getConfig().getInt("settings.blocks-per-tick", 1500));
        new BukkitRunnable() {
            int next;
            @Override public void run() {
                try {
                    for (int n = 0; n < perTick && next < VOLUME; n++) work.accept(next++);
                    if (next >= VOLUME) {
                        cancel();
                        done.run();
                    }
                } catch (RuntimeException e) {
                    cancel();
                    busy = false;
                    plugin.getLogger().severe("Operasi arena gagal: " + e);
                    e.printStackTrace();
                }
            }
        }.runTaskTimer(plugin, 1L, 1L);
    }

    private boolean hasTileEntity(World world, int ox, int oy, int oz) {
        for (int cx = ox >> 4; cx <= (ox + Blueprint.LENGTH - 1) >> 4; cx++) {
            for (int cz = oz >> 4; cz <= (oz + Blueprint.WIDTH - 1) >> 4; cz++) {
                Chunk chunk = world.getChunkAt(cx, cz);
                for (BlockState s : chunk.getTileEntities()) {
                    int dx = s.getX() - ox, dy = s.getY() - oy, dz = s.getZ() - oz;
                    if (s instanceof TileState && dx >= 0 && dx < Blueprint.LENGTH && dz >= 0 && dz < Blueprint.WIDTH
                            && dy >= Blueprint.MIN_Y && dy <= Blueprint.MAX_Y) return true;
                }
            }
        }
        return false;
    }

    private boolean save(World world, int ox, int oy, int oz, BlockData[] blocks) {
        Map<String, Integer> palette = new LinkedHashMap<>();
        int[] ids = new int[blocks.length];
        for (int i = 0; i < blocks.length; i++) {
            ids[i] = palette.computeIfAbsent(blocks[i].getAsString(), k -> palette.size());
        }
        plugin.getDataFolder().mkdirs();
        File temp = new File(plugin.getDataFolder(), "undo.tmp");
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(
                new GZIPOutputStream(new FileOutputStream(temp))))) {
            out.writeUTF(world.getName());
            out.writeInt(ox);
            out.writeInt(oy);
            out.writeInt(oz);
            out.writeInt(palette.size());
            for (String s : palette.keySet()) out.writeUTF(s);
            for (int id : ids) out.writeInt(id);
        } catch (IOException e) {
            plugin.getLogger().severe("Snapshot gagal: " + e.getMessage());
            return false;
        }
        return temp.renameTo(undoFile());
    }

    private void writeConfig(World world, int ox, int oy, int oz) {
        FileConfiguration c = plugin.getConfig();
        c.set("arena", null);
        c.set("arena.world", world.getName());
        for (Team team : Team.values()) {
            boolean red = team == Team.MERAH;
            String base = "arena." + team.name().toLowerCase(Locale.ROOT);
            int sx = red ? Blueprint.SPAWN_X : Blueprint.mirrorX(Blueprint.SPAWN_X);
            int cx = red ? Blueprint.CORE_X : Blueprint.mirrorX(Blueprint.CORE_X);
            int fx1 = red ? 0 : Blueprint.mirrorX(Blueprint.FORT_MAX_X);
            put(base + ".spawn", ox + sx + 0.5, oy + Blueprint.SPAWN_Y, oz + Blueprint.SPAWN_Z + 0.5, red ? -90 : 90);
            put(base + ".core", ox + cx, oy + Blueprint.CORE_Y, oz + Blueprint.CORE_Z, 0);
            put(base + ".fort1", ox + fx1, oy - 3, oz, 0);
            put(base + ".fort2", ox + fx1 + Blueprint.FORT_MAX_X, oy + Blueprint.MAX_Y, oz + Blueprint.WIDTH - 1, 0);
        }
        put("arena.center.pos1", ox + Blueprint.MID_X - 2, oy + 3, oz + Blueprint.MID_Z - 2, 0);
        put("arena.center.pos2", ox + Blueprint.MID_X + 2, oy + 6, oz + Blueprint.MID_Z + 2, 0);
        put("arena.lobby", ox + Blueprint.MID_X + 0.5, oy + Blueprint.LOBBY_Y, oz + Blueprint.MID_Z + 0.5, 0);
        plugin.saveConfig();
    }

    private void put(String path, double x, double y, double z, float yaw) {
        FileConfiguration c = plugin.getConfig();
        c.set(path + ".x", x);
        c.set(path + ".y", y);
        c.set(path + ".z", z);
        c.set(path + ".yaw", yaw);
    }
}
