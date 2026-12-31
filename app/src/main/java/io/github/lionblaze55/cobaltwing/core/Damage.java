package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Mission;
import io.github.lionblaze55.cobaltwing.content.ShipClass;

/** What a hit does, and who gets the credit. */
public final class Damage {
    private final World world;

    /** Instead of a ship's id: it flew into something. Turrets and explosions are -1. */
    static final int CRASH = -2;

    Damage(World world) {
        this.world = world;
    }

    // ---- Ships ----

    /**
     * Damage to a ship: the shield first, then the hull. by is the ship it came from, or -1 or CRASH. warhead: it was a
     * missile, a torpedo or an explosion, which a Defense Matrix takes some of.
     */
    public void hurt(Ship s, float d, int by, boolean warhead) {
        if (!s.alive) {
            return;
        }
        if (warhead) {
            d *= s.st.warheadScale;
        }
        if (world.cfg.twist == Daily.GLASS && d < 1000) {
            d *= s.human ? 1.5f : 2;
        }
        credit(by, s.team, Math.min(d, s.shield + s.hull));
        s.regenDelay = s.st.regenDelay;
        s.hitFlash = 1;
        if (s.shield > 0) {
            float a = Math.min(s.shield, d);
            s.shield -= a;
            d -= a;
        }
        s.hull -= d;
        if (s.hull <= 0) {
            kill(s, by);
        }
    }

    float scale(float d, int owner, Ship victim) {
        // Difficulty only softens AI fire against people. Player-versus-player damage is never scaled.
        Ship attacker = owner >= 0 && owner < world.ships.size() ? world.ships.get(owner) : null;
        boolean aiFire = attacker == null || attacker.bot;
        if (victim.human && aiFire) {
            return d * Difficulty.ALL[world.skill(attacker)].damage;
        }
        if ((world.cfg.mode == World.MODE_CAMPAIGN || world.cfg.mode == World.MODE_SURVIVAL)
                && victim.team == 0
                && aiFire) {
            return d * Difficulty.ALL[world.cfg.difficulty].damage;
        }
        return d;
    }

    /** Counts a hit for whoever fired it. */
    void landed(int by) {
        if (world.state == World.RUNNING && by >= 0 && by < world.ships.size()) {
            world.ships.get(by).hits++;
        }
    }

    /** Notes damage done to the other side. Nothing counts once the match is over. */
    private void credit(int by, int team, float d) {
        if (world.state == World.RUNNING && by >= 0 && by < world.ships.size() && world.ships.get(by).team != team) {
            world.ships.get(by).dealt += Math.max(0, d);
        }
    }

    /** A ship is shot down. by is the ship that did it, or -1 or CRASH. */
    private void kill(Ship s, int by) {
        // The fight goes on behind the score sheet, but the score doesn't.
        boolean counts = world.state == World.RUNNING;
        s.alive = false;
        s.charge = 0;
        if (counts) {
            s.deaths++;
        }
        s.hull = 0;
        s.shield = 0;
        world.emit(Event.BOOM, s.id, 40, s.pos.x, s.pos.y, s.pos.z, s.vel.x, s.vel.y, s.vel.z);
        int ram = world.collisions.ramming ? 1 : 0;
        world.emit(Event.KILL, Math.max(-1, by), s.id, s.pos.x, s.pos.y, s.pos.z, ram, 0, 0);
        world.flags.drop(s);
        Ship killer = counts && by >= 0 && by < world.ships.size() ? world.ships.get(by) : null;
        if (by == CRASH && counts) {
            s.crashes++;
        }
        if (killer != null && killer.team != s.team) {
            score(killer, s);
            reward(killer, s);
        } else if (counts && killer == null && world.cfg.mode == World.MODE_TDM) {
            world.score[1 - s.team]++; // Crashes count for the other side.
        }
        if (s.lives > 0) {
            s.lives--;
        }
        s.respawnT = comesBack(s) ? (world.cfg.mode == World.MODE_SURVIVAL ? 7 : 4) : 0;
    }

    /** What the table after the match and the score keep of a kill. */
    private void score(Ship killer, Ship s) {
        killer.kills++;
        if (killer.id < s.downedBy.length) {
            s.downedBy[killer.id]++;
        }
        if (world.collisions.ramming) {
            killer.rams++;
        }
        world.lastKill = killer.id;
        if (world.firstKill < 0) {
            world.firstKill = killer.id;
        }
        if (killer.human) {
            world.points += switch (s.loadout.ship) {
                case ShipClass.HUNTER -> 200;
                case ShipClass.RAIDER -> 150;
                default -> 100;
            };
            world.points += s.ace ? 300 : 0;
        }
        if (world.cfg.mode == World.MODE_TDM) {
            world.score[killer.team]++;
        }
    }

