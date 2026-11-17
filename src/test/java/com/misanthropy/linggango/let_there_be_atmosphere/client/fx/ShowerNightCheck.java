package com.misanthropy.linggango.let_there_be_atmosphere.client.fx;

public final class ShowerNightCheck {
    public static void main(String[] args) {
        int hits = 0;
        for (long night = 0; night < 20000; night++) {
            long dusk = night * 24000L + 12500L;
            boolean shower = Comets.showerNight(dusk, 0.12);
            if (shower) hits++;
            require(shower == Comets.showerNight(dusk + 11000L, 0.12), "a whole night shares one roll");
        }
        double share = hits / 20000.0;
        require(share > 0.10 && share < 0.14, "about 12% of nights, got " + share);
        require(!Comets.showerNight(12500L, 0.0), "chance 0 never showers");
        require(Comets.showerNight(12500L, 1.0), "chance 1 always showers");
        System.out.println("ShowerNightCheck passed, share " + share);
    }

    private static void require(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}
