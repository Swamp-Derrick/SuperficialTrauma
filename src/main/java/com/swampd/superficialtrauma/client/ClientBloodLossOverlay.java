package com.swampd.superficialtrauma.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;

public final class ClientBloodLossOverlay {
    private static final int DISPLAY_TICKS = 36;
    private static final RandomSource RANDOM = RandomSource.create();
    private static final List<BloodSpot> SPOTS = new ArrayList<>();
    private static int remainingTicks;

    private ClientBloodLossOverlay() {
    }

    public static void trigger(float amount) {
        if (!Float.isFinite(amount) || amount <= 0) return;
        SPOTS.clear();
        int count = amount >= 1.0F ? 3 : 2;
        for (int i = 0; i < count; i++) {
            SPOTS.add(createSpot());
        }
        remainingTicks = DISPLAY_TICKS;
    }

    public static void tick() {
        if (remainingTicks <= 0) {
            return;
        }
        remainingTicks--;
        if (remainingTicks == 0) {
            SPOTS.clear();
        }
    }

    public static void render(GuiGraphics graphics, int screenWidth, int screenHeight, float partialTick) {
        if (remainingTicks <= 0 || SPOTS.isEmpty()) {
            return;
        }

        float life = Mth.clamp((remainingTicks - partialTick) / DISPLAY_TICKS, 0.0F, 1.0F);
        float fade = Mth.clamp(life * 1.35F, 0.0F, 1.0F);
        int shortSide = Math.min(screenWidth, screenHeight);
        graphics.flush();
        var vertices = graphics.bufferSource().getBuffer(RenderType.gui());
        var pose = graphics.pose().last().pose();
        for (BloodSpot spot : SPOTS) {
            int centerX = Math.round(spot.x * screenWidth);
            int centerY = Math.round(spot.y * screenHeight);
            int radius = Math.max(8, Math.round(spot.radius * shortSide));
            for (BloodSpatterShape.Vertex vertex : spot.shape.vertices()) {
                int alpha = Mth.clamp(Math.round(vertex.alpha() * spot.opacity * fade * 255), 0, 255);
                vertices.addVertex(pose, centerX + vertex.x() * radius, centerY + vertex.y() * radius, 0)
                        .setColor(alpha << 24 | vertex.rgb());
            }
        }
        graphics.flush();
    }

    public static void clear() {
        remainingTicks = 0;
        SPOTS.clear();
    }

    private static BloodSpot createSpot() {
        float x;
        float y;
        do {
            x = 0.08F + RANDOM.nextFloat() * 0.84F;
            y = 0.10F + RANDOM.nextFloat() * 0.80F;
        } while (Math.abs(x - 0.5F) < 0.16F && Math.abs(y - 0.5F) < 0.16F);

        return new BloodSpot(
                x,
                y,
                0.025F + RANDOM.nextFloat() * 0.020F,
                0.62F + RANDOM.nextFloat() * 0.18F,
                new BloodSpatterShape(RANDOM.nextLong())
        );
    }

    private record BloodSpot(float x, float y, float radius, float opacity, BloodSpatterShape shape) {
    }
}
