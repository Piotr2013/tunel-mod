package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Znaki i swiatla widziane przez jednego kierowce. */
final class Signs {
    private static final int AHEAD = 12;
    private static final int SIDE = 6;
    private static final int LIMIT_RANGE = 40;

    record Seen(BlockPos pos, BlockState state) {}

    private final Vehicle v;
    private List<Seen> seen = List.of();
    private int scanned = -100;
    @Nullable private BlockPos limitSign;
    private int limit = LimitSignBlock.DEFAULT;
    @Nullable private BlockPos passed;
    private int waited;
    /** Auto stoi przed znakiem, swiatlem albo pieszym. */
    boolean holding;
    String why = "";

    Signs(Vehicle v) {
        this.v = v;
    }

    private static boolean isSign(Block b) {
        return b instanceof LimitSignBlock || b instanceof TrafficLightBlock || b instanceof RoadSignBlock;
    }

    /** Kierunek jazdy albo null, gdy auto jest w polowie zakretu. */
    @Nullable
    private static Direction heading(Vehicle v) {
        Direction d = Direction.fromYRot(v.getYRot());
        Vec3 f = v.forward();
        return f.x * d.getStepX() + f.z * d.getStepZ() > 0.85 ? d : null;
    }

    /** Odleglosc znaku przed srodkiem auta. */
    private static double ahead(Vehicle v, BlockPos p, Direction d) {
        return (p.getX() + 0.5 - v.getX()) * d.getStepX() + (p.getZ() + 0.5 - v.getZ()) * d.getStepZ();
    }

