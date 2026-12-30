package io.github.lionblaze55.cobaltwing.core;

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
        new ShipModule("SHIELD GENERATOR", "+45% shield, faster recharge."),
        new ShipModule("SHIELD BATTERY", "2 instant shield refills. Button in flight."),
        new ShipModule("DEFENSE MATRIX", "+2 barrel rolls that recharge faster, 25% less blast damage."),
        new ShipModule("AFTERBURNER", "Twice the boost, and it recharges faster."),
        new ShipModule("THRUSTERS", "+18% turn and roll rate."),
        new ShipModule("COMPUTER", "Locks 40% faster. Gun assist reaches wider."),
        new ShipModule("CLOAKING DEVICE", "6 seconds hidden from radar and locks."),
        new ShipModule("ARMOR PLATE", "+40% hull."),
    };
}
