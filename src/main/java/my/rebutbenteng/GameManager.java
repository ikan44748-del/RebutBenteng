package my.rebutbenteng;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.boss.BarColor;
import org.bukkit.boss.BarStyle;
import org.bukkit.boss.BossBar;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scheduler.BukkitRunnable;
import org.bukkit.scheduler.BukkitTask;

import java.util.*;

public final class GameManager {
    public enum State { MENUNGGU, BERMAIN, TAMAT }
    private static final int TEAM_SIZE = 4;

    private final RebutBentengPlugin plugin;
    private final Map<UUID, PlayerData> players = new LinkedHashMap<>();
    private final Map<Location, BukkitTask> webs = new HashMap<>();
    private final double[] progress = new double[2];
    private State state = State.MENUNGGU;
    private Team owner;
    private boolean suddenDeath;
    private int ticks;               // bilangan kitaran 10-tick
    private BukkitTask loop;
    private BossBar bar;

    public GameManager(RebutBentengPlugin plugin) { this.plugin = plugin; }

    public boolean isRunning() { return state != State.MENUNGGU; }
    public boolean isPlaying() { return state == State.BERMAIN; }
    public PlayerData data(Player p) { return players.get(p.getUniqueId()); }

    private int setting(String key, int def) { return plugin.getConfig().getInt("settings." + key, def); }
    private int seconds() { return ticks / 2; }

    public Location location(String key) {
        String base = "arena." + key;
        World w = Bukkit.getWorld(plugin.getConfig().getString("arena.world", ""));
        // Lobby boleh berada di dunia lain (/benteng setlobby)
        String own = plugin.getConfig().getString(base + ".world");
        if (own != null) w = Bukkit.getWorld(own);
        if (w == null || !plugin.getConfig().contains(base + ".x")) return null;
        return new Location(w, plugin.getConfig().getDouble(base + ".x"), plugin.getConfig().getDouble(base + ".y"),
                plugin.getConfig().getDouble(base + ".z"), (float) plugin.getConfig().getDouble(base + ".yaw"), 0);
    }

    private Location teamLocation(Team t, String key) {
        return location(t.name().toLowerCase(Locale.ROOT) + "." + key);
    }

    public Location core(Team t) { return teamLocation(t, "core"); }

    public void setLobby(Player p) {
        Location l = p.getLocation();
        plugin.getConfig().set("arena.lobby.world", l.getWorld().getName());
        plugin.getConfig().set("arena.lobby.x", l.getX());
        plugin.getConfig().set("arena.lobby.y", l.getY());
        plugin.getConfig().set("arena.lobby.z", l.getZ());
        plugin.getConfig().set("arena.lobby.yaw", l.getYaw());
        plugin.saveConfig();
        p.sendMessage(ChatColor.GREEN + "Lobi ditetapkan.");
    }

    private boolean arenaReady() {
        if (location("lobby") == null || location("center.pos1") == null || location("center.pos2") == null) return false;
        for (Team t : Team.values())
            for (String k : new String[]{"spawn", "core", "fort1", "fort2"})
                if (teamLocation(t, k) == null) return false;
        return true;
    }

    private static boolean inside(Location l, Location a, Location b) {
        if (!l.getWorld().equals(a.getWorld())) return false;
        return l.getBlockX() >= a.getBlockX() && l.getBlockX() <= b.getBlockX()
                && l.getBlockY() >= a.getBlockY() && l.getBlockY() <= b.getBlockY()
                && l.getBlockZ() >= a.getBlockZ() && l.getBlockZ() <= b.getBlockZ();
    }

    private long count(Team t) { return players.values().stream().filter(d -> d.team == t).count(); }

    private void each(java.util.function.BiConsumer<Player, PlayerData> action) {
        new ArrayList<>(players.entrySet()).forEach(e -> {
            Player p = Bukkit.getPlayer(e.getKey());
            if (p != null) action.accept(p, e.getValue());
        });
    }

    private void broadcast(String message) {
        each((p, d) -> p.sendMessage(ChatColor.GOLD + "[Benteng] " + ChatColor.WHITE + message));
    }

