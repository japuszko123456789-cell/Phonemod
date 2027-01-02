package dev.blockphone;

import java.util.HashMap;
import java.util.Map;

/** Apps being downloaded from the store. It takes about five seconds, like a small app on a real phone. */
public final class Installs {
    private static final int TICKS = 100;
    private static final Map<String, Integer> RUNNING = new HashMap<>();
    private static final Map<String, String> NAMES = new HashMap<>();

    private Installs() {}

    public static void start(String id, String name) {
        RUNNING.putIfAbsent(id, 0);
        NAMES.put(id, name);
    }

    public static boolean running(String id) { return RUNNING.containsKey(id); }

    /** Downloads fill the first 90 percent, then the phone installs. */
    public static int percent(String id) {
        return Math.min(99, RUNNING.getOrDefault(id, 0) * 100 / TICKS);
    }

    static void tick(net.minecraft.client.Minecraft mc) {
        for (String id : RUNNING.keySet().toArray(String[]::new)) {
            int now = RUNNING.get(id) + 1;
            if (now < TICKS) {
                RUNNING.put(id, now);
                continue;
            }
            RUNNING.remove(id);
            Settings.setInstalled(id, true);
            Phone.message(mc, NAMES.get(id) + " installed");
            Phone.click(1.8f);
        }
    }
}
