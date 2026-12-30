package my.rebutbenteng;

import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class BentengCommand implements TabExecutor {
    private static final List<String> PLAYER = List.of("join", "leave", "class");
    private static final List<String> ADMIN = List.of("menu", "buildmap", "undomap", "setlobby", "start", "stop");
    private final RebutBentengPlugin plugin;

    public BentengCommand(RebutBentengPlugin plugin) { this.plugin = plugin; }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        String sub = args.length == 0 ? "" : args[0].toLowerCase(Locale.ROOT);
        if (ADMIN.contains(sub) && !sender.hasPermission("rebutbenteng.admin")) {
            sender.sendMessage(ChatColor.RED + "Arahan ini untuk admin sahaja.");
            return true;
        }
        GameManager game = plugin.game();
        Player p = sender instanceof Player pl ? pl : null;
        switch (sub) {
            case "start" -> game.start(sender);
            case "stop" -> {
                if (game.isPlaying()) game.stop();
                else sender.sendMessage(ChatColor.RED + "Tiada perlawanan.");
            }
            case "undomap" -> plugin.builder().undo(sender);
            case "join", "leave", "class", "menu", "buildmap", "setlobby" -> {
                if (p == null) { sender.sendMessage("Arahan ini untuk pemain sahaja."); return true; }
                switch (sub) {
                    case "join" -> game.join(p);
                    case "leave" -> game.leave(p);
                    case "class" -> {
                        if (game.data(p) == null) p.sendMessage(ChatColor.RED + "Sertai dahulu: /benteng join");
                        else p.openInventory(Menu.classes());
                    }
                    case "menu" -> p.openInventory(Menu.adminPanel());
                    case "buildmap" -> plugin.builder().build(p);
                    default -> game.setLobby(p);
                }
            }
            default -> sender.sendMessage(ChatColor.GOLD + "/benteng " + String.join("|", PLAYER)
                    + (sender.hasPermission("rebutbenteng.admin") ? "|" + String.join("|", ADMIN) : ""));
        }
        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String label, String[] args) {
        if (args.length != 1) return List.of();
        List<String> all = new ArrayList<>(PLAYER);
        if (sender.hasPermission("rebutbenteng.admin")) all.addAll(ADMIN);
        all.removeIf(s -> !s.startsWith(args[0].toLowerCase(Locale.ROOT)));
        return all;
    }
}
