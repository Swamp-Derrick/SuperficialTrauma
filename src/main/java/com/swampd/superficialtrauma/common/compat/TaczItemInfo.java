package com.swampd.superficialtrauma.common.compat;

import net.minecraft.world.item.ItemStack;
import net.minecraft.resources.ResourceLocation;
import java.util.Optional;

/** Admin inspection of pack IDs without requiring a live shot or confusing them with base item IDs. */
public record TaczItemInfo(String ammoId, String gunId) {
    public static Optional<TaczItemInfo> inspect(ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        try {
            var gunType = Class.forName("com.tacz.guns.api.item.IGun");
            if (gunType.isInstance(stack.getItem())) {
                var id = (ResourceLocation) gunType.getMethod("getGunId", ItemStack.class).invoke(stack.getItem(), stack);
                var index = (Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI")
                        .getMethod("getCommonGunIndex", ResourceLocation.class).invoke(null, id);
                if (index.isEmpty()) return Optional.of(new TaczItemInfo("unknown", String.valueOf(id)));
                Object data = index.get().getClass().getMethod("getGunData").invoke(index.get());
                return Optional.of(new TaczItemInfo(String.valueOf(data.getClass().getMethod("getAmmoId").invoke(data)), String.valueOf(id)));
            }
            var ammoType = Class.forName("com.tacz.guns.api.item.IAmmo");
            if (ammoType.isInstance(stack.getItem())) return Optional.of(new TaczItemInfo(String.valueOf(
                    ammoType.getMethod("getAmmoId", ItemStack.class).invoke(stack.getItem(), stack)), "none"));
        } catch (ClassNotFoundException absent) { return Optional.empty(); }
        catch (ReflectiveOperationException e) { throw new IllegalStateException("Cannot inspect TACZ item", e); }
        return Optional.empty();
    }
}
