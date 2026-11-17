package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

import com.misanthropy.linggango.let_there_be_atmosphere.client.CaptureHook;
import com.misanthropy.linggango.let_there_be_atmosphere.client.Diagnostics;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;

@OnlyIn(Dist.CLIENT)
final class Caustics {
    private Caustics() {}

    private static final FloatBuffer MATRIX = BufferUtils.createFloatBuffer(16);
    private static final double SCALE = 1.0 / 4.5;

    private static int frame;
    private static TextureTarget tile;
    private static float tileStep = Float.NaN;

    static void draw(Vec3 camera, float top, float slant, float strength) {
        SkyProgram program = SkyProgram.CAUSTICS;
        if (!program.ready()) {
            Diagnostics.skip(Diagnostics.CAUSTICS, "shader failed to load, see the log");
            return;
        }
        if (strength < 0.004F) {
            Diagnostics.skip(Diagnostics.CAUSTICS, "no sun to shine down");
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        if (FxConfig.pixelArt && !bakeTile()) return;
        bindColour(main);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        program.begin();
        SkyProgram.texture(1, Haze.noiseTexture());
        SkyProgram.texture(0, main.getDepthTextureId());
        SkyProgram.texture(2, tile != null ? tile.getColorTextureId() : 0);
        ViewCapture.INVERSE.get(MATRIX);
        GL20.glUniformMatrix4fv(program.uniform(0), false, MATRIX);
        GL20.glUniform4f(program.uniform(1), top, slant, 0F, strength);
        double u = camera.x * SCALE;
        double v = camera.z * SCALE;
        GL20.glUniform4f(program.uniform(2), (float) (u - Math.floor(u)), (float) (v - Math.floor(v)), (float) SCALE, CaveMotes.now());
        GL20.glUniform4f(program.uniform(3), (float) wrap(camera.x), (float) (camera.y - Math.floor(camera.y)),
                (float) wrap(camera.z), FxConfig.pixelArt ? 1F : 0F);
        CaptureHook.probeBegin("caustics");
        program.draw(3);
        CaptureHook.probeEnd("caustics");
        program.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        main.bindWrite(true);
        Diagnostics.mark(Diagnostics.CAUSTICS, Diagnostics.detail() ? String.format("strength %.2f", strength) : null);
    }

    private static boolean bakeTile() {
        SkyProgram program = SkyProgram.CAUSTICS_TILE;
        if (!program.ready()) {
            Diagnostics.skip(Diagnostics.CAUSTICS, "pixel tile shader failed to load, see the log");
            return false;
        }
        float step = (float) Math.floor(CaveMotes.now() * 10.0) / 10F;
        if (tile != null && step == tileStep) return true;
        tile = SunPass.fit(tile, 512, 512, true);
        tileStep = step;
        RenderSystem.disableBlend();
        tile.bindWrite(true);
        program.begin();
        GL20.glUniform4f(program.uniform(0), step, 0F, 0F, 0F);
        CaptureHook.probeBegin("caustics tile");
        program.draw(3);
        CaptureHook.probeEnd("caustics tile");
        program.end();
        return true;
    }

    private static double wrap(double v) {
        return v - Math.floor(v / 1024.0) * 1024.0;
    }

    static void bindColour(RenderTarget main) {
        if (frame == 0) frame = GlStateManager.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, frame);
        GlStateManager._glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, main.getColorTextureId(), 0);
        GlStateManager._viewport(0, 0, main.width, main.height);
    }
}
