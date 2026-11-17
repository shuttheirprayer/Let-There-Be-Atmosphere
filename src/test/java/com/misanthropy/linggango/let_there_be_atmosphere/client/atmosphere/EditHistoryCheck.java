package com.misanthropy.linggango.let_there_be_atmosphere.client.atmosphere;

import com.misanthropy.linggango.let_there_be_atmosphere.config.AtmosphereConfigManager.AtmosphereSettings;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;

public final class EditHistoryCheck {
    public static void main(String[] args) {
        ResourceLocation plains = new ResourceLocation("minecraft", "plains");
        AtmosphereSettings tuned = new AtmosphereSettings();
        tuned.fogDensity = 2.5f;

        EditHistory.Snapshot a = new EditHistory.Snapshot(Map.of("x", 1.0D), plains, null);
        EditHistory.Snapshot b = new EditHistory.Snapshot(Map.of("x", 2.0D), plains, null);
        EditHistory.Snapshot c = new EditHistory.Snapshot(Map.of("x", 1.0D), plains, tuned.copy());
        EditHistory.Snapshot c2 = new EditHistory.Snapshot(Map.of("x", 1.0D), plains, tuned.copy());

        require(EditHistory.same(a, new EditHistory.Snapshot(Map.of("x", 1.0D), plains, null)), "equal snapshots match");
        require(!EditHistory.same(a, b), "a world change is seen");
        require(!EditHistory.same(a, c), "tuning a biome is seen");
        require(EditHistory.same(c, c2), "biome copies compare by value");
        require(EditHistory.changedBiomeFields(tuned, new AtmosphereSettings()) == 1, "one biome field changed");

        EditHistory.record(a, "Fog > Thickness", 1000L);
        EditHistory.record(b, "Fog > Thickness", 1800L);
        require(EditHistory.UNDO.size() == 1, "a drag on one slider is one step");
        require(EditHistory.same(EditHistory.UNDO.peekFirst().before(), a), "merged step keeps the oldest state");

        EditHistory.record(b, "Fog > Thickness", 5000L);
        require(EditHistory.UNDO.size() == 2, "the same slider later is a new step");

        EditHistory.REDO.addFirst(new EditHistory.Step(c, "Sky", 0L));
        EditHistory.record(c, "Sky > Colour", 6000L);
        require(EditHistory.REDO.isEmpty(), "a fresh change clears redo");

        for (int i = 0; i < 500; i++) EditHistory.record(a, "step " + i, 10000L + i * 2000L);
        require(EditHistory.UNDO.size() == 200, "history is capped");
        require(EditHistory.UNDO.peekFirst().label().equals("step 499"), "newest change is on top");

        require(EditHistory.ago(0L, 3000L).equals("just now"), "fresh change reads just now");
        require(EditHistory.ago(0L, 125000L).equals("2m ago"), "minutes read as minutes");
        System.out.println("EditHistoryCheck passed");
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
