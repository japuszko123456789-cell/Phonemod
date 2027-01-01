package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.BlockHitResult;

/** A light only you can see, placed where you are looking. No blocks are changed. */
public final class Flashlight {
    private static final int REACH = 8;
    private static boolean on;
    private static volatile BlockPos spot;
    private static int wait;

    private Flashlight() {}

    public static boolean on() { return on; }

    public static void toggle() {
        on = !on;
        Phone.click(on ? 1.7f : 1.1f);
    }

    static void off() {
        on = false;
        spot = null;
    }

    /** Extra block light at this position. Called from the chunk building threads. */
    public static int at(BlockPos pos) {
        BlockPos target = spot;
        if (target == null) return 0;
        double squared = target.distSqr(pos);
        if (squared > REACH * REACH) return 0;
        return Math.max(0, (int) Math.round(15 - Math.sqrt(squared) * 1.8));
    }

    static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null) {
            spot = null;
            return;
        }
        if (++wait < 3) return;
        wait = 0;
        BlockPos next = null;
        if (on && mc.player.pick(24, 1, false) instanceof BlockHitResult hit) {
            next = hit.getBlockPos().relative(hit.getDirection()).immutable();
        }
        BlockPos old = spot;
        if (next == null ? old == null : next.equals(old)) return;
        spot = next;
        redraw(mc, old);
        redraw(mc, next);
    }

    private static void redraw(Minecraft mc, BlockPos pos) {
        if (pos == null) return;
        mc.levelRenderer.setBlocksDirty(pos.getX() - REACH, pos.getY() - REACH, pos.getZ() - REACH,
                pos.getX() + REACH, pos.getY() + REACH, pos.getZ() + REACH);
    }
}
