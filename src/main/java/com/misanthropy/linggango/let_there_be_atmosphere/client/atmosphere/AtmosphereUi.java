package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.*;
import com.mojang.math.Divisor;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

import java.util.function.Function;
import java.util.function.Predicate;

public final class AtmosphereUi {
    private AtmosphereUi() {}

    public static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");
    public static final ResourceLocation SLIDER = new ResourceLocation("textures/gui/slider.png");
    public static final ResourceLocation CHECKBOX = new ResourceLocation("textures/gui/checkbox.png");

    public static final int PANEL = 0xEA1D2129;
    public static final int RAIL = 0x5A000000;
    public static final int WELL = 0x46000000;

    public static final int TEXT = 0xFFFFFFFF;
    public static final int TEXT_DIM = 0xFFC2C7D0;
    public static final int TEXT_SOFT = 0xFF8A909C;
    public static final int VALUE = 0xFFFFE9A8;
    public static final int GROUP = 0xFFD8C089;
    public static final int ON = 0xFF7FE07F;
    public static final int OFF = 0xFF9A9A9A;
    public static final int NOTICE = 0xFFFFC85C;

    public static final int MUTED = 0xFF5C626C;
    public static final int NO_SWATCH = Integer.MIN_VALUE;

    public static Predicate<AbstractWidget> changed = w -> false;
    public static Function<AbstractWidget, Object> defaults = w -> null;

    public static int labelColor(AbstractWidget w, boolean hot) {
        return !w.active ? MUTED : hot ? TEXT : TEXT_DIM;
    }

    public static int valueColor(AbstractWidget w) {
        return !w.active ? MUTED : changed.test(w) ? VALUE : TEXT_SOFT;
    }

    public static void ledger(GuiGraphics g, Font font, int x, int y, int w, String label, String value,
                              int labelColor, int valueColor, int swatch) {
        int valueW = value == null ? 0 : font.width(value);
        int swatchW = swatch == NO_SWATCH ? 0 : 10;
        String name = fit(font, label, w - valueW - swatchW - 14);
        g.drawString(font, name, x, y, labelColor, true);
        if (value == null) return;
        int valueX = x + w - valueW;
        int dotsEnd = valueX - swatchW - 4;
        for (int dx = x + font.width(name) + 4; dx < dotsEnd; dx += 3) g.fill(dx, y + 7, dx + 1, y + 8, 0x5AFFFFFF);
        if (swatchW > 0) {
            g.fill(valueX - 10, y, valueX - 2, y + 8, 0xFF000000);
            if (swatch < 0) g.fill(valueX - 9, y + 1, valueX - 3, y + 7, 0xFF596273);
            else g.fill(valueX - 9, y + 1, valueX - 3, y + 7, 0xFF000000 | swatch);
        }
        g.drawString(font, value, valueX, y, valueColor, true);
    }

    public static void track(GuiGraphics g, int x, int y, int w, double fraction, double defaultFraction, boolean hot, boolean active) {
        int knob = x + 1 + (int) Math.round(Mth.clamp(fraction, 0D, 1D) * (w - 3));
        g.fill(x, y, x + w, y + 2, 0x38FFFFFF);
        if (!active) return;
        g.fill(x, y, knob, y + 2, hot ? VALUE : 0xC8FFE9A8);
        if (defaultFraction >= 0D && defaultFraction <= 1D) {
            int mark = x + 1 + (int) Math.round(defaultFraction * (w - 3));
            g.fill(mark, y - 2, mark + 1, y + 4, 0x90FFFFFF);
        }
        g.fill(knob - 1, y - 3, knob + 2, y + 5, hot ? TEXT : 0xFFE0E0E0);
    }

    public static void label(GuiGraphics g, Font font, int x, int y, int maxW, String text, int color) {
        g.drawString(font, fit(font, text, maxW), x, y, color, true);
    }

    public static int valueAt(GuiGraphics g, Font font, int right, int y, String text, int color) {
        int x = right - font.width(text);
        g.drawString(font, text, x, y, color, true);
        return x;
    }

