package pl.tunel;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.synth.SimplexNoise;
import net.minecraft.world.phys.AABB;

/** Stawia gore warstwa po warstwie, wiec widac, jak rosnie. Nad drogami zostawia tunel. */
final class MountainJob extends TunnelJob {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final TagKey<Block> ROAD = TagKey.create(Registries.BLOCK, ResourceLocation.parse("drogi:droga"));
    /** Wolna wysokosc tunelu nad jezdnia. */
    private static final int CLEAR = 6;
    private static final int NONE = 99;

    final TunnelHistory history;
    boolean roads;
    private final Mountains.Selection s;
    private final int x0, z0, w, l;
    /** Ziemia przed budowa i szczyt kazdej kolumny. */
    private final int[] ground, top;
    /** Odleglosc od jezdni i jej wysokosc; NONE = daleko. */
    private final int[] near, floor;
    /** Przesuniecie od osi zamowionego tunelu albo NONE. */
    private final int[] band;
    @Nullable private BlockPos building;
    private final SimplexNoise noise;
    private final RandomSource random;
    private int y, minY, maxY, cell, placed;
    @Nullable private ChunkHold hold;

    MountainJob(ServerLevel level, UUID owner, Mountains.Selection s) {
        super(level, owner);
        this.s = s;
        history = new TunnelHistory(level);
        history.fast = true;
        x0 = Math.min(s.a.getX(), s.b.getX());
        z0 = Math.min(s.a.getZ(), s.b.getZ());
        w = Math.abs(s.a.getX() - s.b.getX()) + 1;
        l = Math.abs(s.a.getZ() - s.b.getZ()) + 1;
        ground = new int[w * l];
        top = new int[w * l];
        near = new int[w * l];
        floor = new int[w * l];
        band = new int[w * l];
        random = RandomSource.create(s.seed);
        noise = new SimplexNoise(random);
        survey();
    }

    @Nullable
    String refuse() {
        if (building != null) return "W zaznaczonym terenie coś stoi (" + building.toShortString() + ") i góra by to zakopała. Zaznacz wolny teren. Drogi mogą zostać, zrobię nad nimi tunel.";
        return null;
    }

    private int i(int x, int z) {
        return x * l + z;
    }

    private static boolean natural(BlockState b) {
        return b.is(BlockTags.DIRT) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(BlockTags.TERRACOTTA) || b.is(BlockTags.SNOW) || b.is(BlockTags.ICE)
                || b.is(BlockTags.COAL_ORES) || b.is(BlockTags.IRON_ORES) || b.is(Blocks.GRAVEL) || b.is(Blocks.CLAY) || b.is(Blocks.SANDSTONE) || b.is(Blocks.RED_SANDSTONE)
                || b.is(Blocks.CALCITE) || b.is(Blocks.COBBLESTONE) || b.is(Blocks.MOSSY_COBBLESTONE) || b.is(Blocks.BEDROCK) || b.is(Blocks.DIRT_PATH) || b.is(Blocks.MAGMA_BLOCK);
    }

