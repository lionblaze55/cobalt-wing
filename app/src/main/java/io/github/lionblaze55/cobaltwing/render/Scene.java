package io.github.lionblaze55.cobaltwing.render;

import static android.opengl.GLES30.*;

import java.util.ArrayList;
import java.util.Random;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.core.World.Body;
import io.github.lionblaze55.cobaltwing.core.World.Bolt;
import io.github.lionblaze55.cobaltwing.core.World.Event;
import io.github.lionblaze55.cobaltwing.core.World.Missile;
import io.github.lionblaze55.cobaltwing.core.World.Rock;
import io.github.lionblaze55.cobaltwing.core.World.Ship;

/** Draws the 3D world. Must be created on the GL thread; rebuild it if the GL context is lost. */
public final class Scene {
    private final int litP, unlitP, glowP;
    private final int uLitVP, uLitM, uSun, uSunCol, uAmb, uCam, uFogCol, uFog, uTint, uFlash, uRim, uUnlitVP, uGlowVP, uHull, uGrain;
    private float frameDt;
    private final Gfx.Batch glow;
    private final Gfx.Mesh[][] shipMesh = new Gfx.Mesh[11][2 * Data.PAINTS.length];
    private final Gfx.Mesh[] rockMesh = new Gfx.Mesh[4], yardMesh = new Gfx.Mesh[3];
    private final Gfx.Mesh[] bodyMesh = new Gfx.Mesh[9];
    private Capital.Slice[][] capitalMesh; private Gfx.Mesh gunMesh; private final Gfx.Mesh[] fortMesh = new Gfx.Mesh[2];
    /** Building the dreadnought takes a moment, so it is done beside the game, long before one shows up. */
    private final java.util.concurrent.FutureTask<Capital.Slice[][]> capitalJob = new java.util.concurrent.FutureTask<>(Capital::slices);
    private final float[] gunYaw = new float[64];
    private Gfx.Mesh skyMesh, starMesh, terrainMesh;
    public final Planets planets;
    private World loaded; private int loadedEnv = -1;

    public final float[] view = new float[16], proj = new float[16], vp = new float[16];
    private final float[] skyVP = new float[16], skyView = new float[16], m4 = new float[16];
    public final V3 camPos = new V3(), camRight = new V3(1, 0, 0), camUp = new V3(0, 1, 0), camFwd = new V3(0, 0, -1);
    private final Quat camRot = new Quat();
    private float shake;
    private int viewerId = -1;
    private boolean inCockpit;
    private float aspect = 2, fovDeg = DEFAULT_FOV;
    private final float[] cockpitProj = new float[16], cockpitVP = new float[16];
    private final Gfx.Mesh[][] cockpitMesh = new Gfx.Mesh[2][2 * Data.PAINTS.length];
    private final V3 eye = new V3();
    public float lightning;
    private int lastEvent;
    private final float[] rockTint = {.5f, .46f, .42f};

    private static final class P { float x, y, z, vx, vy, vz, life, max, size, grow, r, g, b; boolean ring; }
    private final ArrayList<P> parts = new ArrayList<>();
    private final Random rng = new Random(77);
    /** Filled each frame with events the audio and HUD should react to. */
    public final ArrayList<Event> freshEvents = new ArrayList<>();

    public Scene() {
        litP = Gfx.program(Gfx.LIT_VS, Gfx.LIT_FS);
        unlitP = Gfx.program(Gfx.UNLIT_VS, Gfx.UNLIT_FS);
        glowP = Gfx.program(Gfx.GLOW_VS, Gfx.GLOW_FS);
        uLitVP = glGetUniformLocation(litP, "uVP"); uLitM = glGetUniformLocation(litP, "uM");
        uSun = glGetUniformLocation(litP, "uSun"); uSunCol = glGetUniformLocation(litP, "uSunCol");
        uAmb = glGetUniformLocation(litP, "uAmb"); uCam = glGetUniformLocation(litP, "uCam");
        uFogCol = glGetUniformLocation(litP, "uFogCol"); uFog = glGetUniformLocation(litP, "uFog");
        uTint = glGetUniformLocation(litP, "uTint"); uFlash = glGetUniformLocation(litP, "uFlash"); uRim = glGetUniformLocation(litP, "uRim");
        uUnlitVP = glGetUniformLocation(unlitP, "uVP"); uGlowVP = glGetUniformLocation(glowP, "uVP");
        planets = new Planets();
        glow = new Gfx.Batch(48000, new int[]{3, 2, 4});
        for (int i = 0; i < 4; i++) rockMesh[i] = Meshes.rock(100 + i, 1, 1, 1);
        for (int i = 0; i < 3; i++) yardMesh[i] = Structures.yard(i);
        bodyMesh[World.B_GENERATOR] = Structures.generator(); bodyMesh[World.B_TRANSPORT] = Structures.freighter(); bodyMesh[World.B_FRIGATE] = Structures.frigate();
        bodyMesh[World.B_CORE] = Capital.reactor();
        bodyMesh[World.B_ENGINE] = Capital.engine(); bodyMesh[World.B_REACTOR] = Capital.reactor(); gunMesh = Capital.gun();
        bodyMesh[World.B_TURRET] = gunMesh; uHull = glGetUniformLocation(litP, "uHull"); uGrain = glGetUniformLocation(litP, "uGrain");
        Thread t = new Thread(capitalJob, "dreadnought"); t.setDaemon(true); t.setPriority(Thread.MIN_PRIORITY + 1); t.start();
    }

    public Gfx.Mesh shipMesh(int shape, int team, int paint) {
        int k = paint * 2 + team;
        if (shipMesh[shape][k] == null) shipMesh[shape][k] = Ships.build(shape, team, Data.PAINTS[paint]);
        return shipMesh[shape][k];
    }

    /** Prepare backdrop meshes for an environment. Heavy only when the environment changes. */
    public void loadEnv(int envIndex, World w) {
        if (envIndex != loadedEnv) {
            Data.Env e = Data.ENVS[envIndex];
            if (skyMesh != null) skyMesh.free();
            if (starMesh != null) starMesh.free();
            skyMesh = Meshes.sky(e, 300 + envIndex);
            starMesh = e.ground || e.fog > .002f ? null : Meshes.stars(50 + envIndex, 1400);
            planets.load(e.planet, new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm());
            loadedEnv = envIndex;
            switch (envIndex) {
                case Data.E_RINGS: rockTint[0] = .72f; rockTint[1] = .72f; rockTint[2] = .78f; break;
                case Data.E_NEBULA: rockTint[0] = .46f; rockTint[1] = .30f; rockTint[2] = .50f; break;
                case Data.E_CITADEL: rockTint[0] = .36f; rockTint[1] = .24f; rockTint[2] = .26f; break;
                default: rockTint[0] = .50f; rockTint[1] = .45f; rockTint[2] = .40f;
            }
        }
        if (w != loaded) {
            loaded = w;
            if (terrainMesh != null) { terrainMesh.free(); terrainMesh = null; }
            if (w != null && w.env.ground) terrainMesh = Meshes.terrain(w);
            parts.clear();
            lastEvent = 0;
        }
    }

