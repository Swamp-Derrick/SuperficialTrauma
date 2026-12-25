package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.block.DefibrillatorStationBlockEntity;
import com.swampd.superficialtrauma.common.block.DefibrillatorStationMenu;
import com.swampd.superficialtrauma.common.item.DefibrillatorItem;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class DefibrillatorStationScreen extends AbstractContainerScreen<DefibrillatorStationMenu> {
    private static final int BAR_WIDTH = 48;
    private static final float ENERGY_TEXT_SCALE = 0.75F;

    public DefibrillatorStationScreen(
            DefibrillatorStationMenu menu,
            Inventory playerInventory,
            Component title
    ) {
        super(menu, playerInventory, title);
        imageWidth = 176;
        imageHeight = 176;
        titleLabelX = 21;
        titleLabelY = 6;
        inventoryLabelX = 8;
        inventoryLabelY = 82;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        TraumaUi.frame(graphics, leftPos, topPos, imageWidth, imageHeight);
        TraumaUi.cross(graphics, leftPos + 8, topPos + 6, 8, TraumaUi.ACCENT);
        graphics.hLine(leftPos + 7, leftPos + imageWidth - 8, topPos + 17, TraumaUi.LINE);
        for (int index = 0; index < DefibrillatorStationBlockEntity.SLOT_COUNT; index++) {
            Slot bay = menu.getSlot(index);
            int center = leftPos + bay.x + 8;
            TraumaUi.surface(graphics, center - 26, topPos + 21, 52, 52);
            renderEnergyBar(graphics, index, center - BAR_WIDTH / 2, topPos + 60);
        }
        TraumaUi.surface(graphics, leftPos + 4, topPos + 78, imageWidth - 8, 94);

        for (int slotIndex = 0; slotIndex < menu.slots.size(); slotIndex++) {
            Slot slot = menu.slots.get(slotIndex);
            int slotLeft = leftPos + slot.x - 1;
            int slotTop = topPos + slot.y - 1;
            TraumaUi.slot(graphics, slotLeft, slotTop, 18, 18,
                    isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY));
        }

    }

    private void renderEnergyBar(GuiGraphics graphics, int slotIndex, int x, int y) {
        ItemStack stack = menu.getSlot(slotIndex).getItem();
        int energy = stack.isEmpty() ? 0 : DefibrillatorItem.getEnergy(stack);
        TraumaUi.bar(graphics, x, y, BAR_WIDTH, 5, (double) energy / DefibrillatorItem.MAX_ENERGY,
                energy == DefibrillatorItem.MAX_ENERGY ? TraumaUi.ACCENT : TraumaUi.GOLD);
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        TraumaUi.label(graphics, font, title, titleLabelX, titleLabelY,
                imageWidth - titleLabelX - 7, TraumaUi.TEXT);
        TraumaUi.label(graphics, font, playerInventoryTitle, inventoryLabelX, inventoryLabelY,
                imageWidth - inventoryLabelX - 7, TraumaUi.MUTED);

        for (int slotIndex = 0; slotIndex < DefibrillatorStationBlockEntity.SLOT_COUNT; slotIndex++) {
            ItemStack stack = menu.getSlot(slotIndex).getItem();
            Component energyText = stack.isEmpty()
                    ? Component.translatable("screen.superficialtrauma.defibrillator_station.empty")
                    : Component.translatable(
                            "screen.superficialtrauma.defibrillator_station.energy",
                            DefibrillatorItem.getEnergy(stack),
                            DefibrillatorItem.MAX_ENERGY
            );
            int centerX = menu.getSlot(slotIndex).x + 8;
            drawScaledCenteredString(graphics, energyText, centerX, 51, stack.isEmpty() ? TraumaUi.MUTED : TraumaUi.TEXT);
        }
    }

    private void drawScaledCenteredString(
            GuiGraphics graphics,
            Component text,
            int centerX,
            int y,
            int color
    ) {
        graphics.pose().pushPose();
        graphics.pose().translate(centerX, y, 0.0F);
        float scale = Math.min(ENERGY_TEXT_SCALE, BAR_WIDTH / (float) Math.max(1, font.width(text)));
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, -font.width(text) / 2, 0, color, false);
        graphics.pose().popPose();
    }

}
