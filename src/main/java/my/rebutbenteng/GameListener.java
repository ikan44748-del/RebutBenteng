package my.rebutbenteng;

import org.bukkit.ChatColor;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Sound;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

public final class GameListener implements Listener {
    private final RebutBentengPlugin plugin;

    public GameListener(RebutBentengPlugin plugin) { this.plugin = plugin; }

    private GameManager game() { return plugin.game(); }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        PlayerData d = game().data(p);
        if (d == null) return;
        if (!game().isPlaying() || d.respawnTicks > 0) { e.setCancelled(true); return; }
        if (e instanceof EntityDamageByEntityEvent by) {
            Player attacker = by.getDamager() instanceof Player a ? a
                    : by.getDamager() instanceof Projectile pr && pr.getShooter() instanceof Player s ? s : null;
            if (attacker != null) {
                PlayerData ad = game().data(attacker);
                if (ad == null || ad.team == d.team || System.currentTimeMillis() < d.protectedUntil) {
                    e.setCancelled(true);
                    return;
                }
                ad.protectedUntil = 0;       // menyerang menamatkan perlindungan spawn
                d.lastDamager = attacker.getUniqueId();
                d.lastHit = System.currentTimeMillis();
            }
        }
        if (e.getFinalDamage() >= p.getHealth() + p.getAbsorptionAmount()) {
            e.setCancelled(true);
            game().eliminate(p, d);
        }
    }

    /** Sandaran jika kematian tidak melalui EntityDamageEvent (contohnya setHealth oleh plugin lain). */
    @EventHandler
    public void onDeath(PlayerDeathEvent e) {
        Player p = e.getEntity();
        PlayerData d = game().data(p);
        if (d == null) return;
        e.getDrops().clear();
        e.setDroppedExp(0);
        e.setKeepInventory(true);
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            p.spigot().respawn();
            game().eliminate(p, d);
        });
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent e) {
        Player p = e.getPlayer();
        PlayerData d = game().data(p);
        Block block = e.getClickedBlock();
        if (e.getAction() == Action.PHYSICAL) return;
        if (d == null) return;
        ItemStack item = e.getItem();

        if (e.getAction() == Action.RIGHT_CLICK_BLOCK && block != null) {
            e.setUseInteractedBlock(Event.Result.DENY);     // tong, beacon, dll.
            Team enemy = d.team.lawan();
            if (e.getHand() == EquipmentSlot.HAND && game().isPlaying() && d.respawnTicks == 0
                    && game().isCoreBlock(block, enemy)) {
                e.setUseItemInHand(Event.Result.DENY);
                if (game().vulnerable(enemy)) game().conquer(p, d);
                else p.sendActionBar(ChatColor.RED + "Teras terkunci! Kuasai Menara Tengah dahulu.");
                return;
            }
        }
        boolean right = e.getAction() == Action.RIGHT_CLICK_AIR || e.getAction() == Action.RIGHT_CLICK_BLOCK;
        if (right && item != null && item.getType() == Material.AMETHYST_SHARD && d.kit == Kit.PENYERANG
                && game().isPlaying() && d.respawnTicks == 0) {
            e.setCancelled(true);
            long now = System.currentTimeMillis();
            if (now < d.dashReady) {
                p.sendActionBar(ChatColor.RED + "Permata Terjah: " + ((d.dashReady - now + 999) / 1000) + "s lagi");
                return;
            }
            d.dashReady = now + 12_000;
            Vector v = p.getLocation().getDirection().setY(0);
            if (v.lengthSquared() < 0.01) return;
            p.setVelocity(v.normalize().multiply(1.6).setY(0.35));
            p.setCooldown(Material.AMETHYST_SHARD, 240);
            p.playSound(p.getLocation(), Sound.ENTITY_ENDER_DRAGON_FLAP, 1f, 1.4f);
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPlate(PlayerInteractEvent e) {
        // Plat teras tidak berbunyi/berdetik untuk peserta
        if (e.getAction() == Action.PHYSICAL && game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onMove(PlayerMoveEvent e) {
        Player p = e.getPlayer();
        PlayerData d = game().data(p);
        Location to = e.getTo();
        if (d == null || !game().isPlaying() || to == null) return;
        Location from = e.getFrom();
        if (d.respawnTicks > 0) {
            // Penonton hanya boleh pusing kepala, tidak boleh meninjau
            if (from.distanceSquared(to) > 0.0001) {
                Location hold = from.clone();
                hold.setYaw(to.getYaw());
                hold.setPitch(to.getPitch());
                e.setTo(hold);
            }
            return;
        }
        if (from.getBlockX() == to.getBlockX() && from.getBlockY() == to.getBlockY()
                && from.getBlockZ() == to.getBlockZ()) return;
        Team enemy = d.team.lawan();
        Location core = game().core(enemy);
        if (core != null && to.getWorld().equals(core.getWorld())
                && to.distanceSquared(core.clone().add(0.5, 0, 0.5)) <= 64) game().alarm(enemy);
        if (game().onCore(to, enemy) && !game().vulnerable(enemy)) {
            p.sendActionBar(ChatColor.RED + "Teras terkunci! Kuasai Menara Tengah dahulu.");
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onTeleport(PlayerTeleportEvent e) {
        if (e.getCause() == PlayerTeleportEvent.TeleportCause.SPECTATE && game().data(e.getPlayer()) != null) {
            e.setCancelled(true);
        }
    }

    @EventHandler
    public void onSneak(PlayerToggleSneakEvent e) {
        if (game().data(e.getPlayer()) != null && e.getPlayer().getGameMode() == GameMode.SPECTATOR) {
            e.getPlayer().setSpectatorTarget(null);
        }
    }

    @EventHandler(ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent e) {
        PlayerData d = game().data(e.getPlayer());
        if (d == null) return;
        Block b = e.getBlockPlaced();
        if (!game().isPlaying() || b.getType() != Material.COBWEB || nearCore(b)) {
            e.setCancelled(true);
            return;
        }
        e.setBuild(true);
        game().trackWeb(b);
    }

    private boolean nearCore(Block b) {
        for (Team t : Team.values()) {
            Location c = game().core(t);
            if (c != null && c.getWorld().equals(b.getWorld()) && c.distanceSquared(b.getLocation()) <= 9) return true;
        }
        return false;
    }

    /** Adventure menghalang peletakan jaring, jadi peserta guna SURVIVAL dan dihadkan di sini. */
    @EventHandler(ignoreCancelled = true)
    public void onBreak(BlockBreakEvent e) {
        if (game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBucket(PlayerBucketEmptyEvent e) {
        if (game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onDrop(PlayerDropItemEvent e) {
        if (game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onPickup(EntityPickupItemEvent e) {
        if (e.getEntity() instanceof Player p && game().data(p) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onItemDamage(PlayerItemDamageEvent e) {
        if (game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onFood(FoodLevelChangeEvent e) {
        if (e.getEntity() instanceof Player p && game().data(p) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player p)) return;
        if (!(e.getInventory().getHolder() instanceof Menu menu)) {
            if (game().data(p) != null) e.setCancelled(true);
            return;
        }
        e.setCancelled(true);
        int slot = e.getRawSlot();
        if (!menu.admin) {
            PlayerData d = game().data(p);
            for (Kit k : Kit.values()) {
                if (d == null || slot != Menu.KIT_SLOTS[k.ordinal()]) continue;
                d.kit = k;
                p.closeInventory();
                p.sendMessage(ChatColor.GREEN + "Kelas dipilih: " + k.nama
                        + (game().isPlaying() ? " (berkuat kuasa selepas hidup semula)" : ""));
            }
            return;
        }
        if (!p.hasPermission("rebutbenteng.admin")) return;
        for (int i = 0; i < Menu.ADMIN_SLOTS.length; i++) {
            if (slot == Menu.ADMIN_SLOTS[i]) {
                p.closeInventory();
                p.performCommand("benteng " + Menu.ADMIN_ACTIONS[i]);
            }
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent e) {
        if (e.getWhoClicked() instanceof Player p
                && (e.getInventory().getHolder() instanceof Menu || game().data(p) != null)) e.setCancelled(true);
    }

    @EventHandler(ignoreCancelled = true)
    public void onSwap(PlayerSwapHandItemsEvent e) {
        if (game().data(e.getPlayer()) != null) e.setCancelled(true);
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent e) { game().leave(e.getPlayer()); }
}
