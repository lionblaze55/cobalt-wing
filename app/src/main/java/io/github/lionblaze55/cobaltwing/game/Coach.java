package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.content.Lesson;
import io.github.lionblaze55.cobaltwing.content.Lesson.Tool;
import io.github.lionblaze55.cobaltwing.core.Quat;
import io.github.lionblaze55.cobaltwing.core.School;
import io.github.lionblaze55.cobaltwing.core.V3;
import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;

/**
 * Shows the lessons of the tutorials: what to do, how far along you are, where the control for it is, and the rings to
 * fly through. core/School decides what counts.
 */
final class Coach extends Part {
    /** The panel at the top: its left edge, its top, and the room for the buttons at its right end. */
    private static final float X = 126, Y = 8, BUTTONS = 84;

    // What was on screen in the last frame, to hear when it changes.
    private int heardAt, heardDone;
    private boolean heardPraise;

    /** How long this lesson has been up, and how long ago a ring was flown through, in seconds. */
    private float shown, passed = 9;

    Coach(App a) {
        super(a);
    }

    @Override
    void begin() {
        heardAt = heardDone = 0;
        heardPraise = false;
        shown = 0;
        passed = 9;
    }

    // ---- What the rest of the game asks ----

    /** Whether this match is a tutorial. */
    boolean on() {
        return world != null && world.school != null;
    }

    /** Whether a control is there. Tutorials bring them in one by one. */
    boolean has(Tool tool) {
        return !on() || world.school.has(tool);
    }

    /** How fast time goes: 1 is normal. */
    float pace() {
        return on() ? world.school.pace : 1;
    }

    // ---- The whole of it ----

    /** Draws it all. Returns where the panel ends. */
    float draw(float dt) {
        School s = world.school;
        listen(s);
        shown += dt;
        passed += dt;
        if (s.gate != null) {
            ring(s.gate, s.gateWay);
        }
        if (me.alive && s.praise <= 0) {
            if (s.lesson() == Lesson.STEER && s.gate != null && s.done < 3) {
                steerHint(s.gate);
            }
            pointAt(s.lesson().tool);
        }
        if (s.rollNow) {
            ui.text("ROLL NOW", ui.w / 2, ui.h * .6f, 18, Ui.AMBER, 1, 1);
        }
        return panel(s);
    }

    /** A note for every step that is done, and a longer one for a lesson. */
    private void listen(School s) {
        if (s.at != heardAt) {
            heardAt = s.at;
            heardDone = 0;
            heardPraise = false;
            shown = 0;
            synth.play(Sound.RADIO, .5f);
        }
        if (s.praise > 0 && !heardPraise) {
            synth.play(Sound.AWARD, .5f);
            buzz(30);
        } else if (s.done > heardDone) {
            synth.play(Sound.CONFIRM, .6f, 0, 1 + .08f * s.done);
        }
        if (s.done > heardDone) {
            passed = 0;
        }
        heardPraise = s.praise > 0;
        heardDone = s.done;
    }

    // ---- The panel ----

    /** Commander Varga and what she wants, with a mark for each time it has to be done. Returns where it ends. */
    private float panel(School s) {
        Lesson l = s.lesson();
        boolean good = s.praise > 0;
        float w = ui.w - X - 122, tx = X + 54, tw = w - 54 - BUTTONS, size = tw < 260 ? 7.2f : 8;
        String text = words(l, s.part);
        float h = Math.max(60, 32 + Ui.lines(text, tw, size).size() * size * 1.55f);
        ui.rect(X, Y, w, h, 0x061226, .8f);
        ui.rect(X, Y + h - 1, w, 1, good ? Ui.GREEN : Ui.COBALT, .9f);
        app.hud.comms.portrait(X + 6, Y + 6, 38, 1);
        ui.text((s.at + 1) + "/" + s.count() + "  " + l.title, tx, Y + 6, 7, good ? Ui.GREEN : Ui.AMBER, 1, 0);
        int letters = Math.min(text.length(), (int) (shown * 60));
        ui.wrapped(text.substring(0, letters), tx, Y + 18, tw, size, good ? Ui.DIM : Ui.INK, 1);
        marks(s, tx, Y + h - 9);
        float bx = X + w - BUTTONS + 8, bw = BUTTONS - 14;
        if (small("SKIP", bx, Y + 5, bw)) {
            s.skip();
        }
        if (l == Lesson.STEER && plat.tilt() != null && small(tilting() ? "USE STICK" : "USE TILT", bx, Y + 31, bw)) {
            prefs.control = tilting() ? Prefs.CTRL_TOUCH : Prefs.CTRL_TILT;
            plat.recenterTilt();
            shown = 0;
            save();
        }
        return Y + h;
    }

