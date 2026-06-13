package de.deinname.monsterarmy;

import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.PlayerDeathEvent;

import java.util.UUID;

public class GameListener implements Listener {
    private final Main plugin;

    public GameListener(Main plugin) { this.plugin = plugin; }

    @EventHandler
    public void onMobKill(EntityDeathEvent e) {
        if (e.getEntity().getKiller() != null) {
            Player p = e.getEntity().getKiller();

            if (plugin.getGameManager().isFarming() && !plugin.getGameManager().isFighting(p.getUniqueId())) {
                MobData md = new MobData(e.getEntity().getType(),
                        (e.getEntity() instanceof Ageable && !((Ageable)e.getEntity()).isAdult()) ||
                                (e.getEntity() instanceof Zombie && ((Zombie)e.getEntity()).isBaby()));

                plugin.getGameManager().getPlayerData(p.getUniqueId()).addFarmedMob(md);
            }
        }

        Entity deadEntity = e.getEntity();
        for (UUID fighterUuid : plugin.getGameManager().getFighters()) {
            Player p = Bukkit.getPlayer(fighterUuid);
            if (p != null) {
                World pw = plugin.getArenaManager().getPlayerWorld(p.getUniqueId());
                if (pw != null && pw.equals(deadEntity.getWorld())) {
                    plugin.getGameManager().checkWaveProgress(p, deadEntity);
                    e.getDrops().clear();
                    e.setDroppedExp(0);
                    break;
                }
            }
        }
    }

    @EventHandler
    public void onBlockBreak(BlockBreakEvent e) {
        if (plugin.getGameManager().isFighting(e.getPlayer().getUniqueId())) {
            if (!plugin.getArenaManager().canBreak(e.getBlock().getLocation())) {
                e.setCancelled(true);
            } else {
                plugin.getArenaManager().removeTrackedBlock(e.getBlock().getLocation());
            }
        }
    }

    @EventHandler
    public void onBlockPlace(BlockPlaceEvent e) {
        if (plugin.getGameManager().isFighting(e.getPlayer().getUniqueId())) {
            plugin.getArenaManager().trackBlock(e.getBlock().getLocation());
        }
    }

    @EventHandler
    public void onEntityExplode(EntityExplodeEvent e) {
        if (e.getLocation().getWorld().getName().startsWith("arena_")) e.blockList().clear();
    }

    @EventHandler
    public void onBlockExplode(BlockExplodeEvent e) {
        if (e.getBlock().getWorld().getName().startsWith("arena_")) e.blockList().clear();
    }

    @EventHandler
    public void onPlayerDeath(PlayerDeathEvent e) {
        if (plugin.getGameManager().isFighting(e.getEntity().getUniqueId())) {
            e.setKeepInventory(true);
            e.getDrops().clear();
            e.setCancelled(true);
            plugin.getArenaManager().handleDeath(e.getEntity());
        }
    }
}