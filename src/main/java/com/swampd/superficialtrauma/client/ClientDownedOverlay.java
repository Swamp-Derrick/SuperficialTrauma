package com.swampd.superficialtrauma.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.Locale;

public final class ClientDownedOverlay {
    private static final int MAX_BACKGROUND_ALPHA = 255;
    private static final float FADE_DELAY_PROGRESS = 0.15F;

    private ClientDownedOverlay() {
    }

    public static void render(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isVisible()) {
            return;
        }

        graphics.pose().pushPose();
        graphics.pose().translate(0.0F, 0.0F, 1000.0F);
        float progress = ClientDownedPoses.transitionProgress(minecraft.player.getId());
        float fadeProgress = Mth.clamp(
                (progress - FADE_DELAY_PROGRESS) / (1.0F - FADE_DELAY_PROGRESS),
                0.0F,
                1.0F
        );
        float easedProgress = smoothStep(fadeProgress);
        int backgroundAlpha = Mth.clamp(
                Math.round(MAX_BACKGROUND_ALPHA * easedProgress),
                0,
                MAX_BACKGROUND_ALPHA
        );
        graphics.fill(0, 0, width, height, backgroundAlpha << 24);

        float textProgress = Mth.clamp((progress - 0.65F) / 0.35F, 0.0F, 1.0F);
        int textAlpha = Mth.clamp(Math.round(255.0F * textProgress), 4, 255);
        var state = ClientBodyState.snapshot();
        long gameTime = minecraft.level == null ? 0L : minecraft.level.getGameTime();
        int signal = switch (state.lifeState()) {
            case CARDIAC_ARREST, VENTRICULAR_FIBRILLATION, BRAIN_DEAD -> TraumaUi.RED;
            case AWAKENING, ACTIVE -> TraumaUi.ACCENT;
            case INCAPACITATED -> TraumaUi.GOLD;
        };
        Component title = Component.translatable("screen.superficialtrauma.downed.title");
        Component status = secondaryStatus(state);
        Component countdown = Component.translatable("screen.superficialtrauma.downed.total_countdown",
                String.format(Locale.ROOT, "%.1f", state.totalDownedDangerRemainingTicks(gameTime) / 20.0F));
        boolean canGiveUp = giveUpEligible(state.lifeState());
        Font font = minecraft.font;
        int centerX = width / 2;
        int centerY = height / 2 - 2;
        int contentWidth = Math.max(font.width(countdown), Math.max(font.width(title), font.width(status)));
        int cardWidth = Math.max(1, Math.min(width - 16, Math.max(178, contentWidth + 40)));
        int left = centerX - cardWidth / 2;
        int right = left + cardWidth;
        int top = centerY - 37;
        int bottom = centerY + 20;
        // Fade the medical card together with its lettering.
        TraumaUi.cut(graphics, left, top, cardWidth, bottom - top, 3, tint(TraumaUi.PANEL, textAlpha));
        graphics.fill(left + 3, top, right - 3, top + 1, tint(TraumaUi.LINE, textAlpha));
        graphics.fill(left + 3, top, left + 24, top + 1, tint(signal, textAlpha));
        TraumaUi.cross(graphics, left + 9, top + 8, 7, tint(signal, textAlpha));
        TraumaUi.center(graphics, font, title, left + 20, top + 8, cardWidth - 40, tint(TraumaUi.TEXT, textAlpha));
        TraumaUi.center(graphics, font, status, left + 10, top + 22, cardWidth - 20, tint(signal, textAlpha));
        graphics.fill(left + 8, top + 36, right - 8, top + 37, tint(TraumaUi.LINE, textAlpha));
        TraumaUi.center(graphics, font, countdown, left + 9, top + 42, cardWidth - 18, tint(TraumaUi.TEXT, textAlpha));
        if (canGiveUp) {
            Component giveUpText = ClientGiveUpState.isActive()
                    ? Component.translatable("screen.superficialtrauma.downed.give_up_progress",
                            String.format(Locale.ROOT, "%.1f", ClientGiveUpState.remainingSeconds()))
                    : Component.translatable("screen.superficialtrauma.downed.give_up_hint");
            TraumaUi.center(graphics, font, giveUpText, 8, bottom + 7, width - 16,
                    tint(ClientGiveUpState.isActive() ? TraumaUi.GOLD : TraumaUi.MUTED, textAlpha));
        }
        TraumaUi.center(graphics, font, Component.translatable("screen.superficialtrauma.downed.health_hint"),
                8, height - 28, width - 16, tint(TraumaUi.MUTED, textAlpha));
        graphics.pose().popPose();
    }

    private static int tint(int color, int alpha) {
        return (alpha << 24) | (color & 0xFFFFFF);
    }

    public static boolean isVisible() {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.player != null
                && ClientDownedPoses.get(minecraft.player.getId()).isPresent();
    }

    private static float smoothStep(float value) {
        float clamped = Mth.clamp(value, 0.0F, 1.0F);
        return clamped * clamped * (3.0F - 2.0F * clamped);
    }

    private static Component secondaryStatus(
            com.swampd.superficialtrauma.common.body.BodyState state
    ) {
        if (state.lifeState()
                == com.swampd.superficialtrauma.common.body.BodyLifeState.INCAPACITATED) {
            return Component.translatable(state.collapseReason().translationKey());
        }
        return Component.translatable(
                "life_state.superficialtrauma." + state.lifeState().serializedName()
        );
    }

    private static boolean giveUpEligible(
            com.swampd.superficialtrauma.common.body.BodyLifeState lifeState
    ) {
        return switch (lifeState) {
            case INCAPACITATED, CARDIAC_ARREST, VENTRICULAR_FIBRILLATION -> true;
            case ACTIVE, AWAKENING, BRAIN_DEAD -> false;
        };
    }
}
