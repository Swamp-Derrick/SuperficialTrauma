package com.swampd.superficialtrauma.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.swampd.superficialtrauma.common.init.ModItems;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

final class DefibrillationChargeButton extends AbstractButton {
    enum VisualState {
        IDLE,
        CHARGING,
        READY
    }

    private final Runnable onPress;
    private final Supplier<VisualState> visualState;
    private final DoubleSupplier progress;
    private final Supplier<Component> label;
    private final Supplier<Component> disabledTooltip;

    DefibrillationChargeButton(
            int x,
            int y,
            int width,
            Runnable onPress,
            Supplier<VisualState> visualState,
            DoubleSupplier progress,
            Supplier<Component> label,
            Supplier<Component> disabledTooltip
    ) {
        super(x, y, width, 24, Component.empty());
        this.onPress = onPress;
        this.visualState = visualState;
        this.progress = progress;
        this.label = label;
        this.disabledTooltip = disabledTooltip;
    }

    @Override
    public void onPress() {
        if (active && visualState.get() == VisualState.IDLE) {
            onPress.run();
        }
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        VisualState state = visualState.get();
        int x = getX();
        int y = getY();
        boolean idle = state == VisualState.IDLE;
        if (active || !idle) {
            TraumaUi.tile(graphics, x, y, width, height, isHoveredOrFocused(), state == VisualState.READY);
        } else {
            TraumaUi.cut(graphics, x, y, width, height, 2, TraumaUi.BG);
        }
        if (!idle) {
            boolean ready = state == VisualState.READY;
            TraumaUi.bar(graphics, x + 3, y + height - 4, width - 6, 2,
                    ready ? 1.0 : progress.getAsDouble(), ready ? TraumaUi.ACCENT : TraumaUi.GOLD);
        }

        if (!active && state == VisualState.IDLE) {
            RenderSystem.setShaderColor(0.45F, 0.45F, 0.45F, 1.0F);
        }
        graphics.renderItem(new ItemStack(ModItems.DEFIBRILLATOR.get()), x + 4, y + 4);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        Font font = Minecraft.getInstance().font;
        TraumaUi.center(graphics, font, label.get(), x + 21, y + 8, width - 25,
                active ? state == VisualState.CHARGING ? TraumaUi.GOLD : TraumaUi.TEXT : TraumaUi.FAINT);
    }

    Component tooltip() {
        return ModItems.DEFIBRILLATOR.get().getDescription();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
