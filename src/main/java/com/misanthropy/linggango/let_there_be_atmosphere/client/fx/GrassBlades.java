package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

import com.misanthropy.linggango.let_there_be_atmosphere.Let_there_be_atmosphere;
import com.misanthropy.linggango.let_there_be_atmosphere.client.Diagnostics;
import com.misanthropy.linggango.let_there_be_atmosphere.tweaks.dynamic_fog.DynamicFogHandler;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;

@OnlyIn(Dist.CLIENT)
@Mod.EventBusSubscriber(modid = Let_there_be_atmosphere.MODID, value = Dist.CLIENT)
public final class GrassBlades {
    private GrassBlades() {}

    private static final ResourceLocation SHEET = new ResourceLocation(Let_there_be_atmosphere.MODID, "textures/fx/grass_blades.png");
    private static final int GRID = 7;
    private static final int PER_CHUNK = 256;
    private static final int SLOTS = GRID * GRID * PER_CHUNK;
    private static final ResourceLocation TALL = new ResourceLocation(Let_there_be_atmosphere.MODID, "textures/fx/grass_blades_tall.png");
    private static final int BLADES = 12;
    private static final int TALL_BLADES = 20;
    private static final int MAX_AGE = 200;
    private static final float REBASE = 1800F;
    private static final double REACH = 1024.0;
    private static final float RADIUS = 48F;

    private static final float[][] ROW = new float[2][SLOTS * 4];
    private static final FloatBuffer UPLOAD = BufferUtils.createFloatBuffer(SLOTS * 4);
    private static final long[] HELD = new long[GRID * GRID];
    private static final int[] AGE = new int[GRID * GRID];
    private static final int[] TINTS = new int[16];
    private static final int[] PLACED = new int[GRID * GRID];
    private static final int[] SLOT_X = new int[GRID * GRID];
    private static final int[] SLOT_Z = new int[GRID * GRID];
    private static final int[] LOW = new int[GRID * GRID];
    private static final int[] HIGH = new int[GRID * GRID];
    private static final AABB[] BOX = new AABB[GRID * GRID];
    private static final boolean[] CHANGED = new boolean[GRID * GRID];
    private static final IntBuffer FIRSTS = BufferUtils.createIntBuffer(GRID * GRID);
    private static final IntBuffer COUNTS = BufferUtils.createIntBuffer(GRID * GRID);
    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos BELOW = new BlockPos.MutableBlockPos();
    private static final BlockPos.MutableBlockPos CELL = new BlockPos.MutableBlockPos();
    private static final Matrix4f MATRIX = new Matrix4f();

    private static long base = Util.getNanos();
    private static int data;
    private static int dirtyFrom = Integer.MAX_VALUE;
    private static int dirtyTo = -1;
    private static boolean anchored;
    private static double anchorX, anchorY, anchorZ;
    private static ClientLevel level;
    private static int sweep;
    private static int count;
    private static boolean anyChanged;

    static {
        java.util.Arrays.fill(HELD, Long.MIN_VALUE);
    }

    private static float now() {
        return (Util.getNanos() - base) / 1.0E9F;
    }

    private static boolean on() {
        return FxConfig.grassBlades && FxConfig.grassBladesDensity > 0.0;
    }

