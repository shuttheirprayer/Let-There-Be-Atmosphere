package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

import com.misanthropy.linggango.let_there_be_atmosphere.client.CaptureHook;
import com.misanthropy.linggango.let_there_be_atmosphere.tweaks.dynamic_fog.DynamicFogHandler;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

@OnlyIn(Dist.CLIENT)
public final class SceneDepth {
    private SceneDepth() {}

    private static TextureTarget terrain;
    private static TextureTarget solid;
    private static boolean terrainFresh;
    private static boolean solidFresh;
    private static boolean colourFresh;

    public static void onTerrainDoneStage(RenderLevelStageEvent event) {
        terrainFresh = false;
        solidFresh = false;
        colourFresh = false;
        boolean reflect = WaterReflections.arm(event);
        if (!reflect && !shadowsWanted(event.getPartialTick()) && !ToonOutlines.wanted()) {
            if (!FxConfig.sunShadows && !FxConfig.waterReflections) release();
            return;
        }
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        CaptureHook.probeBegin("terrain_depth");
        terrain = fit(terrain, main);
        blit(main, terrain, GL11.GL_DEPTH_BUFFER_BIT | (reflect ? GL11.GL_COLOR_BUFFER_BIT : 0));
        main.bindWrite(false);
        CaptureHook.probeEnd("terrain_depth");
        terrainFresh = true;
        colourFresh = reflect;
    }

    public static void onEntitiesDoneStage(RenderLevelStageEvent event) {
        if (!terrainFresh) return;
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        CaptureHook.probeBegin("solid_depth");
        solid = fit(solid, main);
        blit(main, solid, GL11.GL_DEPTH_BUFFER_BIT);
        main.bindWrite(false);
        CaptureHook.probeEnd("solid_depth");
        solidFresh = true;
    }

    public static void onFrameDoneStage(RenderLevelStageEvent event) {
        terrainFresh = false;
        solidFresh = false;
        colourFresh = false;
    }

    static boolean ready() {
        return terrainFresh && solidFresh;
    }

    static int terrainDepth() {
        return terrain.getDepthTextureId();
    }

    static int terrainColour() {
        return colourFresh ? terrain.getColorTextureId() : 0;
    }

    static int solidDepth() {
        return solid.getDepthTextureId();
    }

    private static void release() {
        if (terrain != null) terrain.destroyBuffers();
        if (solid != null) solid.destroyBuffers();
        terrain = null;
        solid = null;
    }

    private static boolean shadowsWanted(float partialTick) {
        if (!FxConfig.sunShadows || FxConfig.sunShadowStrength <= 0.0 || !DynamicFogHandler.active() || ColorGrade.shaderPackActive()) return false;
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || !level.dimensionType().hasSkyLight() || !SkyGate.overworldLike(level)) return false;
        return Mth.cos(level.getTimeOfDay(partialTick) * Mth.TWO_PI) > 0.04F;
    }

    private static void blit(RenderTarget from, RenderTarget to, int bits) {
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, from.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, to.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, from.width, from.height, 0, 0, to.width, to.height, bits, GL11.GL_NEAREST);
    }

    private static TextureTarget fit(TextureTarget target, RenderTarget main) {
        if (target == null) {
            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (target.width != main.width || target.height != main.height) {
            target.resize(main.width, main.height, Minecraft.ON_OSX);
        } else if (main.isStencilEnabled() == target.isStencilEnabled()) {
            return target;
        } else if (!main.isStencilEnabled()) {
            target.destroyBuffers();
            target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        }
        if (main.isStencilEnabled() && !target.isStencilEnabled()) target.enableStencil();
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }
}
