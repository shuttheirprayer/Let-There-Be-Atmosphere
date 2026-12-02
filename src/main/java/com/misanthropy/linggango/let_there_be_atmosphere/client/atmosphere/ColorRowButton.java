package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public class ColorRowButton extends AbstractButton {
    private final Screen parent;
    private final String name;
    private final IntSupplier get;
    private final IntConsumer set;
    private final boolean allowAuto;
    private final int fallback;

    public ColorRowButton(Screen parent, int x, int y, int width, int height, String name,
                          IntSupplier get, IntConsumer set, boolean allowAuto, int fallback) {
        super(x, y, width, height, Component.literal(name));
        this.parent = parent;
        this.name = name;
        this.get = get;
        this.set = set;
        this.allowAuto = allowAuto;
        this.fallback = fallback;
    }

    @Override
    public void onPress() {
        Minecraft.getInstance().setScreen(new ColorPickerScreen(
                parent, Component.literal(name), get.getAsInt(), fallback, allowAuto, set));
    }

    @Override
    protected void renderWidget(@NonNull GuiGraphics g, int mx, int my, float pt) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        int color = get.getAsInt();
        Minecraft mc = Minecraft.getInstance();
        int sy = y + (h - 10) / 2;
        g.fill(x + w - 22, sy, x + w, sy + 10, isHovered && active ? 0xFFFFFFFF : 0xFF000000);
        g.fill(x + w - 21, sy + 1, x + w - 1, sy + 9, color < 0 ? 0xFF596273 : 0xFF000000 | color);
        int hexX = AtmosphereUi.valueAt(g, mc.font, x + w - 26, y + (h - 8) / 2,
                color < 0 ? "auto" : ColorMath.hex(color), AtmosphereUi.valueColor(this));
        AtmosphereUi.label(g, mc.font, x, y + (h - 8) / 2, hexX - x - 6, name, AtmosphereUi.labelColor(this, isHovered));
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, Component.literal(name));
    }
}
