package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.body.DowningHitRecord;
import com.swampd.superficialtrauma.common.body.WoundHistoryEntry;
import com.swampd.superficialtrauma.common.damage.BulletHitLocation;
import com.swampd.superficialtrauma.common.forensics.AutopsyAction;
import com.swampd.superficialtrauma.common.forensics.AutopsyReport;
import com.swampd.superficialtrauma.common.init.ModItems;
import com.swampd.superficialtrauma.network.ModNetworking;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.registries.BuiltInRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Locale;

public final class AutopsyScreen extends Screen {
    private static final int TEXT_COLOR = TraumaUi.TEXT;
    private static final int MUTED_COLOR = TraumaUi.MUTED;
    private static final int ACCENT_COLOR = TraumaUi.GOLD;
    private static final int SUCCESS_COLOR = TraumaUi.ACCENT;
    private static final int EXAM_BUTTON_HEIGHT = 34;

    private AutopsyReport report;
    private Button penlightButton;
    private Button checklistButton;
    private int panelLeft;
    private int panelTop;
    private int panelWidth;
    private int panelHeight;
    private int informationWidth;
    private int operationsLeft;
    private int operationsWidth;
    private double informationScroll;
    private int informationMaxScroll;
    private boolean draggingInformation;

    public AutopsyScreen(AutopsyReport report) {
        super(Component.translatable("screen.superficialtrauma.autopsy.title", report.ownerName()));
        this.report = report;
    }

    @Override
    protected void init() {
        panelWidth = Math.min(680, width - 16);
        panelHeight = Math.min(360, height - 16);
        panelLeft = (width - panelWidth) / 2;
        panelTop = (height - panelHeight) / 2;
        operationsWidth = Math.max(128, panelWidth / 3);
        informationWidth = panelWidth - operationsWidth - 6;
        operationsLeft = panelLeft + informationWidth + 6;

        penlightButton = examinationButton(AutopsyAction.PENLIGHT, ModItems.PUPIL_PENLIGHT.get(), 62);
        checklistButton = examinationButton(AutopsyAction.CHECKLIST, ModItems.CHECKLIST.get(), 103);
        refreshButtons();
    }

