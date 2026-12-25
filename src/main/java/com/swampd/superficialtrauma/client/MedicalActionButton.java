package com.swampd.superficialtrauma.client;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

final class MedicalActionButton extends AbstractButton {
    private final Item item;
    private final ResourceLocation iconTexture;
    private final boolean missingRequiredItem;
    private final Runnable onPress;

    MedicalActionButton(
            int x,
            int y,
            Item item,
            Component message,
            boolean missingRequiredItem,
            Runnable onPress
    ) {
        super(x, y, 22, 22, message);
        this.item = item;
        this.iconTexture = null;
        this.missingRequiredItem = missingRequiredItem;
        this.onPress = onPress;
    }

    MedicalActionButton(
            int x,
            int y,
            ResourceLocation iconTexture,
            Component message,
            boolean missingRequiredItem,
            Runnable onPress
    ) {
        super(x, y, 22, 22, message);
        this.item = null;
        this.iconTexture = iconTexture;
        this.missingRequiredItem = missingRequiredItem;
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        if (active) {
            onPress.run();
        }
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        TraumaUi.actionSlot(graphics, x, y, active, isHoveredOrFocused(), false);
        if (!active) {
            RenderSystem.setShaderColor(0.72F, 0.77F, 0.82F, 1.0F);
        }
        if (iconTexture != null) {
            graphics.blit(iconTexture, x + 3, y + 3, 0, 0, 16, 16, 16, 16);
        } else {
            graphics.renderItem(new ItemStack(item), x + 3, y + 3);
        }
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        if (!active) {
            graphics.fill(x + 2, y + 2, x + 20, y + 20, 0x5411202B);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }

    Component tooltip() {
        return getMessage();
    }
}
