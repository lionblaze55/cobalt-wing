package io.github.lionblaze55.cobaltwing.content;

/** Survival upgrades. Each can be taken max times. Stats works out what each of them does. */
public record Perk(String name, String info, int max) {
    public static final int RATE = 0,
            DAMAGE = 1,
            SHIELD = 2,
            PLATING = 3,
            MAGAZINE = 4,
            TWIN = 5,
            ENGINES = 6,
            BOOST = 7,
            REGEN = 8;

    public static final Perk[] ALL = {
        new Perk("RAPID FIRE", "Guns fire 18% faster.", 3),
        new Perk("HEAVY ROUNDS", "Guns hit 20% harder.", 3),
        new Perk("BIGGER SHIELD", "25% more shield.", 3),
        new Perk("PLATING", "25% more hull, and a full repair now.", 3),
        new Perk("MAGAZINE", "50% more missiles, and a refill now.", 2),
        new Perk("TWIN RACK", "Missiles launch in pairs. Railguns hit 50% harder.", 1),
        new Perk("ENGINES", "7% faster and tighter turns.", 3),
        new Perk("BOOST TANK", "40% more boost.", 2),
        new Perk("FAST RECHARGE", "Shield comes back 40% faster.", 3),
    };
}
