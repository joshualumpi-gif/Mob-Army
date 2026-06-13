package de.deinname.monsterarmy;

import org.bukkit.Sound;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

public class WaveCommand implements CommandExecutor {
    private final Main plugin;

    public WaveCommand(Main plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command cmd, String label, String[] args) {
        if (!(sender instanceof Player)) {
            return true;
        }

        Player p = (Player) sender;

        if (args.length > 0 && args[0].equalsIgnoreCase("config")) {
            plugin.getGuiManager().openMainMenu(p);

            p.playSound(p.getLocation(), Sound.UI_BUTTON_CLICK, 0.3f, 1.2f);
            return true;
        }

        p.playSound(p.getLocation(), Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.5f);
        return true;
    }
}