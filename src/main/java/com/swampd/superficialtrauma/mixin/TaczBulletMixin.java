package com.swampd.superficialtrauma.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.swampd.superficialtrauma.common.compat.*;
import com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import org.apache.commons.lang3.tuple.Pair;
import org.spongepowered.asm.mixin.*;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.tacz.guns.entity.EntityKineticBullet", remap = false)
public abstract class TaczBulletMixin implements TaczBulletMetadata {
    @Shadow private ResourceLocation ammoId;
    @Shadow private ResourceLocation gunId;
    @Shadow private boolean explosion;
    @Unique private String st$weaponName = "";
    @Unique private long st$dischargeId;
    @Override public ResourceLocation st$ammoId() { return ammoId; }
    @Override public ResourceLocation st$gunId() { return gunId; }
    @Override public String st$weaponName() { return st$weaponName; }
    @Override public long st$dischargeId() { return st$dischargeId; }
    @Override public boolean st$explosive() { return explosion; }

    @Inject(method = "<init>(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;Lnet/minecraft/resources/ResourceLocation;ZLcom/tacz/guns/resource/pojo/data/gun/GunData;Lcom/tacz/guns/resource/pojo/data/gun/BulletData;)V", at = @At("RETURN"))
    private void st$captureWeapon(EntityType<?> type, Level level, LivingEntity shooter, ItemStack weapon,
                                  ResourceLocation ammo, ResourceLocation gun, ResourceLocation display, boolean tracer,
                                  @Coerce Object gunData, @Coerce Object bulletData, CallbackInfo ci) {
        if (!level.isClientSide) {
            st$weaponName = WeaponNameSnapshot.capture(weapon, level.registryAccess());
            st$dischargeId = TaczGunEvents.dischargeId(shooter, weapon);
        }
    }

    @WrapMethod(method = "onHitEntity")
    private void st$impact(@Coerce EntityHitResult result, Vec3 start, Vec3 end, Operation<Void> original) {
        try (var ignored = TaczDamageBatch.impact((Entity) (Object) this, result)) {
            original.call(result, start, end);
        }
    }

    @WrapMethod(method = "tacAttackEntity")
    private void st$merge(@Coerce Object parts, float damage, Pair<DamageSource, DamageSource> sources, Operation<Void> original) {
        try (var ignored = TaczDamageBatch.begin((Entity) (Object) this, parts, sources)) {
            original.call(parts, damage, sources);
        }
    }
}
