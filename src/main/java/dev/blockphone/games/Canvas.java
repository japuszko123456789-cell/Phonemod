package dev.blockphone.games;

/** The little the games need to draw themselves. Coordinates start at the app's top left corner. */
public interface Canvas {
    void fill(int x, int y, int w, int h, int color);

    /**
     * Part of a Minecraft texture such as "block/dirt", so resource packs show. The part is given on a 16 by 16 grid.
     */
    void texture(String name, int x, int y, int w, int h, int u, int v, int uw, int vh, int tint);

    default void texture(String name, int x, int y, int w, int h) {
        texture(name, x, y, w, h, 0, 0, 16, 16, 0xFFFFFFFF);
    }

    /** Covers an area with square tiles, cutting the last ones short. */
    default void tiles(String name, int x, int y, int w, int h, int size, int tint) {
        for (int dx = 0; dx < w; dx += size) {
            for (int dy = 0; dy < h; dy += size) {
                int tw = Math.min(size, w - dx), th = Math.min(size, h - dy);
                texture(name, x + dx, y + dy, tw, th, 0, 0, Math.max(1, 16 * tw / size), Math.max(1, 16 * th / size), tint);
            }
        }
    }

    /** Text centred on x. */
    void text(String text, int x, int y, int color, float scale);
}
