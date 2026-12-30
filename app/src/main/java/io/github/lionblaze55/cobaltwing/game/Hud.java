package io.github.lionblaze55.cobaltwing.game;

import java.util.ArrayList;

import io.github.lionblaze55.cobaltwing.core.Data;
import io.github.lionblaze55.cobaltwing.core.Synth;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.core.World.Body;
import io.github.lionblaze55.cobaltwing.core.World.Ship;
import io.github.lionblaze55.cobaltwing.render.Ui;

/** The flight display. */
final class Hud extends Part {
    Hud(App a) { super(a); }

    @Override void begin() {
        lastComm = world.commSeq - world.comm.size(); commQueue.clear(); commNow = ""; commT = 0;
        feed.clear(); feedT.clear();
        killT = 0; killAt = -99; streak = 0; hitMarkT = 0; statusT = 0; awardT = 0; edgeTaught = false;
    }

    static final int[] AWARD_KILLS = {5, 10, 25, 50, 100, 250};
    private String awardText = ""; float awardT;

    void unlock(int bit, String name) {
        if ((prefs.awards >> bit & 1) != 0) return;
        prefs.awards |= 1 << bit; awardText = name; awardT = 4.5f;
        synth.play(Synth.S_AWARD, .9f);
        save();
    } private String statusLine = ""; float statusT; int lastComm;
    final ArrayList<String> commQueue = new ArrayList<>(); String commNow = ""; float commT;
    final ArrayList<String[]> feed = new ArrayList<>(); final ArrayList<Float> feedT = new ArrayList<>();
    float hitMarkT, hitSoundAt, killT, killAt = -99;
    int streak;
    String killText = "";

    void status(String s) { statusLine = s; statusT = 3; }
    void hud(float dt) {
        float W = ui.w, H = ui.h;
        if (!me.alive) { deadOverlay(); }
        app.sounds.hurtFlash = Math.max(0, app.sounds.hurtFlash - dt * 2.5f);
        if (app.sounds.hurtFlash > 0) {
            ui.gradH(0, 0, 70, H, Ui.RED, app.sounds.hurtFlash * .45f, 0); ui.gradH(W - 70, 0, 70, H, Ui.RED, 0, app.sounds.hurtFlash * .45f);
            ui.gradV(0, 0, W, 50, Ui.RED, app.sounds.hurtFlash * .35f, 0); ui.gradV(0, H - 50, W, 50, Ui.RED, 0, app.sounds.hurtFlash * .35f);
        }
        ui.outline = world.env.ground ? .75f : 0; // Titan's sky is bright orange.
        noticeY = world.perkOpen(me) ? CARD_Y + CARD_H + 10 : 70;
        targets();
        arrows();
        if (me.alive) crosshair(dt);
        radar();
        objectiveBar();
        topInfo(dt);
        zoneWarning();
        hillMarker();
        float edge = ui.outline;
        ui.outline = 0; // These have plates of their own.
        killBanner(dt);
        gaugeAndButtons();
        comms(dt);
        perkCards();
        awardPopup(dt);
        ui.outline = edge;
        if (app.sounds.missileWarn > 0 && ((int) (app.time * 6)) % 2 == 0) { ui.text("MISSILE", W / 2, H * .68f, 15, Ui.RED, 1, 1); }
        if (app.sounds.missileWarn <= 0 && app.sounds.locker != null) { // How close they are to a lock, before there is a missile to run from.
            boolean full = app.sounds.lockerT >= 1; int c = full ? Ui.RED : Ui.AMBER; float y = prefs.view == 1 ? H * .69f : H * .775f, half = 34; // Under the ship, not on it
            ui.plate(W / 2 - 58, y - 5, 116, 25, 6, 0x071226, .6f);
            if (!full || (app.time * 3) % 1 < .75f) ui.text(full ? "LOCKED ON YOU" : "ENEMY LOCKING", W / 2, y, 9, c, 1, 1);
            ui.rect(W / 2 - half, y + 13, half * 2, 2, 0x24344C, .85f); ui.rect(W / 2 - half * app.sounds.lockerT, y + 13, half * 2 * app.sounds.lockerT, 2, c, 1);
        }
        ui.outline = 0;
    }

    private float noticeY;
    /** A line of news under the score. Several at once stack up instead of printing over each other. */
    private void notice(String s, float size, int color, float alpha) { ui.text(s, ui.w / 2, noticeY, size, color, alpha, 1); noticeY += size + 5; }
    private static final float CARD_Y = 86, CARD_H = 84;
    private float cardW() { return Math.min(168, (ui.w - 130) / 3); }
    private float cardX(int i) { float w = cardW(); return ui.w / 2 - w * 1.5f - 8 + i * (w + 8); }
    boolean onCards(float x, float y) { return me != null && world.perkOpen(me) && y > CARD_Y - 16 && y < CARD_Y + CARD_H + 6 && x > cardX(0) - 6 && x < cardX(2) + cardW() + 6; }

    /** Between waves: three upgrades to choose from, with the time left to choose. */
    private void perkCards() {
        if (!world.perkOpen(me)) return;
        int[] offer = world.offers(me);
        boolean picked = me.in.pick > 0 && me.in.pickWave == world.wave;
        ui.text("WAVE " + world.wave + " CLEAR. PICK AN UPGRADE   " + (int) Math.ceil(Math.max(0, world.waveDelay)), ui.w / 2, CARD_Y - 13, 8, Ui.AMBER, 1, 1);
        for (int i = 0; i < 3; i++) {
            float x = cardX(i), w = cardW(); int k = offer[i];
            boolean on = picked && me.in.pick == i + 1, press = hovering(x, CARD_Y, w, CARD_H);
            ui.plate(x, CARD_Y, w, CARD_H, 10, on || press ? 0x1C3F7A : 0x071226, .92f); ui.plateLine(x, CARD_Y, w, CARD_H, 10, on ? 1.6f : 1, on ? Ui.AMBER : Ui.COBALT, .95f);
            ui.text(Data.PERK_NAMES[k], x + w / 2, CARD_Y + 12, Math.min(10, (w - 16) / Data.PERK_NAMES[k].length() / .92f), Ui.INK, 1, 1);
            ui.wrapped(Data.PERK_INFO[k], x + 12, CARD_Y + 30, w - 20, w < 135 ? 6.5f : 7.5f, 0xB9CAE3, 1);
            for (int n = 0; n < Data.PERK_MAX[k]; n++) ui.rect(x + 12 + n * 13, CARD_Y + CARD_H - 13, 10, 3, n < me.perks[k] ? Ui.AMBER : 0x2C3F5C, 1);
            if (tappedIn(x, CARD_Y, w, CARD_H, true)) { me.in.pick = i + 1; me.in.pickWave = world.wave; }
        }
    }