    public static void toggle(GuiGraphics g, int x, int y, boolean on, boolean hot, boolean active) {
        int w = 18, h = 9;
        int fill = !active ? 0xFF2A2E35 : on ? 0xFF4E9A5A : 0xFF30353E;
        g.fill(x, y, x + w, y + h, fill);
        g.renderOutline(x, y, w, h, hot && active ? 0xFFFFFFFF : 0x60FFFFFF);
        int knobX = on ? x + w - 8 : x + 1;
        g.fill(knobX, y + 1, knobX + 7, y + h - 1, !active ? 0xFF5C626C : on ? 0xFFFFFFFF : 0xFFB8BEC8);
    }

    public static void box(GuiGraphics g, int x, int y, int w, int h, boolean hot, boolean active, boolean strong) {
        g.fill(x, y, x + w, y + h, strong ? (hot ? 0x60FFE9A8 : 0x38FFE9A8) : hot && active ? 0x30FFFFFF : 0x18FFFFFF);
        g.renderOutline(x, y, w, h, !active ? 0x20FFFFFF : strong ? 0xC0FFE9A8 : hot ? 0xA0FFFFFF : 0x48FFFFFF);
    }

    public static int shade(int argb, float factor) {
        int a = Math.round((argb >>> 24) * Mth.clamp(factor, 0F, 1F));
        return Math.max(a, 4) << 24 | argb & 0xFFFFFF;
    }

    public static void surface(GuiGraphics g, int x, int y, int w, int h, int color) {
        if (w <= 0 || h <= 0) return;
        g.fill(x, y, x + w, y + h, color);
    }

    public static void separator(GuiGraphics g, int x, int y, int w) {
        if (w <= 0) return;
        g.fill(x, y, x + w, y + 1, 0xFF161A21);
        g.fill(x, y + 1, x + w, y + 2, 0xFF414A5A);
    }

    public static void widget(GuiGraphics g, int x, int y, int w, int h, boolean hovered) {
        nineSlice(g, WIDGETS, x, y, w, h, hovered ? 86 : 66);
    }

    public static void sliderTrack(GuiGraphics g, int x, int y, int w, int h) {
        nineSlice(g, SLIDER, x, y, w, h, 0);
    }

    public static void sliderHandle(GuiGraphics g, int x, int y, int h, boolean hovered) {
        nineSlice(g, SLIDER, x, y, 8, h, hovered ? 60 : 40);
    }

    private static void nineSlice(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, int v) {
        if (w < 4 || h < 4) return;
        RenderSystem.enableBlend();
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int side = Math.min(20, w / 2), cap = Math.min(4, h / 2);
        int uw = 200, vh = 20;
        if (w == uw && h == vh) {
            piece(b, m, x, y, 0, v, w, h);
        } else if (h == vh) {
            piece(b, m, x, y, 0, v, side, h);
            repeat(b, m, x + side, y, w - side - side, h, side, v, uw - side - side, vh);
            piece(b, m, x + w - side, y, uw - side, v, side, h);
        } else if (w == uw) {
            piece(b, m, x, y, 0, v, w, cap);
            repeat(b, m, x, y + cap, w, h - cap - cap, 0, v + cap, uw, vh - cap - cap);
            piece(b, m, x, y + h - cap, 0, v + vh - cap, w, cap);
        } else {
            piece(b, m, x, y, 0, v, side, cap);
            repeat(b, m, x + side, y, w - side - side, cap, side, v, uw - side - side, cap);
            piece(b, m, x + w - side, y, uw - side, v, side, cap);
            piece(b, m, x, y + h - cap, 0, v + vh - cap, side, cap);
            repeat(b, m, x + side, y + h - cap, w - side - side, cap, side, v + vh - cap, uw - side - side, cap);
            piece(b, m, x + w - side, y + h - cap, uw - side, v + vh - cap, side, cap);
            repeat(b, m, x, y + cap, side, h - cap - cap, 0, v + cap, side, vh - cap - cap);
            repeat(b, m, x + side, y + cap, w - side - side, h - cap - cap, side, v + cap, uw - side - side, vh - cap - cap);
            repeat(b, m, x + w - side, y + cap, side, h - cap - cap, uw - side, v + cap, side, vh - cap - cap);
        }
        BufferUploader.drawWithShader(b.end());
    }

