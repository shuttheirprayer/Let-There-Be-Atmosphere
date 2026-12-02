package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.jspecify.annotations.NonNull;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ToggleRow extends AbstractButton {
    private final String label;
    private final BooleanSupplier get;
    private final Consumer<Boolean> set;

    public ToggleRow(int x, int y, int width, int height, String label,
                     BooleanSupplier get, Consumer<Boolean> set) {
        super(x, y, width, height, Component.literal(label));
        this.label = label;
        this.get = get;
        this.set = set;
    }

    @Override
    public void onPress() {
        boolean next = !get.getAsBoolean();
        set.accept(next);
        ColorPickerScreen.playUi(SoundEvents.NOTE_BLOCK_HAT, next ? 1.6f : 1.1f);
    }

    @Override
    protected void renderWidget(@NonNull GuiGraphics g, int mx, int my, float pt) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean on = get.getAsBoolean();
        Minecraft mc = Minecraft.getInstance();
        AtmosphereUi.toggle(g, x + w - 18, y + (h - 9) / 2, on, isHovered, active);
        AtmosphereUi.label(g, mc.font, x, y + (h - 8) / 2, w - 26, label, AtmosphereUi.labelColor(this, isHovered));
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, Component.literal(label + ": " + (get.getAsBoolean() ? "on" : "off")));
    }
}
