package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.game.App.Screen;

/**
 * Spares the battery: tells the phone how much the screen that is up needs. In flight that is everything. Menus need
 * less, and a match that stands still needs hardly anything.
 */
final class Power extends Part {
    /** Frames a second in menus, and while a paused match waits for a finger. */
    private static final int MENU = 60, STILL = 30;

    // What the phone was told last. It starts out like this.
    private int fps;
    private boolean lit, steering;

    Power(App app) {
        super(app);
    }

    /** Once a frame. Only changes are passed on. */
    void update() {
        boolean fly = app.screen == Screen.PLAY, frozen = app.screen == Screen.PAUSE && !shared();
        // 0 is as many as the FRAME RATE setting allows.
        int needed = fly ? 0 : frozen && touches.isEmpty() ? STILL : MENU;
        if (needed != fps) {
            fps = needed;
            plat.pace(fps);
        }
        // Nobody touches the screen while tilting, or while waiting for friends to join.
        boolean watched = fly || shared() || app.screen == Screen.JOIN;
        if (watched != lit) {
            lit = watched;
            plat.keepScreenOn(lit);
        }
        boolean tilts = fly && tilting();
        if (tilts != steering) {
            steering = tilts;
            plat.feelMotion(steering);
        }
    }
}
