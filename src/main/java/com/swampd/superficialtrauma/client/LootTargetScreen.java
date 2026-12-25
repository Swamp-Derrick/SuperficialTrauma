package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.loot.LootTargetMenu;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;

public final class LootTargetScreen extends AbstractContainerScreen<LootTargetMenu> {
    private static final ResourceLocation CHEST = ResourceLocation.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final ResourceLocation SLOT = ResourceLocation.withDefaultNamespace("container/slot");
    private Button takeAllButton;

    public LootTargetScreen(LootTargetMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title);
        imageWidth = 204;
        imageHeight = 228;
        inventoryLabelY = 130;

        // Only the target has equipment slots. Let vanilla draw their icons when empty.
        for (int i = 0; i < LootTargetMenu.TARGET_SLOT_COUNT; i++) {
            Slot slot = menu.getSlot(i);
            ResourceLocation icon = switch (slot.getContainerSlot()) {
                case 39 -> InventoryMenu.EMPTY_ARMOR_SLOT_HELMET;
                case 38 -> InventoryMenu.EMPTY_ARMOR_SLOT_CHESTPLATE;
                case 37 -> InventoryMenu.EMPTY_ARMOR_SLOT_LEGGINGS;
                case 36 -> InventoryMenu.EMPTY_ARMOR_SLOT_BOOTS;
                case 40 -> InventoryMenu.EMPTY_ARMOR_SLOT_SHIELD;
                default -> null;
            };
            if (icon != null) slot.setBackground(InventoryMenu.BLOCK_ATLAS, icon);
        }
    }

    @Override
    protected void init() {
        super.init();
        takeAllButton = addRenderableWidget(Button.builder(
                        Component.translatable(menu.isCorpseTarget()
                                ? "screen.superficialtrauma.loot.take_all_and_equip"
                                : "screen.superficialtrauma.loot.take_all"),
                        button -> {
                            if (minecraft != null && minecraft.gameMode != null) {
                                minecraft.gameMode.handleInventoryButtonClick(
                                        menu.containerId,
                                        LootTargetMenu.TAKE_ALL_BUTTON_ID
                                );
                            }
                        }).bounds(leftPos + 32, topPos + 105, 140, 20).build());
        takeAllButton.active = menu.hasLootableItems();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (takeAllButton != null) {
            takeAllButton.active = menu.hasLootableItems();
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        // Stretch just the blank header of the vanilla 176 x 222 chest, not its slot grid.
        drawChestStrip(graphics, topPos, 6, 0, 6);
        drawChestStrip(graphics, topPos + 6, imageHeight - 12, 6, 10);
        drawChestStrip(graphics, topPos + imageHeight - 6, 6, 216, 6);
        for (Slot slot : menu.slots) {
            graphics.blitSprite(SLOT, leftPos + slot.x - 1, topPos + slot.y - 1, 18, 18);
        }
    }

    private void drawChestStrip(GuiGraphics graphics, int y, int height, int sourceY, int sourceHeight) {
        graphics.blit(CHEST, leftPos, y, 6, height, 0, sourceY, 6, sourceHeight, 256, 256);
        graphics.blit(CHEST, leftPos + 6, y, imageWidth - 12, height, 6, sourceY, 164, sourceHeight, 256, 256);
        graphics.blit(CHEST, leftPos + imageWidth - 6, y, 6, height, 170, sourceY, 6, sourceHeight, 256, 256);
    }
}
