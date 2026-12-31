package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Says what you just shot down, and counts kills in a row. */
final class KillBanner extends Part {
    float left, lastAt = -99;
    int streak;
    String text = "";

    KillBanner(App a) {
        super(a);
    }

    @Override
    void begin() {
        left = 0;
        lastAt = -99;
        streak = 0;
    }

    /** At the left edge, clear of the ship and the reticle: what you just destroyed, and what it paid. */
    void draw(float dt) {
        if (left <= 0) {
            return;
        }
        left -= dt;
        // The upgrades need the room.
        if (world.survival.perkOpen(me)) {
            return;
        }
        float x = 10, y = 132, a = Math.min(1, left * 2.5f);
        String run = switch (streak) {
            case 0, 1 -> "";
            case 2 -> "DOUBLE KILL";
            case 3 -> "TRIPLE KILL";
            default -> streak + " IN A ROW";
        };
        String shield = me.st.shield > 0 ? "SHIELD RESTORED, " : "",
                pay = shield + (me.loadout.secondary == Secondary.RAIL ? "SLUG BACK" : "MISSILE BACK");
        float bw = Math.max(Ui.textW(text, 9), Ui.textW(pay, 6)) + 24, bh = run.isEmpty() ? 34 : 46;
        ui.plate(x, y - 7, bw, bh, 7, Ui.BOX, .78f * a);
        ui.rect(x, y - 7, 2, bh - 7, Ui.AMBER, a);
        ui.text(text, x + 11, y, 9, Ui.AMBER, a, 0);
        if (!run.isEmpty()) {
            ui.text(run, x + 11, y + 14, 7, Ui.INK, a, 0);
        }
        ui.text(pay, x + 11, y + (run.isEmpty() ? 14 : 27), 6, Ui.INK, a * .9f, 0);
    }

    /** One more kill. Within ten seconds of the last it adds to the streak. */
    void add(String text) {
        streak = app.time - lastAt < 10 ? streak + 1 : 1;
        lastAt = app.time;
        show(text);
    }

    void show(String text) {
        left = 2.4f;
        this.text = text;
        app.hud.crosshair.hitMark = .35f;
    }
}
