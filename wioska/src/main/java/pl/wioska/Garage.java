package pl.wioska;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.phys.AABB;

/** Garaz mieszkanca i auto z moda Drogi, bez zaleznosci miedzy modami. Sama jazde prowadzi Drogi (klasa HouseTrip). */
record Garage(BlockPos marker, Direction out) {
    static final String TRIP = "drogi_jazda";
    /** Cena auta w groszach. */
    static final int PRICE = 6000;
    private static final Set<String> CARS = Set.of("drogi:auto", "drogi:auto_sportowe", "drogi:auto_terenowe");
    private static final int[] COLORS = {0xC83232, 0x2F6FB5, 0x2F9E44, 0xF2C230, 0xE8E8E8, 0x8A4FBF};

    @Nullable
    static Garage of(ServerLevel level, @Nullable BlockPos bed) {
        if (bed == null || EntityType.byString("drogi:auto").isEmpty()) return null;
        BlockPos g = House.scan(level, bed).garage();
        return g == null ? null : new Garage(g, level.getBlockState(g).getValue(MarkerBlock.FACING));
    }

    BlockPos spot() {
        return marker.relative(out.getOpposite(), 2);
    }

    /** Wolne auto stojace w garazu, kupione albo wstawione przez gracza. */
    @Nullable
    Entity car(ServerLevel level) {
        for (Entity e : level.getEntities((Entity) null, new AABB(spot()).inflate(2.5, 2, 2.5), e -> e.getPassengers().isEmpty())) {
            if (CARS.contains(BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString())) return e;
        }
        return null;
    }

    @Nullable
    Entity buy(ServerLevel level) {
        Entity e = EntityType.byString("drogi:auto").map(t -> t.create(level)).orElse(null);
        if (e == null) return null;
        BlockPos p = spot();
        e.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, out.toYRot(), 0);
        CompoundTag t = e.saveWithoutId(new CompoundTag());
        t.putInt("kolor", COLORS[level.random.nextInt(COLORS.length)]);
        e.load(t);
        if (!level.noCollision(e)) return null;
        level.addFreshEntity(e);
        return e;
    }

    /** Wsiada i rusza. Cel moze byc sklepem albo nullem, wtedy to zwykla przejazdzka. */
    boolean drive(Worker w, Entity car, @Nullable BlockPos target) {
        CompoundTag t = new CompoundTag();
        t.putLong("garaz", marker.asLong());
        t.putInt("kier", out.get2DDataValue());
        if (target != null) t.putLong("cel", target.asLong());
        w.getPersistentData().put(TRIP, t);
        if (!w.startRiding(car, true)) {
            w.getPersistentData().remove(TRIP);
            return false;
        }
        w.setNoAi(true);
        return true;
    }
}
