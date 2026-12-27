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
}
