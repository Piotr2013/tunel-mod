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
