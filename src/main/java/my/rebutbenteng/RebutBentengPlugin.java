package my.rebutbenteng;

import org.bukkit.plugin.java.JavaPlugin;

public final class RebutBentengPlugin extends JavaPlugin {
    private GameManager game;
    private ArenaBuilder builder;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        game = new GameManager(this);
        builder = new ArenaBuilder(this);
        BentengCommand command = new BentengCommand(this);
        getCommand("benteng").setExecutor(command);
        getCommand("benteng").setTabCompleter(command);
        getServer().getPluginManager().registerEvents(new GameListener(this), this);
    }

    @Override
    public void onDisable() {
        if (game != null) game.shutdown();
    }

    public GameManager game() { return game; }
    public ArenaBuilder builder() { return builder; }
}
