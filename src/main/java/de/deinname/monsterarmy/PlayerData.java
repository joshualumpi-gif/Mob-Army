package de.deinname.monsterarmy;

import java.util.*;

public class PlayerData {
    private final Map<MobData, Integer> farmedMobs = new HashMap<>();
    private final List<MobData> wave1 = new ArrayList<>();
    private final List<MobData> wave2 = new ArrayList<>();
    private final List<MobData> wave3 = new ArrayList<>();

    public void addFarmedMob(MobData mob) {
        farmedMobs.put(mob, farmedMobs.getOrDefault(mob, 0) + 1);
    }

    public Map<MobData, Integer> getFarmedMobs() { return farmedMobs; }

    public List<MobData> getWave(int waveNumber) {
        if (waveNumber == 1) return wave1;
        if (waveNumber == 2) return wave2;
        return wave3;
    }

    public int getUsedCount(MobData mob) {
        int count = 0;
        count += Collections.frequency(wave1, mob);
        count += Collections.frequency(wave2, mob);
        count += Collections.frequency(wave3, mob);
        return count;
    }

    public int getAvailable(MobData mob) {
        return farmedMobs.getOrDefault(mob, 0) - getUsedCount(mob);
    }
}