package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.function.BooleanSupplier;

public class ListRow extends AbstractButton {
    private final String label;
    private final BooleanSupplier picked;
    private final Runnable onPress;

    public ListRow(int x, int y, int width, int height, String label,
                   BooleanSupplier picked, Runnable onPress) {
        super(x, y, width, height, Component.literal(label));
        this.label = label;
        this.picked = picked;
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        onPress.run();
    }

    @Override
    protected void renderWidget(@NonNull GuiGraphics g, int mx, int my, float pt) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        boolean on = picked.getAsBoolean();
        Minecraft mc = Minecraft.getInstance();
        int by = y + (h - 9) / 2;
        g.fill(x, by, x + 9, by + 9, 0xFF000000);
        g.renderOutline(x, by, 9, 9, isHovered ? 0xFFFFFFFF : 0x80FFFFFF);
        if (on) g.fill(x + 2, by + 2, x + 7, by + 7, AtmosphereUi.VALUE);
        AtmosphereUi.label(g, mc.font, x + 14, y + (h - 8) / 2, w - 14, label,
                on || isHovered ? AtmosphereUi.TEXT : AtmosphereUi.TEXT_DIM);
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, Component.literal(label));
    }
}