    /** King of the hill: where the hill is and how far, on screen or as an arrow at the edge. */
    private void hillMarker() {
        if (world.cfg.mode != World.MODE_KOTH || !me.alive) return;
        float d = world.hillPos.dist(me.pos);
        int c = world.hillOwner == me.team ? Ui.COBALT : world.hillOwner == 2 ? Ui.AMBER : world.hillOwner < 0 ? Ui.INK : Ui.RED;
        if (d < World.HILL_RADIUS) { notice(world.hillOwner == 2 ? "CONTESTED" : "HOLDING THE HILL", 9, c, 1); return; }
        V3 rel = world.hillPos.minus(scene.camPos);
        float z = rel.dot(scene.camFwd), x = rel.dot(scene.camRight), y = rel.dot(scene.camUp);
        float[] p = scene.project(world.hillPos);
        if (z > 1 && p[0] > .17f && p[0] < .76f && p[1] > .22f && p[1] < .86f) {
            float px = p[0] * ui.w, py = p[1] * ui.h;
            ui.quad(px, py - 7, px + 7, py, px, py + 7, px - 7, py, c, .8f); ui.text("HILL " + (int) d + "M", px, py + 11, 6.5f, c, 1, 1);
        } else {
            float l = Math.max(1, (float) Math.sqrt(x * x + y * y)), ux = x / l, uy = -y / l, px = ui.w / 2 + ux * ui.w * .36f, py = ui.h / 2 + uy * ui.h * .3f;
            ui.quad(px + ux * 11, py + uy * 11, px - uy * 7, py + ux * 7, px - ux * 3, py - uy * 3, px + uy * 7, py - ux * 7, c, 1); ui.text("HILL", px, py + 13, 6.5f, c, 1, 1);
        }
    }

    boolean wasNearEdge, edgeTaught;

    /**
     * Says the edge of the combat zone is coming before the ship reaches it, with the distance, and points an
     * arrow back toward the middle. The edge is solid, so it turns red for a moment after a crash into it. In free
     * flight and the tutorials, Varga explains it the first time.
     */
    private void zoneWarning() {
        if (!me.alive) { wasNearEdge = false; return; }
        float W = ui.w, H = ui.h;
        boolean hit = me.boundaryT > 0;
        float[] lim = world.zone(), p = {me.pos.x, me.pos.y, me.pos.z}, v = {me.vel.x, me.vel.y, me.vel.z};
        float soonest = 99, dist = 0;
        for (int axis = 0; axis < 3; axis++) for (int sign = -1; sign <= 1; sign += 2) {
            if (axis == 1 && sign < 0 && world.env.ground) continue;
            float d = lim[axis] - sign * p[axis], closing = sign * v[axis];
            if (d > 0 && closing > 8 && d / closing < soonest) { soonest = d / closing; dist = d; }
        }
        boolean near = soonest < 3.2f;
        if (near && !wasNearEdge) synth.play(Synth.S_EDGE, .7f);
        wasNearEdge = near;
        if (!near && !hit) return;
        if (!edgeTaught && world.mission != null && !app.menus.inDaily && app.missionIdx < Data.FIRST_MISSION && app.net.host == null && app.net.client == null) {
            edgeTaught = true;
            commQueue.add(0, "VARGA: That grid is the edge of the combat zone, and it is solid. Turn the way the arrow points.");
        }
        String msg = hit ? "HIT THE ZONE EDGE" : "ZONE EDGE " + (int) (dist / 10) * 10 + "M   TURN BACK";
        float ny = noticeY;
        notice(msg, 10, hit ? Ui.RED : Ui.AMBER, hit || soonest > 1.2f || ((int) (app.time * 7)) % 2 == 0 ? 1 : 0);
        // The arrow beside the message points at the middle of the zone. Up here it never covers the ship.
        V3 to = new V3(-me.pos.x, (world.env.ground ? world.height(0, 0) + 200 : 0) - me.pos.y, -me.pos.z);
        float x = to.dot(scene.camRight), y = to.dot(scene.camUp), l = (float) Math.sqrt(x * x + y * y);
        if (l < 1 || to.dot(scene.camFwd) > .96f * to.len()) return; // Already pointing at it.
        x /= l; y /= l;
        float cx = W / 2 - Ui.textW(msg, 10) / 2 - 22, cy = ny + 5, s = 8;
        if (ui.outline > 0) ui.disc(cx, cy, 14, 0x040A14, .5f);
        ui.quad(cx + x * s * 1.5f, cy - y * s * 1.5f, cx - x * s + y * s, cy + y * s + x * s, cx - x * s * .3f, cy + y * s * .3f, cx - x * s - y * s, cy + y * s - x * s, hit ? Ui.RED : Ui.AMBER, 1);
    }

    private static final float ARC = .82f; // Half the sweep of the status arcs, in radians.

