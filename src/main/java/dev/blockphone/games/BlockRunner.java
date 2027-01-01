package dev.blockphone.games;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Run down three lanes: jump logs, slide under beams, dodge minecarts, grab emeralds. */
public final class BlockRunner extends Game {
    private enum Kind { LOG, BEAM, CART, EMERALD }

    private static final class Thing {
        final Kind kind;
        final int lane;
        float z;

        Thing(Kind kind, int lane, float z) {
            this.kind = kind;
            this.lane = lane;
            this.z = z;
        }
    }

    private final List<Thing> things = new ArrayList<>();
    private int lane = 1;
    private float at = 1, jump, slide, speed, travelled, nextRow, points;

    @Override
    protected void reset() {
        things.clear();
        lane = 1;
        at = 1;
        jump = slide = travelled = points = 0;
        speed = 0.55f;
        nextRow = 0;
    }

    @Override
    protected void play(Key key) {
        switch (key) {
            case LEFT -> lane = Math.max(0, lane - 1);
            case RIGHT -> lane = Math.min(2, lane + 1);
            case UP, OK -> {
                if (jump <= 0) {
                    jump = 0.65f;
                    slide = 0;
                }
            }
            case DOWN -> {
                slide = 0.6f;
                jump = 0;
            }
        }
    }

    @Override
    protected void touch(int x, int y, boolean right) {
        if (y < height / 3) play(Key.UP);
        else if (x < width / 3) play(Key.LEFT);
        else if (x > width * 2 / 3) play(Key.RIGHT);
        else play(Key.DOWN);
    }

    @Override
    public void update(float dt) {
        if (!playing()) return;
        speed = Math.min(1.2f, speed + dt * 0.012f);
        float step = speed * dt;
        travelled += step;
        points += step * 12;
        while (points >= 1) {
            points--;
            point(1);
        }
        at += Math.max(-dt * 9, Math.min(dt * 9, lane - at));
        jump = Math.max(0, jump - dt);
        slide = Math.max(0, slide - dt);

        nextRow -= step;
        if (nextRow <= 0) {
            nextRow = 0.55f;
            row();
        }
        for (Thing thing : things) {
            float before = thing.z;
            thing.z -= step;
            // It reaches you the moment it passes zero.
            if (before > 0 && thing.z <= 0 && thing.lane == Math.round(at)) meet(thing);
        }
        things.removeIf(thing -> thing.z < -0.12f || thing.kind == Kind.EMERALD && thing.z == -99);
    }

    private void meet(Thing thing) {
        switch (thing.kind) {
            case EMERALD -> {
                point(10);
                thing.z = -99;
            }
            case LOG -> over = jump <= 0;
            case BEAM -> over = slide <= 0;
            case CART -> over = true;
        }
    }

    /** One lane is always left without a minecart, so there is a way through. */
    private void row() {
        int open = random.nextInt(3);
        for (int l = 0; l < 3; l++) {
            int roll = random.nextInt(10);
            if (l == open) {
                if (roll < 5) things.add(new Thing(Kind.EMERALD, l, 1.6f));
            } else if (roll < 3) {
                things.add(new Thing(Kind.CART, l, 1.6f));
            } else if (roll < 5) {
                things.add(new Thing(Kind.LOG, l, 1.6f));
            } else if (roll < 7) {
                things.add(new Thing(Kind.BEAM, l, 1.6f));
            }
        }
    }

    // ---- drawing ----

    private int horizon() { return height / 4; }
    private int feet() { return height - 22; }
    private float scale(float z) { return 1 / (1 + 2.6f * Math.max(-0.2f, z)); }
    private int groundY(float s) { return horizon() + (int) ((feet() - horizon()) * s); }
    private int laneX(float l, float s) { return width / 2 + (int) ((l - 1) * width * 0.30f * s); }

