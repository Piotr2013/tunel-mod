package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/** Villager w helikopterze gasniczym albo ratunkowym: leci prosto do celu, nad dachami. */
final class Pilot {
    static final int RANGE = 240;
    private final Vehicle v;
    String status = "Czeka na wezwanie";
    @Nullable private BlockPos fire;
    @Nullable private Staff casualty;
    @Nullable private BlockPos spot;
    private double cruise;
    private int timer;

    Pilot(Vehicle v) {
        this.v = v;
    }

    /** Najwyzszy blok kolumny; niewidzialne bariery sie nie licza. */
    static int top(Level level, int x, int z) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, 0, z);
        if (!level.isLoaded(p)) return level.getSeaLevel();
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (level.getBlockState(p.setY(y - 1)).is(Blocks.BARRIER)) while (y > level.getMinBuildHeight() && (level.getBlockState(p.setY(y - 1)).is(Blocks.BARRIER) || level.getBlockState(p).isAir())) y--;
        return y;
    }

    void tick() {
        var level = (ServerLevel) v.level();
        if (v.kind == Kind.HELI || v.kind == Kind.CARGO_HELI) cargo(level);
        else if (v.kind == Kind.BANK_HELI) bank(level);
        else if (v.kind == Kind.FIRE_HELI) firefight(level);
        else rescue(level);
    }

    // ---- latanie ----

    /** Leci nad punkt. land = na koncu siada, inaczej zawisa na wysokosci hover nad ziemia. true = jest na miejscu. */
    private boolean flyTo(Vec3 to, boolean land, double hover) {
        Vec3 d = to.subtract(v.position());
        double dist = d.horizontalDistance();
        int ground = top(v.level(), Mth.floor(v.getX()), Mth.floor(v.getZ()));
        if (v.tickCount % 10 == 0 || cruise == 0) {
            int high = Math.max(ground, top(v.level(), Mth.floor(to.x), Mth.floor(to.z)));
            for (int i = 1; i <= 5; i++) {
                double k = Math.min(1, i * 8 / Math.max(1, dist));
                high = Math.max(high, top(v.level(), Mth.floor(v.getX() + d.x * k), Mth.floor(v.getZ() + d.z * k)));
            }
            cruise = high + 8;
        }
        if (dist > 1.2) {
            float want = (float) (Mth.atan2(-d.x, d.z) * Mth.RAD_TO_DEG), diff = Mth.wrapDegrees(want - v.getYRot());
            v.setYRot(v.getYRot() + Mth.clamp(diff, -6, 6));
            boolean high = v.getY() > cruise - 2.5;
            double go = !high || Math.abs(diff) > 25 ? 0 : Math.min(v.maxSpeed() * 0.8, 0.04 + dist * 0.045);
            v.speed += Mth.clamp(go - v.speed, -0.05, 0.03);
            climb((cruise - v.getY()) * 0.08);
            return false;
        }
        v.speed *= 0.8;
        if (land) {
            if (v.onGround()) {
                v.lift = 0;
                return true;
            }
            climb(v.getY() - ground > 4 ? -0.3 : -0.12);
            return false;
        }
        double off = ground + hover - v.getY();
        climb(off * 0.08);
        return Math.abs(off) < 1.5;
    }

    private void climb(double want) {
        v.lift += Mth.clamp(Mth.clamp(want, -0.35, 0.35) - v.lift, -0.03, 0.03);
    }

    private void home() {
        if (v.home == null) v.home = v.blockPosition();
        Vec3 h = Vec3.atBottomCenterOf(v.home);
        if (v.onGround() && v.position().subtract(h).horizontalDistance() < 2) {
            v.speed = 0;
            v.lift = 0;
            v.setSiren(false);
            status = "Czeka na wezwanie";
            return;
        }
        status = "Wraca do bazy";
        v.setSiren(true);
        flyTo(h, true, 0);
    }

    // ---- transport ----

    /** Lata po przystankach z rozkladu: laduje, rozladowuje i czeka na wyplate, jak kierowca ciezarowki. */
    private void cargo(ServerLevel level) {
        if (v.route.isEmpty()) {
            home();
            if (v.onGround()) status = "Czeka na trasę. Kliknij przystanki rozkładem jazdy, a potem helikopter";
            return;
        }
        v.stop = Math.floorMod(v.stop, v.route.size());
        BlockPos stop = v.route.get(v.stop);
        if (v.unpaid) {
            status = "Czeka na wypłatę";
            v.speed = 0;
            v.lift = 0;
            v.setSiren(false);
            if (v.tickCount % 20 == 0 && Payroll.settle(v, stop)) next();
            return;
        }
        if (spot == null) spot = landing(level, stop, 3, 12);
        v.setSiren(true);
        status = "Leci na przystanek " + (v.stop + 1) + (v.trunk.isEmpty() ? "" : " z towarem");
        if (!flyTo(Vec3.atBottomCenterOf(spot), true, 0)) return;
        status = "Przeładowuje towar";
        if (++timer < 60) return;
        timer = 0;
        if (level.getBlockEntity(stop) instanceof TransferBlockEntity t) t.exchange(v);
        else StopBlock.transfer(level, stop, v.trunk);
        BlockState s = level.getBlockState(stop);
        if (s.getBlock() instanceof StopBlock && s.getValue(StopBlock.UNLOAD)) v.unpaid = true;
        else next();
    }

    private void next() {
        v.unpaid = false;
        v.stop = (v.stop + 1) % v.route.size();
        spot = null;
    }

    // ---- bank ----

    /** Miejsce, do ktorego leci helikopter bankowy. */
    @Nullable private BlockPos goal;

    /** Skad brac: punkt "z auta do helikoptera", a gdy go nie ma, prosto z fabryki. */
    @Nullable
    private static BlockPos source(ServerLevel level, BlockPos at) {
        var points = Places.all(level, at, TransferBlockEntity.RANGE, TransferBlockEntity.class).stream().filter(TransferBlockEntity::toAir).toList();
        for (TransferBlockEntity t : points) if (t.cash >= DriverAI.MIN_LOAD) return t.getBlockPos();
        if (!points.isEmpty()) return null; // auto dopiero przywiezie
        for (PressBlockEntity x : Places.all(level, at, TransferBlockEntity.RANGE, PressBlockEntity.class)) if (DriverAI.ready(level, x.getBlockPos()) >= DriverAI.MIN_LOAD) return x.getBlockPos();
        return null;
    }

    /** Dokad wiezc: punkt "z helikoptera do auta", a gdy go nie ma, prosto do banku. */
    @Nullable
    private static BlockPos target(ServerLevel level, BlockPos at) {
        for (TransferBlockEntity t : Places.all(level, at, TransferBlockEntity.RANGE, TransferBlockEntity.class)) if (!t.toAir()) return t.getBlockPos();
        VaultBlockEntity v = Places.nearest(level, at, TransferBlockEntity.RANGE, VaultBlockEntity.class);
        return v == null ? null : v.getBlockPos();
    }

    /** Zaladunek albo oddanie pieniedzy na ziemi. Zwraca, ile zmienilo miejsce. */
    static int handle(Vehicle v, BlockPos p) {
        var be = v.level().getBlockEntity(p);
        int had = v.cash;
        if (v.cash == 0 && be instanceof TransferBlockEntity t && t.toAir()) {
            v.cash = Math.min(1000, t.cash);
            t.cash -= v.cash;
            t.done();
            return v.cash;
        }
        if (v.cash == 0 && be instanceof PressBlockEntity) {
            DriverAI.collect(v, p);
            return v.cash;
        }
        if (v.cash > 0 && be instanceof TransferBlockEntity t && !t.toAir()) {
            t.cash += v.cash;
            t.done();
        } else if (v.cash > 0 && be instanceof VaultBlockEntity x) x.add(Math.max(0, v.cash - Wages.COURIER));
        else return 0;
        v.cash = 0;
        return had;
    }

    private void bank(ServerLevel level) {
        boolean loaded = v.cash > 0;
        if (goal != null && (level.getBlockEntity(goal) == null || goal.equals(v.home))) goal = null;
        if (goal == null && v.tickCount % 20 == 0) {
            goal = loaded ? target(level, v.blockPosition()) : source(level, v.blockPosition());
            spot = null;
            timer = 0;
        }
        if (goal == null) {
            home();
            if (v.onGround()) status = loaded ? "Ma " + v.cash + " zł, ale nie widzi banku ani punktu przeładunku" : "Czeka na pieniądze do przewiezienia";
            return;
        }
        boolean point = level.getBlockEntity(goal) instanceof TransferBlockEntity;
        if (spot == null) spot = landing(level, goal, point ? 3 : 8, point ? 12 : 24);
        v.setSiren(true);
        status = loaded ? "Wiezie " + v.cash + " zł do " + (point ? "punktu przeładunku" : "banku") : "Leci po pieniądze do " + (point ? "punktu przeładunku" : "fabryki");
        if (!flyTo(Vec3.atBottomCenterOf(spot), true, 0)) return;
        status = loaded ? "Rozładowuje pieniądze" : "Ładuje pieniądze";
        if (++timer < 60) return;
        handle(v, goal);
        goal = null;
        spot = null;
        timer = 0;
    }

    // ---- gaszenie ----

    private void firefight(ServerLevel level) {
        if (fire != null && !Incidents.burning(level, fire)) fire = Incidents.nearestFire(level, fire, 24);
        if (fire == null && v.tickCount % 20 == 0) fire = Incidents.nearestFire(level, v.blockPosition(), RANGE);
        if (fire == null) {
            home();
            return;
        }
        v.setSiren(true);
        boolean there = flyTo(Vec3.atBottomCenterOf(fire), false, 7);
        status = there ? "Zrzuca wodę na pożar" : "Leci do pożaru!";
        if (there && drop(v) && Incidents.nearestFire(level, v.blockPosition(), 24) == null) {
            Payroll.near(level, v.blockPosition(), "§aHelikopter ugasił pożar!");
            News.add(level, "Helikopter gaśniczy ugasił pożar z powietrza!");
        }
    }

    /** Woda pod helikopterem: gasi pozary miejskie i zwykly ogien. Zwraca true, gdy cos zgasila. */
    static boolean drop(Vehicle v) {
        if (v.tickCount % 5 != 0) return false;
        ServerLevel level = (ServerLevel) v.level();
        BlockPos hit = null;
        BlockPos c = v.blockPosition();
        for (int y = 1; y <= 26 && hit == null; y++) for (int x = -4; x <= 4 && hit == null; x++) for (int z = -4; z <= 4; z++) {
            BlockPos p = c.offset(x, -y, z);
            BlockState s = level.getBlockState(p);
            if (s.is(BlockTags.FIRE) || s.is(Drogi.BLAZE.get())) {
                hit = p;
                break;
            }
        }
        if (hit == null) return false;
        for (int i = 0; i < 3; i++) Incidents.line(level, v.position().add(level.random.nextDouble() - 0.5, 0.2, level.random.nextDouble() - 0.5), hit.getBottomCenter(), i == 0 ? ParticleTypes.SPLASH : ParticleTypes.FALLING_WATER);
        Incidents.extinguish(level, hit);
        return true;
    }

    // ---- ratowanie ----

    @Nullable
    private static Staff aboard(Vehicle v) {
        for (Entity e : v.getPassengers()) if (e instanceof Staff s && s.role() == Staff.Role.INJURED) return s;
        return null;
    }

    @Nullable
    private static EmergencyBlockEntity hospital(Vehicle v, int range) {
        for (EmergencyBlockEntity e : Places.all(v.level(), v.blockPosition(), range, EmergencyBlockEntity.class)) if (!e.fire()) return e;
        return null;
    }

    /** Ladowisko przy celu albo najblizszy plaski kawalek pod golym niebem. */
    private static BlockPos landing(Level level, BlockPos at, int from, int pads) {
        HelipadBlockEntity pad = pads > 0 ? Places.nearest(level, at, pads, HelipadBlockEntity.class) : null;
        if (pad != null) return pad.getBlockPos().above();
        for (int r = from; r <= 24; r++) for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8;
            int x = at.getX() + (int) Math.round(Math.cos(a) * r), z = at.getZ() + (int) Math.round(Math.sin(a) * r), y = top(level, x, z);
            boolean flat = Math.abs(y - at.getY()) <= 3 && !RoadPath.isRoad(level, new BlockPos(x, y - 1, z)); // nie blokuje jezdni
            for (int dx = -2; dx <= 2 && flat; dx += 2) for (int dz = -2; dz <= 2 && flat; dz += 2) flat = top(level, x + dx, z + dz) == y;
            if (flat) return new BlockPos(x, y, z);
        }
        return at.above(6);
    }

    private void rescue(ServerLevel level) {
        Staff inside = aboard(v);
        if (inside != null) {
            EmergencyBlockEntity h = hospital(v, RANGE);
            v.setSiren(true);
            status = "Leci z pacjentem do szpitala";
            if (h == null) {
                Incidents.release(inside, v.blockPosition());
                return;
            }
            if (spot == null) spot = landing(level, h.getBlockPos(), 8, 48);
            if (!flyTo(Vec3.atBottomCenterOf(spot), true, 0) || ++timer < 40) return;
            Incidents.admit(inside, h.getBlockPos());
            spot = null;
            timer = 0;
            Payroll.near(level, v.blockPosition(), "§aHelikopter ratunkowy dowiózł pacjenta do szpitala!");
            News.add(level, "Helikopter ratunkowy uratował rannego mieszkańca.");
            return;
        }
        if (casualty != null && (!casualty.isAlive() || casualty.isPassenger() || casualty.role() != Staff.Role.INJURED)) {
            casualty = null;
            spot = null;
        }
        if (casualty == null && v.tickCount % 20 == 0) {
            casualty = Incidents.nearestCasualty(level, v.blockPosition(), RANGE);
            spot = null;
            timer = 0;
        }
        if (casualty == null) {
            home();
            return;
        }
        v.setSiren(true);
        if (spot == null) spot = landing(level, casualty.blockPosition(), 3, 0);
        status = "Leci do rannego!";
        if (!flyTo(Vec3.atBottomCenterOf(spot), true, 0)) return;
        status = "Ratownicy opatrują rannego";
        if (v.tickCount % 10 == 0) level.sendParticles(ParticleTypes.HEART, casualty.getX(), casualty.getY() + 0.7, casualty.getZ(), 1, 0.3, 0.2, 0.3, 0);
        if (++timer < 80) return;
        timer = 0;
        spot = null;
        if (hospital(v, RANGE) == null) Incidents.release(casualty, null);
        else casualty.startRiding(v, true);
        casualty = null;
    }

    /** To samo, gdy leci gracz: gasi, przelatujac nad ogniem, a rannych zabiera i oddaje na ziemi. */
    static void assist(Vehicle v, Player p) {
        ServerLevel level = (ServerLevel) v.level();
        if (v.kind == Kind.FIRE_HELI && !v.onGround()) {
            drop(v);
            return;
        }
        if (v.kind == Kind.BANK_HELI && v.onGround() && v.measured < 0.05 && v.tickCount % 40 == 0) {
            BlockPos at = v.blockPosition();
            for (var be : Places.all(level, at, 16, net.minecraft.world.level.block.entity.BlockEntity.class)) {
                if (v.cash == 0 && be instanceof PressBlockEntity && DriverAI.ready(level, be.getBlockPos()) == 0 || be instanceof TransferBlockEntity t && t.toAir() && t.cash == 0) continue;
                boolean load = v.cash == 0;
                int n = handle(v, be.getBlockPos());
                if (n == 0) continue;
                if (!load) Money.give(p, 5);
                Drogi.say(p, load ? "§aZaładowano " + n + " zł. §fZawieź je do banku albo do punktu przeładunku." : "§aOddano " + n + " zł. §fTwoja nagroda: 5 zł.");
                return;
            }
        }
        if (v.kind != Kind.MED_HELI || !v.onGround() || v.measured > 0.05 || v.tickCount % 20 != 0) return;
        Staff inside = aboard(v);
        if (inside != null) {
            EmergencyBlockEntity h = hospital(v, 28);
            if (h == null) return;
            Incidents.admit(inside, h.getBlockPos());
            Money.give(p, 20);
            Drogi.say(p, "§aPacjent jest w szpitalu! §fDostajesz 20 zł nagrody.");
            News.add(level, p.getName().getString() + " uratował mieszkańca helikopterem!");
            return;
        }
        Staff near = Incidents.nearestCasualty(level, v.blockPosition(), 8);
        if (near == null || v.getPassengers().size() >= v.kind.seats || !near.startRiding(v, true)) return;
        Drogi.say(p, "§eRanny jest na pokładzie! §fWyląduj do 28 bloków od recepcji szpitala.");
    }
}
