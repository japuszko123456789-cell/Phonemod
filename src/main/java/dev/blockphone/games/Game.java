package dev.blockphone.games;

import java.util.Random;

/** A game on the phone. It only moves while you are looking at it. */
public abstract class Game {
    public enum Key { LEFT, RIGHT, UP, DOWN, OK }

    protected final Random random = new Random();
    protected int width = 150, height = 200;
    protected boolean started, over, paused;
    public int score, best;

    public void resize(int width, int height) {
        if (width == this.width && height == this.height) return;
        this.width = width;
        this.height = height;
        resized();
    }

    protected void resized() {}

    public boolean playing() { return started && !over && !paused; }
    public boolean paused() { return paused; }

    /** Freezes a game in progress until you come back to it. */
    public void pause() {
        if (started && !over) paused = true;
    }
    public boolean over() { return over; }

    public void start() {
        started = true;
        over = paused = false;
        score = 0;
        reset();
    }

    protected abstract void reset();

    public void update(float seconds) {}

    public abstract void draw(Canvas c);

    public void press(Key key) {
        if (paused) {
            if (key == Key.OK) paused = false;
            return;
        }
        if (!playing()) {
            if (key == Key.OK || key == Key.UP) start();
            return;
        }
        play(key);
    }

    protected abstract void play(Key key);

    public void click(int x, int y, boolean right) {
        if (paused) paused = false;
        else if (!playing()) start();
        else touch(x, y, right);
    }

    protected abstract void touch(int x, int y, boolean right);

    protected void point(int points) {
        score += points;
        best = Math.max(best, score);
    }

    /** The card shown before the first go and after each one. */
    protected void card(Canvas c, String title, String help) {
        if (playing()) return;
        int y = height / 2 - 30;
        c.fill(6, y, width - 12, 62, 0xE0101014);
        if (paused) {
            c.text("Paused", width / 2, y + 12, 0xFFFFD54A, 1.4f);
            c.text("Click or Space to go on", width / 2, y + 40, 0xFF7CF08A, 0.8f);
            return;
        }
        c.text(over ? "Game over" : title, width / 2, y + 7, 0xFFFFD54A, 1.2f);
        c.text(over ? "Score " + score + "   Best " + best : help, width / 2, y + 27, 0xFFFFFFFF, 0.8f);
        c.text("Click or Space to play", width / 2, y + 45, 0xFF7CF08A, 0.8f);
    }
}
