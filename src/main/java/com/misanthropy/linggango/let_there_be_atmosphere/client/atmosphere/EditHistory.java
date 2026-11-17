package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import com.misanthropy.linggango.let_there_be_atmosphere.config.AtmosphereConfigManager.AtmosphereSettings;
import net.minecraft.resources.ResourceLocation;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Objects;

final class EditHistory {
    record Snapshot(Map<String, Object> world, ResourceLocation biome, AtmosphereSettings settings) {}

    record Step(Snapshot before, String label, long at) {}

    private static final int LIMIT = 200;
    private static final long MERGE_MS = 1500L;
    private static final List<Field> BIOME_FIELDS = new ArrayList<>();

    static {
        for (Field field : AtmosphereSettings.class.getFields()) {
            if (!Modifier.isStatic(field.getModifiers())) BIOME_FIELDS.add(field);
        }
    }

    static final Deque<Step> UNDO = new ArrayDeque<>();
    static final Deque<Step> REDO = new ArrayDeque<>();

    private EditHistory() {}

    static void record(Snapshot before, String label, long now) {
        Step top = UNDO.peekFirst();
        if (top != null && top.label().equals(label) && now - top.at() < MERGE_MS
                && top.before().biome().equals(before.biome())) {
            UNDO.removeFirst();
            UNDO.addFirst(new Step(top.before(), label, now));
        } else {
            UNDO.addFirst(new Step(before, label, now));
            while (UNDO.size() > LIMIT) UNDO.removeLast();
        }
        REDO.clear();
    }

    static boolean same(Snapshot a, Snapshot b) {
        return a.world().equals(b.world()) && a.biome().equals(b.biome()) && sameSettings(a.settings(), b.settings());
    }

    static boolean sameSettings(AtmosphereSettings a, AtmosphereSettings b) {
        if (a == null || b == null) return a == b;
        try {
            for (Field field : BIOME_FIELDS) {
                if (!Objects.equals(field.get(a), field.get(b))) return false;
            }
        } catch (IllegalAccessException e) {
            return false;
        }
        return true;
    }

    static int changedBiomeFields(AtmosphereSettings settings, AtmosphereSettings defaults) {
        int changed = 0;
        try {
            for (Field field : BIOME_FIELDS) {
                if (!Objects.equals(field.get(settings), field.get(defaults))) changed++;
            }
        } catch (IllegalAccessException ignored) {}
        return changed;
    }

    static List<String> biomeChanges(AtmosphereSettings before, AtmosphereSettings after) {
        List<String> out = new ArrayList<>();
        if (before == null || after == null) {
            if (before != after) out.add(before == null ? "default \u2192 tuned" : "tuned \u2192 default");
            return out;
        }
        try {
            for (Field field : BIOME_FIELDS) {
                Object a = field.get(before), b = field.get(after);
                if (!Objects.equals(a, b)) out.add(show(field.getName(), a) + " \u2192 " + show(field.getName(), b));
            }
        } catch (IllegalAccessException ignored) {}
        return out;
    }

    private static String show(String name, Object value) {
        if (value instanceof Integer i && name.endsWith("Hex")) return i < 0 ? "auto" : ColorMath.hex(i);
        if (value instanceof Float f) return String.format(java.util.Locale.ROOT, "%.2f", f);
        if (value instanceof Boolean on) return on ? "on" : "off";
        return String.valueOf(value);
    }

    static String ago(long at, long now) {
        long seconds = Math.max(0L, (now - at) / 1000L);
        if (seconds < 5L) return "just now";
        if (seconds < 60L) return seconds + "s ago";
        if (seconds < 3600L) return seconds / 60L + "m ago";
        return seconds / 3600L + "h ago";
    }
}
