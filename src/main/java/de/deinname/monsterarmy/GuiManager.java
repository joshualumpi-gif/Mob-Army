package de.deinname.monsterarmy;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;

import java.util.*;

public class GuiManager implements Listener {
    private final Main plugin;

    public GuiManager(Main plugin) {
        this.plugin = plugin;
    }

    public void openMainMenu(Player p) {
        Inventory inv = Bukkit.createInventory(null, 27, "§8Waves Configuration");

        if (!plugin.getGameManager().isCanConfigure()) {
            inv.setItem(13, createItem(Material.BARRIER, "§c§lLocked", "§7Wait for the timer to finish!"));
            p.openInventory(inv);
            return;
        }

        PlayerData data = plugin.getGameManager().getPlayerData(p.getUniqueId());

        inv.setItem(11, createItem(Material.DIAMOND_SWORD, "§bWave 1", generateWaveLore(data, 1)));
        inv.setItem(13, createItem(Material.DIAMOND_SWORD, "§bWave 2", generateWaveLore(data, 2)));
        inv.setItem(15, createItem(Material.DIAMOND_SWORD, "§bWave 3", generateWaveLore(data, 3)));

        if (plugin.getGameManager().getReadyPlayers().contains(p.getUniqueId())) {
            inv.setItem(26, createItem(Material.LIME_CONCRETE, "§a§lREADY", Arrays.asList("§7Waiting for other players...", "§eClick again to cancel!")));
        } else {
            inv.setItem(26, createItem(Material.RED_CONCRETE, "§c§lDONE", "§7Click when finished."));
        }

        p.openInventory(inv);
    }