    private void survey() {
        boolean[] odd = new boolean[w * l];
        for (int x = x0 >> 4; x <= x0 + w - 1 >> 4; x++) for (int z = z0 >> 4; z <= z0 + l - 1 >> 4; z++) level.getChunk(x, z); // niewczytany teren ma "wysokosc" na samym dnie swiata
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = 0; x < w; x++) for (int z = 0; z < l; z++) {
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x0 + x, z0 + z) - 1;
            BlockState b = level.getBlockState(p.set(x0 + x, h, z0 + z));
            while (h > level.getMinBuildHeight() && (b.canBeReplaced() || b.is(Blocks.BARRIER) || b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES))) b = level.getBlockState(p.set(x0 + x, --h, z0 + z)); // drzewa i woda nie licza sie jako ziemia
            int n = i(x, z);
            ground[n] = h;
            near[n] = band[n] = NONE;
            if (b.is(ROAD)) {
                near[n] = 0;
                floor[n] = h;
                roads = true;
            } else odd[n] = !natural(b);
        }
        if (s.tunnel != Mountains.Tunnel.BRAK) tunnel(odd);
        spread();
        for (int x = 0; x < w; x++) for (int z = 0; z < l; z++) {
            int n = i(x, z);
            if (odd[n] && near[n] > 2 && building == null) building = new BlockPos(x0 + x, ground[n], z0 + z); // znak albo latarnia przy drodze nie przeszkadza
            int add = near[n] == NONE && odd[n] ? 0 : shape(x, z);
            top[n] = Math.min(ground[n] + add, level.getMaxBuildHeight() - 12);
        }
        y = Integer.MAX_VALUE;
        for (int n = 0; n < top.length; n++) {
            y = Math.min(y, Math.min(ground[n], near[n] != NONE ? floor[n] : ground[n]));
            maxY = n == 0 ? top[n] : Math.max(maxY, top[n]);
        }
        minY = y;
    }

    /** Os tunelu przez srodek terenu, z podloga zmieniajaca sie najwyzej o blok. */
    private void tunnel(boolean[] odd) {
        boolean alongX = s.tunnel == Mountains.Tunnel.WZDLUZ_X;
        int length = alongX ? w : l, mid = (alongX ? l : w) / 2, last = 0;
        for (int d = 0; d < length; d++) {
            int g = ground[alongX ? i(d, mid) : i(mid, d)];
            last = d == 0 ? g : Mth.clamp(g, last - 1, last + 1);
            for (int o = -2; o <= 2; o++) {
                int n = alongX ? i(d, mid + o) : i(mid + o, d);
                near[n] = 0;
                floor[n] = last;
                band[n] = o;
                odd[n] = false;
            }
        }
    }

    /** Liczy, jak daleko kazda kolumna ma do jezdni (do 3 blokow). */
    private void spread() {
        for (int step = 1; step <= 3; step++) {
            int[] old = near.clone();
            for (int x = 0; x < w; x++) for (int z = 0; z < l; z++) {
                int n = i(x, z);
                if (old[n] != NONE) continue;
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    int a = x + dx, b = z + dz;
                    if (a < 0 || b < 0 || a >= w || b >= l || old[i(a, b)] != step - 1) continue;
                    floor[n] = near[n] == NONE ? floor[i(a, b)] : Math.max(floor[n], floor[i(a, b)]);
                    near[n] = step;
                }
            }
        }
    }

    /** O ile blokow rosnie kolumna: na brzegu 0, w srodku pelna wysokosc, z graniami i nierownym brzegiem. */
    private int shape(int x, int z) {
        double u = (x + 0.5) / w * 2 - 1, v = (z + 0.5) / l * 2 - 1;
        double r = Math.sqrt(u * u + v * v) + 0.14 * noise.getValue(x / 26.0, z / 26.0);
        double base = Mth.clamp(1 - r, 0, 1);
        if (base == 0) return 0;
        double smooth = base * base * (3 - 2 * base);
        double ridge = 1 - Math.abs(noise.getValue(x / 20.0 + 100, z / 20.0 - 40));
        double rough = noise.getValue(x / 7.0 - 60, z / 7.0 + 30) * Math.min(1.8, s.height * 0.05) * Math.min(1, base * 4);
        return Math.max(0, (int) Math.round(s.height * (smooth * 0.68 + base * 0.36 * ridge) + rough));
    }

    @Override
    void cancel() {
        if (hold != null) hold.release();
    }

    @Override
    boolean tick() {
        if (hold == null) hold = new ChunkHold(level, x0, z0, x0 + w - 1, z0 + l - 1);
        int budget = TunelConfig.MOUNTAIN_PER_TICK.get(), checks = 30000;
        while (budget > 0 && checks-- > 0) {
            if (cell == w * l) {
                cell = 0;
                if (++y > maxY) {
                    if (s.kind == Mountains.Kind.TRAWA || s.kind == Mountains.Kind.SNIEG) forest();
                    lift();
                    hold.release();
                    say("§aGóra gotowa! §fPostawiono " + placed + " bloków." + (s.tunnel != Mountains.Tunnel.BRAK || roads ? " W środku jest tunel." : "") + " Cofniesz ją przez /gora cofnij");
                    return true;
                }
            }
            int x = cell / l, z = cell % l, n = cell++;
            BlockState b = at(n, x, z);
            if (b != null && put(new BlockPos(x0 + x, y, z0 + z), b)) {
                budget--;
                placed++;
            }
        }
        lift();
        status("Góra rośnie... " + Mth.clamp((y - minY) * 100 / Math.max(1, maxY - minY), 0, 99) + "%");
        return false;
    }

    /** Co ma byc w tej kolumnie na obecnej wysokosci; null = bez zmian. */
    @Nullable
    private BlockState at(int n, int x, int z) {
        int g = ground[n], t = top[n];
        if (near[n] == NONE) return y > g && y <= t ? rock(n, x, z) : null;
        int f = floor[n];
        boolean roof = t >= f + CLEAR + 2;
        if (near[n] <= 2) {
            if (band[n] != NONE) {
                if (y == f) return road(band[n]);
                if (y < f) return y > g ? Blocks.STONE.defaultBlockState() : null;
                if (y <= g && y <= f + CLEAR) return Blocks.AIR.defaultBlockState();
            }
            if (y <= f + CLEAR || !roof) return null;
            if (y > t) return null;
            if (y == f + CLEAR + 1) return (band[n] == 0 || band[n] == NONE && near[n] == 0 && (x + z) % 5 == 0) && Math.floorMod(s.tunnel == Mountains.Tunnel.WZDLUZ_Z ? z : x, 6) == 0
                    ? Blocks.SEA_LANTERN.defaultBlockState() : Blocks.STONE_BRICKS.defaultBlockState();
            return rock(n, x, z);
        }
        if (y <= g || y > t) return null;
        return roof && y <= f + CLEAR + 1 ? Blocks.STONE_BRICKS.defaultBlockState() : rock(n, x, z);
    }

    private BlockState road(int off) {
        BlockState b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(off == 0 ? "drogi:asfalt_linia" : "drogi:asfalt")).map(Block::defaultBlockState).orElse(null);
        if (b == null) return (off == 0 ? Blocks.POLISHED_ANDESITE : Blocks.SMOOTH_STONE).defaultBlockState();
        Property<?> axis = b.getBlock().getStateDefinition().getProperty("axis");
        return axis == null ? b : with(b, axis, s.tunnel == Mountains.Tunnel.WZDLUZ_X ? "x" : "z");
    }

    private static <T extends Comparable<T>> BlockState with(BlockState b, Property<T> p, String v) {
        return p.getValue(v).map(x -> b.setValue(p, x)).orElse(b);
    }

    private boolean steep(int x, int z) {
        int t = top[i(x, z)];
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int a = x + d.getStepX(), b = z + d.getStepZ();
            if (a >= 0 && b >= 0 && a < w && b < l && Math.abs(top[i(a, b)] - t) > 2) return true;
        }
        return false;
    }

    private BlockState rock(int n, int x, int z) {
        int depth = top[n] - y;
        double up = (y - ground[n]) / (double) Math.max(1, s.height);
        boolean steep = depth < 4 && steep(x, z);
        switch (s.kind) {
            case PUSTYNIA -> {
                if (depth < 2 && up < 0.12) return Blocks.RED_SAND.defaultBlockState();
                Block[] bands = {Blocks.TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.TERRACOTTA, Blocks.YELLOW_TERRACOTTA, Blocks.ORANGE_TERRACOTTA, Blocks.RED_TERRACOTTA, Blocks.TERRACOTTA, Blocks.WHITE_TERRACOTTA, Blocks.BROWN_TERRACOTTA};
                return bands[Math.floorMod(y + (int) Math.round(noise.getValue(x / 40.0, z / 40.0)), bands.length)].defaultBlockState();
            }
            case SNIEG -> {
                if (!steep && depth < 3) return Blocks.SNOW_BLOCK.defaultBlockState();
            }
            case TRAWA -> {
                boolean snow = s.height >= 40 && up > 0.72 + 0.05 * noise.getValue(x / 9.0, z / 9.0);
                if (!steep && depth == 0) return snow ? Blocks.SNOW_BLOCK.defaultBlockState() : up > 0.62 && s.height >= 25 ? stone(x, z) : Blocks.GRASS_BLOCK.defaultBlockState();
                if (!steep && depth < 4 && !snow && up <= 0.62) return Blocks.DIRT.defaultBlockState();
            }
            default -> { }
        }
        return stone(x, z);
    }

    private BlockState stone(int x, int z) {
        int r = random.nextInt(1000);
        if (top[i(x, z)] - y > 3) {
            if (r < 9) return Blocks.COAL_ORE.defaultBlockState();
            if (r < 14) return Blocks.IRON_ORE.defaultBlockState();
            if (r == 14) return Blocks.GOLD_ORE.defaultBlockState();
        }
        double v = noise.getValue(x / 11.0 + 7, y / 8.0, z / 11.0);
        return (v > 0.55 ? Blocks.ANDESITE : v < -0.6 ? Blocks.COBBLESTONE : v < -0.5 ? Blocks.GRAVEL : Blocks.STONE).defaultBlockState();
    }

    private boolean put(BlockPos p, BlockState to) {
        BlockState old = level.getBlockState(p);
        if (old == to || old.hasBlockEntity() || !old.isAir() && old.getFluidState().isEmpty() && old.getDestroySpeed(level, p) < 0) return false;
        if (to.is(Blocks.GRAVEL) && level.getBlockState(p.below()).canBeReplaced()) to = Blocks.STONE.defaultBlockState();
        if (!level.setBlock(p, to, QUIET)) return false;
        history.original.putIfAbsent(p, old);
        return true;
    }

    /** Swierki na trawiastych zboczach. */
    private void forest() {
        for (int x = 3; x < w - 3; x += 1 + random.nextInt(3)) for (int z = 3 + random.nextInt(3); z < l - 3; z += 4 + random.nextInt(7)) {
            int n = i(x, z);
            if (top[n] - ground[n] < 2 || near[n] != NONE || random.nextInt(3) != 0) continue;
            BlockPos at = new BlockPos(x0 + x, top[n], z0 + z);
            BlockState on = level.getBlockState(at);
            if (!on.is(Blocks.GRASS_BLOCK) && !(s.kind == Mountains.Kind.SNIEG && on.is(Blocks.SNOW_BLOCK) && top[n] - ground[n] < s.height * 0.55)) continue;
            int h = 5 + random.nextInt(4);
            BlockState leaves = Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
            for (int k = 2; k <= h + 1; k++) {
                int r = k > h ? 0 : k == h ? 1 : (h - k) % 2 == 0 ? 1 : 2;
                for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) {
                    BlockPos p = at.offset(dx, k, dz);
                    if ((r == 0 || Math.abs(dx) + Math.abs(dz) < 2 * r) && level.getBlockState(p).isAir()) put(p, leaves);
                }
            }
            for (int k = 1; k < h; k++) put(at.above(k), Blocks.SPRUCE_LOG.defaultBlockState());
        }
    }

    /** Kto stal na rosnacej gorze, jedzie w gore razem z nia. */
    private void lift() {
        AABB zone = new AABB(x0, minY, z0, x0 + w, maxY + 3, z0 + l);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, zone, e -> !e.isPassenger() && !e.isSpectator())) {
            BlockPos p = e.blockPosition();
            if (!level.getBlockState(p).isSuffocating(level, p) && !level.getBlockState(p.above()).isSuffocating(level, p.above())) continue;
            int x = Mth.clamp(p.getX() - x0, 0, w - 1), z = Mth.clamp(p.getZ() - z0, 0, l - 1);
            int up = Math.max(p.getY(), Math.min(y, top[i(x, z)])) + 1;
            while (up < level.getMaxBuildHeight() && !level.getBlockState(new BlockPos(p.getX(), up, p.getZ())).canBeReplaced()) up++;
            e.teleportTo(e.getX(), up, e.getZ());
        }
    }
}
