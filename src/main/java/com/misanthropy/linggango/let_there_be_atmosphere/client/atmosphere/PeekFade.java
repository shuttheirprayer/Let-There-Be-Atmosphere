package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

final class PeekFade {
    private static final long HOLD_MS = 250L;
    private static TextureTarget layer;

    private float amount;
    private long lastNanos;
    private long rightDownAt = -1L;
    private boolean rightPeeked;
    private boolean layered;

    void rightDown() {
        rightDownAt = Util.getMillis();
        rightPeeked = false;
    }

    boolean rightUpWasTap() {
        boolean tap = rightDownAt >= 0L && !rightPeeked;
        rightDownAt = -1L;
        return tap;
    }

    boolean rightHeld() {
        if (rightDownAt < 0L || !Minecraft.getInstance().mouseHandler.isRightPressed()) return false;
        if (Util.getMillis() - rightDownAt >= HOLD_MS) rightPeeked = true;
        return rightPeeked;
    }

    float step(float target) {
        long now = Util.getNanos();
        float dt = lastNanos == 0L ? 0F : Math.min((now - lastNanos) / 1.0E9F, 0.1F);
        lastNanos = now;
        amount += (target - amount) * (1F - (float) Math.exp(-dt * (target > amount ? 16F : 11F)));
        if (Math.abs(target - amount) < 0.004F) amount = target;
        return amount;
    }

    float amount() {
        return amount;
    }

    boolean begin(GuiGraphics g, float alpha) {
        layered = alpha < 0.995F;
        if (!layered) return false;
        g.flush();
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (layer == null) {
            layer = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (layer.width != main.width || layer.height != main.height) {
            layer.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        layer.setClearColor(0F, 0F, 0F, 0F);
        layer.clear(Minecraft.ON_OSX);
        layer.bindWrite(true);
        return true;
    }

    void end(GuiGraphics g, float alpha) {
        if (!layered) return;
        layered = false;
        g.flush();
        Minecraft.getInstance().getMainRenderTarget().bindWrite(true);
        if (alpha <= 0.003F) return;
        int w = g.guiWidth(), h = g.guiHeight();
        RenderSystem.setShaderTexture(0, layer.getColorTextureId());
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1F, 1F, 1F, alpha);
        Matrix4f m = g.pose().last().pose();
        BufferBuilder b = Tesselator.getInstance().getBuilder();
        b.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.vertex(m, 0F, 0F, 0F).uv(0F, 1F).endVertex();
        b.vertex(m, 0F, h, 0F).uv(0F, 0F).endVertex();
        b.vertex(m, w, h, 0F).uv(1F, 0F).endVertex();
        b.vertex(m, w, 0F, 0F).uv(1F, 1F).endVertex();
        BufferUploader.drawWithShader(b.end());
        RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
        RenderSystem.enableDepthTest();
    }
}
