package pl.drogi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Szuka trasy po blokach drogi (A*). Trzyma sie z dala od krawedzi. */
final class RoadPath {
    private static final int LIMIT = 15000;

    private record Node(long pos, double score) {}

    static boolean isRoad(Level level, BlockPos p) {
        if (!level.isLoaded(p) || !level.getBlockState(p).is(Drogi.ROAD)) return false;
        BlockState up = level.getBlockState(p.above());
        return up.getCollisionShape(level, p.above()).isEmpty() || up.getBlock() instanceof GateArmBlock || up.getBlock() instanceof GarageDoorBlock;
    }

    @Nullable
    static BlockPos nearest(Level level, BlockPos at, int range) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-range, -3, -range), at.offset(range, 2, range))) {
            if ((best == null || p.distSqr(at) < best.distSqr(at)) && isRoad(level, p)) best = p.immutable();
        }
        return best;
    }

    /** Zwraca punkty na wysokosci kol albo null, gdy drogi nie ma. */
    @Nullable
    static List<BlockPos> find(Level level, BlockPos from, BlockPos to) {
        return find(level, from, to, 5, true);
    }

    @Nullable
    static List<BlockPos> find(Level level, BlockPos from, BlockPos to, int reach) {
        return find(level, from, to, reach, true);
    }

    /** rules = czy omija zakazy wjazdu. */
    @Nullable
    static List<BlockPos> find(Level level, BlockPos from, BlockPos to, int reach, boolean rules) {
        Map<BlockPos, net.minecraft.core.Direction> bans = rules ? Signs.bans(level, from) : Map.of();
        BlockPos start = nearest(level, from, 6), end = nearest(level, to, reach);
        if (start == null || end == null) return null;
        Map<Long, Double> cost = new HashMap<>();
        Map<Long, Long> prev = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>((a, b) -> Double.compare(a.score, b.score));
        cost.put(start.asLong(), 0.0);
        open.add(new Node(start.asLong(), 0));
        int steps = 0;
        while (!open.isEmpty() && steps++ < LIMIT) {
            Node n = open.poll();
            BlockPos p = BlockPos.of(n.pos);
            if (p.equals(end)) return build(prev, end);
            double base = cost.get(n.pos);
            if (n.score > base + Math.sqrt(p.distSqr(end)) + 1e-6) continue;
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                for (int dy = 1; dy >= -1; dy--) {
                    BlockPos q = p.offset(dx, dy, dz);
                    if (!isRoad(level, q)) continue;
                    if (!bans.isEmpty()) {
                        var no = bans.get(q);
                        if (no != null && dx * no.getStepX() + dz * no.getStepZ() > 0) break;
                    }
                    double c = base + Math.sqrt(dx * dx + dz * dz) + edge(level, q);
                    if (c < cost.getOrDefault(q.asLong(), Double.MAX_VALUE)) {
                        cost.put(q.asLong(), c);
                        prev.put(q.asLong(), n.pos);
                        open.add(new Node(q.asLong(), c + Math.sqrt(q.distSqr(end))));
                    }
                    break;
                }
            }
        }
        return null;
    }

    /** Losowy daleki punkt, do ktorego da sie dojechac. */
    @Nullable
    static BlockPos far(Level level, BlockPos from, net.minecraft.util.RandomSource r) {
        BlockPos start = nearest(level, from, 6);
        if (start == null) return null;
        java.util.Set<BlockPos> seen = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        while (!queue.isEmpty() && seen.size() < 4000) {
            BlockPos p = queue.poll();
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int dy = 1; dy >= -1; dy--) {
                BlockPos q = p.relative(d).above(dy);
                if (!isRoad(level, q)) continue;
                if (seen.add(q)) queue.add(q);
                break;
            }
        }
        List<BlockPos> all = new ArrayList<>(seen);
        BlockPos p = all.get(all.size() / 2 + r.nextInt((all.size() + 1) / 2)); // dalsza polowa
        return p.closerThan(start, 8) ? null : p;
    }

    private static double edge(Level level, BlockPos p) {
        double penalty = 0;
        for (int i = -1; i <= 1; i += 2) {
            if (!flat(level, p.offset(i, 0, 0))) penalty += 1.5;
            if (!flat(level, p.offset(0, 0, i))) penalty += 1.5;
        }
        return penalty;
    }

    private static boolean flat(Level level, BlockPos p) {
        return isRoad(level, p) || isRoad(level, p.above()) || isRoad(level, p.below());
    }

    private static List<BlockPos> build(Map<Long, Long> prev, BlockPos end) {
        List<BlockPos> out = new ArrayList<>();
        Long at = end.asLong();
        while (at != null) {
            out.add(BlockPos.of(at).above());
            at = prev.get(at);
        }
        Collections.reverse(out);
        return out;
    }

    private RoadPath() {}
}
