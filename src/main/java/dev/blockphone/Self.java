package dev.blockphone;

import net.minecraft.client.Minecraft;

/** How your own player looks in third person and selfies. Nothing is sent to anyone. */
public final class Self {
    public record Look(boolean holding, boolean headphones, boolean locked) {}

    private Self() {}

    /** Null for every player but you. */
    public static Look look(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || entityId != mc.player.getId()) return null;
        return new Look(Phone.out() && Phone.stage() != Phone.Stage.CAMERA, Phone.headphones(), Phone.stage() == Phone.Stage.LOCKED);
    }
}
