package dev.blockphone.games;

import java.util.ArrayList;
import java.util.List;

/** Slide the blocks. Two of the same ore melt into the next one up. */
public final class OreMerge extends Game {
    private static final String[] NAMES = {"Dirt", "Stone", "Coal", "Copper", "Iron", "Redstone", "Lapis", "Gold", "Emerald", "Diamond", "Netherite"};
    private static final String[] BLOCKS = {"dirt", "stone", "coal_block", "copper_block", "iron_block", "redstone_block",
            "lapis_block", "gold_block", "emerald_block", "diamond_block", "netherite_block"};
    /** 0 is empty, otherwise the ore's place in the list plus one. */
    private final int[] grid = new int[16];

    @Override
    protected void reset() {
        for (int i = 0; i < 16; i++) grid[i] = 0;
        add();
        add();
    }

    private void add() {
        List<Integer> free = new ArrayList<>();
        for (int i = 0; i < 16; i++) if (grid[i] == 0) free.add(i);
        if (!free.isEmpty()) grid[free.get(random.nextInt(free.size()))] = random.nextInt(10) == 0 ? 2 : 1;
    }

    /** The grid index of the nth square of a line, counted from the side being slid towards. */
    private static int index(Key way, int line, int n) {
        return switch (way) {
            case LEFT -> line * 4 + n;
            case RIGHT -> line * 4 + 3 - n;
            case UP -> n * 4 + line;
            default -> (3 - n) * 4 + line;
        };
    }

    @Override
    protected void play(Key key) {
        if (key == Key.OK) return;
        boolean moved = false;
        for (int line = 0; line < 4; line++) {
            int[] out = new int[4];
            int size = 0;
            boolean fresh = false;
            for (int n = 0; n < 4; n++) {
                int value = grid[index(key, line, n)];
                if (value == 0) continue;
                if (size > 0 && !fresh && out[size - 1] == value && value < NAMES.length) {
                    out[size - 1]++;
                    point(1 << value);
                    fresh = true;
                } else {
                    out[size++] = value;
                    fresh = false;
                }
            }
            for (int n = 0; n < 4; n++) {
                int i = index(key, line, n);
                if (grid[i] != out[n]) moved = true;
                grid[i] = out[n];
            }
        }
        if (moved) add();
        over = stuck();
    }

    private boolean stuck() {
        for (int i = 0; i < 16; i++) {
            if (grid[i] == 0) return false;
            if (i % 4 < 3 && grid[i] == grid[i + 1]) return false;
            if (i < 12 && grid[i] == grid[i + 4]) return false;
        }
        return true;
    }

    @Override
    protected void touch(int x, int y, boolean right) {
        int ox = x - width / 2, oy = y - height / 2;
        if (Math.abs(ox) > Math.abs(oy)) play(ox < 0 ? Key.LEFT : Key.RIGHT);
        else play(oy < 0 ? Key.UP : Key.DOWN);
    }

    @Override
    public void draw(Canvas c) {
        c.fill(0, 0, width, height, 0xFF1F1C22);
        c.text("Score " + score, width / 2, 5, 0xFFFFFFFF, 1.1f);
        c.text("Best " + best, width / 2, 19, 0xFFA0A0AA, 0.8f);
        int size = Math.min((width - 4) / 4, (height - 50) / 4);
        int left = (width - size * 4) / 2, top = Math.max(30, (height - size * 4) / 2);
        for (int i = 0; i < 16; i++) {
            int x = left + i % 4 * size, y = top + i / 4 * size;
            if (grid[i] == 0) {
                c.fill(x + 1, y + 1, size - 2, size - 2, 0xFF34323A);
                continue;
            }
            c.texture("block/" + BLOCKS[grid[i] - 1], x + 1, y + 1, size - 2, size - 2);
            c.fill(x + 1, y + size / 2 - 5, size - 2, 10, 0x90000000);
            c.text(NAMES[grid[i] - 1], x + size / 2, y + size / 2 - 3, 0xFFFFFFFF, 0.6f);
        }
        if (playing()) c.text("Arrows, WASD or click a side", width / 2, top + size * 4 + 5, 0xFFA0A0AA, 0.7f);
        card(c, "Ore Merge", "Join matching ores");
    }
}
