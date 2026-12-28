package pl.tunel;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RailBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/**
 * Kopalnia: poziomy co 8 blokow, korytarz glowny z torami, boczne co 7 blokow i krecone schody z polblokow.
 * Uklad lokalny: u w poprzek, v wzdluz (dluzszy bok). Schody sa przy v = 4.
 */
final class MineJob extends TunnelJob {
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    static final int STEP = 8, SHAFT = 4;
    /** Obwod kwadratu 5 na 5, od strony korytarza. */
    private static final int[][] RING = {{0, 2}, {1, 2}, {2, 2}, {2, 1}, {2, 0}, {2, -1}, {2, -2}, {1, -2}, {0, -2}, {-1, -2}, {-2, -2}, {-2, -1}, {-2, 0}, {-2, 1}, {-2, 2}, {-1, 2}};

    final TunnelHistory history;
    /** Skala nad ziemia, gdy pod spodem nie ma miejsca (np. plaski swiat). */
    final boolean above;
    private final Mines.Selection s;
    private final List<Block> fill;
    private final int x0, z0, wide, length, mid, levels;
    private final boolean alongX;
    private final int[] ground;
    /** Ziemia przy wejsciu; stad licza sie wszystkie poziomy. */
    final int surface;
    private final int bottom, top;
    @Nullable private BlockPos building;
    @Nullable private ChunkHold hold;
    private int y, cell, placed;