    /** The reticle. The ring is the missile lock zone; the arcs around it are the ship's vital signs. */
    private void crosshair(float dt) {
        // The nose point sits a little above center in chase view.
        float[] p = scene.project(me.pos.plus(me.rot.forward().times(400)));
        float x = p[0] * ui.w, y = p[1] * ui.h, pi = (float) Math.PI;
        // The ring is drawn at the real lock angle, so it stays honest at any field of view.
        float ring = (float) (ui.h / 2 * Math.tan(Math.toRadians(World.LOCK_CONE_DEG)) / Math.tan(Math.toRadians(prefs.fov) / 2));
        ui.circle(x, y, ring, 1, Ui.COBALT, .55f);

        // Left: shield outside, hull inside. Right: boost outside, barrel rolls inside. All fill from the bottom.
        float sh = me.st.shield > 0 ? V3.clamp(me.shield / me.st.shield, 0, 1) : 0, hl = V3.clamp(me.hull / me.st.hull, 0, 1);
        float r1 = ring + 8, r2 = ring + 14;
        ui.arc(x, y, r2, pi - ARC, pi + ARC, 2.6f, 0x24344C, .7f);
        if (sh > .01f) ui.arc(x, y, r2, pi - ARC, pi - ARC + 2 * ARC * sh, 2.6f, Ui.COBALT, 1);
        ui.arc(x, y, r1, pi - ARC, pi + ARC, 1.8f, 0x24344C, .7f);
        boolean low = hl < .3f;
        if (hl > .01f && !(low && ((int) (app.time * 5)) % 2 == 0)) ui.arc(x, y, r1, pi - ARC, pi - ARC + 2 * ARC * hl, 1.8f, low ? Ui.RED : Ui.INK, 1);
        ui.arc(x, y, r2, -ARC, ARC, 2.6f, 0x24344C, .7f);
        if (me.fuel > .01f) ui.arc(x, y, r2, ARC - 2 * ARC * me.fuel, ARC, 2.6f, Ui.AMBER, me.boosting || me.fuel > .15f ? 1 : .5f);
        int rolls = Math.max(1, me.st.evades);
        float gap = .07f, seg = (2 * ARC - gap * (rolls - 1)) / rolls;
        for (int i = 0; i < rolls; i++) {
            float a1 = ARC - i * (seg + gap);
            ui.arc(x, y, r1, a1 - seg, a1, 1.8f, i < me.evades ? Ui.INK : 0x24344C, i < me.evades ? 1 : .7f);
            if (i == me.evades) ui.arc(x, y, r1, a1 - seg * Math.min(1, me.evadeRegen / me.st.evadeRegen), a1, 1.8f, Ui.DIM, 1); // Recharging
        }
        heatGauge(x, y, r1, r2, dt);
        float lx = (float) Math.cos(ARC) * (r2 + 4), ly = (float) Math.sin(ARC) * (r2 + 4) + 3;
            ui.text("SHIELD", x - lx, y + ly, 6, Ui.COBALT, .8f, 2); ui.text("HULL " + (int) Math.ceil(me.hull), x - lx, y + ly + 9, 6, low ? Ui.RED : Ui.DIM, .9f, 2);
            ui.text("BOOST", x + lx, y + ly, 6, Ui.AMBER, .8f, 0); ui.text("ROLL " + me.evades, x + lx, y + ly + 9, 6, Ui.DIM, .9f, 0);

        // Horizon bars either side: they tilt as you bank and slide as you climb or dive.
        float hx = scene.camUp.y, hy = scene.camRight.y, hl2 = (float) Math.sqrt(hx * hx + hy * hy);
        if (hl2 > .2f) {
            hx /= hl2; hy /= hl2;
            float off = V3.clamp(scene.camFwd.y * 150, -ring * .7f, ring * .7f), ox = x - hy * off, oy = y + hx * off;
            for (int side = -1; side <= 1; side += 2) {
                for (int d = 0; d < 3; d++) {
                    float a0 = (ring + 26 + d * 20) * side, a1 = (ring + 40 + d * 20) * side;
                    ui.line(ox + hx * a0, oy + hy * a0, ox + hx * a1, oy + hy * a1, 1.1f, Ui.COBALT, .7f);
                }
                float e = (ring + 82) * side;
                ui.line(ox + hx * e + hy * 5, oy + hy * e - hx * 5, ox + hx * e - hy * 5, oy + hy * e + hx * 5, 1.1f, Ui.COBALT, .7f);
            }
        }
        ui.line(x - 9, y, x - 3, y, 1.1f, Ui.INK, .9f); ui.line(x + 3, y, x + 9, y, 1.1f, Ui.INK, .9f);
        ui.line(x, y - 9, x, y - 3, 1.1f, Ui.INK, .9f); ui.line(x, y + 3, x, y + 9, 1.1f, Ui.INK, .9f);
        // Hit marker: four ticks snap in around the crosshair when a shot lands, red on a kill.
        if (hitMarkT > 0) {
            hitMarkT -= dt;
            boolean kill = killT > 2.05f;
            float a = Math.min(1, hitMarkT * 9), in = kill ? 7 : 5, out = kill ? 15 : 11;
            for (int i = 0; i < 4; i++) {
                float sx = (i & 1) == 0 ? 1 : -1, sy = (i & 2) == 0 ? 1 : -1;
                ui.line(x + sx * in, y + sy * in, x + sx * out, y + sy * out, kill ? 2 : 1.5f, kill ? Ui.RED : 0xFFFFFF, a);
            }
        }
    }

    private static final float HEAT_ARC = .46f; // Half its sweep. It sits at the bottom of the ring.
    private static int heatColor(float h) { return h > .8f ? Ui.RED : h > .55f ? Ui.AMBER : Ui.INK; }

    /** Gun heat, under the ring. Once the guns cook off it turns into the reset gauge: a needle, and a green window. */
    private void heatGauge(float x, float y, float r1, float r2, float dt) {
        float mid = (float) Math.PI / 2, a0 = mid + HEAT_ARC, full = 2 * HEAT_ARC; // Left to right
        app.controls.resetFlash = Math.max(0, app.controls.resetFlash - dt);
        if (app.controls.resetFlash > 0) { ui.arc(x, y, r1 + 2, a0 - full, a0, 7, Ui.GREEN, app.controls.resetFlash * 2); ui.text("RESET", x, y + r2 + 9, 8, Ui.GREEN, Math.min(1, app.controls.resetFlash * 4), 1); return; }
        if (me.ventT <= 0) {
            if (me.heat < .02f) return;
            ui.arc(x, y, r1, a0 - full, a0, 1.8f, 0x24344C, .7f);
            ui.arc(x, y, r1, a0 - full * me.heat, a0, me.heat > .8f ? 3.2f : 2.2f, heatColor(me.heat), 1);
            return;
        }
        if (app.controls.resetTry == 1) return; // Done here; the host's word is on its way.
        int g = me.loadout.gun; float all = Data.GUN_VENT[g], at = World.ventAge(me) / all;
        boolean open = app.controls.resetTry == 0, now = open && World.canReset(me);
        ui.arc(x, y, r1 + 2, a0 - full, a0, 7, 0x3A1420, .85f);
        ui.arc(x, y, r1 + 2, a0 - full * at, a0, 7, Ui.RED, open ? .55f : .8f);
        if (open) ui.arc(x, y, r1 + 2, a0 - full * (Data.RESET_AT[g] + Data.RESET_FOR[g]) / all, a0 - full * Data.RESET_AT[g] / all, 7, Ui.GREEN, now ? 1 : .75f);
        float n = a0 - full * V3.clamp(at, 0, 1), c = (float) Math.cos(n), s = (float) Math.sin(n);
        ui.line(x + c * (r1 - 5), y + s * (r1 - 5), x + c * (r1 + 9), y + s * (r1 + 9), 2.4f, 0xFFFFFF, 1);
        ui.text(!open ? "COOLING" : prefs.resets < 3 ? "TAP GUN ON GREEN" : "OVERHEAT", x, y + r2 + 9, 8, now ? Ui.GREEN : Ui.RED, 1, 1);
    }

