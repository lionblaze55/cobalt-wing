package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Dreadnought;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.models.Capital;
import java.util.concurrent.FutureTask;

/** Draws a dreadnought: whole, arriving out of its jump, or breaking up. */
final class DreadnoughtView {
    private static final float WRECK_TIME = 16;

    private final Scene scene;
    private Capital.Slice[][] halves;

    /** Building the dreadnought takes a moment, so it is done beside the game, long before one shows up. */
    final FutureTask<Capital.Slice[][]> job = new FutureTask<>(Capital::slices);

    DreadnoughtView(Scene scene) {
        this.scene = scene;
    }

    /** A whole dreadnought, or its two halves drifting apart for a while after the reactor goes. */
    void draw(Body b) {
        if (!b.alive && b.deadT > WRECK_TIME
                || !scene.camera.visible(b.pos, 290 * Dreadnought.SCALE + (b.arriveT > 0 ? 4000 : 0))) {
            return;
        }
        if (halves == null) {
            try {
                halves = job.get();
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        scene.lit.hull(1);
        scene.lit.grain(1);
        V3 from = b.arriveT > 0 ? b.pos.plus(arriving(b)) : b.pos;
        for (int i = 0; i < 2; i++) {
            if (b.alive) {
                if (b.dyingT >= 0) {
                    float f = .05f + .05f * (float) Math.sin(scene.fxClock * 23 + i * 2);
                    scene.lit.flash(f * 2, f * .7f, f * .2f);
                }
                drawHalf(i, b.rot, from);
                continue;
            }
            float t = b.deadT,
                    s = i == 0 ? -1 : 1,
                    burn = Math.max(0, 1 - t / 5) * .25f,
                    dark = Math.max(.12f, 1 - t / WRECK_TIME);
            scene.lit.tint(dark, dark, dark);
            scene.lit.flash(burn, burn * .4f, burn * .1f);
            Quat q = b.rot.mul(Quat.axis(1, 0, 0, s * .022f * t)).mul(Quat.axis(0, 0, 1, s * .03f * t));
            scene.lit.hull(Math.max(0, 1 - t * .7f)); // The lights go out.
            drawHalf(i, q, wreckAt(b, i));
        }
        scene.lit.hull(0);
        scene.lit.tint(1, 1, 1);
        scene.lit.flash(0, 0, 0);
    }

    /** One half of the ship, leaving out the slices that are out of view. */
    private void drawHalf(int half, Quat rot, V3 pos) {
        final float S = Dreadnought.SCALE;
        scene.lit.place(rot, pos, S);
        for (Capital.Slice s : halves[half]) {
            if (scene.camera.visible(pos.plus(rot.rot(s.x * S, s.y * S, s.z * S)), s.r * S)) {
                s.draw();
            }
        }
    }

    /** A dreadnought comes out of its jump from far astern, braking hard. This is how far it still has to go. */
    static V3 arriving(Body h) {
        float t = Math.max(0, h.arriveT / Dreadnought.ARRIVE);
        return h.rot.forward().times(-3200 * t * t * t);
    }

    private static V3 wreckAt(Body b, int half) {
        float t = Math.min(b.deadT, 40);
        return b.pos.plus(b.rot.rot(0, -t * 4, (half == 0 ? -1 : 1) * t * 13));
    }

    /** The flash it arrives in, its engines, the shield around the reactor, and the fire when it breaks up. */
    void drawGlow(World w, Body b) {
        if (!b.alive) {
            if (b.deadT > WRECK_TIME) {
                return;
            }
            float a = 1 - b.deadT / WRECK_TIME;
            for (int i = 0; i < 2; i++) {
                V3 p = wreckAt(b, i);
                for (int k = -1; k <= 1; k++) {
                    V3 q = p.plus(b.rot.rot(k * 55, -30, 0));
                    scene.glow.sprite(
                            q.x,
                            q.y,
                            q.z,
                            65 + 17 * (float) Math.sin(scene.fxClock * 7 + k * 2 + i),
                            1.3f * a,
                            .5f * a,
                            .12f * a,
                            .8f);
                }
            }
            return;
        }
        if (b.arriveT > 0) { // The flash it arrives in
            float t = b.arriveT / Dreadnought.ARRIVE;
            V3 p = b.pos.plus(arriving(b)).plus(b.rot.forward().times(560));
            scene.glow.sprite(p.x, p.y, p.z, 260 + 500 * t, .7f, .85f, 1.5f, t * 1.2f);
            scene.glow.sprite(p.x, p.y, p.z, 900 * (1 - t) + 100, .3f, .5f, 1.2f, -t);
            if (t > .3f) {
                return;
            }
        }
        for (Body p : w.bodies) {
            if (p.parent == b.id && p.alive) {
                if (p.kind == Body.ENGINE) { // Three slow drives, each a long hot plume.
                    V3 back = b.rot.forward().times(-1);
                    for (int k = 0; k < 18; k++) {
                        float o = 20 + k * 13.5f, f = 1 - k / 18f;
                        scene.glow.sprite(
                                p.pos.x + back.x * o,
                                p.pos.y + back.y * o,
                                p.pos.z + back.z * o,
                                60 * (.35f + .65f * f),
                                1.3f,
                                .30f + .4f * f * f,
                                .10f + .3f * f * f,
                                .34f * f);
                    }
                } else if (p.kind == Body.REACTOR) {
                    if (p.guarded) {
                        scene.glow.sprite(p.pos.x, p.pos.y, p.pos.z, 48, .25f, .6f, 1.3f, -1f);
                        scene.glow.sprite(p.pos.x, p.pos.y, p.pos.z, 48, .08f, .2f, .5f, .5f);
                    } else {
                        scene.glow.sprite(
                                p.pos.x,
                                p.pos.y,
                                p.pos.z,
                                72 + 14 * (float) Math.sin(scene.fxClock * 6),
                                1.4f,
                                .55f,
                                .15f,
                                .8f);
                    }
                }
            }
        }
        if (b.dyingT >= 0) {
            V3 p = b.pos.plus(b.rot.rot(0, 17 * Dreadnought.SCALE, 148 * Dreadnought.SCALE));
            scene.glow.sprite(p.x, p.y, p.z, 90 + (6 - b.dyingT) * 60, 1.5f, .8f, .35f, .9f);
        }
    }
}
