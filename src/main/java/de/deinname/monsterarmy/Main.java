package de.deinname.monsterarmy;

import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.Random;

public class Main extends JavaPlugin implements CommandExecutor {

    private GameManager gameManager;
    private GuiManager guiManager;
    private ArenaManager arenaManager;

    @Override
    public void onEnable() {
        this.gameManager = new GameManager(this);
        this.guiManager = new GuiManager(this);
        this.arenaManager = new ArenaManager(this);

        getCommand("monsterarmy").setExecutor(this);
        getCommand("wave").setExecutor(new WaveCommand(this));

        getServer().getPluginManager().registerEvents(new GameListener(this), this);
        getServer().getPluginManager().registerEvents(guiManager, this);
        getServer().getPluginManager().registerEvents(new TimerEventListener(this), this);

        gameManager.loadData();
    }

    @Override
    public void onDisable() {
        gameManager.saveData();
    }

    public GameManager getGameManager() { return gameManager; }
    public GuiManager getGuiManager() { return guiManager; }
    public ArenaManager getArenaManager() { return arenaManager; }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) return true;
        Player p = (Player) sender;

        if (args.length > 0) {
            if (args[0].equalsIgnoreCase("start")) {
                if (!gameManager.isCanConfigure()) {
                    p.sendMessage("§cDie Konfigurationsphase ist noch nicht freigeschaltet.");
                    return true;
                }

                int ready = gameManager.getReadyPlayers().size();
                int total = getServer().getOnlinePlayers().size();

                if (ready < total || total == 0) {
                    p.sendMessage("§cEs sind noch nicht alle Spieler bereit (§e" + ready + "/" + total + "§c).");
                    return true;
                }

                gameManager.startFightPhase();
                return true;
            }

            if (args[0].equalsIgnoreCase("test")) {
                EntityType[] mobs = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.CREEPER,
                        EntityType.SPIDER, EntityType.WITCH, EntityType.HUSK,
                        EntityType.STRAY, EntityType.PIGLIN, EntityType.ZOGLIN};
                Random random = new Random();

                for (Player all : Bukkit.getOnlinePlayers()) {
                    PlayerData data = gameManager.getPlayerData(all.getUniqueId());
                    for (int i = 0; i < 50; i++) {
                        EntityType type = mobs[random.nextInt(mobs.length)];
                        boolean isBaby = random.nextBoolean() && (type == EntityType.ZOMBIE || type == EntityType.PIGLIN);
                        data.addFarmedMob(new MobData(type, isBaby));
                    }
                    all.sendMessage("§aDir wurden 50 zufällige Mobs zu Testzwecken gutgeschrieben.");
                }
                gameManager.saveData();
                return true;
            }
            if (args[0].equalsIgnoreCase("waveskip")) {
                Player target = p;

                if (args.length > 1) {
                    target = Bukkit.getPlayer(args[1]);
                    if (target == null) {
                        p.sendMessage("§cDieser Spieler ist nicht online oder existiert nicht.");
                        return true;
                    }
                }

                if (!gameManager.isFighting(target.getUniqueId())) {
                    p.sendMessage("§cDer Spieler " + target.getName() + " befindet sich aktuell in keinem Kampf.");
                    return true;
                }

                gameManager.skipWave(target);
                p.sendMessage("§aDie aktuelle Welle von §e" + target.getName() + " §awurde übersprungen.");
                return true;
            }
        }

        p.sendMessage("§7Nutze: §e/monsterarmy <start|test>");
        return true;
    }
}