    /** What to say, with the words that depend on the settings filled in. */
    private String words(Lesson l, int part) {
        boolean flip = tilting() ? prefs.tiltInvY : prefs.stickInvY;
        String climb = tilting() ? flip ? "away from you" : "toward you" : flip ? "up" : "down";
        return l.text(part, tilting()).replace("CLIMB", climb);
    }

    /** One bar for each time, filled when it is done. The next one fills up as you get there. */
    private void marks(School s, float x, float y) {
        int n = s.lesson().times;
        float w = Math.min(34, 130f / n);
        for (int i = 0; i < n; i++) {
            float full = s.praise > 0 || i < s.done ? 1 : i == s.done ? V3.clamp(s.progress, 0, 1) : 0;
            ui.rect(x + i * (w + 4), y, w, 3.5f, Ui.TRACK, 1);
            ui.rect(x + i * (w + 4), y, w * full, 3.5f, full >= 1 ? Ui.GREEN : Ui.AMBER, 1);
        }
        if (s.praise > 0) {
            float cx = x + n * (w + 4) + 6;
            ui.line(cx, y, cx + 3, y + 4, 1.6f, Ui.GREEN, 1);
            ui.line(cx + 3, y + 4, cx + 10, y - 5, 1.6f, Ui.GREEN, 1);
            ui.text("GOOD", cx + 16, y - 3, 8, Ui.GREEN, 1, 0);
        }
    }

    private boolean small(String label, float x, float y, float w) {
        drawButton(label, x, y, w, 22, Ui.COBALT, false, hovering(x, y, w, 22));
        return tappedIn(x - 4, y - 2, w + 8, 26);
    }

    // ---- Where the control is ----

    /** A ring that closes in on the control a lesson is about, over and over. */
    private void pointAt(Tool tool) {
        float in = 1 - app.time * 1.1f % 1, a = .25f + .75f * (1 - in);
        if (tool == Tool.THROTTLE) {
            float out = 2 + in * 9, x = ui.w - 48, y = Controls.GAUGE_Y;
            ui.box(x - out, y - out, 34 + 2 * out, Controls.GAUGE_H + 2 * out, 2, Ui.AMBER, a);
            return;
        }
        int button = switch (tool) {
            case BOOST -> Controls.B_BOOST;
            case GUN -> Controls.B_GUN;
            case MISSILE -> Controls.B_MSL;
            case ROLL -> Controls.B_ROLL;
            default -> -1;
        };
        float[] p = button < 0 ? null : app.controls.place(button);
        if (p != null) {
            ui.circle(p[0], p[1], p[2] + 5 + in * 22, 2, Ui.AMBER, a);
        }
    }

    /** Shows the hands what to do: a phone that turns, or a thumb on the stick, toward the next ring. */
    private void steerHint(V3 to) {
        V3 d = to.minus(me.pos).norm();
        Quat level = Quat.yawPitchBank(me.yaw, me.pitch, 0);
        float side = d.dot(level.right()), up = d.dot(level.up());
        int right = Math.abs(side) < .07f ? 0 : side > 0 ? 1 : -1, climb = Math.abs(up) < .07f ? 0 : up > 0 ? 1 : -1;
        boolean tilt = tilting();
        // Which way the hands have to go for that, if the settings turn it around.
        int handX = right * ((tilt ? prefs.tiltInvX : prefs.stickInvX) ? -1 : 1),
                handY = climb * ((tilt ? prefs.tiltInvY : prefs.stickInvY) ? -1 : 1);
        float swing = .5f - .5f * (float) Math.cos(app.time * 4);
        if (tilt) {
            float x = ui.w / 2, y = ui.h - 62;
            phone(x, y, handX * swing * .38f, handY * swing);
            ui.text(hint(handX, handY, "TURN ", "TIP TOWARD YOU", "TIP AWAY"), x, y + 28, 7.5f, Ui.AMBER, 1, 1);
        } else if (app.controls.stick.idle()) {
            float x = ui.w * .2f, y = ui.h * .66f, far = 40 * prefs.stickSize * swing;
            app.controls.stick.drawAt(x, y, handX * far, handY * far);
            ui.text(
                    hint(handX, handY, "DRAG ", "DRAG DOWN", "DRAG UP"),
                    x,
                    y + 62 * prefs.stickSize,
                    7.5f,
                    Ui.AMBER,
                    1,
                    1);
        }
    }

