package pl.wioska;

import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Ulepszenia gotowych domow. Poziom widac po blokach, wiec niczego nie trzeba zapisywac. Domow Custom nie rusza. */
record HouseUpgrade(Map<BlockPos, BlockState> plan, int level) {
    /** Ceny kolejnych poziomow w zlotowkach. */
    static final int[] COST = {15, 30, 60};
    static final String[] WHAT = {"nową podłogę", "ceglane ściany", "nowy dach i kolumny"};

    /** Jak wyglada blok z planu na danym poziomie domu. */
    private static Block look(BlockState s, BlockPos p, int floorY, int level) {
        Block b = s.getBlock();
        if (level >= 1 && b == Blocks.OAK_PLANKS && p.getY() == floorY) return Blocks.DARK_OAK_PLANKS;
        if (level >= 2 && b == Blocks.OAK_PLANKS && p.getY() > floorY) return Blocks.BRICKS;
        if (level >= 3 && b == Blocks.SPRUCE_STAIRS) return Blocks.DEEPSLATE_TILE_STAIRS;
        if (level >= 3 && b == Blocks.SPRUCE_PLANKS) return Blocks.DEEPSLATE_TILES;
        if (level >= 3 && b == Blocks.OAK_LOG) return Blocks.QUARTZ_PILLAR;
        return b;
    }

    /** Rozpoznaje gotowy dom po znaczniku wejscia. */
    @Nullable
    static HouseUpgrade find(Level level, BlockPos entrance) {
        for (HouseBuilder.Size size : HouseBuilder.Size.values()) for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos ground = entrance.below().relative(dir);
            Map<BlockPos, BlockState> plan = HouseBuilder.plan(size, ground, dir);
            for (int l = COST.length; l >= 0; l--) {
                int same = 0, all = 0, changed = 0, has = 0;
                for (var e : plan.entrySet()) {
                    if (e.getValue().isAir()) continue;
                    all++;
                    Block want = look(e.getValue(), e.getKey(), ground.getY(), l);
                    boolean ok = level.getBlockState(e.getKey()).is(want);
                    if (ok) same++;
                    if (l > 0 && want != look(e.getValue(), e.getKey(), ground.getY(), l - 1)) {
                        changed++;
                        if (ok) has++;
                    }
                }
                if (same >= all * 0.85 && has * 2 >= changed) return new HouseUpgrade(plan, l);
            }
        }
        return null;
    }

    boolean max() {
        return level >= COST.length;
    }

    /** Podmienia tylko bloki z planu, wiec meble i przerobki gracza zostaja. */
    void apply(Level world) {
        int floor = plan.keySet().stream().mapToInt(BlockPos::getY).min().orElse(0);
        plan.forEach((p, s) -> {
            Block old = look(s, p, floor, level), now = look(s, p, floor, level + 1);
            BlockState at = world.getBlockState(p);
            if (old != now && at.is(old)) world.setBlock(p, now.withPropertiesOf(at), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            if (level == 0 && world.getBlockEntity(p) instanceof HiddenChestBlockEntity be) be.setLook(Blocks.DARK_OAK_PLANKS.defaultBlockState());
        });
    }
}
