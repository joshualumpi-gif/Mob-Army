package de.deinname.monsterarmy;

import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.*;
import org.bukkit.scheduler.BukkitRunnable;
import org.example.TimerPlugin;

import java.io.File;
import java.io.IOException;
import java.util.*;

public class GameManager {
    private final Main plugin;
    private final Map<UUID, PlayerData> playerData = new HashMap<>();

    private boolean isFarming = false;
    private boolean canConfigure = false;

    private final Set<UUID> fighters = new HashSet<>();
    private final Set<UUID> readyPlayers = new HashSet<>();

    private final Map<UUID, Queue<UUID>> opponentQueues = new HashMap<>();
    private final Map<UUID, UUID> currentOpponent = new HashMap<>();
    private final Map<UUID, Integer> playerCurrentWave = new HashMap<>();
    private final Map<UUID, List<Entity>> activeMobs = new HashMap<>();
    private final Map<UUID, Long> startTimes = new HashMap<>();
    private final Set<UUID> isSpawning = new HashSet<>();

    public GameManager(Main plugin) {
        this.plugin = plugin;
        new BukkitRunnable() {
            @Override
            public void run() {
                saveData();
            }
        }.runTaskTimer(plugin, 600L, 600L);
    }

    public PlayerData getPlayerData(UUID uuid) {
        playerData.putIfAbsent(uuid, new PlayerData());
        return playerData.get(uuid);
    }

    public boolean isFighting(UUID uuid) { return fighters.contains(uuid); }
    public boolean isFarming() { return isFarming; }
    public void setFarming(boolean farming) { this.isFarming = farming; }

    public boolean isCanConfigure() { return canConfigure; }
    public void setCanConfigure(boolean canConfigure) { this.canConfigure = canConfigure; }

    public Set<UUID> getReadyPlayers() { return readyPlayers; }
    public Set<UUID> getFighters() { return fighters; }

    public void togglePlayerReady(Player p) {
        if (readyPlayers.contains(p.getUniqueId())) {
            readyPlayers.remove(p.getUniqueId());
            p.playSound(p.getLocation(), org.bukkit.Sound.BLOCK_NOTE_BLOCK_BASS, 0.3f, 0.8f);
        } else {
            readyPlayers.add(p.getUniqueId());
            p.playSound(p.getLocation(), org.bukkit.Sound.UI_BUTTON_CLICK, 0.4f, 1.5f);
        }
        saveData();
    }

    public void startFightPhase() {
        canConfigure = false;
        long now = System.currentTimeMillis();

        TimerPlugin.getApi().reset();
        TimerPlugin.getApi().setCountUp(true);
        TimerPlugin.getApi().setRunning(true);

        startCompassTask();

        List<UUID> allParticipants = new ArrayList<>();
        for (Player p : Bukkit.getOnlinePlayers()) allParticipants.add(p.getUniqueId());

        for (Player p : Bukkit.getOnlinePlayers()) {
            UUID pUuid = p.getUniqueId();

            fighters.add(pUuid);
            readyPlayers.remove(pUuid);

            Queue<UUID> queue = new LinkedList<>();
            for (UUID other : allParticipants) {
                if (!other.equals(pUuid)) queue.add(other);
            }

            opponentQueues.put(pUuid, queue);
            currentOpponent.put(pUuid, queue.poll());

            plugin.getArenaManager().prepareArena(p);
            p.closeInventory();

            p.setGameMode(GameMode.SURVIVAL);
            p.setInvulnerable(false);

            plugin.getArenaManager().teleportToArena(p);

            startTimes.put(pUuid, now);
            playerCurrentWave.put(pUuid, 1);
            activeMobs.put(pUuid, new ArrayList<>());

            giveCompass(p);
            p.sendTitle("§c§lFIGHT!", "§7Viel Glück!", 10, 60, 20);

            spawnWave(p, 1);
        }
        saveData();
    }

