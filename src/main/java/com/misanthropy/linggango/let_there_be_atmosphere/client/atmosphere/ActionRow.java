package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.NonNull;

import java.util.function.Supplier;

public class ActionRow extends AbstractButton {
    private final Supplier<String> label;
    private final Supplier<String> value;
    private final Runnable onPress;

    public ActionRow(int x, int y, int width, int height, Supplier<String> label, Supplier<String> value,
                     Runnable onPress) {
        super(x, y, width, height, Component.literal(label.get()));
        this.label = label;
        this.value = value;
        this.onPress = onPress;
    }

    @Override
    public void onPress() {
        onPress.run();
    }

    @Override
    protected void renderWidget(@NonNull GuiGraphics g, int mx, int my, float pt) {
        int x = getX(), y = getY(), w = getWidth(), h = getHeight();
        Minecraft mc = Minecraft.getInstance();
        String shown = value == null ? null : value.get();
        if (shown == null) {
            AtmosphereUi.box(g, x, y + 2, w, h - 4, isHovered, active, false);
            String text = AtmosphereUi.fit(mc.font, label.get(), w - 8);
            g.drawString(mc.font, text, x + (w - mc.font.width(text)) / 2, y + (h - 8) / 2,
                    AtmosphereUi.labelColor(this, isHovered), true);
            return;
        }
        String boxed = "< " + shown + " >";
        int bw = mc.font.width(boxed) + 8;
        AtmosphereUi.box(g, x + w - bw, y + 2, bw, h - 4, isHovered, active, false);
        g.drawString(mc.font, boxed, x + w - bw + 4, y + (h - 8) / 2, active ? AtmosphereUi.VALUE : AtmosphereUi.MUTED, true);
        AtmosphereUi.label(g, mc.font, x, y + (h - 8) / 2, w - bw - 6, label.get(), AtmosphereUi.labelColor(this, isHovered));
    }

    @Override
    protected void updateWidgetNarration(@NonNull NarrationElementOutput out) {
        out.add(NarratedElementType.TITLE, Component.literal(label.get()));
    }
}
