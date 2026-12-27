package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * Przejazdzka mieszkanca autem z wlasnego garazu. Zleca ja mod Wioska, wpisujac w danych kierowcy KEY:
 * garaz (znacznik), kier (strona wyjazdu, 2D) i opcjonalnie cel (sklep). Po powrocie kierowca wysiada, a wpis znika.
 */
final class HouseTrip {
    static final String KEY = "drogi_jazda";
    private static final int TIMEOUT = 4800;

    static boolean active(Vehicle v) {
        return v.mobDriver() != null && v.mobDriver().getPersistentData().contains(KEY);
    }

    static BlockPos park(CompoundTag t) {
        return BlockPos.of(t.getLong("garaz")).relative(out(t).getOpposite(), 2);
    }

    static BlockPos front(CompoundTag t) {
        return BlockPos.of(t.getLong("garaz")).relative(out(t), 3);
    }

    static Direction out(CompoundTag t) {
        return Direction.from2DDataValue(t.getInt("kier"));
    }

    /** Jeden krok. Etapy: 0 wyjazd z garazu, 1 droga do celu, 2 powrot, 3 podjazd, 4 parkowanie. */
    static void tick(Vehicle v, DriverAI ai) {
        Mob m = v.mobDriver();
        CompoundTag t = m.getPersistentData().getCompound(KEY);
        int stage = t.getInt("etap"), time = t.getInt("czas") + 1;
        t.putInt("czas", time);
        if (time > TIMEOUT) {
            finish(v, m, t);
            return;
        }
        BlockPos front = front(t);
        switch (stage) {
            case 0 -> {
                ai.status = "Wyjeżdża z garażu";
                if (!ai.roll(Vec3.atBottomCenterOf(front), 0.18)) return;
                BlockPos goal = t.contains("cel") ? BlockPos.of(t.getLong("cel")) : RoadPath.far(v.level(), front, v.getRandom());
                if (goal == null || !ai.plan(front, goal, 10)) {
                    finish(v, m, t);
                    Payroll.near(v.level(), front, "§e" + m.getName().getString() + " nie ma gdzie pojechać. Doprowadź drogę do 6 bloków od garażu.");
                    return;
                }
                t.putInt("etap", 1);
            }
            case 1 -> {
                ai.status = t.contains("cel") ? "Jedzie do sklepu" : "Jedzie na przejażdżkę";
                if (!ai.resume(t.contains("cel") ? BlockPos.of(t.getLong("cel")) : null, 10)) return;
                ai.rest(100);
                t.putInt("etap", 2);
            }
            case 2 -> {
                ai.status = "Wraca do domu";
                if (ai.resume(front, 8)) t.putInt("etap", 3);
            }
            case 3 -> {
                ai.status = "Parkuje w garażu";
                if (ai.roll(Vec3.atBottomCenterOf(front), 0.18)) t.putInt("etap", 4);
            }
            default -> {
                if (ai.roll(Vec3.atBottomCenterOf(park(t)), 0.14)) finish(v, m, t);
            }
        }
    }

    private static void finish(Vehicle v, Mob m, CompoundTag t) {
        BlockPos p = park(t), door = front(t);
        v.speed = 0;
        v.tolls = 0;
        v.setFuel(v.tank());
        m.stopRiding();
        m.getPersistentData().remove(KEY);
        v.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, out(t).toYRot(), 0); // przodem do nastepnego wyjazdu
        m.moveTo(door.getX() + 0.5, door.getY(), door.getZ() + 0.5);
    }

    private HouseTrip() {}
}
