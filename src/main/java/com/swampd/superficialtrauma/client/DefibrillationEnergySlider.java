package com.swampd.superficialtrauma.client;

import com.swampd.superficialtrauma.common.body.DefibrillationEnergy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.Consumer;

final class DefibrillationEnergySlider extends AbstractSliderButton {
    private static final DefibrillationEnergy[] VALUES = DefibrillationEnergy.values();
    private final Consumer<DefibrillationEnergy> onChanged;
    private DefibrillationEnergy energy;

    DefibrillationEnergySlider(
            int x,
            int y,
            int width,
            DefibrillationEnergy initialEnergy,
            Consumer<DefibrillationEnergy> onChanged
    ) {
        super(
                x,
                y,
                width,
                18,
                Component.empty(),
                indexOf(initialEnergy) / (double) (VALUES.length - 1)
        );
        this.energy = initialEnergy == null ? DefibrillationEnergy.J150 : initialEnergy;
        this.onChanged = onChanged;
        updateMessage();
    }

    DefibrillationEnergy energy() {
        return energy;
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(energy == null ? "150 J" : energy.joules() + " J"));
    }

    @Override
    protected void applyValue() {
        int index = Mth.clamp((int) Math.round(value * (VALUES.length - 1)), 0, VALUES.length - 1);
        value = index / (double) (VALUES.length - 1);
        DefibrillationEnergy next = VALUES[index];
        if (next != energy) {
            energy = next;
            onChanged.accept(next);
        }
        updateMessage();
    }

    @Override
    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        int x = getX();
        int y = getY();
        TraumaUi.cut(graphics, x, y, width, height, 2, TraumaUi.BG);
        int segmentWidth = Math.max(1, (width - 4) / VALUES.length);
        Font font = Minecraft.getInstance().font;
        for (int index = 0; index < VALUES.length; index++) {
            int segmentStart = x + 2 + index * segmentWidth;
            int segmentEnd = index == VALUES.length - 1 ? x + width - 2 : segmentStart + segmentWidth;
            boolean selected = VALUES[index] == energy;
            boolean hover = active && isHovered() && mouseX >= segmentStart && mouseX < segmentEnd;
            if (selected || hover) {
                TraumaUi.cut(graphics, segmentStart, y + 2, segmentEnd - segmentStart, height - 4,
                        1, selected ? (active ? TraumaUi.GOLD : TraumaUi.LINE) : TraumaUi.RAISED);
            }
            TraumaUi.center(graphics, font, Component.literal(Integer.toString(VALUES[index].joules())),
                    segmentStart, y + 5, segmentEnd - segmentStart,
                    !active ? TraumaUi.FAINT : selected ? TraumaUi.INK : TraumaUi.TEXT);
        }
    }

    private static int indexOf(DefibrillationEnergy energy) {
        DefibrillationEnergy candidate = energy == null ? DefibrillationEnergy.J150 : energy;
        for (int index = 0; index < VALUES.length; index++) {
            if (VALUES[index] == candidate) {
                return index;
            }
        }
        return 0;
    }
}
