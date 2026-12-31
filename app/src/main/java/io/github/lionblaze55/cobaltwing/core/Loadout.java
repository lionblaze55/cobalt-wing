package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Gun;
import io.github.lionblaze55.cobaltwing.content.PaintJob;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;
import java.util.Arrays;

/** One saved ship: hull choice plus fitted equipment. */
public final class Loadout {
    public int ship = 1, gun = Gun.PULSE, secondary = Secondary.MISSILE;
    public int[] mods = {ShipModule.SHIELD, ShipModule.BURNER, 0, 0};
    /** How a bot flies: false banks to turn with a level horizon, true rolls and pulls. People choose in flight. */
    public boolean fighter;
    /** Which paint job the ship wears. Looks only. */
    public int paint;

    public Loadout() {}

    public Loadout(int ship, int gun, int sec, int... m) {
        this.ship = ship;
        this.gun = gun;
        this.secondary = sec;
        mods = new int[4];
        for (int i = 0; i < m.length && i < 4; i++) {
            mods[i] = m[i];
        }
        sanitize();
        fighter = ShipClass.ALL[this.ship].fighter;
    }

    /** What a ship comes with before anyone changes it. */
    public static Loadout standard(int ship) {
        return new Loadout(ship, Gun.PULSE, Secondary.MISSILE, ShipModule.SHIELD, ShipModule.BURNER);
    }

    /** Whether this is still what the ship came with. Paint doesn't count. */
    public boolean isStandard() {
        Loadout l = standard(ship);
        l.paint = paint;
        return same(l);
    }

    /** The same parts and paint on the same ship. */
    public boolean same(Loadout l) {
        return ship == l.ship
                && gun == l.gun
                && secondary == l.secondary
                && paint == l.paint
                && Arrays.equals(mods, l.mods);
    }

    public Loadout copy() {
        return decode(encode());
    }

    /** Whether a module is in one of the bays this ship has. */
    public boolean has(int mod) {
        int slots = ShipClass.ALL[ship].modules;
        for (int i = 0; i < slots && i < 4; i++) {
            if (mods[i] == mod) {
                return true;
            }
        }
        return false;
    }

    /** Clamp anything out of range, including values that came over the network. */
    public void sanitize() {
        if (ship < 0 || ship >= ShipClass.ALL.length) {
            ship = 1;
        }
        if (gun < 0 || gun >= Gun.ALL.length) {
            gun = 0;
        }
        if (secondary < 0 || secondary >= Secondary.ALL.length) {
            secondary = 0;
        }
        if (paint < 0 || paint >= PaintJob.ALL.length) {
            paint = 0;
        }
        for (int i = 0; i < 4; i++) {
            if (mods[i] < 0 || mods[i] >= ShipModule.ALL.length) {
                mods[i] = 0;
            }
            if (i >= ShipClass.ALL[ship].modules) {
                mods[i] = 0;
            }
            // One of each module per ship.
            for (int j = 0; j < i; j++) {
                if (mods[i] != 0 && mods[j] == mods[i]) {
                    mods[i] = 0;
                }
            }
        }
    }

    public String encode() {
        return ship + "," + gun + "," + secondary + "," + mods[0] + "," + mods[1] + "," + mods[2] + "," + mods[3] + ","
                + (fighter ? 1 : 0) + "," + paint;
    }

    /** Reads what encode wrote. Whatever makes no sense is replaced by something standard. */
    public static Loadout decode(String s) {
        Loadout l = new Loadout();
        int flight = -1;
        try {
            String[] p = s.split(",");
            l.ship = Integer.parseInt(p[0]);
            l.gun = Integer.parseInt(p[1]);
            l.secondary = Integer.parseInt(p[2]);
            for (int i = 0; i < 4; i++) {
                l.mods[i] = Integer.parseInt(p[3 + i]);
            }
            if (p.length > 7) {
                flight = Integer.parseInt(p[7].trim());
            }
            if (p.length > 8) {
                l.paint = Integer.parseInt(p[8].trim());
            }
        } catch (RuntimeException e) {
            /* keep defaults for corrupt data */
        }
        l.sanitize();
        l.fighter = flight < 0 ? ShipClass.ALL[l.ship].fighter : flight == 1;
        return l;
    }
}
