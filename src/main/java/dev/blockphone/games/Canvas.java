package dev.blockphone.games;

/** The little the games need to draw themselves. Coordinates start at the app's top left corner. */
public interface Canvas {
    void fill(int x, int y, int w, int h, int color);

    /** Text centred on x. */
    void text(String text, int x, int y, int color, float scale);
}