    /** A kill pays: shield back, a missile, a full boost tank. Kills in a row pay more. */
    private void reward(Ship killer, Ship s) {
        killer.streak++;
        killer.streakT = 10;
        killer.bestStreak = Math.max(killer.bestStreak, ++killer.killsThisLife);
        float back = Math.min(.65f, .25f + .1f * killer.streak + (s.ace ? .4f : 0));
        killer.shield = Math.min(killer.st.shield, killer.shield + killer.st.shield * back);
        killer.ammo = Math.min(killer.st.ammo, killer.ammo + 1);
        killer.fuel = 1;
        if (s.ace && world.authoritative) {
            world.comm("VARGA: Ace down. Good shooting.");
        }
    }

    /** Whether a ship that was just shot down gets another. Lives below 0 never run out. */
    private boolean comesBack(Ship s) {
        if (s.lives == 0) {
            return false;
        }
        return switch (world.cfg.mode) {
            case World.MODE_TDM, World.MODE_CTF, World.MODE_KOTH -> true;
            case World.MODE_SURVIVAL -> s.team == 0;
            case World.MODE_CAMPAIGN -> s.human;
            default -> false;
        };
    }

    // ---- Everything else ----

    /** Damage to anything that isn't a fighter. by is the ship it came from, or -1. */
    void hurtBody(Body o, float d, int by) {
        if (!o.destructible() || o.guarded) {
            return;
        }
        if (world.cfg.twist == Daily.GLASS) {
            d *= 2;
        }
        if (world.cfg.mode == World.MODE_CAMPAIGN && o.team == 0) {
            d *= Difficulty.ALL[world.cfg.difficulty].damage;
        }
        credit(by, o.team, Math.min(d, o.hp));
        o.hp -= d;
        if (o.hp <= 0) {
            wreck(o, by);
        }
    }

    /** Something that isn't a fighter is destroyed. */
    private void wreck(Body o, int by) {
        o.alive = false;
        o.hp = 0;
        world.emit(Event.BOOM, -1, (int) Math.min(255, o.radius * 3), o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
        world.emit(Event.KILL, by, World.BODY_ID + o.id, o.pos.x, o.pos.y, o.pos.z, 0, 0, 0);
        Ship killer = by >= 0 && by < world.ships.size() ? world.ships.get(by) : null;
        if (killer != null && killer.human && o.team != killer.team) {
            world.points += o.kind == Body.TURRET ? 50 : 200;
        }
        if (o.kind == Body.REACTOR) {
            Body ship = world.bodies.get(o.parent);
            ship.dyingT = 6;
            ship.dyingBy = by;
        }
        announce(o);
        if (o.kind == Body.CORE) {
            world.escapeT = 40;
            world.comm("VARGA: Core is going critical. Get clear, 40 seconds!");
        }
        for (Missile m : world.missiles) {
            if (m.target == World.BODY_ID + o.id) {
                m.target = -1;
            }
        }
    }

    /** What command has to say about something that was just destroyed. */
    private void announce(Body o) {
        boolean coreRun = world.mission != null && world.mission.objective == Mission.CORE_RUN;
        if (o.kind == Body.ENGINE) {
            int left = 0;
            for (Body b : world.bodies) {
                if (b.parent == o.parent && b.kind == Body.ENGINE && b.alive) {
                    left++;
                }
            }
            world.comm(
                    left > 0
                            ? "VARGA: Engine down. " + left + " to go."
                            : "VARGA: She's dead in space and the shield is down. Hit the reactor, at the end of"
                                    + " the trench!");
        } else if (o.kind == Body.REACTOR) {
            world.comm("VARGA: Reactor breach! She's going up. Get clear!");
        } else if (o.kind == Body.TURRET && coreRun) {
            int left = world.coreTurrets();
            world.comm(
                    left > 0
                            ? "VARGA: Turret down. " + left + " to go."
                            : "VARGA: The shield is down! Hit the core, on the roof of the citadel.");
        } else if (world.authoritative && o.team == 1 && o.kind != Body.TURRET) {
            world.comm("VARGA: " + o.name + " destroyed.");
        }
        if (world.authoritative && o.team == 0) {
            world.comm("VARGA: We lost " + o.name + "!");
        }
    }
}
