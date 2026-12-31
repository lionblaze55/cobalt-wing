package io.github.lionblaze55.cobaltwing.content;

/** What can be fitted into a ship's module slots. Stats works out what each of them does. */
public record ShipModule(String name, String info) {
    public static final int NONE = 0,
            SHIELD = 1,
            BATTERY = 2,
            MATRIX = 3,
            BURNER = 4,
            THRUST = 5,
            COMPUTER = 6,
            CLOAK = 7,
            ARMOR = 8;

    public static final ShipModule[] ALL = {
        new ShipModule("EMPTY", "No module fitted."),
        new ShipModule("SHIELD GENERATOR", "+40% shield, faster recharge."),
        new ShipModule("SHIELD BATTERY", "2 cells, each gives back 65% shield at once."),
        new ShipModule("DEFENSE MATRIX", "+2 rolls, faster recharge, 40% less missile damage."),
        new ShipModule("AFTERBURNER", "Twice the boost, and it recharges faster."),
        new ShipModule("THRUSTERS", "+18% turn and roll rate."),
        new ShipModule("COMPUTER", "Locks 40% faster. Gun assist reaches wider."),
        new ShipModule("CLOAKING DEVICE", "Invisible for 4 s, or until you shoot. 30 s to recharge."),
        new ShipModule("ARMOR PLATE", "+50% hull."),
    };
}
