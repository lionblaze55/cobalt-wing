package io.github.lionblaze55.cobaltwing.content;

/** The ships and what they can do. The first four are for people, the rest are the Hollow, flown only by the enemy. */
public final class ShipClass {
    public static final int DART = 0, TALON = 1, BROADSIDE = 2, BULWARK = 3, DRONE = 4, RAIDER = 5, HUNTER = 6;

    /** How many of them people can pick. */
    public static final int PLAYABLE = 4;

    public static final ShipClass[] ALL = {
        new ShipClass("DART", "Gives up heavy weapons and shields for speed and agility.")
                .toughness(78, 68)
                .flight(165, 1.5f, 3.4f)
                .carries(2, 1, 2)
                .shape(0, new float[][] {{-2.2f, -1.1f, -8}, {2.2f, -1.1f, -8}}),
        new ShipClass("TALON", "Carries more missiles and a targeting system that locks faster.")
                .toughness(100, 90)
                .flight(140, 1.25f, 3f)
                .carries(2, 2, 2)
                .shape(3, new float[][] {{-1.3f, -.5f, -8}, {1.3f, -.5f, -8}}),
        new ShipClass("BROADSIDE", "A bigger reactor powers double the pulse lasers.")
                .toughness(95, 72)
                .flight(136, 1.2f, 2.9f)
                .carries(4, 1, 2)
                .shape(5, new float[][] {{-3.5f, 1.64f, -8}, {3.5f, 1.64f, -8}, {-3.5f, .96f, -8}, {3.5f, .96f, -8}}),
        new ShipClass("BULWARK", "Extra shield generators. Takes far more punishment.")
                .toughness(150, 180)
                .flight(122, 1.05f, 2.6f)
                .carries(2, 1, 3)
                .shape(2, new float[][] {{-.95f, -.52f, -8}, {.95f, -.52f, -8}}),
        // The Hollow.
        new ShipClass("DRONE", "")
                .toughness(45, 0)
                .flight(110, 0.9f, 3f)
                .carries(1, 0, 0)
                .shape(8, new float[][] {{0, 0, -3}}),
        new ShipClass("RAIDER", "")
                .toughness(70, 35)
                .flight(130, 1.1f, 3f)
                .carries(1, 1, 0)
                .shape(9, new float[][] {{0, -.1f, -6}}),
        new ShipClass("HUNTER", "")
                .toughness(90, 70)
                .flight(145, 1.4f, 3f)
                .carries(2, 1, 0)
                .fighter()
                .shape(10, new float[][] {{-1.55f, -.1f, -8}, {1.55f, -.1f, -8}}),
    };

    public final String name, blurb;
    public float hull, shield;
    /** Meters and radians a second. */
    public float speed, turn, roll;
    /** How many of each it has room for. */
    public int guns, pylons, modules;
    /** The flight model it comes with: true rolls and pulls, false banks to turn. The first four can fly either way. */
    public boolean fighter;
    /** Which of the models in Ships it wears. */
    public int shape;
    /**
     * Where its shots start: x, y, z. They leave its guns in turn. Each is in line with a barrel on the model, a little
     * way ahead of it, so that a shot isn't born in the pilot's face.
     */
    public float[][] muzzles;

    private ShipClass(String name, String blurb) {
        this.name = name;
        this.blurb = blurb;
    }

    private ShipClass toughness(float hull, float shield) {
        this.hull = hull;
        this.shield = shield;
        return this;
    }

    /** Speed in meters a second, turn and roll in radians a second, all before the game's pace. See Flight. */
    private ShipClass flight(float speed, float turn, float roll) {
        this.speed = speed;
        this.turn = turn;
        this.roll = roll;
        return this;
    }

    private ShipClass carries(int guns, int pylons, int modules) {
        this.guns = guns;
        this.pylons = pylons;
        this.modules = modules;
        return this;
    }

    private ShipClass fighter() {
        fighter = true;
        return this;
    }

    private ShipClass shape(int shape, float[][] muzzles) {
        this.shape = shape;
        this.muzzles = muzzles;
        return this;
    }
}
