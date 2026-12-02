package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

import com.misanthropy.linggango.let_there_be_atmosphere.Let_there_be_atmosphere;
import com.misanthropy.linggango.let_there_be_atmosphere.client.CaptureHook;
import com.misanthropy.linggango.let_there_be_atmosphere.client.Diagnostics;
import com.misanthropy.linggango.let_there_be_atmosphere.client.Tempo;
import com.misanthropy.linggango.let_there_be_atmosphere.tweaks.dynamic_fog.DynamicFogHandler;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.shaders.ProgramManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.Util;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.material.FogType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.nio.FloatBuffer;

@OnlyIn(Dist.CLIENT)
public final class LensDrops {
    private LensDrops() {}

    private static final ResourceLocation SHADER = new ResourceLocation(Let_there_be_atmosphere.MODID, "lens_drops");
    private static final int MAX = 64;
    private static final float RATE = 10F;
    private static final float SOAK_RATE = 14F;
    private static final float SLIDE_RADIUS = 0.0185F;
    private static final float STROKE_SPEED = 5.5F;
    private static final float STROKE_GAP = 0.3F;
    private static final float HOLD = 1.8F;
    private static final float HOLD_RADIUS = 0.03F;
    private static final float STUCK_RADIUS = 0.0085F;
    private static final float FLICK_TIME = 0.3F;
    private static final float FLICK_FADE = 0.15F;
    private static final float[] X = new float[MAX];
    private static final float[] Y = new float[MAX];
    private static final float[] R = new float[MAX];
    private static final float[] AGE = new float[MAX];
    private static final float[] LIFE = new float[MAX];
    private static final float[] SPEED = new float[MAX];
    private static final float[] TILT = new float[MAX];
    private static final float[] TRAIL = new float[MAX];
    private static final float[] TRACE = new float[MAX];
    private static final float[] SEED = new float[MAX];
    private static final float[] RUN = new float[MAX];
    private static final float[] VX = new float[MAX];
    private static final float[] VY = new float[MAX];
    private static final float[] SHAKE = new float[MAX];
    private static final float[] WOBBLE = new float[MAX];
    private static final boolean[] ALIVE = new boolean[MAX];
    private static final boolean[] SLIDING = new boolean[MAX];
    private static final boolean[] DRYING = new boolean[MAX];
    private static final boolean[] TORN = new boolean[MAX];
    private static final FloatBuffer DROPS = BufferUtils.createFloatBuffer(MAX * 4);
    private static final FloatBuffer FLOW = BufferUtils.createFloatBuffer(MAX * 4);
    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();
    private static final RandomSource RANDOM = RandomSource.create();

    private static ShaderInstance shader;
    private static int dropsUniform;
    private static int flowUniform;
    private static int screenUniform;
    private static TextureTarget copy;
    private static int vao;
    private static boolean loadFailed;
    private static long last;
    private static float carry;
    private static float soakCarry;
    private static boolean wasSoaked;
    private static float aspect = 1F;
    private static int count;
    private static float lastYaw;
    private static float lastPitch;
    private static long turnAt;
    private static float spinX;
    private static float spinY;
    private static float strokeX;
    private static float strokeY;
    private static float sinceStroke = 1F;
    private static float sinceShake = 9F;
    private static float flingX;
    private static float flingY;
    private static float strokePeak;
    private static float strength;
    private static int reversals;

