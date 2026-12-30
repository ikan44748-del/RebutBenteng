package my.rebutbenteng;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.entity.Player;
import org.bukkit.scoreboard.DisplaySlot;
import org.bukkit.scoreboard.Objective;
import org.bukkit.scoreboard.Scoreboard;

/** Sidebar tanpa kelipan: setiap baris ialah entri tetap, hanya prefix ditukar. */
public final class Sidebar {
    private Sidebar() {}

    public static void update(Player p, PlayerData d, GameManager game) {
        if (d.board == null) d.board = create();
        if (p.getScoreboard() != d.board) p.setScoreboard(d.board);
        Team owner = game.owner();
        String[] lines = {
                ChatColor.GRAY + (game.isSuddenDeath() ? "Had masa: " : "Mati Mengejut: ") + ChatColor.WHITE + game.timeText(),
                " ",
                "Dikawal: " + (owner == null ? ChatColor.WHITE + "Neutral" : owner.warna + owner.nama),
                ChatColor.RED + "Benteng Merah: " + status(game, Team.MERAH),
                ChatColor.BLUE + "Benteng Biru: " + status(game, Team.BIRU),
                "  ",
                "Anda: " + d.team.warna + d.kit.nama,
                "Kill: " + ChatColor.YELLOW + d.kills,
                "Tawanan: " + ChatColor.YELLOW + d.captures
        };
        for (int i = 0; i < lines.length; i++) d.board.getTeam("line" + i).setPrefix(lines[i]);
        for (Team t : Team.values()) {
            var team = d.board.getTeam(t.name());
            for (Player other : Bukkit.getOnlinePlayers()) {
                PlayerData od = game.data(other);
                if (od != null && od.team == t && !team.hasEntry(other.getName())) team.addEntry(other.getName());
            }
        }
    }

    private static String status(GameManager game, Team t) {
        return game.vulnerable(t) ? ChatColor.YELLOW + "Terdedah" : ChatColor.GREEN + "Terkunci";
    }

    private static Scoreboard create() {
        Scoreboard board = Bukkit.getScoreboardManager().getNewScoreboard();
        Objective obj = board.registerNewObjective("benteng", "dummy", ChatColor.GOLD + "" + ChatColor.BOLD + "REBUT BENTENG");
        obj.setDisplaySlot(DisplaySlot.SIDEBAR);
        for (int i = 0; i < 9; i++) {
            String entry = ChatColor.values()[i].toString() + ChatColor.RESET;
            board.registerNewTeam("line" + i).addEntry(entry);
            obj.getScore(entry).setScore(9 - i);
        }
        for (Team t : Team.values()) board.registerNewTeam(t.name()).setColor(t.warna);
        return board;
    }
}
