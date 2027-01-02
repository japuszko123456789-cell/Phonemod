package dev.blockphone.games;

import java.util.ArrayDeque;
import java.util.Deque;

/** Eat apples, get longer, do not bite yourself or the wall. */
public final class Snake extends Game {
    private static final int TOP = 14;
    private final Deque<int[]> body = new ArrayDeque<>();
    private int dx, dy, nx, ny, appleX, appleY;
    private float clock;
    /** The board keeps its size for a whole game, even if the phone is turned. */
    private int columns = 15, lines = 20;

    private int cols() { return columns; }
    private int rows() { return lines; }
    private int cell() { return Math.max(4, Math.min(width / columns, (height - TOP) / lines)); }
    private int left() { return (width - columns * cell()) / 2; }

    @Override
    protected void reset() {
        body.clear();
        columns = Math.max(8, width / 10);
        lines = Math.max(8, (height - TOP) / 10);
        int x = cols() / 2, y = rows() / 2;
        for (int i = 0; i < 3; i++) body.addLast(new int[]{x - i, y});
        dx = nx = 1;
        dy = ny = 0;
        clock = 0;
        apple();
    }

    private boolean bites(int x, int y) {
        return body.stream().anyMatch(part -> part[0] == x && part[1] == y);
    }

    private void apple() {
        do {
            appleX = random.nextInt(cols());
            appleY = random.nextInt(rows());
        } while (bites(appleX, appleY));
    }

    private void turn(int x, int y) {
        // No turning straight back into your own neck.
        if (x == -dx && y == -dy) return;
        nx = x;
        ny = y;
    }

    @Override
    protected void play(Key key) {
        switch (key) {
            case LEFT -> turn(-1, 0);
            case RIGHT -> turn(1, 0);
            case UP -> turn(0, -1);
            case DOWN -> turn(0, 1);
            case OK -> {}
        }
    }

    @Override
    protected void touch(int x, int y, boolean right) {
        int[] head = body.peekFirst();
        int size = cell();
        int ox = x - (left() + head[0] * size + size / 2), oy = y - (TOP + head[1] * size + size / 2);
        if (dx != 0) turn(0, oy < 0 ? -1 : 1);
        else turn(ox < 0 ? -1 : 1, 0);
    }

    @Override
    public void update(float dt) {
        if (!playing()) return;
        clock += dt;
        float pace = Math.max(0.09f, 0.18f - score * 0.003f);
        if (clock < pace) return;
        clock = 0;
        dx = nx;
        dy = ny;
        int x = body.peekFirst()[0] + dx, y = body.peekFirst()[1] + dy;
        boolean eats = x == appleX && y == appleY;
        if (!eats) body.removeLast();
        if (x < 0 || y < 0 || x >= cols() || y >= rows() || bites(x, y)) {
            over = true;
            return;
        }
        body.addFirst(new int[]{x, y});
        if (eats) {
            point(1);
            apple();
        }
    }

    @Override
    public void draw(Canvas c) {
        c.fill(0, 0, width, height, 0xFF14161C);
        c.text("Apples " + score + "   Best " + best, width / 2, 3, 0xFFFFFFFF, 0.9f);
        int size = cell();
        for (int x = 0; x < cols(); x++) {
            for (int y = 0; y < rows(); y++) {
                c.texture("block/grass_block_top", left() + x * size, TOP + y * size, size, size,
                        0, 0, 16, 16, (x + y) % 2 == 0 ? 0xFF7CBD6B : 0xFF6EAA5E);
            }
        }
        if (!body.isEmpty()) {
            c.texture("item/apple", left() + appleX * size, TOP + appleY * size, size, size);
            boolean head = true;
            for (int[] part : body) {
                c.texture(head ? "block/carved_pumpkin" : "block/blue_wool",
                        left() + part[0] * size, TOP + part[1] * size, size, size);
                head = false;
            }
        }
        card(c, "Snake", "Arrows or WASD to turn");
    }
}