    private Button examinationButton(AutopsyAction action, Item tool, int offsetY) {
        ItemStack icon = new ItemStack(tool);
        return addRenderableWidget(new Button(Button.builder(actionLabel(action),
                button -> ModNetworking.requestAutopsyAction(report.corpseEntityId(), action))
                .bounds(operationsLeft + 7, panelTop + offsetY, operationsWidth - 17, EXAM_BUTTON_HEIGHT)) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
                int x = getX(), y = getY();
                boolean hover = active && isHoveredOrFocused();
                TraumaUi.tile(g, x, y, width, height, hover, active);
                TraumaUi.slot(g, x + 4, y + 7, 20, 20, hover);
                g.renderItem(icon, x + 6, y + 9);
                if (!active) g.fill(x + 5, y + 8, x + 23, y + 26, 0x660C171F);
                // Keep the full localized name readable next to the icon, including cooldown text.
                Component caption = Component.literal(getMessage().getString().stripLeading());
                int available = width - 33;
                float scale = font.width(caption) > available ? 0.85F : 1.0F;
                List<FormattedCharSequence> lines = font.split(caption, (int) (available / scale));
                g.pose().pushPose();
                g.pose().translate(x + 28, y + (height - lines.size() * font.lineHeight * scale) / 2 + 1, 0);
                g.pose().scale(scale, scale, 1);
                int lineY = 0;
                for (FormattedCharSequence line : lines) {
                    g.drawString(font, line, 0, lineY, active ? TraumaUi.TEXT : TraumaUi.FAINT, false);
                    lineY += font.lineHeight;
                }
                g.pose().popPose();
            }
        });
    }

    public boolean isInspecting(int corpseEntityId) {
        return report.corpseEntityId() == corpseEntityId;
    }

    public void applyReport(AutopsyReport updated) {
        if (updated.corpseEntityId() != report.corpseEntityId()) {
            return;
        }
        report = updated;
        refreshButtons();
    }

    @Override
    public void tick() {
        super.tick();
        ClientTimingQteState.tick();
        refreshButtons();
    }

    // Screen.render in 1.21 also blurs the background. Our panels are already drawn,
    // so render only the widgets here; a second background pass would blur the text.
    private void renderWidgets(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (var renderable : renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderBackground(graphics, mouseX, mouseY, partialTick);
        graphics.fillGradient(0, 0, width, height, 0x66101B24, 0x99304245);
        TraumaUi.frame(graphics, panelLeft, panelTop, panelWidth, panelHeight);
        TraumaUi.cross(graphics, panelLeft + 12, panelTop + 12, 11, TraumaUi.ACCENT);
        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.autopsy.title",
                report.ownerName()), panelLeft + 31, panelTop + 13, panelWidth - 44, TraumaUi.TEXT);
        graphics.hLine(panelLeft + 9, panelLeft + panelWidth - 10, panelTop + 31, TraumaUi.LINE);
        TraumaUi.surface(graphics, operationsLeft, panelTop + 36, operationsWidth - 4, panelHeight - 42);
        graphics.enableScissor(panelLeft + 2, panelTop + 42,
                panelLeft + informationWidth - 2, panelTop + panelHeight - 8);
        renderInformation(graphics);
        graphics.disableScissor();
        if (informationMaxScroll > 0) {
            int top = panelTop + 44, viewport = informationViewportHeight();
            int thumb = Math.max(12, viewport * viewport / (viewport + informationMaxScroll));
            int thumbTop = top + (int) ((viewport - thumb) * informationScroll / informationMaxScroll);
            graphics.fill(panelLeft + informationWidth - 7, top, panelLeft + informationWidth - 4, top + viewport, TraumaUi.LINE);
            graphics.fill(panelLeft + informationWidth - 7, thumbTop, panelLeft + informationWidth - 4, thumbTop + thumb, TraumaUi.ACCENT);
        }
        renderOperations(graphics);
        renderWidgets(graphics, mouseX, mouseY, partialTick);

        TimingQteRenderer.render(graphics, font, width, height, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int informationViewportHeight() { return panelHeight - 54; }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontal, double vertical) {
        if (informationMaxScroll > 0 && mouseX >= panelLeft && mouseX < panelLeft + informationWidth
                && mouseY >= panelTop + 42 && mouseY < panelTop + panelHeight - 8) {
            informationScroll = Mth.clamp(informationScroll - vertical * 20, 0, informationMaxScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontal, vertical);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0 && informationMaxScroll > 0
                && mouseX >= panelLeft + informationWidth - 10 && mouseX < panelLeft + informationWidth - 2
                && mouseY >= panelTop + 44 && mouseY < panelTop + panelHeight - 10) {
            draggingInformation = true;
            scrollInformationTo(mouseY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (button == 0 && draggingInformation) { scrollInformationTo(mouseY); return true; }
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0 && draggingInformation) { draggingInformation = false; return true; }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void scrollInformationTo(double mouseY) {
        int viewport = informationViewportHeight();
        int thumb = Math.max(12, viewport * viewport / (viewport + informationMaxScroll));
        informationScroll = Mth.clamp((mouseY - panelTop - 44 - thumb / 2.0) / Math.max(1, viewport - thumb), 0, 1)
                * informationMaxScroll;
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == GLFW.GLFW_KEY_SPACE && ClientTimingQteState.press()) {
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public void removed() {
        if (minecraft != null && minecraft.getConnection() != null) {
            ModNetworking.closeAutopsy(report.corpseEntityId());
        }
        ClientTimingQteState.clear();
        super.removed();
    }


    private void renderInformation(GuiGraphics graphics) {
        int x = panelLeft + 14;
        int y = panelTop + 44 - (int) informationScroll;
        int textWidth = informationWidth - 28;
        graphics.drawString(font, Component.translatable("screen.superficialtrauma.autopsy.information"), x, y, TraumaUi.ACCENT, false);
        y += 20;

        Component deathTime = report.deathAgeTicks() < 0L
                ? Component.translatable("screen.superficialtrauma.autopsy.death_time_unknown")
                : deathTimeComponent(report.deathAgeTicks());
        y = drawWrapped(graphics, deathTime, x, y, textWidth, report.deathAgeTicks() < 0L ? MUTED_COLOR : SUCCESS_COLOR);
        y += 9;

        graphics.hLine(x, x + textWidth - 1, y - 5, TraumaUi.LINE);
        graphics.drawString(font, Component.translatable("screen.superficialtrauma.autopsy.visible_findings"), x, y, TraumaUi.ACCENT, false);
        y += 15;
        List<WoundHistoryEntry> wounds = report.visibleWounds();
        if (wounds.isEmpty()) {
            y = drawWrapped(
                    graphics,
                    Component.translatable("screen.superficialtrauma.autopsy.no_wounds"),
                    x,
                    y,
                    textWidth,
                    MUTED_COLOR
            );
        } else {
            for (int index = 0; index < wounds.size(); index++) {
                WoundHistoryEntry entry = wounds.get(index);
                String prefixKey = index < 2
                        ? "screen.superficialtrauma.autopsy.recent_wound"
                        : "screen.superficialtrauma.autopsy.older_wound";
                Component woundName = Component.translatable(
                        "wound.superficialtrauma." + entry.type().serializedName() + ".severity_" + entry.severity()
                );
                Component line = Component.translatable(
                        prefixKey,
                        index < 2 ? index + 1 : index - 1,
                        woundName,
                        Component.translatable(entry.healed()
                                ? "screen.superficialtrauma.autopsy.healed_trace"
                                : "screen.superficialtrauma.autopsy.unhealed_trace")
                );
                int lineTop = y;
                y = drawWrapped(graphics, line, x + 6, y, textWidth - 6, index < 2 ? TEXT_COLOR : MUTED_COLOR);
                graphics.fill(x, lineTop + 1, x + 2, y - 3, index < 2 ? TraumaUi.GOLD : TraumaUi.LINE);
                y += 5;
            }
        }

        y += 5;
        if (report.detailedAutopsyRevealed()) {
            y = renderDowningEvidence(
                    graphics,
                    x,
                    y,
                    textWidth,
                    report.downingHit(),
                    report.administrativeDeath(),
                    report.organophosphatePoisoningDeath()
            );
            if (report.drowningDeath()) {
                y += 9;
                y = drawWrapped(
                        graphics,
                        Component.translatable("screen.superficialtrauma.autopsy.drowning_cause_of_death"),
                        x,
                        y,
                        textWidth,
                        ACCENT_COLOR
                );
            }
            if (report.suspectedMyocardialInfarction()) {
                y += 9;
                y = drawWrapped(
                        graphics,
                        Component.translatable(
                                "screen.superficialtrauma.autopsy.suspected_myocardial_infarction"
                        ),
                        x,
                        y,
                        textWidth,
                        ACCENT_COLOR
                );
            }
        } else {
            y = drawWrapped(
                    graphics,
                    Component.translatable("screen.superficialtrauma.autopsy.details_locked"),
                    x,
                    y,
                    textWidth,
                    MUTED_COLOR
            );
        }
        informationMaxScroll = Math.max(0, y + (int) informationScroll - (panelTop + panelHeight - 10));
        informationScroll = Mth.clamp(informationScroll, 0, informationMaxScroll);
    }

    private int renderDowningEvidence(
            GuiGraphics graphics,
            int x,
            int y,
            int textWidth,
            DowningHitRecord hit,
            boolean administrativeDeath,
            boolean organophosphatePoisoningDeath
    ) {
        graphics.hLine(x, x + textWidth - 1, y - 5, TraumaUi.LINE);
        graphics.drawString(font, Component.translatable("screen.superficialtrauma.autopsy.downing_evidence"), x, y, TraumaUi.ACCENT, false);
        y += 15;
        if (administrativeDeath) {
            return drawWrapped(
                    graphics,
                    Component.translatable("screen.superficialtrauma.autopsy.no_explanatory_fatal_trauma"),
                    x,
                    y,
                    textWidth,
                    ACCENT_COLOR
            );
        }
        if (organophosphatePoisoningDeath) {
            return drawWrapped(
                    graphics,
                    Component.translatable(
                            "screen.superficialtrauma.autopsy.organophosphate_downing_cause"
                    ),
                    x,
                    y,
                    textWidth,
                    ACCENT_COLOR
            );
        }
        if (hit == null) {
            return drawWrapped(
                    graphics,
                    Component.translatable("screen.superficialtrauma.autopsy.downing_unknown"),
                    x,
                    y,
                    textWidth,
                    MUTED_COLOR
            );
        }
        Component weapon = weaponComponent(hit);
        if (hit.isBullet() && hit.bulletLocation() != BulletHitLocation.UNKNOWN) {
            String key = hit.fatalBrainInjury() ? "screen.superficialtrauma.autopsy.fatal_brain_injury"
                    : "screen.superficialtrauma.autopsy.bullet_hit_" + hit.bulletLocation().serializedName();
            y = drawWrapped(graphics, Component.translatable(key), x, y, textWidth, ACCENT_COLOR);
            y += 4;
        }
        y = drawWrapped(
                graphics,
                Component.translatable("screen.superficialtrauma.autopsy.downing_weapon", weapon),
                x,
                y,
                textWidth,
                ACCENT_COLOR
        );
        if (hit.isRanged() && hit.hasKnownDistance()) {
            y += 4;
            y = drawWrapped(
                    graphics,
                    Component.translatable(
                            "screen.superficialtrauma.autopsy.shot_distance",
                            String.format(Locale.ROOT, "%.1f", hit.attackerDistance())
                    ),
                    x,
                    y,
                    textWidth,
                    ACCENT_COLOR
            );
        }
        return y;
    }

    private void renderOperations(GuiGraphics graphics) {
        int x = operationsLeft + 8;
        int textWidth = operationsWidth - 19;
        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.autopsy.operations"),
                x, panelTop + 44, textWidth, TraumaUi.ACCENT);
        int statusY = panelTop + 154;
        if (report.activeAction() != AutopsyAction.NONE) {
            long remainingTicks = minecraft == null || minecraft.level == null
                    ? 0L
                    : Math.max(0L, report.actionEndGameTime() - minecraft.level.getGameTime());
            TraumaUi.bar(graphics, x, statusY - 8, textWidth, 3,
                    1.0D - remainingTicks / (double) Math.max(1L, report.activeAction().durationTicks()), TraumaUi.GOLD);
            drawWrapped(
                    graphics,
                    Component.translatable(
                            "screen.superficialtrauma.autopsy.action_progress",
                            Component.translatable("autopsy_action.superficialtrauma." + report.activeAction().serializedName()),
                            String.format(Locale.ROOT, "%.1f", remainingTicks / 20.0D)
                    ),
                    x,
                    statusY,
                    textWidth,
                    ACCENT_COLOR
            );
        } else {
            long cooldownTicks = penlightCooldownRemainingTicks();
            if (cooldownTicks > 0L) {
                drawWrapped(
                        graphics,
                        Component.translatable(
                                "screen.superficialtrauma.autopsy.penlight_cooldown",
                                (cooldownTicks + 19L) / 20L
                        ),
                        x,
                        statusY,
                        textWidth,
                        MUTED_COLOR
                );
            }
        }
    }

    private void refreshButtons() {
        if (penlightButton == null || checklistButton == null) {
            return;
        }
        boolean idle = report.activeAction() == AutopsyAction.NONE;
        long cooldownTicks = penlightCooldownRemainingTicks();
        penlightButton.setMessage(cooldownTicks > 0L
                ? Component.translatable(
                        "screen.superficialtrauma.autopsy.penlight_button_cooldown",
                        (cooldownTicks + 19L) / 20L
                )
                : actionLabel(AutopsyAction.PENLIGHT));
        checklistButton.setMessage(actionLabel(AutopsyAction.CHECKLIST));
        penlightButton.active = idle
                && report.examinerKnowsForensics()
                && report.examinerHasPenlight()
                && cooldownTicks <= 0L;
        checklistButton.active = idle
                && report.examinerKnowsForensics()
                && report.examinerHasChecklist()
                && !report.detailedAutopsyRevealed();
    }

    private static Component actionLabel(AutopsyAction action) {
        String seconds = java.math.BigDecimal.valueOf(action.durationTicks())
                .divide(java.math.BigDecimal.valueOf(20)).stripTrailingZeros().toPlainString();
        return Component.translatable("screen.superficialtrauma.autopsy." + action.serializedName() + "_button", seconds);
    }

    private long penlightCooldownRemainingTicks() {
        if (report.penlightCooldownEndGameTime() < 0L) {
            return 0L;
        }
        long gameTime = minecraft == null || minecraft.level == null
                ? report.penlightCooldownEndGameTime()
                : minecraft.level.getGameTime();
        return Math.max(0L, report.penlightCooldownEndGameTime() - gameTime);
    }

    private Component weaponComponent(DowningHitRecord hit) {
        if (minecraft != null && minecraft.level != null) {
            var savedName = com.swampd.superficialtrauma.common.forensics.WeaponNameSnapshot.restore(
                    hit.weaponDisplayNameJson(), minecraft.level.registryAccess());
            if (savedName.isPresent()) return savedName.get();
        }
        if (!"none".equals(hit.weaponId())) {
            ResourceLocation id = ResourceLocation.tryParse(hit.weaponId());
            Item item = id == null ? null : BuiltInRegistries.ITEM.get(id);
            if (item != null && item != Items.AIR) {
                return new ItemStack(item).getHoverName();
            }
            return Component.literal(hit.weaponId());
        }
        return Component.translatable("damage_kind.superficialtrauma." + hit.damageKind().serializedName());
    }

    private Component deathTimeComponent(long ageTicks) {
        long wholeMinutes = ageTicks / (20L * 60L);
        return wholeMinutes < 1L
                ? Component.translatable("screen.superficialtrauma.autopsy.death_time_under_minute")
                : Component.translatable("screen.superficialtrauma.autopsy.death_time_minutes", wholeMinutes);
    }

    private int drawWrapped(
            GuiGraphics graphics,
            Component text,
            int x,
            int y,
            int maximumWidth,
            int color
    ) {
        List<FormattedCharSequence> lines = font.split(text, maximumWidth);
        for (FormattedCharSequence line : lines) {
            graphics.drawString(font, line, x, y, color, false);
            y += font.lineHeight + 2;
        }
        return y;
    }

}
