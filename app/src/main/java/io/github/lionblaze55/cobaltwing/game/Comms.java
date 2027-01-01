package io.github.lionblaze55.cobaltwing.game;

import io.github.lionblaze55.cobaltwing.render.Ui;
import io.github.lionblaze55.cobaltwing.sound.Sound;
import java.util.ArrayList;

/** The radio: one line at a time, with the rest waiting their turn. */
final class Comms extends Part {
    // How far it has listened, as in World.commSeq, and what still has to be shown.
    int heard;
    final ArrayList<String> queue = new ArrayList<>();
    // The line on screen, the seconds left of it, and how long it is shown in all.
    String now = "";
    float left;
    private float length;

    Comms(App a) {
        super(a);
    }

    @Override
    void begin() {
        heard = world.commSeq - world.comm.size();
        queue.clear();
        now = "";
        left = 0;
    }

    /** Radio strip across the top: the commander's portrait and her words typed out, as in the original. */
    void draw(float dt) {
        left -= dt;
        if (left <= 0 && !queue.isEmpty()) {
            now = queue.remove(0);
            length = 3.5f + now.length() * .05f;
            left = length;
            synth.play(Sound.RADIO, .5f);
        }
        if (left <= 0 || now.isEmpty()) {
            return;
        }
        float x = 126, y = 8, w = ui.w - x - 122, h = 42, a = Math.min(1, left * 2);
        ui.rect(x, y, w, h, 0x061226, .72f * a);
        ui.rect(x, y + h - 1, w, 1, Ui.COBALT, .8f * a);
        float ps = h - 6;
        portrait(x + 3, y + 3, ps, a);
        String who = "CMDR VARGA", body = now;
        int colon = now.indexOf(": ");
        if (colon > 0 && colon < 14) {
            who = now.substring(0, colon);
            body = now.substring(colon + 2);
            if (who.equals("VARGA")) {
                who = "CMDR VARGA";
            }
        }
        int shown = Math.min(body.length(), (int) ((length - left) * 45));
        ui.text(who, x + ps + 10, y + 4, 6, Ui.AMBER, a, 0);
        ui.wrapped(body.substring(0, shown), x + ps + 10, y + 14, w - ps - 34, 7, Ui.INK, a);
        if (!queue.isEmpty() && ((int) (app.time * 3)) % 2 == 0) {
            ui.text(">>>", x + w - 6, y + h - 11, 7, Ui.INK, a, 2);
        }
    }

    /** A pilot in a helmet, drawn from a few shapes. ps is the size. */
    void portrait(float px, float py, float ps, float a) {
        float mx = px + ps / 2;
        ui.rect(px, py, ps, ps, 0x10305E, a);
        ui.box(px, py, ps, ps, 1, Ui.COBALT, a);
        ui.quad(mx - 13, py + ps, mx - 8, py + ps - 10, mx + 8, py + ps - 10, mx + 13, py + ps, 0x2A4F8A, a);
        ui.disc(mx, py + 15, 8.5f, 0xE8C9A8, a);
        ui.arc(mx, py + 14, 10, 3.3f, 6.12f, 4, Ui.INK, a);
        ui.rect(mx - 6, py + 13, 12, 2.2f, 0x10305E, a);
        ui.line(mx + 6, py + 19, mx + 2, py + 22, 1, Ui.INK, a); // Headset mic
    }

    /** Picks up what was said in the match since the last frame. */
    void listen() {
        while (heard < world.commSeq) {
            int back = world.commSeq - heard;
            if (back <= world.comm.size()) {
                queue.add(world.comm.get(world.comm.size() - back));
            }
            heard++;
        }
    }
}