    public static void clearEffects(Player p) {
        for (PotionEffect e : new ArrayList<>(p.getActivePotionEffects())) p.removePotionEffect(e.getType());
    }

    public void join(Player p) {
        if (data(p) != null) { p.sendMessage(ChatColor.RED + "Anda sudah menyertai!"); return; }
        if (isRunning()) { p.sendMessage(ChatColor.RED + "Perlawanan sedang berlangsung."); return; }
        if (location("lobby") == null) { p.sendMessage(ChatColor.RED + "Arena belum disediakan."); return; }
        if (players.size() >= TEAM_SIZE * 2) { p.sendMessage(ChatColor.RED + "Gelanggang penuh (4v4)."); return; }
        Team team = count(Team.MERAH) <= count(Team.BIRU) ? Team.MERAH : Team.BIRU;
        PlayerData d = new PlayerData(p, team);
        players.put(p.getUniqueId(), d);
        toLobby(p);
        broadcast(p.getName() + " menyertai " + team.label() + ChatColor.WHITE + "! (" + players.size() + "/8)");
        p.sendMessage(ChatColor.YELLOW + "Pilih kelas anda dengan /benteng class");
    }

    private void toLobby(Player p) {
        clearEffects(p);
        p.setGameMode(GameMode.ADVENTURE);
        p.getInventory().clear();
        p.setHealth(p.getMaxHealth());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.teleport(location("lobby"));
    }

    public void leave(Player p) {
        PlayerData d = players.remove(p.getUniqueId());
        if (d == null) return;
        if (bar != null) bar.removePlayer(p);
        d.restore(p);
        broadcast(p.getName() + " keluar gelanggang.");
        if (state == State.BERMAIN && count(d.team) == 0) win(d.team.lawan(), "pasukan lawan sudah kosong");
    }

    public void start(CommandSender sender) {
        if (isRunning()) { sender.sendMessage(ChatColor.RED + "Perlawanan sudah berjalan."); return; }
        if (plugin.builder().isBusy() || !arenaReady()) {
            sender.sendMessage(ChatColor.RED + "Arena belum siap. Guna /benteng buildmap.");
            return;
        }
        int min = Math.max(2, setting("min-players", 2));
        if (players.size() < min || count(Team.MERAH) == 0 || count(Team.BIRU) == 0) {
            sender.sendMessage(ChatColor.RED + "Perlu sekurang-kurangnya " + min + " pemain dan kedua-dua pasukan.");
            return;
        }
        state = State.BERMAIN;
        owner = null;
        suddenDeath = false;
        ticks = 0;
        Arrays.fill(progress, 0);
        bar = Bukkit.createBossBar("", BarColor.WHITE, BarStyle.SEGMENTED_10);
        each((p, d) -> {
            d.kills = d.captures = d.respawnTicks = d.coreTicks = 0;
            d.dashReady = d.webRefill = d.alarmUntil = 0;
            d.lastDamager = null;
            bar.addPlayer(p);
            spawn(p, d);
            p.sendTitle(d.team.label(), ChatColor.YELLOW + "Rebut Menara Kawalan Tengah!", 5, 60, 10);
        });
        loop = new BukkitRunnable() {
            @Override public void run() { tick(); }
        }.runTaskTimer(plugin, 10L, 10L);
        broadcast("Perlawanan bermula! Kuasai menara, kemudian tawan Teras Benteng lawan!");
    }

