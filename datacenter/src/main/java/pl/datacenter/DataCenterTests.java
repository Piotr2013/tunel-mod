package pl.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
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

    @GameTest(template = EMPTY, batch = "magazynier", timeoutTicks = 2400)
    public static void magazynierDokladaDoPieca(GameTestHelper h) {
        setup(h, true, 60);
        BlockPos oven = O.offset(0, 0, 9);
        h.setBlock(oven, Blocks.FURNACE);
        var f = (net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(oven));
        f.setItem(0, new ItemStack(Items.RAW_IRON, 2));
        Technician m = TestHelp.loader(h.getLevel(), h.absolutePos(O.offset(5, 0, 2)));
        Technician t = TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(6, 0, 2)));
        h.onEachTick(() -> h.assertTrue(t.coal.isEmpty(), "technik nosi wegiel mimo magazyniera"));
        h.succeedWhen(() -> {
            GeneratorBlockEntity g = be(h, 2, 6);
            h.assertTrue(f.getItem(2).getCount() == 2 && g.coal() > 20 && m.loader(), "zelazo " + f.getItem(2) + ", generator " + g.coal() + ", " + m.status);
        });
    }

    @GameTest(template = EMPTY, batch = "ai")
    public static void aiOdpowiadaIRobiZlecenia(GameTestHelper h) {
        setup(h, true, 0);
        var r = h.getLevel().random;
        h.assertTrue(Ai.answer("ile to 2 + 2*(3-1)?", r).equals("To będzie 6."), Ai.answer("ile to 2 + 2*(3-1)?", r));
        h.assertTrue(Ai.answer("ile to 7:2", r).equals("To będzie 3,500."), Ai.answer("ile to 7:2", r));
        h.assertTrue(!Ai.answer("ile to 5/0", r).contains("To będzie"), "dzieli przez zero");
        h.assertTrue(Ai.answer("Cześć!", r).matches("(Cześć|Hej|Siema).*") && Ai.order("Narysuj mi kota") == Order.PICTURE
                && Ai.order("gdzie są diamenty?") == Order.ORES && Ai.order("opowiedz żart") == null, "zle rozumie");
        TerminalBlockEntity t = be(h, 8, 2);
        var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        t.request(p, Order.PICTURE, "kot");
        h.assertTrue(t.order == null, "robi zlecenia bez serwerow");
        for (Order o : Order.values()) {
            t.compute(BlockPos.ZERO, 0);
            int before = t.progress;
            t.request(p, o, "kot");
            h.assertTrue(t.order == o, "nie przyjal zlecenia " + o);
            CompoundTag tag = t.saveWithoutMetadata(h.getLevel().registryAccess());
            h.assertTrue(tag.getString("zlecenie").equals(o.name()), "zapis gubi zlecenie");
            t.compute(BlockPos.ZERO, o.cost);
            t.serverTick();
            h.assertTrue(t.order == null && t.progress == before, "nie skonczyl " + o);
        }
        h.assertTrue(t.countItem(Items.WRITTEN_BOOK) == 1 && t.countItem(Items.FILLED_MAP) == 1, "brak ksiazki albo obrazu");
        for (int i = 0; i < 9; i++) {
            var id = t.getItem(i).get(net.minecraft.core.component.DataComponents.MAP_ID);
            if (id == null) continue;
            var map = h.getLevel().getMapData(id);
            h.assertTrue(map != null && map.locked && map.colors[64 * 128 + 64] != 0, "pusty obraz");
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "madrzejsze_ai")
    public static void aiZnaPrzepisyIPamieta(GameTestHelper h) {
        setup(h, true, 0);
        TerminalBlockEntity t = be(h, 8, 2);
        var p = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        String[][] ask = {{"jak zrobić piec?", "8x bruk"}, {"jak zrobić skrzynię", "8x deski"}, {"przepis na diamentowy kilof", "3x diament, 2x patyk"}, {"jak zrobić terminal ai", "terminal ai"},
                {"z czego jest kamizelka magazyniera", "5x pomarańczowa wełna"}, {"jak zrobić tłok", "sztabka żelaza"}, {"jak zrobić papier", "3x trzcina"}};
        for (String[] a : ask) {
            String got = t.live(p, Ai.plain(a[0]));
            h.assertTrue(got != null && got.contains(a[1]) && Ai.order(a[0]) == null, a[0] + " -> " + got);
        }
        h.assertTrue(t.live(p, "raport").contains("z 3"), t.live(p, "raport"));
        h.assertTrue(t.live(p, "ktora godzina").contains(":") && t.live(p, "opowiedz zart") == null, "zle dane");
        Ai.Memory me = new Ai.Memory();
        var r = h.getLevel().random;
        h.assertTrue(Ai.answer("Mam na imię Piotrek", me, r).contains("Piotrek") && Ai.answer("jak mam na imię?", me, r).contains("Piotrek"), "nie pamieta imienia");
        String one = Ai.answer("opowiedz żart", me, r);
        h.assertTrue(!one.equals(Ai.answer("opowiedz żart", me, r)), "powtarza zart");
        Ai.answer("zagadka", me, r);
        h.assertTrue(Ai.answer("krzesło", me, r).startsWith("Nie") && Ai.answer("poddaję się", me, r).startsWith("To "), "zagadka");
        Ai.answer("kamień papier nożyce", me, r);
        h.assertTrue(Ai.answer("papier", me, r).startsWith("Ja: "), "gra");
        for (String q : new String[] {"cześć", "jak się masz", "gdzie są zombie", "co zbudować", "ile to 3*4", "bla bla xyz"}) h.assertTrue(!Ai.answer(q, me, r).contains("%s"), "surowy tekst: " + q);
        h.succeed();
    }

    /** Szafa z trzech serwerow jeden na drugim: technik stoi na podlodze przed nia. */
    @GameTest(template = EMPTY, batch = "przed_serwerem", timeoutTicks = 1500)
    public static void technikStoiPrzedSerwerem(GameTestHelper h) {
        setup(h, true, 0);
        for (int y = 1; y <= 2; y++) h.setBlock(O.offset(8, y, 6), DataCenter.RACK.get());
        RackBlockEntity top = (RackBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(O.offset(8, 2, 6)));
        top.fail();
        Technician t = TestHelp.technician(h.getLevel(), h.absolutePos(O.offset(12, 0, 2)));
        boolean[] seen = {false};
        h.onEachTick(() -> {
            if (!t.status.startsWith("Naprawia") || !t.swinging) return;
            seen[0] = true;
            h.assertTrue(t.blockPosition().equals(h.absolutePos(O.offset(8, 0, 5))), "stoi w zlym miejscu: " + t.blockPosition().subtract(h.absolutePos(O)));
        });
        h.succeedWhen(() -> h.assertTrue(seen[0] && !top.broken, "nie naprawil, " + t.status + " " + t.blockPosition().subtract(h.absolutePos(O))));
    }

    /** Kazdy wiekszy generator: stawianie, prad przez kabel przy dowolnej czesci, dosypanie wegla do czesci i rozbiorka. */
    @GameTest(template = EMPTY, batch = "generatory", timeoutTicks = 400)
    public static void duzeGeneratoryDajaPrad(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        var level = h.getLevel();
        var list = java.util.List.of(DataCenter.BIG_GENERATOR.get(), DataCenter.TURBINE.get(), DataCenter.PLANT.get());
        int[] xs = {2, 9, 18};
        java.util.List<GeneratorBlockEntity> all = new java.util.ArrayList<>();
        java.util.List<RackBlockEntity> racks = new java.util.ArrayList<>();
        for (int i = 0; i < 3; i++) {
            MachineBlock b = list.get(i);
            BlockPos at = h.absolutePos(new BlockPos(xs[i], 2, 10));
            BlockState s = b.defaultBlockState().setValue(MachineBlock.FACING, net.minecraft.core.Direction.NORTH);
            BlockPos behind = at.relative(net.minecraft.core.Direction.SOUTH, b.tier.size);
            level.setBlock(behind, DataCenter.CABLE.get().defaultBlockState(), 3);
            level.setBlock(behind.south(), DataCenter.RACK.get().defaultBlockState(), 3);
            level.setBlock(at, s, 3);
            MachineBlock.assemble(level, at, s);
            int n = b.tier.size * b.tier.size * b.tier.size;
            h.assertTrue(b.tier.cells(at, net.minecraft.core.Direction.NORTH).stream().filter(p -> level.getBlockState(p).is(DataCenter.PART.get())).count() == n - 1, "brak czesci " + b.tier);
            h.assertTrue(level.getBlockState(behind).getValue(ConduitBlock.SIDES.get(net.minecraft.core.Direction.NORTH)), "kabel nie laczy sie z czescia " + b.tier);
            var items = level.getCapability(net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, at.above(), net.minecraft.core.Direction.UP);
            h.assertTrue(items != null && items.insertItem(0, new ItemStack(Items.COAL, 5), false).isEmpty(), "czesc nie przyjmuje wegla " + b.tier);
            all.add((GeneratorBlockEntity) level.getBlockEntity(at));
            racks.add((RackBlockEntity) level.getBlockEntity(behind.south()));
        }
        h.runAfterDelay(60, () -> {
            for (int i = 0; i < 3; i++) {
                GeneratorBlockEntity g = all.get(i);
                h.assertTrue(racks.get(i).energy.getEnergyStored() > 0, "prad nie doszedl " + g.tier);
                h.assertTrue(level.getBlockState(g.cells().getLast()).getValue(PartBlock.LIT), "nie swieci " + g.tier);
                level.destroyBlock(g.cells().getLast(), true);
                for (BlockPos p : g.cells()) h.assertTrue(level.getBlockState(p).isAir(), "zostala czesc " + g.tier + " " + level.getBlockState(p));
                h.assertItemEntityCountIs(list.get(i).asItem(), new BlockPos(xs[i], 2, 12), 9, 1);
            }
            h.succeed();
        });
    }
}
