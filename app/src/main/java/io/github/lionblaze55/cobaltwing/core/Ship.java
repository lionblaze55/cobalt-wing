package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Perk;

/** A ship in a match: a person's, a bot's or the enemy's. The classes that World hands its work to change these. */
public final class Ship {

    // ---- Who it is ----

    public int id, team;
    public String name;
    /** Flown by a person here or on another phone, or by the computer. */
    public boolean human, bot;
    /** An enemy pilot with a name, who flies better and is worth more. */
    public boolean ace;
    /** How good a bot is, as a difficulty, or -1 for the one the match is set to. */
    public int skill = -1;

    public Loadout loadout;
    /** What the loadout, the upgrades taken and the twist of the day add up to. */
    public Stats st;
    /** Survival upgrades taken, by kind, and the last wave one was taken after. */
    public final int[] perks = new int[Perk.ALL.length];

    public int perkWave;
    /** The twist of the daily patrol, or 0. See Daily. */
    public int twist;

    /** true rolls and pulls, false banks to turn. */
    public boolean fighter;

    /**
     * How many ticks old the picture is that its pilot sees, on another phone. The host judges their shots by it, or
     * they would have to aim ahead of what is on their screen.
     */
    public int behind;

    /** Flown from another phone. */
    public boolean remote;

    /** The most the host makes up for: a third of a second. */
    public static final int MOST_BEHIND = 20;

    /** Where it was in the last few ticks, going around, and which of these is the newest. */
    private final V3[] track = new V3[MOST_BEHIND + 1];

    private int newest;

    {
        for (int i = 0; i < track.length; i++) {
            track[i] = new V3();
        }
    }

    /** Remembers where it is now, once a tick. */
    void remember() {
        newest = (newest + 1) % track.length;
        track[newest].set(pos);
    }

    /** It has only just appeared here. */
    void forget() {
        for (V3 v : track) {
            v.set(pos);
        }
    }

    /** Where this ship is on the screen of the one who shoots at it. */
    V3 seenBy(Ship shooter) {
        return shooter == null || shooter.behind <= 0
                ? pos
                : track[(newest - Math.min(shooter.behind, MOST_BEHIND) + track.length) % track.length];
    }

    // ---- Where it is ----

    public final V3 pos = new V3(), vel = new V3();
    public final Quat rot = new Quat();
    /** An interceptor's course and bank, in radians. A fighter only has rot. */
    public float yaw, pitch, bank;
    /** An interceptor's roll away from level, on top of its bank. Only from flying straight up or down. */
    public float over;
    /** How fast that is going away. */
    float overRate;
    /** Meters a second, and where the throttle is, from 0 to 1. */
    public float speed, throttle = .7f;

    public boolean boosting;
    /** What is left of the last knock. */
    public float kickYaw, kickPitch;
    /** Seconds until another crash counts, of drifting after being thrown back, and of the edge of the zone flashing. */
    public float crashT, knockT, boundaryT;

    /** In multiplayer, what the host last said, for everyone else's phone to move toward. */
    public final V3 netPos = new V3(), netVel = new V3();

    public final Quat netRot = new Quat();
    /** How its course is bending, smoothed, for leading a turning target. */
    final V3 bend = new V3(), lastVel = new V3();

    // ---- How it is ----

    /** active: part of this match. alive: flying right now. */
    public boolean active, alive;
    /** What is left of them. st says how much there can be. */
    public float hull, shield;
    /** Seconds until the shield recharges, of cloak left and until the next one, and until it is back after a loss. */
    public float regenDelay, cloakT, cloakCd, respawnT;
    /** Ships left, or -1 for no limit. */
    public int lives = -1;
    /** Boost left, from 0 to 1. */
    public float fuel = 1;
    /** 1 when it was just hit, fading to 0. */
    public float hitFlash;

    // ---- Weapons ----

    /** What its pilot does with the controls. */
    public final Input in = new Input();
    /** How hot the guns are, 0 to 1, seconds until cooked off guns work again, and until they start to cool. */
    public float heat, ventT, coolT;
    /** Seconds until the next shot, missile and roll can go, toward the next missile and the next roll, and of roll left. */
    public float gunCd, missileCd, evadeCd, reload, evadeRegen, rollT;
    /** Which way it rolls: 1 right, -1 left. */
    public float rollDir = 1;
    /** Seconds its railgun has been charging. */
    public float charge;
    /** Missiles, torpedoes or slugs, barrel rolls, and shield batteries left. */
    public int ammo, evades, batteries;
    /** Which gun fires next. */
    public int side;
    /** Who it is locking on to, or -1: a ship, or a body from World.BODY_ID up. How far along, and complete for how long. */
    public int target = -1;

    public float lockT, lockHeld;
    /**
     * For a person: the one computer pilot allowed to lock on to them now, or -1, and how long until another may try.
     */
    public int hunter = -1;

    public float calmT;
    /** How long that one has been at it, and how close to a lock it came. */
    float huntT, huntPeak;

    // ---- For the table after the match ----

    /** killsThisLife is since it last came back. */
    public int kills, deaths, shots, hits, bestStreak, killsThisLife;
    /** Damage done, and flags captured or seconds on the hill. */
    public float dealt, goals;
    /** How often each of the others shot it down. */
    public final int[] downedBy = new int[MatchSetup.MAX_SHIPS];
    /** Times it flew into something, rammed someone, hit with a missile, shook one off, and rolled. */
    public int crashes, rams, missileHits, shaken, rolls;
    /** Railgun shots, those that hit, and the farthest of these in meters. */
    public int rails, railHits;

    public float farthest;
    /** Seconds of boost. */
    public float boosted;
    /** What the table says about it (see Remark), and the number and the other pilot in that line. */
    public Remark remark = Remark.NONE;

    public int remarkN, remarkWho;

    /** Kills in a row, and the seconds left to add to them. */
    public int streak;

    public float streakT;

    // ---- What a computer pilot is up to (see Bot) ----

    /** Who it is after, seconds until it thinks again, and how well it aims. */
    public int goal = -1;

    public float thinkT, aim = 1;
    /** Seconds left of steering around something, of flying away to come back around, and of weaving under fire. */
    public float dodgeT, extendT, jinkT;
    /** Seconds left of breaking away, and how long someone has been on its tail. */
    public float breakT, chasedT;
    /** Where the stick goes while it dodges or weaves, and which way it flies away or breaks. */
    public float dodgeX, dodgeY, jinkX, jinkY;

    public final V3 extendDir = new V3(), breakDir = new V3();
    /** Whose course it is following with its eyes, and that course as far as it has noticed. */
    public int watched = -1;

    public final V3 seenVel = new V3();

    public void refit() {
        st = new Stats(loadout, perks, twist, fighter);
    }

    /** The name shown to players. Aces get one of their own. */
    public String label() {
        return ace ? "ACE " + Spawner.ACES[id % Spawner.ACES.length] : name;
    }

    public boolean cloaked() {
        return cloakT > 0;
    }

    public void setLoadout(Loadout l) {
        loadout = l;
        fighter = in.wantsFighter(l);
        refit();
    }
}