    private void spawn(Player p, PlayerData d) {
        d.respawnTicks = 0;
        d.coreTicks = 0;
        d.webRefill = 0;
        d.lastDamager = null;
        d.protectedUntil = System.currentTimeMillis() + 2000;
        clearEffects(p);
        p.teleport(teamLocation(d.team, "spawn"));
        p.setGameMode(GameMode.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.setFoodLevel(20);
        p.setFireTicks(0);
        p.setFallDistance(0);
        d.kit.give(p, d.team);
    }

    public void eliminate(Player p, PlayerData d) {
        if (!isPlaying() || d.respawnTicks > 0) return;
        Player killer = d.lastDamager != null && System.currentTimeMillis() - d.lastHit < 8000
                ? Bukkit.getPlayer(d.lastDamager) : null;
        PlayerData k = killer == null ? null : data(killer);
        if (k != null) k.kills++;
        broadcast(d.team.warna + p.getName() + ChatColor.GRAY
                + (k == null ? " tumbang!" : " ditewaskan oleh " + k.team.warna + killer.getName() + ChatColor.GRAY + "!"));
        int wait = seconds() >= setting("respawn-late-after-seconds", 240)
                ? setting("respawn-late-seconds", 10) : setting("respawn-early-seconds", 5);
        d.respawnTicks = wait * 2;
        d.coreTicks = 0;
        clearEffects(p);
        p.getInventory().clear();
        p.setHealth(p.getMaxHealth());
        p.setFireTicks(0);
        p.setFallDistance(0);
        p.setGameMode(GameMode.SPECTATOR);
        p.teleport(core(d.team).clone().add(0.5, 9, 0.5));
    }

    private void tick() {
        if (!isPlaying()) return;
        ticks++;
        if (!suddenDeath && seconds() >= setting("sudden-death-seconds", 360)) {
            suddenDeath = true;
            broadcast(ChatColor.DARK_RED + "MATI MENGEJUT! Kedua-dua benteng kini terdedah!");
            each((p, d) -> {
                p.sendTitle(ChatColor.DARK_RED + "MATI MENGEJUT!", ChatColor.GOLD + "Siapa sentuh teras dulu, menang!", 5, 60, 10);
                p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_GROWL, 1f, 1f);
            });
        }
        if (seconds() >= setting("match-limit-seconds", 600)) {
            win(owner, "masa tamat");
            return;
        }
        updateCenter();
        each(this::updatePlayer);
        if (!isPlaying()) return;
        updateBar();
        drawRing();
        if (ticks % 2 == 0) each((p, d) -> Sidebar.update(p, d, this));
    }

    private void updateCenter() {
        Location a = location("center.pos1"), b = location("center.pos2");
        List<PlayerData> red = new ArrayList<>(), blue = new ArrayList<>();
        each((p, d) -> {
            if (d.respawnTicks == 0 && inside(p.getLocation(), a, b)) (d.team == Team.MERAH ? red : blue).add(d);
        });
        double step = 100.0 / (Math.max(1, setting("capture-seconds", 15)) * 2);
        if (!red.isEmpty() && !blue.isEmpty()) return;          // diperebutkan: beku
        Team present = !red.isEmpty() ? Team.MERAH : !blue.isEmpty() ? Team.BIRU : null;
        for (Team t : Team.values()) {
            int i = t.ordinal();
            if (t == owner) progress[i] = 100;
            else if (t == present) progress[i] = Math.min(100, progress[i] + step);
            else progress[i] = Math.max(0, progress[i] - step);
        }
        if (present != null && present != owner && progress[present.ordinal()] >= 99.999) {
            owner = present;
            progress[present.ordinal()] = 100;
            progress[present.lawan().ordinal()] = 0;
            (present == Team.MERAH ? red : blue).forEach(d -> d.captures++);
            broadcast(present.label() + ChatColor.WHITE + " menguasai Menara Kawalan Tengah!");
            each((p, d) -> {
                d.coreTicks = 0;
                boolean mine = d.team == owner;
                p.sendTitle(owner.warna + "MENARA DIKUASAI!",
                        mine ? ChatColor.GREEN + "Serbu benteng lawan sekarang!"
                             : ChatColor.RED + "Benteng anda terdedah! Rebut semula!", 5, 40, 10);
                p.playSound(p.getLocation(), Sound.BLOCK_BEACON_ACTIVATE, 1f, 1f);
            });
        }
    }