    // ---- Camera ---------------------------------------------------------------------------
    public static final float DEFAULT_FOV = 58;

    public void setProjection(int wPx, int hPx) {
        aspect = wPx / (float) Math.max(1, hPx); planets.pxW = wPx; planets.pxH = hPx;
        setFov(fovDeg);
    }

    /** Vertical field of view in degrees. */
    public void setFov(float degrees) {
        fovDeg = degrees;
        float rad = (float) Math.toRadians(degrees);
        Gfx.perspective(proj, rad, aspect, 2f, 9000f);
        Gfx.perspective(cockpitProj, rad, aspect, .04f, 40f); // A near plane far closer than the world's.
    }

    public void snapCamera(Ship s) { camRot.set(s.rot); }

    /** Chase camera with a little lag. cockpit=true sits at the nose instead. */
    public void chase(Ship s, float dt, boolean cockpit) {
        viewerId = s.id;
        inCockpit = cockpit;
        fxClock += dt; frameDt = dt;
        camRot.nlerp(s.rot, cockpit ? 1 : 1 - (float) Math.exp(-dt * 7));
        float roll = rollPhase(s.id);
        if (cockpit && roll >= 0) camRot.set(camRot.mul(Quat.axis(0, 0, 1, -spinDir[s.id] * .3f * (float) Math.sin(Math.PI * roll)))); // From inside, a roll is a quick tilt and back.
        camFwd.set(camRot.forward()); camUp.set(camRot.up()); camRight.set(camRot.right());
        V3 p = cockpit ? s.pos.plus(s.rot.rot(0, .8f, -3)) : s.pos.minus(camFwd.times(27)).plus(camUp.times(5.5f));
        eye.set(p);
        shake *= Math.exp(-dt * 7);
        if (shake > .02f) {
            p.addScaled(camRight, (rng.nextFloat() - .5f) * shake * 3);
            p.addScaled(camUp, (rng.nextFloat() - .5f) * shake * 3);
        }
        camPos.set(p);
        updateVP();
    }

    public void lookAt(V3 pos, V3 target) {
        inCockpit = false;
        camPos.set(pos);
        camFwd.set(target.minus(pos).norm());
        camRight.set(camFwd.cross(new V3(0, 1, 0)).norm());
        camUp.set(camRight.cross(camFwd));
        updateVP();
    }

    private void updateVP() {
        Gfx.view(view, camPos, camRight, camUp, camFwd);
        Gfx.mul(vp, proj, view);
        System.arraycopy(view, 0, skyView, 0, 16);
        skyView[12] = 0; skyView[13] = 0; skyView[14] = 0;
        Gfx.mul(skyVP, proj, skyView);
    }

    /** World point to normalized screen coordinates. Returns {sx 0..1, sy 0..1, depth}. depth<0 is behind. */
    public float[] project(V3 p) {
        float x = vp[0] * p.x + vp[4] * p.y + vp[8] * p.z + vp[12];
        float y = vp[1] * p.x + vp[5] * p.y + vp[9] * p.z + vp[13];
        float w = vp[3] * p.x + vp[7] * p.y + vp[11] * p.z + vp[15];
        if (Math.abs(w) < 1e-4f) w = 1e-4f;
        return new float[]{(x / w + 1) / 2, 1 - (y / w + 1) / 2, w};
    }

    public void addShake(float s) { shake = Math.min(1.5f, shake + s); }

    // ---- Events -> effects ----------------------------------------------------------------
    public void consumeEvents(World w, int myShip) {
        freshEvents.clear();
        for (int i = 0; i < w.events.size(); i++) {
            Event e = w.events.get(i);
            if (e.seq <= lastEvent) continue;
            lastEvent = e.seq;
            freshEvents.add(e);
            switch (e.type) {
                case World.EV_BOOM: explosion(e.x, e.y, e.z, e.vx, e.vy, e.vz, e.b); if (camPos.dist(new V3(e.x, e.y, e.z)) < 500) addShake(.6f); break;
                case World.EV_HIT:
                    spark(e.x, e.y, e.z, 6);
                    if (e.a == 2 && e.b == myShip) addShake(.5f);
                    if (e.a == 5) { // Two ships ram: both throw sparks, so this comes twice.
                        spark(e.x, e.y, e.z, 40); P f = part(e.x, e.y, e.z, 20, .35f, 1.6f, 1.1f, .6f); f.grow = 110;
                        if (e.b == myShip) addShake(1.6f);
                    }
                    if (e.a == 4) { spark(e.x, e.y, e.z, 30); P f = part(e.x, e.y, e.z, 14, .3f, 1.5f, .9f, .4f); f.grow = 60; if (e.b == myShip) addShake(1.2f); } // A crash
                    break;
                case World.EV_FLARE:
                    if (e.a >= 0 && e.a < spinT.length) { spinT[e.a] = World.ROLL_TIME; spinDir[e.a] = e.b == 1 ? 1 : -1; }
                    for (int k = 0; k < 5; k++) {
                        P p = part(e.x, e.y, e.z, 7, 1.6f, 1.2f, .75f, .3f);
                        p.vx = (rng.nextFloat() - .5f) * 90; p.vy = (rng.nextFloat() - .5f) * 90; p.vz = (rng.nextFloat() - .5f) * 90; p.life = p.max = 1.5f;
                    }
                    break;
                case World.EV_LIGHTNING: lightning = 1; break;
                default:
            }
        }
    }

    private P part(float x, float y, float z, float size, float life, float r, float g, float b) {
        P p = new P();
        p.x = x; p.y = y; p.z = z; p.size = size; p.life = p.max = life; p.r = r; p.g = g; p.b = b;
        if (parts.size() > 1500) parts.remove(0);
        parts.add(p);
        return p;
    }

    private void spark(float x, float y, float z, int n) {
        P f = part(x, y, z, 7, .18f, 1.2f, 1f, .7f); f.grow = 20;
        for (int i = 0; i < n; i++) {
            P p = part(x, y, z, 1.8f, .25f + rng.nextFloat() * .3f, 1.3f, .9f, .5f);
            p.vx = (rng.nextFloat() - .5f) * 110; p.vy = (rng.nextFloat() - .5f) * 110; p.vz = (rng.nextFloat() - .5f) * 110;
        }
    }

