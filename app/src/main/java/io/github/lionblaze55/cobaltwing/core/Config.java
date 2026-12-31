package io.github.lionblaze55.cobaltwing.core;

import io.github.lionblaze55.cobaltwing.content.Difficulty;
import io.github.lionblaze55.cobaltwing.content.Mission;
import java.util.ArrayList;

/** Everything there is to say about a match before it starts. The same config and seed always give the same arena. */
public final class Config {
    /** env and mission are places in Env.ALL and Mission.ALL. */
    public int mode = World.MODE_TDM, env, mission, difficulty = Difficulty.PILOT;

    public long seed = 7;
    public ArrayList<Slot> roster = new ArrayList<>();
    /** Kills to win a team deathmatch, and seconds for the modes with a clock. */
    public int scoreLimit = 15;

    public float timeLimit = 480;

    /** The daily patrol: a mission that is not in the campaign, and the day's twist. */
    public Mission custom;

    public int twist;
}
