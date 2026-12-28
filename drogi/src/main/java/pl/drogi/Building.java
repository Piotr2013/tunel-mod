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
    POLICE(BoardStyle.POLICE), BANK(BoardStyle.BANK), FIRE(BoardStyle.FIRE), HOSPITAL(BoardStyle.HOSPITAL), POST(BoardStyle.POST), SCHOOL(BoardStyle.SCHOOL), RESTAURANT(BoardStyle.RESTAURANT), TOWN_HALL(BoardStyle.TOWN_HALL), AIRPORT(BoardStyle.AIRPORT), FUEL(BoardStyle.FUEL), SHOP(BoardStyle.SHOP), TRANSFER(BoardStyle.TRANSFER), COURT(BoardStyle.COURT);

    private final BoardStyle style;

    Building(BoardStyle style) {
        this.style = style;
    }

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
            door(x, 1, z, b, dir, hinge);
        }

        void door(int x, int y, int z, Block b, Direction dir, DoorHingeSide hinge) {
            BlockState s = b.defaultBlockState().setValue(DoorBlock.FACING, dir).setValue(DoorBlock.HINGE, hinge);
            set(x, y, z, s);
            set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
        }

        void bed(int x, int z) {
            BlockState s = Blocks.GRAY_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            set(x, 1, z, s);
            set(x, 1, z + 1, s.setValue(BedBlock.PART, BedPart.HEAD));
        }

        void device(int x, int y, int z, SecurityBlock b, Direction out) {
            set(x, y, z, b.defaultBlockState().setValue(SecurityBlock.FACING, out));
        }

        void stair(int x, int y, int z, Block b, Direction high) {
            set(x, y, z, b.defaultBlockState().setValue(StairBlock.FACING, high));
        }

        void button(int x, int y, int z, Direction out) {
            set(x, y, z, Blocks.STONE_BUTTON.defaultBlockState().setValue(ButtonBlock.FACE, AttachFace.WALL).setValue(ButtonBlock.FACING, out));
        }
    }

    /** ground = blok ziemi pod drzwiami, dir = w ktora strone budynek sie ciagnie. */
    public Map<BlockPos, BlockState> plan(BlockPos ground, Direction dir) {
        Draft d = new Draft();
        switch (this) {
            case POLICE -> police(d);
            case BANK -> bank(d);
            case FIRE -> fire(d);
            case HOSPITAL -> hospital(d);
            case POST -> post(d);
            case SCHOOL -> school(d);
            case RESTAURANT -> restaurant(d);
            case TOWN_HALL -> townHall(d);
            case AIRPORT -> airport(d);
            case FUEL -> fuel(d);
            case SHOP -> shop(d);
            case TRANSFER -> transfer(d);
            case COURT -> court(d);
        }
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
        d.set(0, 5, -1, Drogi.BOARD.get());
        d.device(-4, 3, -1, Drogi.SIREN.get(), Direction.NORTH);
        d.device(4, 3, -1, Drogi.CAMERA.get(), Direction.NORTH);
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
            d.device(post, 2, 5, Drogi.READER.get(), Direction.NORTH); // z biura tylko na karte
            d.button(post, 2, 7, Direction.SOUTH);
            d.bed(side * 4, 9);
            d.set(side, 1, 10, Drogi.STATION.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
            d.set(side * 3, 3, z1, Blocks.IRON_BARS);
        }
        d.device(-4, 3, 7, Drogi.CAMERA.get(), Direction.EAST);
        d.device(4, 3, 7, Drogi.CAMERA.get(), Direction.WEST);
        d.device(4, 2, 5, Drogi.PANEL.get(), Direction.WEST);
        d.device(-4, 1, 4, Drogi.LOCKER.get(), Direction.EAST);
        // garaz
        d.door(xi, 3, Blocks.DARK_OAK_DOOR, Direction.EAST, DoorHingeSide.LEFT);
        for (int x = xi + 1; x < x1; x++) for (int y = 1; y <= 3; y++) {
            d.set(x, y, 0, Drogi.GARAGE_DOOR.get().defaultBlockState().setValue(GarageDoorBlock.FACING, Direction.NORTH).setValue(GarageDoorBlock.TOP, y == 3));
        }
        d.set(xi + 1, 1, z1 - 1, Blocks.BARREL);
        d.set(xi + 2, 1, z1 - 1, Blocks.CRAFTING_TABLE);
        d.set(x1 - 1, 1, z1 - 1, Blocks.CAULDRON);
    }

    /** Bank 17 na 17, dwa pietra. Na dole okienka i skarbiec, na gorze centrum ochrony i gabinet, z tylu podjazd dla furgonetki. */
    private static void bank(Draft d) {
        Block white = Blocks.WHITE_CONCRETE, blue = Blocks.BLUE_CONCRETE, inner = Blocks.LIGHT_GRAY_CONCRETE, dark = Blocks.POLISHED_DEEPSLATE, steel = Blocks.DEEPSLATE_TILES;
        int s = 8, back = 16;
        d.fill(-s, 1, 17, s, 4, 19, Blocks.AIR);
        d.fill(-s, 0, 17, s, 0, 19, Drogi.ASPHALT.get());
        d.fill(-s, 1, 0, s, 9, back, Blocks.AIR);
        for (int x = -s; x <= s; x++) for (int z = 0; z <= back; z++) {
            boolean out = Math.abs(x) == s || z == 0 || z == back;
            boolean pillar = Math.abs(x) == s && z % 4 == 0 || (z == 0 || z == back) && x % 4 == 0;
            d.set(x, 0, z, (x + z) % 2 == 0 ? white : inner);
            d.set(x, 5, z, out ? blue : Blocks.DARK_OAK_PLANKS);
            d.set(x, 10, z, out ? blue : white);
            if (!out) continue;
            for (int y = 1; y <= 9; y++) if (y != 5) d.set(x, y, z, pillar ? dark : white);
            d.set(x, 11, z, pillar ? dark : blue);
        }
        for (int y : new int[] {2, 3, 7, 8}) {
            for (int x : new int[] {-7, -6, -5, -3, -2, 2, 3, 5, 6, 7}) if (y > 5 || Math.abs(x) > 4) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
            for (int z : new int[] {5, 6, 7}) if (y > 5) {
                d.set(-s, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
                d.set(s, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
            }
        }
        for (int[] l : new int[][] {{-4, 4}, {1, 4}, {-4, 9}, {2, 9}, {0, 13}, {-6, 13}, {6, 13}}) d.set(l[0], 5, l[1], Blocks.SEA_LANTERN);
        for (int[] l : new int[][] {{-4, 4}, {3, 4}, {-4, 12}, {4, 12}}) d.set(l[0], 10, l[1], Blocks.SEA_LANTERN);
        // wejscie: dwoje drzwi, wykrywacze broni, szyld, kamera i syrena
        for (int x = -1; x <= 1; x += 2) {
            d.door(x, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH, x < 0 ? DoorHingeSide.LEFT : DoorHingeSide.RIGHT);
            d.set(x, 1, -1, Blocks.AIR);
            d.set(x, 2, -1, Blocks.AIR);
            d.device(x, 1, 1, Drogi.DETECTOR.get(), Direction.NORTH);
        }
        d.set(0, 5, -1, Drogi.BOARD.get());
        d.device(3, 3, -1, Drogi.CAMERA.get(), Direction.NORTH);
        d.device(-3, 3, -1, Drogi.SIREN.get(), Direction.NORTH);
        // hol
        d.fill(-1, 1, 2, 1, 1, 6, Blocks.BLUE_CARPET);
        for (int z = 3; z <= 5; z++) d.stair(-7, 1, z, Blocks.DARK_OAK_STAIRS, Direction.WEST);
        d.set(-7, 1, 2, Blocks.POTTED_BAMBOO);
        d.set(-7, 1, 6, Blocks.POTTED_FERN);
        d.device(-4, 3, 1, Drogi.CAMERA.get(), Direction.SOUTH);
        // okienka za szyba
        for (int x = -7; x <= 7; x++) for (int y = 1; y <= 4; y++) {
            boolean glass = x < 3 && (y == 2 || y == 3);
            d.set(x, y, 8, x >= 3 || y == 4 ? inner : glass ? Blocks.GLASS : dark);
        }
        for (int x : new int[] {-5, -2, 1}) {
            d.set(x, 1, 8, Drogi.COUNTER.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
            d.set(x, 2, 8, Blocks.AIR);
        }
        secureDoor(d, 4, 1, 8);
        d.device(0, 4, 7, Drogi.SIREN.get(), Direction.NORTH);
        d.set(-7, 1, 9, Blocks.BARREL); // wyplaty
        d.device(7, 3, 9, Drogi.CAMERA.get(), Direction.WEST);
        // skarbiec
        for (int x = -7; x <= 7; x++) for (int y = 1; y <= 4; y++) d.set(x, y, 11, Math.abs(x) <= 4 ? steel : inner);
        d.fill(-4, 1, 11, -4, 4, back - 1, steel);
        d.fill(4, 1, 11, 4, 4, back - 1, steel);
        d.fill(-3, 0, 12, 3, 0, back - 1, steel);
        secureDoor(d, 0, 1, 11);
        d.set(0, 1, 15, Drogi.VAULT.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.device(-3, 1, 13, Drogi.LASER.get(), Direction.EAST);
        d.device(-3, 2, 14, Drogi.LASER.get(), Direction.EAST);
        d.device(3, 3, 12, Drogi.CAMERA.get(), Direction.WEST);
        for (int y = 1; y <= 2; y++) {
            d.set(-3, y, 15, Blocks.IRON_BARS);
            d.set(3, y, 15, Blocks.IRON_BARS);
        }
        // pokoj ochrony i archiwum
        d.door(-6, 11, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.door(6, 11, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.bed(-7, 14);
        d.device(-5, 1, 15, Drogi.LOCKER.get(), Direction.NORTH);
        d.fill(5, 1, 15, 7, 3, 15, Blocks.BOOKSHELF);
        d.set(7, 1, 13, Blocks.BARREL);
        // schody na gore, barierka
        for (int k = 0; k < 5; k++) for (int x = 6; x <= 7; x++) {
            for (int y = 1; y <= k; y++) d.set(x, y, 2 + k, inner);
            d.stair(x, 1 + k, 2 + k, Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.SOUTH);
            if (k >= 1 && k <= 3) d.set(x, 5, 2 + k, Blocks.AIR);
        }
        for (int z = 2; z <= 5; z++) d.set(5, 6, z, Blocks.IRON_BARS);
        d.set(6, 6, 2, Blocks.IRON_BARS);
        d.set(7, 6, 2, Blocks.IRON_BARS);
        // pietro: sala narad, centrum ochrony, gabinet
        for (int x = -7; x <= 7; x++) for (int y = 6; y <= 9; y++) d.set(x, y, 9, inner);
        for (int z = 10; z < back; z++) for (int y = 6; y <= 9; y++) d.set(0, y, z, inner);
        for (int x = -5; x <= 0; x++) {
            d.set(x, 6, 4, Blocks.DARK_OAK_PLANKS);
            if (x % 2 != 0) {
                d.stair(x, 6, 3, Blocks.DARK_OAK_STAIRS, Direction.NORTH);
                d.stair(x, 6, 5, Blocks.DARK_OAK_STAIRS, Direction.SOUTH);
            }
        }
        d.set(-3, 7, 4, Blocks.LANTERN);
        d.set(-7, 6, 8, Blocks.POTTED_BAMBOO);
        secureDoor(d, -3, 6, 9);
        d.device(-4, 7, 15, Drogi.PANEL.get(), Direction.NORTH);
        d.set(-6, 6, 15, Blocks.DARK_OAK_PLANKS);
        d.set(-2, 6, 15, Blocks.DARK_OAK_PLANKS);
        d.set(-6, 7, 15, Blocks.LANTERN);
        d.device(-1, 8, 10, Drogi.CAMERA.get(), Direction.WEST);
        d.door(3, 6, 9, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.fill(2, 6, 11, 6, 6, 14, Blocks.RED_CARPET);
        d.fill(3, 6, 13, 5, 6, 13, Blocks.DARK_OAK_PLANKS);
        d.stair(4, 6, 14, Blocks.DARK_OAK_STAIRS, Direction.SOUTH);
        d.set(5, 7, 13, Blocks.LANTERN);
        d.fill(1, 6, 15, 7, 8, 15, Blocks.BOOKSHELF);
    }

    /** Sciany, dach i attyka budynku z garazem po prawej. Zwraca szerokosc wjazdu gotowa na bramy. */
    private static void shell(Draft d, int x0, int xi, int x1, int z1, int h, Block wall, Block base, Block trim, Block inner, Block floor) {
        d.fill(x0, 0, 0, x1, 0, z1, floor);
        d.fill(xi + 1, 0, -3, x1 - 1, 0, z1 - 1, Drogi.ASPHALT.get());
        d.fill(xi + 1, 1, -3, x1 - 1, h, -1, Blocks.AIR);
        d.fill(x0, 1, 0, x1, h, z1, Blocks.AIR);
        for (int x = x0; x <= x1; x++) for (int z = 0; z <= z1; z++) {
            boolean out = x == x0 || x == x1 || z == 0 || z == z1;
            for (int y = 1; y <= h; y++) if (out || x == xi) d.set(x, y, z, out ? y == 1 ? base : wall : inner);
            d.set(x, h + 1, z, out ? trim : inner);
            if (out) d.set(x, h + 2, z, trim);
        }
    }

    private static void gate(Draft d, int from, int to, int h) {
        for (int x = from; x <= to; x++) for (int y = 1; y <= h; y++) {
            d.set(x, y, 0, Drogi.GARAGE_DOOR.get().defaultBlockState().setValue(GarageDoorBlock.FACING, Direction.NORTH).setValue(GarageDoorBlock.TOP, y == h));
        }
    }

    private static void entrance(Draft d, int boardY) {
        d.door(0, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.set(0, 1, -1, Blocks.AIR);
        d.set(0, 2, -1, Blocks.AIR);
        d.set(0, boardY, -1, Drogi.BOARD.get());
    }

    /** Remiza 23 na 14: dyzurka, sypialnia i garaz na dwa wozy. */
    private static void fire(Draft d) {
        Block inner = Blocks.LIGHT_GRAY_CONCRETE;
        shell(d, -5, 5, 17, 13, 5, Blocks.BRICKS, Blocks.STONE_BRICKS, Blocks.WHITE_CONCRETE, inner, Blocks.POLISHED_ANDESITE);
        for (int x = -5; x <= 17; x++) for (int z = 0; z <= 13; z += 13) d.set(x, 7, z, Blocks.RED_CONCRETE);
        for (int z = 0; z <= 13; z++) for (int x = -5; x <= 17; x += 22) d.set(x, 7, z, Blocks.RED_CONCRETE);
        for (int[] l : new int[][] {{-2, 4}, {2, 4}, {0, 10}, {8, 4}, {8, 9}, {14, 4}, {14, 9}}) d.set(l[0], 6, l[1], Blocks.SEA_LANTERN);
        entrance(d, 6);
        for (int x : new int[] {-3, -2, 2, 3}) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        gate(d, 6, 10, 4);
        gate(d, 12, 16, 4);
        // dyzurka
        for (int x = -4; x <= -2; x++) d.set(x, 1, 4, Blocks.DARK_OAK_PLANKS);
        d.set(-3, 1, 4, Drogi.FIREHOUSE.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(-4, 2, 4, Blocks.LANTERN);
        d.fill(2, 1, 5, 3, 1, 6, Blocks.DARK_OAK_PLANKS);
        d.stair(1, 1, 5, Blocks.DARK_OAK_STAIRS, Direction.WEST);
        d.stair(1, 1, 6, Blocks.DARK_OAK_STAIRS, Direction.WEST);
        d.set(4, 1, 1, Blocks.POTTED_FERN);
        d.set(4, 1, 2, Blocks.FURNACE.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.WEST));
        // sypialnia
        for (int x = -4; x <= 4; x++) for (int y = 1; y <= 5; y++) d.set(x, y, 8, inner);
        d.door(0, 8, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x : new int[] {-4, -2, 2, 4}) d.bed(x, 11);
        d.set(-3, 1, 12, Blocks.BARREL);
        d.set(3, 1, 12, Blocks.BARREL);
        // garaz: filar, sprzet, hydrant przed wejsciem
        d.fill(11, 1, 1, 11, 1, 1, Blocks.BRICKS);
        d.door(5, 5, Blocks.DARK_OAK_DOOR, Direction.EAST, DoorHingeSide.LEFT);
        for (int x : new int[] {11, 12, 13}) d.set(x, 1, 12, Blocks.BARREL);
        d.set(10, 1, 12, Drogi.HYDRANT.get());
        d.set(-4, 0, -2, Blocks.STONE_BRICKS);
        d.set(-4, 1, -2, Drogi.HYDRANT.get());
        // wieza do suszenia wezy
        for (int x = -5; x <= -2; x++) for (int z = 10; z <= 13; z++) for (int y = 7; y <= 11; y++) {
            boolean edge = x == -5 || x == -2 || z == 10 || z == 13;
            if (edge || y == 11) d.set(x, y, z, y == 11 ? Blocks.RED_CONCRETE : y == 9 && x != -5 && x != -2 ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.BRICKS);
        }
    }

    /** Poczta 18 na 11: okienko, sortownia i garaz na auto pocztowe. */
    /** Stacja paliw 19 na 18: cztery dystrybutory pod wiata i sklepik z lada. */
    private static void fuel(Draft d) {
        Block red = Blocks.RED_CONCRETE, white = Blocks.WHITE_CONCRETE;
        d.fill(-9, 0, 0, 9, 0, 9, Drogi.ASPHALT.get());
        d.fill(-9, 1, 0, 9, 8, 9, Blocks.AIR);
        for (int z : new int[] {3, 7}) for (int side = -1; side <= 1; side += 2) {
            for (int k = 3; k <= 6; k++) d.set(side * k, 0, z, Blocks.POLISHED_ANDESITE);
            d.set(side * 4, 1, z, Drogi.FUEL.get());
            for (int y = 1; y <= 5; y++) d.set(side * 6, y, z, Blocks.QUARTZ_PILLAR);
            d.set(side * 3, 1, z, Blocks.CAULDRON);
        }
        for (int x = -8; x <= 8; x++) for (int z = 1; z <= 9; z++) {
            boolean edge = Math.abs(x) == 8 || z == 1 || z == 9;
            d.set(x, 6, z, x % 4 == 0 && (z == 3 || z == 5 || z == 7) ? Blocks.SEA_LANTERN : edge ? red : white);
            if (edge) d.set(x, 7, z, Math.floorMod(x + z, 4) < 2 ? red : white);
        }
        // sklepik
        Draft b = new Draft();
        shell(b, -8, 8, 8, 8, 4, white, red, red, Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_DIORITE);
        for (int x : new int[] {-5, 0, 5}) for (int z : new int[] {2, 6}) b.set(x, 5, z, Blocks.SEA_LANTERN);
        b.door(0, 0, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x = -7; x <= 7; x++) if (Math.abs(x) > 1) for (int y = 2; y <= 3; y++) b.set(x, y, 0, Blocks.GLASS);
        for (int x = -3; x <= 3; x++) b.set(x, 1, 5, Blocks.DARK_OAK_PLANKS);
        b.set(0, 1, 5, Drogi.SHOP.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        b.set(2, 2, 5, Blocks.LANTERN);
        b.set(-3, 1, 7, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.NORTH)); // hot dogi
        b.set(-2, 1, 7, Blocks.SMOOTH_QUARTZ);
        b.set(-2, 2, 7, Blocks.BREWING_STAND); // kawa
        b.set(3, 1, 7, Blocks.BARREL); // wyplata sprzedawcy
        for (int z = 2; z <= 6; z++) for (int y = 1; y <= 2; y++) {
            b.set(-7, y, z, y == 1 ? Blocks.BARREL : Blocks.BOOKSHELF);
            b.set(7, y, z, y == 1 ? Blocks.SEA_LANTERN : Blocks.LIGHT_BLUE_STAINED_GLASS); // lodowki
        }
        for (int x : new int[] {-4, 4}) b.fill(x, 1, 2, x, 1, 3, Blocks.BARREL);
        b.out.forEach((p, state) -> {
            if (p.getZ() >= 0) d.out.put(p.south(9), state);
        });
        d.set(0, 7, 0, Drogi.BOARD.get()); // nad wjazdem
        d.set(-8, 1, 0, Blocks.POTTED_BAMBOO);
    }

    /** Ropuszka 15 na 12 z parkingiem i ropucha na dachu. */
    private static void shop(Draft d) {
        Block lime = Blocks.LIME_CONCRETE, green = Blocks.GREEN_CONCRETE;
        // parking
        d.fill(-7, 0, -6, 7, 0, -1, Drogi.ASPHALT.get());
        d.fill(-7, 1, -6, 7, 5, -1, Blocks.AIR);
        for (int x = -6; x <= 6; x += 4) for (int z = -5; z <= -3; z++) d.set(x, 0, z, Blocks.WHITE_CONCRETE);
        d.fill(-7, 0, -1, 7, 0, -1, Blocks.STONE_BRICKS);
        shell(d, -7, 7, 7, 11, 4, Blocks.WHITE_CONCRETE, green, lime, Blocks.LIGHT_GRAY_CONCRETE, Blocks.SMOOTH_QUARTZ);
        for (int x : new int[] {-4, 0, 4}) for (int z : new int[] {2, 5, 8}) d.set(x, 5, z, Blocks.SEA_LANTERN);
        entrance(d, 5);
        for (int x = -6; x <= 6; x++) if (Math.abs(x) > 1) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.GLASS);
        for (int x = -7; x <= 7; x++) if (x != 0) d.set(x, 4, -1, x % 2 == 0 ? lime : green); // daszek
        // lada przy wejsciu, za nia kawa i hot dogi
        for (int x = 2; x <= 6; x++) d.set(x, 1, 4, Blocks.BIRCH_PLANKS);
        d.set(4, 1, 4, Drogi.SHOP.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(6, 2, 4, Blocks.LANTERN);
        d.set(6, 1, 7, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.WEST));
        d.set(6, 1, 8, Blocks.SMOOTH_QUARTZ);
        d.set(6, 2, 8, Blocks.BREWING_STAND);
        d.set(6, 1, 9, Blocks.BARREL); // wyplata sprzedawcy
        // polki i lodowki
        for (int z = 3; z <= 8; z++) for (int x : new int[] {-4, -1}) {
            d.set(x, 1, z, Blocks.BARREL);
            d.set(x, 2, z, z % 2 == 0 ? Blocks.BOOKSHELF : Blocks.BARREL);
        }
        for (int x = -6; x <= 3; x++) for (int y = 1; y <= 3; y++) d.set(x, y, 10, y == 1 ? Blocks.SEA_LANTERN : y == 2 ? Blocks.LIGHT_BLUE_STAINED_GLASS : green);
        d.set(-6, 1, 1, Blocks.POTTED_FERN);
        // ropucha
        for (int x = -2; x <= 2; x++) for (int z = 3; z <= 6; z++) for (int y = 6; y <= 8; y++) if (y < 8 || Math.abs(x) < 2 || z < 5) d.set(x, y, z, y == 6 ? green : lime);
        for (int x : new int[] {-3, 3}) {
            d.set(x, 6, 3, green);
            d.set(x, 6, 6, green);
            d.set(x, 7, 6, lime);
        }
        for (int x : new int[] {-2, 2}) {
            d.set(x, 9, 3, Blocks.WHITE_CONCRETE);
            d.set(x, 9, 4, lime);
            d.set(x, 9, 2, Blocks.BLACK_CONCRETE);
        }
        for (int x = -1; x <= 1; x++) d.set(x, 7, 3, Blocks.PINK_CONCRETE);
    }

    /** Punkt przeladunku 17 na 16: podjazd dla auta, blok ze strzalka i ladowisko. */
    private static void transfer(Draft d) {
        d.fill(-8, 0, 0, 8, 0, 4, Drogi.ASPHALT.get());
        d.fill(-8, 0, 5, 8, 0, 15, Blocks.LIGHT_GRAY_CONCRETE);
        d.fill(-8, 1, 0, 8, 6, 15, Blocks.AIR);
        for (int x = -7; x <= 7; x += 2) d.set(x, 0, 5, Blocks.YELLOW_CONCRETE); // granica podjazdu
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 4.5) d.set(dx, 0, 11 + dz, r > 3.4 ? Blocks.YELLOW_CONCRETE : Blocks.GRAY_CONCRETE);
        }
        d.set(0, 0, 11, Drogi.HELIPAD.get());
        d.set(0, 1, 6, Drogi.TRANSFER.get().defaultBlockState().setValue(TransferBlock.FACING, Direction.NORTH));
        for (int side = -1; side <= 1; side += 2) {
            for (int x : new int[] {4, 5, 6}) d.set(side * x, 1, 6, x == 5 ? Blocks.BARREL : Blocks.IRON_BLOCK);
            d.set(side * 5, 2, 6, Blocks.BARREL);
            for (int z : new int[] {6, 15}) {
                d.set(side * 8, 1, z, Blocks.IRON_BARS);
                d.set(side * 8, 2, z, Blocks.IRON_BARS);
                d.set(side * 8, 3, z, Blocks.SEA_LANTERN);
            }
        }
        // szyld na slupkach
        for (int x : new int[] {-2, 2}) for (int y = 1; y <= 3; y++) d.set(x, y, 6, Blocks.IRON_BARS);
        for (int x = -2; x <= 2; x++) d.set(x, 4, 6, Blocks.GRAY_CONCRETE);
        d.set(0, 4, 5, Drogi.BOARD.get());
    }

    /** Sad 17 na 16: kolumny i waga nad wejsciem, w srodku sala rozpraw. */
    private static void court(Draft d) {
        Block stone = Blocks.POLISHED_DEEPSLATE, wood = Blocks.DARK_OAK_PLANKS, wall = Blocks.CALCITE;
        d.fill(-8, 1, -4, 8, 6, -1, Blocks.AIR);
        shell(d, -8, 8, 8, 15, 6, wall, stone, stone, Blocks.STRIPPED_DARK_OAK_WOOD, Blocks.POLISHED_DIORITE);
        for (int x : new int[] {-4, 4}) for (int z : new int[] {3, 7, 12}) d.set(x, 7, z, Blocks.SEA_LANTERN);
        entrance(d, 5);
        // portyk i waga sprawiedliwosci
        d.fill(-7, 0, -3, 7, 0, -1, stone);
        for (int x : new int[] {-7, -4, 4, 7}) for (int y = 1; y <= 5; y++) d.set(x, y, -3, Blocks.QUARTZ_PILLAR);
        d.fill(-7, 6, -3, 7, 6, -1, Blocks.SMOOTH_QUARTZ);
        for (int k = 0; k < 3; k++) for (int x = -6 + k * 2; x <= 6 - k * 2; x++) d.set(x, 7 + k, -3, Blocks.SMOOTH_QUARTZ);
        for (int y = 10; y <= 13; y++) d.set(0, y, -3, Blocks.GOLD_BLOCK);
        for (int x = -3; x <= 3; x++) d.set(x, 13, -3, Blocks.GOLD_BLOCK);
        for (int x : new int[] {-3, 3}) {
            d.set(x, 12, -3, Blocks.CHAIN);
            for (int k = -1; k <= 1; k++) d.set(x + k, 11, -3, Blocks.GOLD_BLOCK);
        }
        for (int x : new int[] {-6, -5, -3, -2, 2, 3, 5, 6}) for (int y = 2; y <= 4; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {3, 4, 6, 7, 10, 11}) for (int y = 2; y <= 4; y++) for (int x : new int[] {-8, 8}) d.set(x, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        // publicznosc i barierka
        d.fill(0, 1, 1, 0, 1, 8, Blocks.RED_CARPET);
        for (int z = 2; z <= 6; z += 2) for (int x = 2; x <= 6; x++) for (int side : new int[] {-1, 1}) d.stair(side * x, 1, z, Blocks.DARK_OAK_STAIRS, Direction.NORTH);
        for (int x = 2; x <= 7; x++) for (int side : new int[] {-1, 1}) d.set(side * x, 1, 8, Blocks.DARK_OAK_FENCE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.FenceBlock.EAST, side * x != -2).setValue(net.minecraft.world.level.block.FenceBlock.WEST, side * x != 2));
        // stoly policjanta i obroncy
        for (int side : new int[] {-1, 1}) {
            d.fill(side < 0 ? -5 : 4, 1, 10, side < 0 ? -4 : 5, 1, 10, wood);
            d.set(side * 5, 2, 10, Blocks.LANTERN);
        }
        // podwyzszenie i stol sedziego
        d.fill(-4, 1, 12, 4, 1, 14, wood);
        d.fill(-3, 2, 12, 3, 2, 12, stone);
        d.set(0, 2, 12, Drogi.COURT.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(3, 3, 12, Blocks.LANTERN);
        d.stair(5, 1, 13, Blocks.DARK_OAK_STAIRS, Direction.WEST);
        d.set(-4, 2, 13, Blocks.BARREL); // wyplata sedziego
        for (int x : new int[] {-4, -3, 3, 4}) for (int y = 2; y <= 4; y++) d.set(x, y, 14, Blocks.BOOKSHELF);
        for (int x = -2; x <= 2; x++) for (int y = 3; y <= 6; y++) d.set(x, y, 15, y > 4 ? Blocks.WHITE_WOOL : Blocks.RED_WOOL);
        d.set(-7, 1, 14, Blocks.POTTED_FERN);
        d.set(7, 1, 14, Blocks.POTTED_BAMBOO);
    }

    /** Lotnisko: pas 65 na 9, wieza, hangar na samolot i dwa ladowiska. */
    private static void airport(Draft d) {
        Block white = Blocks.WHITE_CONCRETE, grey = Blocks.LIGHT_GRAY_CONCRETE, blue = Blocks.BLUE_CONCRETE;
        for (int x = -32; x <= 32; x++) for (int z = -16; z <= -8; z++) {
            boolean edge = z == -16 || z == -8, mid = z == -12 && Math.floorMod(x, 6) < 3 && Math.abs(x) < 26, bars = Math.abs(x) >= 28 && Math.abs(x) <= 31 && z % 2 == 0 && !edge;
            d.set(x, 0, z, mid || bars ? white : Drogi.ASPHALT.get());
            for (int y = 1; y <= 4; y++) d.set(x, y, z, Blocks.AIR);
            if (edge && Math.floorMod(x, 8) == 0) d.set(x, 0, z, Blocks.SEA_LANTERN);
        }
        d.fill(-20, 0, -7, 19, 0, 1, grey); // plyta
        d.fill(-20, 1, -7, 19, 5, 1, Blocks.AIR);
        d.fill(10, 0, -7, 14, 0, 1, Drogi.ASPHALT.get());
        // ladowiska
        d.fill(-20, 0, 2, -8, 0, 12, grey);
        d.fill(-20, 1, 2, -8, 5, 12, Blocks.AIR);
        for (int cz : new int[] {-2, 7}) for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) {
            double r = Math.sqrt(dx * dx + dz * dz);
            if (r < 4.5) d.set(-14 + dx, 0, cz + (cz > 0 ? -3 : 0) + dz + (cz > 0 ? 3 : -0), r > 3.4 ? Blocks.YELLOW_CONCRETE : Drogi.ASPHALT.get());
        }
        for (int cz : new int[] {-2, 7}) d.set(-14, 0, cz, Drogi.HELIPAD.get());
        // wieza kontroli
        for (int x = -4; x <= 4; x++) for (int z = 2; z <= 10; z++) {
            boolean out = Math.abs(x) == 4 || z == 2 || z == 10;
            d.set(x, 0, z, Blocks.POLISHED_ANDESITE);
            for (int y = 1; y <= 4; y++) d.set(x, y, z, out ? y == 1 ? blue : white : Blocks.AIR);
            d.set(x, 5, z, out ? blue : grey);
        }
        for (int x = -2; x <= 2; x++) for (int z = 4; z <= 8; z++) {
            boolean out = Math.abs(x) == 2 || z == 4 || z == 8;
            for (int y = 6; y <= 10; y++) if (out) d.set(x, y, z, white);
        }
        for (int x = -3; x <= 3; x++) for (int z = 3; z <= 9; z++) {
            boolean out = Math.abs(x) == 3 || z == 3 || z == 9;
            d.set(x, 11, z, blue);
            for (int y = 12; y <= 13; y++) d.set(x, y, z, out ? Blocks.LIGHT_BLUE_STAINED_GLASS : Blocks.AIR);
            d.set(x, 14, z, white);
        }
        d.set(0, 14, 6, Blocks.SEA_LANTERN);
        d.set(0, 15, 6, Blocks.IRON_BARS);
        d.set(0, 16, 6, Blocks.LIGHTNING_ROD);
        d.door(0, 2, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.set(0, 4, 1, Drogi.BOARD.get());
        for (int x : new int[] {-3, -2, 2, 3}) for (int y = 2; y <= 3; y++) d.set(x, y, 2, Blocks.LIGHT_BLUE_STAINED_GLASS);
        d.set(0, 5, 6, Blocks.SEA_LANTERN);
        d.fill(-3, 1, 8, -1, 1, 8, Blocks.DARK_OAK_PLANKS);
        for (int x = 1; x <= 3; x++) d.stair(x, 1, 9, Blocks.DARK_OAK_STAIRS, Direction.SOUTH);
        d.set(-3, 1, 3, Blocks.POTTED_BAMBOO);
        // hangar
        for (int x = 5; x <= 19; x++) for (int z = 2; z <= 14; z++) {
            boolean out = x == 5 || x == 19 || z == 14;
            d.set(x, 0, z, Blocks.SMOOTH_STONE);
            for (int y = 1; y <= 6; y++) d.set(x, y, z, out ? y == 1 ? blue : grey : Blocks.AIR);
            d.set(x, 7, z, x == 5 || x == 19 || z == 2 || z == 14 ? blue : grey);
        }
        for (int[] l : new int[][] {{9, 5}, {15, 5}, {9, 11}, {15, 11}}) d.set(l[0], 7, l[1], Blocks.SEA_LANTERN);
        for (int x : new int[] {7, 8, 17}) d.set(x, 1, 13, Blocks.BARREL);
        d.set(16, 1, 13, Blocks.CRAFTING_TABLE);
    }

    /** Urzad 19 na 15 z kolumnami, flagami i gabinetem burmistrza. */
    private static void townHall(Draft d) {
        Block inner = Blocks.SMOOTH_SANDSTONE;
        d.fill(-9, 1, -4, 9, 6, -1, Blocks.AIR);
        shell(d, -9, 9, 9, 14, 6, Blocks.SMOOTH_QUARTZ, Blocks.STONE_BRICKS, Blocks.RED_CONCRETE, inner, Blocks.POLISHED_DIORITE);
        for (int x = -9; x <= 9; x++) for (int z = 0; z <= 14; z += 14) d.set(x, 7, z, Blocks.SMOOTH_QUARTZ);
        for (int z = 0; z <= 14; z++) for (int x = -9; x <= 9; x += 18) d.set(x, 7, z, Blocks.SMOOTH_QUARTZ);
        for (int x : new int[] {-6, 0, 6}) for (int z : new int[] {3, 7, 12}) d.set(x, 7, z, Blocks.SEA_LANTERN);
        entrance(d, 5);
        // portyk
        d.fill(-7, 0, -3, 7, 0, -1, Blocks.POLISHED_DIORITE);
        for (int x : new int[] {-7, -4, 4, 7}) for (int y = 1; y <= 5; y++) d.set(x, y, -3, Blocks.QUARTZ_PILLAR);
        d.fill(-7, 6, -3, 7, 6, -1, Blocks.SMOOTH_QUARTZ);
        for (int k = 0; k < 3; k++) for (int x = -6 + k * 2; x <= 6 - k * 2; x++) d.set(x, 7 + k, -3, Blocks.SMOOTH_QUARTZ);
        d.set(0, 8, -4, Blocks.GOLD_BLOCK);
        for (int x : new int[] {-6, -5, -3, -2, 2, 3, 5, 6}) for (int y = 2; y <= 4; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {3, 4, 6, 7}) for (int y = 2; y <= 4; y++) for (int x : new int[] {-9, 9}) d.set(x, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        // maszt z flaga
        for (int y = 9; y <= 14; y++) d.set(-8, y, 1, Blocks.IRON_BARS);
        d.fill(-7, 14, 1, -5, 14, 1, Blocks.WHITE_WOOL);
        d.fill(-7, 13, 1, -5, 13, 1, Blocks.RED_WOOL);
        // hol i okienko
        d.fill(-1, 1, 1, 1, 1, 7, Blocks.RED_CARPET);
        for (int x : new int[] {-8, 8}) for (int z = 2; z <= 5; z++) d.stair(x, 1, z, Blocks.DARK_OAK_STAIRS, x < 0 ? Direction.WEST : Direction.EAST);
        for (int x : new int[] {-8, 8}) d.set(x, 1, 1, Blocks.POTTED_BAMBOO);
        for (int x = -8; x <= 6; x++) {
            d.set(x, 1, 8, Blocks.DARK_OAK_PLANKS);
            if (Math.abs(x) > 1) d.set(x, 2, 8, Blocks.GLASS_PANE);
        }
        d.set(0, 1, 8, Drogi.TOWN_HALL.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(-3, 1, 9, Blocks.LECTERN.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        d.set(5, 1, 9, Blocks.BARREL); // wyplata urzednika
        // gabinet burmistrza
        for (int x = -8; x <= 8; x++) for (int y = 1; y <= 6; y++) d.set(x, y, 11, inner);
        d.door(4, 11, Blocks.DARK_OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x : new int[] {-8, -7, -6, -5, -4, -3, -2, -1}) for (int y = 1; y <= 3; y++) if (x < -5 || x > -3) d.set(x, y, 13, Blocks.BOOKSHELF);
        d.fill(-4, 1, 12, -4, 1, 12, Blocks.DARK_OAK_PLANKS);
        d.stair(-4, 1, 13, Blocks.DARK_OAK_STAIRS, Direction.SOUTH);
        d.set(8, 1, 13, Blocks.POTTED_FERN);
        d.set(7, 1, 13, Blocks.BARREL);
    }

    /** Szkola 17 na 15: korytarz z ksiazkami i klasa na 16 dzieci. */
    private static void school(Draft d) {
        Block inner = Blocks.WHITE_CONCRETE;
        shell(d, -8, 8, 8, 14, 5, Blocks.YELLOW_TERRACOTTA, Blocks.BRICKS, Blocks.RED_TERRACOTTA, inner, Blocks.OAK_PLANKS);
        for (int x : new int[] {-5, 0, 5}) for (int z : new int[] {2, 7, 11}) d.set(x, 6, z, Blocks.SEA_LANTERN);
        entrance(d, 6);
        for (int x : new int[] {-6, -5, -4, -3, 3, 4, 5, 6}) for (int y = 2; y <= 4; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {6, 7, 9, 10, 12}) for (int y = 2; y <= 4; y++) for (int x : new int[] {-8, 8}) d.set(x, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int x = -7; x <= 7; x++) for (int y = 1; y <= 5; y++) d.set(x, y, 4, inner);
        d.door(0, 4, Blocks.OAK_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x : new int[] {-7, -6, 6, 7}) for (int y = 1; y <= 3; y++) d.set(x, y, 3, Blocks.BOOKSHELF);
        for (int x = 2; x <= 4; x++) d.set(x, 1, 3, Blocks.BARREL); // szafki na plecaki
        d.set(-3, 1, 3, Blocks.POTTED_FERN);
        // laweczki przodem do tablicy
        for (int z : new int[] {6, 9}) for (int x : new int[] {-6, -5, -3, -2, 2, 3, 5, 6}) {
            d.stair(x, 1, z, Blocks.SPRUCE_STAIRS, Direction.NORTH);
            d.set(x, 1, z + 1, Blocks.BIRCH_SLAB.defaultBlockState().setValue(net.minecraft.world.level.block.SlabBlock.TYPE, net.minecraft.world.level.block.state.properties.SlabType.TOP));
        }
        for (int x = -3; x <= 3; x++) for (int y = 2; y <= 4; y++) d.set(x, y, 13, Math.abs(x) == 3 || y == 4 ? Blocks.STRIPPED_OAK_WOOD : Blocks.GREEN_TERRACOTTA);
        for (int x = -3; x <= 3; x++) d.set(x, 1, 13, Blocks.STRIPPED_OAK_WOOD);
        d.set(-1, 1, 12, Drogi.SCHOOL.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(-6, 1, 13, Blocks.BOOKSHELF);
        d.set(-5, 1, 13, Blocks.CARTOGRAPHY_TABLE);
        d.set(6, 1, 13, Blocks.BARREL); // wyplata nauczyciela
        d.set(5, 1, 13, Blocks.POTTED_BAMBOO);
        // przystanek szkolny
        d.set(5, 0, -2, Blocks.STONE_BRICKS);
        d.set(5, 1, -2, Drogi.BUS_STOP.get().defaultBlockState().setValue(BusStopBlock.FACING, Direction.NORTH));
    }

    /** Restauracja 15 na 13: cztery stoliki, lada i otwarta kuchnia. */
    private static void restaurant(Draft d) {
        shell(d, -7, 7, 7, 12, 4, Blocks.WHITE_TERRACOTTA, Blocks.DARK_OAK_PLANKS, Blocks.RED_CONCRETE, Blocks.BIRCH_PLANKS, Blocks.SPRUCE_PLANKS);
        for (int x : new int[] {-4, 0, 4}) for (int z : new int[] {3, 6, 10}) d.set(x, 5, z, Blocks.SEA_LANTERN);
        entrance(d, 5);
        for (int x = -6; x <= 6; x++) if (Math.abs(x) > 1) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.GLASS);
        for (int x = -7; x <= 7; x++) d.set(x, 4, -1, x % 2 == 0 ? Blocks.RED_WOOL : Blocks.WHITE_WOOL); // markiza
        for (int x : new int[] {-4, 4}) for (int z : new int[] {3, 6}) {
            d.set(x, 1, z, Blocks.DARK_OAK_FENCE);
            d.set(x, 2, z, Blocks.RED_CARPET);
            d.stair(x - 1, 1, z, Blocks.SPRUCE_STAIRS, Direction.WEST);
            d.stair(x + 1, 1, z, Blocks.SPRUCE_STAIRS, Direction.EAST);
        }
        d.set(-6, 1, 1, Blocks.POTTED_BAMBOO);
        d.set(6, 1, 1, Blocks.POTTED_BAMBOO);
        // lada z przejsciem po prawej, za nia kuchnia
        for (int x = -6; x <= 4; x++) {
            d.set(x, 1, 8, Blocks.DARK_OAK_PLANKS);
            d.set(x, 4, 8, Blocks.DARK_OAK_PLANKS);
        }
        d.set(0, 1, 8, Drogi.RESTAURANT.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        d.set(-3, 2, 8, Blocks.CAKE);
        d.set(3, 2, 8, Blocks.LANTERN);
        for (int x : new int[] {-5, -4, -1}) d.set(x, 1, 11, Blocks.SMOKER.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.FACING, Direction.NORTH));
        d.set(-6, 1, 11, Blocks.SMOOTH_QUARTZ);
        d.set(-3, 1, 11, Blocks.SMOOTH_QUARTZ);
        d.set(-2, 1, 11, Blocks.CAULDRON);
        d.set(0, 1, 11, Blocks.SMOOTH_QUARTZ);
        for (int x = 2; x <= 4; x++) for (int y = 1; y <= 2; y++) d.set(x, y, 11, Blocks.BARREL);
        d.set(6, 1, 11, Blocks.BARREL); // wyplata kucharza
        for (int x = -6; x <= 0; x++) d.set(x, 3, 11, Blocks.IRON_BARS);
    }

    private static void post(Draft d) {
        Block yellow = Blocks.YELLOW_CONCRETE, blue = Blocks.BLUE_CONCRETE;
        shell(d, -5, 5, 12, 10, 4, yellow, blue, blue, Blocks.WHITE_CONCRETE, Blocks.SMOOTH_SANDSTONE);
        for (int[] l : new int[][] {{-2, 2}, {2, 2}, {-2, 7}, {2, 7}, {8, 3}, {8, 7}}) d.set(l[0], 5, l[1], Blocks.SEA_LANTERN);
        entrance(d, 5);
        for (int x : new int[] {-3, -2, 2, 3}) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {2, 3, 7, 8}) for (int y = 2; y <= 3; y++) d.set(-5, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        gate(d, 6, 11, 3);
        // okienko z lada przez cala szerokosc
        for (int x = -4; x <= 4; x++) {
            d.set(x, 1, 4, Blocks.BIRCH_PLANKS);
            d.set(x, 4, 4, Blocks.BIRCH_PLANKS);
        }
        d.set(0, 1, 4, Drogi.POST.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        for (int x : new int[] {-3, -2, 2, 3}) d.set(x, 2, 4, Blocks.GLASS_PANE);
        d.stair(-4, 1, 1, Blocks.BIRCH_STAIRS, Direction.WEST);
        d.stair(-4, 1, 2, Blocks.BIRCH_STAIRS, Direction.WEST);
        d.set(4, 1, 1, Blocks.POTTED_FERN);
        // sortownia
        for (int x = -4; x <= 4; x++) if (x != 0) for (int y = 1; y <= 3; y++) d.set(x, y, 9, y == 2 ? Blocks.BARREL : Blocks.BOOKSHELF);
        d.set(-4, 1, 6, Blocks.BARREL); // wyplata pocztowca
        d.set(-3, 1, 6, Blocks.CARTOGRAPHY_TABLE);
        d.set(3, 1, 7, Blocks.WHITE_WOOL);
        d.set(3, 2, 7, Blocks.WHITE_CARPET);
        d.set(4, 1, 7, Blocks.BROWN_WOOL);
        d.door(5, 6, Blocks.BIRCH_DOOR, Direction.EAST, DoorHingeSide.LEFT);
        // skrzynki przed wejsciem
        d.set(3, 0, -2, Blocks.SMOOTH_SANDSTONE);
        d.set(3, 1, -2, Drogi.MAILBOX.get().defaultBlockState().setValue(MailboxBlock.FACING, Direction.NORTH));
    }

    /** Szpital 23 na 16: recepcja z lekarzem, sala na 7 lozek i podjazd dla karetki. */
    private static void hospital(Draft d) {
        Block white = Blocks.WHITE_CONCRETE, green = Blocks.GREEN_CONCRETE;
        shell(d, -8, 7, 14, 15, 4, white, green, green, Blocks.LIGHT_GRAY_CONCRETE, Blocks.POLISHED_DIORITE);
        for (int[] l : new int[][] {{-5, 3}, {0, 3}, {4, 3}, {-5, 10}, {0, 10}, {4, 10}, {11, 4}, {11, 10}}) d.set(l[0], 5, l[1], Blocks.SEA_LANTERN);
        entrance(d, 5);
        for (int x : new int[] {-6, -5, -4, -2, 2, 4, 5}) for (int y = 2; y <= 3; y++) d.set(x, y, 0, Blocks.LIGHT_BLUE_STAINED_GLASS);
        for (int z : new int[] {3, 4, 10, 11}) for (int y = 2; y <= 3; y++) d.set(-8, y, z, Blocks.LIGHT_BLUE_STAINED_GLASS);
        gate(d, 8, 13, 3);
        for (int[] c : new int[][] {{-5, 8}, {-5, 9}, {-5, 10}, {-6, 9}, {-4, 9}}) d.set(c[0], c[1], 0, Blocks.LIME_CONCRETE); // zielony krzyz na dachu
        d.set(-5, 7, 0, white);
        // recepcja
        for (int x = -2; x <= 2; x++) d.set(x, 1, 5, Blocks.QUARTZ_BLOCK);
        d.set(0, 1, 5, Drogi.HOSPITAL.get().defaultBlockState().setValue(CityBlock.FACING, Direction.NORTH));
        for (int z = 2; z <= 5; z++) d.stair(-7, 1, z, Blocks.QUARTZ_STAIRS, Direction.WEST);
        d.set(-7, 1, 1, Blocks.POTTED_FERN);
        d.set(6, 1, 1, Blocks.POTTED_BAMBOO);
        d.set(6, 1, 5, Blocks.BARREL); // wyplata lekarza
        // sala
        for (int x = -7; x <= 6; x++) for (int y = 1; y <= 4; y++) d.set(x, y, 7, y == 1 ? Blocks.LIGHT_GRAY_CONCRETE : y == 4 ? Blocks.LIGHT_GRAY_CONCRETE : Blocks.GLASS);
        d.door(-4, 7, Blocks.BIRCH_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        d.door(4, 7, Blocks.BIRCH_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        for (int x = -7; x <= 5; x += 2) {
            BlockState b = Blocks.WHITE_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            d.set(x, 1, 13, b);
            d.set(x, 1, 14, b.setValue(BedBlock.PART, BedPart.HEAD));
            d.set(x + 1, 1, 14, Blocks.QUARTZ_BLOCK);
        }
        d.set(-7, 1, 8, Blocks.CAULDRON);
        d.set(-6, 1, 8, Blocks.BREWING_STAND);
        d.set(6, 1, 8, Blocks.BARREL);
        d.door(7, 10, Blocks.BIRCH_DOOR, Direction.EAST, DoorHingeSide.LEFT);
        d.set(13, 1, 14, Blocks.BARREL);
    }

    /** Zelazne drzwi: od frontu czytnik kart, od srodka przycisk. */
    private static void secureDoor(Draft d, int x, int y, int z) {
        d.door(x, y, z, Blocks.IRON_DOOR, Direction.SOUTH, DoorHingeSide.LEFT);
        int post = x == 4 ? x - 1 : x + 1;
        d.device(post, y + 1, z - 1, Drogi.READER.get(), Direction.NORTH);
        d.button(post, y + 1, z + 1, Direction.SOUTH);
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
        build(level, ground, dir, null);
    }

    void build(ServerLevel level, BlockPos ground, Direction dir, @javax.annotation.Nullable net.minecraft.world.entity.player.Player by) {
        Map<BlockPos, BlockState> plan = plan(ground, dir);
        plan.forEach((p, s) -> level.setBlock(p, s, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        plan.keySet().forEach(p -> { // kraty lacza sie z sasiadami
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.IRON_BARS) || s.is(Blocks.GLASS_PANE)) level.setBlock(p, Block.updateFromNeighbourShapes(s, level, p), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        });
        plan.keySet().forEach(p -> {
            var be = level.getBlockEntity(p);
            if (be instanceof BoardBlockEntity b) b.set(style.name, style.ordinal(), true);
            if (be instanceof VaultBlockEntity v) v.add(BankData.get(level).firstVault());
            if (be instanceof DeviceBlockEntity d && by != null) d.owner = by.getUUID();
            if (be instanceof DeviceBlockEntity d && d.kind() == SecurityBlock.Kind.PANEL && by != null) {
                for (int i = 0; i < 2; i++) net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(by, CardItem.of(d.code)); // dla Ciebie i kolegi
            }
        });
        if (by != null) plan.keySet().forEach(p -> {
            if (level.getBlockEntity(p) instanceof ShopBlockEntity shop) shop.owner = by.getUUID();
            if (level.getBlockEntity(p) instanceof TownHallBlockEntity hall) hall.setMayor(by);
        });
        if (this == AIRPORT) {
            for (int i = 0; i < 2; i++) {
                Vehicle a = (i == 0 ? Kind.PLANE : Kind.HELI).type().create(level);
                BlockPos at = local(ground, dir, i == 0 ? 12 : -14, 1, i == 0 ? 7 : 4);
                a.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, dir.getOpposite().toYRot(), 0);
                a.setColor(i == 0 ? 0xF4F4F0 : 0x2C64C8);
                level.addFreshEntity(a);
            }
            return;
        }
        if (this == SCHOOL || this == RESTAURANT || this == TOWN_HALL || this == FUEL || this == SHOP || this == TRANSFER || this == COURT) return;
        Kind kind = this == POLICE ? Kind.POLICE : this == BANK ? Kind.VAN : this == FIRE ? Kind.FIRETRUCK : this == POST ? Kind.MAIL : Kind.AMBULANCE;
        BlockPos at = this == POLICE ? local(ground, dir, 8, 1, 5) : this == BANK ? local(ground, dir, -4, 1, 18) : this == FIRE ? local(ground, dir, 8, 1, 6) : this == POST ? local(ground, dir, 8, 1, 5) : local(ground, dir, 10, 1, 6);
        Vehicle car = kind.type().create(level); // przodem do wyjazdu, furgonetka na podjezdzie z tylu
        car.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, (this == BANK ? dir.getCounterClockWise() : dir.getOpposite()).toYRot(), 0);
        if (kind == Kind.VAN) car.setColor(0x2B3A4A);
        if (kind.service() || kind == Kind.MAIL) car.home = at;
        level.addFreshEntity(car);
    }

    String title() {
        return style.name;
    }

    /** Poczatek drogi: przed podjazdem, a gdy go nie ma, przed drzwiami. */
    BlockPos exit(BlockPos ground, Direction dir) {
        return switch (this) {
            case POLICE -> local(ground, dir, 8, 0, -5);
            case BANK -> local(ground, dir, 0, 0, 22);
            case FIRE -> local(ground, dir, 11, 0, -6);
            case HOSPITAL -> local(ground, dir, 10, 0, -6);
            case POST -> local(ground, dir, 8, 0, -6);
            case SCHOOL -> local(ground, dir, 3, 0, -5);
            case RESTAURANT -> local(ground, dir, 0, 0, -4);
            case TOWN_HALL, COURT -> local(ground, dir, 0, 0, -7);
            case AIRPORT -> local(ground, dir, 0, 0, -20);
            case FUEL -> local(ground, dir, 0, 0, -3);
            case SHOP -> local(ground, dir, 0, 0, -8);
            case TRANSFER -> local(ground, dir, 0, 0, -3);
        };
    }

    /** Miejsce z ukladu lokalnego w swiecie. */
    static BlockPos local(BlockPos ground, Direction dir, int x, int y, int z) {
        Rotation r = Rotation.NONE;
        for (Rotation q : Rotation.values()) if (q.rotate(Direction.SOUTH) == dir) r = q;
        return new BlockPos(x, y, z).rotate(r).offset(ground);
    }
}