    /** At the left edge, clear of the ship and the reticle: what you just destroyed, and what it paid. */
    private void killBanner(float dt) {
        if (killT <= 0) return;
        killT -= dt;
        if (world.perkOpen(me)) return; // The upgrades need the room.
        float x = 10, y = 126, a = Math.min(1, killT * 2.5f);
        String run = streak == 2 ? "DOUBLE KILL" : streak == 3 ? "TRIPLE KILL" : streak > 3 ? streak + " IN A ROW" : "", pay = me.st.shield > 0 ? "SHIELD RESTORED, MISSILE BACK" : "MISSILE BACK";
        float bw = Math.max(Ui.textW(killText, 9), Ui.textW(pay, 6)) + 24, bh = run.isEmpty() ? 34 : 46;
        ui.plate(x, y - 7, bw, bh, 7, 0x071226, .78f * a); ui.rect(x, y - 7, 2, bh - 7, Ui.AMBER, a);
        ui.text(killText, x + 11, y, 9, Ui.AMBER, a, 0);
        if (!run.isEmpty()) ui.text(run, x + 11, y + 14, 7, Ui.INK, a, 0);
        ui.text(pay, x + 11, y + (run.isEmpty() ? 14 : 27), 6, Ui.INK, a * .9f, 0);
    }

