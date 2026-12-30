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

    void draw(float dt) {
        float W = ui.w;
        if (left > 0) {
            left -= dt;
            float a = Math.min(1, left * 2), bw = Math.max(170, Ui.textW(text, 9) + 30);
            // Clear of the score sheet and the upgrades
            float
                    y =
                            app.screen == App.Screen.RESULT
                                    ? world.mission != null ? ui.h - 98 : 8
                                    : world.survival.perkOpen(me) ? UpgradeCards.TOP + UpgradeCards.HEIGHT + 26 : 96,
                    x = app.screen == App.Screen.RESULT ? 12 + bw / 2 : W / 2;
            ui.plate(x - bw / 2, y, bw, 36, 8, 0x071226, .92f * a);
            ui.plateLine(x - bw / 2, y, bw, 36, 8, 1, Ui.AMBER, a);
            ui.text("AWARD UNLOCKED", x, y + 6, 7, Ui.AMBER, a, 1);
            ui.text(text, x, y + 19, 9, Ui.INK, a, 1);
        }
    }

    void countKill() {
        prefs.totalKills++;
        for (int k = 0; k < KILLS.length; k++) {
            if (prefs.totalKills == KILLS[k]) {
                unlock(k, KILLS[k] + " ENEMIES DESTROYED");
            }
        }
    }
}
