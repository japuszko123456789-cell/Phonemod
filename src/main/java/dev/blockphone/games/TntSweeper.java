package dev.blockphone.games;

/** Uncover every square without TNT. Right click plants a flag. */
public final class TntSweeper extends Game {
    private static final int SIZE = 8, TNT = 10, TOP = 30;
    private static final int[] COLORS = {0, 0xFF3F76E4, 0xFF3A7D34, 0xFFD8362F, 0xFF6A1FA0, 0xFF8A5A32, 0xFF008080, 0xFF101014, 0xFF555555};
    private final boolean[] tnt = new boolean[SIZE * SIZE], open = new boolean[SIZE * SIZE], flag = new boolean[SIZE * SIZE];
    private boolean placed, won;
    private int cursor;

    private int cell() { return Math.max(8, Math.min(width / SIZE, (height - TOP - 14) / SIZE)); }
    private int left() { return (width - cell() * SIZE) / 2; }

    @Override
    protected void reset() {
        for (int i = 0; i < SIZE * SIZE; i++) tnt[i] = open[i] = flag[i] = false;
        placed = won = false;
        cursor = 0;
    }

    private int near(int i) {
        int n = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                int x = i % SIZE + dx, y = i / SIZE + dy;
                if (x >= 0 && y >= 0 && x < SIZE && y < SIZE && tnt[y * SIZE + x]) n++;
            }
        }
        return n;
    }

    private void dig(int i) {
        if (open[i] || flag[i]) return;
        if (!placed) {
            // The first dig is never TNT, and neither are its neighbours.
            for (int n = 0; n < TNT; ) {
                int at = random.nextInt(SIZE * SIZE);
                if (tnt[at] || Math.abs(at % SIZE - i % SIZE) <= 1 && Math.abs(at / SIZE - i / SIZE) <= 1) continue;
                tnt[at] = true;
                n++;
            }
            placed = true;
        }
        open[i] = true;
        if (tnt[i]) {
            over = true;
            return;
        }
        point(1);
        if (near(i) == 0) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    int x = i % SIZE + dx, y = i / SIZE + dy;
                    if (x >= 0 && y >= 0 && x < SIZE && y < SIZE) dig(y * SIZE + x);
                }
            }
        }
        if (score == SIZE * SIZE - TNT) {
            won = true;
            over = true;
        }
    }

    @Override
    protected void play(Key key) {
        switch (key) {
            case LEFT -> cursor = (cursor + SIZE * SIZE - 1) % (SIZE * SIZE);
            case RIGHT -> cursor = (cursor + 1) % (SIZE * SIZE);
            case UP -> cursor = (cursor + SIZE * SIZE - SIZE) % (SIZE * SIZE);
            case DOWN -> cursor = (cursor + SIZE) % (SIZE * SIZE);
            case OK -> dig(cursor);
        }
    }

    @Override
    protected void touch(int x, int y, boolean right) {
        if (x < left() || y < TOP) return;
        int col = (x - left()) / cell(), row = (y - TOP) / cell();
        if (col >= SIZE || row >= SIZE) return;
        cursor = row * SIZE + col;
        if (!right) dig(cursor);
        else if (!open[cursor]) flag[cursor] = !flag[cursor];
    }

    @Override
    public void draw(Canvas c) {
        c.fill(0, 0, width, height, 0xFF1F1C22);
        c.text("TNT Sweeper", width / 2, 4, 0xFFFFD54A, 1);
        int flags = 0;
        for (boolean f : flag) if (f) flags++;
        c.text(over && won ? "You cleared it!" : "TNT left: " + (TNT - flags), width / 2, 17, 0xFFFFFFFF, 0.8f);
        int size = cell();
        for (int i = 0; i < SIZE * SIZE; i++) {
            int x = left() + i % SIZE * size, y = TOP + i / SIZE * size;
            boolean boom = over && !won && tnt[i];
            c.fill(x, y, size - 1, size - 1, open[i] ? 0xFFC9B8A0 : 0xFF5CB350);
            if (!open[i]) c.fill(x, y + size / 3, size - 1, size - 1 - size / 3, 0xFF8A5A32);
            if (boom) {
                c.fill(x + 1, y + 2, size - 3, size - 5, 0xFFD8362F);
                c.fill(x + 1, y + size / 2 - 2, size - 3, 3, 0xFFF2F4F7);
            } else if (flag[i]) {
                c.fill(x + size / 2 - 1, y + 3, 1, size - 7, 0xFF101014);
                c.fill(x + size / 2, y + 3, size / 3, size / 4, 0xFFD8362F);
            } else if (open[i] && near(i) > 0) {
                c.text(String.valueOf(near(i)), x + size / 2, y + size / 2 - 4, COLORS[near(i)], 1);
            }
        }
        if (playing()) c.text("Right click: flag", width / 2, TOP + size * SIZE + 4, 0xFFA0A0AA, 0.8f);
        // The card would hide the board you just lost, so it waits below it.
        if (!started) card(c, "TNT Sweeper", "Left dig, right flag");
        else if (over) c.text((won ? "Nice! " : "Boom! ") + "Click to play again", width / 2, TOP + size * SIZE + 4, 0xFF7CF08A, 0.8f);
    }
}