    private void spawnWave(Player p, int waveNum) {
        UUID opponentUuid = currentOpponent.get(p.getUniqueId());
        if (opponentUuid == null) { finishGame(p); return; }

        PlayerData opponentData = getPlayerData(opponentUuid);
        LinkedList<MobData> mobsToSpawn = new LinkedList<>(opponentData.getWave(waveNum));
        World w = plugin.getArenaManager().getPlayerWorld(p.getUniqueId());

        if (w == null) return;
        if (mobsToSpawn.isEmpty()) { Bukkit.getScheduler().runTask(plugin, () -> checkWaveProgress(p, null)); return; }

        isSpawning.add(p.getUniqueId());

        new BukkitRunnable() {
            @Override
            public void run() {
                if (!p.isOnline() || mobsToSpawn.isEmpty()) {
                    isSpawning.remove(p.getUniqueId());
                    this.cancel();
                    if (activeMobs.get(p.getUniqueId()).isEmpty()) checkWaveProgress(p, null);
                    return;
                }

                MobData mobData = mobsToSpawn.poll();
                Location spawnLoc = plugin.getArenaManager().getRandomSpawn(w);
                if(spawnLoc == null) spawnLoc = w.getSpawnLocation();

                Entity ent = w.spawnEntity(spawnLoc, mobData.getType());
                ent.setPersistent(true);

                if (ent instanceof Ageable && mobData.isBaby()) ((Ageable) ent).setBaby();
                else if (ent instanceof Zombie && mobData.isBaby()) ((Zombie) ent).setBaby(true);
                if (ent instanceof Mob) ((Mob) ent).setTarget(p);

                activeMobs.get(p.getUniqueId()).add(ent);
            }
        }.runTaskTimer(plugin, 0L, 8L);
    }

    public void checkWaveProgress(Player p, Entity deadMob) {
        List<Entity> mobs = activeMobs.get(p.getUniqueId());
        if (mobs == null) return;
        if (deadMob != null) mobs.remove(deadMob);

        if (mobs.isEmpty() && !isSpawning.contains(p.getUniqueId())) {
            int current = playerCurrentWave.get(p.getUniqueId());
            if (current >= 3) {
                UUID nextOpponent = opponentQueues.get(p.getUniqueId()).poll();
                currentOpponent.put(p.getUniqueId(), nextOpponent);

                if (nextOpponent == null) { finishGame(p); }
                else {
                    playerCurrentWave.put(p.getUniqueId(), 1);
                    p.sendTitle("§aGegner besiegt!", "§7Nächster Gegner incoming...", 10, 60, 20);
                    p.playSound(p.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.5f, 1f);
                    new BukkitRunnable() { @Override public void run() { if (p.isOnline()) spawnWave(p, 1); } }.runTaskLater(plugin, 60L);
                }
            } else {
                int nextWave = current + 1;
                playerCurrentWave.put(p.getUniqueId(), nextWave);
                p.sendTitle("§aWelle " + current + " erledigt!", "§7Mach dich bereit...", 10, 60, 20);
                p.playSound(p.getLocation(), org.bukkit.Sound.ENTITY_PLAYER_LEVELUP, 0.5f, 1f);
                new BukkitRunnable() { @Override public void run() { if (p.isOnline()) spawnWave(p, nextWave); } }.runTaskLater(plugin, 60L);
            }
        }
    }

    private void finishGame(Player p) {
        long start = startTimes.getOrDefault(p.getUniqueId(), System.currentTimeMillis());
        long durationMillis = System.currentTimeMillis() - start;
        String timeString = String.format("%02d:%02d", (durationMillis / 60000), (durationMillis / 1000) % 60);

        fighters.remove(p.getUniqueId());

        TimerPlugin.getApi().setRunning(false);

        p.sendTitle("§6§lSIEG!", "§eZeit: " + timeString, 10, 100, 20);
        p.playSound(p.getLocation(), org.bukkit.Sound.UI_TOAST_CHALLENGE_COMPLETE, 0.8f, 0.5f);
        p.setGameMode(GameMode.SPECTATOR);
    }

    public void saveData() {
        File file = new File(plugin.getDataFolder(), "data.yml");
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        cfg.set("canConfigure", canConfigure);
        cfg.set("isFarming", isFarming);
        List<String> readyList = new ArrayList<>();
        for (UUID uuid : readyPlayers) readyList.add(uuid.toString());
        cfg.set("readyPlayers", readyList);

        cfg.set("players", null);

        for (Map.Entry<UUID, PlayerData> entry : playerData.entrySet()) {
            String uuid = entry.getKey().toString();
            PlayerData pd = entry.getValue();

            List<String> farmedList = new ArrayList<>();
            for (Map.Entry<MobData, Integer> mobEntry : pd.getFarmedMobs().entrySet()) {
                farmedList.add(mobEntry.getKey().getType().name() + ";" + mobEntry.getKey().isBaby() + ";" + mobEntry.getValue());
            }
            cfg.set("players." + uuid + ".farmed", farmedList);

            for (int i = 1; i <= 3; i++) {
                List<String> waveList = new ArrayList<>();
                for (MobData mob : pd.getWave(i)) { waveList.add(mob.getType().name() + ";" + mob.isBaby()); }
                cfg.set("players." + uuid + ".wave" + i, waveList);
            }
        }
        try { cfg.save(file); } catch (IOException e) { e.printStackTrace(); }
    }

