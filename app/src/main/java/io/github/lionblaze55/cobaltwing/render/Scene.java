package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import io.github.lionblaze55.cobaltwing.content.Env;
import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.core.Body;
import io.github.lionblaze55.cobaltwing.core.Bolt;
import io.github.lionblaze55.cobaltwing.core.Event;
import io.github.lionblaze55.cobaltwing.core.Hill;
import io.github.lionblaze55.cobaltwing.core.Hulls;
import io.github.lionblaze55.cobaltwing.core.Missile;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.Rock;
import io.github.lionblaze55.cobaltwing.core.Ship;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.render.models.CapitalParts;
import io.github.lionblaze55.cobaltwing.render.models.Cockpit;
import io.github.lionblaze55.cobaltwing.render.models.Fortress;
import io.github.lionblaze55.cobaltwing.render.models.Freighter;
import io.github.lionblaze55.cobaltwing.render.models.Frigate;
import io.github.lionblaze55.cobaltwing.render.models.Generator;
import io.github.lionblaze55.cobaltwing.render.models.Kit;
import io.github.lionblaze55.cobaltwing.render.models.Meshes;
import io.github.lionblaze55.cobaltwing.render.models.Ships;
import io.github.lionblaze55.cobaltwing.render.models.Yard;
import java.util.ArrayList;
import java.util.Random;

/** Draws the 3D world. Must be created on the GL thread; rebuild it if the GL context is lost. */
public final class Scene {
    private final int flatProgram, uFlatVP;
    final LitShader lit = new LitShader();
    /** Seconds since the last frame. */
    float frameDt;

    // The models. Each is made when it is first needed. Ships and cockpits have one for each team and paint job.
    private final Gfx.Mesh[][] shipMesh = new Gfx.Mesh[11][2 * PaintJob.ALL.length];
    private final Gfx.Mesh[] rockMesh = new Gfx.Mesh[4], yardMesh = new Gfx.Mesh[3];
    private final Gfx.Mesh[] bodyMesh = new Gfx.Mesh[9];
    private final Gfx.Mesh[] fortMesh = new Gfx.Mesh[2];
    private final Gfx.Mesh[] cockpitMesh = new Gfx.Mesh[2 * PaintJob.ALL.length];
    private Gfx.Mesh skyMesh, starMesh, terrainMesh;

    /** The match and the place that loadEnv last got ready for. */
    private World loaded;

    private int loadedEnv = -1;

    private final float[] cockpitVP = new float[16];
    /** How bright the last flash of lightning still is. */
    public float lightning;
    /** How far it has read World.events. */
    private int lastEvent;
    /** For looks only. The match has dice of its own. */
    final Random rng = new Random(77);

    /** Filled each frame with events the audio and HUD should react to. */
    public final ArrayList<Event> freshEvents = new ArrayList<>();

    // Each of these draws one kind of thing.
    public final Camera camera = new Camera(this);
    public final Planets planets;
    public final Glow glow = new Glow(this);
    final Rolls rolls = new Rolls();
    public final Particles particles = new Particles(this);
    final DreadnoughtView dreadnought = new DreadnoughtView(this);
    final Turrets turrets = new Turrets(this);
    final Fence fence = new Fence(this);
    final Dust dust = new Dust(this);

    /** Runs with the frames, for things that flow and flicker. */
    float fxClock;
    /** How long a railgun's trail hangs in the air, in seconds. */
    private static final float RAIL_FADE = .9f;

    private final ArrayList<RailTrail> railTrails = new ArrayList<>();

