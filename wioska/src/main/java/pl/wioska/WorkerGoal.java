package pl.wioska;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Caly dzien pracownika: spanie, jedzenie, odnoszenie rzeczy i praca. */
final class WorkerGoal extends Goal {
    private enum Task { SLEEP, CHEST, CHOP, FARM }

    private static final int TREE_RANGE = 16;
    private static final int FARM_RANGE = 9;
    private static final int MAX_LOGS = 200;
    private static final int SEEDS_TO_KEEP = 16;

    private final Worker w;
    @Nullable private Task task;
    private int nextScan;
    private int chestPause;
    private int foodPause;
    private int delay;
    private boolean atDoor;
    private BlockPos target = BlockPos.ZERO;
    private final List<BlockPos> logs = new ArrayList<>();
    private final List<BlockPos> stumps = new ArrayList<>();

    WorkerGoal(Worker w) {
        this.w = w;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    private ServerLevel level() {
        return (ServerLevel) w.level();
    }

    @Override
    public boolean canUse() {
        if (w.isSleeping()) return begin(Task.SLEEP);
        if (w.isNight()) {
            if (w.chest != null && !w.bag.isEmpty() && hasGoods() && w.tickCount >= chestPause) return begin(Task.CHEST);
            if (w.bed != null) return begin(Task.SLEEP);
            w.status = "Jest noc, a nie ma łóżka";
            return false;
        }
        if (w.chest != null && w.tickCount >= chestPause && (usedSlots() >= 6 || w.isHungry() && w.tickCount >= foodPause)) {
            return begin(Task.CHEST);
        }
        if (usedSlots() >= w.bag.getContainerSize() - 3) {
            w.status = w.chest == null ? "Torba pełna, a nie ma skrzyni" : "Skrzynia jest pełna";
            return false;
        }
        if (w.tickCount < nextScan) return false;
        nextScan = w.tickCount + 60;
        if (w.job() == Worker.Job.LUMBERJACK ? findTree() : findCrop()) {
            return begin(w.job() == Worker.Job.LUMBERJACK ? Task.CHOP : Task.FARM);
        }
        if (w.chest != null && hasGoods() && w.tickCount >= chestPause) return begin(Task.CHEST);
        w.status = w.job() == Worker.Job.LUMBERJACK ? "Czeka, aż urosną drzewa" : "Czeka, aż urosną plony";
        return false;
    }

    private boolean begin(Task t) {
        task = t;
        delay = 0;
        atDoor = false;
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        return task != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        task = null;
        w.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (task == null) return; // cel konczy sie dopiero przy nastepnym sprawdzeniu
        boolean done = switch (task) {
            case SLEEP -> sleep();
            case CHEST -> visitChest();
            case CHOP -> chop();
            case FARM -> farm();
        };
        if (done) task = null;
    }

    // ---- sen ----

    private boolean sleep() {
        if (w.isSleeping()) {
            w.status = "Śpi";
            if (w.isNight()) return false;
            w.stopSleeping();
            return true;
        }
        if (!w.isNight() || w.bed == null) return true;
        BlockState s = level().getBlockState(w.bed);
        if (!(s.getBlock() instanceof BedBlock)) {
            w.bed = null;
            w.status = "Ktoś zabrał łóżko";
            return true;
        }
        w.status = "Idzie spać";
        if (!atDoor && w.entrance != null && w.bed.distToCenterSqr(w.position()) > 16) {
            atDoor = w.goTo(w.entrance, 1.6);
            return false;
        }
        atDoor = true;
        if (!w.goTo(w.bed, 2.2)) return false;
        if (s.getValue(BedBlock.OCCUPIED)) {
            w.status = "Ktoś śpi w jego łóżku";
            return false;
        }
        w.startSleeping(w.bed);
        return false;
    }

    // ---- skrzynia ----

    private boolean visitChest() {
        if (w.chest == null) return true;
        w.status = "Niesie rzeczy do skrzyni";
        if (!w.goTo(w.chest, 2.6)) return false;
        Container c = HopperBlockEntity.getContainerAt(level(), w.chest);
        if (c == null) {
            w.chest = null;
            w.status = "Ktoś zabrał skrzynię";
            return true;
        }
        w.swing(InteractionHand.MAIN_HAND);
        int seeds = w.job() == Worker.Job.FARMER ? SEEDS_TO_KEEP : 0;
        boolean full = false;
        for (int i = 0; i < w.bag.getContainerSize(); i++) {
            ItemStack stack = w.bag.getItem(i);
            if (stack.isEmpty()) continue;
            int keep = isSeed(stack) ? Math.min(seeds, stack.getCount()) : 0;
            seeds -= keep;
            ItemStack give = stack.split(stack.getCount() - keep);
            if (give.isEmpty()) continue;
            ItemStack left = HopperBlockEntity.addItem(null, c, give, null);
            if (!left.isEmpty()) {
                full = true;
                if (stack.isEmpty()) w.bag.setItem(i, left);
                else stack.grow(left.getCount());
            }
        }
        if (w.isHungry()) feedFrom(c);
        c.setChanged();
        chestPause = w.tickCount + (full ? 600 : 20);
        return true;
    }

    private void feedFrom(Container c) {
        for (int i = 0; i < c.getContainerSize(); i++) {
            if (Worker.FOOD.contains(c.getItem(i).getItem())) {
                c.removeItem(i, 1);
                w.eat();
                return;
            }
        }
        foodPause = w.tickCount + 1200;
    }

    private static boolean isSeed(ItemStack s) {
        return Block.byItem(s.getItem()) instanceof CropBlock;
    }

    private int usedSlots() {
        int n = 0;
        for (int i = 0; i < w.bag.getContainerSize(); i++) if (!w.bag.getItem(i).isEmpty()) n++;
        return n;
    }

    /** Czy jest cos do odniesienia oprocz ziaren na zapas. */
    private boolean hasGoods() {
        int seeds = 0;
        for (int i = 0; i < w.bag.getContainerSize(); i++) {
            ItemStack s = w.bag.getItem(i);
            if (s.isEmpty()) continue;
            if (w.job() != Worker.Job.FARMER || !isSeed(s)) return true;
            seeds += s.getCount();
        }
        return seeds > SEEDS_TO_KEEP;
    }

    private void keep(List<ItemStack> drops) {
        for (ItemStack s : drops) {
            ItemStack left = w.bag.addItem(s);
            if (!left.isEmpty()) w.spawnAtLocation(left);
        }
    }

    private int pace(int ticks) {
        return w.isHungry() ? ticks * 2 : ticks;
    }

    private void lookAt(BlockPos p) {
        w.getLookControl().setLookAt(p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5);
    }

    // ---- drwal ----

    private boolean findTree() {
        BlockPos c = w.work != null ? w.work : w.blockPosition();
        List<BlockPos> bases = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-TREE_RANGE, -8, -TREE_RANGE), c.offset(TREE_RANGE, 10, TREE_RANGE))) {
            if (level().isLoaded(p) && level().getBlockState(p).is(BlockTags.LOGS) && level().getBlockState(p.below()).is(BlockTags.DIRT)) {
                bases.add(p.immutable());
            }
        }
        bases.sort(Comparator.comparingDouble(p -> p.distToCenterSqr(w.position())));
        for (int i = 0; i < Math.min(8, bases.size()); i++) if (collectTree(bases.get(i))) return true;
        return false;
    }

    /** Drzewo = pnie z naturalnymi liscmi. Domow z bali nie rusza. */
    private boolean collectTree(BlockPos base) {
        logs.clear();
        stumps.clear();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        Block kind = level().getBlockState(base).getBlock();
        queue.add(base);
        seen.add(base);
        int leaves = 0;
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            logs.add(p);
            if (logs.size() > MAX_LOGS) return false;
            if (level().getBlockState(p.below()).is(BlockTags.DIRT)) stumps.add(p);
            for (BlockPos n : BlockPos.betweenClosed(p.offset(-1, -1, -1), p.offset(1, 1, 1))) {
                if (seen.contains(n)) continue;
                BlockState s = level().getBlockState(n);
                if (s.is(kind)) {
                    BlockPos copy = n.immutable();
                    seen.add(copy);
                    queue.add(copy);
                } else if (s.hasProperty(LeavesBlock.PERSISTENT) && !s.getValue(LeavesBlock.PERSISTENT)) {
                    seen.add(n.immutable());
                    leaves++;
                }
            }
        }
        if (logs.size() < 3 || leaves < 4) return false;
        logs.sort(Comparator.comparingInt(BlockPos::getY));
        target = base;
        return true;
    }

    private boolean chop() {
        if (w.isNight()) return true;
        w.status = "Ścina drzewo";
        if (delay == 0 && !w.goTo(target, 3.0)) return false;
        lookAt(logs.getLast());
        if (++delay % pace(8) != 0) return false;
        BlockPos p = logs.removeLast();
        BlockState s = level().getBlockState(p);
        if (s.is(BlockTags.LOGS)) {
            w.swing(InteractionHand.MAIN_HAND);
            keep(Block.getDrops(s, level(), p, null, w, w.getMainHandItem()));
            level().levelEvent(2001, p, Block.getId(s));
            level().setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            if (logs.isEmpty()) replant(s.getBlock());
        }
        if (!logs.isEmpty()) return false;
        nextScan = 0;
        return true;
    }

    private void replant(Block log) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(log);
        ResourceLocation sapling = id.withPath(id.getPath().replace("_log", "_sapling"));
        BuiltInRegistries.BLOCK.getOptional(sapling).filter(b -> b.defaultBlockState().is(BlockTags.SAPLINGS)).ifPresent(b -> {
            for (BlockPos p : stumps) {
                if (level().getBlockState(p).isAir() && b.defaultBlockState().canSurvive(level(), p)) {
                    level().setBlock(p, b.defaultBlockState(), Block.UPDATE_ALL);
                }
            }
        });
    }

    // ---- rolnik ----

    private boolean findCrop() {
        BlockPos c = w.work != null ? w.work : w.blockPosition();
        boolean seeds = !seed().isEmpty();
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-FARM_RANGE, -3, -FARM_RANGE), c.offset(FARM_RANGE, 3, FARM_RANGE))) {
            double dist = p.distToCenterSqr(w.position());
            if (dist < bestDist && level().isLoaded(p) && isFieldWork(p, seeds)) {
                best = p.immutable();
                bestDist = dist;
            }
        }
        if (best == null) return false;
        target = best;
        return true;
    }

    private boolean isFieldWork(BlockPos p, boolean seeds) {
        BlockState s = level().getBlockState(p);
        if (s.getBlock() instanceof CropBlock crop) return crop.isMaxAge(s);
        return seeds && s.isAir() && level().getBlockState(p.below()).is(Blocks.FARMLAND);
    }

    private ItemStack seed() {
        for (int i = 0; i < w.bag.getContainerSize(); i++) if (isSeed(w.bag.getItem(i))) return w.bag.getItem(i);
        return ItemStack.EMPTY;
    }

    private boolean farm() {
        if (w.isNight()) return true;
        w.status = "Pracuje na polu";
        if (delay == 0 && !w.goTo(target, 2.0)) return false;
        lookAt(target);
        if (++delay < pace(10)) return false;
        nextScan = 0;
        BlockState s = level().getBlockState(target);
        if (s.getBlock() instanceof CropBlock crop && crop.isMaxAge(s)) {
            List<ItemStack> drops = Block.getDrops(s, level(), target, null, w, w.getMainHandItem());
            boolean replant = false;
            for (ItemStack d : drops) {
                if (!replant && Block.byItem(d.getItem()) == crop) {
                    d.shrink(1);
                    replant = true;
                }
            }
            level().levelEvent(2001, target, Block.getId(s));
            level().setBlock(target, replant ? crop.getStateForAge(0) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            drops.removeIf(ItemStack::isEmpty);
            keep(drops);
        } else if (s.isAir() && level().getBlockState(target.below()).is(Blocks.FARMLAND)) {
            ItemStack seed = seed();
            if (!seed.isEmpty() && Block.byItem(seed.getItem()) instanceof CropBlock crop) {
                level().setBlock(target, crop.getStateForAge(0), Block.UPDATE_ALL);
                seed.shrink(1);
            }
        }
        w.swing(InteractionHand.MAIN_HAND);
        return true;
    }
}