    public void loadData() {
        File file = new File(plugin.getDataFolder(), "data.yml");
        if (!file.exists()) return;
        FileConfiguration cfg = YamlConfiguration.loadConfiguration(file);

        if (cfg.contains("canConfigure")) this.canConfigure = cfg.getBoolean("canConfigure");
        if (cfg.contains("isFarming")) this.isFarming = cfg.getBoolean("isFarming");

        if (cfg.contains("readyPlayers")) {
            for (String uuidStr : cfg.getStringList("readyPlayers")) {
                try { readyPlayers.add(UUID.fromString(uuidStr)); } catch (Exception ignored) {}
            }
        }

        if (cfg.contains("players")) {
            for (String uuidStr : cfg.getConfigurationSection("players").getKeys(false)) {
                UUID uuid;
                try { uuid = UUID.fromString(uuidStr); } catch (Exception e) { continue; }
                PlayerData pd = getPlayerData(uuid);

                for (String entry : cfg.getStringList("players." + uuidStr + ".farmed")) {
                    try {
                        String[] parts = entry.split(";");
                        if (parts.length == 3) {
                            MobData md = new MobData(EntityType.valueOf(parts[0]), Boolean.parseBoolean(parts[1]));
                            int count = Integer.parseInt(parts[2]);
                            for(int i = 0; i < count; i++) pd.addFarmedMob(md);
                        }
                    } catch (Exception ignored) {}
                }
                for (int i = 1; i <= 3; i++) {
                    for (String entry : cfg.getStringList("players." + uuidStr + ".wave" + i)) {
                        try {
                            String[] parts = entry.split(";");
                            if (parts.length == 2) {
                                MobData md = new MobData(EntityType.valueOf(parts[0]), Boolean.parseBoolean(parts[1]));
                                pd.getWave(i).add(md);
                            }
                        } catch (Exception ignored) {}
                    }
                }
            }
        }
    }

    private void giveCompass(Player p) {
        org.bukkit.inventory.ItemStack compass = new org.bukkit.inventory.ItemStack(Material.COMPASS);
        org.bukkit.inventory.meta.ItemMeta meta = compass.getItemMeta();
        meta.setDisplayName("§6Mob-Tracker");
        compass.setItemMeta(meta);
        if (p.getInventory().firstEmpty() == -1) p.getWorld().dropItem(p.getLocation(), compass);
        else p.getInventory().addItem(compass);
    }

    private void startCompassTask() {
        new BukkitRunnable() {
            @Override public void run() {
                if (fighters.isEmpty()) { this.cancel(); return; }
                for (UUID uuid : fighters) {
                    Player p = Bukkit.getPlayer(uuid);
                    if (p != null && p.isOnline()) updateCompassTarget(p);
                }
            }
        }.runTaskTimer(plugin, 0L, 10L);
    }

    private void updateCompassTarget(Player p) {
        List<Entity> mobs = activeMobs.get(p.getUniqueId());
        if (mobs == null || mobs.isEmpty()) return;

        boolean removedAny = mobs.removeIf(e -> e == null || !e.isValid() || e.isDead());

        if (removedAny && mobs.isEmpty()) {
            checkWaveProgress(p, null);
            return;
        }

        Entity nearest = null;
        double minDistanceSq = Double.MAX_VALUE;
        Location pLoc = p.getLocation();

        for (Entity e : mobs) {
            if (e.getWorld().equals(p.getWorld())) {
                double distSq = e.getLocation().distanceSquared(pLoc);
                if (distSq < minDistanceSq) {
                    minDistanceSq = distSq;
                    nearest = e;
                }
            }
        }

        if (nearest != null) {
            p.setCompassTarget(nearest.getLocation());
        } else {
            p.setCompassTarget(p.getWorld().getSpawnLocation());
        }
    }

    public void skipWave(Player p) {
        if (!isFighting(p.getUniqueId())) return;

        List<Entity> mobs = activeMobs.get(p.getUniqueId());
        if (mobs != null) {
            for (Entity e : mobs) {
                if (e != null && e.isValid()) {
                    e.remove();
                }
            }
            mobs.clear();
        }

        checkWaveProgress(p, null);
    }
}