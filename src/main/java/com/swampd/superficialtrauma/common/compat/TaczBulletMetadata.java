package com.swampd.superficialtrauma.common.compat;

import net.minecraft.resources.ResourceLocation;

/** Implemented only by the optional projectile mixin; no TACZ classes link on a vanilla install. */
public interface TaczBulletMetadata {
    ResourceLocation st$ammoId();
    ResourceLocation st$gunId();
    String st$weaponName();
    long st$dischargeId();
    boolean st$explosive();
}