    private static void piece(BufferBuilder b, Matrix4f m, int x, int y, float u, float v, int w, int h) {
        float u0 = u / 256F, u1 = (u + w) / 256F, v0 = v / 256F, v1 = (v + h) / 256F;
        b.vertex(m, x, y, 0F).uv(u0, v0).endVertex();
        b.vertex(m, x, y + h, 0F).uv(u0, v1).endVertex();
        b.vertex(m, x + w, y + h, 0F).uv(u1, v1).endVertex();
        b.vertex(m, x + w, y, 0F).uv(u1, v0).endVertex();
    }

    private static void repeat(BufferBuilder b, Matrix4f m, int x, int y, int w, int h, int u, int v, int sliceW, int sliceH) {
        int px = x;
        for (Divisor across = new Divisor(w, Mth.positiveCeilDiv(w, sliceW)); across.hasNext(); ) {
            int pw = across.nextInt();
            int du = (sliceW - pw) / 2;
            int py = y;
            for (Divisor down = new Divisor(h, Mth.positiveCeilDiv(h, sliceH)); down.hasNext(); ) {
                int ph = down.nextInt();
                piece(b, m, px, py, u + du, v + (sliceH - ph) / 2, pw, ph);
                py += ph;
            }
            px += pw;
        }
    }

    public static void checkbox(GuiGraphics g, int x, int y, boolean checked) {
        RenderSystem.enableBlend();
        g.blit(CHECKBOX, x, y, 0.0F, checked ? 20.0F : 0.0F, 20, 20, 64, 64);
    }

    public static void bevel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + 1, 0xFF5A6478);
        g.fill(x, y, x + 1, y + h, 0xFF5A6478);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF161A21);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF161A21);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + 1, 0xFF161A21);
        g.fill(x, y, x + 1, y + h, 0xFF161A21);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF4A5364);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF4A5364);
    }

    public static void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.renderOutline(x, y, w, h, 0xFF4A5364);
    }

    public static void focusRing(GuiGraphics g, int x, int y, int w, int h) {
        g.renderOutline(x, y, w, h, 0xFFFFFFFF);
    }

    public static void pair(GuiGraphics g, Font font, int centerX, int y, String label, String value,
                            int labelColor, int valueColor) {
        if (value == null || value.isEmpty()) {
            g.drawString(font, label, centerX - font.width(label) / 2, y, labelColor, true);
            return;
        }
        String head = label + ": ";
        int total = font.width(head) + font.width(value);
        int x = centerX - total / 2;
        g.drawString(font, head, x, y, labelColor, true);
        g.drawString(font, value, x + font.width(head), y, valueColor, true);
    }

    public static String fit(Font font, String text, int maxWidth) {
        return font.width(text) <= maxWidth ? text : font.plainSubstrByWidth(text, maxWidth - 10) + "...";
    }

    public static void swatch(GuiGraphics g, int x, int y, int size, int rgb) {
        swatch(g, x, y, size, size, rgb);
    }

    public static void swatch(GuiGraphics g, int x, int y, int w, int h, int rgb) {
        if (rgb < 0) {
            g.drawManaged(() -> {
                g.fill(x, y, x + w, y + h, 0xFF3A414E);
                for (int row = 0; row < h; row++) {
                    for (int col = (row % 4); col < w; col += 4) {
                        g.fill(x + col, y + row, x + col + 1, y + row + 1, 0xFF596273);
                    }
                }
            });
        } else {
            g.fill(x, y, x + w, y + h, 0xFF000000 | rgb);
        }
        inset(g, x, y, w, h);
    }

    public static void scrollbar(GuiGraphics g, int x, int y, int h, int total, int visible, int offset) {
        if (total <= visible) return;
        g.fill(x, y, x + 6, y + h, 0x70000000);
        int barH = Math.max(20, h * visible / total);
        int barY = y + (h - barH) * offset / Math.max(1, total - visible);
        g.fill(x, barY, x + 6, barY + barH, 0xFF4A5364);
        bevel(g, x, barY, 6, barH);
    }

    public static void tip(AbstractWidget widget, String text) {
        if (text != null && !text.isEmpty()) widget.setTooltip(Tooltip.create(Component.literal(text)));
    }
}
