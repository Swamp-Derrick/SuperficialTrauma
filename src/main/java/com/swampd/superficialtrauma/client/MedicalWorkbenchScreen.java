package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.block.MedicalWorkbenchBlockEntity;
import com.swampd.superficialtrauma.common.block.MedicalWorkbenchMenu;
import com.swampd.superficialtrauma.common.crafting.MedicalWorkbenchIngredient;
import com.swampd.superficialtrauma.common.crafting.MedicalWorkbenchRecipe;
import com.swampd.superficialtrauma.common.crafting.MedicalWorkbenchRecipes;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class MedicalWorkbenchScreen extends AbstractContainerScreen<MedicalWorkbenchMenu> {
    private static final int IMAGE_WIDTH = 300;
    private static final int IMAGE_HEIGHT = 214;
    private static final int CATALOG_WIDTH = 98;
    private static final int VISIBLE_RECIPE_ROWS = 8;
    private static final int RECIPE_ROW_HEIGHT = 22;
    private static final int RECIPE_LIST_Y = 22;
    private static final int QUEUE_ROW_Y = 59;
    private static final int QUEUE_ROW_HEIGHT = 20;

    private final Inventory playerInventory;
    private final List<Button> cancelButtons = new ArrayList<>();
    private int selectedRecipeId;
    private int recipeScroll;
    private Button craftButton;

    public MedicalWorkbenchScreen(
            MedicalWorkbenchMenu menu,
            Inventory playerInventory,
            Component title
    ) {
        super(menu, playerInventory, title);
        this.playerInventory = playerInventory;
        imageWidth = IMAGE_WIDTH;
        imageHeight = IMAGE_HEIGHT;
        titleLabelX = 119;
        titleLabelY = 7;
        inventoryLabelY = -1000;
    }

    @Override
    protected void init() {
        super.init();
        craftButton = addRenderableWidget(TraumaUi.button(
                        Component.translatable("screen.superficialtrauma.workbench.craft"),
                        button -> sendMenuButton(MedicalWorkbenchMenu.CRAFT_BUTTON_BASE + selectedRecipeId),
                        leftPos + 108, topPos + 185, 186, 18));

        cancelButtons.clear();
        for (int queueIndex = 0; queueIndex < MedicalWorkbenchBlockEntity.QUEUE_LIMIT; queueIndex++) {
            final int capturedIndex = queueIndex;
            Button cancel = addRenderableWidget(TraumaUi.button(
                            Component.literal("×"),
                            button -> sendMenuButton(MedicalWorkbenchMenu.CANCEL_BUTTON_BASE + capturedIndex),
                            leftPos + 278,
                            topPos + QUEUE_ROW_Y + capturedIndex * QUEUE_ROW_HEIGHT + 2,
                            14,
                            14
                    ));
            cancelButtons.add(cancel);
        }
        updateButtons();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        updateButtons();
    }

    private void updateButtons() {
        MedicalWorkbenchRecipe selected = MedicalWorkbenchRecipes.byId(selectedRecipeId);
        if (craftButton != null) {
            boolean queueFull = menu.isQueueFull();
            boolean hasMaterials = MedicalWorkbenchBlockEntity.hasIngredients(playerInventory, selected);
            craftButton.active = selected != null && !queueFull && hasMaterials;
            craftButton.setMessage(Component.translatable(
                    queueFull
                            ? "screen.superficialtrauma.workbench.queue_full"
                            : hasMaterials
                            ? "screen.superficialtrauma.workbench.craft"
                            : "screen.superficialtrauma.workbench.materials_missing"
            ));
        }
        for (int index = 0; index < cancelButtons.size(); index++) {
            cancelButtons.get(index).visible = menu.queuedRecipeId(index) >= 0;
        }
    }

    private void sendMenuButton(int buttonId) {
        if (minecraft != null && minecraft.gameMode != null) {
            minecraft.gameMode.handleInventoryButtonClick(menu.containerId, buttonId);
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        renderTooltip(graphics, mouseX, mouseY);
        renderCustomItemTooltip(graphics, mouseX, mouseY);
    }

    @Override
    protected void renderBg(GuiGraphics graphics, float partialTick, int mouseX, int mouseY) {
        TraumaUi.frame(graphics, leftPos, topPos, imageWidth, imageHeight);
        TraumaUi.surface(graphics, leftPos + 4, topPos + 4, CATALOG_WIDTH - 3, imageHeight - 8);
        TraumaUi.cross(graphics, leftPos + 106, topPos + 7, 8, TraumaUi.ACCENT);
        TraumaUi.surface(graphics, leftPos + 104, topPos + 140, 192, 39);
        renderRecipeCatalog(graphics, mouseX, mouseY);
        renderSelectedRecipe(graphics);
        renderQueue(graphics);
        renderIngredients(graphics);

        for (int slotIndex = 0; slotIndex < MedicalWorkbenchBlockEntity.OUTPUT_SLOT_COUNT; slotIndex++) {
            Slot slot = menu.getSlot(slotIndex);
            int slotLeft = leftPos + slot.x - 1;
            int slotTop = topPos + slot.y - 1;
            TraumaUi.slot(graphics, slotLeft, slotTop, 18, 18, isHovering(slot.x, slot.y, 16, 16, mouseX, mouseY));
        }
    }

    private void renderRecipeCatalog(GuiGraphics graphics, int mouseX, int mouseY) {
        List<MedicalWorkbenchRecipe> recipes = MedicalWorkbenchRecipes.all();
        int hovered = recipeAt(mouseX, mouseY);
        for (int visibleRow = 0; visibleRow < VISIBLE_RECIPE_ROWS; visibleRow++) {
            int recipeIndex = recipeScroll + visibleRow;
            if (recipeIndex >= recipes.size()) {
                break;
            }
            MedicalWorkbenchRecipe recipe = recipes.get(recipeIndex);
            int rowY = topPos + RECIPE_LIST_Y + visibleRow * RECIPE_ROW_HEIGHT;
            TraumaUi.tile(graphics, leftPos + 8, rowY, CATALOG_WIDTH - 15, RECIPE_ROW_HEIGHT - 2,
                    recipeIndex == hovered, recipe.id() == selectedRecipeId);
            ItemStack result = recipe.resultStack();
            graphics.renderItem(result, leftPos + 10, rowY + 2);
            graphics.renderItemDecorations(font, result, leftPos + 10, rowY + 2);
        }
        renderCatalogScrollbar(graphics, recipes.size());
    }

    private void renderCatalogScrollbar(GuiGraphics graphics, int recipeCount) {
        if (recipeCount <= VISIBLE_RECIPE_ROWS) {
            return;
        }
        int trackX = leftPos + CATALOG_WIDTH - 5;
        int trackY = topPos + RECIPE_LIST_Y;
        int trackHeight = VISIBLE_RECIPE_ROWS * RECIPE_ROW_HEIGHT - 2;
        int thumbHeight = Math.max(18, trackHeight * VISIBLE_RECIPE_ROWS / recipeCount);
        int maximumScroll = recipeCount - VISIBLE_RECIPE_ROWS;
        int thumbOffset = (trackHeight - thumbHeight) * recipeScroll / maximumScroll;
        graphics.fill(trackX, trackY, trackX + 2, trackY + trackHeight, TraumaUi.BG);
        graphics.fill(
                trackX,
                trackY + thumbOffset,
                trackX + 2,
                trackY + thumbOffset + thumbHeight,
                TraumaUi.ACCENT
        );
    }

    private void renderSelectedRecipe(GuiGraphics graphics) {
        MedicalWorkbenchRecipe selected = MedicalWorkbenchRecipes.byId(selectedRecipeId);
        if (selected != null) {
            ItemStack result = selected.resultStack();
            TraumaUi.slot(graphics, leftPos + 108, topPos + 19, 20, 20, false);
            graphics.renderItem(result, leftPos + 110, topPos + 21);
            graphics.renderItemDecorations(font, result, leftPos + 110, topPos + 21);
        }
        graphics.hLine(leftPos + 106, leftPos + imageWidth - 7, topPos + 45, TraumaUi.LINE);
    }

    private void renderQueue(GuiGraphics graphics) {
        for (int queueIndex = 0; queueIndex < MedicalWorkbenchBlockEntity.QUEUE_LIMIT; queueIndex++) {
            int rowY = topPos + QUEUE_ROW_Y + queueIndex * QUEUE_ROW_HEIGHT;
            int recipeId = menu.queuedRecipeId(queueIndex);
            MedicalWorkbenchRecipe recipe = MedicalWorkbenchRecipes.byId(recipeId);
            if (recipe != null) {
                TraumaUi.tile(graphics, leftPos + 108, rowY, 186, 18, false, queueIndex == 0);
            } else {
                TraumaUi.slot(graphics, leftPos + 108, rowY, 186, 18, false);
            }
            if (recipe == null) {
                continue;
            }
            int total = Math.max(1, menu.queuedTotalTicks(queueIndex));
            int remaining = Math.max(0, menu.queuedRemainingTicks(queueIndex));
            if (queueIndex == 0) {
                TraumaUi.bar(graphics, leftPos + 130, rowY + 14, 145, 3,
                        1.0D - remaining / (double) total, remaining == 0 ? TraumaUi.GOLD : TraumaUi.ACCENT);
            }
            ItemStack result = recipe.resultStack();
            graphics.renderItem(result, leftPos + 110, rowY + 1);
            graphics.renderItemDecorations(font, result, leftPos + 110, rowY + 1);
        }
    }

    private void renderIngredients(GuiGraphics graphics) {
        MedicalWorkbenchRecipe selected = MedicalWorkbenchRecipes.byId(selectedRecipeId);
        if (selected == null) {
            return;
        }
        for (int ingredientIndex = 0; ingredientIndex < selected.ingredients().size(); ingredientIndex++) {
            MedicalWorkbenchIngredient ingredient = selected.ingredients().get(ingredientIndex);
            int x = leftPos + 110 + ingredientIndex * 42;
            int y = topPos + 158;
            ItemStack stack = ingredient.displayStack();
            TraumaUi.slot(graphics, x - 1, y - 1, 18, 18, false);
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(font, stack, x, y);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics graphics, int mouseX, int mouseY) {
        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.workbench.catalog"),
                9, 9, CATALOG_WIDTH - 17, TraumaUi.ACCENT);
        TraumaUi.label(graphics, font, title, titleLabelX, titleLabelY, 233 - titleLabelX, TraumaUi.TEXT);
        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.workbench.outputs"),
                238, 8, 54, TraumaUi.MUTED);

        List<MedicalWorkbenchRecipe> recipes = MedicalWorkbenchRecipes.all();
        for (int visibleRow = 0; visibleRow < VISIBLE_RECIPE_ROWS; visibleRow++) {
            int recipeIndex = recipeScroll + visibleRow;
            if (recipeIndex >= recipes.size()) {
                break;
            }
            MedicalWorkbenchRecipe recipe = recipes.get(recipeIndex);
            TraumaUi.label(graphics, font, recipe.resultStack().getHoverName(), 29,
                    RECIPE_LIST_Y + visibleRow * RECIPE_ROW_HEIGHT + 6, 60,
                    recipe.id() == selectedRecipeId ? TraumaUi.TEXT : TraumaUi.MUTED);
        }

        MedicalWorkbenchRecipe selected = MedicalWorkbenchRecipes.byId(selectedRecipeId);
        if (selected != null) {
            TraumaUi.label(graphics, font, selected.resultStack().getHoverName(), 132, 22, 101, TraumaUi.TEXT);
            TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.workbench.duration",
                    formatTime(selected.craftTimeTicks())), 132, 34, 101, TraumaUi.MUTED);
        }

        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.workbench.queue"),
                108, 49, 180, TraumaUi.ACCENT);
        for (int queueIndex = 0; queueIndex < MedicalWorkbenchBlockEntity.QUEUE_LIMIT; queueIndex++) {
            MedicalWorkbenchRecipe queued = MedicalWorkbenchRecipes.byId(menu.queuedRecipeId(queueIndex));
            if (queued == null) {
                continue;
            }
            int rowY = QUEUE_ROW_Y + queueIndex * QUEUE_ROW_HEIGHT;
            TraumaUi.label(graphics, font, queued.resultStack().getHoverName(), 130, rowY + 4, 83, TraumaUi.TEXT);
            Component time = queueIndex == 0 && menu.queuedRemainingTicks(queueIndex) <= 0
                    ? Component.translatable("screen.superficialtrauma.workbench.output_blocked")
                    : Component.literal(formatTime(menu.queuedRemainingTicks(queueIndex)));
            TraumaUi.label(graphics, font, time, 218, rowY + 4, 57,
                    queueIndex == 0 ? TraumaUi.GOLD : TraumaUi.MUTED);
        }

        TraumaUi.label(graphics, font, Component.translatable("screen.superficialtrauma.workbench.ingredients"),
                108, 145, 180, TraumaUi.ACCENT);
    }

    private void renderCustomItemTooltip(GuiGraphics graphics, int mouseX, int mouseY) {
        int visibleRecipe = recipeAt(mouseX, mouseY);
        if (visibleRecipe >= 0) {
            graphics.renderTooltip(font, MedicalWorkbenchRecipes.all().get(visibleRecipe).resultStack(), mouseX, mouseY);
            return;
        }

        MedicalWorkbenchRecipe selected = MedicalWorkbenchRecipes.byId(selectedRecipeId);
        if (selected == null) {
            return;
        }
        if (inside(mouseX, mouseY, leftPos + 110, topPos + 21, 16, 16)) {
            graphics.renderTooltip(font, selected.resultStack(), mouseX, mouseY);
            return;
        }
        for (int index = 0; index < selected.ingredients().size(); index++) {
            int x = leftPos + 110 + index * 42;
            int y = topPos + 158;
            if (inside(mouseX, mouseY, x, y, 16, 16)) {
                graphics.renderTooltip(font, selected.ingredients().get(index).displayStack(), mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button == 0) {
            int recipeIndex = recipeAt(mouseX, mouseY);
            if (recipeIndex >= 0) {
                selectedRecipeId = MedicalWorkbenchRecipes.all().get(recipeIndex).id();
                updateButtons();
                return true;
            }
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalDelta, double delta) {
        if (inside(
                mouseX,
                mouseY,
                leftPos + 6,
                topPos + RECIPE_LIST_Y,
                CATALOG_WIDTH - 12,
                VISIBLE_RECIPE_ROWS * RECIPE_ROW_HEIGHT
        )) {
            int maximumScroll = Math.max(0, MedicalWorkbenchRecipes.all().size() - VISIBLE_RECIPE_ROWS);
            recipeScroll = Mth.clamp(recipeScroll - (int) Math.signum(delta), 0, maximumScroll);
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalDelta, delta);
    }

    private int recipeAt(double mouseX, double mouseY) {
        if (!inside(
                mouseX,
                mouseY,
                leftPos + 8,
                topPos + RECIPE_LIST_Y,
                CATALOG_WIDTH - 15,
                VISIBLE_RECIPE_ROWS * RECIPE_ROW_HEIGHT
        )) {
            return -1;
        }
        int visibleRow = (int) (mouseY - topPos - RECIPE_LIST_Y) / RECIPE_ROW_HEIGHT;
        int recipeIndex = recipeScroll + visibleRow;
        return recipeIndex >= 0 && recipeIndex < MedicalWorkbenchRecipes.all().size()
                ? recipeIndex
                : -1;
    }

    private static String formatTime(int ticks) {
        int seconds = Math.max(0, (ticks + 19) / 20);
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    private static boolean inside(
            double mouseX,
            double mouseY,
            int x,
            int y,
            int width,
            int height
    ) {
        return mouseX >= x && mouseX < x + width && mouseY >= y && mouseY < y + height;
    }

}
