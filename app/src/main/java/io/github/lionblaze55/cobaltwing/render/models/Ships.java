package io.github.lionblaze55.cobaltwing.render.models;

import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.render.Gfx;

/**
 * The seven ship models: yours in a file each, the Hollow's in HollowShips. Each one is assembled from a few kinds of solid part: bodies, wings, tubes and
 * engine bells. Colors are set per face, so paint has crisp edges, and normals are worked out at the end,
 * so curved parts shade smoothly while real edges stay sharp.
 *
 * Forward is -Z, up is +Y, and a ship is about 11 units long.
 */
public final class Ships {
    /**
     * Where each ship's engines end, by shape: x, y, z and radius. The exhaust rings start there too. The shapes are 0
     * Dart, 2 Bulwark, 3 Talon, 5 Broadside, 8 Drone, 9 Raider and 10 Hunter. The others were older models.
     */
    public static final float[][][] NOZZLES = {
        {{0, .1f, 5.7f, .74f}},
        {},
        {{1.15f, .2f, 5.8f, .8f}, {-1.15f, .2f, 5.8f, .8f}},
        {{2, 0, 5.4f, .56f}, {-2, 0, 5.4f, .56f}},
        {},
        {{.9f, .1f, 5.7f, .62f}, {-.9f, .1f, 5.7f, .62f}},
        {},
        {},
        {{0, 0, 2.9f, .46f}},
        {{0, 0, 3.8f, .6f}},
        {{0, 0, 5.3f, .56f}}
    };

    private Ships() {}

    /**
     * Cobalt Squadron's ships are sharp-edged pale armor over dark machinery, with team paint (blue, or red for the red
     * team), and engines, guns and intakes that are things of their own. The Hollow's are dark blades with glowing
     * edges. None of them is shaped like an airplane.
     */
    public static Gfx.Mesh build(int shape, int team, PaintJob job) {
        Kit k = new Kit();
        Palette c = new Palette(shape >= 8, team == 1, job);
        ShipModel ship = switch (shape) {
            case 2 -> new Bulwark(k, c);
            case 3 -> new Talon(k, c);
            case 5 -> new Broadside(k, c);
            case 8, 9, 10 -> new HollowShips(shape, k, c);
            default -> new Dart(k, c);
        };
        ship.build();
        for (float[] e : NOZZLES[ship instanceof Dart ? 0 : shape]) {
            k.nozzle(e[0], e[1], e[2], e[3], c.DARK, c.GLOW);
        }
        return k.build();
    }
}
