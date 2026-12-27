package pl.wioska;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Gotowe domy. Uklad lokalny: x w bok (0 = drzwi), y w gore (0 = podloga), z w glab (0 = front). */
public final class HouseBuilder {
    public enum Size {
        SMALL(2, 5, false), MEDIUM(3, 7, false), LARGE(4, 8, true);

        final int half;
        final int depth;
        final boolean garage;

        Size(int half, int depth, boolean garage) {
            this.half = half;
            this.depth = depth;
            this.garage = garage;
        }
    }

    private final Map<BlockPos, BlockState> out = new LinkedHashMap<>();

    /** ground = blok ziemi pod drzwiami, dir = w ktora strone dom sie ciagnie. */
    public static Map<BlockPos, BlockState> plan(Size size, BlockPos ground, Direction dir) {
        HouseBuilder b = new HouseBuilder();
        b.design(size);
        Rotation r = Rotation.NONE;
        for (Rotation x : Rotation.values()) if (x.rotate(Direction.SOUTH) == dir) r = x;
        Map<BlockPos, BlockState> world = new LinkedHashMap<>();
        for (Map.Entry<BlockPos, BlockState> e : b.out.entrySet()) {
            world.put(e.getKey().rotate(r).offset(ground), e.getValue().rotate(r));
        }
        return world;
    }

    public static boolean canBuild(Level level, BlockPos ground, Map<BlockPos, BlockState> plan) {
        for (BlockPos p : plan.keySet()) {
            BlockState now = level.getBlockState(p);
            if (level.isOutsideBuildHeight(p)) return false;
            if (p.getY() > ground.getY() ? !now.canBeReplaced() : now.hasBlockEntity() || now.getDestroySpeed(level, p) < 0) return false;
        }
        return true;
    }

    public static void build(Level level, Map<BlockPos, BlockState> plan) {
        plan.forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        plan.forEach((p, s) -> {
            if (level.getBlockEntity(p) instanceof HiddenChestBlockEntity be) be.setLook(Blocks.OAK_PLANKS.defaultBlockState());
        });
    }

    private void set(int x, int y, int z, BlockState s) {
        out.put(new BlockPos(x, y, z), s);
    }

    private void design(Size size) {
        int half = size.half, d = size.depth;
        BlockState planks = Blocks.OAK_PLANKS.defaultBlockState();
        BlockState log = Blocks.OAK_LOG.defaultBlockState();
        BlockState glass = Blocks.GLASS.defaultBlockState();
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int x = -half; x <= half; x++) {
            for (int z = 0; z < d; z++) {
                boolean sideX = Math.abs(x) == half, sideZ = z == 0 || z == d - 1;
                set(x, 0, z, planks);
                for (int y = 1; y <= 3; y++) set(x, y, z, sideX && sideZ ? log : sideX || sideZ ? planks : air);
                if (sideZ) for (int y = 4; y < 4 + half - Math.abs(x); y++) set(x, y, z, planks);
            }
        }
        int window = half == 2 ? 1 : 2;
        for (int side = -1; side <= 1; side += 2) {
            set(side * window, 2, 0, glass);
            if (side < 0 || !size.garage) set(side * half, 2, d / 2, glass);
        }
        roof(size);
        if (size.garage) garage(half, d, planks, log);

        BlockState door = Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.FACING, Direction.SOUTH);
        set(0, 1, 0, door);
        set(0, 2, 0, door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        set(0, 1, -1, Wioska.ENTRANCE.get().defaultBlockState());
        set(0, 3, d - 2, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH));
        int[] beds = switch (size) {
            case SMALL -> new int[] {1};
            case MEDIUM -> new int[] {-2, 2};
            case LARGE -> new int[] {-3, 0, 3};
        };
        for (int x : beds) {
            BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            set(x, 1, d - 3, bed);
            set(x, 1, d - 2, bed.setValue(BedBlock.PART, BedPart.HEAD));
        }
        set(-1, 0, d - 2, Wioska.HIDDEN_CHEST.get().defaultBlockState());
    }

    private void roof(Size size) {
        int half = size.half;
        BlockState stair = Blocks.SPRUCE_STAIRS.defaultBlockState();
        for (int x = -half - 1; x <= half + 1; x++) {
            if (size.garage && x == half + 1) continue;
            BlockState s = x == 0 ? Blocks.SPRUCE_PLANKS.defaultBlockState()
                    : stair.setValue(StairBlock.FACING, x < 0 ? Direction.EAST : Direction.WEST);
            for (int z = -1; z <= size.depth; z++) set(x, 4 + half - Math.abs(x), z, s);
        }
    }

    /** Garaz 5 na 3 z otwartym wjazdem od frontu. */
    private void garage(int half, int d, BlockState planks, BlockState log) {
        int from = half + 1, to = half + 6;
        for (int x = from; x <= to; x++) {
            for (int z = 0; z < d; z++) {
                boolean wall = x == to || z == d - 1;
                set(x, 0, z, Blocks.SMOOTH_STONE.defaultBlockState());
                for (int y = 1; y <= 3; y++) set(x, y, z, x == to && (z == 0 || z == d - 1) ? log : wall ? planks : Blocks.AIR.defaultBlockState());
                set(x, 4, z, Blocks.SPRUCE_PLANKS.defaultBlockState());
            }
        }
        set(half + 3, 3, d - 2, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, Direction.NORTH));
        set(half + 3, 1, 0, Wioska.GARAGE.get().defaultBlockState().setValue(MarkerBlock.FACING, Direction.NORTH));
    }
}