    private void explosion(float x, float y, float z, float vx, float vy, float vz, int sizeByte) {
        float s = Math.max(10, sizeByte) / 40f;
        P flash = part(x, y, z, 42 * s, .28f, 1.5f, 1.25f, 1f); flash.grow = 120 * s;
        for (int i = 0; i < 16; i++) {
            P p = part(x, y, z, (10 + rng.nextFloat() * 12) * s, .55f + rng.nextFloat() * .7f, 1.25f, .55f + rng.nextFloat() * .3f, .14f);
            float k = 34 * s;
            p.vx = vx * .4f + (rng.nextFloat() - .5f) * k; p.vy = vy * .4f + (rng.nextFloat() - .5f) * k; p.vz = vz * .4f + (rng.nextFloat() - .5f) * k;
            p.grow = 16 * s;
        }
        for (int i = 0; i < 26; i++) {
            P p = part(x, y, z, 1.6f + rng.nextFloat() * 1.8f, .5f + rng.nextFloat(), 1.4f, .95f, .5f);
            float k = 170 * s;
            p.vx = vx * .6f + (rng.nextFloat() - .5f) * k; p.vy = vy * .6f + (rng.nextFloat() - .5f) * k; p.vz = vz * .6f + (rng.nextFloat() - .5f) * k;
        }
        P ring = part(x, y, z, 12 * s, .65f, .8f, .9f, 1.25f); ring.grow = 150 * s; ring.ring = true;
    }

    public void stepParticles(float dt) {
        for (int i = parts.size() - 1; i >= 0; i--) {
            P p = parts.get(i);
            p.life -= dt;
            if (p.life <= 0) { int l = parts.size() - 1; parts.set(i, parts.get(l)); parts.remove(l); continue; }
            p.x += p.vx * dt; p.y += p.vy * dt; p.z += p.vz * dt; p.size += p.grow * dt;
        }
        if (lightning > 0) lightning = Math.max(0, lightning - dt * 2.6f);
        for (int i = 0; i < spinT.length; i++) if (spinT[i] > 0) spinT[i] -= dt;
    }

    private float trailAcc;
    public void emitTrails(World w, float dt) {
        trailAcc += dt;
        if (trailAcc < 1 / 30f) return;
        trailAcc = 0;
        for (Missile m : w.missiles) {
            // Several puffs per step, close enough together to join up into one trail.
            float size = m.kind == Data.SEC_TORPEDO ? 3.2f : 2.1f;
            int n = Math.max(1, Math.min(8, Math.round(m.vel.len() / 30f / (size * .7f))));
            for (int i = 0; i < n; i++) {
                float back = i / (30f * n);
                P p = part(m.pos.x - m.vel.x * back, m.pos.y - m.vel.y * back, m.pos.z - m.vel.z * back, size, .7f, .26f, .22f, .22f);
                p.life -= back; p.grow = 3;
            }
        }
        for (Ship s : w.ships) {
            if (!s.alive || s.hull > s.st.hull * .3f) continue;
            // Burning: a thin line of embers, dim enough that a row of them in front of the chase camera
            // doesn't white out the view.
            for (int i = 0; i < 2; i++) {
                float t = i / 60f;
                P p = part(s.pos.x - s.vel.x * t, s.pos.y - s.vel.y * t, s.pos.z - s.vel.z * t, 1.3f, .45f, .34f, .17f, .05f); p.grow = 1.6f; p.life -= t;
            }
        }
    }

    // ---- Glow helpers ---------------------------------------------------------------------
    private void corner(float x, float y, float z, float u, float v, float r, float g, float b, float a) {
        float[] d = glow.data; int n = glow.n;
        d[n] = x; d[n + 1] = y; d[n + 2] = z; d[n + 3] = u; d[n + 4] = v; d[n + 5] = r; d[n + 6] = g; d[n + 7] = b; d[n + 8] = a;
        glow.n = n + 9;
    }

    /** Camera-facing soft sprite. a<0 draws a thin ring instead of a soft disc. */
    public void sprite(float x, float y, float z, float size, float r, float g, float b, float a) {
        if (!glow.room(6)) return;
        float rx = camRight.x * size, ry = camRight.y * size, rz = camRight.z * size;
        float ux = camUp.x * size, uy = camUp.y * size, uz = camUp.z * size;
        corner(x - rx - ux, y - ry - uy, z - rz - uz, -1, -1, r, g, b, a);
        corner(x + rx - ux, y + ry - uy, z + rz - uz, 1, -1, r, g, b, a);
        corner(x + rx + ux, y + ry + uy, z + rz + uz, 1, 1, r, g, b, a);
        corner(x - rx - ux, y - ry - uy, z - rz - uz, -1, -1, r, g, b, a);
        corner(x + rx + ux, y + ry + uy, z + rz + uz, 1, 1, r, g, b, a);
        corner(x - rx + ux, y - ry + uy, z - rz + uz, -1, 1, r, g, b, a);
    }

    private float fxClock;

    // Barrel rolls. The simulation only slides the ship sideways; the spin is drawn here, started by the event.
    private final float[] spinT = new float[64], spinDir = new float[64];

    /** How far through its roll a ship is, from 0 to 1, or -1 when it is not rolling. */
    private float rollPhase(int id) { return id >= 0 && id < spinT.length && spinT[id] > 0 ? 1 - spinT[id] / World.ROLL_TIME : -1; }

    /** A ship's attitude as drawn: its real one, plus one full turn about the nose during a barrel roll. */
    private Quat drawnRot(Ship s) {
        float p = rollPhase(s.id);
        if (p < 0) return s.rot;
        float ease = p * p * (3 - 2 * p);
        return s.rot.mul(Quat.axis(0, 0, 1, -spinDir[s.id] * 6.2832f * ease));
    }

    /**
     * Rings of energy stream back from every engine, shrinking as they go. More throttle makes the trail
     * longer and brighter and the rings faster.
     */
    private void exhaust(Ship s) {
        Quat q = drawnRot(s);
        V3 back = q.forward().times(-1), right = q.right(), up = q.up();
        boolean enemy = s.team == 1;
        float r = enemy ? 1.2f : .18f, g = enemy ? .30f : .62f, b = enemy ? .12f : 1.3f;
        float far = s.pos.dist(camPos), power = s.boosting ? 1.7f : .2f + s.throttle * .8f;
        int sides = far > 420 ? 0 : far > 150 ? 8 : 16; // Distant ships only get the glow.
        for (float[] n : Ships.NOZZLES[Data.SHIPS[s.loadout.ship].shape]) {
            float ox = s.pos.x + right.x * n[0] + up.x * n[1] + back.x * n[2], oy = s.pos.y + right.y * n[0] + up.y * n[1] + back.y * n[2], oz = s.pos.z + right.z * n[0] + up.z * n[1] + back.z * n[2];
            sprite(ox, oy, oz, n[3] * (1.3f + .6f * power) + far * .005f, r, g, b, .12f + .16f * power);
            if (sides == 0) continue;
            float gap = n[3] * 2.1f, length = n[3] * (2.2f + 9 * power);
            float flow = fxClock * (1.5f + 3.5f * power) + s.id * .37f; flow -= (float) Math.floor(flow);
            for (int i = 0; (i + flow) * gap < length; i++) {
                float d = (i + flow) * gap, k = d / length, fade = (1 - k) * (1 - k), hot = fade * fade;
                float radius = n[3] * (1.05f - .78f * k) * (1 + .07f * (float) Math.sin(fxClock * 11 - i * 1.7f)), a = fade * Math.min(1, d / (gap * .35f)) * (.45f + .55f * power);
                ring(ox + back.x * d, oy + back.y * d, oz + back.z * d, right, up, radius, n[3] * .17f, r + hot * .7f, g + hot * .6f, b + hot * .2f, a, sides);
            }
        }
    }