    private void updatePlayer(Player p, PlayerData d) {
        if (!isPlaying()) return;
        long now = System.currentTimeMillis();
        if (d.respawnTicks > 0) {
            if (--d.respawnTicks == 0) spawn(p, d);
            else p.sendActionBar(ChatColor.YELLOW + "Hidup semula dalam " + ChatColor.WHITE
                    + ((d.respawnTicks + 1) / 2) + " saat...");
            return;
        }
        if (suddenDeath) p.addPotionEffect(Compat.effect("speed", 40, 1));
        else if (d.team == owner) p.addPotionEffect(Compat.effect("speed", 40, 0));
        if (d.team == owner) p.addPotionEffect(Compat.effect("regeneration", 60, 0));
        if (d.kit == Kit.PERTAHANAN
                && inside(p.getLocation(), teamLocation(d.team, "fort1"), teamLocation(d.team, "fort2"))) {
            p.addPotionEffect(Compat.effect("resistance", 40, 0));
        }
        if (d.kit == Kit.PEMANAH) refillWebs(p, d, now);

        Location enemy = core(d.team.lawan());
        if (p.getWorld().equals(enemy.getWorld())
                && p.getLocation().distanceSquared(enemy.clone().add(0.5, 0, 0.5)) <= 64) alarm(d.team.lawan());

        if (onCore(p.getLocation(), d.team.lawan()) && vulnerable(d.team.lawan())) {
            int need = setting("core-stand-seconds", 3) * 2;
            d.coreTicks++;
            p.sendActionBar(ChatColor.GOLD + "Menawan teras... " + Math.min(100, d.coreTicks * 100 / need) + "%");
            if (d.coreTicks >= need) conquer(p, d);
        } else d.coreTicks = 0;
    }

    private void refillWebs(Player p, PlayerData d, long now) {
        int held = 0;
        for (var s : p.getInventory().getContents())
            if (s != null && s.getType() == Material.COBWEB) held += s.getAmount();
        var cursor = p.getItemOnCursor();
        if (cursor != null && cursor.getType() == Material.COBWEB) held += cursor.getAmount();
        if (held >= 2) d.webRefill = 0;
        else if (d.webRefill == 0) d.webRefill = now + 20_000;
        else if (now >= d.webRefill) {
            p.getInventory().addItem(Kit.item(Material.COBWEB, 2 - held, ChatColor.AQUA + "Perangkap Jaring"));
            d.webRefill = 0;
        }
    }

    public boolean vulnerable(Team fortress) { return suddenDeath || owner == fortress.lawan(); }

    public boolean onCore(Location l, Team fortress) {
        Location c = core(fortress);
        return c != null && l.getWorld().equals(c.getWorld()) && l.getBlockX() == c.getBlockX()
                && l.getBlockY() == c.getBlockY() && l.getBlockZ() == c.getBlockZ();
    }

    /** Plat emas, beacon di belakangnya, atau kaca di atas beacon. */
    public boolean isCoreBlock(Block block, Team fortress) {
        Location c = core(fortress);
        if (c == null || !block.getWorld().equals(c.getWorld())) return false;
        int back = fortress == Team.MERAH ? -1 : 1;
        int dx = block.getX() - c.getBlockX(), dy = block.getY() - c.getBlockY(), dz = block.getZ() - c.getBlockZ();
        return dz == 0 && ((dx == 0 && dy == 0) || (dx == back && (dy == 0 || dy == 1)));
    }

    public void conquer(Player p, PlayerData d) {
        if (!isPlaying() || d.respawnTicks > 0 || !vulnerable(d.team.lawan())) return;
        d.captures++;
        win(d.team, p.getName() + " menawan Teras Benteng lawan");
    }

    public void alarm(Team defender) {
        long now = System.currentTimeMillis();
        each((p, d) -> {
            if (d.team != defender || now < d.alarmUntil) return;
            d.alarmUntil = now + 6000;
            p.playSound(p.getLocation(), Sound.BLOCK_BELL_USE, 2f, 1f);
            p.sendTitle(ChatColor.RED + "AMARAN!", ChatColor.RED + "Musuh menceroboh benteng anda!", 0, 30, 10);
        });
    }

