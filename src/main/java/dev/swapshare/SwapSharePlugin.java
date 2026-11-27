package dev.swapshare;

import dev.swapshare.command.SwapCommands;
import dev.swapshare.listener.GameListener;
import dev.swapshare.manager.*;
import org.bukkit.plugin.java.JavaPlugin;

public final class SwapSharePlugin extends JavaPlugin {
    private GameManager game; private SharedState shared; private SwapManager swaps; private ScoreboardManager boards;
    @Override public void onEnable() {
        saveDefaultConfig(); shared = new SharedState(this); boards = new ScoreboardManager(this);
        game = new GameManager(this, shared, boards); swaps = new SwapManager(this, game); game.setSwapManager(swaps);
        getServer().getPluginManager().registerEvents(new GameListener(this, game, shared), this);
        SwapCommands executor = new SwapCommands(this, game, shared, swaps);
        for (String n : new String[]{"start","stop","pause","resume","add","remove","list","reload","forceload","swapnow","swapshare"}) {
            var c=getCommand(n); if(c!=null){c.setExecutor(executor);c.setTabCompleter(executor);}
        }
        game.loadParticipants(); game.startMaintenance(); getLogger().info("SwapShare enabled.");
    }
    @Override public void onDisable(){if(game!=null)game.shutdown();}
    public GameManager game(){return game;} public SharedState shared(){return shared;} public SwapManager swaps(){return swaps;} public ScoreboardManager boards(){return boards;}
}
