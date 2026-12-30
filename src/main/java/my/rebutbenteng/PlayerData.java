package my.rebutbenteng;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Keadaan seorang pemain, termasuk simpanan asal untuk dipulihkan. */
public final class PlayerData {
    public final Team team;
    public Kit kit = Kit.PENYERANG;
    public int kills, captures;
    public int respawnTicks;          // > 0 bermaksud sedang menunggu
    public int coreTicks;
    public long dashReady, webRefill, alarmUntil, protectedUntil, lastHit;
    public UUID lastDamager;
    public Scoreboard board;

    private final ItemStack[] contents;
    private final Location location;
    private final GameMode mode;
    private final double health;
    private final int food, level;
    private final float exp;
    private final List<PotionEffect> effects;
    private final Scoreboard oldBoard;

    public PlayerData(Player p, Team team) {
        this.team = team;
        contents = p.getInventory().getContents().clone();
        location = p.getLocation();
        mode = p.getGameMode();
        health = p.getHealth();
        food = p.getFoodLevel();
        level = p.getLevel();
        exp = p.getExp();
        effects = new ArrayList<>(p.getActivePotionEffects());
        oldBoard = p.getScoreboard();
    }

    public void restore(Player p) {
        GameManager.clearEffects(p);
        p.setGameMode(mode);
        p.getInventory().setContents(contents);
        p.teleport(location);
        p.setHealth(Math.max(1, Math.min(health, p.getMaxHealth())));
        p.setFoodLevel(food);
        p.setLevel(level);
        p.setExp(exp);
        p.addPotionEffects(effects);
        p.setScoreboard(oldBoard);
    }
}
