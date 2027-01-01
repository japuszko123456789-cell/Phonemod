package dev.blockphone.games;

import java.util.ArrayDeque;
import java.util.Deque;

/** Eat apples, get longer, do not bite yourself or the wall. */
public final class Snake extends Game {
    private static final int CELL = 10, TOP = 14;
    private final Deque<int[]> body = new ArrayDeque<>();
    private int dx, dy, nx, ny, appleX, appleY;
    private float clock;

    private int cols() { return width / CELL; }
    private int rows() { return (height - TOP) / CELL; }
    private int left() { return (width - cols() * CELL) / 2; }

    @Override
    protected void resized() {
        started = over = false;
        body.clear();
    }

    @Override
    protected void reset() {
        body.clear();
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
        int ox = x - (left() + head[0] * CELL + CELL / 2), oy = y - (TOP + head[1] * CELL + CELL / 2);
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
        for (int x = 0; x < cols(); x++) {
            for (int y = 0; y < rows(); y++) {
                c.fill(left() + x * CELL, TOP + y * CELL, CELL, CELL, (x + y) % 2 == 0 ? 0xFF5CB350 : 0xFF55A64A);
            }
        }
        if (!body.isEmpty()) {
            int ax = left() + appleX * CELL, ay = TOP + appleY * CELL;
            c.fill(ax + 1, ay + 2, 8, 7, 0xFFD8362F);
            c.fill(ax + 4, ay, 2, 3, 0xFF5F3D22);
            c.fill(ax + 2, ay + 3, 2, 2, 0xFFFF9A90);
            boolean head = true;
            for (int[] part : body) {
                int x = left() + part[0] * CELL, y = TOP + part[1] * CELL;
                c.fill(x, y, CELL, CELL, 0xFF27468F);
                c.fill(x + 1, y + 1, CELL - 2, CELL - 2, head ? 0xFF7FB8FF : 0xFF3F76E4);
                if (head) {
                    c.fill(x + 2, y + 3, 2, 2, 0xFF101014);
                    c.fill(x + 6, y + 3, 2, 2, 0xFF101014);
                }
                head = false;
            }
        }
        card(c, "Snake", "Arrows or WASD to turn");
    }
}
