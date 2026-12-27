package pl.wioska;

import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Testy uruchamiane na prawdziwym serwerze podczas budowania. W zwyklej grze nic nie robia. */
@GameTestHolder(Wioska.ID)
@PrefixGameTestTemplate(false)
public final class WioskaTests {
    private static final String EMPTY = "pusty";

    private static void floor(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
    }

    private static Worker worker(GameTestHelper h, BlockPos at, Item tool) {
        Villager v = h.spawn(EntityType.VILLAGER, at);
        Worker w = Worker.hire(v, new ItemStack(tool));
        h.assertTrue(w != null && v.isRemoved(), "villager nie zostal pracownikiem");
        return w;
    }

    private static int count(GameTestHelper h, BlockPos chest, Item item) {
        return ((Container) h.getLevel().getBlockEntity(h.absolutePos(chest))).countItem(item);
    }

    private static void tree(GameTestHelper h, int x, int z) {
        BlockState leaf = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1).setValue(LeavesBlock.PERSISTENT, false);
        for (int y = 5; y <= 7; y++) for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) h.setBlock(new BlockPos(x + dx, y, z + dz), leaf);
        h.setBlock(new BlockPos(x, 1, z), Blocks.DIRT);
        for (int y = 2; y <= 6; y++) h.setBlock(new BlockPos(x, y, z), Blocks.OAK_LOG);
    }

    @GameTest(template = EMPTY, batch = "drwal", timeoutTicks = 1600)
    public static void drwalScinaSadziIOdnosi(GameTestHelper h) {
        floor(h);
        h.setDayTime(1000);
        tree(h, 5, 5);
        BlockPos chest = new BlockPos(18, 2, 18);
        h.setBlock(chest, Wioska.HIDDEN_CHEST.get());
        h.setBlock(new BlockPos(20, 2, 5), Blocks.OAK_LOG); // sciana domu z bali, bez lisci
        h.setBlock(new BlockPos(20, 3, 5), Blocks.OAK_LOG);
        h.setBlock(new BlockPos(20, 4, 5), Blocks.OAK_LOG);
        Worker w = worker(h, new BlockPos(12, 2, 12), Items.IRON_AXE);
        w.setChest(h.absolutePos(chest));
        h.succeedWhen(() -> {
            h.assertTrue(count(h, chest, Items.OAK_LOG) == 5, "w skrzynce jest drewna: " + count(h, chest, Items.OAK_LOG) + ", " + w.status);
            h.assertBlockPresent(Blocks.OAK_SAPLING, new BlockPos(5, 2, 5));
            h.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(20, 2, 5));
        });
    }

    @GameTest(template = EMPTY, batch = "rolnik", timeoutTicks = 2400)
    public static void rolnikZbieraISadzi(GameTestHelper h) {
        floor(h);
        h.setDayTime(1000);
        for (int x = 8; x <= 11; x++) for (int z = 8; z <= 10; z++) {
            h.setBlock(new BlockPos(x, 1, z), Blocks.FARMLAND.defaultBlockState().setValue(net.minecraft.world.level.block.FarmBlock.MOISTURE, 7));
            h.setBlock(new BlockPos(x, 2, z), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        }
        BlockPos chest = new BlockPos(18, 2, 18);
        h.setBlock(chest, Blocks.CHEST);
        Worker w = worker(h, new BlockPos(12, 2, 12), Items.IRON_HOE);
        w.setChest(h.absolutePos(chest));
        h.succeedWhen(() -> {
            h.assertTrue(count(h, chest, Items.WHEAT) == 12, "pszenicy: " + count(h, chest, Items.WHEAT) + ", " + w.status);
            for (int x = 8; x <= 11; x++) for (int z = 8; z <= 10; z++) h.assertBlockPresent(Blocks.WHEAT, new BlockPos(x, 2, z));
        });
    }

    @GameTest(template = EMPTY, batch = "domy")
    public static void domyWCztereStrony(GameTestHelper h) {
        for (HouseBuilder.Size size : HouseBuilder.Size.values()) {
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos ground = h.absolutePos(new BlockPos(12, 1, 12)).above(40);
                Map<BlockPos, BlockState> plan = HouseBuilder.plan(size, ground, dir);
                h.assertTrue(HouseBuilder.canBuild(h.getLevel(), ground, plan), "nie da sie zbudowac " + size + " " + dir);
                HouseBuilder.build(h.getLevel(), plan);
                int beds = 0;
                for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
                    BlockState now = h.getLevel().getBlockState(e.getKey());
                    h.assertTrue(now.is(e.getValue().getBlock()), "zly blok w domu " + size + ": " + now + " zamiast " + e.getValue());
                    if (now.getBlock() instanceof BedBlock && House.bedHead(e.getKey(), now).equals(e.getKey())) {
                        beds++;
                        House house = House.scan(h.getLevel(), e.getKey());
                        h.assertTrue(house.ready() && house.chest() != null, "dom niekompletny " + size + " " + dir);
                        if (size.garage) h.assertTrue(house.garage() != null && house.garageFits(h.getLevel()), "garaz za ciasny " + dir);
                    }
                }
                h.assertTrue(beds == size.ordinal() + 1, "lozek: " + beds);
                h.assertTrue(!HouseBuilder.canBuild(h.getLevel(), ground, plan), "dom moglby zniszczyc inny dom");
                plan.keySet().forEach(p -> h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
            }
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "noc", timeoutTicks = 1600)
    public static void nocaSpiWDomuRanoWstaje(GameTestHelper h) {
        floor(h);
        h.setDayTime(14000);
        BlockPos ground = h.absolutePos(new BlockPos(12, 1, 10));
        Map<BlockPos, BlockState> plan = HouseBuilder.plan(HouseBuilder.Size.SMALL, ground, Direction.SOUTH);
        HouseBuilder.build(h.getLevel(), plan);
        BlockPos bed = plan.entrySet().stream().filter(e -> e.getValue().getBlock() instanceof BedBlock)
                .map(e -> House.bedHead(e.getKey(), e.getValue())).findFirst().orElseThrow();
        Worker w = worker(h, new BlockPos(3, 2, 20), Items.IRON_AXE);
        w.moveIn(House.scan(h.getLevel(), bed));
        boolean[] slept = {false};
        h.onEachTick(() -> {
            if (!slept[0] && w.isSleeping()) {
                h.assertTrue(h.getTick() < 780, "przeniosl sie zamiast dojsc: " + h.getTick());
                h.assertTrue(w.getSleepingPos().orElseThrow().equals(bed), "spi w zlym lozku");
                slept[0] = true;
                h.setDayTime(1000);
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(slept[0], "nie zasnal: " + w.status + " " + w.blockPosition());
            h.assertTrue(!w.isSleeping(), "nie wstal");
        });
    }

    @GameTest(template = EMPTY, batch = "skrzynka", timeoutTicks = 200)
    public static void hopperyWkladajaIWyjmuja(GameTestHelper h) {
        BlockPos top = new BlockPos(5, 4, 5), chest = top.below(), out = chest.below();
        h.setBlock(out, Blocks.HOPPER);
        h.setBlock(chest, Wioska.HIDDEN_CHEST.get());
        h.setBlock(top, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HiddenChestBlockEntity be = (HiddenChestBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(chest));
        ((Container) h.getLevel().getBlockEntity(h.absolutePos(top))).setItem(0, new ItemStack(Items.IRON_INGOT, 3));
        be.setLook(Blocks.STONE.defaultBlockState());
        h.assertTrue(h.getLevel().getBlockEntity(h.absolutePos(chest)) == be, "przebranie skasowalo skrzynke");
        h.assertTrue(h.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, h.absolutePos(chest), Direction.UP) != null, "maszyny nie widza skrzynki");
        CompoundTag saved = be.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(saved.contains("wyglad"), "wyglad sie nie zapisuje");
        h.succeedWhen(() -> h.assertTrue(count(h, out, Items.IRON_INGOT) == 3, "nie przeszlo przez skrzynke"));
    }

    @GameTest(template = EMPTY, batch = "zapis")
    public static void zapisIGlod(GameTestHelper h) {
        floor(h);
        Worker w = worker(h, new BlockPos(5, 2, 5), Items.IRON_HOE);
        w.setWork(new BlockPos(1, 2, 3));
        w.setChest(new BlockPos(4, 5, 6));
        w.bag.addItem(new ItemStack(Items.WHEAT, 7));
        w.lastMeal = 0;
        CompoundTag tag = w.saveWithoutId(new CompoundTag());
        Worker copy = Wioska.WORKER.get().create(h.getLevel());
        copy.load(tag);
        h.assertTrue(copy.job() == Worker.Job.FARMER && w.work.equals(copy.work) && w.chest.equals(copy.chest)
                && copy.bag.countItem(Items.WHEAT) == 7 && copy.getMainHandItem().is(Items.IRON_HOE), "zapis gubi dane");
        w.eat();
        h.assertTrue(!w.isHungry(), "glodny po jedzeniu");
        h.succeed();
    }

    /** Kopie tylko na swoim terenie, tylko dozwolone bloki i nie rusza niczego obok wody. */
    @GameTest(template = EMPTY, batch = "gornik", timeoutTicks = 3000)
    public static void gornikKopieTylkoTamGdzieMoze(GameTestHelper h) {
        floor(h);
        h.setDayTime(1000);
        for (int x = 4; x <= 9; x++) for (int y = 2; y <= 4; y++) for (int z = 4; z <= 9; z++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        h.setBlock(new BlockPos(6, 3, 6), Blocks.IRON_ORE);
        h.setBlock(new BlockPos(7, 2, 6), Blocks.DEEPSLATE_IRON_ORE);
        h.setBlock(new BlockPos(9, 3, 9), Blocks.IRON_ORE); // poza terenem
        BlockPos chest = new BlockPos(16, 2, 16);
        h.setBlock(chest, Blocks.CHEST);
        Worker w = worker(h, new BlockPos(12, 2, 12), Items.IRON_PICKAXE);
        w.setChest(h.absolutePos(chest));
        w.cornerA = h.absolutePos(new BlockPos(5, 4, 5));
        w.cornerB = h.absolutePos(new BlockPos(8, 2, 8));
        w.allowed.add(Worker.key(Blocks.IRON_ORE));
        boolean[] ores = {false};
        h.succeedWhen(() -> {
            if (!ores[0]) {
                h.assertTrue(count(h, chest, Items.RAW_IRON) == 2, "rudy: " + count(h, chest, Items.RAW_IRON) + ", " + w.status);
                h.assertBlockPresent(Blocks.STONE, new BlockPos(5, 4, 5));
                ores[0] = true;
                w.allowed.clear();
            }
            h.assertTrue(count(h, chest, Items.COBBLESTONE) == 4 * 4 * 3 - 2, "bruku: " + count(h, chest, Items.COBBLESTONE) + ", " + w.status);
            h.assertBlockPresent(Blocks.STONE, new BlockPos(4, 4, 4));
            h.assertBlockPresent(Blocks.IRON_ORE, new BlockPos(9, 3, 9));
            h.assertBlockPresent(Blocks.GRASS_BLOCK, new BlockPos(6, 1, 6));
        });
    }

    @GameTest(template = EMPTY, batch = "ulepszenia", timeoutTicks = 4000)
    public static void mieszkaniecUlepszaDom(GameTestHelper h) {
        floor(h);
        for (HouseBuilder.Size size : HouseBuilder.Size.values()) for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos g = h.absolutePos(new BlockPos(12, 1, 12)).above(40);
            Map<BlockPos, BlockState> plan = HouseBuilder.plan(size, g, dir);
            HouseBuilder.build(h.getLevel(), plan);
            for (int l = 0; l <= 3; l++) {
                HouseUpgrade u = HouseUpgrade.find(h.getLevel(), g.above().relative(dir, -1));
                h.assertTrue(u != null && u.level() == l && u.plan().equals(plan), "zly poziom " + size + " " + dir + " " + l + ": " + (u == null ? null : u.level()));
                if (l < 3) u.apply(h.getLevel());
            }
            plan.keySet().forEach(p -> h.getLevel().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE));
        }
        h.setDayTime(1000);
        Map<BlockPos, BlockState> plan = HouseBuilder.plan(HouseBuilder.Size.SMALL, h.absolutePos(new BlockPos(12, 1, 10)), Direction.SOUTH);
        HouseBuilder.build(h.getLevel(), plan);
        BlockPos bed = plan.entrySet().stream().filter(e -> e.getValue().getBlock() instanceof BedBlock)
                .map(e -> House.bedHead(e.getKey(), e.getValue())).findFirst().orElseThrow();
        Worker w = worker(h, new BlockPos(3, 2, 5), Items.IRON_AXE);
        w.moveIn(House.scan(h.getLevel(), bed));
        w.wallet = 5000;
        h.succeedWhen(() -> {
            HouseUpgrade u = HouseUpgrade.find(h.getLevel(), w.entrance);
            h.assertTrue(u != null && u.level() == 2 && w.wallet == 500, "poziom " + (u == null ? null : u.level()) + ", " + w.wallet + " gr, " + w.status);
        });
    }

    /** Teren wiekszy niz jeden kawalek 16 na 16. */
    @GameTest(template = EMPTY, batch = "duza_kopalnia", timeoutTicks = 4000)
    public static void gornikKopieDuzyTeren(GameTestHelper h) {
        floor(h);
        h.setDayTime(1000);
        int all = 0;
        for (int x = 2; x <= 21; x += 1) for (int z = 2; z <= 20; z += 6) {
            h.setBlock(new BlockPos(x, 2, z), Blocks.STONE);
            all++;
        }
        BlockPos chest = new BlockPos(23, 2, 23);
        h.setBlock(chest, Blocks.CHEST);
        Worker w = worker(h, new BlockPos(12, 2, 22), Items.DIAMOND_PICKAXE);
        w.setChest(h.absolutePos(chest));
        BlockPos a = h.absolutePos(new BlockPos(2, 2, 2)), b = h.absolutePos(new BlockPos(21, 2, 20));
        h.assertTrue(MineWandItem.bottom(h.getLevel(), a, b, 10).getY() == Math.max(h.getLevel().getMinBuildHeight(), a.getY() - 9)
                && MineWandItem.bottom(h.getLevel(), a, b, 0).getY() == h.getLevel().getMinBuildHeight(), "zla glebokosc");
        w.setMine(a, b, null);
        int want = all;
        h.succeedWhen(() -> h.assertTrue(count(h, chest, Items.COBBLESTONE) == want, "bruku " + count(h, chest, Items.COBBLESTONE) + " z " + want + ", kawalek " + w.tile + ", " + w.status));
    }

    /** Razem z modem Drogi: pieniadze z konta, zakup auta, przejazdzka i powrot do garazu. */
    @GameTest(template = EMPTY, batch = "auto", timeoutTicks = 5000)
    public static void mieszkaniecKupujeAutoIJezdzi(GameTestHelper h) {
        floor(h);
        h.setDayTime(1000);
        Block road = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("drogi:asfalt"));
        h.assertTrue(road != Blocks.AIR, "nie ma moda Drogi");
        for (int x = 1; x <= 22; x++) for (int z = 3; z <= 7; z++) h.setBlock(new BlockPos(x, 1, z), road);
        Map<BlockPos, BlockState> plan = HouseBuilder.plan(HouseBuilder.Size.LARGE, h.absolutePos(new BlockPos(8, 1, 12)), Direction.SOUTH);
        HouseBuilder.build(h.getLevel(), plan);
        BlockPos bed = plan.entrySet().stream().filter(e -> e.getValue().getBlock() instanceof BedBlock)
                .map(e -> House.bedHead(e.getKey(), e.getValue())).findFirst().orElseThrow();
        Worker w = worker(h, new BlockPos(3, 2, 10), Items.IRON_AXE);
        w.moveIn(House.scan(h.getLevel(), bed));
        w.nextDrive = 0;
        w.getPersistentData().putInt("drogi_konto", 7000);
        boolean[] drove = {false};
        h.succeedWhen(() -> {
            drove[0] |= w.isPassenger();
            Garage g = Garage.of(h.getLevel(), bed);
            h.assertTrue(drove[0] && !w.isPassenger() && w.wallet == 1000 && g != null && g.car(h.getLevel()) != null,
                    "jechal " + drove[0] + ", siedzi " + w.isPassenger() + ", ma " + w.wallet + ", " + w.status + " " + h.relativePos(w.blockPosition()));
        });
    }
}