    private void updateBar() {
        int r = (int) progress[0], b = (int) progress[1];
        bar.setTitle(ChatColor.RED + "Merah " + r + "%" + ChatColor.WHITE + " | Tengah | "
                + ChatColor.BLUE + "Biru " + b + "%");
        Team lead = owner;
        // Semasa rampasan, tunjuk kemajuan penyerang
        for (Team t : Team.values()) if (t != owner && progress[t.ordinal()] > 0) lead = t;
        bar.setColor(lead == null ? BarColor.WHITE : lead == Team.MERAH ? BarColor.RED : BarColor.BLUE);
        bar.setProgress(lead == null ? 0 : progress[lead.ordinal()] / 100.0);
    }

    private void drawRing() {
        Location mid = location("center.pos1").add(2.5, 0.2, 2.5);
        Color color = owner == null ? Color.WHITE : owner.debu;
        Particle.DustOptions dust = new Particle.DustOptions(color, 1.4f);
        for (int i = 0; i < 40; i++) {
            double a = Math.PI * 2 * i / 40;
            mid.getWorld().spawnParticle(Compat.DUST, mid.clone().add(Math.cos(a) * 3.5, 0, Math.sin(a) * 3.5), 1, dust);
        }
    }

    public String timeText() {
        int target = suddenDeath ? setting("match-limit-seconds", 600) : setting("sudden-death-seconds", 360);
        int left = Math.max(0, target - seconds());
        return String.format("%d:%02d", left / 60, left % 60);
    }

    public boolean isSuddenDeath() { return suddenDeath; }
    public Team owner() { return owner; }

    public void trackWeb(Block block) {
        Location l = block.getLocation();
        webs.put(l, Bukkit.getScheduler().runTaskLater(plugin, () -> removeWeb(l), 160L));
    }

    private void removeWeb(Location l) {
        webs.remove(l);
        if (l.getBlock().getType() == Material.COBWEB) l.getBlock().setType(Material.AIR, false);
    }

    private void win(Team winner, String reason) {
        if (!isPlaying()) return;
        state = State.TAMAT;
        String title = winner == null ? ChatColor.YELLOW + "SERI!" : winner.warna + "PASUKAN " + winner.nama.toUpperCase() + " MENANG!";
        broadcast(title + ChatColor.WHITE + " (" + reason + ")");
        each((p, d) -> {
            p.sendTitle(title, ChatColor.GOLD + (d.team == winner ? "Syabas, pahlawan!" : "Bangkit semula!"), 5, 80, 20);
            p.sendMessage(ChatColor.GRAY + "Kill: " + d.kills + " | Tawanan: " + d.captures);
            p.playSound(p.getLocation(), Sound.UI_TOAST_CHALLENGE_COMPLETE, 1f, 1f);
            d.respawnTicks = 0;
            toLobby(p);
        });
        cleanup();
        state = State.MENUNGGU;
    }

    /** Hentikan perlawanan tanpa pemenang. */
    public void stop() {
        if (!isPlaying()) return;
        state = State.TAMAT;
        each((p, d) -> { d.respawnTicks = 0; toLobby(p); });
        broadcast("Perlawanan dihentikan oleh admin.");
        cleanup();
        state = State.MENUNGGU;
    }

    private void cleanup() {
        if (loop != null) loop.cancel();
        if (bar != null) bar.removeAll();
        bar = null;
        new ArrayList<>(webs.entrySet()).forEach(e -> { e.getValue().cancel(); removeWeb(e.getKey()); });
        Location lobby = location("center.pos1");
        if (lobby != null) {
            for (Arrow arrow : lobby.getWorld().getEntitiesByClass(Arrow.class)) {
                if (arrow.getShooter() instanceof Player s && data(s) != null) arrow.remove();
            }
        }
        each((p, d) -> p.setScoreboard(Bukkit.getScoreboardManager().getMainScoreboard()));
    }

    public void shutdown() {
        stop();
        each((p, d) -> d.restore(p));
        players.clear();
    }
}