    private static String hint(int x, int y, String verb, String back, String forth) {
        String side = x == 0 ? "" : verb + (x > 0 ? "RIGHT" : "LEFT"), climb = y == 0 ? "" : y > 0 ? back : forth;
        if (side.isEmpty() && climb.isEmpty()) {
            return "HOLD STEADY";
        }
        return side + (side.isEmpty() || climb.isEmpty() ? "" : ", ") + climb;
    }

    /** A phone seen from the front. turn is in radians. tip from -1 to 1 brings its top edge closer. */
    private void phone(float x, float y, float turn, float tip) {
        float c = (float) Math.cos(turn),
                s = (float) Math.sin(turn),
                top = 34 * (1 + .22f * tip),
                low = 34 * (1 - .22f * tip);
        float[][] at = {{-top, -17}, {top, -17}, {low, 17}, {-low, 17}};
        float[] px = new float[4], py = new float[4];
        for (int i = 0; i < 4; i++) {
            px[i] = x + at[i][0] * c - at[i][1] * s;
            py[i] = y + at[i][0] * s + at[i][1] * c;
        }
        ui.quad(px[0], py[0], px[1], py[1], px[2], py[2], px[3], py[3], Ui.BOX, .8f);
        for (int i = 0; i < 4; i++) {
            int n = (i + 1) % 4;
            ui.line(px[i], py[i], px[n], py[n], 2, Ui.AMBER, 1);
        }
        ui.circle(x, y, 5, 1, Ui.AMBER, .7f);
    }

    // ---- The rings ----

    /** The ring to fly through, or an arrow toward it when it is out of view. */
    private void ring(V3 at, V3 way) {
        float[] mid = scene.camera.project(at);
        float mx = mid[0] * ui.w, my = mid[1] * ui.h;
        if (mid[2] < 1 || mx < 20 || mx > ui.w - 20 || my < 20 || my > ui.h - 20) {
            arrow(at);
            if (mid[2] < 1) {
                return;
            }
        }
        V3 right = way.cross(new V3(0, 1, 0)).norm(), up = right.cross(way);
        int color = passed < .3f ? Ui.GREEN : Ui.AMBER;
        circle(at, right, up, School.GATE, 2.6f, color, .95f);
        circle(at, right, up, School.GATE * .86f, 1, color, .5f);
        ui.text((int) at.dist(me.pos) + "M", mx, my - 3, 6.5f, color, .9f, 1);
    }

    private void circle(V3 at, V3 right, V3 up, float r, float thick, int color, float a) {
        int n = 36;
        float lx = 0, ly = 0;
        boolean had = false;
        for (int i = 0; i <= n; i++) {
            float t = i * 6.2832f / n;
            float[] p = scene.camera.project(
                    at.plus(right.times(r * (float) Math.cos(t))).plus(up.times(r * (float) Math.sin(t))));
            boolean see = p[2] > 1;
            float x = p[0] * ui.w, y = p[1] * ui.h;
            if (see && had) {
                ui.line(lx, ly, x, y, thick, color, a);
            }
            lx = x;
            ly = y;
            had = see;
        }
    }

    private void arrow(V3 at) {
        V3 rel = at.minus(scene.camera.pos);
        float x = rel.dot(scene.camera.right), y = -rel.dot(scene.camera.up);
        float l = Math.max(.1f, (float) Math.hypot(x, y)), c = x / l, s = y / l;
        float ax = ui.w / 2 + c * ui.w * .27f, ay = ui.h / 2 + s * ui.h * .3f;
        ui.quad(
                ax + c * 16,
                ay + s * 16,
                ax - s * 10,
                ay + c * 10,
                ax - c * 5,
                ay - s * 5,
                ax + s * 10,
                ay - c * 10,
                Ui.AMBER,
                1);
    }
}
