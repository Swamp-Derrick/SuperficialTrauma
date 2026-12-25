package com.swampd.superficialtrauma.common.damage;

import java.util.Locale;

public enum DamageKind {
    UNKNOWN,
    BLUNT,
    SHARP,
    PUNCTURE,
    CRUSH,
    FROSTBITE,
    BURN,
    EXPLOSION,
    CGM_LOW_VELOCITY,
    CGM_HIGH_VELOCITY,
    CGM_SHOTGUN,
    CGM_UNCLASSIFIED,
    TACZ_LOW_VELOCITY,
    TACZ_HIGH_VELOCITY,
    TACZ_SHOTGUN,
    TACZ_UNCLASSIFIED,
    DEFERRED;

    public boolean isBullet() { return name().startsWith("CGM_") || name().startsWith("TACZ_"); }
    public boolean isShotgun() { return this == CGM_SHOTGUN || this == TACZ_SHOTGUN; }

    public String serializedName() {
        return name().toLowerCase(Locale.ROOT);
    }

    public String translationKey() {
        return "damage_kind.superficialtrauma." + serializedName().replace("tacz_", "cgm_");
    }

    public static DamageKind fromSerializedName(String name) {
        for (DamageKind kind : values()) {
            if (kind.serializedName().equals(name)) {
                return kind;
            }
        }
        return UNKNOWN;
    }
}
