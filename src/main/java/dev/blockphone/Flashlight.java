package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;

/** A beam only you can see: light in a soft cone from your eyes. No blocks are changed. */
public final class Flashlight {
    private static final int REACH = 16;
    private static final double INNER = Math.cos(Math.toRadians(13)), OUTER = Math.cos(Math.toRadians(30));

    private record Beam(Vec3 from, Vec3 way) {}

    private static boolean on;
    private static volatile Beam beam;
    private static int wait;

    private Flashlight() {}

    public static boolean on() { return on; }

    public static void toggle() {
        on = !on;
        Phone.click(on ? 1.7f : 1.1f);
    }

    static void off() {
        on = false;
        beam = null;
    }

    /** Extra block light at this position. Called from the chunk building threads. */
    public static int at(BlockPos pos) {
        Beam now = beam;
        if (now == null) return 0;
        double x = pos.getX() + 0.5 - now.from.x, y = pos.getY() + 0.5 - now.from.y, z = pos.getZ() + 0.5 - now.from.z;
        double squared = x * x + y * y + z * z;
        if (squared > REACH * REACH) return 0;
        // A little spill around your feet, as real torches have.
        int spill = squared < 9 ? 7 : 0;
        double far = Math.sqrt(squared);
        double middle = (x * now.way.x + y * now.way.y + z * now.way.z) / Math.max(0.001, far);
        if (middle <= OUTER) return spill;
        double edge = Math.min(1, (middle - OUTER) / (INNER - OUTER));
        edge = edge * edge * (3 - 2 * edge);
        double fade = 1 - Math.pow(far / REACH, 2.5);
        return Math.max(spill, (int) Math.round(15 * edge * fade));
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            beam = null;
            return;
        }
        // Rebuilding the lit chunks costs frames, so the beam follows a few times a second.
        if (++wait < 3) return;
        wait = 0;
        Beam next = on ? new Beam(mc.player.getEyePosition(), mc.player.getViewVector(1)) : null;
        Beam old = beam;
        if (next == null && old == null) return;
        if (next != null && old != null && next.from.distanceToSqr(old.from) < 0.16 && next.way.dot(old.way) > 0.998) return;
        beam = next;
        redraw(mc, old);
        redraw(mc, next);
    }

    /** Marks the box around a cone to be drawn again. */
    private static void redraw(Minecraft mc, Beam b) {
        if (b == null) return;
        Vec3 end = b.from.add(b.way.scale(REACH));
        double r = REACH * 0.55;
        mc.levelRenderer.setBlocksDirty(
                (int) Math.floor(Math.min(b.from.x - 3, end.x - r)), (int) Math.floor(Math.min(b.from.y - 3, end.y - r)),
                (int) Math.floor(Math.min(b.from.z - 3, end.z - r)), (int) Math.ceil(Math.max(b.from.x + 3, end.x + r)),
                (int) Math.ceil(Math.max(b.from.y + 3, end.y + r)), (int) Math.ceil(Math.max(b.from.z + 3, end.z + r)));
    }
}
