package dev.blockphone;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Who is holding a phone. Others only ever send this much, so they cost almost nothing to show. */
public final class Others {
    public record Look(boolean holding, boolean headphones, boolean locked) {}

    private static final Map<UUID, Look> SEEN = new ConcurrentHashMap<>();

    private Others() {}

    public static void put(UUID id, Look look) { SEEN.put(id, look); }
    public static void forget(UUID id) { SEEN.remove(id); }
    public static void clear() { SEEN.clear(); }

    public static Look mine() {
        return new Look(Phone.out(), Phone.headphones(), Phone.stage() == Phone.Stage.LOCKED);
    }

    /** How the player with this entity number looks, or null for no phone. */
    public static Look look(int entityId) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        if (entityId == mc.player.getId()) return mine();
        Entity entity = mc.level.getEntity(entityId);
        return entity == null ? null : SEEN.get(entity.getUUID());
    }
}
