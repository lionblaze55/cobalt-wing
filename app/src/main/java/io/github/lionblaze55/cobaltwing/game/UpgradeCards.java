package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.core.Perk;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** Survival, between waves: three upgrades to choose from. */
final class UpgradeCards extends Part {
    static final float TOP = 86, HEIGHT = 84;

    UpgradeCards(App a) {
        super(a);
    }

    private float width() {
        return Math.min(168, (ui.w - 130) / 3);
    }

    private float left(int i) {
        float w = width();
        return ui.w / 2 - w * 1.5f - 8 + i * (w + 8);
    }

    boolean under(float x, float y) {
        return me != null
                && world.survival.perkOpen(me)
                && y > TOP - 16
                && y < TOP + HEIGHT + 6
                && x > left(0) - 6
                && x < left(2) + width() + 6;
    }

    /** Between waves: three upgrades to choose from, with the time left to choose. */
    void draw() {
        if (!world.survival.perkOpen(me)) {
            return;
        }
        int[] offer = world.survival.offers(me);
        boolean picked = me.in.pick > 0 && me.in.pickWave == world.wave;
        ui.text(
                "WAVE " + world.wave + " CLEAR. PICK AN UPGRADE   " + (int) Math.ceil(Math.max(0, world.waveDelay)),
                ui.w / 2,
                TOP - 13,
                8,
                Ui.AMBER,
                1,
                1);
        for (int i = 0; i < 3; i++) {
            float x = left(i), w = width();
            int k = offer[i];
            boolean on = picked && me.in.pick == i + 1, press = hovering(x, TOP, w, HEIGHT);
            ui.plate(x, TOP, w, HEIGHT, 10, on || press ? 0x1C3F7A : 0x071226, .92f);
            ui.plateLine(x, TOP, w, HEIGHT, 10, on ? 1.6f : 1, on ? Ui.AMBER : Ui.COBALT, .95f);
            ui.text(
                    Perk.ALL[k].name(),
                    x + w / 2,
                    TOP + 12,
                    Math.min(10, (w - 16) / Perk.ALL[k].name().length() / .92f),
                    Ui.INK,
                    1,
                    1);
            ui.wrapped(Perk.ALL[k].info(), x + 12, TOP + 30, w - 20, w < 135 ? 6.5f : 7.5f, 0xB9CAE3, 1);
            for (int n = 0; n < Perk.ALL[k].max(); n++) {
                ui.rect(x + 12 + n * 13, TOP + HEIGHT - 13, 10, 3, n < me.perks[k] ? Ui.AMBER : 0x2C3F5C, 1);
            }
            if (tappedIn(x, TOP, w, HEIGHT, true)) {
                me.in.pick = i + 1;
                me.in.pickWave = world.wave;
            }
        }
    }
}
