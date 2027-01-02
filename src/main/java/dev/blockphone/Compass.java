package dev.blockphone;

/** Which way you are facing. */
public final class Compass {
    public static final String[] SHORT = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};
    public static final String[] LONG = {"North", "North-East", "East", "South-East", "South", "South-West", "West", "North-West"};
    private static boolean onScreen;

    private Compass() {}

    public static boolean onScreen() { return onScreen; }
    public static void toggle() { onScreen = !onScreen; }

    /** Degrees clockwise from north. Minecraft counts from south. */
    public static float heading(float yaw) {
        return ((yaw + 180) % 360 + 360) % 360;
    }

    public static int sector(float heading) {
        return Math.round(heading / 45) % 8;
    }
}
