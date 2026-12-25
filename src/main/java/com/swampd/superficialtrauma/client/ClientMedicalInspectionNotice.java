package com.swampd.superficialtrauma.client;

import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class ClientMedicalInspectionNotice {
    // Server refreshes each active check/action every 10 ticks. Keep the two expiry clocks independent.
    private static final long NOTICE_LIFETIME_MILLIS = 1000L;
    private static final long PAGE_MILLIS = 2000L;
    private static final ActiveNotices NOTICES = new ActiveNotices();

    private ClientMedicalInspectionNotice() {
    }

    public static void update(String newInspectorName, Component newActionItemName) {
        NOTICES.update(newInspectorName, newActionItemName, Util.getMillis());
    }

    public static void render(GuiGraphics graphics, int width, int height) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = Util.getMillis();
        NOTICES.expire(now);
        if (minecraft.player == null || minecraft.options.hideGui || NOTICES.isEmpty()) {
            return;
        }

        boolean healthMenu = minecraft.screen instanceof HealthScreen;
        boolean downed = ClientDownedOverlay.isVisible();
        int step = minecraft.font.lineHeight + 3;
        int bottom = downed ? height - 33 : height - (ClientTreatmentState.isActive() ? 71 : 54);
        // On small downed HUDs there may only be enough room above the main countdown card.
        int lowerLimit = downed ? height / 2 + 38 : 3;
        if (downed && bottom - lowerLimit < step + 7) {
            bottom = height / 2 - 44;
            lowerLimit = 3;
        }
        int maxRows = healthMenu ? 1 : Math.clamp((bottom - lowerLimit - 7) / step, 1, 3);
        List<Component> rows = NOTICES.page(now, maxRows);
        if (healthMenu) {
            // The health panel occupies nearly the entire screen at large GUI scale. Use its
            // bottom margin, leaving the DEV tab and all selectable treatment rows untouched.
            TraumaUi.center(graphics, minecraft.font, rows.getFirst(), 40, height - 9,
                    width - 80, TraumaUi.TEXT);
            return;
        }
        int textWidth = rows.stream().mapToInt(minecraft.font::width).max().orElse(0);
        int cardWidth = Math.max(1, Math.min(width - 10, textWidth + 18));
        int cardHeight = rows.size() * step + 7;
        int left = (width - cardWidth) / 2;
        int top = Math.max(0, bottom - cardHeight);
        TraumaUi.surface(graphics, left, top, cardWidth, cardHeight);
        graphics.fill(left + 2, top + 3, left + 4, top + cardHeight - 3, TraumaUi.ACCENT);
        for (int i = 0; i < rows.size(); i++) {
            TraumaUi.label(graphics, minecraft.font, rows.get(i), left + 10, top + 5 + i * step,
                    cardWidth - 15, TraumaUi.TEXT);
        }
    }

    public static void clear() {
        NOTICES.clear();
    }

    // The packet carries the server-side GameProfile name, not a mutable display name.
    static final class ActiveNotices {
        private final Map<String, Entry> entries = new LinkedHashMap<>();
        private long firstNoticeTime;

        void update(String actor, Component action, long now) {
            if (actor == null || actor.isBlank()) return;
            expire(now);
            if (isEmpty()) firstNoticeTime = now;
            Entry entry = entries.computeIfAbsent(actor, ignored -> new Entry());
            entry.expiresAt = now + NOTICE_LIFETIME_MILLIS;
            if (action != null) {
                entry.action = action;
                entry.actionExpiresAt = entry.expiresAt;
            }
        }

        void expire(long now) {
            entries.values().removeIf(entry -> now >= entry.expiresAt);
        }

        List<Component> page(long now, int maxRows) {
            if (isEmpty()) return List.of();
            var rows = new ArrayList<Component>(entries.size() + 1);
            entries.forEach((actor, entry) -> {
                boolean doingAction = entry.action != null && now < entry.actionExpiresAt;
                if (!doingAction || (entries.size() == 1 && maxRows > 1)) {
                    rows.add(Component.translatable("screen.superficialtrauma.medical_notice.inspection", actor));
                }
                if (doingAction) {
                    rows.add(Component.translatable("screen.superficialtrauma.medical_notice.action", actor, entry.action));
                }
            });
            int pages = Math.ceilDiv(rows.size(), maxRows);
            int start = (int) (((now - firstNoticeTime) / PAGE_MILLIS) % pages) * maxRows;
            return rows.subList(start, Math.min(start + maxRows, rows.size()));
        }

        boolean isEmpty() { return entries.isEmpty(); }
        void clear() { entries.clear(); }

        private static final class Entry {
            long expiresAt;
            long actionExpiresAt;
            Component action;
        }
    }
}
