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
    private enum Task { SLEEP, CHEST, CHOP, FARM, MINE, SELL, UPGRADE, DRIVE }

    private static final int TILE = 16;
    private static final int SCAN_LAYERS = 48;
    static final int MINE_DEPTH = 10;
    /** Drwal i rolnik zostawiaja sobie co trzecia rzecz na sprzedaz. */
    private static final int SHARE = 3;
    private static final int TREE_RANGE = 16;
    private static final int FARM_RANGE = 9;
    private static final int MAX_LOGS = 200;
    private static final int SEEDS_TO_KEEP = 16;

    private final Worker w;
    @Nullable private Task task;
    private int nextScan;
    private int chestPause;
    private int foodPause;
    private int shopPause;
    private int housePause;
    @Nullable private BlockPos shop;
    @Nullable private Garage garage;
    /** Ma garaz bez auta, wiec najpierw odklada na auto, a dopiero potem na remont. */
    private boolean saving;
    private boolean noRoom;
    @Nullable private BlockPos rim;
    private int layer = Integer.MAX_VALUE;
    private boolean searching;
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
        if (w.isPassenger()) return false;
        if (w.getPersistentData().contains(Garage.TRIP)) w.getPersistentData().remove(Garage.TRIP); // auto zniknelo po drodze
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
        if (w.tickCount >= shopPause && !w.own.isEmpty() && w.own.countItem(w.own.getItem(0).getItem()) >= 6) {
            shopPause = w.tickCount + 600;
            shop = Market.find(level(), w.blockPosition());
            if (shop != null) return begin(Task.SELL);
        }
        if (w.tickCount >= w.nextDrive && w.bed != null) {
            w.nextDrive = w.tickCount + 200;
            garage = Garage.of(level(), w.bed);
            boolean car = garage != null && garage.car(level()) != null;
            saving = garage != null && !car && !noRoom;
            if (car || saving && w.wallet >= Garage.PRICE) return begin(Task.DRIVE);
        }
        if (!saving && w.wallet >= HouseUpgrade.COST[0] * 100 && w.bed != null && w.entrance != null && w.tickCount >= housePause) {
            housePause = w.tickCount + 1200;
            HouseUpgrade u = HouseUpgrade.find(level(), w.entrance);
            if (u != null && !u.max() && w.wallet >= HouseUpgrade.COST[u.level()] * 100) return begin(Task.UPGRADE);
        }
        if (usedSlots() >= w.bag.getContainerSize() - 3) {
            w.status = w.chest == null ? "Torba pełna, a nie ma skrzyni" : "Skrzynia jest pełna";
            return false;
        }
        if (w.tickCount < nextScan) return false;
        nextScan = w.tickCount + 60;
        boolean found = switch (w.job()) {
            case LUMBERJACK -> findTree();
            case FARMER -> findCrop();
            case MINER -> findRock();
        };
        if (found) return begin(switch (w.job()) {
            case LUMBERJACK -> Task.CHOP;
            case FARMER -> Task.FARM;
            case MINER -> Task.MINE;
        });
        if (searching) {
            searching = false;
            w.status = "Szuka, co wykopać";
            return false;
        }
        if (w.chest != null && hasGoods() && w.tickCount >= chestPause) return begin(Task.CHEST);
        w.status = switch (w.job()) {
            case LUMBERJACK -> "Czeka, aż urosną drzewa";
            case FARMER -> "Czeka, aż urosną plony";
            case MINER -> w.cornerB == null ? "Czeka, aż wyznaczysz teren" : "Nie ma tu już nic do wykopania";
        };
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
            case MINE -> mine();
            case SELL -> sell();
            case UPGRADE -> upgrade();
            case DRIVE -> drive();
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
        boolean sells = w.job() != Worker.Job.MINER && Market.find(level(), w.chest) != null;
        boolean full = false;
        for (int i = 0; i < w.bag.getContainerSize(); i++) {
            ItemStack stack = w.bag.getItem(i);
            if (stack.isEmpty()) continue;
            int keep = isSeed(stack) ? Math.min(seeds, stack.getCount()) : 0;
            seeds -= keep;
            ItemStack give = stack.split(stack.getCount() - keep);
            if (give.isEmpty()) continue;
            if (sells && !isSeed(give) || sells && give.is(net.minecraft.tags.ItemTags.VILLAGER_PLANTABLE_SEEDS) && Worker.FOOD.contains(give.getItem())) {
                ItemStack rest = w.own.addItem(give.split(give.getCount() / SHARE));
                give.grow(rest.getCount());
            }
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

    // ---- gornik ----

    /**
     * Duzy teren dzieli na kawalki 16 na 16 i kazdy kopie warstwami od gory. Omija wode, lawe, skrzynie i to,
     * czego kilof nie ruszy. Kawalki w niewczytanym terenie zostawia na pozniej.
     */
    private boolean findRock() {
        if (w.cornerA == null || w.cornerB == null) return false;
        BlockPos a = w.cornerA, b = w.cornerB;
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX());
        int z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ());
        int top = Math.max(a.getY(), b.getY()), bottom = Math.min(a.getY(), b.getY());
        int cols = (x1 - x0) / TILE + 1, rows = (z1 - z0) / TILE + 1;
        if (w.tile >= cols * rows) w.tile = 0;
        if (layer > top) layer = top;
        for (int budget = SCAN_LAYERS; budget > 0; budget--) {
            int tx = x0 + w.tile % cols * TILE, tz = z0 + w.tile / cols * TILE;
            int ex = Math.min(tx + TILE - 1, x1), ez = Math.min(tz + TILE - 1, z1);
            boolean loaded = level().isLoaded(new BlockPos(tx, top, tz)) && level().isLoaded(new BlockPos(ex, top, ez));
            if (loaded && layer >= bottom) {
                BlockPos best = null;
                for (BlockPos p : BlockPos.betweenClosed(tx, layer, tz, ex, layer, ez)) {
                    if (canDig(p) && (best == null || p.distToCenterSqr(w.position()) < best.distToCenterSqr(w.position()))) best = p.immutable();
                }
                if (best != null) {
                    target = best;
                    rim = rim(best, tx - 1, tz - 1, ex + 1, ez + 1, top, bottom);
                    return true;
                }
                layer--;
                continue;
            }
            layer = top;
            if (++w.tile < cols * rows) continue;
            w.tile = 0;
            nextScan = w.tickCount + 400;
            return false;
        }
        searching = true;
        nextScan = w.tickCount + 2; // reszte sprawdzi za chwile, zeby nie obciazac serwera
        return false;
    }

    private boolean canDig(BlockPos p) {
        if (!level().isLoaded(p)) return false;
        BlockState s = level().getBlockState(p);
        if (s.isAir() || !s.getFluidState().isEmpty() || s.hasBlockEntity() || s.getDestroySpeed(level(), p) < 0) return false;
        if (!w.allowed.isEmpty() && !w.allowed.contains(Worker.key(s.getBlock()))) return false;
        if (s.requiresCorrectToolForDrops() && !w.getMainHandItem().isCorrectToolForDrops(s)) return false;
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.values()) {
            if (d != net.minecraft.core.Direction.DOWN && !level().getFluidState(p.relative(d)).isEmpty()) return false;
        }
        return true;
    }

    /** Stoi na brzegu wykopu, dzieki temu nigdy do niego nie wpada. */
    private BlockPos rim(BlockPos t, int x0, int z0, int x1, int z1, int top, int bottom) {
        BlockPos best = null, now = w.blockPosition();
        boolean outside = now.getX() <= x0 || now.getX() >= x1 || now.getZ() <= z0 || now.getZ() >= z1;
        if (outside && now.getY() >= t.getY() && now.atY(0).closerThan(t.atY(0), 7)) return now; // stad tez siega
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) {
            if (x != x0 && x != x1 && z != z0 && z != z1) continue;
            if (best != null && new BlockPos(x, 0, z).distSqr(t.atY(0)) >= best.atY(0).distSqr(t.atY(0))) continue;
            BlockPos stand = null;
            for (int y = top + 4; y >= Math.max(bottom, top - 6) && stand == null; y--) if (w.canStand(new BlockPos(x, y, z))) stand = new BlockPos(x, y, z);
            if (stand == null) { // zbocze albo wzgorze: staje na powierzchni
                BlockPos up = level().getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, new BlockPos(x, 0, z));
                if (up.getY() > t.getY() && w.canStand(up)) stand = up;
            }
            if (stand != null) best = stand;
        }
        return best != null ? best : t.above();
    }

    private boolean mine() {
        if (w.isNight() || w.job() != Worker.Job.MINER) return true;
        w.status = "Kopie na głębokości " + target.getY();
        if (delay == 0 && !w.goTo(rim, 1.8, 200)) return false;
        lookAt(target);
        BlockState s = level().getBlockState(target);
        if (!canDig(target)) {
            nextScan = 0;
            return true;
        }
        int time = Math.clamp((int) (s.getDestroySpeed(level(), target) * 30 / w.getMainHandItem().getDestroySpeed(s)), 6, 200);
        if (++delay % 5 == 1) w.swing(InteractionHand.MAIN_HAND);
        if (delay < pace(time)) return false;
        keep(Block.getDrops(s, level(), target, null, w, w.getMainHandItem()));
        level().levelEvent(2001, target, Block.getId(s));
        level().setBlock(target, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        nextScan = 0;
        delay = 0;
        if (usedSlots() >= 6) return true;
        boolean more = findRock(); // od razu nastepny blok
        searching = false;
        return !more;
    }

    // ---- zarobki ----

    private boolean sell() {
        w.status = "Niesie towar do sklepu";
        if (shop == null || w.isNight()) return true;
        if (!w.goTo(shop, 3.2)) return false;
        w.swing(InteractionHand.MAIN_HAND);
        w.sellOwn(shop);
        if (w.wallet >= 300 && level().getGameTime() - w.lastMeal > 8000) {
            int price = Market.money(level(), shop, w.wallet);
            if (price > 0) {
                w.wallet -= price;
                w.eat();
            }
        }
        return true;
    }

    /** Idzie do garazu, w razie potrzeby kupuje auto i rusza. */
    private boolean drive() {
        if (garage == null || w.isNight() || !level().getBlockState(garage.marker()).is(Wioska.GARAGE.get())) return true;
        w.status = "Idzie do garażu";
        if (!w.goTo(garage.marker(), 2.2, 400)) return false;
        w.nextDrive = w.tickCount + 1200;
        net.minecraft.world.entity.Entity car = garage.car(level());
        if (car == null) {
            if (w.wallet < Garage.PRICE) return true;
            car = garage.buy(level());
            noRoom = car == null;
            if (noRoom) return true;
            saving = false;
            w.wallet -= Garage.PRICE;
            for (var p : level().players()) {
                if (p.blockPosition().closerThan(garage.marker(), 64)) WandItem.say(p, "§a" + w.getName().getString() + " kupił sobie auto!");
            }
        }
        if (garage.drive(w, car, w.own.isEmpty() ? null : Market.find(level(), w.blockPosition()))) w.nextDrive = w.tickCount + 4800 + w.getRandom().nextInt(2400);
        return true;
    }

    private boolean upgrade() {
        w.status = "Ulepsza swój dom";
        if (w.entrance == null || w.isNight()) return true;
        if (delay == 0 && !w.goTo(w.entrance, 2.0)) return false;
        if (++delay % 10 == 1) {
            w.swing(InteractionHand.MAIN_HAND);
            level().playSound(null, w.blockPosition(), net.minecraft.sounds.SoundEvents.WOOD_PLACE, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 0.9F);
        }
        if (delay < 100) return false;
        HouseUpgrade u = HouseUpgrade.find(level(), w.entrance);
        if (u == null || u.max() || w.wallet < HouseUpgrade.COST[u.level()] * 100) return true;
        u.apply(level());
        w.wallet -= HouseUpgrade.COST[u.level()] * 100;
        level().sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, w.getX(), w.getY() + 1.5, w.getZ(), 20, 1.5, 1, 1.5, 0);
        for (var p : level().players()) {
            if (p.blockPosition().closerThan(w.entrance, 64)) WandItem.say(p, "§a" + w.getName().getString() + " kupił do domu " + HouseUpgrade.WHAT[u.level()] + "!");
        }
        return true;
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
