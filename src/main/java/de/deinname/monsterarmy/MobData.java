package de.deinname.monsterarmy;

import org.bukkit.entity.EntityType;

public class MobData {
    private final EntityType type;
    private final boolean isBaby;

    public MobData(EntityType type, boolean isBaby) {
        this.type = type;
        this.isBaby = isBaby;
    }

    public EntityType getType() { return type; }
    public boolean isBaby() { return isBaby; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        MobData mobData = (MobData) o;
        return isBaby == mobData.isBaby && type == mobData.type;
    }

    @Override
    public int hashCode() {
        return 31 * type.hashCode() + (isBaby ? 1 : 0);
    }
}