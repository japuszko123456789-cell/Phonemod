package dev.blockphone.games;

import java.util.ArrayList;
import java.util.List;

/** Flap through the gaps between the stone pillars. */
public final class BlockBird extends Game {
    private static final int GAP = 62, WIDE = 24;

    private static final class Pillar {
        float x;
        final int gap;
        boolean passed;

        Pillar(float x, int gap) {
            this.x = x;
            this.gap = gap;
        }
    }

    private final List<Pillar> pillars = new ArrayList<>();
    private float y, fall, next;

    @Override
    protected void reset() {
        pillars.clear();
        y = height / 2f;
        fall = -110;
        next = 0;
    }

    @Override
    protected void play(Key key) {
        if (key == Key.OK || key == Key.UP) fall = -125;
    }

    @Override
    protected void touch(int x, int y, boolean right) {
        play(Key.OK);
    }

    @Override
    public void update(float dt) {
        if (!playing()) return;
        fall += 380 * dt;
        y = Math.max(0, y + fall * dt);
        next -= 58 * dt;
        if (next <= 0) {
            next = 88;
            pillars.add(new Pillar(width, 20 + random.nextInt(Math.max(1, height - GAP - 50))));
        }
        int x = width / 4;
        for (Pillar p : pillars) {
            p.x -= 58 * dt;
            if (p.x < x + 6 && p.x + WIDE > x - 6 && (y - 5 < p.gap || y + 5 > p.gap + GAP)) over = true;
            if (!p.passed && p.x + WIDE < x - 6) {
                p.passed = true;
                point(1);
            }
        }
        pillars.removeIf(p -> p.x + WIDE < 0);
        if (y > height - 18) over = true;
    }

    private void stone(Canvas c, int x, int top, int h, boolean capBelow) {
        int from = Math.max(0, x), to = Math.min(width, x + WIDE);
        if (to <= from || h <= 0) return;
        c.fill(from, top, to - from, h, 0xFF7A8290);
        for (int i = 0; i * 8 < h - 3; i++) {
            int bx = x + 4 + i % 2 * 10;
            if (bx >= 0 && bx + 6 <= width) c.fill(bx, top + i * 8 + 3, 6, 3, 0xFF5F6673);
        }
        c.fill(from, capBelow ? top + h - 5 : top, to - from, 5, 0xFFC9CED6);
    }

    @Override
    public void draw(Canvas c) {
        c.fill(0, 0, width, height, 0xFF7FB8FF);
        c.fill(width / 2, height / 5, 30, 8, 0xFFFFFFFF);
        c.fill(width / 2 + 7, height / 5 - 5, 16, 5, 0xFFFFFFFF);
        for (Pillar p : pillars) {
            stone(c, (int) p.x, 0, p.gap, true);
            stone(c, (int) p.x, p.gap + GAP, height - 12 - p.gap - GAP, false);
        }
        c.fill(0, height - 12, width, 12, 0xFF8A5A32);
        c.fill(0, height - 12, width, 4, 0xFF5CB350);
        int x = width / 4, at = started ? (int) y : height / 4;
        c.fill(x - 6, at - 5, 12, 10, 0xFFD8362F);
        c.fill(x - 7, at + (fall < 0 ? 0 : -3), 7, 4, 0xFF9E1F1A);
        c.fill(x + 2, at - 4, 3, 3, 0xFFFFFFFF);
        c.fill(x + 3, at - 3, 2, 2, 0xFF101014);
        c.fill(x + 6, at - 1, 4, 3, 0xFFFFD54A);
        c.text(String.valueOf(score), width / 2, 8, 0xFFFFFFFF, 2);
        card(c, "Block Bird", "Click or Space to flap");
    }
}
