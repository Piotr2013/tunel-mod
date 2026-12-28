package pl.drogi;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

/** Jeden kurs taksowki zamowionej telefonem. */
final class Taxi {
    static final int PRICE = 8;
    static final int COMING = 0, WAITING = 1, DRIVING = 2, DONE = 3;
    final Player who;
    final BlockPos dest;
    final String name;
    final BlockPos pickup;
    int state = COMING;
    int timer;

    private Taxi(Player who, BlockPos dest, String name, BlockPos pickup) {
        this.who = who;
        this.dest = dest;
        this.name = name;
        this.pickup = pickup;
    }

    /** Zamawia auto. Zwraca je albo null, gdy nie ma dojazdu. */
    @Nullable
    static Vehicle order(ServerLevel level, Player p, BlockPos dest, String name) {
        for (Vehicle v : level.getEntitiesOfClass(Vehicle.class, p.getBoundingBox().inflate(200), v -> v.taxi != null && v.taxi.who == p && v.taxi.state != DONE)) {
            Drogi.say(p, "§eTaksówka już dla Ciebie jedzie: " + v.status() + ".");
            return null;
        }
        BlockPos here = RoadPath.nearest(level, p.blockPosition(), 12);
        if (here == null) {
            Drogi.say(p, "§eTaksówka nie dojedzie, stań do 12 bloków od drogi.");
            return null;
        }
        if (RoadPath.find(level, here.above(), dest, 14) == null) {
            Drogi.say(p, "§eTaksówkarz nie zna drogi do: " + name + ". Droga musi tam dochodzić.");
            return null;
        }
        BlockPos from = null;
        for (int i = 0; i < 10 && from == null; i++) {
            double a = level.random.nextDouble() * Math.PI * 2;
            int r = 16 + level.random.nextInt(24);
            BlockPos at = here.offset((int) (Math.cos(a) * r), 0, (int) (Math.sin(a) * r));
            BlockPos road = level.isLoaded(at) ? RoadPath.nearest(level, at, 4) : null;
            if (road != null && RoadPath.find(level, road.above(), here.above()) != null) from = road;
        }
        if (from == null) from = here;
        if (!Money.pay(p, PRICE)) {
            Drogi.say(p, "§cKurs kosztuje " + PRICE + " zł.");
            return null;
        }
        Vehicle car = Drogi.CAR.get().create(level);
        car.moveTo(from.getX() + 0.5, from.getY() + 1, from.getZ() + 0.5, 0, 0);
        car.setColor(0xF2C230);
        level.addFreshEntity(car);
        Staff s = Drogi.STAFF.get().create(level);
        s.moveTo(car.position());
        s.become(Staff.Role.TAXI, from);
        level.addFreshEntity(s);
        s.startRiding(car, true);
        s.setNoAi(true);
        car.taxi = new Taxi(p, dest, name, here);
        Drogi.say(p, "§6Taksówka jedzie! §fKurs do: " + name + ". Gdy podjedzie żółte auto, wsiądź.");
        return car;
    }

    boolean aboard(Vehicle car) {
        return who.getVehicle() == car;
    }

    /** Szyldy w okolicy, czyli miejsca, do ktorych mozna pojechac. */
    static List<BoardBlockEntity> places(ServerLevel level, BlockPos at) {
        return Places.all(level, at, 240, BoardBlockEntity.class).stream().filter(b -> !b.text.isBlank() && !level.getBlockState(b.getBlockPos()).is(Drogi.CITY_BOARD.get())).limit(18).toList();
    }
}
