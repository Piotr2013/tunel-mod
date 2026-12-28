package pl.drogi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Sam wytycza i kladzie droge szerokosci 5: omija budynki, trzyma sie terenu i korzysta z istniejacych drog. */
final class RoadBuilder {
    static final int NEAR = 64, FAR = 160;
    private static final int LIMIT = 24000;

    private record Node(BlockPos pos, double score) {}

    private record Undo(Level level, Map<BlockPos, BlockState> before) {}

    private static final Map<UUID, Undo> LAST = new HashMap<>();
    private final Level level;
    private final Set<BlockPos> own;
    private final Map<Long, Integer> memo = new HashMap<>();

    private RoadBuilder(Level level, Set<BlockPos> own) {
        this.level = level;
        this.own = own;
    }

    private static boolean soft(BlockState b) {
        return b.canBeReplaced() && b.getFluidState().isEmpty() || b.is(BlockTags.LEAVES) || b.is(BlockTags.LOGS) || b.is(BlockTags.FLOWERS) || b.is(BlockTags.SAPLINGS);
    }

    static boolean natural(BlockState b) {
        return b.is(BlockTags.DIRT) || b.is(BlockTags.SAND) || b.is(BlockTags.BASE_STONE_OVERWORLD) || b.is(BlockTags.TERRACOTTA) || b.is(BlockTags.SNOW) || b.is(BlockTags.ICE)
                || b.is(BlockTags.COAL_ORES) || b.is(BlockTags.IRON_ORES) || b.is(Blocks.GRAVEL) || b.is(Blocks.CLAY) || b.is(Blocks.SANDSTONE) || b.is(Blocks.RED_SANDSTONE) || b.is(Blocks.CALCITE) || b.is(Blocks.DIRT_PATH)
                || b.is(Blocks.WATER);
    }

    /** Wysokosc gruntu, po ktorym da sie pojechac, najwyzej blok od podanej; MIN_VALUE = nie da sie. */
    private int surface(int x, int z, int hint) {
        long key = BlockPos.asLong(x, hint, z);
        Integer known = memo.get(key);
        if (known != null) return known;
        int out = Integer.MIN_VALUE;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        if (level.isLoaded(p.set(x, hint, z))) for (int y = hint + 1; y >= hint - 1; y--) {
            BlockState b = level.getBlockState(p.set(x, y, z));
            if (soft(b)) continue;
            boolean free = soft(level.getBlockState(p.set(x, y + 1, z))) && soft(level.getBlockState(p.set(x, y + 2, z)));
            if (free && (natural(b) || b.is(Drogi.ROAD)) && !own.contains(new BlockPos(x, y, z))) out = y;
            break;
        }
        memo.put(key, out);
        return out;
    }