    public static void onGrassBladeTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel current = mc.level;
        LocalPlayer player = mc.player;
        if (current == null || player == null || !on() || !DynamicFogHandler.active() || !current.dimensionType().hasSkyLight()) {
            if (anchored) reset();
            Diagnostics.skip(Diagnostics.BLADES, "disabled, or no sky here");
            return;
        }
        if (mc.isPaused()) return;
        if (current != level) {
            level = current;
            reset();
        }
        double px = player.getX(), py = player.getY(), pz = player.getZ();
        if (!anchored || Math.abs(px - anchorX) > REACH || Math.abs(pz - anchorZ) > REACH || Math.abs(py - anchorY) > REACH) {
            reset();
            anchorX = Math.floor(px);
            anchorY = Math.floor(py);
            anchorZ = Math.floor(pz);
            anchored = true;
        }
        float now = now();
        if (now > REBASE) {
            for (int i = 0; i < SLOTS; i++) ROW[1][i * 4 + 3] = Math.max(ROW[1][i * 4 + 3] - now, -1000F);
            base = Util.getNanos();
            markDirty(0, SLOTS);
            now = 0F;
        }
        rebuildChanged();
        step(player.getBlockX(), player.getBlockZ(), now);
        Diagnostics.mark(Diagnostics.BLADES, Diagnostics.detail() ? count + " grass blocks" : null);
    }

    private static void reset() {
        for (float[] row : ROW) java.util.Arrays.fill(row, 0F);
        java.util.Arrays.fill(HELD, Long.MIN_VALUE);
        java.util.Arrays.fill(PLACED, 0);
        java.util.Arrays.fill(CHANGED, false);
        anyChanged = false;
        count = 0;
        anchored = false;
        markDirty(0, SLOTS);
    }

    private static void markDirty(int from, int to) {
        dirtyFrom = Math.min(dirtyFrom, from);
        dirtyTo = Math.max(dirtyTo, to);
    }

    private static void step(int blockX, int blockZ, float now) {
        int cx = SectionPos.blockToSectionCoord(blockX);
        int cz = SectionPos.blockToSectionCoord(blockZ);
        for (int i = 0; i < AGE.length; i++) AGE[i]++;
        int pick = -1;
        for (int i = 0; i < HELD.length && pick < 0; i++) {
            int slot = (sweep + i) % HELD.length;
            if (HELD[slot] != key(wanted(cx, slot % GRID), wanted(cz, slot / GRID))) pick = slot;
        }
        if (pick < 0) {
            sweep = (sweep + 1) % HELD.length;
            if (AGE[sweep] < MAX_AGE) return;
            pick = sweep;
        }
        int wx = wanted(cx, pick % GRID), wz = wanted(cz, pick / GRID);
        long key = key(wx, wz);
        fill(pick, wx, wz, HELD[pick] == key ? -1000F : now);
        HELD[pick] = ready(wx, wz) ? key : Long.MIN_VALUE;
        AGE[pick] = 0;
    }

    public static void changed(ClientLevel current, BlockPos pos) {
        if (!anchored || current != level) return;
        int cx = SectionPos.blockToSectionCoord(pos.getX()), cz = SectionPos.blockToSectionCoord(pos.getZ());
        int slot = Math.floorMod(cx, GRID) + Math.floorMod(cz, GRID) * GRID;
        if (HELD[slot] != key(cx, cz) || pos.getY() < current.getHeight(Heightmap.Types.MOTION_BLOCKING, pos.getX(), pos.getZ()) - 41) return;
        CHANGED[slot] = true;
        anyChanged = true;
    }

    private static void rebuildChanged() {
        if (!anyChanged) return;
        anyChanged = false;
        for (int slot = 0; slot < CHANGED.length; slot++) {
            if (!CHANGED[slot]) continue;
            CHANGED[slot] = false;
            long key = HELD[slot];
            if (key != Long.MIN_VALUE) fill(slot, (int) (key >> 32), (int) key, -1000F);
        }
    }

    private static boolean ready(int cx, int cz) {
        return level.hasChunk(cx, cz) && level.getLightEngine().lightOnInSection(SectionPos.of(cx, 0, cz));
    }

    private static long key(int cx, int cz) {
        return (long) cx << 32 | (cz & 0xFFFFFFFFL);
    }

    private static int wanted(int center, int slot) {
        int low = center - GRID / 2;
        return low + Math.floorMod(slot - low, GRID);
    }

    private static void fill(int slot, int cx, int cz, float birth) {
        int first = slot * PER_CHUNK;
        for (int i = first; i < first + PER_CHUNK; i++) {
            if (ROW[1][i * 4 + 1] > 0F) count--;
        }
        java.util.Arrays.fill(ROW[1], first * 4, (first + PER_CHUNK) * 4, 0F);
        java.util.Arrays.fill(TINTS, -1);
        PLACED[slot] = 0;
        SLOT_X[slot] = cx;
        SLOT_Z[slot] = cz;
        LOW[slot] = Integer.MAX_VALUE;
        HIGH[slot] = Integer.MIN_VALUE;
        if (ready(cx, cz)) {
            float density = (float) FxConfig.grassBladesDensity;
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    if (place(first + PLACED[slot], (cx << 4) + x, (cz << 4) + z, birth, density)) {
                        count++;
                        PLACED[slot]++;
                        LOW[slot] = Math.min(LOW[slot], CURSOR.getY());
                        HIGH[slot] = Math.max(HIGH[slot], CURSOR.getY());
                    }
                }
            }
        }
        double x0 = cx << 4, z0 = cz << 4;
        BOX[slot] = PLACED[slot] == 0 ? null : new AABB(x0 - 1.0, LOW[slot] - 0.5, z0 - 1.0, x0 + 17.0, HIGH[slot] + 1.6, z0 + 17.0);
        markDirty(first, first + PER_CHUNK);
    }

    private static boolean place(int index, int x, int z, float birth, float density) {
        float patch = patch(x, z);
        if (patch <= 0F || hash(x, z, 15) >= patch * 2.2F) return false;
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        int ground = Integer.MIN_VALUE;
        for (int y = top - 1; y > top - 40; y--) {
            BELOW.set(x, y, z);
            BlockState state = level.getBlockState(BELOW);
            if (!state.getFluidState().isEmpty() || (state.blocksMotion() && !state.is(BlockTags.LEAVES))) {
                ground = y + 1;
                break;
            }
        }
        if (ground == Integer.MIN_VALUE) return false;
        BELOW.set(x, ground - 1, z);
        if (!level.getBlockState(BELOW).is(Blocks.GRASS_BLOCK)) return false;
        CURSOR.set(x, ground, z);
        BlockState above = level.getBlockState(CURSOR);
        if (!above.isAir() && !(above.is(BlockTags.REPLACEABLE) && above.getFluidState().isEmpty() && !above.is(Blocks.SNOW))) return false;
        int o = index * 4;
        ROW[0][o] = (float) (x - anchorX);
        ROW[0][o + 1] = (float) (ground - anchorY);
        ROW[0][o + 2] = (float) (z - anchorZ);
        ROW[0][o + 3] = tint(x, z);
        ROW[1][o] = level.getBrightness(LightLayer.BLOCK, CURSOR) * 16 + level.getBrightness(LightLayer.SKY, CURSOR);
        ROW[1][o + 1] = 0.05F + 0.95F * hash(x, z);
        ROW[1][o + 2] = density * (0.25F + 0.75F * patch);
        ROW[1][o + 3] = birth;
        return true;
    }

    private static float tint(int x, int z) {
        int cell = ((z & 15) >> 2) * 4 + ((x & 15) >> 2);
        if (TINTS[cell] < 0) {
            CELL.set((x & ~3) + 2, CURSOR.getY(), (z & ~3) + 2);
            TINTS[cell] = level.getBlockTint(CELL, net.minecraft.client.renderer.BiomeColors.GRASS_COLOR_RESOLVER) & 0xFFFFFF;
        }
        return TINTS[cell];
    }

    private static float patch(int x, int z) {
        float present = smooth(0.40F, 0.47F, field(x, z, 30F, 11));
        if (present <= 0F) return 0F;
        return present * (0.1F + 0.9F * smooth(0.36F, 0.66F, field(x, z, 22F, 21)));
    }

    private static float field(int x, int z, float scale, int seed) {
        float warp = scale * 0.55F;
        float qx = x / scale + (value(x / warp, z / warp, seed) - 0.5F) * 1.1F;
        float qz = z / scale + (value(x / warp, z / warp, seed + 1) - 0.5F) * 1.1F;
        return 0.68F * value(qx, qz, seed + 2) + 0.32F * value(qx * 2.6F, qz * 2.6F, seed + 3);
    }

    private static float value(float x, float z, int seed) {
        int xi = Mth.floor(x), zi = Mth.floor(z);
        float fx = x - xi, fz = z - zi;
        fx = fx * fx * (3F - 2F * fx);
        fz = fz * fz * (3F - 2F * fz);
        float a = hash(xi, zi, seed), b = hash(xi + 1, zi, seed);
        float c = hash(xi, zi + 1, seed), d = hash(xi + 1, zi + 1, seed);
        return Mth.lerp(fz, Mth.lerp(fx, a, b), Mth.lerp(fx, c, d));
    }

    private static float smooth(float a, float b, float x) {
        float k = Mth.clamp((x - a) / (b - a), 0F, 1F);
        return k * k * (3F - 2F * k);
    }

    private static float hash(int x, int z) {
        return hash(x, z, 0);
    }

    private static float hash(int x, int z, int seed) {
        int h = x * 0x27D4EB2D ^ z * 0x165667B1 ^ seed * 0x9E3779B9;
        h = (h ^ (h >>> 15)) * 0x85EBCA6B;
        h = (h ^ (h >>> 13)) * 0xC2B2AE35;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535F;
    }

    public static void onRenderGrassBladeStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_CUTOUT_BLOCKS) return;
        if (!anchored || count == 0 || LightTint.lightmap == null) return;
        SkyProgram program = SkyProgram.BLADES;
        if (!program.ready()) return;

        Vec3 eye = event.getCamera().getPosition();
        boolean tall = FxConfig.grassBladesStyle == 1;
        int perSlot = PER_CHUNK * (tall ? TALL_BLADES : BLADES) * 6;
        FIRSTS.clear();
        COUNTS.clear();
        for (int slot = 0; slot < PLACED.length; slot++) {
            if (PLACED[slot] == 0) continue;
            double x0 = SLOT_X[slot] << 4, z0 = SLOT_Z[slot] << 4;
            double dx = Math.max(Math.max(x0 - eye.x, eye.x - x0 - 16.0), 0.0);
            double dz = Math.max(Math.max(z0 - eye.z, eye.z - z0 - 16.0), 0.0);
            double dy = Math.max(Math.max(LOW[slot] - eye.y, eye.y - HIGH[slot] - 1.0), 0.0);
            if (dx * dx + dy * dy + dz * dz > (RADIUS + 1.0) * (RADIUS + 1.0)) continue;
            if (!event.getFrustum().isVisible(BOX[slot])) continue;
            FIRSTS.put(slot * perSlot);
            COUNTS.put(PLACED[slot] * perSlot / PER_CHUNK);
        }
        FIRSTS.flip();
        COUNTS.flip();
        if (!FIRSTS.hasRemaining()) return;
        upload();
        float ox = (float) (anchorX - eye.x);
        float oy = (float) (anchorY - eye.y);
        float oz = (float) (anchorZ - eye.z);
        MATRIX.set(event.getPoseStack().last().pose()).translate(ox, oy, oz);
        LocalPlayer player = Minecraft.getInstance().player;
        float partialTick = event.getPartialTick();

        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.disableCull();
        program.begin();
        SkyProgram.texture(2, data);
        SkyProgram.texture(1, LightTint.lightmap.getId());
        SkyProgram.texture(0, SkyProgram.texture(tall ? TALL : SHEET));
        program.transform(0, MATRIX);
        GL20.glUniform3f(program.uniform(1), ox, oy, oz);
        GL20.glUniform4f(program.uniform(2), now(), RenderSystem.getShaderFogStart(), RenderSystem.getShaderFogEnd(), tall ? 1F : 0F);
        float[] fog = RenderSystem.getShaderFogColor();
        GL20.glUniform4f(program.uniform(3), fog[0], fog[1], fog[2], 1F);
        WindSway.update();
        GL20.glUniform4f(program.uniform(4), WindSway.WIND[0], WindSway.WIND[1], WindSway.WIND[2], Math.max(WindSway.WIND[3], 0.6F));
        if (player != null) {
            GL20.glUniform4f(program.uniform(5), (float) (Mth.lerp(partialTick, player.xo, player.getX()) - anchorX),
                    (float) (Mth.lerp(partialTick, player.yo, player.getY()) - anchorY),
                    (float) (Mth.lerp(partialTick, player.zo, player.getZ()) - anchorZ), RADIUS);
        }
        for (int i = 1; i < 4; i++) {
            float[] p = WindSway.PUSH[i];
            GL20.glUniform4f(program.uniform(5 + i), p[0] - ox, p[1] - oy, p[2] - oz, p[3]);
        }
        GL14.glMultiDrawArrays(GL11.GL_TRIANGLES, FIRSTS, COUNTS);
        program.end();
        RenderSystem.enableCull();
    }

    private static void upload() {
        if (data == 0) {
            data = GlStateManager._genTexture();
            GlStateManager._bindTexture(data);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            SkyHeights.unpack();
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL30.GL_RGBA32F, SLOTS, 2, 0, GL11.GL_RGBA, GL11.GL_FLOAT, (FloatBuffer) null);
            markDirty(0, SLOTS);
        }
        int n = dirtyTo - dirtyFrom;
        if (n <= 0) return;
        GlStateManager._bindTexture(data);
        SkyHeights.unpack();
        for (int row = 0; row < 2; row++) {
            UPLOAD.clear();
            UPLOAD.put(ROW[row], dirtyFrom * 4, n * 4).flip();
            GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, dirtyFrom, row, n, 1, GL11.GL_RGBA, GL11.GL_FLOAT, UPLOAD);
        }
        dirtyFrom = Integer.MAX_VALUE;
        dirtyTo = -1;
    }
}