    /** A glowing hoop around the axes ax and ay. Each piece faces the camera, so it shows from any side. */
    private void ring(float cx, float cy, float cz, V3 ax, V3 ay, float rad, float w, float r, float g, float b, float al, int sides) {
        if (!glow.room(sides * 6)) return;
        float px = cx + ax.x * rad, py = cy + ax.y * rad, pz = cz + ax.z * rad;
        for (int j = 1; j <= sides; j++) {
            double t = j * 2 * Math.PI / sides;
            float c = (float) Math.cos(t) * rad, sn = (float) Math.sin(t) * rad;
            float qx = cx + ax.x * c + ay.x * sn, qy = cy + ax.y * c + ay.y * sn, qz = cz + ax.z * c + ay.z * sn;
            // Sideways is at right angles to both the piece and the line of sight. The ends overlap a little to hide the joints.
            float dx = qx - px, dy = qy - py, dz = qz - pz, vx = camPos.x - px, vy = camPos.y - py, vz = camPos.z - pz;
            float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx;
            float l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
            if (l > 1e-6f) {
                sx *= w / l; sy *= w / l; sz *= w / l;
                float ex = dx * .12f, ey = dy * .12f, ez = dz * .12f;
                float x0 = px - ex, y0 = py - ey, z0 = pz - ez, x1 = qx + ex, y1 = qy + ey, z1 = qz + ez;
                corner(x0 - sx, y0 - sy, z0 - sz, 0, -1, r, g, b, al); corner(x1 - sx, y1 - sy, z1 - sz, 0, -1, r, g, b, al); corner(x1 + sx, y1 + sy, z1 + sz, 0, 1, r, g, b, al);
                corner(x0 - sx, y0 - sy, z0 - sz, 0, -1, r, g, b, al); corner(x1 + sx, y1 + sy, z1 + sz, 0, 1, r, g, b, al); corner(x0 + sx, y0 + sy, z0 + sz, 0, 1, r, g, b, al);
            }
            px = qx; py = qy; pz = qz;
        }
    }

    /** Glowing beam from a to b, facing the camera. */
    private void beam(V3 a, V3 b, float w, float r, float g, float bl, float al) {
        if (!glow.room(6)) return;
        // Sideways: at right angles to the beam and the line of sight. Plain numbers, since there are hundreds of these a frame.
        float dx = b.x - a.x, dy = b.y - a.y, dz = b.z - a.z, vx = camPos.x - a.x, vy = camPos.y - a.y, vz = camPos.z - a.z;
        float sx = dy * vz - dz * vy, sy = dz * vx - dx * vz, sz = dx * vy - dy * vx, l = (float) Math.sqrt(sx * sx + sy * sy + sz * sz);
        if (l < 1e-6f) { sx = 0; sy = 0; sz = -w; } else { sx = sx / l * w; sy = sy / l * w; sz = sz / l * w; }
        // uv.y runs across the beam, uv.x stays near 0 so the falloff is purely sideways.
        corner(a.x - sx, a.y - sy, a.z - sz, 0, -1, r, g, bl, al);
        corner(b.x - sx, b.y - sy, b.z - sz, 0, -1, r, g, bl, al);
        corner(b.x + sx, b.y + sy, b.z + sz, 0, 1, r, g, bl, al);
        corner(a.x - sx, a.y - sy, a.z - sz, 0, -1, r, g, bl, al);
        corner(b.x + sx, b.y + sy, b.z + sz, 0, 1, r, g, bl, al);
        corner(a.x + sx, a.y + sy, a.z + sz, 0, 1, r, g, bl, al);
    }

    // ---- Drawing --------------------------------------------------------------------------
    private void litState(Data.Env e) {
        glUseProgram(litP);
        glUniformMatrix4fv(uLitVP, 1, false, vp, 0);
        V3 sd = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        glUniform3f(uSun, sd.x, sd.y, sd.z);
        float l = 1 + lightning * 1.6f;
        glUniform3f(uSunCol, e.sun[0] * l, e.sun[1] * l, e.sun[2] * l);
        if (e.ground) glUniform3f(uAmb, .42f, .30f, .22f);
        else if (e.fog > 0) glUniform3f(uAmb, .24f + e.fogCol[0] * .4f, .22f + e.fogCol[1] * .4f, .26f + e.fogCol[2] * .4f);
        else glUniform3f(uAmb, .16f + e.skyA[0] * .35f, .17f + e.skyA[1] * .35f, .22f + e.skyA[2] * .35f);
        glUniform3f(uCam, camPos.x, camPos.y, camPos.z);
        glUniform3f(uFogCol, e.fogCol[0] + lightning * .3f, e.fogCol[1] + lightning * .35f, e.fogCol[2] + lightning * .45f);
        glUniform1f(uFog, e.fog); glUniform1f(uHull, 0);
        glUniform3f(uRim, 0, 0, 0);
        glUniform3f(uFlash, 0, 0, 0);
        glUniform3f(uTint, 1, 1, 1);
    }

    private void drawMesh(Gfx.Mesh m, Quat rot, V3 pos, float scale) {
        rot.toMat4(m4, pos, scale);
        glUniformMatrix4fv(uLitM, 1, false, m4, 0);
        m.draw();
    }

    private boolean visible(V3 p, float r) {
        float dx = p.x - camPos.x, dy = p.y - camPos.y, dz = p.z - camPos.z, z = dx * camFwd.x + dy * camFwd.y + dz * camFwd.z;
        if (z < -r || dx * dx + dy * dy + dz * dz > 4000f * 4000f) return false;
        float x = dx * camRight.x + dy * camRight.y + dz * camRight.z;
        return x * x < (z + r * 2) * (z + r * 2) * 4f + r * r * 4;
    }