    /** Trasa do najblizszej drogi (to == null) albo do wskazanego punktu. */
    @Nullable
    private List<BlockPos> route(BlockPos from, @Nullable BlockPos to, int range) {
        int y0 = surface(from.getX(), from.getZ(), from.getY());
        if (y0 == Integer.MIN_VALUE) return null;
        BlockPos start = from.atY(y0);
        Map<BlockPos, Double> cost = new HashMap<>();
        Map<BlockPos, BlockPos> prev = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.score, b.score));
        cost.put(start, 0.0);
        open.add(new Node(start, 0));
        int steps = 0;
        while (!open.isEmpty() && steps++ < LIMIT) {
            Node n = open.poll();
            BlockPos p = n.pos;
            double base = cost.get(p);
            if (n.score > base + guess(p, to) + 1e-6) continue;
            boolean road = level.getBlockState(p).is(Drogi.ROAD);
            if (to == null ? road : p.distManhattan(to) <= 1) {
                List<BlockPos> out = new ArrayList<>();
                for (BlockPos q = p; q != null; q = prev.get(q)) out.add(q);
                Collections.reverse(out);
                return out;
            }
            BlockPos before = prev.get(p);
            for (Direction d : Direction.Plane.HORIZONTAL) {
                int x = p.getX() + d.getStepX(), z = p.getZ() + d.getStepZ();
                if (Math.abs(x - from.getX()) > range || Math.abs(z - from.getZ()) > range) continue;
                int y = surface(x, z, p.getY());
                if (y == Integer.MIN_VALUE) continue;
                BlockPos q = new BlockPos(x, y, z);
                BlockState b = level.getBlockState(q);
                double c = base + (b.is(Drogi.ROAD) ? 0.4 : b.is(Blocks.WATER) ? 5 : 1) + (y != p.getY() ? 2 : 0);
                if (before != null && (p.getX() - before.getX() != d.getStepX() || p.getZ() - before.getZ() != d.getStepZ())) c += 4; // jak najmniej zakretow
                if (!b.is(Drogi.ROAD)) for (int dx = -2; dx <= 2; dx += 2) for (int dz = -2; dz <= 2; dz += 2) if (surface(x + dx, z + dz, y) == Integer.MIN_VALUE) c += 3; // miejsce na cala szerokosc
                if (c >= cost.getOrDefault(q, Double.MAX_VALUE)) continue;
                cost.put(q, c);
                prev.put(q, p);
                open.add(new Node(q, c + guess(q, to)));
            }
        }
        return null;
    }

    private static double guess(BlockPos p, @Nullable BlockPos to) {
        return to == null ? 0 : 0.4 * (Math.abs(p.getX() - to.getX()) + Math.abs(p.getZ() - to.getZ()));
    }

    private int pave(List<BlockPos> path, @Nullable Player by) {
        Map<BlockPos, BlockState> before = new LinkedHashMap<>();
        Map<Long, double[]> cells = new LinkedHashMap<>();
        for (BlockPos p : path) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            double d = dx * dx + dz * dz;
            cells.merge(BlockPos.asLong(p.getX() + dx, 0, p.getZ() + dz), new double[] {d, p.getY()}, (a, b) -> b[0] < a[0] ? b : a);
        }
        int n = 0;
        for (var e : cells.entrySet()) {
            BlockPos c = BlockPos.of(e.getKey()).atY((int) e.getValue()[1]);
            BlockState b = level.getBlockState(c);
            if (own.contains(c) || b.hasBlockEntity() || !natural(b) && !soft(b) || !clear(c)) continue;
            set(before, c, Drogi.ASPHALT.get().defaultBlockState());
            n++;
            for (int y = 1; y <= 4; y++) {
                BlockState up = level.getBlockState(c.above(y));
                if (!up.isAir()) set(before, c.above(y), Blocks.AIR.defaultBlockState());
            }
            for (int y = 5; y < 24 && level.getBlockState(c.above(y)).is(BlockTags.LOGS); y++) set(before, c.above(y), Blocks.AIR.defaultBlockState()); // reszta scietego drzewa
            for (int y = 1; y <= 3 && level.getBlockState(c.below(y)).canBeReplaced(); y++) set(before, c.below(y), Blocks.COBBLESTONE.defaultBlockState());
        }
        ramps(path, before);
        for (int i = 1; i + 1 < path.size(); i++) {
            BlockPos a = path.get(i - 1), p = path.get(i), b = path.get(i + 1);
            boolean x = a.getZ() == b.getZ(), z = a.getX() == b.getX();
            if (i % 4 < 2 && x != z && level.getBlockState(p).is(Drogi.ASPHALT.get()) && before.containsKey(p)) set(before, p, Drogi.LINE.get().defaultBlockState().setValue(LineBlock.AXIS, x ? Direction.Axis.X : Direction.Axis.Z));
        }
        if (by != null && !before.isEmpty()) LAST.put(by.getUUID(), new Undo(level, before));
        return n;
    }

    /** Przed kazdym progiem terenu kladzie rampe, jesli po nizszej stronie jest prosty odcinek. */
    private void ramps(List<BlockPos> path, Map<BlockPos, BlockState> before) {
        for (int i = 1; i < path.size(); i++) {
            int rise = path.get(i).getY() - path.get(i - 1).getY();
            if (rise == 0) continue;
            int step = rise > 0 ? -1 : 1, low = rise > 0 ? i - 1 : i; // w ktora strone schodzi rampa
            BlockPos base = path.get(low);
            int nx = low + step;
            if (nx < 0 || nx >= path.size()) continue;
            Direction up = Direction.fromDelta(base.getX() - path.get(nx).getX(), 0, base.getZ() - path.get(nx).getZ());
            if (up == null || up.getAxis().isVertical()) continue;
            boolean ok = true;
            for (int k = 0; k < 4 && ok; k++) {
                int j = low + step * k;
                ok = j >= 0 && j < path.size() && path.get(j).equals(base.relative(up, -k)) && before.containsKey(path.get(j));
            }
            if (!ok) continue;
            Direction side = up.getClockWise();
            for (int k = 0; k < 4; k++) for (int w = -2; w <= 2; w++) {
                BlockPos p = base.relative(up, -k).relative(side, w);
                if (level.getBlockState(p).is(Drogi.ROAD) && level.getBlockState(p.above()).isAir()) set(before, p.above(), Drogi.RAMP.get().defaultBlockState().setValue(RampBlock.FACING, up).setValue(RampBlock.PART, 3 - k));
            }
        }
    }

    /** Nad jezdnia moze byc tylko to, co wolno usunac: ziemia, rosliny i powietrze. */
    private boolean clear(BlockPos c) {
        for (int y = 1; y <= 4; y++) {
            BlockState b = level.getBlockState(c.above(y));
            if (own.contains(c.above(y)) || b.hasBlockEntity() || !soft(b) && !natural(b)) return false;
        }
        return true;
    }

    private void set(Map<BlockPos, BlockState> before, BlockPos p, BlockState to) {
        before.putIfAbsent(p, level.getBlockState(p));
        level.setBlock(p, to, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
    }

    private static BlockPos ground(Level level, BlockPos p) {
        if (!soft(level.getBlockState(p))) return p;
        for (int y = 1; y <= 6; y++) if (!soft(level.getBlockState(p.below(y)))) return p.below(y);
        return p.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - 1);
    }

    /** Laczy nowy budynek z najblizsza droga. -1 = nie ma drogi, -2 = nie da sie dojsc. */
    static int connect(Level level, BlockPos from, Set<BlockPos> own, @Nullable Player by) {
        RoadBuilder r = new RoadBuilder(level, own);
        List<BlockPos> path = r.route(ground(level, from), null, NEAR);
        return path == null ? -1 : r.pave(path, by);
    }

    static int between(Level level, BlockPos a, BlockPos b, @Nullable Player by) {
        RoadBuilder r = new RoadBuilder(level, Set.of());
        List<BlockPos> path = r.route(ground(level, a), ground(level, b), FAR);
        return path == null ? -1 : r.pave(path, by);
    }

    static boolean undo(Player p) {
        Undo u = LAST.remove(p.getUUID());
        if (u == null || u.level != p.level()) return false;
        List<BlockPos> all = new ArrayList<>(u.before.keySet());
        Collections.reverse(all);
        for (BlockPos q : all) if (!u.level.getBlockState(q).hasBlockEntity()) u.level.setBlock(q, u.before.get(q), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        u.level.playSound(null, p.blockPosition(), SoundEvents.GRAVEL_BREAK, SoundSource.BLOCKS, 1, 0.8F);
        return true;
    }
}