    /** Znaki ustawione przodem do auta jadacego w kierunku d. */
    private static List<Seen> scan(Vehicle v, Direction d, int from, int to) {
        List<Seen> out = new ArrayList<>();
        Direction side = d.getClockWise();
        BlockPos at = v.blockPosition();
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int a = from; a <= to; a++) for (int s = -SIDE; s <= SIDE; s++) for (int y = -1; y <= 3; y++) {
            p.set(at.getX() + d.getStepX() * a + side.getStepX() * s, at.getY() + y, at.getZ() + d.getStepZ() * a + side.getStepZ() * s);
            if (!v.level().isLoaded(p)) continue;
            BlockState b = v.level().getBlockState(p);
            if (isSign(b.getBlock()) && b.getValue(LimitSignBlock.FACING) == d.getOpposite()) out.add(new Seen(p.immutable(), b));
        }
        return out;
    }

    /** Czy na skrzyzowaniu nikt nie jedzie w poprzek. */
    private boolean clear(Direction d) {
        AABB zone = AABB.ofSize(v.position().add(d.getStepX() * 9, 1, d.getStepZ() * 9), 18, 4, 18);
        for (Vehicle o : v.level().getEntitiesOfClass(Vehicle.class, zone, o -> o != v && o.measured > 0.05)) {
            Vec3 f = o.forward();
            if (Math.abs(f.x * d.getStepX() + f.z * d.getStepZ()) < 0.6) return false;
        }
        return true;
    }

    private boolean pedestrian(BlockPos sign, Direction d) {
        Level level = v.level();
        AABB zone = new AABB(sign).inflate(d.getStepX() != 0 ? 2 : SIDE + 1, 2, d.getStepZ() != 0 ? 2 : SIDE + 1);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> e.getVehicle() == null && e.isAlive() && !e.isSpectator())) {
            if (level.getBlockState(BlockPos.containing(e.getX(), e.getY() - 0.3, e.getZ())).is(Drogi.ROAD)) return true;
        }
        return false;
    }

    /** Predkosc, na jaka pozwalaja przepisy; 0 oznacza postoj. */
    double obey(double target) {
        holding = false;
        if (v.siren() || v.heist != 0 || v.race != null) return target;
        Direction d = heading(v);
        if (d != null && v.tickCount - scanned >= 4) {
            scanned = v.tickCount;
            seen = scan(v, d, 0, AHEAD);
        }
        if (d != null) for (Seen s : seen) {
            if (s.state.getValue(LimitSignBlock.FACING) != d.getOpposite()) continue;
            double a = ahead(v, s.pos, d);
            double gap = a - (v.kind.big() ? 3.8 : 2.6);
            if (gap < -1.6 || a < 0) continue; // przod auta minal juz linie
            Block b = s.state.getBlock();
            if (b instanceof LimitSignBlock) {
                if (a < 4) {
                    limitSign = s.pos;
                    limit = LimitSignBlock.KMH[s.state.getValue(LimitSignBlock.LIMIT)];
                }
            } else if (b instanceof TrafficLightBlock) {
                int now = TrafficLightBlock.now(v.level(), s.pos, s.state);
                boolean late = now == TrafficLightBlock.YELLOW && gap < v.speed * 5; // nie zdazy zahamowac
                if (now == TrafficLightBlock.OFF) target = Math.min(target, 0.35);
                else if (now != TrafficLightBlock.GREEN && !late) target = hold(target, gap, "Czeka na zielone światło");
            } else if (b instanceof RoadSignBlock r && !s.pos.equals(passed)) {
                switch (r.kind) {
                    case STOP -> {
                        target = hold(target, gap, "Zatrzymał się na STOP");
                        if (gap < 1 && v.speed < 0.02 && ++waited > 30 && (clear(d) || waited > 300)) done(s.pos);
                    }
                    case YIELD -> {
                        target = Math.min(target, 0.3);
                        if (gap < 5 && !clear(d) && waited < 300) {
                            target = hold(target, gap, "Ustępuje pierwszeństwa");
                            waited++;
                        } else if (gap < 0.8) done(s.pos);
                    }
                    case CROSSING -> {
                        target = Math.min(target, 30.0 / Vehicle.KMH);
                        if (waited < 300 && pedestrian(s.pos, d)) {
                            target = hold(target, gap, "Przepuszcza pieszego");
                            waited++;
                        }
                    }
                    case CHILDREN -> {
                        target = Math.min(target, 20.0 / Vehicle.KMH);
                        if (waited < 300 && pedestrian(s.pos, d)) {
                            target = hold(target, gap, "Przepuszcza dzieci");
                            waited++;
                        }
                    }
                    case ROUNDABOUT -> {
                        target = Math.min(target, 0.3);
                        if (gap < 5 && !clear(d) && waited < 300) {
                            target = hold(target, gap, "Ustępuje autom na rondzie");
                            waited++;
                        } else if (gap < 0.8) done(s.pos);
                    }
                    case WORKS -> target = Math.min(target, 20.0 / Vehicle.KMH);
                    case FIRE_EXIT -> {
                        target = Math.min(target, 30.0 / Vehicle.KMH);
                        if (waited < 600 && AlarmLightBlock.alarm(v.level(), s.pos)) {
                            target = hold(target, gap, "Przepuszcza wóz na sygnale");
                            waited++;
                        }
                    }
                    default -> { }
                }
            }
        }
        if (passed != null && passed.distToCenterSqr(v.position()) > 400) passed = null;
        if (!holding && waited > 0 && v.speed > 0.2) waited = 0;
        if (limitSign != null && !limitSign.closerThan(v.blockPosition(), LIMIT_RANGE)) limitSign = null;
        return Math.min(target, (limitSign == null ? LimitSignBlock.DEFAULT : limit) / (double) Vehicle.KMH);
    }

    private void done(BlockPos p) {
        passed = p;
        waited = 0;
        holding = false;
    }

    private double hold(double target, double gap, String text) {
        holding = true;
        why = text;
        return gap < 0.4 ? 0 : Math.min(target, gap * 0.12);
    }

    // ---- przepisy dla graczy ----

    /** Wykroczenie gracza w tej chwili albo null. */
    @Nullable
    static String offence(Vehicle v) {
        Direction d = heading(v);
        if (d == null || v.measured < 0.12) return null;
        for (Seen s : scan(v, d, -2, 2)) {
            double a = ahead(v, s.pos, d);
            if (a > 0 || a < -1.5) continue;
            if (s.state.getBlock() instanceof TrafficLightBlock && TrafficLightBlock.now(v.level(), s.pos, s.state) == TrafficLightBlock.RED) return "przejazd na czerwonym świetle";
            if (s.state.getBlock() instanceof RoadSignBlock r && r.kind == RoadSignBlock.Kind.NO_ENTRY) return "wjazd pod zakaz";
        }
        for (Seen s : scan(v, d.getOpposite(), -2, 2)) { // znak widziany od tylu
            double a = ahead(v, s.pos, d);
            if (a <= 0 && a >= -1.5 && s.state.getBlock() instanceof RoadSignBlock r && r.kind == RoadSignBlock.Kind.ONE_WAY) return "jazda pod prąd";
        }
        return null;
    }

    // ---- zakazy wjazdu przy szukaniu trasy ----

    /** Kratki drogi, przez ktore nie wolno przejechac w danym kierunku. */
    static Map<BlockPos, Direction> bans(Level level, BlockPos around) {
        Map<BlockPos, Direction> out = new HashMap<>();
        for (NoEntryBlockEntity be : Places.all(level, around, 160, NoEntryBlockEntity.class)) {
            BlockState sign = be.getBlockState();
            if (!(sign.getBlock() instanceof RoadSignBlock b)) continue;
            Direction go = sign.getValue(RoadSignBlock.FACING);
            if (b.kind == RoadSignBlock.Kind.NO_ENTRY) go = go.getOpposite(); // jednokierunkowa zabrania jazdy z drugiej strony
            List<BlockPos> left = row(level, be.getBlockPos().below(), go.getCounterClockWise()), right = row(level, be.getBlockPos().below(), go.getClockWise());
            boolean l = !left.isEmpty() && (right.isEmpty() || left.getFirst().distSqr(be.getBlockPos()) <= right.getFirst().distSqr(be.getBlockPos()));
            for (BlockPos p : l ? left : right) out.put(p, go);
        }
        return out;
    }

    private static List<BlockPos> row(Level level, BlockPos from, Direction side) {
        List<BlockPos> out = new ArrayList<>();
        for (int i = 1; i <= 12; i++) {
            BlockPos road = null;
            for (int y = 1; y >= -1 && road == null; y--) if (RoadPath.isRoad(level, from.relative(side, i).above(y))) road = from.relative(side, i).above(y);
            if (road != null) out.add(road);
            else if (!out.isEmpty() || i >= 4) break;
        }
        return out;
    }
}
