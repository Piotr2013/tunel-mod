package pl.drogi;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/** speed w blokach na tick; razy 72 daje km/h. */
public enum Kind {
    CAR(27, 4, 1.0, 1000), TRUCK(54, 2, 0.65, 1500), POLICE(27, 4, 1.2, 1000), VAN(27, 2, 0.85, 1000), SPORT(27, 2, 1.4, 1200), SUV(54, 4, 0.95, 1300),
    FIRETRUCK(27, 2, 1.0, 1500), AMBULANCE(27, 3, 1.15, 1200), MAIL(27, 2, 0.95, 1000), BUS(27, 9, 0.8, 2000),
    PLANE(54, 4, 1.7, 6000), HELI(54, 5, 1.0, 5000), FIRE_HELI(27, 3, 0.95, 5000), MED_HELI(27, 4, 1.15, 5000),
    CARGO_HELI(54, 2, 0.95, 6000), BANK_HELI(27, 2, 1.05, 5000);

    final int slots;
    final int seats;
    final double speed;
    /** Pojemnosc baku, jednostka starcza na blok jazdy. */
    final int tank;

    Kind(int slots, int seats, double speed, int tank) {
        this.slots = slots;
        this.seats = seats;
        this.speed = speed;
        this.tank = tank;
    }

    /** Policja, straz i pogotowie: syrena, stale kolory i paliwo na koszt panstwa. */
    public boolean service() {
        return this == POLICE || this == FIRETRUCK || this == AMBULANCE;
    }

    public boolean air() {
        return this == PLANE || helicopter();
    }

    public boolean helicopter() {
        return this == HELI || this == CARGO_HELI || this == BANK_HELI || rescue();
    }

    /** Helikoptery, ktorymi latają tez villagerzy. */
    public boolean rescue() {
        return this == FIRE_HELI || this == MED_HELI;
    }

    /** Dlugie i wysokie. */
    public boolean big() {
        return this == TRUCK || this == FIRETRUCK || this == BUS;
    }

    /** Tych pojazdow nie da sie malowac. */
    boolean ownColors() {
        return service() || this == VAN || this == MAIL || this == BUS || air() && this != PLANE && this != HELI;
    }

    Item item() {
        return switch (this) {
            case CAR -> Drogi.CAR_ITEM.get();
            case TRUCK -> Drogi.TRUCK_ITEM.get();
            case POLICE -> Drogi.POLICE_ITEM.get();
            case VAN -> Drogi.VAN_ITEM.get();
            case SPORT -> Drogi.SPORT_ITEM.get();
            case SUV -> Drogi.SUV_ITEM.get();
            case FIRETRUCK -> Drogi.FIRETRUCK_ITEM.get();
            case AMBULANCE -> Drogi.AMBULANCE_ITEM.get();
            case MAIL -> Drogi.MAIL_VAN_ITEM.get();
            case BUS -> Drogi.BUS_ITEM.get();
            case PLANE -> Drogi.PLANE_ITEM.get();
            case HELI -> Drogi.HELI_ITEM.get();
            case FIRE_HELI -> Drogi.FIRE_HELI_ITEM.get();
            case MED_HELI -> Drogi.MED_HELI_ITEM.get();
            case CARGO_HELI -> Drogi.CARGO_HELI_ITEM.get();
            case BANK_HELI -> Drogi.BANK_HELI_ITEM.get();
        };
    }

    public EntityType<Vehicle> type() {
        return switch (this) {
            case CAR -> Drogi.CAR.get();
            case TRUCK -> Drogi.TRUCK.get();
            case POLICE -> Drogi.POLICE.get();
            case VAN -> Drogi.VAN.get();
            case SPORT -> Drogi.SPORT.get();
            case SUV -> Drogi.SUV.get();
            case FIRETRUCK -> Drogi.FIRETRUCK.get();
            case AMBULANCE -> Drogi.AMBULANCE.get();
            case MAIL -> Drogi.MAIL_VAN.get();
            case BUS -> Drogi.BUS.get();
            case PLANE -> Drogi.PLANE.get();
            case HELI -> Drogi.HELI.get();
            case FIRE_HELI -> Drogi.FIRE_HELI.get();
            case MED_HELI -> Drogi.MED_HELI.get();
            case CARGO_HELI -> Drogi.CARGO_HELI.get();
            case BANK_HELI -> Drogi.BANK_HELI.get();
        };
    }
}