    public Scene() {
        flatProgram = Gfx.program("flat.vert", "flat.frag");
        uFlatVP = glGetUniformLocation(flatProgram, "uVP");
        planets = new Planets();
        for (int i = 0; i < 4; i++) {
            rockMesh[i] = Meshes.rock(100 + i, 1, 1, 1);
        }
        for (int i = 0; i < 3; i++) {
            yardMesh[i] = Yard.build(i);
        }
        bodyMesh[Body.GENERATOR] = Generator.build();
        bodyMesh[Body.TRANSPORT] = Freighter.build();
        bodyMesh[Body.FRIGATE] = Frigate.build();
        bodyMesh[Body.CORE] = CapitalParts.reactor();
        bodyMesh[Body.ENGINE] = CapitalParts.engine();
        bodyMesh[Body.REACTOR] = CapitalParts.reactor();
        turrets.mesh = CapitalParts.gun();
        bodyMesh[Body.TURRET] = turrets.mesh;
        Thread t = new Thread(dreadnought.job, "dreadnought");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY + 1);
        t.start();
    }

    // ---- Loading ----

    public Gfx.Mesh shipMesh(int shape, int team, int paint) {
        int k = paint * 2 + team;
        if (shipMesh[shape][k] == null) {
            shipMesh[shape][k] = Ships.build(shape, team, PaintJob.ALL[paint]);
        }
        return shipMesh[shape][k];
    }

    /** Prepare backdrop meshes for an environment. Heavy only when the environment changes. */
    public void loadEnv(int envIndex, World w) {
        if (envIndex != loadedEnv) {
            Env e = Env.ALL[envIndex];
            if (skyMesh != null) {
                skyMesh.free();
            }
            if (starMesh != null) {
                starMesh.free();
            }
            skyMesh = Meshes.sky(e, 300 + envIndex);
            starMesh = e.ground || e.fog > .002f ? null : Meshes.stars(50 + envIndex, 1400);
            planets.load(e.planet, new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm());
            loadedEnv = envIndex;
        }
        if (w != loaded) {
            loaded = w;
            if (terrainMesh != null) {
                terrainMesh.free();
                terrainMesh = null;
            }
            if (w != null && w.env.ground) {
                terrainMesh = Meshes.terrain(w);
            }
            particles.parts.clear();
            railTrails.clear();
            lastEvent = 0;
        }
    }

    // ---- What just happened ----

    /** Turns what happened since the last frame into explosions, sparks, shaking and flashes. */
    public void consumeEvents(World w, int myShip) {
        freshEvents.clear();
        for (int i = 0; i < w.events.size(); i++) {
            Event e = w.events.get(i);
            if (e.seq <= lastEvent) {
                continue;
            }
            lastEvent = e.seq;
            freshEvents.add(e);
            switch (e.type) {
                case Event.BOOM -> {
                    particles.explosion(e.x, e.y, e.z, e.vx, e.vy, e.vz, e.b);
                    if (camera.pos.dist(new V3(e.x, e.y, e.z)) < 500) {
                        camera.addShake(.6f);
                    }
                }
                case Event.HIT -> {
                    particles.spark(e.x, e.y, e.z, 6);
                    if (e.a == Event.HIT_SHIP && e.b == myShip) {
                        camera.addShake(.5f);
                    }
                    if (e.a == Event.HIT_RAM) { // Two ships ram: both throw sparks, so this comes twice.
                        particles.spark(e.x, e.y, e.z, 40);
                        particles.burst(e.x, e.y, e.z, 20, .35f, 1.6f, 1.1f, .6f, 110);
                        if (e.b == myShip) {
                            camera.addShake(1.6f);
                        }
                    }
                    // A crash
                    if (e.a == Event.HIT_CRASH) {
                        particles.spark(e.x, e.y, e.z, 30);
                        particles.burst(e.x, e.y, e.z, 14, .3f, 1.5f, .9f, .4f, 60);
                        if (e.b == myShip) {
                            camera.addShake(1.2f);
                        }
                    }
                }
                case Event.FLARE -> {
                    rolls.start(e.a, e.b == 1 ? 1 : -1);
                    particles.flares(e.x, e.y, e.z);
                }
                case Event.RAIL -> railTrails.add(new RailTrail(e, fxClock));
                case Event.LIGHTNING -> lightning = 1;
                default -> {}
            }
        }
    }

    // ---- Sky ----

    /** Everything far away: sky, stars, the planet and Saturn's rings. */
    public void drawBackdrop(Env e) {
        drawBackdrop(e, true);
    }

    public void drawBackdrop(Env e, boolean planet) {
        glClearColor(e.fogCol[0], e.fogCol[1], e.fogCol[2], 1);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glDisable(GL_BLEND);
        glUseProgram(flatProgram);
        glUniformMatrix4fv(uFlatVP, 1, false, camera.skyVP, 0);
        skyMesh.draw();
        if (starMesh != null) {
            glEnable(GL_BLEND);
            glBlendFunc(GL_ONE, GL_ONE);
            starMesh.draw();
            glDisable(GL_BLEND);
        }
        V3 sd = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        if (planet) {
            planets.drawSky(camera.skyVP);
        }
        // Sun disc and glare, placed relative to the camera so they sit at infinity.
        glow.begin();
        V3 sp = camera.pos.plus(sd.times(3000));
        if (!e.ground) {
            glow.sprite(sp.x, sp.y, sp.z, 900, e.sun[0] * .55f, e.sun[1] * .5f, e.sun[2] * .42f, 1);
            glow.sprite(sp.x, sp.y, sp.z, 240, 1.3f, 1.25f, 1.1f, 1);
        } else {
            glow.sprite(sp.x, sp.y, sp.z, 1100, .9f, .62f, .32f, .55f);
            glow.sprite(sp.x, sp.y, sp.z, 230, 1.3f, 1.05f, .7f, 1);
        }
        glow.end();
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
    }

    /** Sun glints when looking toward it. Call after drawEffects; depth is off so it sits over everything. */
    public void drawLensFlare(Env e) {
        V3 sd = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        float facing = sd.dot(camera.forward);
        if (facing < .62f) {
            return;
        }
        float a = (facing - .62f) / .38f;
        glow.begin();
        glDisable(GL_DEPTH_TEST);
        V3 c = camera.pos.plus(camera.forward.times(100));
        V3 s = camera.pos.plus(sd.times(100 / facing));
        V3 d = c.minus(s);
        float[][] gl = {
            {.5f, 4, .9f, .6f, .3f}, {1f, 2.2f, .3f, .7f, .9f}, {1.45f, 5.5f, .4f, .9f, .5f}, {1.9f, 8f, .7f, .35f, .8f}
        };
        for (float[] g : gl) {
            V3 p = s.plus(d.times(g[0]));
            glow.sprite(p.x, p.y, p.z, g[1], g[2] * a * .4f, g[3] * a * .4f, g[4] * a * .4f, 1);
        }
        glow.end();
        glEnable(GL_DEPTH_TEST);
    }

    // ---- Solid things ----

    /** Everything solid, lit by the sun of the place. */
    public void drawWorld(World w) {
        Env e = w.env;
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        lit.begin(e, camera.vp, camera.pos, lightning);
        if (terrainMesh != null) {
            lit.tint(1, 1, 1);
            lit.draw(terrainMesh, new Quat(), new V3(), 1);
        }
        drawRocks(w);
        drawBodies(w);
        lit.flash(0, 0, 0);
        drawShips(w);
        glDisable(GL_CULL_FACE);
    }

    /** Rocks first, then what floats around the shipyard. */
    private void drawRocks(World w) {
        float[] rock = w.env.rockColor;
        lit.tint(rock[0], rock[1], rock[2]);
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            if (r.kind == 0 && camera.visible(r.pos, r.radius)) {
                lit.draw(rockMesh[r.shape], r.rot, r.pos, r.radius);
            }
        }
        lit.tint(1, 1, 1);
        lit.hull(1);
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            if (r.kind != 1 || !camera.visible(r.pos, r.radius * 2)) {
                continue;
            }
            float size = r.radius * Hulls.YARD_SCALE;
            lit.grain(size / Kit.UNIT);
            lit.draw(yardMesh[r.shape], r.rot, r.pos, size);
        }
        lit.hull(0);
    }

    /** Stations, freighters, turrets and the big ship. */
    private void drawBodies(World w) {
        for (int i = 0; i < w.bodies.size(); i++) {
            Body b = w.bodies.get(i);
            if (b.kind == Body.CAPITAL) {
                dreadnought.draw(b);
                continue;
            }
            if (!b.alive || !camera.visible(b.pos, b.radius * 2)) {
                continue;
            }
            boolean onHull = b.parent >= 0;
            V3 at = b.pos;
            if (onHull) {
                Body h = w.bodies.get(b.parent);
                if (h.arriveT > 0) {
                    at = b.pos.plus(DreadnoughtView.arriving(h));
                }
            }
            float hurt = b.destructible() && b.maxHp > 0 ? 1 - b.hp / b.maxHp : 0;
            lit.flash(hurt * .08f, 0, 0);
            if (onHull && b.kind == Body.TURRET) {
                lit.draw(turrets.mesh, turrets.onHull(w, b, i), at, b.radius);
            } else if (b.kind == Body.TURRET) {
                lit.draw(turrets.mesh, Quat.axis(0, 1, 0, turrets.aim(w, b, i)), at, b.radius);
            } else if (b.kind == Body.CORE || b.kind == Body.ENGINE || b.kind == Body.REACTOR) {
                lit.draw(bodyMesh[b.kind], b.rot, at, b.radius);
            } else { // Built to scale
                Gfx.Mesh m = bodyMesh[b.kind];
                if (b.kind == Body.HULL) {
                    int big = b.radius > 100 ? 1 : 0;
                    if (fortMesh[big] == null) {
                        fortMesh[big] = Fortress.build(b.radius / Kit.UNIT, big == 1);
                    }
                    m = fortMesh[big];
                }
                lit.hull(1);
                lit.grain(1);
                lit.draw(m, b.rot, at, Kit.UNIT);
                lit.hull(0);
            }
        }
    }

    /** The fighters. */
    private void drawShips(World w) {
        for (int i = 0; i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            if (!s.alive || !s.active || !camera.visible(s.pos, 12)) {
                continue;
            }
            // You can always see your own ship.
            if (s.cloaked() && s.id != camera.shipId) {
                continue;
            }
            // You are sitting inside it.
            if (camera.inside && s.id == camera.shipId) {
                continue;
            }
            if (s.hitFlash > 0) {
                float f = Math.max(0, s.hitFlash) * .55f;
                lit.flash(f * .3f, f * .6f, f);
            }
            // A team-colored edge light.
            if (s.team == 0) {
                lit.rim(.015f, .07f, .18f);
            } else {
                lit.rim(.18f, .04f, .02f);
            }
            lit.draw(
                    shipMesh(ShipClass.ALL[s.loadout.ship].shape, s.team, s.loadout.paint),
                    rolls.attitude(s),
                    s.pos,
                    1f);
            if (s.hitFlash > 0) {
                lit.flash(0, 0, 0);
            }
        }
    }

    /** The ship in the hangar and on the title screen. */
    public void drawShipPreview(int shape, int team, int paint, Quat rot) {
        Env e = Env.ALL[Env.ORBIT];
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        lit.begin(e, camera.vp, camera.pos, lightning);
        // Studio lighting for the showroom: a bright key from over the camera's shoulder and a soft fill.
        V3 key = camera.right
                .times(-.45f)
                .plus(camera.up.times(.65f))
                .plus(camera.forward.times(-.6f))
                .norm();
        lit.sunDirection(key);
        lit.sunColor(1.7f, 1.62f, 1.5f);
        lit.ambient(.30f, .33f, .42f);
        lit.rim(.02f, .09f, .22f);
        lit.draw(shipMesh(shape, team, paint), rot, new V3(0, 0, 0), 1);
        glDisable(GL_CULL_FACE);
    }

    /** Draws the cockpit interior over the finished scene, with its own depth range. */
    public void drawCockpit(Ship s, Env e) {
        int look = s.loadout.paint * 2 + s.team;
        if (cockpitMesh[look] == null) {
            cockpitMesh[look] = Cockpit.build(s.team, PaintJob.ALL[s.loadout.paint]);
        }
        glDepthMask(true);
        glClear(GL_DEPTH_BUFFER_BIT);
        glEnable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE); // The frame is seen from the inside.
        glDisable(GL_BLEND);
        lit.begin(e, camera.vp, camera.pos, lightning);
        Gfx.mul(cockpitVP, camera.cockpitProj, camera.view);
        lit.projection(cockpitVP);
        lit.fog(0);
        // The canopy shades the inside; full sun makes the frame glare.
        lit.sunColor(e.sun[0] * .3f, e.sun[1] * .3f, e.sun[2] * .3f);
        if (s.hitFlash > 0) {
            float f = s.hitFlash * .22f;
            lit.flash(f, f * .12f, f * .05f);
        }
        // Mounted at the unshaken eye point, so a hit rattles the view against the frame.
        lit.draw(cockpitMesh[look], camera.rot, camera.eye, 1);
        lit.flash(0, 0, 0);
    }

    // ---- Glow ----

    /** Everything that glows, on top of the solid things. */
    public void drawEffects(World w, Ship me) {
        glow.begin();
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);

        for (int i = 0; i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            if (!s.alive || !s.active || s.cloaked() || (camera.inside && s.id == camera.shipId)) {
                continue;
            }
            exhaust(s);
        }
        drawBolts(w);
        drawMissiles(w);
        drawRails(w);
        particles.draw();
        for (int i = 0; i < w.bodies.size(); i++) {
            Body b = w.bodies.get(i);
            if (b.kind == Body.CAPITAL) {
                dreadnought.drawGlow(w, b);
            }
            if (!b.alive) {
                continue;
            }
            if (b.kind == Body.GENERATOR) {
                glow.sprite(
                        b.pos.x,
                        b.pos.y,
                        b.pos.z,
                        b.radius * 1.9f,
                        .85f,
                        .22f,
                        .68f,
                        .55f + .25f * (float) Math.sin(w.time * 3 + i));
            }
            drawDrives(b);
            drawCore(w, b);
        }
        if (w.cfg.mode == World.MODE_KOTH) {
            drawHill(w);
        }
        if (w.cfg.mode == World.MODE_CTF) {
            drawFlags(w);
        }
        fence.draw(w, me);
        dust.draw(me);
        glow.end();
        glDepthMask(true);
    }

    /**
     * Rings of energy stream back from every engine, shrinking as they go. More throttle makes the trail
     * longer and brighter and the rings faster.
     */
    private void exhaust(Ship s) {
        Quat q = rolls.attitude(s);
        V3 back = q.rot(0, 0, 1), right = q.right(), up = q.up();
        boolean enemy = s.team == 1;
        float r = enemy ? 1.2f : .18f, g = enemy ? .30f : .62f, b = enemy ? .12f : 1.3f;
        float far = s.pos.dist(camera.pos), power = s.boosting ? 1.7f : .2f + s.throttle * .8f;
        int sides = far > 420 ? 0 : far > 150 ? 8 : 16; // Distant ships only get the glow.
        for (float[] n : Ships.NOZZLES[ShipClass.ALL[s.loadout.ship].shape]) {
            float ox = s.pos.x + right.x * n[0] + up.x * n[1] + back.x * n[2],
                    oy = s.pos.y + right.y * n[0] + up.y * n[1] + back.y * n[2],
                    oz = s.pos.z + right.z * n[0] + up.z * n[1] + back.z * n[2];
            glow.sprite(ox, oy, oz, n[3] * (1.3f + .6f * power) + far * .005f, r, g, b, .12f + .16f * power);
            if (sides == 0) {
                continue;
            }
            float gap = n[3] * 2.1f, length = n[3] * (2.2f + 9 * power);
            float flow = fxClock * (1.5f + 3.5f * power) + s.id * .37f;
            flow -= (float) Math.floor(flow);
            for (int i = 0; (i + flow) * gap < length; i++) {
                float d = (i + flow) * gap, k = d / length, fade = (1 - k) * (1 - k), hot = fade * fade;
                float radius = n[3] * (1.05f - .78f * k) * (1 + .07f * (float) Math.sin(fxClock * 11 - i * 1.7f)),
                        a = fade * Math.min(1, d / (gap * .35f)) * (.45f + .55f * power);
                glow.ring(
                        ox + back.x * d,
                        oy + back.y * d,
                        oz + back.z * d,
                        right,
                        up,
                        radius,
                        n[3] * .17f,
                        r + hot * .7f,
                        g + hot * .6f,
                        b + hot * .2f,
                        a,
                        sides);
            }
        }
    }

    /** The gun shots: a hot core in a colored streak. */
    private void drawBolts(World w) {
        V3 tail = new V3();
        for (int i = 0; i < w.bolts.size(); i++) {
            Bolt b = w.bolts.get(i);
            float r, g, bl;
            boolean lance = b.kind == Gun.LANCE;
            if (b.team == 1) {
                r = 1.5f;
                g = .28f;
                bl = .22f;
            } else if (lance) {
                r = 1.2f;
                g = .75f;
                bl = 1.7f;
            } else if (b.kind == Gun.BEAM) {
                r = .55f;
                g = 1.1f;
                bl = 1.5f;
            } else {
                r = .35f;
                g = 1.25f;
                bl = .65f;
            }
            float sp = b.vel.len();
            // The lance draws a long line, but never one that starts behind its gun.
            float trail =
                    lance ? Math.min(130, sp * (Gun.ALL[Gun.LANCE].life - b.life) + 4) : b.kind == Gun.BEAM ? 26 : 13;
            tail.set(b.pos.x - b.vel.x / sp * trail, b.pos.y - b.vel.y / sp * trail, b.pos.z - b.vel.z / sp * trail);
            glow.beam(tail, b.pos, lance ? 1.35f : b.kind == Gun.BEAM ? 1.3f : 1.1f, r, g, bl, 1);
        }
    }

    /** The flame behind each missile. */
    private void drawMissiles(World w) {
        for (int i = 0; i < w.missiles.size(); i++) {
            Missile m = w.missiles.get(i);
            float size = m.kind == Secondary.TORPEDO ? 2.4f : 1.5f;
            V3 back = m.vel.norm().times(-size);
            for (int k = 0; k < 6; k++) {
                glow.sprite(
                        m.pos.x + back.x * k,
                        m.pos.y + back.y * k,
                        m.pos.z + back.z * k,
                        size * (2 - k * .22f),
                        1.3f,
                        .85f - k * .08f,
                        .45f - k * .06f,
                        .55f * (1 - k / 6f));
            }
        }
    }

    /** Where a slug has just been: a hot line that fades, with rings that widen around it. */
    private static final class RailTrail {
        final V3 from, way;
        final float length;
        final boolean perfect;
        final int by;
        final float born;

        RailTrail(Event e, float now) {
            born = now;
            from = new V3(e.x, e.y, e.z);
            length = Math.max(1, new V3(e.vx, e.vy, e.vz).len());
            way = new V3(e.vx, e.vy, e.vz).times(1 / length);
            perfect = e.b == 1;
            by = e.a;
        }
    }

    /** The trail a railgun leaves hanging in the air for a moment. */
    private void drawRails(World w) {
        for (int i = railTrails.size() - 1; i >= 0; i--) {
            RailTrail t = railTrails.get(i);
            float age = fxClock - t.born;
            if (age < 0 || age > RAIL_FADE) {
                railTrails.remove(i);
                continue;
            }
            boolean red = t.by >= 0 && t.by < w.ships.size() && w.ships.get(t.by).team == 1;
            float k = 1 - age / RAIL_FADE, hot = Math.max(0, 1 - age * 6);
            float r = red ? 1.5f : t.perfect ? .5f : .35f,
                    g = red ? .4f : t.perfect ? 1.5f : .8f,
                    b = red ? .25f : t.perfect ? .9f : 1.6f;
            // The shooter flies along its own trail. What is right in front of the eye would fill the screen.
            float along = camera.pos.minus(t.from).dot(t.way);
            boolean inside = camera.pos.dist(t.from.plus(t.way.times(along))) < 14;
            float near = inside ? Math.max(0, along + 11) : 0, wide = inside ? .6f : 1;
            if (near > t.length - 30) {
                continue;
            }
            V3 from = t.from.plus(t.way.times(near)), to = t.from.plus(t.way.times(t.length));
            // It fades in where it would otherwise begin with a hard edge.
            for (int part = inside ? 0 : 2; part < 3; part++) {
                V3 end = part == 2 ? to : from.plus(t.way.times(9 + part * 9));
                float a = k * k * (part == 0 ? .2f : part == 1 ? .55f : 1);
                glow.beam(from, end, (.5f + 1.6f * hot) * wide, r + hot, g + hot, b + hot, a);
                glow.beam(from, end, (2.4f + 3 * hot) * wide, r, g, b, .35f * a);
                from = end;
            }
            // Any two directions across it will do.
            V3
                    side =
                            t.way.cross(Math.abs(t.way.y) < .9f ? new V3(0, 1, 0) : new V3(1, 0, 0))
                                    .norm(),
                    up = side.cross(t.way);
            for (float d = 24; d < Math.min(t.length, 700); d += 24 + d * .05f) {
                float close = Math.min(1, (d - along) / 90);
                if (inside && close <= .2f) {
                    continue;
                }
                glow.ring(
                        t.from.x + t.way.x * d,
                        t.from.y + t.way.y * d,
                        t.from.z + t.way.z * d,
                        side,
                        up,
                        1.2f + age * 7,
                        .3f,
                        r,
                        g,
                        b,
                        .7f * k * k * (inside ? close : 1),
                        12);
            }
        }
        // The glow at the nose of a ship that is charging. From inside your own you have the gauge.
        for (Ship s : w.ships) {
            if (s.charge <= 0 || !s.alive || s.cloaked() || camera.inside && s.id == camera.shipId) {
                continue;
            }
            float k = Math.min(1, s.charge), flicker = .8f + .2f * (float) Math.sin(fxClock * 40);
            V3 p = s.pos.plus(s.rot.rot(0, -.8f, -7));
            boolean red = s.team == 1;
            glow.sprite(
                    p.x, p.y, p.z, (1 + 3.2f * k) * flicker, red ? 1.5f : .5f, red ? .5f : .9f, red ? .3f : 1.6f, k);
        }
    }

    /** The engines of freighters and frigates. */
    private void drawDrives(Body b) {
        if (b.kind == Body.TRANSPORT || b.kind == Body.FRIGATE) { // Their drives
            boolean ours = b.kind == Body.TRANSPORT;
            V3 back = b.rot.forward().times(-1);
            for (float[] n : ours ? Freighter.NOZZLES : Frigate.NOZZLES) {
                V3 p = b.pos.plus(b.rot.rot(n[0], n[1], n[2]).times(Kit.UNIT));
                float size = n[3] * Kit.UNIT;
                for (int k = 0; k < 14; k++) {
                    float o = size * (.2f + k * .42f), f = 1 - k / 14f;
                    if (ours) {
                        glow.sprite(
                                p.x + back.x * o,
                                p.y + back.y * o,
                                p.z + back.z * o,
                                size * (.6f + 1.1f * f),
                                .2f,
                                .55f + .2f * f,
                                1.4f,
                                .2f * f);
                    } else {
                        glow.sprite(
                                p.x + back.x * o,
                                p.y + back.y * o,
                                p.z + back.z * o,
                                size * (.6f + 1.1f * f),
                                1.3f,
                                .3f + .4f * f * f,
                                .1f + .2f * f * f,
                                .2f * f);
                    }
                }
            }
        }
    }

    /** The citadel's core, and the beams that feed its shield. */
    private void drawCore(World w, Body b) {
        if (b.kind == Body.CORE && b.guarded) { // Behind its shield, which the turrets feed
            float s = 62 + 3 * (float) Math.sin(w.time * 2.6f);
            glow.sprite(b.pos.x, b.pos.y, b.pos.z, s, .25f, .6f, 1.3f, -1f);
            glow.sprite(b.pos.x, b.pos.y, b.pos.z, s * 1.1f, .12f, .3f, .8f, .6f);
            for (Body t : w.bodies) {
                if (t.kind == Body.TURRET && t.parent < 0 && t.alive) {
                    for (int k = 0; k < 22; k++) {
                        float f = (k + (w.time * 1.5f) % 1) / 22;
                        glow.sprite(
                                t.pos.x + (b.pos.x - t.pos.x) * f,
                                t.pos.y + 8 + (b.pos.y - t.pos.y - 8) * f,
                                t.pos.z + (b.pos.z - t.pos.z) * f,
                                5,
                                .2f,
                                .5f,
                                1.3f,
                                .5f);
                    }
                }
            }
        } else if (b.kind == Body.CORE) {
            glow.sprite(b.pos.x, b.pos.y, b.pos.z, b.radius * 3f, 1.2f, .5f, .15f, .8f);
        }
    }

    /** The flags of Capture the Flag, and where they belong. */
    private void drawFlags(World w) {
        for (int f = 0; f < 2; f++) {
            float r = f == 0 ? .3f : 1.4f, g = f == 0 ? .6f : .3f, b = f == 0 ? 1.5f : .25f;
            V3 q = w.flags.pos[f];
            glow.sprite(q.x, q.y, q.z, 16, r, g, b, 1);
            glow.sprite(q.x, q.y, q.z, 28, r, g, b, -.9f);
            if (w.flags.base[f].dist(q) > 1) {
                V3 q2 = w.flags.base[f];
                glow.sprite(q2.x, q2.y, q2.z, 26, r * .6f, g * .6f, b * .6f, -.7f);
            }
        }
    }

    /** The hill: a cage of hoops in the color of whoever holds it. */
    private void drawHill(World w) {
        float r = .75f, g = .8f, b = .9f;
        if (w.hill.owner == 0) {
            r = .2f;
            g = .55f;
            b = 1.4f;
        } else if (w.hill.owner == 1) {
            r = 1.4f;
            g = .25f;
            b = .18f;
        } else if (w.hill.owner == 2) {
            r = 1.4f;
            g = .85f;
            b = .2f;
        }
        V3 c = w.hill.pos, x = new V3(1, 0, 0), y = new V3(0, 1, 0), z = new V3(0, 0, 1);
        float t = fxClock * .15f, R = Hill.RADIUS, cs = (float) Math.cos(t), sn = (float) Math.sin(t);
        V3 u = new V3(cs, 0, sn), v = new V3(-sn, 0, cs);
        glow.ring(c.x, c.y, c.z, x, z, R, 1.6f, r, g, b, .9f, 40);
        glow.ring(c.x, c.y, c.z, u, y, R, 1.1f, r, g, b, .55f, 40);
        glow.ring(c.x, c.y, c.z, v, y, R, 1.1f, r, g, b, .55f, 40);
        for (int s = -1; s <= 1; s += 2) {
            glow.ring(c.x, c.y + s * R * .7f, c.z, x, z, R * .714f, 1f, r, g, b, .45f, 32);
        }
        glow.sprite(c.x, c.y, c.z, 9, r, g, b, .9f);
    }
}