    MineJob(ServerLevel level, UUID owner, Mines.Selection s) {
        super(level, owner);
        this.s = s;
        fill = List.copyOf(s.fill);
        levels = s.levels;
        history = new TunnelHistory(level);
        history.fast = true;
        x0 = Math.min(s.a.getX(), s.b.getX());
        z0 = Math.min(s.a.getZ(), s.b.getZ());
        int w = Math.abs(s.a.getX() - s.b.getX()) + 1, l = Math.abs(s.a.getZ() - s.b.getZ()) + 1;
        alongX = w > l;
        wide = Math.min(w, l);
        length = Math.max(w, l);
        mid = wide / 2;
        for (int x = x0 >> 4; x <= x0 + w - 1 >> 4; x++) for (int z = z0 >> 4; z <= z0 + l - 1 >> 4; z++) level.getChunk(x, z);
        ground = new int[wide * length];
        boolean[] odd = new boolean[wide * length];
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int u = 0; u < wide; u++) for (int v = 0; v < length; v++) {
            BlockPos c = at(u, v, 0);
            int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, c.getX(), c.getZ()) - 1;
            BlockState b = level.getBlockState(p.set(c.getX(), h, c.getZ()));
            while (h > level.getMinBuildHeight() && (b.canBeReplaced() || b.is(Blocks.BARRIER) || b.is(BlockTags.LOGS) || b.is(BlockTags.LEAVES))) b = level.getBlockState(p.set(c.getX(), --h, c.getZ()));
            ground[u * length + v] = h;
            odd[u * length + v] = !MountainJob.natural(b);
        }
        surface = ground[mid * length + SHAFT + 2];
        above = surface - STEP * levels - 1 <= level.getMinBuildHeight();
        for (int u = 0; u < wide; u++) for (int v = 0; v < length; v++) {
            if (odd[u * length + v] && building == null && (above || Math.abs(u - mid) <= 3 && Math.abs(v - SHAFT) <= 3)) building = at(u, v, ground[u * length + v]);
        }
        bottom = above ? surface + 1 : surface - STEP * levels - 1;
        top = above ? surface + STEP * levels + 1 : surface + 5;
        y = bottom;
    }

    @Nullable
    String refuse() {
        if (building != null) return "Tu coś stoi (" + building.toShortString() + "). " + (above ? "Zaznacz pusty teren." : "Zrób miejsce na wejście albo zaznacz inaczej.");
        if (top >= level.getMaxBuildHeight()) return "Kopalnia nie zmieści się pod niebem. Wybierz mniej poziomów.";
        return null;
    }

    BlockPos at(int u, int v, int y) {
        return alongX ? new BlockPos(x0 + v, y, z0 + u) : new BlockPos(x0 + u, y, z0 + v);
    }

    int wide() {
        return wide;
    }

    int length() {
        return length;
    }

    /** Podloga poziomu, od 0 (najnizszy). */
    int floor(int k) {
        return above ? surface + STEP * k : surface - STEP * (levels - k);
    }

    @Override
    void cancel() {
        if (hold != null) hold.release();
    }

    @Override
    boolean tick() {
        if (hold == null) hold = new ChunkHold(level, at(0, 0, 0).getX(), at(0, 0, 0).getZ(), at(wide - 1, length - 1, 0).getX(), at(wide - 1, length - 1, 0).getZ());
        int budget = TunelConfig.MOUNTAIN_PER_TICK.get(), checks = 30000;
        while (budget > 0 && checks-- > 0) {
            if (cell == wide * length) {
                cell = 0;
                if (++y > top) {
                    lift();
                    hold.release();
                    say("§aKopalnia gotowa! §fPoziomów: " + levels + ". Wejście: " + at(mid, above ? length - 1 : SHAFT + 2, surface + 1).toShortString() + ". Cofniesz ją przez /kopalnia cofnij");
                    return true;
                }
            }
            int u = cell / length, v = cell % length;
            cell++;
            BlockState b = block(u, v);
            if (b != null && put(at(u, v, y), b)) {
                budget--;
                placed++;
            }
        }
        lift();
        status("Kopalnia powstaje... " + Mth.clamp((y - bottom) * 100 / (top - bottom + 1), 0, 99) + "%");
        return false;
    }

    private static BlockState air() {
        return Blocks.AIR.defaultBlockState();
    }

    /** Co ma byc w tym miejscu; null = zostaw. */
    @Nullable
    private BlockState block(int u, int v) {
        int g = ground[u * length + v], du = u - mid, dv = v - SHAFT;
        if (!above && y > surface - 1 && Math.abs(du) <= 3 && Math.abs(dv) <= 3) return entrance(du, dv, g);
        if (above ? y > cap(u, v) : y > g - 1) return null;
        if (Math.abs(du) <= 2 && Math.abs(dv) <= 2) return shaft(du, dv);
        int k = Math.floorDiv(y - floor(0), STEP), h = Math.floorMod(y - floor(0), STEP); // h = 0 to podloga
        if (k < levels && k >= 0) {
            boolean main = Math.abs(du) <= 1 && v > SHAFT + 2 && (v < length - 2 || above && k == 0);
            int off = Math.floorMod(v - SHAFT - 9, 7);
            off = off > 3 ? off - 7 : off;
            boolean side = v > SHAFT + 5 && v < length - 2 && Math.abs(off) <= 1 && u >= 2 && u < wide - 2;
            if (main || side) {
                if (h == 0) return main && du == 0 || side && off == 0 ? Blocks.GRAVEL.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
                if (h <= 3) return main ? corridor(h, du, Math.floorMod(v - SHAFT, 5), true, side) : corridor(h, off, Math.floorMod(Math.abs(du) - 1, 5), false, false);
            }
        }
        return rock(u, v);
    }

    /** Korytarz 3 na 3: stemple co 5 blokow, miedzy nimi latarnie, w glownym tory. */
    private BlockState corridor(int h, int off, int step, boolean main, boolean crossing) {
        boolean x = main == alongX; // korytarz biegnie wzdluz osi X
        if (step == 0 && !crossing) {
            if (h == 3) return Blocks.OAK_LOG.defaultBlockState().setValue(RotatedPillarBlock.AXIS, x ? Direction.Axis.Z : Direction.Axis.X);
            if (off != 0) return Blocks.OAK_FENCE.defaultBlockState();
        }
        if (h == 3 && off == 0 && step == 2) return Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true);
        if (h == 1 && off == 0 && main) return Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, x ? RailShape.EAST_WEST : RailShape.NORTH_SOUTH);
        return air();
    }

    /** Krecone schody z polblokow: jeden obrot to dokladnie jeden poziom. */
    private BlockState shaft(int du, int dv) {
        if (Math.abs(du) <= 1 && Math.abs(dv) <= 1) return du == 0 && dv == 0 ? Blocks.STONE_BRICKS.defaultBlockState() : (Math.floorMod(y, 4) == 2 && (du == 0 || dv == 0) ? Blocks.SHROOMLIGHT : Blocks.STONE_BRICKS).defaultBlockState();
        int i = 0;
        while (RING[i][0] != du || RING[i][1] != dv) i++;
        int k = Math.floorDiv(y - floor(0) - 1, STEP), h = Math.floorMod(y - floor(0) - 1, STEP) + 1; // h = 1..8 nad podloga poziomu
        if (y <= floor(0)) return Blocks.STONE_BRICKS.defaultBlockState();
        int climbs = above ? levels - 1 : levels; // tyle obrotow maja schody
        if (i == 0) return h == STEP && k < climbs ? Blocks.STONE_BRICKS.defaultBlockState() : top(k, h);
        if (k < climbs && h == (i + 1) / 2) return Blocks.STONE_BRICK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, i % 2 == 1 ? SlabType.BOTTOM : SlabType.TOP);
        return k >= climbs ? top(k, h) : air();
    }

    /** Nad ostatnim poziomem skala zamyka szyb, ale zostaje miejsce na glowe. */
    private BlockState top(int k, int h) {
        return above && k >= levels - 1 && h > 4 ? Blocks.STONE.defaultBlockState() : air();
    }

    /** Daszek nad wejsciem. */
    @Nullable
    private BlockState entrance(int du, int dv, int g) {
        int h = y - surface;
        boolean ring = Math.max(Math.abs(du), Math.abs(dv)) == 2, core = Math.abs(du) <= 1 && Math.abs(dv) <= 1, corner = Math.abs(du) == 3 && Math.abs(dv) == 3;
        if (h == 0) return ring && !(du == 0 && dv == 2) ? shaft(du, dv) : (core ? Blocks.STONE_BRICKS : Blocks.COBBLESTONE).defaultBlockState();
        if (h == 5) return Blocks.SPRUCE_SLAB.defaultBlockState();
        if (h == 4) return corner ? Blocks.OAK_LOG.defaultBlockState() : du == 0 && dv == 0 ? Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true) : Math.max(Math.abs(du), Math.abs(dv)) == 3 ? Blocks.OAK_PLANKS.defaultBlockState() : air();
        if (corner) return Blocks.OAK_LOG.defaultBlockState();
        if (h == 1 && (dv == -3 || Math.abs(du) == 3 && dv < 3)) return Blocks.COBBLESTONE_WALL.defaultBlockState();
        return air();
    }

    /** Wysokosc skaly nad ziemia: rowna w srodku, poszarpana przy brzegach. */
    private int cap(int u, int v) {
        int edge = Math.min(Math.min(u, wide - 1 - u), Math.min(v, length - 1 - v));
        int full = surface + STEP * levels + 1;
        if (edge >= 3) return full - (hash(u / 3, 7, v / 3) & 1);
        return full - (3 - edge) * 2 - (hash(u / 2, 3, v / 2) & 1);
    }

    private int hash(int a, int b, int c) {
        long h = s.seed ^ a * 341873128712L ^ b * 132897987541L ^ c * 914744123L;
        h = (h ^ h >>> 30) * 0xBF58476D1CE4E5B9L;
        h = (h ^ h >>> 27) * 0x94D049BB133111EBL;
        return (int) (h ^ h >>> 31) & 0x7FFFFFFF;
    }

    /** Skala z zylami rud: kostka 3 na 3 na 3 ma jeden rodzaj rudy. */
    private BlockState rock(int u, int v) {
        BlockState stone = (!above && y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState();
        if (fill.isEmpty() || s.rich == 0) return stone;
        int vein = hash(Math.floorDiv(u, 3), Math.floorDiv(y, 3), Math.floorDiv(v, 3));
        if (s.rich < 100 && (vein % 1000 >= Math.min(1000, s.rich * 14) || hash(u + 900, y, v) % 1000 >= Math.max(715, s.rich * 10))) return stone;
        return deep(fill.get(hash(Math.floorDiv(u, 3) + 77, Math.floorDiv(y, 3), Math.floorDiv(v, 3)) % fill.size()), stone.is(Blocks.DEEPSLATE));
    }

    private static BlockState deep(Block ore, boolean deep) {
        if (!deep) return ore.defaultBlockState();
        Block[][] pairs = {{Blocks.COAL_ORE, Blocks.DEEPSLATE_COAL_ORE}, {Blocks.IRON_ORE, Blocks.DEEPSLATE_IRON_ORE}, {Blocks.COPPER_ORE, Blocks.DEEPSLATE_COPPER_ORE}, {Blocks.GOLD_ORE, Blocks.DEEPSLATE_GOLD_ORE},
                {Blocks.REDSTONE_ORE, Blocks.DEEPSLATE_REDSTONE_ORE}, {Blocks.LAPIS_ORE, Blocks.DEEPSLATE_LAPIS_ORE}, {Blocks.DIAMOND_ORE, Blocks.DEEPSLATE_DIAMOND_ORE}, {Blocks.EMERALD_ORE, Blocks.DEEPSLATE_EMERALD_ORE}};
        for (Block[] p : pairs) if (p[0] == ore) return p[1].defaultBlockState();
        return ore.defaultBlockState();
    }

    private boolean put(BlockPos p, BlockState to) {
        BlockState old = level.getBlockState(p);
        if (old == to || old.hasBlockEntity() || !old.isAir() && old.getFluidState().isEmpty() && old.getDestroySpeed(level, p) < 0) return false;
        if (!level.setBlock(p, to, QUIET)) return false;
        history.original.putIfAbsent(p, old);
        return true;
    }

    private void lift() {
        BlockPos a = at(0, 0, bottom), b = at(wide - 1, length - 1, top + 2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, AABB.encapsulatingFullBlocks(a, b), e -> !e.isPassenger() && !e.isSpectator())) {
            BlockPos p = e.blockPosition();
            if (!level.getBlockState(p).isSuffocating(level, p) && !level.getBlockState(p.above()).isSuffocating(level, p.above())) continue;
            int up = p.getY() + 1;
            while (up < level.getMaxBuildHeight() && (!level.getBlockState(p.atY(up)).canBeReplaced() || !level.getBlockState(p.atY(up + 1)).canBeReplaced())) up++;
            e.teleportTo(e.getX(), up, e.getZ());
        }
    }
}