    private void targets() {
        float W = ui.w, H = ui.h;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || s.cloaked()) continue;
            float[] p = scene.project(s.pos);
            if (p[2] < 1 || p[0] < -.1f || p[0] > 1.1f || p[1] < -.1f || p[1] > 1.1f) continue;
            float x = p[0] * W, y = p[1] * H, d = s.pos.dist(me.pos);
            boolean foe = s.team != me.team;
            if (s.id != me.target) {
                float r = Math.max(5, 420 / Math.max(50, d) * 5);
                bracket(x, y, r, !foe ? Ui.COBALT : s.ace ? Ui.AMBER : Ui.RED, .75f);
                if (!foe) ui.text(s.name, x, y + r + 3, 6.5f, Ui.COBALT, .9f, 1);
                else if (s.ace) ui.text(s.label(), x, y + r + 3, 6.5f, Ui.AMBER, .9f, 1);
            }
        }
        for (Body b : world.bodies) {
            if (!b.alive || !b.destructible()) continue;
            if (BODY_TARGET(b) == me.target) continue;
            boolean flak = b.parent >= 0 && b.kind == World.B_TURRET;
            float[] p = scene.project(b.pos);
            if (p[2] < 1 || p[0] < 0 || p[0] > 1 || p[1] < 0 || p[1] > 1) continue;
            float d = b.pos.dist(me.pos);
            float r = Math.max(6, b.radius * 340f / Math.max(60, d));
            if (b.guarded) { if (d < 900) ui.text(b.kind == World.B_CORE ? "CORE SHIELDED" : "REACTOR SHIELDED", p[0] * W, p[1] * H + r + 3, 6, Ui.DIM, .9f, 1); continue; }
            if (flak && d > 800) continue;
            bracket(p[0] * W, p[1] * H, r, b.team == me.team ? Ui.COBALT : Ui.AMBER, flak ? .5f : .8f);
            if (flak) continue;
            if (b.kind == World.B_ENGINE && d > 750) continue; // From afar the three names would pile up.
            if (b.parent >= 0 || d < 900 || b.kind == World.B_GENERATOR || b.kind == World.B_TURRET && world.mission != null && world.mission.objective == Data.OBJ_CORE_RUN) ui.text(b.name, p[0] * W, p[1] * H + r + 3, 6.5f, b.team == me.team ? Ui.COBALT : Ui.AMBER, .9f, 1);
            if (b.maxHp > 1) { ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2, 2, 0x24344C, 1); ui.rect(p[0] * W - r, p[1] * H - r - 4, r * 2 * b.hp / b.maxHp, 2, Ui.GREEN, 1); }
        }
        if (!world.targetAlive(me.target) || !me.alive) return;
        V3 tp = world.targetPos(me.target), tv = world.targetVel(me.target);
        float[] p = scene.project(tp);
        if (p[2] < 1) return;
        float x = p[0] * W, y = p[1] * H, d = tp.dist(me.pos);
        boolean locked = me.lockT >= 1;
        int c = Ui.RED;
        float r = 13;
        ui.circle(x, y, r, 1.2f, c, 1);
        if (me.lockT > 0) {
            // White brackets flash about four times a second while they close in, then hold steady on a full lock.
            boolean on = locked || ((int) (app.time * 7.5f)) % 2 == 0;
            float lr = 11 + (1 - me.lockT) * 30;
            if (on) { bracket(x, y, lr, 0xFFFFFF, 1); bracket(x, y, lr + .8f, 0xFFFFFF, 1); }
        }
        if (me.target >= World.BODY_ID) { // How much of a structure is left.
            Body tb = world.bodies.get(me.target - World.BODY_ID);
            ui.rect(x + r + 5, y - r + 19, 30, 1.6f, 0x24344C, .9f); ui.rect(x + r + 5, y - r + 19, 30 * V3.clamp(tb.hp / tb.maxHp, 0, 1), 1.6f, Ui.INK, 1);
        }
        Ship ts = me.target >= World.BODY_ID ? null : world.ships.get(me.target);
        String name = ts == null ? world.bodies.get(me.target - World.BODY_ID).name : ts.label();
        ui.text(name, x + r + 5, y - r, 6.5f, ts != null && ts.ace ? Ui.AMBER : c, 1, 0);
        ui.text((int) d + "M", x + r + 5, y - r + 9, 6, c, 1, 0);
        if (ts != null) { // How much the target has left: shield over hull.
            float bx = x + r + 5, by = y - r + 19;
            ui.rect(bx, by, 30, 1.6f, 0x24344C, .9f); ui.rect(bx, by, 30 * V3.clamp(ts.shield / Math.max(1, ts.st.shield), 0, 1), 1.6f, Ui.COBALT, 1);
            ui.rect(bx, by + 3, 30, 1.6f, 0x24344C, .9f); ui.rect(bx, by + 3, 30 * V3.clamp(ts.hull / ts.st.hull, 0, 1), 1.6f, Ui.INK, 1);
        }
        // Out of missiles nothing can lock. Say so, where the lock brackets would be.
        if (world.hidden(me, me.target)) ui.text("BLOCKED", x, y + r + 5, 6, Ui.DIM, .9f, 1);
        else if (me.ammo == 0 && me.st.ammo > 0) ui.text("MISSILE IN " + (int) Math.ceil(Math.max(.1f, world.reloadTime(me) - me.reload)), x, y + r + 5, 6, Ui.AMBER, .9f, 1);
        // Lead marker: where to point so a bolt fired now meets the target.
        V3 lead = world.intercept(me, me.target);
        if (lead == null) return;
        float[] q = scene.project(lead);
        if (q[2] > 1) { // Green while the soft lock is on.
            float lx = q[0] * W, ly = q[1] * H; boolean helped = world.softLock(me, me.target);
            ui.box(lx - 6, ly - 6, 12, 12, helped ? 1.8f : 1.2f, helped ? Ui.GREEN : Ui.AMBER, 1);
        }
    }
    private static int BODY_TARGET(Body b) { return World.BODY_ID + b.id; }

    private void bracket(float x, float y, float r, int c, float a) {
        float l = Math.max(3, r * .45f);
        ui.line(x - r, y - r, x - r + l, y - r, 1.1f, c, a); ui.line(x - r, y - r, x - r, y - r + l, 1.1f, c, a);
        ui.line(x + r, y - r, x + r - l, y - r, 1.1f, c, a); ui.line(x + r, y - r, x + r, y - r + l, 1.1f, c, a);
        ui.line(x - r, y + r, x - r + l, y + r, 1.1f, c, a); ui.line(x - r, y + r, x - r, y + r - l, 1.1f, c, a);
        ui.line(x + r, y + r, x + r - l, y + r, 1.1f, c, a); ui.line(x + r, y + r, x + r, y + r - l, 1.1f, c, a);
    }

    /** Red arrows at the edge of a ring point toward enemies that are off screen. */
    private void arrows() {
        float W = ui.w, H = ui.h, cx = W / 2, cy = H / 2, ringR = H * .36f;
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s.team == me.team || s.cloaked() || world.env.radarJam) continue;
            V3 rel = s.pos.minus(scene.camPos);
            float z = rel.dot(scene.camFwd), x = rel.dot(scene.camRight), y = rel.dot(scene.camUp);
            float[] p = scene.project(s.pos);
            if (p[2] > 1 && p[0] > .02f && p[0] < .98f && p[1] > .02f && p[1] < .98f) continue;
            float a = (float) Math.atan2(-y, x);
            float ca = (float) Math.cos(a), sa = (float) Math.sin(a);
            float ax = cx + ca * ringR * W / H * .75f, ay = cy + sa * ringR;
            float nx = -sa, ny = ca;
            float big = s == app.sounds.locker ? 1.7f : 1; // Whoever is locking on to you stands out.
            ui.quad(ax + ca * 9 * big, ay + sa * 9 * big, ax + nx * 5 * big, ay + ny * 5 * big, ax - nx * 5 * big, ay - ny * 5 * big, ax - nx * 5 * big, ay - ny * 5 * big, s == app.sounds.locker && app.sounds.lockerT < 1 ? Ui.AMBER : Ui.RED, .9f);
        }
    }

    void awardPopup(float dt) {
        float W = ui.w;
        if (awardT > 0) {
            awardT -= dt;
            float a = Math.min(1, awardT * 2), bw = Math.max(170, Ui.textW(awardText, 9) + 30);
            float y = app.screen == App.Screen.RESULT ? world.mission != null ? ui.h - 98 : 8 : world.perkOpen(me) ? CARD_Y + CARD_H + 26 : 96, x = app.screen == App.Screen.RESULT ? 12 + bw / 2 : W / 2; // Clear of the score sheet and the upgrades
            ui.plate(x - bw / 2, y, bw, 36, 8, 0x071226, .92f * a); ui.plateLine(x - bw / 2, y, bw, 36, 8, 1, Ui.AMBER, a);
            ui.text("AWARD UNLOCKED", x, y + 6, 7, Ui.AMBER, a, 1); ui.text(awardText, x, y + 19, 9, Ui.INK, a, 1);
        }
    }

    /** Bottom center: the thing this mission is about, and how much of it is left. */
    private void objectiveBar() {
        Body cap = world.capital();
        if (world.mission == null && (cap == null || !cap.alive)) return;
        int obj = world.mission == null ? Data.OBJ_CAPITAL : world.mission.objective;
        float hp = 0, max = 0; String label = null; int color = Ui.COBALT;
        if (obj == Data.OBJ_CAPITAL && cap != null && cap.alive) {
            int engines = 0; for (Body b : world.bodies) if (b.parent == cap.id && b.kind == World.B_ENGINE && b.alive) engines++;
            label = cap.dyingT >= 0 ? "GET CLEAR" : engines > 0 ? "ENGINES " + engines + " LEFT" : "REACTOR"; color = Ui.AMBER;
            for (Body b : world.bodies) if (b.parent == cap.id && b.kind == (engines > 0 ? World.B_ENGINE : World.B_REACTOR)) { max += b.maxHp; if (b.alive) hp += Math.min(b.hp, b.maxHp); }
        }
        for (Body b : world.bodies) {
            boolean counts = false;
            if (obj == Data.OBJ_DEFEND && b.kind == World.B_TRANSPORT) { counts = true; label = "CONVOY"; }
            else if (obj == Data.OBJ_DESTROY && (b.kind == World.B_GENERATOR || b.kind == World.B_FRIGATE)) { counts = true; label = "TARGETS"; color = Ui.AMBER; }
            else if (obj == Data.OBJ_CORE_RUN && b.kind == World.B_CORE) { counts = !b.guarded; label = b.guarded ? "TURRETS " + world.coreTurrets() + " LEFT" : "CITADEL CORE"; color = Ui.AMBER; }
            else if (obj == Data.OBJ_CORE_RUN && b.kind == World.B_TURRET && world.escapeT < 0) counts = world.coreTurrets() > 0;
            if (counts) { max += b.maxHp; if (b.alive) hp += b.hp; }
        }
        if (max <= 0 || label == null) return;
        float W = ui.w, H = ui.h, bw = 132;
        if (prefs.view == 1) ui.plate(W / 2 - bw / 2 - 10, H - 42, bw + 20, 26, 6, 0x071226, .75f); // Over the dash, it needs a backing.
        ui.text(label, W / 2, H - 37, 8, color, 1, 1);
        ui.rect(W / 2 - bw / 2, H - 23, bw, 3, 0x24344C, .85f);
        ui.rect(W / 2 - bw / 2, H - 23, bw * Math.min(1, hp / max), 3, color, 1);
    }

    /** Top-right square scope, seen from above with your nose pointing up. */
    private void radar() {
        float r = 33, cx = ui.w - 12 - r, cy = 10 + r;
        ui.rect(cx - r, cy - r, r * 2, r * 2, 0x061226, .55f);
        ui.box(cx - r, cy - r, r * 2, r * 2, 1, Ui.COBALT, .4f);
        for (int i = 0; i < 4; i++) { // Bright corners on a faint frame.
            float sx = (i & 1) == 0 ? -1 : 1, sy = (i & 2) == 0 ? -1 : 1;
            ui.line(cx + sx * r, cy + sy * r, cx + sx * (r - 7), cy + sy * r, 1.4f, Ui.COBALT, 1); ui.line(cx + sx * r, cy + sy * r, cx + sx * r, cy + sy * (r - 7), 1.4f, Ui.COBALT, 1);
        }
        ui.circle(cx, cy, r * .5f, .8f, Ui.COBALT, .22f);
        if (world.env.radarJam) {
            java.util.Random n = new java.util.Random((long) (app.time * 8));
            for (int i = 0; i < 24; i++) ui.rect(cx + (n.nextFloat() * 2 - 1) * (r - 3), cy + (n.nextFloat() * 2 - 1) * (r - 3), 1.6f, 1.6f, Ui.DIM, .7f);
            ui.text("JAMMED", cx, cy - 3, 6, Ui.AMBER, 1, 1);
            return;
        }
        float scale = r / 1400f;
        V3 f = me.rot.forward();
        float fl = (float) Math.sqrt(f.x * f.x + f.z * f.z);
        float fx = fl > .01f ? f.x / fl : 0, fz = fl > .01f ? f.z / fl : -1;
        float rx = -fz, rz = fx;
        ui.quad(cx, cy - 4, cx + 3, cy + 3, cx, cy + 1.5f, cx - 3, cy + 3, 0xFFFFFF, 1);
        for (Ship s : world.ships) {
            if (!s.alive || !s.active || s == me || (s.cloaked() && s.team != me.team)) continue;
            blip(cx, cy, r, scale, s.pos, fx, fz, rx, rz, s.team == me.team ? 0x9FC4FF : Ui.RED, 2.2f);
        }
        if (world.cfg.mode == World.MODE_KOTH) blip(cx, cy, r, scale, world.hillPos, fx, fz, rx, rz, 0xFFFFFF, 5);
        for (Body b : world.bodies) if (b.alive && b.kind == World.B_CAPITAL) for (int i = -2; i <= 2; i++) blip(cx, cy, r, scale, b.pos.plus(b.rot.rot(0, 0, i * 90 * World.CAP_SCALE)), fx, fz, rx, rz, Ui.AMBER, 3.4f);
        for (Body b : world.bodies) if (b.alive && b.parent < 0 && b.destructible()) blip(cx, cy, r, scale, b.pos, fx, fz, rx, rz, b.team == me.team ? Ui.GREEN : Ui.AMBER, 2.8f);
        if (world.cfg.mode == World.MODE_CTF) for (int i = 0; i < 2; i++) blip(cx, cy, r, scale, world.flagPos[i], fx, fz, rx, rz, i == me.team ? 0xA0C8FF : 0xFFFFFF, 3f);
    }
    private void blip(float cx, float cy, float r, float scale, V3 p, float fx, float fz, float rx, float rz, int c, float size) {
        float dx = p.x - me.pos.x, dz = p.z - me.pos.z;
        float along = dx * fx + dz * fz, side = dx * rx + dz * rz;
        float x = side * scale, y = -along * scale, d = (float) Math.sqrt(x * x + y * y);
        x = V3.clamp(x, -(r - 3), r - 3); y = V3.clamp(y, -(r - 3), r - 3);
        ui.rect(cx + x - size / 2, cy + y - size / 2, size, size, c, 1);
    }

    private void gaugeAndButtons() {
        float W = ui.w, H = ui.h;
        // Throttle: a ladder of thin segments. The top one is boost.
        float gx = W - 44, gy = Controls.GAUGE_Y, gw = 26, gh = Controls.GAUGE_H;
        int steps = 11;
        float ph = gh / steps;
        for (int k = 0; k < steps; k++) {
            float py = gy + gh - (k + 1) * ph;
            boolean top = k == steps - 1, lit = top ? me.boosting : (k + .5f) / (steps - 1) <= me.throttle + .02f;
            ui.rect(gx + 6, py + 2.5f, gw - 12, ph - 5, top ? Ui.AMBER : lit ? Ui.COBALT : 0x2C3F5C, lit ? .95f : top ? .35f : .6f);
        }
        float ty = gy + gh - (gh - ph) * app.controls.throttleSet;
        ui.quad(gx - 5, ty - 4, gx + 2, ty, gx - 5, ty + 4, gx - 5, ty + 4, Ui.INK, 1);
        ui.text("" + (int) me.speed, gx + gw / 2, gy + gh + 4, 7, Ui.INK, .9f, 1);
        boolean tiltMode = tilting();
        float[] pm = app.controls.place(Controls.B_MSL), pr = app.controls.place(Controls.B_ROLL), pb = app.controls.place(Controls.B_BOOST);
        boolean cooked = me.ventT > 0 && app.controls.resetTry != 1;
        roundButton(W - 74, H - 70, 50, "GUN", cooked && !(app.controls.resetTry == 0 && World.canReset(me)) ? Ui.RED : Ui.GREEN, (me.in.buttons & World.BTN_FIRE) != 0, null, -1);
        // Around the button, clear of the thumb: heat, or the reset with its window.
        float up = -1.5708f, turn = 6.2832f; int gun = me.loadout.gun;
        if (cooked) {
            float all = Data.GUN_VENT[gun], n = up + turn * V3.clamp(World.ventAge(me) / all, 0, 1);
            ui.arc(W - 74, H - 70, 56, up, n, 3, Ui.RED, .9f);
            if (app.controls.resetTry == 0) ui.arc(W - 74, H - 70, 56, up + turn * Data.RESET_AT[gun] / all, up + turn * (Data.RESET_AT[gun] + Data.RESET_FOR[gun]) / all, 6, Ui.GREEN, .95f);
            ui.line(W - 74 + (float) Math.cos(n) * 51, H - 70 + (float) Math.sin(n) * 51, W - 74 + (float) Math.cos(n) * 61, H - 70 + (float) Math.sin(n) * 61, 2.2f, 0xFFFFFF, 1);
        } else if (me.heat > .02f && app.controls.resetTry != 1) ui.arc(W - 74, H - 70, 56, up, up + turn * me.heat, 3, heatColor(me.heat), .9f);
        boolean canFire = me.loadout.secondary == Data.SEC_TORPEDO ? me.ammo > 0 : me.lockT >= 1 && me.ammo > 0;
        // The missile button lights up white while a lock is held, like the original.
        roundButton(pm[0], pm[1], pm[2], me.loadout.secondary == Data.SEC_TORPEDO ? "TORP" : "MSL", canFire ? 0xFFFFFF : Ui.DIM, canFire || (me.in.buttons & World.BTN_MISSILE) != 0, "" + me.ammo, me.ammo < me.st.ammo ? me.reload / world.reloadTime(me) : -1);
        // The rings on ROLL and BOOST show how far they have recharged.
        boolean canRoll = me.evades > 0 && me.evadeCd <= 0;
        roundButton(pr[0], pr[1], pr[2], "ROLL", canRoll ? Ui.INK : Ui.DIM, (me.in.buttons & World.BTN_EVADE) != 0, "" + me.evades, me.evades >= me.st.evades ? 1 : me.evadeRegen / me.st.evadeRegen);
        roundButton(pb[0], pb[1], pb[2], "BOOST", me.boosting || me.fuel > .15f ? Ui.AMBER : Ui.DIM, me.boosting, null, me.fuel);
        if (me.st.cloak) roundButton(W - 228, H - 104, 25, "CLOAK", me.cloakCd <= 0 ? Ui.COBALT : Ui.DIM, me.cloaked(), null, -1);
        if (me.st.batteries > 0) roundButton(W - 228, H - 158, 25, "CELL", Ui.COBALT, false, "" + me.batteries, -1);
        if (world.wingman(me.team) != null) { if (hudButton("WING: " + World.ORDER_NAMES[world.order[me.team]], 8, 36, 112, 22, 2, 10, 8)) app.controls.orderTap = true; }
        if (hudButton("II", W - 112, 10, 24, 24, 10, 14, 9)) app.screen = App.Screen.PAUSE;
        if (hudButton(Settings.VIEW_SHORT[prefs.view], 8, 10, 54, 22, 10, 2, 2)) { prefs.view = (prefs.view + 1) % 3; save(); }
        if (tiltMode) {
            if (hudButton("CENTER", 66, 10, 54, 22, 10, 2, 2)) { plat.recenterTilt(); status("CENTERED"); }
        } else {
            // The stick: a ring the size of its travel, and a knob under the thumb.
            float R = app.controls.stickTravel(), bx = app.controls.stickId >= 0 ? app.controls.stickCX : R + 36, by = app.controls.stickId >= 0 ? app.controls.stickCY : H - R - 36;
            float dx = app.controls.stickId >= 0 ? V3.clamp(app.controls.stickX - app.controls.stickCX, -R, R) : 0, dy = app.controls.stickId >= 0 ? V3.clamp(app.controls.stickY - app.controls.stickCY, -R, R) : 0;
            ui.circle(bx, by, R, 1, Ui.INK, app.controls.stickId >= 0 ? .45f : .22f);
            ui.line(bx - 5, by, bx + 5, by, 1, Ui.INK, .25f); ui.line(bx, by - 5, bx, by + 5, 1, Ui.INK, .25f);
            ui.disc(bx + dx, by + dy, 15, Ui.INK, app.controls.stickId >= 0 ? .28f : .12f); ui.circle(bx + dx, by + dy, 15, 1.1f, Ui.INK, app.controls.stickId >= 0 ? .9f : .35f);
        }
    }
    /** The small buttons along the top. Each answers to a bit more room than it draws: above, below and to the sides. */
    private boolean hudButton(String label, float x, float y, float w, float h, float above, float below, float beside) {
        float hx = x - beside, hy = y - above, hw = w + 2 * beside, hh = h + above + below;
        ui.rect(x, y, w, h, hovering(hx, hy, hw, hh) ? 0x1C3F7A : 0x0A1830, .55f); ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .85f);
        ui.text(label, x + w / 2, y + h / 2 - 3.5f, 7, Ui.INK, 1, 1);
        return tappedIn(hx, hy, hw, hh);
    }
    /**
     * Round flight button: a thin ring that fills when pressed. charge from 0 to 1 draws a recharge arc inside
     * it; below zero draws none. The laser and missile buttons carry icons, like the original.
     */
    private void roundButton(float x, float y, float r, String label, int c, boolean pressed, String sub, float charge) {
        boolean lit = pressed && c == 0xFFFFFF; // The missile button with a lock held: bright, but still a ring.
        ui.disc(x, y, r, pressed ? c : 0x040C1C, pressed ? (lit ? .2f : .32f) : .28f);
        ui.circle(x, y, r, lit ? 2.6f : 1.1f, c, lit ? 1 : .85f);
        if (lit) ui.circle(x, y, r + 4 + 3 * (float) Math.sin(app.time * 9), 1, c, .45f);
        if (charge >= 0) ui.arc(x, y, r - 3.5f, -1.5708f, -1.5708f + 6.2832f * V3.clamp(charge, 0, 1), 2, c, .9f);
        int ink = lit ? 0xFFFFFF : Ui.INK;
        if (label.equals("GUN")) {
            for (int i = 0; i < 8; i++) {
                float a = i * .7854f + .3927f, l0 = r * .16f, l1 = r * (i % 2 == 0 ? .5f : .34f);
                ui.line(x + (float) Math.cos(a) * l0, y + (float) Math.sin(a) * l0, x + (float) Math.cos(a) * l1, y + (float) Math.sin(a) * l1, 1.2f, ink, .95f);
            }
            ui.disc(x, y, r * .09f, ink, 1);
            return;
        }
        if (label.equals("MSL") || label.equals("TORP")) {
            // A rocket pointing up and to the right, with the count beside it.
            float d = .7071f, L = r * .95f, wd = r * (label.equals("TORP") ? .2f : .14f), cx = x + r * .12f, cy = y - r * .12f;
            float tx = cx - d * L * .5f, ty = cy + d * L * .5f, nx = cx + d * L * .22f, ny = cy - d * L * .22f;
            ui.quad(tx - d * wd, ty - d * wd, nx - d * wd, ny - d * wd, nx + d * wd, ny + d * wd, tx + d * wd, ty + d * wd, ink, .95f);
            ui.quad(nx - d * wd, ny - d * wd, cx + d * L * .5f, cy - d * L * .5f, cx + d * L * .5f, cy - d * L * .5f, nx + d * wd, ny + d * wd, ink, .95f);
            ui.quad(tx - d * wd, ty - d * wd, tx - d * wd * 3 + d * wd, ty - d * wd * 3 - d * wd, tx + d * L * .22f - d * wd, ty - d * L * .22f - d * wd, tx - d * wd, ty - d * wd, ink, .95f);
            ui.quad(tx + d * wd, ty + d * wd, tx + d * wd * 3 + d * wd, ty + d * wd * 3 - d * wd, tx + d * L * .22f + d * wd, ty - d * L * .22f + d * wd, tx + d * wd, ty + d * wd, ink, .95f);
            float size = r > 40 ? 11 : 8;
            if (sub != null) ui.text(sub, x - r * .4f, y + r * .3f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
            return;
        }
        float size = r > 40 ? 11 : r > 30 ? 8 : 6;
        ui.text(label, x, sub != null ? y - size * 1.2f : y - size / 2, size, ink, .95f, 1);
        if (sub != null) ui.text(sub, x, y + size * .25f, size, c == Ui.DIM ? Ui.DIM : ink, 1, 1);
    }

    private float commDur;

    /** Radio strip across the top: the commander's portrait and her words typed out, as in the original. */
    private void comms(float dt) {
        commT -= dt;
        if (commT <= 0 && !commQueue.isEmpty()) { commNow = commQueue.remove(0); commDur = 3.5f + commNow.length() * .05f; commT = commDur; synth.play(Synth.S_RADIO, .5f); }
        if (commT <= 0 || commNow.isEmpty()) return;
        float x = 126, y = 8, w = ui.w - x - 122, h = 42, a = Math.min(1, commT * 2);
        ui.rect(x, y, w, h, 0x061226, .72f * a); ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .8f * a);
        // Portrait: a pilot in a helmet, drawn from a few shapes.
        float px = x + 3, py = y + 3, ps = h - 6, mx = px + ps / 2;
        ui.rect(px, py, ps, ps, 0x10305E, a); ui.box(px, py, ps, ps, 1, Ui.COBALT, a);
        ui.quad(mx - 13, py + ps, mx - 8, py + ps - 10, mx + 8, py + ps - 10, mx + 13, py + ps, 0x2A4F8A, a);
        ui.disc(mx, py + 15, 8.5f, 0xE8C9A8, a);
        ui.arc(mx, py + 14, 10, 3.3f, 6.12f, 4, Ui.INK, a);
        ui.rect(mx - 6, py + 13, 12, 2.2f, 0x10305E, a);
        ui.line(mx + 6, py + 19, mx + 2, py + 22, 1, Ui.INK, a); // Headset mic
        String who = "CMDR VARGA", body = commNow;
        int colon = commNow.indexOf(": ");
        if (colon > 0 && colon < 14) { who = commNow.substring(0, colon); body = commNow.substring(colon + 2); if (who.equals("VARGA")) who = "CMDR VARGA"; }
        int shown = Math.min(body.length(), (int) ((commDur - commT) * 45));
        ui.text(who, x + ps + 10, y + 4, 6, Ui.AMBER, a, 0);
        ui.wrapped(body.substring(0, shown), x + ps + 10, y + 14, w - ps - 34, 7, Ui.INK, a);
        if (!commQueue.isEmpty() && ((int) (app.time * 3)) % 2 == 0) ui.text(">>>", x + w - 6, y + h - 11, 7, Ui.INK, a, 2);
    }

    private void topInfo(float dt) {
        float W = ui.w;
        World w = world;
        String line;
        if (w.cfg.mode == World.MODE_TDM) line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_CTF) line = "BLUE " + w.score[0] + "/3   RED " + w.score[1] + "/3   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_KOTH) line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   FIRST TO " + World.HILL_LIMIT + "   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_DUEL) line = "BLUE " + w.score[0] + "   RED " + w.score[1] + "   FIRST TO " + World.ROUNDS_TO_WIN + "   " + clock(w.timeLeft);
        else if (w.cfg.mode == World.MODE_SURVIVAL) line = "WAVE " + w.wave + "   ENEMIES " + w.enemiesAlive() + "   KILLS " + w.score[0] + "   SHIPS " + w.shipsLeft();
        else {
            line = w.objectiveText.toUpperCase(java.util.Locale.ROOT);
            if (w.escapeT >= 0) line = "ESCAPE " + (int) Math.ceil(w.escapeT) + "S   " + (int) Math.max(0, 1000 - me.pos.len()) + "M";
            else if (me.lives > 0) line += "   SHIPS " + me.lives;
        }
        ui.text(line, W / 2, 56, 7, w.escapeT >= 0 ? Ui.RED : Ui.INK, .9f, 1);
        if (statusT > 0) { statusT -= dt; notice(statusLine, 9, Ui.AMBER, Math.min(1, statusT)); }
        for (int i = feed.size() - 1; i >= 0; i--) { feedT.set(i, feedT.get(i) - dt); if (feedT.get(i) <= 0) { feed.remove(i); feedT.remove(i); } }
        if (!world.perkOpen(me)) for (int i = 0; i < feed.size(); i++) { // The upgrades need the room.
            String[] f = feed.get(i);
            ui.text(f[0] + " > " + f[1], 10, 68 + i * 10, 6.5f, f[0].equals(me.name) ? Ui.GREEN : Ui.DIM, 1, 0);
        }
    }

    private void deadOverlay() {
        float W = ui.w, H = ui.h;
        ui.rect(0, 0, W, H, 0x180000, .35f);
        float y = world.perkOpen(me) ? CARD_Y + CARD_H + 34 : H * .38f; // Below the upgrades, which can still be picked.
        ui.text("SHIP DESTROYED", W / 2, y, 16, Ui.RED, 1, 1);
        if (me.lives != 0 && me.respawnT > 0) ui.text("BACK IN " + (int) Math.ceil(me.respawnT), W / 2, y + 26, 10, Ui.INK, 1, 1);
        else if (world.cfg.mode == World.MODE_DUEL) ui.text("NEXT ROUND SOON", W / 2, y + 26, 9, Ui.INK, 1, 1);
    }
}
