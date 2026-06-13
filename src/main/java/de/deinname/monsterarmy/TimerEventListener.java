package de.deinname.monsterarmy;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.example.events.TimerFinishEvent;
import org.example.events.TimerStartEvent;

public class TimerEventListener implements Listener {
    private final Main plugin;

    public TimerEventListener(Main plugin) {
        this.plugin = plugin;
    }

    @EventHandler
    public void onTimerStart(TimerStartEvent e) {
        plugin.getGameManager().setFarming(true);
        Bukkit.broadcastMessage("§aDie Farming-Phase hat begonnen! Sammelt eure Armee.");
    }

    @EventHandler
    public void onTimerFinish(TimerFinishEvent e) {
        plugin.getGameManager().setFarming(false);
        plugin.getGameManager().setCanConfigure(true);

        for (Player p : Bukkit.getOnlinePlayers()) {
            p.setGameMode(GameMode.ADVENTURE);
            p.setInvulnerable(true);
        }

        Bukkit.broadcastMessage("§cDie Zeit ist abgelaufen!");
        Bukkit.broadcastMessage("§eMobs zählen ab sofort nicht mehr. Nutzt §b/wave config§e, um eure Wellen einzustellen.");
    }
}