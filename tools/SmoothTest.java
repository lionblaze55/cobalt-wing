import io.github.lionblaze55.cobaltwing.core.World;
import io.github.lionblaze55.cobaltwing.game.App;

/** Draws a bot match at several refresh rates and checks that a ship moves by an even amount every frame. */
public class SmoothTest {
    public static void main(String[] a) {
        boolean ok = true;
        for (int hz : new int[] {60, 90, 120, 144}) {
            App app = new App(new ShotRec.Fake());
            app.surfaceCreated();
            app.surfaceChanged(1560, 720);
            float k = 2, vw = 780;
            for (int i = 0; i < 5; i++) {
                app.frame(.016f);
            }
            app.debug.mission(6);
            app.frame(.016f);
            app.touchEvent(0, 5, (vw - 80) * k, 320 * k);
            app.frame(.016f);
            app.touchEvent(2, 5, (vw - 80) * k, 320 * k);
            app.frame(.016f);
            app.frame(.016f);
            app.debug.skipIntro();
            World w = app.debug.world();
            if (w == null) {
                System.out.println("FAIL no match started");
                System.exit(1);
            }
            app.debug.drawn = new float[3];
            float px = 0, py = 0, pz = 0, min = 1e9f, max = 0;
            int same = 0, n = 0;
            for (int f = 0; f < hz * 4; f++) {
                app.frame(1f / hz);
                float[] d = app.debug.drawn;
                float step = (float)
                        Math.sqrt((d[0] - px) * (d[0] - px) + (d[1] - py) * (d[1] - py) + (d[2] - pz) * (d[2] - pz));
                px = d[0];
                py = d[1];
                pz = d[2];
                // Let the ship get up to speed.
                if (f < hz) {
                    continue;
                }
                if (!w.ships.get(1).alive) {
                    continue;
                }
                n++;
                if (step < 1e-4f) {
                    same++;
                }
                min = Math.min(min, step);
                max = Math.max(max, step);
            }
            boolean good = same == 0 && max < min * 1.6f;
            ok &= good;
            System.out.println((good ? "ok   " : "FAIL ") + hz + " Hz: " + n + " frames, " + same + " repeated, step "
                    + min + " to " + max + " m");
        }
        System.out.println(ok ? "ALL PASS" : "FAILED");
        System.exit(ok ? 0 : 1);
    }
}