    @EventHandler
    public void onClick(InventoryClickEvent e) {
        if (!(e.getWhoClicked() instanceof Player)) return;
        Player p = (Player) e.getWhoClicked();
        String title = e.getView().getTitle();

        if (title.equals("§8Waves Configuration")) {
            e.setCancelled(true);
            if (e.getCurrentItem() == null) return;

            if (!plugin.getGameManager().isCanConfigure()) {
                p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.5f);
                return;
            }

            if (e.getSlot() == 11) openWaveEditor(p, 1, 0);
            if (e.getSlot() == 13) openWaveEditor(p, 2, 0);
            if (e.getSlot() == 15) openWaveEditor(p, 3, 0);

            if (e.getSlot() == 26) {
                plugin.getGameManager().togglePlayerReady(p);
                openMainMenu(p);
            }
        }
        else if (title.startsWith("§8Wave ")) {
            e.setCancelled(true);
            if (e.getCurrentItem() == null) return;
            ItemStack clicked = e.getCurrentItem();
            if (!clicked.hasItemMeta()) return;

            String cleanTitle = title.replace("§8", "");
            String[] parts = cleanTitle.split(" - ");
            int waveNum = Integer.parseInt(parts[0].replace("Wave ", ""));
            int page = Integer.parseInt(parts[1].replace("Page ", "")) - 1;

            if (clicked.getType() == Material.RED_BED) {
                p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.3f, 1.0f);
                openMainMenu(p);
                return;
            }
            if (clicked.getType() == Material.ARROW) {
                p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.3f, 1.2f);
                if (clicked.getItemMeta().getDisplayName().contains("Next")) openWaveEditor(p, waveNum, page + 1);
                else if (clicked.getItemMeta().getDisplayName().contains("Previous")) openWaveEditor(p, waveNum, page - 1);
                return;
            }

            MobData targetMob = findMobByDisplay(clicked.getItemMeta().getDisplayName());
            if (targetMob != null) {
                PlayerData data = plugin.getGameManager().getPlayerData(p.getUniqueId());
                if (plugin.getGameManager().getReadyPlayers().contains(p.getUniqueId())) {
                    p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.5f);
                    return;
                }

                if (e.isLeftClick()) {
                    if (data.getAvailable(targetMob) > 0) {
                        data.getWave(waveNum).add(targetMob);
                        p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.3f, 1.2f);
                        openWaveEditor(p, waveNum, page);
                    } else {
                        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.5f);
                    }
                } else if (e.isRightClick()) {
                    if (data.getWave(waveNum).contains(targetMob)) {
                        data.getWave(waveNum).remove(targetMob);
                        p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.3f, 0.8f);
                        openWaveEditor(p, waveNum, page);
                    } else {
                        p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.5f);
                    }
                }
            }
        }
    }

    public void openWaveEditor(Player p, int waveNum, int page) {
        Inventory inv = Bukkit.createInventory(null, 54, "§8Wave " + waveNum + " - Page " + (page + 1));
        PlayerData data = plugin.getGameManager().getPlayerData(p.getUniqueId());

        inv.setItem(49, createItem(Material.RED_BED, "§cBack to Menu", Arrays.asList("§7Saves automatically")));

        List<MobData> allMobs = new ArrayList<>(data.getFarmedMobs().keySet());
        allMobs.sort((m1, m2) -> {
            String name1 = m1.getType().name();
            if (m1.isBaby()) name1 = "BABY_" + name1;
            String name2 = m2.getType().name();
            if (m2.isBaby()) name2 = "BABY_" + name2;
            return name1.compareTo(name2);
        });

        int itemsPerPage = 45;
        int startIndex = page * itemsPerPage;
        int endIndex = Math.min(startIndex + itemsPerPage, allMobs.size());

        int slot = 0;
        for (int i = startIndex; i < endIndex; i++) {
            MobData mob = allMobs.get(i);
            int available = data.getAvailable(mob);
            Material eggMat = getSpawnEgg(mob.getType());
            ItemStack item = new ItemStack(eggMat);
            ItemMeta meta = item.getItemMeta();

            String name = mob.getType().name();
            if(mob.isBaby()) name = "Baby " + name;

            meta.setDisplayName("§6" + name);
            List<String> lore = new ArrayList<>();
            int inThisWave = Collections.frequency(data.getWave(waveNum), mob);

            lore.add("§7In this Wave: §e" + inThisWave);
            lore.add("§7Available: §a" + available);
            lore.add("");
            lore.add("§7Left: §aAdd");
            lore.add("§7Right: §cRemove");

            meta.setLore(lore);
            item.setItemMeta(meta);
            item.setAmount(Math.max(1, Math.min(64, inThisWave)));

            inv.setItem(slot++, item);
        }

        if (page > 0) inv.setItem(45, createItem(Material.ARROW, "§e< Previous Page", ""));
        if (endIndex < allMobs.size()) inv.setItem(53, createItem(Material.ARROW, "§eNext Page >", ""));

        p.openInventory(inv);
    }

    private List<String> generateWaveLore(PlayerData data, int waveNum) {
        List<String> lore = new ArrayList<>();
        List<MobData> mobsInWave = data.getWave(waveNum);
        if (mobsInWave.isEmpty()) {
            lore.add("§7(Empty)");
        } else {
            Map<String, Integer> counts = new LinkedHashMap<>();
            for (MobData mob : mobsInWave) {
                String name = mob.getType().name();
                if (mob.isBaby()) name = "Baby " + name;
                name = name.charAt(0) + name.substring(1).toLowerCase().replace("_", " ");
                counts.put(name, counts.getOrDefault(name, 0) + 1);
            }
            lore.add("§7Content:");
            for (Map.Entry<String, Integer> entry : counts.entrySet()) {
                lore.add("§f" + entry.getValue() + "x §7" + entry.getKey());
            }
        }
        lore.add("");
        lore.add("§eClick to edit");
        return lore;
    }

    private MobData findMobByDisplay(String display) {
        String cleanName = display.replace("§6", "");
        boolean isBaby = cleanName.startsWith("Baby ");
        String typeName = cleanName.replace("Baby ", "");
        try { return new MobData(EntityType.valueOf(typeName), isBaby); }
        catch (Exception ex) { return null; }
    }

    private ItemStack createItem(Material mat, String name, List<String> lore) {
        ItemStack item = new ItemStack(mat);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        if(lore != null && !lore.isEmpty()) meta.setLore(lore);
        item.setItemMeta(meta);
        return item;
    }

    private ItemStack createItem(Material mat, String name, String loreStr) {
        return createItem(mat, name, Arrays.asList(loreStr));
    }

    private Material getSpawnEgg(EntityType type) {
        Material mat = Material.getMaterial(type.name() + "_SPAWN_EGG");
        if (mat == null) {
            if (type == EntityType.IRON_GOLEM) return Material.IRON_BLOCK;
            if (type == EntityType.SNOW_GOLEM) return Material.SNOW_BLOCK;
            if (type == EntityType.WITHER) return Material.WITHER_SKELETON_SKULL;
            if (type == EntityType.MOOSHROOM) return Material.MOOSHROOM_SPAWN_EGG;
            return Material.GHAST_SPAWN_EGG;
        }
        return mat;
    }
}