package pl.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(DataCenter.ID)
@PrefixGameTestTemplate(false)
public final class DataCenterTests {
    private static final String EMPTY = "pusty";
    private static final BlockPos O = new BlockPos(3, 2, 5);

    private static void setup(GameTestHelper h, boolean water, int coal) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        TestHelp.build(h.getLevel(), h.absolutePos(O), water, coal);
    }

    @SuppressWarnings("unchecked")
    private static <T> T be(GameTestHelper h, int x, int z) {
        return (T) h.getLevel().getBlockEntity(h.absolutePos(O.offset(x, 0, z)));
    }

    /** Caly lancuch: technik niesie wegiel, prad plynie kablem, woda rura, AI zarabia. */
    @GameTest(template = EMPTY, batch = "calosc", timeoutTicks = 3000)
    public static void caleDataCenterZarabia(GameTestHelper h) {
        setup(h, true, 40);
        TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(5, 0, 2)));
        h.succeedWhen(() -> {
            TerminalBlockEntity t = be(h, 8, 2);
            GeneratorBlockEntity g = be(h, 2, 6);
            RackBlockEntity far = be(h, 9, 6);
            RackBlockEntity near = be(h, 7, 6);
            h.assertTrue(t.done >= 1, "postep " + t.progress + ", wegiel " + g.coal() + ", palenie " + g.burn + ", prad " + far.energy.getEnergyStored());
            h.assertTrue(t.countItem(Items.EMERALD) >= 1, "brak szmaragdu");
            h.assertTrue(far.temp < 50 && near.temp < 50, "za goraco: " + near.temp + " " + far.temp);
        });
    }

    @GameTest(template = EMPTY, batch = "przegrzanie", timeoutTicks = 2400)
    public static void bezWodyPrzegrzewaSieATechnikNaprawia(GameTestHelper h) {
        setup(h, false, 0);
        GeneratorBlockEntity g = be(h, 2, 6);
        g.setItem(0, new ItemStack(Items.COAL_BLOCK, 3));
        RackBlockEntity r = be(h, 8, 6);
        boolean[] hot = {false};
        h.onEachTick(() -> {
            if (!hot[0] && r.broken) {
                hot[0] = true;
                h.assertTrue(r.temp >= 90, "zepsul sie zimny: " + r.temp);
                TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(12, 0, 2)));
            }
        });
        h.succeedWhen(() -> h.assertTrue(hot[0] && !r.broken, "przegrzany " + hot[0] + ", awaria " + r.broken + ", " + r.temp));
    }

    @GameTest(template = EMPTY, batch = "rozne")
    public static void kableIZapis(GameTestHelper h) {
        setup(h, true, 0);
        h.assertTrue(Network.find(h.getLevel(), h.absolutePos(O.offset(2, 0, 6)), false).size() == 3, "kabel nie siega wszystkich serwerow");
        h.assertTrue(h.getBlockState(O.offset(3, 0, 6)).getValue(ConduitBlock.SIDES.get(net.minecraft.core.Direction.WEST)), "kabel nie laczy sie z generatorem");
        h.assertTrue(!h.getBlockState(O.offset(3, 0, 6)).getValue(ConduitBlock.SIDES.get(net.minecraft.core.Direction.UP)), "kabel laczy sie z powietrzem");
        RackBlockEntity r = be(h, 7, 6);
        r.temp = 77;
        r.broken = true;
        CompoundTag t = r.saveWithoutMetadata(h.getLevel().registryAccess());
        RackBlockEntity copy = new RackBlockEntity(BlockPos.ZERO, DataCenter.RACK.get().defaultBlockState());
        copy.loadWithComponents(t, h.getLevel().registryAccess());
        h.assertTrue(copy.temp == 77 && copy.broken, "zapis gubi dane");
        Technician a = TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(5, 0, 2)));
        a.coal = new ItemStack(Items.COAL, 9);
        Technician b = DataCenter.TECHNICIAN.get().create(h.getLevel());
        b.load(a.saveWithoutId(new CompoundTag()));
        h.assertTrue(b.coal.getCount() == 9 && b.work.equals(a.work), "technik gubi dane");
        a.discard();
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "pensje", timeoutTicks = 1000)
    public static void technikBierzePensje(GameTestHelper h) {
        setup(h, true, 0);
        TerminalBlockEntity t = be(h, 8, 2);
        Technician a = TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(5, 0, 2)));
        a.wage = Wages.DAY - 1;
        h.runAfterDelay(250, () -> {
            h.assertTrue(a.strike(), "pracuje bez wyplaty");
            t.setItem(0, new ItemStack(Items.EMERALD, 9));
        });
        h.runAfterDelay(600, () -> {
            h.assertTrue(!a.strike() && Wages.count(t) == 4, "w terminalu " + Wages.count(t));
            h.succeed();
        });
    }
}
