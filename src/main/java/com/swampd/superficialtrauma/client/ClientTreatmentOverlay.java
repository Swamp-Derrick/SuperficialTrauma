package com.swampd.superficialtrauma.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

public final class ClientTreatmentOverlay {
    private ClientTreatmentOverlay() {
    }

    public static void render(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!ClientTreatmentState.isActive()
                || minecraft.player == null
                || minecraft.screen instanceof HealthScreen) {
            return;
        }

        ClientTreatmentState.ActiveTreatment active = ClientTreatmentState.activeTreatment();
        Component message = Component.translatable(
                "screen.superficialtrauma.health.treatment_progress",
                Component.translatable(active.action().translationKey(active.procedure())),
                String.format(java.util.Locale.ROOT, "%.1f", ClientTreatmentState.remainingSeconds())
        );
        int cardWidth = Math.max(1, Math.min(width - 10, minecraft.font.width(message) + 30));
        int x = (width - cardWidth) / 2;
        int y = height - 68;
        int h = minecraft.font.lineHeight + 12;
        TraumaUi.surface(graphics, x, y, cardWidth, h);
        graphics.fill(x + 3, y + 3, x + 16, y + h - 3, TraumaUi.RAISED);
        TraumaUi.cross(graphics, x + 6, y + (h - 7) / 2, 7, TraumaUi.ACCENT);
        TraumaUi.label(graphics, minecraft.font, message, x + 21, y + 6, cardWidth - 26, TraumaUi.TEXT);
    }
}