    public void drawBackdrop(Data.Env e) { drawBackdrop(e, true); }
    public void drawBackdrop(Data.Env e, boolean planet) {
        glClearColor(e.fogCol[0], e.fogCol[1], e.fogCol[2], 1);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
        glDisable(GL_DEPTH_TEST);
        glDepthMask(false);
        glDisable(GL_CULL_FACE);
        glDisable(GL_BLEND);
        glUseProgram(unlitP);
        glUniformMatrix4fv(uUnlitVP, 1, false, skyVP, 0);
        skyMesh.draw();
        if (starMesh != null) { glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE); starMesh.draw(); glDisable(GL_BLEND); }
        V3 sd = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        if (planet) planets.drawSky(skyVP);
        // Sun disc and glare, placed relative to the camera so they sit at infinity.
        glUseProgram(glowP);
        glUniformMatrix4fv(uGlowVP, 1, false, vp, 0);
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE);
        V3 sp = camPos.plus(sd.times(3000));
        if (!e.ground) {
            sprite(sp.x, sp.y, sp.z, 900, e.sun[0] * .55f, e.sun[1] * .5f, e.sun[2] * .42f, 1);
            sprite(sp.x, sp.y, sp.z, 240, 1.3f, 1.25f, 1.1f, 1);
        } else {
            sprite(sp.x, sp.y, sp.z, 1100, .9f, .62f, .32f, .55f);
            sprite(sp.x, sp.y, sp.z, 230, 1.3f, 1.05f, .7f, 1);
        }
        glow.flush();
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
    }

    public void drawWorld(World w) {
        Data.Env e = w.env;
        glEnable(GL_DEPTH_TEST);
        glDepthMask(true);
        glEnable(GL_CULL_FACE);
        glCullFace(GL_BACK);
        litState(e);
        if (terrainMesh != null) { glUniform3f(uTint, 1, 1, 1); m4Identity(); glUniformMatrix4fv(uLitM, 1, false, m4, 0); terrainMesh.draw(); }
        glUniform3f(uTint, rockTint[0], rockTint[1], rockTint[2]);
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            if (!visible(r.pos, r.radius)) continue;
            if (r.kind == 0) drawMesh(rockMesh[r.shape], r.rot, r.pos, r.radius);
        }
        glUniform3f(uTint, 1, 1, 1);
        for (int i = 0; i < w.rocks.size(); i++) {
            Rock r = w.rocks.get(i);
            glUniform1f(uHull, 1);
            if (r.kind != 1 || !visible(r.pos, r.radius * 2)) continue;
            float size = r.radius * io.github.lionblaze55.cobaltwing.core.Hulls.YARD_SCALE; glUniform1f(uGrain, size / Structures.UNIT);
            drawMesh(yardMesh[r.shape], r.rot, r.pos, size);
        }
        glUniform1f(uHull, 0);
        for (int i = 0; i < w.bodies.size(); i++) {
            Body b = w.bodies.get(i);
            if (b.kind == World.B_CAPITAL) { drawCapital(b); continue; }
            if (!b.alive || !visible(b.pos, b.radius * 2)) continue;
            boolean onHull = b.parent >= 0; V3 at = b.pos;
            if (onHull) { Body h = w.bodies.get(b.parent); if (h.arriveT > 0) at = b.pos.plus(arriving(h)); }
            float hurt = b.destructible() && b.maxHp > 0 ? 1 - b.hp / b.maxHp : 0;
            glUniform3f(uFlash, hurt * .08f, 0, 0);
            if (onHull && b.kind == World.B_TURRET) drawMesh(gunMesh, gunRot(w, b, i), at, b.radius);
            else if (b.kind == World.B_TURRET) drawMesh(gunMesh, Quat.axis(0, 1, 0, aimYaw(w, b, i)), at, b.radius);
            else if (b.kind == World.B_CORE || b.kind == World.B_ENGINE || b.kind == World.B_REACTOR) drawMesh(bodyMesh[b.kind], b.rot, at, b.radius);
            else { // Built to scale
                Gfx.Mesh m = bodyMesh[b.kind];
                if (b.kind == World.B_HULL) { int big = b.radius > 100 ? 1 : 0; if (fortMesh[big] == null) fortMesh[big] = Structures.fortress(b.radius / Structures.UNIT, big == 1); m = fortMesh[big]; }
                glUniform1f(uHull, 1); glUniform1f(uGrain, 1);
                drawMesh(m, b.rot, at, Structures.UNIT);
                glUniform1f(uHull, 0);
            }
        }
        glUniform3f(uFlash, 0, 0, 0);
        for (int i = 0; i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            if (!s.alive || !s.active || !visible(s.pos, 12)) continue;
            if (s.cloaked() && s.id != viewerId) continue; // You can always see your own ship.
            if (inCockpit && s.id == viewerId) continue; // You are sitting inside it.
            if (s.hitFlash > 0) { float f = Math.max(0, s.hitFlash) * .55f; glUniform3f(uFlash, f * .3f, f * .6f, f); }
            if (s.team == 0) glUniform3f(uRim, .015f, .07f, .18f); else glUniform3f(uRim, .18f, .04f, .02f); // A team-colored edge light.
            drawMesh(shipMesh(Data.SHIPS[s.loadout.ship].shape, s.team, s.loadout.paint), drawnRot(s), s.pos, 1f);
            if (s.hitFlash > 0) glUniform3f(uFlash, 0, 0, 0);
        }
        glDisable(GL_CULL_FACE);
    }

    private static final float WRECK_TIME = 16;

    /** A whole dreadnought, or its two halves drifting apart for a while after the reactor goes. */
    private void drawCapital(Body b) {
        if (!b.alive && b.deadT > WRECK_TIME || !visible(b.pos, 290 * World.CAP_SCALE + (b.arriveT > 0 ? 4000 : 0))) return;
        if (capitalMesh == null) try { capitalMesh = capitalJob.get(); } catch (Exception e) { throw new RuntimeException(e); }
        glUniform1f(uHull, 1); glUniform1f(uGrain, 1);
        V3 from = b.arriveT > 0 ? b.pos.plus(arriving(b)) : b.pos;
        for (int i = 0; i < 2; i++) {
            if (b.alive) {
                if (b.dyingT >= 0) { float f = .05f + .05f * (float) Math.sin(fxClock * 23 + i * 2); glUniform3f(uFlash, f * 2, f * .7f, f * .2f); }
                drawHalf(i, b.rot, from);
                continue;
            }
            float t = b.deadT, s = i == 0 ? -1 : 1, burn = Math.max(0, 1 - t / 5) * .25f, dark = Math.max(.12f, 1 - t / WRECK_TIME);
            glUniform3f(uTint, dark, dark, dark); glUniform3f(uFlash, burn, burn * .4f, burn * .1f);
            Quat q = b.rot.mul(Quat.axis(1, 0, 0, s * .022f * t)).mul(Quat.axis(0, 0, 1, s * .03f * t));
            glUniform1f(uHull, Math.max(0, 1 - t * .7f)); // The lights go out.
            drawHalf(i, q, wreckAt(b, i));
        }
        glUniform1f(uHull, 0);
        glUniform3f(uTint, 1, 1, 1); glUniform3f(uFlash, 0, 0, 0);
    }
    private void drawHalf(int half, Quat rot, V3 pos) {
        final float S = World.CAP_SCALE;
        rot.toMat4(m4, pos, S);
        glUniformMatrix4fv(uLitM, 1, false, m4, 0);
        for (Capital.Slice s : capitalMesh[half]) if (visible(pos.plus(rot.rot(s.x * S, s.y * S, s.z * S)), s.r * S)) s.draw();
    }
    /** A dreadnought comes out of its jump from far astern, braking hard. This is how far it still has to go. */
    private static V3 arriving(Body h) { float t = Math.max(0, h.arriveT / World.ARRIVE); return h.rot.forward().times(-3200 * t * t * t); }

    /** The hull's guns follow the closest ship they could shoot at. */
    private Quat gunRot(World w, Body b, int slot) {
        Body h = w.bodies.get(b.parent); boolean under = b.local.y < -20;
        Quat base = under ? h.rot.mul(Quat.axis(0, 0, 1, (float) Math.PI)) : h.rot;
        return base.mul(Quat.axis(0, 1, 0, aimYaw(w, b, slot)));
    }
    private float aimYaw(World w, Body b, int slot) {
        Body h = b.parent >= 0 ? w.bodies.get(b.parent) : null; boolean under = h != null && b.local.y < -20;
        Ship best = null; float bd = 900 * 900;
        for (int i = 0; i < w.ships.size(); i++) { Ship s = w.ships.get(i); if (!s.alive || !s.active || s.team == b.team || s.cloaked()) continue; float d = s.pos.dist2(b.pos); if (d < bd) { bd = d; best = s; } }
        float want = 0;
        if (best != null && (h == null || h.alive && h.dyingT < 0)) { V3 q = best.pos.minus(b.pos); if (h != null) q = h.rot.conj().rot(q); want = (float) Math.atan2(under ? q.x : -q.x, -q.z); }
        slot &= 63;
        float turn = want - gunYaw[slot]; turn -= (float) (Math.round(turn / (2 * Math.PI)) * 2 * Math.PI);
        gunYaw[slot] += turn * Math.min(1, frameDt * 3);
        return gunYaw[slot];
    }
    private static V3 wreckAt(Body b, int half) { float t = Math.min(b.deadT, 40); return b.pos.plus(b.rot.rot(0, -t * 4, (half == 0 ? -1 : 1) * t * 13)); }

    private void capitalGlow(World w, Body b) {
        if (!b.alive) {
            if (b.deadT > WRECK_TIME) return;
            float a = 1 - b.deadT / WRECK_TIME;
            for (int i = 0; i < 2; i++) { V3 p = wreckAt(b, i); for (int k = -1; k <= 1; k++) { V3 q = p.plus(b.rot.rot(k * 55, -30, 0)); sprite(q.x, q.y, q.z, 65 + 17 * (float) Math.sin(fxClock * 7 + k * 2 + i), 1.3f * a, .5f * a, .12f * a, .8f); } }
            return;
        }
        if (b.arriveT > 0) { // The flash it arrives in
            float t = b.arriveT / World.ARRIVE; V3 p = b.pos.plus(arriving(b)).plus(b.rot.forward().times(560));
            sprite(p.x, p.y, p.z, 260 + 500 * t, .7f, .85f, 1.5f, t * 1.2f); sprite(p.x, p.y, p.z, 900 * (1 - t) + 100, .3f, .5f, 1.2f, -t);
            if (t > .3f) return;
        }
        for (Body p : w.bodies) if (p.parent == b.id && p.alive) {
            if (p.kind == World.B_ENGINE) { // Three slow drives, each a long hot plume.
                V3 back = b.rot.forward().times(-1);
                for (int k = 0; k < 18; k++) { float o = 20 + k * 13.5f, f = 1 - k / 18f; sprite(p.pos.x + back.x * o, p.pos.y + back.y * o, p.pos.z + back.z * o, 60 * (.35f + .65f * f), 1.3f, .30f + .4f * f * f, .10f + .3f * f * f, .34f * f); }
            } else if (p.kind == World.B_REACTOR) {
                if (p.guarded) { sprite(p.pos.x, p.pos.y, p.pos.z, 48, .25f, .6f, 1.3f, -1f); sprite(p.pos.x, p.pos.y, p.pos.z, 48, .08f, .2f, .5f, .5f); }
                else sprite(p.pos.x, p.pos.y, p.pos.z, 72 + 14 * (float) Math.sin(fxClock * 6), 1.4f, .55f, .15f, .8f);
            }
        }
        if (b.dyingT >= 0) { V3 p = b.pos.plus(b.rot.rot(0, 17 * World.CAP_SCALE, 148 * World.CAP_SCALE)); sprite(p.x, p.y, p.z, 90 + (6 - b.dyingT) * 60, 1.5f, .8f, .35f, .9f); }
    }

    /** The hill: a cage of hoops in the color of whoever holds it. */
    private void drawHill(World w) {
        float r = .75f, g = .8f, b = .9f;
        if (w.hillOwner == 0) { r = .2f; g = .55f; b = 1.4f; } else if (w.hillOwner == 1) { r = 1.4f; g = .25f; b = .18f; } else if (w.hillOwner == 2) { r = 1.4f; g = .85f; b = .2f; }
        V3 c = w.hillPos, x = new V3(1, 0, 0), y = new V3(0, 1, 0), z = new V3(0, 0, 1);
        float t = fxClock * .15f, R = World.HILL_RADIUS, cs = (float) Math.cos(t), sn = (float) Math.sin(t);
        V3 u = new V3(cs, 0, sn), v = new V3(-sn, 0, cs);
        ring(c.x, c.y, c.z, x, z, R, 1.6f, r, g, b, .9f, 40);
        ring(c.x, c.y, c.z, u, y, R, 1.1f, r, g, b, .55f, 40); ring(c.x, c.y, c.z, v, y, R, 1.1f, r, g, b, .55f, 40);
        for (int s = -1; s <= 1; s += 2) ring(c.x, c.y + s * R * .7f, c.z, x, z, R * .714f, 1f, r, g, b, .45f, 32);
        sprite(c.x, c.y, c.z, 9, r, g, b, .9f);
    }

    private void m4Identity() { java.util.Arrays.fill(m4, 0); m4[0] = m4[5] = m4[10] = m4[15] = 1; }

    public void drawShipPreview(int shape, int team, int paint, Quat rot) {
        Data.Env e = Data.ENVS[Data.E_ORBIT];
        glEnable(GL_DEPTH_TEST); glDepthMask(true); glEnable(GL_CULL_FACE); glCullFace(GL_BACK);
        litState(e);
        // Studio lighting for the showroom: a bright key from over the camera's shoulder and a soft fill.
        V3 key = camRight.times(-.45f).plus(camUp.times(.65f)).plus(camFwd.times(-.6f)).norm();
        glUniform3f(uSun, key.x, key.y, key.z);
        glUniform3f(uSunCol, 1.7f, 1.62f, 1.5f);
        glUniform3f(uAmb, .30f, .33f, .42f);
        glUniform3f(uRim, .02f, .09f, .22f);
        drawMesh(shipMesh(shape, team, paint), rot, new V3(0, 0, 0), 1);
        glDisable(GL_CULL_FACE);
    }

    public void drawEffects(World w, Ship me) {
        glUseProgram(glowP);
        glUniformMatrix4fv(uGlowVP, 1, false, vp, 0);
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE);
        glEnable(GL_DEPTH_TEST);
        glDepthMask(false);

        for (int i = 0; i < w.ships.size(); i++) {
            Ship s = w.ships.get(i);
            if (!s.alive || !s.active || s.cloaked() || (inCockpit && s.id == viewerId)) continue;
            exhaust(s);
        }
        for (int i = 0; i < w.bolts.size(); i++) {
            Bolt b = w.bolts.get(i);
            float r, g, bl;
            if (b.team == 1) { r = 1.5f; g = .28f; bl = .22f; } else if (b.kind == Data.GUN_BEAM) { r = .55f; g = 1.1f; bl = 1.5f; } else { r = .35f; g = 1.25f; bl = .65f; }
            float trail = (b.kind == Data.GUN_BEAM ? 26 : 13), sp = b.vel.len();
            from.set(b.pos.x - b.vel.x / sp * trail, b.pos.y - b.vel.y / sp * trail, b.pos.z - b.vel.z / sp * trail);
            beam(from, b.pos, b.kind == Data.GUN_BEAM ? 1.3f : 1.1f, r, g, bl, 1);
        }
        for (int i = 0; i < w.missiles.size(); i++) {
            Missile m = w.missiles.get(i);
            float size = m.kind == Data.SEC_TORPEDO ? 2.4f : 1.5f;
            V3 back = m.vel.norm().times(-size);
            for (int k = 0; k < 6; k++) sprite(m.pos.x + back.x * k, m.pos.y + back.y * k, m.pos.z + back.z * k, size * (2 - k * .22f), 1.3f, .85f - k * .08f, .45f - k * .06f, .55f * (1 - k / 6f));
        }
        for (int i = 0; i < parts.size(); i++) {
            P p = parts.get(i);
            float a = p.life / p.max;
            if (p.ring) sprite(p.x, p.y, p.z, p.size, p.r, p.g, p.b, -a * 1.3f);
            else sprite(p.x, p.y, p.z, p.size, p.r, p.g, p.b, a * a);
        }
        for (int i = 0; i < w.bodies.size(); i++) {
            Body b = w.bodies.get(i);
            if (b.kind == World.B_CAPITAL) capitalGlow(w, b);
            if (!b.alive) continue;
            if (b.kind == World.B_GENERATOR) sprite(b.pos.x, b.pos.y, b.pos.z, b.radius * 1.9f, .85f, .22f, .68f, .55f + .25f * (float) Math.sin(w.time * 3 + i));
            if (b.kind == World.B_TRANSPORT || b.kind == World.B_FRIGATE) { // Their drives
                boolean ours = b.kind == World.B_TRANSPORT; V3 back = b.rot.forward().times(-1);
                for (float[] n : ours ? Structures.FREIGHTER_NOZZLES : Structures.FRIGATE_NOZZLES) {
                    V3 p = b.pos.plus(b.rot.rot(n[0], n[1], n[2]).times(Structures.UNIT)); float size = n[3] * Structures.UNIT;
                    for (int k = 0; k < 14; k++) { float o = size * (.2f + k * .42f), f = 1 - k / 14f; if (ours) sprite(p.x + back.x * o, p.y + back.y * o, p.z + back.z * o, size * (.6f + 1.1f * f), .2f, .55f + .2f * f, 1.4f, .2f * f); else sprite(p.x + back.x * o, p.y + back.y * o, p.z + back.z * o, size * (.6f + 1.1f * f), 1.3f, .3f + .4f * f * f, .1f + .2f * f * f, .2f * f); }
                }
            }
            if (b.kind == World.B_CORE && b.guarded) { // Behind its shield, which the turrets feed
                float s = 62 + 3 * (float) Math.sin(w.time * 2.6f); sprite(b.pos.x, b.pos.y, b.pos.z, s, .25f, .6f, 1.3f, -1f); sprite(b.pos.x, b.pos.y, b.pos.z, s * 1.1f, .12f, .3f, .8f, .6f);
                for (Body t : w.bodies) if (t.kind == World.B_TURRET && t.parent < 0 && t.alive) for (int k = 0; k < 22; k++) { float f = (k + (w.time * 1.5f) % 1) / 22; sprite(t.pos.x + (b.pos.x - t.pos.x) * f, t.pos.y + 8 + (b.pos.y - t.pos.y - 8) * f, t.pos.z + (b.pos.z - t.pos.z) * f, 5, .2f, .5f, 1.3f, .5f); }
            } else if (b.kind == World.B_CORE) sprite(b.pos.x, b.pos.y, b.pos.z, b.radius * 3f, 1.2f, .5f, .15f, .8f);
        }
        if (w.cfg.mode == World.MODE_KOTH) drawHill(w);
        if (w.cfg.mode == World.MODE_CTF) {
            for (int f = 0; f < 2; f++) {
                float r = f == 0 ? .3f : 1.4f, g = f == 0 ? .6f : .3f, b = f == 0 ? 1.5f : .25f;
                V3 q = w.flagPos[f];
                sprite(q.x, q.y, q.z, 16, r, g, b, 1);
                sprite(q.x, q.y, q.z, 28, r, g, b, -.9f);
                if (w.flagBase[f].dist(q) > 1) { V3 q2 = w.flagBase[f]; sprite(q2.x, q2.y, q2.z, 26, r * .6f, g * .6f, b * .6f, -.7f); }
            }
        }
        drawFence(w, me);
        drawDust(me);
        glow.flush();
        glDepthMask(true);
        glDisable(GL_BLEND);
    }

    private static final float FENCE_FROM = 480, FENCE_CELL = 60;

    /**
     * The edge of the combat zone: a grid on every face of the box the player is getting close to, the ceiling
     * and floor included. It shows from well back, brightens on the way in and turns amber near the edge. Close up
     * the mesh gets finer, since it is solid, and a crash into it flashes red. Lines stop at the corners of the box, so two walls meet in a visible corner.
     */
    private void drawFence(World w, Ship me) {
        if (me == null) return;
        float[] lim = w.zone(), p = {me.pos.x, me.pos.y, me.pos.z};
        for (int axis = 0; axis < 3; axis++) for (int sign = -1; sign <= 1; sign += 2) {
            if (axis == 1 && sign < 0 && w.env.ground) continue; // The ground is the floor there.
            float d = lim[axis] - sign * p[axis]; // How far the wall is. Negative once through it.
            if (d > FENCE_FROM) continue;
            float k = .18f + .72f * V3.clamp(1 - d / FENCE_FROM, 0, 1), warn = V3.clamp(1 - d / 160, 0, 1);
            float r = .15f + .95f * warn, g = .5f + .1f * warn, b = 1 - .88f * warn;
            float hit = d < 60 ? V3.clamp(me.boundaryT * 2, 0, 1) : 0; k += hit * .6f;
            r += (1.5f - r) * hit; g += (.25f - g) * hit; b += (.16f - b) * hit;
            int u = (axis + 1) % 3, v = (axis + 2) % 3;
            float wall = sign * lim[axis], reach = FENCE_CELL * 8;
            float cu = (float) Math.floor(p[u] / FENCE_CELL) * FENCE_CELL, cv = (float) Math.floor(p[v] / FENCE_CELL) * FENCE_CELL;
            float u0 = Math.max(-lim[u], p[u] - reach), u1 = Math.min(lim[u], p[u] + reach), v0 = Math.max(-lim[v], p[v] - reach), v1 = Math.min(lim[v], p[v] + reach);
            for (int i = -8; i <= 9; i++) {
                float lu = cu + i * FENCE_CELL, lv = cv + i * FENCE_CELL;
                float su = k * Math.max(0, 1 - Math.abs(lu - p[u]) / reach), sv = k * Math.max(0, 1 - Math.abs(lv - p[v]) / reach);
                if (Math.abs(lu) <= lim[u] && su > .01f && v1 > v0) beam(at(from, axis, wall, u, lu, v, v0), at(to, axis, wall, u, lu, v, v1), 1.2f, r * su, g * su, b * su, 1);
                if (Math.abs(lv) <= lim[v] && sv > .01f && u1 > u0) beam(at(from, axis, wall, v, lv, u, u0), at(to, axis, wall, v, lv, u, u1), 1.2f, r * sv, g * sv, b * sv, 1);
            }
            float fine = V3.clamp(1 - d / 220, 0, 1) * .6f + hit * .4f, cell = FENCE_CELL / 4, span = cell * 9;
            if (fine <= .01f) continue;
            float fu = (float) Math.floor(p[u] / cell) * cell, fv = (float) Math.floor(p[v] / cell) * cell;
            for (int i = -9; i <= 10; i++) { // A round patch of fine mesh right where the ship would hit.
                float lu = fu + i * cell, lv = fv + i * cell, hu = (float) Math.sqrt(Math.max(0, span * span - (lu - p[u]) * (lu - p[u]))), hv = (float) Math.sqrt(Math.max(0, span * span - (lv - p[v]) * (lv - p[v])));
                float su = fine * hu / span, sv = fine * hv / span;
                if (Math.abs(lu) <= lim[u] && su > .02f) beam(at(from, axis, wall, u, lu, v, Math.max(-lim[v], p[v] - hu)), at(to, axis, wall, u, lu, v, Math.min(lim[v], p[v] + hu)), .5f, r * su, g * su, b * su, 1);
                if (Math.abs(lv) <= lim[v] && sv > .02f) beam(at(from, axis, wall, v, lv, u, Math.max(-lim[u], p[u] - hv)), at(to, axis, wall, v, lv, u, Math.min(lim[u], p[u] + hv)), .5f, r * sv, g * sv, b * sv, 1);
            }
        }
    }
    /** A point given as three (axis, value) pairs. */
    private static V3 at(V3 out, int a0, float c0, int a1, float c1, int a2, float c2) {
        return out.set(a0 == 0 ? c0 : a1 == 0 ? c1 : c2, a0 == 1 ? c0 : a1 == 1 ? c1 : c2, a0 == 2 ? c0 : a1 == 2 ? c1 : c2);
    }
    private final V3 from = new V3(), to = new V3(); // The ends of whatever line is being drawn

    /** A few drifting specks around the camera give a sense of speed in empty space. */
    private final float[] dust = new float[90];
    private boolean dustInit;
    private void drawDust(Ship me) {
        if (me == null) return;
        if (!dustInit) { for (int i = 0; i < dust.length; i++) dust[i] = rng.nextFloat() * 200; dustInit = true; }
        V3 v = me.vel.times(.022f);
        for (int i = 0; i < 30; i++) {
            float x = wrap(dust[i * 3] - camPos.x), y = wrap(dust[i * 3 + 1] - camPos.y), z = wrap(dust[i * 3 + 2] - camPos.z);
            float fade = Math.max(0, 1 - (float) Math.sqrt(x * x + y * y + z * z) / 100f) * .55f;
            from.set(camPos.x + x, camPos.y + y, camPos.z + z); to.set(from.x - v.x, from.y - v.y, from.z - v.z);
            if (fade > 0.01f) beam(from, to, .22f, fade, fade, fade * 1.1f, 1);
        }
    }
    private static float wrap(float v) { v = v % 200f; if (v < -100) v += 200; else if (v > 100) v -= 200; return v; }

    /** Draws the cockpit interior over the finished scene, with its own depth range. */
    public void drawCockpit(Ship s, Data.Env e) {
        boolean fighter = s.loadout.fighter;
        int kind = fighter ? 1 : 0;
        int look = s.loadout.paint * 2 + s.team;
        if (cockpitMesh[kind][look] == null) cockpitMesh[kind][look] = Ships.cockpit(fighter, s.team, Data.PAINTS[s.loadout.paint]);
        glDepthMask(true);
        glClear(GL_DEPTH_BUFFER_BIT);
        glEnable(GL_DEPTH_TEST);
        glDisable(GL_CULL_FACE); // The frame is seen from the inside.
        glDisable(GL_BLEND);
        litState(e);
        Gfx.mul(cockpitVP, cockpitProj, view);
        glUniformMatrix4fv(uLitVP, 1, false, cockpitVP, 0);
        glUniform1f(uFog, 0);
        glUniform3f(uSunCol, e.sun[0] * .3f, e.sun[1] * .3f, e.sun[2] * .3f); // The canopy shades the inside; full sun makes the frame glare.
        if (s.hitFlash > 0) { float f = s.hitFlash * .22f; glUniform3f(uFlash, f, f * .12f, f * .05f); }
        // Mounted at the unshaken eye point, so a hit rattles the view against the frame.
        camRot.toMat4(m4, eye, 1);
        glUniformMatrix4fv(uLitM, 1, false, m4, 0);
        cockpitMesh[kind][look].draw();
        glUniform3f(uFlash, 0, 0, 0);
    }

    /** Sun glints when looking toward it. Call after drawEffects; depth is off so it sits over everything. */
    public void drawLensFlare(Data.Env e) {
        V3 sd = new V3(e.sunDir[0], e.sunDir[1], e.sunDir[2]).norm();
        float facing = sd.dot(camFwd);
        if (facing < .62f) return;
        float a = (facing - .62f) / .38f;
        glUseProgram(glowP);
        glUniformMatrix4fv(uGlowVP, 1, false, vp, 0);
        glDisable(GL_DEPTH_TEST);
        glEnable(GL_BLEND); glBlendFunc(GL_ONE, GL_ONE);
        V3 c = camPos.plus(camFwd.times(100));
        V3 s = camPos.plus(sd.times(100 / facing));
        V3 d = c.minus(s);
        float[][] gl = {{.5f, 4, .9f, .6f, .3f}, {1f, 2.2f, .3f, .7f, .9f}, {1.45f, 5.5f, .4f, .9f, .5f}, {1.9f, 8f, .7f, .35f, .8f}};
        for (float[] g : gl) {
            V3 p = s.plus(d.times(g[0]));
            sprite(p.x, p.y, p.z, g[1], g[2] * a * .4f, g[3] * a * .4f, g[4] * a * .4f, 1);
        }
        glow.flush();
        glDisable(GL_BLEND);
        glEnable(GL_DEPTH_TEST);
    }
}
