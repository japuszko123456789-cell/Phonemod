package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/** Alarms on the Minecraft clock. They ring even while the phone is in your pocket. */
public final class Alarms {
    /** Minutes after midnight, and whether it is switched on. */
    public record Alarm(int minutes, boolean on) {
        public String time() {
            return String.format("%02d:%02d", minutes / 60, minutes % 60);
        }

        /** The same moment as a Minecraft day time, where 0 is six in the morning. */
        long tick() {
            return Math.floorMod(minutes * 1000L / 60 - 6000, 24000L);
        }
    }

    public static final int MOST = 4;
    private static String ringing;
    private static int rung;
    private static long before = -1;

    private Alarms() {}

    public static List<Alarm> list() {
        List<Alarm> alarms = new ArrayList<>();
        for (String entry : Settings.get("alarms", "").split(",")) {
            String[] parts = entry.split(":");
            if (parts.length != 2) continue;
            try {
                alarms.add(new Alarm(Math.floorMod(Integer.parseInt(parts[0]), 1440), parts[1].equals("1")));
            } catch (NumberFormatException ignored) {
                // A damaged entry is dropped.
            }
        }
        return alarms;
    }

    public static void save(List<Alarm> alarms) {
        StringBuilder text = new StringBuilder();
        for (Alarm alarm : alarms) text.append(alarm.minutes()).append(':').append(alarm.on() ? 1 : 0).append(',');
        Settings.put("alarms", text.toString());
    }

    /** The time of the alarm going off, or null. */
    public static String ringing() { return ringing; }

    public static void stop() { ringing = null; }

    static void tick(Minecraft mc) {
        if (mc.level == null) {
            before = -1;
            ringing = null;
            return;
        }
        long now = Math.floorMod(mc.level.getDayTime(), 24000L);
        long passed = before < 0 ? 0 : Math.floorMod(now - before, 24000L);
        // Sleeping jumps the clock forward; a big jump backwards is not time passing.
        if (passed > 0 && passed < 14000) {
            for (Alarm alarm : list()) {
                long until = Math.floorMod(alarm.tick() - before, 24000L);
                if (alarm.on() && until > 0 && until <= passed) {
                    ringing = alarm.time();
                    rung = 0;
                }
            }
        }
        // The server nudges the clock back now and then; do not ring twice for that.
        if (before < 0 || passed < 23800) before = now;
        if (ringing == null) return;
        if (rung % 10 == 0) {
            mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, rung % 20 == 0 ? 1.2f : 1.6f));
        }
        if (++rung > 600) ringing = null;
    }
}