    @Override
    public void draw(Canvas c) {
        int top = horizon();
        c.fill(0, 0, width, top, 0xFF7FB8FF);
        c.fill(width - 34, 14, 14, 14, 0xFFFFE45C);
        c.fill(12, top - 22, 26, 8, 0xFFFFFFFF);
        c.fill(20, top - 27, 14, 5, 0xFFFFFFFF);
        // Ground, one line at a time, so the stripes rush towards you.
        for (int y = top; y < height; y++) {
            float s = Math.max(0.02f, (y - top + 0.5f) / (feet() - top));
            float depth = (1 / s - 1) / 2.6f + travelled;
            boolean band = Math.floorMod((int) Math.floor(depth * 5), 2) == 0;
            c.fill(0, y, width, 1, band ? 0xFF5CB350 : 0xFF55A64A);
            int half = (int) (width * 0.46f * s);
            c.fill(width / 2 - half, y, half * 2, 1, band ? 0xFF8A7B6A : 0xFF7E7061);
            int edge = (int) (width * 0.15f * s);
            if (band) {
                c.fill(width / 2 - edge, y, 1, 1, 0xFFE8E0C8);
                c.fill(width / 2 + edge, y, 1, 1, 0xFFE8E0C8);
            }
        }
        List<Thing> order = new ArrayList<>(things);
        order.sort(Comparator.comparingDouble((Thing t) -> -t.z));
        for (Thing thing : order) if (thing.z > 0) thing(c, thing);
        runner(c);
        for (Thing thing : order) if (thing.z <= 0 && thing.z > -0.12f) thing(c, thing);
        c.fill(0, 0, width, 12, 0x90000000);
        c.text("Score " + score + "   Best " + best, width / 2, 2, 0xFFFFFFFF, 0.9f);
        card(c, "Block Runner", "Arrows or WASD to move");
    }

    private void thing(Canvas c, Thing thing) {
        float s = scale(thing.z);
        int x = laneX(thing.lane, s), y = groundY(s);
        int w = Math.max(3, (int) (width * 0.25f * s)), u = Math.max(1, w / 8);
        switch (thing.kind) {
            case EMERALD -> {
                int e = Math.max(1, w / 6);
                c.fill(x - e, y - 5 * e, e * 2, e, 0xFFB6FFD0);
                c.fill(x - 2 * e, y - 4 * e, e * 4, e * 2, 0xFF2ECC71);
                c.fill(x - e, y - 2 * e, e * 2, e, 0xFF1E8A4C);
            }
            case LOG -> {
                int h = w * 3 / 8;
                c.fill(x - w / 2, y - h, w, h, 0xFF8A5A32);
                c.fill(x - w / 2, y - h, w, u, 0xFFB98552);
                c.fill(x - w / 2, y - h, u * 2, h, 0xFFD2A56C);
                c.fill(x - w / 2, y - u, w, u, 0xFF5F3D22);
            }
            case BEAM -> {
                int h = w * 9 / 8;
                c.fill(x - w / 2, y - h, u, h, 0xFF5F3D22);
                c.fill(x + w / 2 - u, y - h, u, h, 0xFF5F3D22);
                c.fill(x - w / 2, y - h, w, w * 3 / 8, 0xFFD8362F);
                for (int i = 0; i < 4; i += 2) c.fill(x - w / 2 + i * w / 4, y - h, w / 4, w * 3 / 8, 0xFFF2F4F7);
            }
            case CART -> {
                int h = w * 7 / 8;
                c.fill(x - w / 2, y - h, w, h - u, 0xFF7A8290);
                c.fill(x - w / 2, y - h, w, u * 2, 0xFFC9CED6);
                c.fill(x - w / 2 + u, y - h + u * 3, w - u * 2, h / 3, 0xFF3D434E);
                c.fill(x - w / 2 + u, y - u * 2, u * 2, u * 2, 0xFF17202B);
                c.fill(x + w / 2 - u * 3, y - u * 2, u * 2, u * 2, 0xFF17202B);
            }
        }
    }

    /** Your runner, seen from behind. */
    private void runner(Canvas c) {
        int x = laneX(at, 1), y = feet();
        int up = jump > 0 ? (int) (34 * Math.sin(Math.PI * (1 - jump / 0.65f))) : 0;
        c.fill(x - 8, y - 2, 16, 3, 0x60000000);
        y -= up;
        int step = jump > 0 ? 0 : ((int) (travelled * 14) & 1) * 3;
        if (slide > 0) {
            c.fill(x - 10, y - 10, 20, 8, 0xFFE08A3C);
            c.fill(x - 5, y - 18, 10, 9, 0xFF6B4226);
            c.fill(x - 10, y - 2, 6, 3, 0xFF2D3A66);
            c.fill(x + 4, y - 2, 6, 3, 0xFF2D3A66);
            return;
        }
        c.fill(x - 6, y - 11 + step, 5, 11 - step, 0xFF2D3A66);
        c.fill(x + 1, y - 11 + 3 - step, 5, 8 + step, 0xFF2D3A66);
        c.fill(x - 11, y - 24, 4, 11, 0xFFC68E63);
        c.fill(x + 7, y - 24, 4, 11, 0xFFC68E63);
        c.fill(x - 7, y - 25, 14, 14, 0xFFE08A3C);
        c.fill(x - 4, y - 23, 8, 9, 0xFF27468F);
        c.fill(x - 6, y - 36, 12, 11, 0xFF6B4226);
        c.fill(x - 6, y - 38, 12, 3, 0xFFD8362F);
    }
}
