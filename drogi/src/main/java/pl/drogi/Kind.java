package pl.drogi;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;

/** speed w blokach na tick; razy 72 daje km/h. */
public enum Kind {
    CAR(27, 4, 1.0), TRUCK(54, 2, 0.65), POLICE(27, 4, 1.2);

    final int slots;
    final int seats;
    final double speed;

    Kind(int slots, int seats, double speed) {
        this.slots = slots;
        this.seats = seats;
        this.speed = speed;
    }

    Item item() {
        return switch (this) {
            case CAR -> Drogi.CAR_ITEM.get();
            case TRUCK -> Drogi.TRUCK_ITEM.get();
            case POLICE -> Drogi.POLICE_ITEM.get();
        };
    }

    public EntityType<Vehicle> type() {
        return switch (this) {
            case CAR -> Drogi.CAR.get();
            case TRUCK -> Drogi.TRUCK.get();
            case POLICE -> Drogi.POLICE.get();
        };
    }
}
