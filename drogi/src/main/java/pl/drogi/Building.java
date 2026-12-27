package pl.drogi;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/** Gotowe budynki miejskie. Uklad lokalny: x w bok, y w gore (0 = podloga), z w glab (0 = front). */
public enum Building {
    POLICE;

    private static final class Draft {
        final Map<BlockPos, BlockState> out = new LinkedHashMap<>();

        void set(int x, int y, int z, BlockState s) {
            out.put(new BlockPos(x, y, z), s);
        }

        void set(int x, int y, int z, Block b) {
            set(x, y, z, b.defaultBlockState());
        }

        void fill(int x0, int y0, int z0, int x1, int y1, int z1, Block b) {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) set(x, y, z, b);
        }

        /** Drzwi patrza w glab budynku, gdy dir = SOUTH. */
        void door(int x, int z, Block b, Direction dir, DoorHingeSide hinge) {
            BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, dir).setValue(DoorBlock.HINGE, hinge);
            set(x, 1, z, s);
            set(x, 2, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        void bed(int x, int z) {
            BlockState s = Blocks.GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            set(x, 1, z, s);
            set(x, 1, z + 1, s.setValue(BedBlock.PART, BedPart.HEAD));
        }

        void button(int x, int y, int z, Direction out) {
            set(x, y, z, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, out));
        }
    }

    /** ground = blok ziemi pod drzwiami, dir = w ktora strone budynek sie ciagnie. */
    public Map<BlockPos, BlockState> plan(BlockPos ground, Direction dir) {
        Draft d = new Draft();
        police(d);
        Rotation r = Rotation.NONE;
        for (Rotation x : Rotation.values()) if (x.rotate(Direction.SOUTH) == dir) r = x;
        Map<BlockPos, BlockState> world = new LinkedHashMap<>();
        for (var e : d.out.entrySet()) world.put(e.getKey().rotate(r).offset(ground), e.getValue().rotate(r));
        return world;
    }

    /** Komisariat 17 na 12: biuro, dwie cele z drzwiami na przycisk i garaz na radiowoz. Drzwi wejsciowe sa w x = 0. */
    private static void police(Draft d) {
        Block wall = Blocks.WHITE_CONCRETE, blue = Blocks.BLUE_CONCRETE, inner = Blocks.LIGHT_GRAY_CONCRETE;
        int x0 = -5, xi = 5, x1 = 11, z1 = 11; // sciany: lewa, miedzy biurem a garazem, prawa, tylna
        d.fill(x0, 0, 0, x1, 0, z1, Blocks.POLISHED_ANDESITE);
        d.fill(xi + 1, 0, -2, x1 - 1, 0, z1 - 1, Drogi.ASPHALT.get()); // garaz z podjazdem
        for (int x = xi + 1; x < x1; x++) for (int y = 1; y <= 4; y++) for (int z = -2; z < 0; z++) d.set(x, y, z, Blocks.AIR);
        d.fill(x0, 1, 0, x1, 4, z1, Blocks.AIR);
        for (int x = x0; x <= x1; x++) for (int z = 0; z <= z1; z++) {
            boolean out = x == x0 || x == x1 || z == 0 || z == z1;
            for (int y = 1; y <= 4; y++) if (out || x == xi) d.set(x, y, z, out ? y == 1 ? blue : wall : inner);
            d.set(x, 5, z, Blocks.LIGHT_GRAY_CONCRETE);
            if (out) d.set(x, 6, z, blue);
        }
        for (int[] l : new int[][] {{-3, 3}, {2, 3}, {-3, 8}, {2, 8}, {8, 3}, {8, 8}}) d.set(l[0], 5, l[1], Blocks.SEA_LANTERN);
        // front: drzwi, okna, szyld, lampy
        d.door(0, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x : new int[] {-3, -2, 2, 3}) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {2, 3}) d.set(x0, 2, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        d.set(0, 1, -1, Blocks.AIR);
        d.set(0, 2, -1, Blocks.AIR);
        d.set(0, 4, -1, Drogi.BOARD.get());
        d.set(-1, 6, 0, Blocks.SEA_LANTERN);
        d.set(1, 6, 0, Blocks.SEA_LANTERN);
        d.set(x0 + 1, 6, z1 - 1, Blocks.IRON_BARS);
        d.set(x0 + 1, 7, z1 - 1, Blocks.IRON_BARS);
        d.set(x0 + 1, 8, z1 - 1, Blocks.LIGHTNING_ROD);
        // biuro: lada, krzesla, akta, magazyn dowodow
        for (int x = -4; x <= -2; x++) d.set(x, 1, 3, Blocks.DARK_OAK_PLANKS);
        d.set(-2, 1, 2, Blocks.DARK_OAK_PLANKS);
        d.set(-3, 2, 3, Blocks.LANTERN);
        d.set(-4, 1, 1, Blocks.OAK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
        d.set(4, 1, 1, Blocks.BOOKSHELF);
        d.set(4, 2, 1, Blocks.BOOKSHELF);
        d.set(4, 1, 2, Blocks.BARREL);
        d.set(3, 1, 1, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        d.set(-4, 1, 5, Blocks.POTTED_FERN);
        // cele: kraty, drzwi na przycisk z obu stron, prycza i blok komisariatu
        for (int x = x0 + 1; x < xi; x++) for (int y = 1; y <= 4; y++) d.set(x, y, 6, y == 4 ? inner : Blocks.IRON_BARS);
        d.fill(0, 1, 6, 0, 4, z1 - 1, inner);
        for (int side = -1; side <= 1; side += 2) {
            int door = side * 2, post = side; // slupek obok drzwi trzyma przyciski
            d.fill(post, 1, 6, post, 4, 6, inner);
            d.door(door, 6, Blocks.IRON_DOOR, Direction.SOUTH, side < 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            d.set(door, 3, 6, inner);
            d.button(post, 2, 5, Direction.NORTH);
            d.button(post, 2, 7, Direction.SOUTH);
            d.bed(side * 4, 9);
            d.set(side, 1, 10, Drogi.STATION.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
            d.set(side * 3, 3, z1, Blocks.IRON_BARS);
        }
        // garaz
        d.door(xi, 3, Blocks.DARK_OAK_DOOR, Direction.EAST, DoorHingeSide.LEFT);
        for (int x = xi + 1; x < x1; x++) for (int y = 1; y <= 3; y++) {
            d.set(x, y, 0, Drogi.GARAGE_DOOR.get().defaultBlockState().setValue(GarageDoorBlock.FACING, Direction.NORTH).setValue(GarageDoorBlock.TOP, y == 3));
        }
        d.set(xi + 1, 1, z1 - 1, Blocks.BARREL);
        d.set(xi + 2, 1, z1 - 1, Blocks.CRAFTING_TABLE);
        d.set(x1 - 1, 1, z1 - 1, Blocks.CAULDRON);
    }

    public static boolean canBuild(Level level, BlockPos ground, Map<BlockPos, BlockState> plan) {
        for (BlockPos p : plan.keySet()) {
            BlockState now = level.getBlockState(p);
            if (level.isOutsideBuildHeight(p)) return false;
            if (p.getY() > ground.getY() ? !now.canBeReplaced() : now.hasBlockEntity() || now.getDestroySpeed(level, p) < 0) return false;
        }
        return true;
    }

    void build(ServerLevel level, BlockPos ground, Direction dir) {
        Map<BlockPos, BlockState> plan = plan(ground, dir);
        plan.forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        plan.keySet().forEach(p -> { // kraty i szyby lacza sie z sasiadami
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.IRON_BARS)) level.setBlock(p, Block.updateFromNeighbourShapes(s, level, p), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        plan.keySet().forEach(p -> {
            if (level.getBlockEntity(p) instanceof BoardBlockEntity b) b.set(BoardStyle.POLICE.name, BoardStyle.POLICE.ordinal(), true);
        });
        Vehicle car = Drogi.POLICE.get().create(level); // radiowoz stoi przodem do wyjazdu
        BlockPos at = local(ground, dir, 8, 1, 5);
        car.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, dir.getOpposite().toYRot(), 0);
        level.addFreshEntity(car);
    }

    /** Miejsce z ukladu lokalnego w swiecie. */
    static BlockPos local(BlockPos ground, Direction dir, int x, int y, int z) {
        Rotation r = Rotation.NONE;
        for (Rotation q : Rotation.values()) if (q.rotate(Direction.SOUTH) == dir) r = q;
        return new BlockPos(x, y, z).rotate(r).offset(ground);
    }
}
