package pl.datacenter;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/** Im lepszy generator, tym wiekszy: size to bok szescianu w blokach. */
public enum Tier {
    SMALL("generator_weglowy", 1, 160, 1600, 9), BIG("generator_duzy", 2, 800, 400, 18),
    TURBINE("turbina_parowa", 3, 2400, 160, 27), PLANT("elektrownia", 5, 9600, 54, 54);

    final String id;
    final int size;
    /** Prad na tick. */
    final int power;
    /** Ile tickow pali sie jeden wegiel. Wieksze sa oszczedniejsze: elektrownia daje 2 razy wiecej z tej samej sztuki. */
    final int coalTicks;
    final int slots;

    Tier(String id, int size, int power, int coalTicks, int slots) {
        this.id = id;
        this.size = size;
        this.power = power;
        this.coalTicks = coalTicks;
        this.slots = slots;
    }

    int capacity() {
        return power * 250;
    }

    int output() {
        return power * 4;
    }

    /** Wszystkie bloki generatora. Sterowanie stoi na srodku przodu, na dole, a reszta za nim i nad nim. */
    List<BlockPos> cells(BlockPos at, Direction front) {
        List<BlockPos> out = new ArrayList<>();
        Direction back = front.getOpposite(), side = front.getClockWise();
        for (int y = 0; y < size; y++) for (int d = 0; d < size; d++) for (int i = 0; i < size; i++) out.add(at.relative(back, d).relative(side, i - (size - 1) / 2).above(y));
        return out;
    }

    /** Wyglad czesci: okna na scianach, kominy w tylnych rogach na gorze. */
    PartBlock.Look look(int i) {
        int x = i % size, d = i / size % size, y = i / size / size;
        boolean edgeX = x == 0 || x == size - 1, edgeD = d == 0 || d == size - 1;
        if (y == size - 1) return d == size - 1 && edgeX ? PartBlock.Look.CHIMNEY : PartBlock.Look.VENT;
        if (y > 0 && edgeX != edgeD && size > 2) return PartBlock.Look.WINDOW;
        return PartBlock.Look.CASING;
    }
}
