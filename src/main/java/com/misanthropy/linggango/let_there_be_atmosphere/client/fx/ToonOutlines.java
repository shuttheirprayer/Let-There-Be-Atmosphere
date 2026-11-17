package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

import com.misanthropy.linggango.let_there_be_atmosphere.client.CaptureHook;
import com.misanthropy.linggango.let_there_be_atmosphere.client.Diagnostics;
import com.misanthropy.linggango.let_there_be_atmosphere.tweaks.dynamic_fog.DynamicFogHandler;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import org.lwjgl.opengl.GL20;

@OnlyIn(Dist.CLIENT)
public final class ToonOutlines {
    private ToonOutlines() {}

    private static TextureTarget terrain, plants, entities;
    private static int captured;

    private static boolean wanted() {
        return FxConfig.toonOutlines && FxConfig.toonOutlineStrength > 0.0 && DynamicFogHandler.active() && !ColorGrade.shaderPackActive();
    }

    private static void release() {
        if (terrain != null) terrain.destroyBuffers();
        if (plants != null) plants.destroyBuffers();
        if (entities != null) entities.destroyBuffers();
        terrain = null;
        plants = null;
        entities = null;
    }

    private static TextureTarget snapshot(TextureTarget into, RenderTarget main) {
        if (into == null) {
            into = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        } else if (into.width != main.width || into.height != main.height) {
            into.resize(main.width, main.height, Minecraft.ON_OSX);
        }
        into.copyDepthFrom(main);
        main.bindWrite(false);
        return into;
    }

    public static void onTerrainDone(RenderLevelStageEvent event) {
        captured = 0;
        if (!wanted()) {
            release();
            return;
        }
        terrain = snapshot(terrain, Minecraft.getInstance().getMainRenderTarget());
        captured = 1;
    }

    public static void onPlantsDone(RenderLevelStageEvent event) {
        if (captured != 1) return;
        plants = snapshot(plants, Minecraft.getInstance().getMainRenderTarget());
        captured = 2;
    }

    public static void onEntitiesDone(RenderLevelStageEvent event) {
        if (captured != 2) return;
        entities = snapshot(entities, Minecraft.getInstance().getMainRenderTarget());
        captured = 3;
    }

    public static void onRenderToonOutlinesStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        if (!wanted()) {
            Diagnostics.skip(Diagnostics.OUTLINES, "disabled or a shader pack owns the image");
            return;
        }
        if (!ViewCapture.fresh || captured != 3) {
            Diagnostics.skip(Diagnostics.OUTLINES, "depth snapshots missed this frame");
            return;
        }
        SkyProgram program = SkyProgram.TOON_OUTLINE;
        if (!program.ready()) {
            Diagnostics.skip(Diagnostics.OUTLINES, "shader failed to load, see the log");
            return;
        }
        float m22 = ViewCapture.PROJECTION.m22();
        float m32 = ViewCapture.PROJECTION.m32();
        float near = m32 / (m22 - 1F);
        float far = m32 / (m22 + 1F);
        RenderTarget main = Minecraft.getInstance().getMainRenderTarget();
        float reach = Math.max(24F, Math.min((float) FxConfig.toonOutlineDistance, ViewCapture.fogEnd));
        Caustics.bindColour(main);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.DST_COLOR, GlStateManager.DestFactor.ZERO);
        program.begin();
        SkyProgram.texture(0, terrain.getDepthTextureId());
        SkyProgram.texture(1, plants.getDepthTextureId());
        SkyProgram.texture(2, entities.getDepthTextureId());
        GL20.glUniform4f(program.uniform(0), Math.max(1, Math.round(main.height / 540F * (float) FxConfig.toonOutlineWidth)),
                (float) FxConfig.toonOutlineStrength, near, far);
        GL20.glUniform4f(program.uniform(1), reach * 0.6F, reach, FxConfig.toonOutlineBlocks ? 0.7F : 0F, main.height * 0.5F * ViewCapture.PROJECTION.m11());
        int ink = FxConfig.toonOutlineHex;
        GL20.glUniform3f(program.uniform(2), (ink >> 16 & 255) / 255F, (ink >> 8 & 255) / 255F, (ink & 255) / 255F);
        CaptureHook.probeBegin("outlines");
        program.draw(3);
        CaptureHook.probeEnd("outlines");
        program.end();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        main.bindWrite(true);
        captured = 0;
        Diagnostics.mark(Diagnostics.OUTLINES, null);
    }
}
