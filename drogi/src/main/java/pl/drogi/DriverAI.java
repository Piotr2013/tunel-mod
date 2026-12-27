package pl.drogi;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Villager za kierownica: trasa po przystankach, a w radiowozie patrol i poscig. */
final class DriverAI {
    private final Vehicle v;
    @Nullable private List<BlockPos> path;
    private int at;
    private int wait;
    private int still;
    private int blocked;
    private Vec3 lastPos = Vec3.ZERO;
    @Nullable private Vehicle suspect;
    private int caught;

    DriverAI(Vehicle v) {
        this.v = v;
    }

    void tick() {
        if (v.kind == Kind.POLICE && chase()) return;
        if (wait > 0) {
            wait--;
            brake();
            return;
        }
        if (!v.route.isEmpty()) deliver();
        else if (v.kind == Kind.POLICE) patrol();
        else brake();
    }

    private void brake() {
        v.speed = Math.max(0, v.speed - 0.08);
    }

    private void setPath(@Nullable List<BlockPos> p) {
        path = p;
        at = 0;
        still = 0;
    }

    private void deliver() {
        v.stop = Math.floorMod(v.stop, v.route.size());
        BlockPos stop = v.route.get(v.stop);
        if (path == null) {
            setPath(RoadPath.find(v.level(), v.blockPosition(), stop));
            if (path == null) {
                wait = 100; // brak drogi albo mapa nie jest wczytana
                return;
            }
        }
        if (follow(v.kind.speed * 0.6)) {
            StopBlock.transfer(v.level(), stop, v.trunk);
            path = null;
            v.stop = (v.stop + 1) % v.route.size();
            wait = 40;
        }
    }

    private void patrol() {
        if (path == null) {
            BlockPos c = v.blockPosition();
            for (int i = 0; i < 6 && path == null; i++) {
                BlockPos p = c.offset(v.getRandom().nextInt(81) - 40, 0, v.getRandom().nextInt(81) - 40);
                BlockPos road = v.level().isLoaded(p) ? RoadPath.nearest(v.level(), p, 4) : null;
                if (road != null && road.distSqr(c) > 100) setPath(RoadPath.find(v.level(), c, road));
            }
            if (path == null) {
                wait = 60;
                return;
            }
        }
        if (follow(0.5)) {
            path = null;
            wait = 20;
        }
    }

    // ---- policja ----

    private boolean chase() {
        if (v.tickCount % 10 == 0 && suspect == null) suspect = Police.findSuspect(v);
        if (suspect == null || suspect.isRemoved() || suspect.wanted <= 0 || suspect.distanceToSqr(v) > 96 * 96) {
            if (suspect != null) path = null;
            suspect = null;
            caught = 0;
            v.setSiren(false);
            return false;
        }
        v.setSiren(true);
        Police.siren(v);
        double dist = Math.sqrt(suspect.distanceToSqr(v));
        if (dist < 7 && suspect.measured < 0.06) {
            brake();
            if (++caught > 30) Police.fine(suspect);
            return true;
        }
        caught = 0;
        if (path == null || v.tickCount % 20 == 0) setPath(RoadPath.find(v.level(), v.blockPosition(), suspect.blockPosition()));
        if (path == null || dist < 9) steerTo(suspect.position(), dist < 6 ? Math.min(v.kind.speed, suspect.measured) : v.kind.speed);
        else follow(v.kind.speed);
        return true;
    }

    // ---- prowadzenie ----

    /** Jedzie po trasie, zwraca true na koncu. */
    private boolean follow(double max) {
        while (at < path.size() && flat(path.get(at)) < 2.2) at++;
        if (at >= path.size()) {
            v.speed = Math.min(v.speed, 0.1);
            return true;
        }
        int next = Math.min(at + 2, path.size() - 1);
        Vec3 to = Vec3.atBottomCenterOf(path.get(next));
        if (next < path.size() - 1) to = keepRight(to, path.get(Math.max(0, next - 1)), path.get(next));
        double left = path.size() - at;
        double target = Math.min(max, 0.12 + left * 0.05);
        if (obstacle()) {
            blocked++;
            brake();
            still = 0;
            return false;
        }
        blocked = 0;
        steerTo(to, target);
        still = v.position().distanceToSqr(lastPos) < 0.0009 ? still + 1 : 0;
        lastPos = v.position();
        if (still > 100) { // utknal: wraca na srodek drogi
            BlockPos p = path.get(at);
            v.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, v.getYRot(), 0);
            still = 0;
        }
        return false;
    }

    private double flat(BlockPos p) {
        return Vec3.atBottomCenterOf(p).subtract(v.position()).horizontalDistance();
    }

    /** Ruch prawostronny, jesli droga jest dosc szeroka. */
    private Vec3 keepRight(Vec3 to, BlockPos a, BlockPos b) {
        int dx = Integer.signum(b.getX() - a.getX()), dz = Integer.signum(b.getZ() - a.getZ());
        if (dx != 0 && dz != 0 || dx == 0 && dz == 0) return to;
        BlockPos road = b.below();
        boolean wide = RoadPath.isRoad(v.level(), road.offset(-dz, 0, dx)) && RoadPath.isRoad(v.level(), road.offset(-dz * 2, 0, dx * 2));
        return wide ? to.add(-dz, 0, dx) : to;
    }

    private void steerTo(Vec3 to, double target) {
        Vec3 d = to.subtract(v.position());
        float want = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG);
        float diff = Mth.wrapDegrees(want - v.getYRot());
        v.setYRot(v.getYRot() + Mth.clamp(diff, -9, 9));
        double t = Math.abs(diff) > 60 ? Math.min(target, 0.1) : Math.abs(diff) > 20 ? Math.min(target, 0.25) : target;
        v.speed += Mth.clamp(t - v.speed, -0.08, 0.03);
    }

    private boolean obstacle() {
        Level level = v.level();
        Vec3 f = v.forward();
        boolean stop = false;
        for (int i = 1; i <= 6; i++) {
            for (int w = -1; w <= 1; w++) {
                BlockPos p = BlockPos.containing(v.getX() + f.x * i - f.z * w, v.getY() + 0.5, v.getZ() + f.z * i + f.x * w);
                BlockState s = level.getBlockState(p);
                if (s.getBlock() instanceof GateArmBlock && !s.getValue(GateArmBlock.OPEN)) {
                    BlockPos post = GateArmBlock.post(level, p);
                    if (post != null) GatePostBlock.openFor(level, post, 40); // kierowcy maja abonament
                    stop |= i <= 4;
                } else if (s.getBlock() instanceof GarageDoorBlock && !s.getValue(GarageDoorBlock.OPEN)) {
                    GarageDoorBlock.openFor(level, p, 40);
                    stop |= i <= 4;
                }
            }
        }
        if (stop || blocked > 200) return stop;
        double reach = v.kind == Kind.TRUCK ? 3.4 : 2.8;
        AABB front = AABB.ofSize(v.position().add(f.x * reach, 0.9, f.z * reach), 1.8, 1.4, 1.8);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, front)) if (e.getVehicle() == null) return true;
        for (Vehicle o : level.getEntitiesOfClass(Vehicle.class, front, o -> o != v)) {
            if (o.forward().dot(f) > 0.3) return true; // tylko auta jadace w te sama strone
        }
        return false;
    }
}
