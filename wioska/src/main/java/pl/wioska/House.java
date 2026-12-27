package pl.wioska;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;

/** Dom = lozko + najblizsze znaczniki dookola. Nic nie trzeba recznie laczyc. */
public record House(BlockPos bed, @Nullable BlockPos entrance, @Nullable BlockPos garage, @Nullable BlockPos chest) {
    private static final int RANGE = 12;

    static BlockPos bedHead(BlockPos p, BlockState s) {
        return s.getValue(BedBlock.PART) == BedPart.HEAD ? p : p.relative(BedBlock.getConnectedDirection(s));
    }

    static House scan(Level level, BlockPos bed) {
        BlockPos entrance = null, garage = null, chest = null;
        for (BlockPos p : BlockPos.betweenClosed(bed.offset(-RANGE, -6, -RANGE), bed.offset(RANGE, 6, RANGE))) {
            BlockState s = level.getBlockState(p);
            if (s.is(Wioska.ENTRANCE.get())) entrance = closer(bed, entrance, p);
            else if (s.is(Wioska.GARAGE.get())) garage = closer(bed, garage, p);
            else if (s.is(Wioska.HIDDEN_CHEST.get())) chest = closer(bed, chest, p);
        }
        return new House(bed, entrance, garage, chest);
    }

    private static BlockPos closer(BlockPos from, @Nullable BlockPos old, BlockPos now) {
        return old == null || now.distSqr(from) < old.distSqr(from) ? now.immutable() : old;
    }

    boolean ready() {
        return entrance != null;
    }

    List<String> report(Level level) {
        List<String> out = new ArrayList<>();
        out.add("§a✔ Łóżko");
        out.add(entrance != null ? "§a✔ Wejście" : "§c✘ Brak znacznika wejścia. Postaw go przy drzwiach.");
        if (garage == null) out.add("§7– Garaż: brak (nie jest wymagany)");
        else out.add(garageFits(level) ? "§a✔ Garaż" : "§c✘ Garaż za ciasny na ciężarówkę. Zrób 3 szerokości, 3 wysokości i 4 głębokości.");
        out.add(chest != null ? "§a✔ Ukryta skrzynka" : "§7– Ukryta skrzynka: brak (nie jest wymagana)");
        return out;
    }

    boolean garageFits(Level level) {
        Direction out = level.getBlockState(garage).getValue(MarkerBlock.FACING);
        Direction side = out.getClockWise();
        for (int d = 0; d < 4; d++) {
            for (int w = -1; w <= 1; w++) {
                for (int h = 0; h < 3; h++) {
                    BlockPos p = garage.relative(out, -d).relative(side, w).above(h);
                    if (!level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return false;
                }
            }
        }
        return true;
    }
}
