package io.github.lionblaze55.cobaltwing.render;

import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.World;
import java.util.ArrayList;

/** Sparks, fireballs, smoke and trails. */
public final class Particles {
    private final Scene scene;
    final ArrayList<P> parts = new ArrayList<>();
    private float trailAcc;

    Particles(Scene scene) {
        this.scene = scene;
    }

    // ---- Things that happen ----

    /** sizeByte is the size as it is sent over the network: 40 is a fighter. */
    void explosion(float x, float y, float z, float vx, float vy, float vz, int sizeByte) {
        float s = Math.max(10, sizeByte) / 40f;
        P flash = part(x, y, z, 42 * s, .28f, 1.5f, 1.25f, 1f);
        flash.grow = 120 * s;
        for (int i = 0; i < 16; i++) {
            P p = part(
                    x,
                    y,
                    z,
                    (10 + scene.rng.nextFloat() * 12) * s,
                    .55f + scene.rng.nextFloat() * .7f,
                    1.25f,
                    .55f + scene.rng.nextFloat() * .3f,
                    .14f);
            float k = 34 * s;
            p.vx = vx * .4f + (scene.rng.nextFloat() - .5f) * k;
            p.vy = vy * .4f + (scene.rng.nextFloat() - .5f) * k;
            p.vz = vz * .4f + (scene.rng.nextFloat() - .5f) * k;
            p.grow = 16 * s;
        }
        for (int i = 0; i < 26; i++) {
            P p = part(x, y, z, 1.6f + scene.rng.nextFloat() * 1.8f, .5f + scene.rng.nextFloat(), 1.4f, .95f, .5f);
            float k = 170 * s;
            p.vx = vx * .6f + (scene.rng.nextFloat() - .5f) * k;
            p.vy = vy * .6f + (scene.rng.nextFloat() - .5f) * k;
            p.vz = vz * .6f + (scene.rng.nextFloat() - .5f) * k;
        }
        P ring = part(x, y, z, 12 * s, .65f, .8f, .9f, 1.25f);
        ring.grow = 150 * s;
        ring.ring = true;
    }

    /** A shot hitting something. */
    void spark(float x, float y, float z, int n) {
        P f = part(x, y, z, 7, .18f, 1.2f, 1f, .7f);
        f.grow = 20;
        for (int i = 0; i < n; i++) {
            P p = part(x, y, z, 1.8f, .25f + scene.rng.nextFloat() * .3f, 1.3f, .9f, .5f);
            p.vx = (scene.rng.nextFloat() - .5f) * 110;
            p.vy = (scene.rng.nextFloat() - .5f) * 110;
            p.vz = (scene.rng.nextFloat() - .5f) * 110;
        }
    }

    /** What a barrel roll throws off. */
    void flares(float x, float y, float z) {
        for (int k = 0; k < 5; k++) {
            P p = part(x, y, z, 7, 1.6f, 1.2f, .75f, .3f);
            p.vx = (scene.rng.nextFloat() - .5f) * 90;
            p.vy = (scene.rng.nextFloat() - .5f) * 90;
            p.vz = (scene.rng.nextFloat() - .5f) * 90;
            p.life = p.max = 1.5f;
        }
    }

    /** A flash that grows by grow meters a second. */
    void burst(float x, float y, float z, float size, float life, float r, float g, float b, float grow) {
        part(x, y, z, size, life, r, g, b).grow = grow;
    }

    // ---- Trails ----

    /** The smoke behind missiles and damaged ships, 30 times a second at any frame rate. */
    public void emitTrails(World w, float dt) {
        trailAcc += dt;
        if (trailAcc < 1 / 30f) {
            return;
        }
        trailAcc = 0;
        for (Missile m : w.missiles) {
            // Several puffs per step, close enough together to join up into one trail.
            float size = m.kind == Secondary.TORPEDO ? 3.2f : 2.1f;
            int n = Math.max(1, Math.min(8, Math.round(m.vel.len() / 30f / (size * .7f))));
            for (int i = 0; i < n; i++) {
                float back = i / (30f * n);
                P p = part(
                        m.pos.x - m.vel.x * back,
                        m.pos.y - m.vel.y * back,
                        m.pos.z - m.vel.z * back,
                        size,
                        .7f,
                        .26f,
                        .22f,
                        .22f);
                p.life -= back;
                p.grow = 3;
            }
        }
        for (Ship s : w.ships) {
            if (!s.alive || s.hull > s.st.hull * .3f) {
                continue;
            }
            // Burning: a thin line of embers, dim enough that a row of them in front of the chase camera
            // doesn't white out the view.
            for (int i = 0; i < 2; i++) {
                float t = i / 60f;
                P p = part(
                        s.pos.x - s.vel.x * t,
                        s.pos.y - s.vel.y * t,
                        s.pos.z - s.vel.z * t,
                        1.3f,
                        .45f,
                        .34f,
                        .17f,
                        .05f);
                p.grow = 1.6f;
                p.life -= t;
            }
        }
    }

    // ---- Every frame ----

    /** Moves them all along, and takes away those that have burned out. */
    public void step(float dt) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            P p = parts.get(i);
            p.life -= dt;
            if (p.life <= 0) {
                int l = parts.size() - 1;
                parts.set(i, parts.get(l));
                parts.remove(l);
                continue;
            }
            p.x += p.vx * dt;
            p.y += p.vy * dt;
            p.z += p.vz * dt;
            p.size += p.grow * dt;
        }
        if (scene.lightning > 0) {
            scene.lightning = Math.max(0, scene.lightning - dt * 2.6f);
        }
        scene.rolls.step(dt);
    }

    /** They get fainter as they burn out. */
    void draw() {
        for (int i = 0; i < parts.size(); i++) {
            P p = parts.get(i);
            float a = p.life / p.max;
            if (p.ring) {
                scene.glow.sprite(p.x, p.y, p.z, p.size, p.r, p.g, p.b, -a * 1.3f);
            } else {
                scene.glow.sprite(p.x, p.y, p.z, p.size, p.r, p.g, p.b, a * a);
            }
        }
    }

    // ---- One particle ----

    /** Adds a particle. When there are too many the oldest goes. */
    private P part(float x, float y, float z, float size, float life, float r, float g, float b) {
        P p = new P();
        p.x = x;
        p.y = y;
        p.z = z;
        p.size = size;
        p.life = p.max = life;
        p.r = r;
        p.g = g;
        p.b = b;
        if (parts.size() > 1500) {
            parts.remove(0);
        }
        parts.add(p);
        return p;
    }

    private static final class P {
        float x, y, z, vx, vy, vz, life, max, size, grow, r, g, b;
        boolean ring;
    }
}
