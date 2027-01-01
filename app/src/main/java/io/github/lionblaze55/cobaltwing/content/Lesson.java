package io.github.lionblaze55.cobaltwing.content;

/**
 * The lessons of the two tutorials, in the order they are taught, and the words for them. core/School sets each one up
 * and decides when it is done, and game/Coach shows it.
 */
public enum Lesson {
    // ---- Boot Camp ----

    STEER(
            Tool.STEERING,
            5,
            "STEERING",
            "Turn the phone like a steering wheel. Tip the top edge CLIMB to climb. Fly through the rings.",
            "Put your left thumb down and drag it: left or right to turn, CLIMB to climb. Fly through the rings."),
    SPEED(
            Tool.THROTTLE,
            2,
            "SPEED",
            "Slide the gauge on the right all the way down. You fly slower and turn tighter.",
            null,
            "Now slide it back up to full speed."),
    BOOST(Tool.BOOST, 1, "BOOST", "Hold BOOST, or tap it once to keep it running. It refills when you let go."),
    GUNS(Tool.GUN, 2, "GUNS", "Line up the box on the drone and hold the gun button. Green means your shots will hit."),
    LEAD(
            Tool.NONE,
            2,
            "AIMING AHEAD",
            "These weave. The box is where the drone will be when your shots get there, so aim at the box."),
    HEAT(
            Tool.GUN,
            1,
            "HEAT",
            "Guns overheat if you never let go. Hold the gun button until they do.",
            null,
            "Lift your thumb. Tap the gun button once, as the needle crosses the green.",
            "Missed it, so they cooled by themselves. Overheat them again for another try."),
    HUNT(
            Tool.NONE,
            3,
            "ON YOUR OWN",
            "Three drones are out there. The red arrows point to the ones you can't see. Shoot them all down."),

    // ---- Dogfighting ----

    LOCK(
            Tool.RING,
            1,
            "LOCKING ON",
            "Keep the drone inside the big ring. White brackets close in, and stop flashing when you have a lock."),
    MISSILE(
            Tool.MISSILE,
            2,
            "MISSILES",
            "Hold a lock until the missile button lights up, then press it. Hit drones with two missiles."),
    ROLL(Tool.ROLL, 2, "ROLLING", "Steer to one side and press ROLL. You slide that way, out of the line of fire."),
    DODGE(
            Tool.ROLL,
            3,
            "DODGING MISSILES",
            "ENEMY LOCKING means a missile is next. When it gets close, press ROLL to shake it off.",
            null,
            "That one hit you. Wait until it is close, then press ROLL."),
    FIGHT(
            Tool.NONE,
            3,
            "A REAL FIGHT",
            "These shoot back. When you take hits, turn away. Your shield recharges once nothing has hit you for a few"
                    + " seconds.");

    /** What a lesson is about. It is on screen from that lesson on, and not before. */
    public enum Tool {
        NONE,
        STEERING,
        THROTTLE,
        BOOST,
        GUN,
        RING,
        MISSILE,
        ROLL
    }

    public static final Lesson[] BOOT_CAMP = {STEER, SPEED, BOOST, GUNS, LEAD, HEAT, HUNT},
            DOGFIGHTING = {LOCK, MISSILE, ROLL, DODGE, FIGHT};

    public final Tool tool;
    /** How often it has to be done. */
    public final int times;

    public final String title;
    private final String tilt, stick;
    private final String[] later;

    Lesson(Tool tool, int times, String title, String text) {
        this(tool, times, title, text, null);
    }

    /**
     * stick is for those who steer with the touch stick, if that needs other words. later is what to say when the
     * lesson gets to its next part.
     */
    Lesson(Tool tool, int times, String title, String tilt, String stick, String... later) {
        this.tool = tool;
        this.times = times;
        this.title = title;
        this.tilt = tilt;
        this.stick = stick;
        this.later = later;
    }

    /** What to say. part counts from 0. */
    public String text(int part, boolean tilting) {
        return part > 0 ? later[part - 1] : tilting || stick == null ? tilt : stick;
    }
}
