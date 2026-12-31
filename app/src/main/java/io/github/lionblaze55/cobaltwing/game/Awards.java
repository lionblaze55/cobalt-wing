package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;

/** Awards for a career's worth of kills and the like, and the note that pops up for a new one. */
final class Awards extends Part {
    static final int[] KILLS = {5, 10, 25, 50, 100, 250};

    private String text = "";
    float left;

    Awards(App a) {
        super(a);
    }

    @Override
    void begin() {
        left = 0;
    }

    /** Gives an award, if it isn't there yet. bit is its place in the save. */
    void unlock(int bit, String name) {
        if ((prefs.awards >> bit & 1) != 0) {
            return;
        }
        prefs.awards |= 1 << bit;
        text = name;
        left = 4.5f;
        synth.play(Sound.AWARD, .9f);
        save();
    }

    /** The banner for a new award. */
    void draw(float dt) {
        float W = ui.w;
        if (left > 0) {
            left -= dt;
            float a = Math.min(1, left * 2), bw = Math.max(170, Ui.textW(text, 9) + 30);
            float x = W / 2, y = 96;
            if (app.screen == App.Screen.RESULT) { // Clear of the score sheet
                x = 12 + bw / 2;
                y = world.mission != null ? ui.h - 98 : 8;
            } else if (world.survival.perkOpen(me)) { // Under the upgrades
                y = UpgradeCards.TOP + UpgradeCards.HEIGHT + 26;
            }
            ui.plate(x - bw / 2, y, bw, 36, 8, Ui.BOX, .92f * a);
            ui.plateLine(x - bw / 2, y, bw, 36, 8, 1, Ui.AMBER, a);
            ui.text("AWARD UNLOCKED", x, y + 6, 7, Ui.AMBER, a, 1);
            ui.text(text, x, y + 19, 9, Ui.INK, a, 1);
        }
    }

    /** Counts every kill there ever was, for the awards. */
    void countKill() {
        prefs.totalKills++;
        for (int k = 0; k < KILLS.length; k++) {
            if (prefs.totalKills == KILLS[k]) {
                unlock(k, KILLS[k] + " ENEMIES DESTROYED");
            }
        }
    }
}
