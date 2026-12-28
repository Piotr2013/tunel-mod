package pl.tunel;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TunelMod.ID)
@PrefixGameTestTemplate(false)
public final class TunelTests {
    private static void grass(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }

    private static MountainJob job(ServerLevel l, BlockPos a, BlockPos b, Mountains.Kind k, Mountains.Tunnel t) {
        Mountains.Selection s = new Mountains.Selection();
        s.a = a;
        s.b = b;
        s.height = 12;
        s.kind = k;
        s.tunnel = t;
        s.seed = 5;
        return new MountainJob(l, new UUID(0, 1), s);
    }

    /** Gora stoi, tunel jest przejezdny na wylot, villager nie zostaje w skale, a cofanie oddaje trawe. */
    @GameTest(template = "pusty", batch = "gora", timeoutTicks = 200)
    public static void goraZTunelemICofanie(GameTestHelper h) {
        grass(h);
        var v = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(12, 2, 6));
        MountainJob job = job(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(23, 1, 23)), Mountains.Kind.TRAWA, Mountains.Tunnel.WZDLUZ_X);
        h.assertTrue(job.refuse() == null, "odmowa: " + job.refuse());
        int n = 0;
        while (!job.tick()) h.assertTrue(++n < 5000, "gora rosnie bez konca");
        int peak = 0;
        for (int y = 2; y < 16; y++) for (int x = 6; x < 18; x++) for (int z = 6; z < 18; z++) if (h.getBlockState(new BlockPos(x, y, z)).isSolid()) peak = Math.max(peak, y);
        h.assertTrue(peak >= 10, "za niska gora: " + peak);
        for (int x = 0; x < 24; x++) for (int z = 10; z <= 14; z++) {
            h.assertTrue(h.getBlockState(new BlockPos(x, 1, z)).isSolid(), "dziura w jezdni");
            for (int y = 2; y <= 6; y++) h.assertTrue(h.getBlockState(new BlockPos(x, y, z)).isAir(), "tunel zatkany w " + x + " " + y + " " + z);
        }
        h.assertTrue(!h.getLevel().getBlockState(v.blockPosition()).isSuffocating(h.getLevel(), v.blockPosition()) && v.getY() > h.absolutePos(new BlockPos(0, 2, 0)).getY() + 1, "villager w skale: " + h.relativePos(v.blockPosition()));
        UndoJob undo = new UndoJob(job.history, new UUID(0, 1));
        while (!undo.tick()) { }
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) {
            h.assertTrue(h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK), "trawa nie wrocila");
            for (int y = 2; y < 16; y++) h.assertTrue(h.getBlockState(new BlockPos(x, y, z)).isAir(), "zostalo " + h.getBlockState(new BlockPos(x, y, z)));
        }
        h.succeed();
    }

    @GameTest(template = "pusty", batch = "dom")
    public static void goraNieZakopujeDomu(GameTestHelper h) {
        grass(h);
        for (int y = 2; y < 6; y++) h.setBlock(new BlockPos(12, y, 12), Blocks.OAK_PLANKS);
        for (Mountains.Kind k : Mountains.Kind.values()) {
            h.assertTrue(job(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(23, 1, 23)), k, Mountains.Tunnel.BRAK).refuse() != null, "zakopalaby dom");
            MountainJob free = job(h.getLevel(), h.absolutePos(new BlockPos(0, 1, 0)), h.absolutePos(new BlockPos(11, 1, 23)), k, Mountains.Tunnel.BRAK);
            h.assertTrue(free.refuse() == null, "odmowa na pustym terenie");
            while (!free.tick()) { }
            int peak = 0;
            for (int y = 2; y < 16; y++) if (h.getBlockState(new BlockPos(6, y, 12)).isSolid()) peak = y;
            h.assertTrue(peak >= 8, k + ": gora ma tylko " + peak);
            UndoJob undo = new UndoJob(free.history, new UUID(0, 1));
            while (!undo.tick()) { }
        }
        h.succeed();
    }

    private static MineJob mine(ServerLevel l, BlockPos a, BlockPos b, int levels, int rich) {
        Mines.Selection s = new Mines.Selection();
        s.a = a;
        s.b = b;
        s.levels = levels;
        s.rich = rich;
        s.seed = 9;
        s.fill.clear();
        s.fill.add(Blocks.DIAMOND_ORE);
        return new MineJob(l, new UUID(0, 2), s);
    }

    /** Czy da sie przejsc pieszo bez skakania: stopien do pol bloku i dwa bloki na glowe. */
    private static boolean walk(ServerLevel l, BlockPos from, BlockPos to) {
        java.util.Set<Long> seen = new java.util.HashSet<>();
        java.util.ArrayDeque<int[]> open = new java.util.ArrayDeque<>();
        open.add(new int[] {from.getX(), from.getY() * 2, from.getZ()}); // wysokosc stop w polowkach bloku
        while (!open.isEmpty() && seen.size() < 60000) {
            int[] n = open.poll();
            if (n[0] == to.getX() && n[2] == to.getZ() && Math.abs(n[1] - to.getY() * 2) <= 1) return true;
            for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) for (int dy = 1; dy >= -2; dy--) {
                int x = n[0] + d.getStepX(), z = n[2] + d.getStepZ(), y = n[1] + dy;
                double feet = y / 2.0;
                var box = new net.minecraft.world.phys.AABB(x + 0.2, feet + 0.01, z + 0.2, x + 0.8, feet + 1.8, z + 0.8);
                if (!l.noCollision(box)) continue; // sciana
                if (l.noCollision(box.move(0, -0.1, 0).setMaxY(feet))) continue; // nie ma na czym stanac
                if (seen.add(BlockPos.asLong(x, y, z))) open.add(new int[] {x, y, z});
                break;
            }
        }
        return false;
    }

    /** Plaski swiat: kopalnia w skale nad ziemia, wejscie z boku, rudy w scianach, cofanie. */
    @GameTest(template = "pusty", batch = "kopalnia", timeoutTicks = 200)
    public static void kopalniaNadZiemia(GameTestHelper h) {
        grass(h);
        MineJob job = mine(h.getLevel(), h.absolutePos(new BlockPos(1, 1, 0)), h.absolutePos(new BlockPos(21, 1, 23)), 1, 15);
        h.assertTrue(job.refuse() == null && job.above, "odmowa: " + job.refuse());
        while (!job.tick()) { }
        int ore = 0, stone = 0;
        for (var p : job.history.original.keySet()) {
            var b = h.getLevel().getBlockState(p);
            if (b.is(Blocks.DIAMOND_ORE)) ore++;
            if (b.is(Blocks.STONE)) stone++;
        }
        int percent = ore * 100 / Math.max(1, ore + stone);
        h.assertTrue(percent >= 8 && percent <= 24, "rud jest " + percent + "%");
        h.assertTrue(walk(h.getLevel(), job.at(job.wide() / 2, job.length() - 1, job.surface + 1), job.at(job.wide() / 2, 7, job.surface + 1)), "nie da sie wejsc");
        UndoJob undo = new UndoJob(job.history, new UUID(0, 2));
        while (!undo.tick()) { }
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) for (int y = 2; y < 16; y++) h.assertTrue(h.getBlockState(new BlockPos(x, y, z)).isAir(), "zostalo " + h.getBlockState(new BlockPos(x, y, z)));
        h.succeed();
    }

    /** Pod ziemia: schodami z polblokow schodzi sie na sam dol i dochodzi do konca korytarza. */
    @GameTest(template = "pusty", batch = "kopalnia2", timeoutTicks = 400)
    public static void kopalniaPodZiemia(GameTestHelper h) {
        var l = h.getLevel();
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int x0 = o.getX() + 200, z0 = o.getZ() + 200, g = 40;
        for (int x = 0; x < 19; x++) for (int z = 0; z < 25; z++) for (int y = g - 30; y <= g; y++) l.setBlock(new BlockPos(x0 + x, y, z0 + z), (y == g ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
        MineJob job = mine(l, new BlockPos(x0, g, z0), new BlockPos(x0 + 18, g, z0 + 24), 3, 100);
        h.assertTrue(job.refuse() == null && !job.above && job.surface == g, "odmowa: " + job.refuse() + " " + job.surface);
        while (!job.tick()) { }
        BlockPos start = job.at(9, 6, g + 1);
        for (int k = 0; k < 3; k++) for (int[] end : new int[][] {{9, 21}, {3, 13}, {15, 13}}) h.assertTrue(walk(l, start, job.at(end[0], end[1], job.floor(k) + 1)), "nie dojdzie na poziom " + k + " do " + end[0] + " " + end[1]);
        h.assertTrue(l.getBlockState(new BlockPos(x0 + 1, g, z0 + 20)).is(Blocks.GRASS_BLOCK), "zniszczona trawa");
        h.succeed();
    }

    public static void showMines(ServerLevel l, int g) {
        MineJob a = mine(l, new BlockPos(500, g, 0), new BlockPos(530, g, 44), 2, 30);
        TunnelManager.JOBS.put(new UUID(8, 1), a);
        for (int x = 0; x < 31; x++) for (int z = 0; z < 31; z++) for (int y = 20; y <= 50; y++) l.setBlock(new BlockPos(600 + x, y, z), (y == 50 ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState(), 2);
        TunnelManager.JOBS.put(new UUID(8, 2), mine(l, new BlockPos(600, 50, 0), new BlockPos(630, 50, 30), 3, 15));
    }

    /** Wszystkie rodzaje dla zdjec. */
    public static void show(ServerLevel l, int g) {
        int i = 0;
        for (Mountains.Kind k : new Mountains.Kind[] {Mountains.Kind.TRAWA, Mountains.Kind.PUSTYNIA, Mountains.Kind.SNIEG, Mountains.Kind.SKALA}) {
            Mountains.Selection s = new Mountains.Selection();
            s.a = new BlockPos(i * 90 - 40, g, 30);
            s.b = new BlockPos(i * 90 + 40, g, 110);
            s.height = 45;
            s.kind = k;
            s.tunnel = i == 0 ? Mountains.Tunnel.WZDLUZ_Z : Mountains.Tunnel.BRAK;
            s.seed = 11 + i;
            UUID id = new UUID(7, i++);
            TunnelManager.JOBS.put(id, new MountainJob(l, id, s));
        }
    }
}
