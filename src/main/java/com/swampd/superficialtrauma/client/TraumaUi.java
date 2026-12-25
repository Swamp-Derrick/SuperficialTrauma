package com.swampd.superficialtrauma.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/** Shared drawing primitives in scaled GUI pixels. */
final class TraumaUi {
    static final int TEXT = 0xFFF2F6EE;
    static final int MUTED = 0xFFB2C8CE;
    static final int FAINT = 0xFF829DA8;
    static final int ACCENT = 0xFF6FE4CB;
    static final int GOLD = 0xFFFFCB79;
    static final int RED = 0xFFFF897A;
    static final int BG = 0xFF0C171F;
    static final int PANEL = 0xFF152630;
    static final int RAISED = 0xFF213943;
    static final int LINE = 0xFF35515C;
    static final int INK = 0xFF0A1B22;

    private TraumaUi() {}

    // A one- or two-step cut keeps corners sharp even with nearest-neighbour GUI scaling.
    static void cut(GuiGraphics g, int x, int y, int w, int h, int corner, int color) {
        if (w <= 0 || h <= 0) return;
        int c = Math.min(corner, Math.min(w, h) / 2);
        if (c == 0) {
            g.fill(x, y, x + w, y + h, color);
            return;
        }
        g.fill(x + c, y, x + w - c, y + 1, color);
        if (c > 1) {
            g.fill(x + 1, y + 1, x + w - 1, y + c, color);
            g.fill(x + 1, y + h - c, x + w - 1, y + h - 1, color);
        }
        g.fill(x, y + c, x + w, y + h - c, color);
        g.fill(x + c, y + h - 1, x + w - c, y + h, color);
    }

    static void frame(GuiGraphics g, int x, int y, int w, int h) {
        cut(g, x - 2, y + 1, w + 4, h + 3, 4, 0x4000090F);
        cut(g, x, y + 2, w, h, 3, 0xA0040D12);
        cut(g, x, y, w, h, 3, 0xFF47636C);
        cut(g, x + 1, y + 1, w - 2, h - 2, 2, BG);
        g.fillGradient(x + 2, y + 2, x + w - 2, y + Math.min(h / 2, 42), 0x7523474D, 0x0023474D);
        g.fill(x + 5, y, x + 24, y + 1, ACCENT);
    }

    static void surface(GuiGraphics g, int x, int y, int w, int h) {
        cut(g, x, y, w, h, 2, PANEL);
        g.fill(x + 2, y, x + w - 2, y + 1, 0xFF29404A);
    }

    static void tile(GuiGraphics g, int x, int y, int w, int h, boolean hover, boolean selected) {
        int edge = hover ? 0xFFA2F1E0 : selected ? ACCENT : LINE;
        int face = selected ? 0xFF204941 : hover ? 0xFF2D4B55 : RAISED;
        cut(g, x, y, w, h, 2, edge);
        cut(g, x + 1, y + 1, w - 2, h - 2, 1, face);
    }

    static void slot(GuiGraphics g, int x, int y, int w, int h, boolean hover) {
        cut(g, x, y, w, h, 1, hover ? ACCENT : LINE);
        cut(g, x + 1, y + 1, w - 2, h - 2, 1, hover ? RAISED : 0xFF0D1B24);
    }

    static void cross(GuiGraphics g, int x, int y, int size, int color) {
        int arm = Math.max(1, size / 3);
        g.fill(x + arm, y, x + size - arm, y + size, color);
        g.fill(x, y + arm, x + size, y + size - arm, color);
    }

    static void bar(GuiGraphics g, int x, int y, int w, int h, double fraction, int color) {
        int filled = (int) Math.round(w * Mth.clamp(fraction, 0.0, 1.0));
        cut(g, x, y, w, h, h >= 4 ? 1 : 0, 0xFF08151C);
        if (filled > 0) cut(g, x, y, filled, h, h >= 4 ? 1 : 0, color);
    }

    static void actionSlot(GuiGraphics g, int x, int y, boolean active, boolean hover, boolean remove) {
        if (!active) {
            cut(g, x, y, 22, 22, 2, 0xFF101E27);
        } else if (remove) {
            cut(g, x, y, 22, 22, 2, hover ? TEXT : RED);
            cut(g, x + 1, y + 1, 20, 20, 1, 0xFF5C3036);
            g.fill(x + 15, y + 2, x + 20, y + 4, RED);
        } else {
            tile(g, x, y, 22, 22, hover, false);
            g.fill(x + 7, y + 21, x + 15, y + 22, ACCENT);
        }
    }

    static void label(GuiGraphics g, Font font, Component text, int x, int y, int maxWidth, int color) {
        if (maxWidth <= 0) return;
        int width = font.width(text);
        if (width <= maxWidth) {
            g.drawString(font, text, x, y, color, false);
            return;
        }
        float scale = Math.max(0.70F, (float) maxWidth / width);
        g.pose().pushPose();
        g.pose().translate(x, y + (1 - scale) * 4, 0);
        g.pose().scale(scale, scale, 1);
        g.drawString(font, font.plainSubstrByWidth(text.getString(), (int) (maxWidth / scale)), 0, 0, color, false);
        g.pose().popPose();
    }

    static void center(GuiGraphics g, Font font, Component text, int x, int y, int w, int color) {
        label(g, font, text, x + Math.max(0, (w - font.width(text)) / 2), y, w, color);
    }

    static Button button(Component message, Button.OnPress action, int x, int y, int w, int h) {
        return new Button(Button.builder(message, action).bounds(x, y, w, h)) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                boolean hover = active && isHoveredOrFocused();
                int color = active ? (hover ? 0xFFA0F5DD : ACCENT) : RAISED;
                cut(g, getX(), getY() + 1, width, height, 2, 0xFF08151A);
                cut(g, getX(), getY(), width, height, 2, color);
                center(g, Minecraft.getInstance().font, getMessage(), getX() + 2,
                        getY() + (height - 8) / 2, width - 4, active ? INK : FAINT);
            }
        };
    }
}
