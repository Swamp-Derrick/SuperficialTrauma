package com.swampd.superficialtrauma.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

final class HealthPanelTabButton extends AbstractButton {
    private final boolean selected;
    private final Runnable onPress;

    HealthPanelTabButton(
            int x,
            int y,
            int width,
            Component message,
            boolean selected,
            Runnable onPress
    ) {
        super(x, y, width, 18, message);
        this.selected = selected;
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        onPress.run();
    }

    @Override
    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        boolean hover = isHoveredOrFocused();
        int face = selected ? TraumaUi.ACCENT : hover ? TraumaUi.LINE : TraumaUi.RAISED;
        TraumaUi.cut(graphics, getX(), getY() + 2, width, height - 2, 2, face);
        TraumaUi.center(graphics, net.minecraft.client.Minecraft.getInstance().font,
                getMessage(), getX() + 1, getY() + 6, width - 2,
                selected ? TraumaUi.INK : hover ? TraumaUi.TEXT : TraumaUi.MUTED);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
