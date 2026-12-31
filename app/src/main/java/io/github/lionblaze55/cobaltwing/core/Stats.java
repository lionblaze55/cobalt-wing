package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Perk;
import io.github.lionblaze55.cobaltwing.content.Secondary;
import io.github.lionblaze55.cobaltwing.content.ShipClass;
import io.github.lionblaze55.cobaltwing.content.ShipModule;

/** Flight stats computed from a loadout, the survival upgrades taken so far and the twist of the day. */
public final class Stats {
    public float hull, shield, regen, speed, turn, roll, lockScale, blastScale, boostTime, boostRegen, evadeRegen;
    public float gunRate = 1, gunDamage = 1, regenDelay = 4.5f;
    public int ammo, evades, batteries;
    public boolean burner, cloak, twin;

    public Stats(Loadout l, int[] perks, int twist, boolean fighter) {
        this(l, fighter);
        if (perks != null) {
            gunRate = 1 + .18f * perks[Perk.RATE];
            gunDamage = 1 + .2f * perks[Perk.DAMAGE];
            shield *= 1 + .25f * perks[Perk.SHIELD];
            hull *= 1 + .25f * perks[Perk.PLATING];
            ammo = Math.round(ammo * (1 + .5f * perks[Perk.MAGAZINE]));
            twin = perks[Perk.TWIN] > 0;
            speed *= 1 + .07f * perks[Perk.ENGINES];
            turn *= 1 + .07f * perks[Perk.ENGINES];
            boostTime *= 1 + .4f * perks[Perk.BOOST];
            boostRegen /= 1 + .3f * perks[Perk.BOOST];
            regen *= (1 + .25f * perks[Perk.SHIELD]) * (1 + .4f * perks[Perk.REGEN]);
            regenDelay = 4.5f / (1 + .4f * perks[Perk.REGEN]);
        }
        if (twist == Daily.NO_SHIELDS) {
            shield = 0;
            regen = 0;
            hull *= 1.3f;
        }
        if (twist == Daily.FULL_THROTTLE) {
            speed *= 1.3f;
            turn *= 1.15f;
        }
        if (twist == Daily.MISSILES) {
            gunDamage *= .5f;
        }
    }

    public Stats(Loadout l) {
        this(l, l.fighter);
    }

    private Stats(Loadout l, boolean fighter) {
        ShipClass c = ShipClass.ALL[l.ship];
        hull = c.hull * (l.has(ShipModule.ARMOR) ? 1.4f : 1);
        shield = c.shield * (l.has(ShipModule.SHIELD) ? 1.45f : 1);
        regen = shield * (l.has(ShipModule.SHIELD) ? 0.10f : 0.06f);
        speed = c.speed * Flight.PACE;
        float t = l.has(ShipModule.THRUST) ? 1.18f : 1;
        turn = c.turn * Flight.TURN_PACE * t * (fighter && l.ship < ShipClass.PLAYABLE ? 1.2f : 1);
        roll = c.roll * t;
        lockScale = (l.has(ShipModule.COMPUTER) ? 0.6f : 1) * (l.ship == ShipClass.TALON ? 0.6f : 1);
        blastScale = l.has(ShipModule.MATRIX) ? 0.75f : 1;
        ammo = c.pylons * Secondary.ALL[l.secondary].perPylon;
        // Barrel rolls. One comes back every evadeRegen seconds.
        evades = 3 + (l.has(ShipModule.MATRIX) ? 2 : 0);
        evadeRegen = l.has(ShipModule.MATRIX) ? 5 : 7;
        batteries = l.has(ShipModule.BATTERY) ? 2 : 0;
        burner = l.has(ShipModule.BURNER);
        // Seconds of boost in a full tank, and seconds to refill it.
        boostTime = burner ? 5.5f : 2.6f;
        boostRegen = burner ? 7 : 9;
        cloak = l.has(ShipModule.CLOAK);
    }
}
