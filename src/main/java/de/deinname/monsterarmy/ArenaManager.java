package de.deinname.monsterarmy;

import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitRunnable;
import java.io.File;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;

public class ArenaManager {
    private final Main plugin;
    private final List<Location> fixedMobSpawns = new ArrayList<>();
    private final Map<UUID, World> playerWorlds = new HashMap<>();

    private final Set<Location> playerPlacedBlocks = new HashSet<>();

    public ArenaManager(Main plugin) {
        this.plugin = plugin;
        setupFixedCoordinates();
    }

    private void setupFixedCoordinates() {
        fixedMobSpawns.add(new Location(null, 760, 35, 710));
        fixedMobSpawns.add(new Location(null, 792, 35, 710));
        fixedMobSpawns.add(new Location(null, 758, 48, 710));
        fixedMobSpawns.add(new Location(null, 758, 48, 745));
        fixedMobSpawns.add(new Location(null, 793, 48, 745));
        fixedMobSpawns.add(new Location(null, 793, 48, 710));
    }

    public World getPlayerWorld(UUID uuid) {
        if (playerWorlds.containsKey(uuid)) return playerWorlds.get(uuid);
        Player p = Bukkit.getPlayer(uuid);
        if (p != null) {
            World w = Bukkit.getWorld("arena_" + p.getName());
            if (w != null) {
                playerWorlds.put(uuid, w);
                return w;
            }
        }
        return null;
    }

    public void prepareArena(Player p) {
        String templateName = "arena_template";
        String targetName = "arena_" + p.getName();
        File source = new File(Bukkit.getWorldContainer(), templateName);
        File target = new File(Bukkit.getWorldContainer(), targetName);

        if (!source.exists()) return;

        World existing = Bukkit.getWorld(targetName);
        if (existing != null) Bukkit.unloadWorld(existing, false);

        try {
            if(target.exists()) deleteDirectory(target.toPath());
            copyDirectory(source.toPath(), target.toPath());
            new File(target, "uid.dat").delete();

            World world = Bukkit.createWorld(new WorldCreator(targetName));
            if (world != null) {
                world.setAutoSave(false);
                world.setDifficulty(Difficulty.NORMAL);
                world.setGameRule(GameRule.MOB_GRIEFING, false);
                world.setGameRule(GameRule.DO_FIRE_TICK, false);
                world.setGameRule(GameRule.RANDOM_TICK_SPEED, 0);
                world.setGameRule(GameRule.DO_MOB_SPAWNING, false);
                world.setGameRule(GameRule.DO_DAYLIGHT_CYCLE, false);
                world.setGameRule(GameRule.DO_WEATHER_CYCLE, false);
                playerWorlds.put(p.getUniqueId(), world);
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    public void teleportToArena(Player p) {
        World w = getPlayerWorld(p.getUniqueId());
        if (w == null) return;

        p.teleport(new Location(w, 775.5, 55.1, 702.4, 0f, 0f));
        p.setGameMode(GameMode.SURVIVAL);
    }

    public void handleDeath(Player p) {
        World w = getPlayerWorld(p.getUniqueId());
        if (w == null) return;

        Location spawnPoint = new Location(w, 775, 51, 727);

        p.setHealth(20);
        p.setFoodLevel(20);

        p.setGameMode(GameMode.ADVENTURE);
        p.setInvulnerable(true);
        p.setAllowFlight(false);
        p.setFlying(false);

        for (org.bukkit.entity.Entity entity : w.getEntities()) {
            if (entity instanceof org.bukkit.entity.Mob) {
                ((org.bukkit.entity.Mob) entity).setTarget(null);
            }
        }

        p.teleport(spawnPoint);
        setCageBlocks(w, Material.BLUE_STAINED_GLASS_PANE);

        new BukkitRunnable() {
            int seconds = 20;
            @Override public void run() {
                if (!p.isOnline()) {
                    setCageBlocks(w, Material.AIR);
                    cancel();
                    return;
                }

                p.sendTitle("§c" + seconds, "§7Warten auf Respawn...", 0, 25, 0);
                seconds--;

                if (seconds < 0) {
                    setCageBlocks(w, Material.AIR);

                    // Käfig weg -> Wieder angreifbar und im Survival
                    p.setGameMode(GameMode.SURVIVAL);
                    p.setInvulnerable(false);
                    p.sendMessage("§aViel Glück!");

                    cancel();
                }
            }
        }.runTaskTimer(plugin, 0L, 20L);
    }

    private void setCageBlocks(World w, Material material) {
        int centerX = 775;
        int centerY = 51;
        int centerZ = 727;

        for (int y = centerY; y < centerY + 3; y++) {
            for (int x = centerX - 1; x <= centerX + 1; x++) {
                for (int z = centerZ - 1; z <= centerZ + 1; z++) {
                    if (x == centerX && z == centerZ) continue;
                    w.getBlockAt(x, y, z).setType(material);
                }
            }
        }
    }

    public Location getRandomSpawn(World world) {
        if (world == null) return null;
        Location base = fixedMobSpawns.get(new Random().nextInt(fixedMobSpawns.size()));
        return new Location(world, base.getX(), base.getY(), base.getZ(), base.getYaw(), base.getPitch());
    }

    public void trackBlock(Location loc) { playerPlacedBlocks.add(loc); }
    public void removeTrackedBlock(Location loc) { playerPlacedBlocks.remove(loc); }
    public boolean canBreak(Location loc) { return playerPlacedBlocks.contains(loc); }

    private void deleteDirectory(Path path) throws IOException {
        if (!Files.exists(path)) return;
        Files.walkFileTree(path, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.delete(file); return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.delete(dir); return FileVisitResult.CONTINUE;
            }
        });
    }

    private void copyDirectory(Path source, Path target) throws IOException {
        Files.walkFileTree(source, new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) throws IOException {
                Files.createDirectories(target.resolve(source.relativize(dir))); return FileVisitResult.CONTINUE;
            }
            @Override public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                String fName = file.getFileName().toString();
                if(!fName.equals("uid.dat") && !fName.equals("session.lock"))
                    Files.copy(file, target.resolve(source.relativize(file)));
                return FileVisitResult.CONTINUE;
            }
        });
    }
}