    public static void apply() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        LocalPlayer player = mc.player;
        float soak = WetPlayer.soak();
        if ((!FxConfig.lensDrops && soak <= 0F && count == 0) || level == null || player == null) {
            Diagnostics.skip(Diagnostics.LENS_DROPS, "disabled");
            clear();
            return;
        }
        if (!DynamicFogHandler.active() || ColorGrade.shaderPackActive()) {
            Diagnostics.skip(Diagnostics.LENS_DROPS, "a shader pack owns the image");
            clear();
            return;
        }
        boolean rainy = FxConfig.lensDrops && level.dimensionType().hasSkyLight() && SkyGate.overworldLike(level);
        if (!rainy && soak <= 0F && count == 0) {
            Diagnostics.skip(Diagnostics.LENS_DROPS, "no rain in this dimension");
            clear();
            return;
        }
        RenderTarget main = mc.getMainRenderTarget();
        aspect = main.height > 0 ? (float) main.width / main.height : 1F;
        long now = Util.getNanos();
        float real = last == 0L ? 0F : Math.min((now - last) / 1.0E9F, 0.1F);
        float dt = real * Tempo.rate();
        last = now;
        if (!mc.isPaused()) {
            if (motion(mc.gameRenderer.getMainCamera(), now, real)) shake();
            step(mc, level, player, dt, rainy, soak);
        }
        if (count == 0) {
            Diagnostics.skip(Diagnostics.LENS_DROPS, "no drops");
            return;
        }
        if (shader == null && !loadFailed) load();
        if (shader == null) {
            Diagnostics.skip(Diagnostics.LENS_DROPS, "shader failed to load, see the log");
            return;
        }
        draw(main);
        Diagnostics.mark(Diagnostics.LENS_DROPS, Diagnostics.detail() ? count + " drops" : null);
    }

    private static void step(Minecraft mc, ClientLevel level, LocalPlayer player, float dt, boolean rainy, float soak) {
        Camera camera = mc.gameRenderer.getMainCamera();
        boolean submerged = camera.getFluidInCamera() != FogType.NONE;
        CURSOR.set(player.getBlockX(), player.getBlockY(), player.getBlockZ());
        float rain = level.getBiome(CURSOR).value().getPrecipitationAt(CURSOR) == Biome.Precipitation.RAIN ? level.getRainLevel(1F) : 0F;
        CURSOR.set(camera.getPosition().x, camera.getPosition().y, camera.getPosition().z);
        boolean falling = rainy && !submerged && rain > 0.05F && level.canSeeSky(CURSOR);
        boolean soaked = soak > 0F && !submerged && mc.options.getCameraType().isFirstPerson();
        boolean wet = falling || soaked;
        float up = -camera.getXRot();
        float look = up >= 0F ? 0.12F + 0.88F * (float) Math.pow(Math.min(up / 90F, 1F), 0.8) : Math.max(0F, 0.12F * (1F + up / 18F));
        if (falling && !Tempo.rainHeld()) carry = Math.min(carry + RATE * rain * look * (float) FxConfig.lensDropsAmount * dt, 4F);
        while (carry >= 1F) {
            carry -= 1F;
            spawn();
        }
        if (soaked && !wasSoaked) soakCarry = 9F;
        wasSoaked = soaked;
        if (soaked && sinceShake < 1F) soakCarry = Math.min(soakCarry, 0.5F);
        else if (soaked) soakCarry = Math.min(soakCarry + SOAK_RATE * soak * soak * dt, soakCarry > 4F ? 9F : 4F);
        while (soakCarry >= 1F) {
            soakCarry -= 1F;
            spawnSoak();
        }

        count = 0;
        for (int i = 0; i < MAX; i++) {
            if (!ALIVE[i]) continue;
            if (!wet) {
                if (!DRYING[i]) {
                    DRYING[i] = true;
                    LIFE[i] = Math.min(LIFE[i], AGE[i] + (submerged ? 0.35F : 1.8F + SEED[i] * 3F));
                }
            } else {
                DRYING[i] = false;
            }
            AGE[i] += dt;
            if (AGE[i] >= LIFE[i]) {
                ALIVE[i] = false;
                continue;
            }
            if (!SLIDING[i] && R[i] > SLIDE_RADIUS && AGE[i] > 0.4F + SEED[i]) SLIDING[i] = true;
            if (SLIDING[i] && !TORN[i]) slide(i, dt);
            if (TORN[i]) fly(i, dt);
            SHAKE[i] *= (float) Math.exp(-dt / 1.3F);
            WOBBLE[i] *= (float) Math.exp(-dt * 12F);
            float margin = R[i] * (TORN[i] ? 6F : 2F);
            if (Y[i] < -margin || Y[i] > 1F + margin || X[i] < -0.3F || X[i] > 1.3F) ALIVE[i] = false;
        }
        merge();
        for (int i = 0; i < MAX; i++) if (ALIVE[i]) count++;
    }

    private static boolean motion(Camera camera, long now, float real) {
        float yaw = camera.getYRot();
        float pitch = camera.getXRot();
        float seconds = (now - turnAt) / 1.0E9F;
        float turnX = Mth.wrapDegrees(yaw - lastYaw) * Mth.DEG_TO_RAD;
        float turnY = (lastPitch - pitch) * Mth.DEG_TO_RAD;
        lastYaw = yaw;
        lastPitch = pitch;
        turnAt = now;
        sinceStroke += real;
        sinceShake += real;
        if (seconds <= 0F || seconds > 0.1F) {
            spinX = spinY = strokePeak = 0F;
            sinceStroke = STROKE_GAP;
            reversals = 0;
            return false;
        }
        float follow = 1F - (float) Math.exp(-seconds / 0.02F);
        spinX += (turnX / seconds - spinX) * follow;
        spinY += (turnY / seconds - spinY) * follow;
        float spin = (float) Math.sqrt(spinX * spinX + spinY * spinY);
        if (spin < STROKE_SPEED) return false;
        float dirX = spinX / spin;
        float dirY = spinY / spin;
        float along = dirX * strokeX + dirY * strokeY;
        if (sinceStroke >= STROKE_GAP || along < -0.3F) {
            boolean reversed = sinceStroke < STROKE_GAP;
            if (reversed) {
                flingX = strokeX;
                flingY = strokeY;
                strength = Mth.clamp((strokePeak - 4.5F) / 10F, 0.35F, 1F);
                reversals++;
            } else {
                reversals = 0;
            }
            strokeX = dirX;
            strokeY = dirY;
            strokePeak = spin;
            sinceStroke = 0F;
            if (!reversed || reversals < 2) return false;
            sinceShake = 0F;
            return true;
        }
        strokePeak = Math.max(strokePeak, spin);
        if (along > 0.5F) sinceStroke = 0F;
        return false;
    }

    private static void shake() {
        for (int i = 0; i < MAX; i++) {
            if (!ALIVE[i] || TORN[i] || AGE[i] == 0F) continue;
            WOBBLE[i] = 1F;
            if (R[i] < STUCK_RADIUS || LIFE[i] - AGE[i] < 1.4F) continue;
            SHAKE[i] += strength * (0.6F + 0.8F * RANDOM.nextFloat());
            if (SHAKE[i] >= HOLD * (0.6F + SEED[i]) * (float) Math.pow(HOLD_RADIUS / R[i], 0.83)) {
                float dirX = flingX;
                float dirY = flingY - 0.25F;
                float dir = Math.max((float) Math.sqrt(dirX * dirX + dirY * dirY), 1.0E-3F);
                flick(i, dirX / dir, dirY / dir);
            }
        }
    }

    private static void flick(int i, float dirX, float dirY) {
        TORN[i] = true;
        float veer = (RANDOM.nextFloat() - 0.5F) * 0.4F;
        float cos = (float) Math.cos(veer);
        float sin = (float) Math.sin(veer);
        float speed = 5F + RANDOM.nextFloat() * 2.5F;
        VX[i] = (dirX * cos - dirY * sin) * speed;
        VY[i] = (dirX * sin + dirY * cos) * speed;
        LIFE[i] = Math.min(LIFE[i], AGE[i] + FLICK_TIME);
        TRAIL[i] = 0F;
        TRACE[i] = 0F;
        int bead = RANDOM.nextFloat() < 0.6F ? free() : -1;
        if (bead >= 0) birth(bead, X[i], Y[i], 0.004F + RANDOM.nextFloat() * 0.003F, 2F + RANDOM.nextFloat() * 2F);
    }

    private static void fly(int i, float dt) {
        X[i] += VX[i] * dt / aspect;
        Y[i] += VY[i] * dt;
    }

    private static void slide(int i, float dt) {
        float top = Mth.clamp((R[i] - 0.0155F) * 11F, 0F, 0.2F);
        float s = Mth.clamp(0.5F + 0.9F * (float) Math.sin(AGE[i] * 2.7F + SEED[i] * 50F), 0F, 1F);
        float target = top * s * s * (3F - 2F * s);
        SPEED[i] += (target - SPEED[i]) * Math.min(1F, dt * 4F);
        float step = SPEED[i] * dt;
        X[i] -= (float) Math.sin(TILT[i]) * step / aspect;
        Y[i] -= (float) Math.cos(TILT[i]) * step;
        R[i] = Math.max(0.0085F, R[i] - step * 0.02F);
        TRAIL[i] = Math.min(TRAIL[i] + step, 0.15F);
        TRACE[i] = SPEED[i] > 0.012F ? Math.min(1F, TRACE[i] + dt * 4F) : Math.max(0F, TRACE[i] - dt * 0.3F);
        RUN[i] += step;
        if (RUN[i] > 0.075F) {
            RUN[i] = 0F;
            int bead = free();
            if (bead >= 0) {
                birth(bead, X[i] + (float) Math.sin(TILT[i]) * R[i] * 1.4F / aspect, Y[i] + R[i] * 1.3F, 0.0035F + RANDOM.nextFloat() * 0.003F, 2.5F + RANDOM.nextFloat() * 2.5F);
            }
        }
    }

    private static void merge() {
        for (int i = 0; i < MAX; i++) {
            if (!ALIVE[i] || TORN[i]) continue;
            for (int j = i + 1; j < MAX; j++) {
                if (!ALIVE[j] || TORN[j]) continue;
                float dx = (X[i] - X[j]) * aspect;
                float dy = Y[i] - Y[j];
                float reach = (R[i] + R[j]) * 0.85F;
                if (dx * dx + dy * dy > reach * reach) continue;
                int big = R[i] >= R[j] ? i : j;
                int small = big == i ? j : i;
                float a = R[big] * R[big];
                float b = R[small] * R[small];
                X[big] = (X[big] * a + X[small] * b) / (a + b);
                Y[big] = (Y[big] * a + Y[small] * b) / (a + b);
                SHAKE[big] = Math.max(SHAKE[big], SHAKE[small]);
                R[big] = (float) Math.sqrt(a + b);
                LIFE[big] = Math.max(LIFE[big], AGE[big] + Math.min(LIFE[small] - AGE[small], 6F));
                ALIVE[small] = false;
                if (R[big] > SLIDE_RADIUS && !SLIDING[big]) {
                    SLIDING[big] = true;
                    SPEED[big] = 0.02F;
                }
                if (small == i) break;
            }
        }
    }

    private static int free() {
        for (int i = 0; i < MAX; i++) if (!ALIVE[i]) return i;
        return -1;
    }

    private static void spawn() {
        int i = free();
        if (i < 0) return;
        float roll = RANDOM.nextFloat();
        float r = roll > 0.9F ? 0.026F + RANDOM.nextFloat() * 0.012F : 0.009F + 0.014F * roll * roll;
        birth(i, 0.02F + RANDOM.nextFloat() * 0.96F, 0.03F + RANDOM.nextFloat() * 0.97F, r, 6F + RANDOM.nextFloat() * 5F);
    }

    private static void spawnSoak() {
        int i = free();
        if (i < 0) return;
        float roll = RANDOM.nextFloat();
        float top = RANDOM.nextFloat();
        birth(i, 0.02F + RANDOM.nextFloat() * 0.96F, 0.35F + 0.65F * (1F - top * top), roll > 0.6F ? 0.024F + RANDOM.nextFloat() * 0.016F : 0.012F + 0.01F * roll, 3F + RANDOM.nextFloat() * 3F);
        if (R[i] > SLIDE_RADIUS) {
            SLIDING[i] = true;
            SPEED[i] = 0.03F;
        }
    }

    private static void birth(int i, float x, float y, float r, float life) {
        ALIVE[i] = true;
        SLIDING[i] = false;
        DRYING[i] = false;
        TORN[i] = false;
        VX[i] = 0F;
        VY[i] = 0F;
        SHAKE[i] = 0F;
        WOBBLE[i] = 0F;
        X[i] = x;
        Y[i] = y;
        R[i] = r;
        AGE[i] = 0F;
        LIFE[i] = life;
        SPEED[i] = 0F;
        TILT[i] = (RANDOM.nextFloat() - 0.5F) * 0.24F;
        TRAIL[i] = 0F;
        TRACE[i] = 0F;
        SEED[i] = RANDOM.nextFloat();
        RUN[i] = 0F;
    }

    private static void clear() {
        if (count == 0) return;
        for (int i = 0; i < MAX; i++) ALIVE[i] = false;
        count = 0;
        carry = 0F;
        soakCarry = 0F;
    }

    private static void draw(RenderTarget main) {
        int width = main.width;
        int height = main.height;
        copy = fit(copy, width, height);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.frameBufferId);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, copy.frameBufferId);
        GlStateManager._glBlitFrameBuffer(0, 0, width, height, 0, 0, width, height, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);

        DROPS.clear();
        FLOW.clear();
        int n = 0;
        for (int i = 0; i < MAX; i++) {
            if (!ALIVE[i]) continue;
            float in = Mth.clamp(AGE[i] / 0.3F, 0F, 1F);
            float out = Mth.clamp((LIFE[i] - AGE[i]) / (TORN[i] ? FLICK_FADE : 1.4F), 0F, 1F);
            float fade = in * out * out * (3F - 2F * out);
            float size = (0.75F + 0.25F * in) * (0.8F + 0.2F * out);
            float slideX = SLIDING[i] && !TORN[i] ? -(float) Math.sin(TILT[i]) * SPEED[i] : 0F;
            float slideY = SLIDING[i] && !TORN[i] ? -(float) Math.cos(TILT[i]) * SPEED[i] : 0F;
            float moveX = slideX + VX[i];
            float moveY = slideY + VY[i];
            float move = (float) Math.sqrt(moveX * moveX + moveY * moveY);
            float stretch = TORN[i] ? 1.6F : Mth.clamp(move * 6F, 0F, 1F);
            float angle = move > 1.0E-4F ? (float) Math.atan2(-moveX, -moveY) : TILT[i];
            float jiggleX = 0F;
            float jiggleY = 0F;
            if (!TORN[i] && WOBBLE[i] > 0.01F) {
                float swing = WOBBLE[i] * (float) Math.sin(AGE[i] * 75F + SEED[i] * 20F);
                float wobble = swing * 0.7F * Mth.clamp(R[i] / 0.03F, 0.3F, 1F);
                stretch += wobble;
                jiggleX = flingX * swing * R[i] * 0.3F;
                jiggleY = flingY * swing * R[i] * 0.3F;
                if (TRACE[i] <= 0.002F || TRAIL[i] <= 0F) angle = (float) Math.atan2(-flingX, -flingY);
            }
            DROPS.put(X[i] + jiggleX / aspect).put(Y[i] + jiggleY).put(R[i] * size).put(fade);
            FLOW.put(stretch).put(TORN[i] ? Math.min(move * 0.02F, R[i] * 4F) : TRAIL[i]).put(angle).put(TORN[i] ? 1F : TRACE[i]);
            n++;
        }
        DROPS.flip();
        FLOW.flip();

        CaptureHook.probeBegin("lens_drops");
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableBlend();
        if (vao == 0) vao = GlStateManager._glGenVertexArrays();
        GlStateManager._glBindVertexArray(vao);
        main.bindWrite(true);
        ProgramManager.glUseProgram(shader.getId());
        GlStateManager._activeTexture(GL13.GL_TEXTURE0);
        GlStateManager._bindTexture(copy.getColorTextureId());
        GL20.glUniform4fv(dropsUniform, DROPS);
        GL20.glUniform4fv(flowUniform, FLOW);
        GL20.glUniform4f(screenUniform, aspect, 1F / height, n, FxConfig.pixelArt ? 1F / 180F : 0F);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 3);
        GlStateManager._bindTexture(0);
        shader.clear();
        BufferUploader.invalidate();
        GlStateManager._glBindVertexArray(0);
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        CaptureHook.probeEnd("lens_drops");
    }

    private static TextureTarget fit(TextureTarget target, int width, int height) {
        if (target == null) {
            target = new TextureTarget(width, height, false, Minecraft.ON_OSX);
        } else if (target.width != width || target.height != height) {
            target.resize(width, height, Minecraft.ON_OSX);
        } else {
            return target;
        }
        target.setFilterMode(GL11.GL_LINEAR);
        return target;
    }

    private static void load() {
        try {
            ShaderInstance loaded = new ShaderInstance(Minecraft.getInstance().getResourceManager(), SHADER, DefaultVertexFormat.POSITION);
            int id = loaded.getId();
            dropsUniform = GlStateManager._glGetUniformLocation(id, "Drops");
            flowUniform = GlStateManager._glGetUniformLocation(id, "Flow");
            screenUniform = GlStateManager._glGetUniformLocation(id, "Screen");
            ProgramManager.glUseProgram(id);
            GlStateManager._glUniform1i(GlStateManager._glGetUniformLocation(id, "DiffuseSampler"), 0);
            loaded.clear();
            shader = loaded;
        } catch (IOException | RuntimeException e) {
            loadFailed = true;
            Diagnostics.LOG.error("[atmosphere] screen drops shader failed to load", e);
        }
    }
}
