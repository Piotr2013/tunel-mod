package pl.wioska;

import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Villager zatrudniony przez gracza. Narzedzie w rece decyduje o zawodzie. */
public class Worker extends PathfinderMob {
    public enum Job {
        LUMBERJACK("drwal"), FARMER("rolnik"), MINER("górnik");

        final String label;

        Job(String label) {
            this.label = label;
        }
    }

    private static final EntityDataAccessor<Integer> JOB = SynchedEntityData.defineId(Worker.class, EntityDataSerializers.INT);
    private static final String[] NAMES = {"Janek", "Staszek", "Franek", "Zenek", "Bolek", "Mietek", "Kazik", "Wiesiek",
            "Henio", "Tadek", "Zosia", "Hania", "Basia", "Krysia", "Jadzia", "Marysia"};
    static final Set<Item> FOOD = Set.of(Items.BREAD, Items.APPLE, Items.CARROT, Items.BAKED_POTATO, Items.POTATO, Items.BEETROOT,
            Items.COOKED_BEEF, Items.COOKED_PORKCHOP, Items.COOKED_CHICKEN, Items.COOKED_MUTTON, Items.COOKED_COD,
            Items.COOKED_SALMON, Items.COOKED_RABBIT, Items.COOKIE, Items.PUMPKIN_PIE);
    private static final long DAY = 24000L;
    static final double SPEED = 0.6;

    final SimpleContainer bag = new SimpleContainer(27);
    @Nullable BlockPos bed;
    @Nullable BlockPos entrance;
    @Nullable BlockPos chest;
    @Nullable BlockPos work;
    /** Teren gornika: dwa rogi i lista dozwolonych blokow (pusta = wszystko). */
    @Nullable BlockPos cornerA;
    @Nullable BlockPos cornerB;
    final java.util.TreeSet<String> allowed = new java.util.TreeSet<>();
    /** Wlasny towar na sprzedaz i zarobek w groszach. */
    final SimpleContainer own = new SimpleContainer(9);
    int wallet;
    long lastMeal = -1;
    String status = "Rozgląda się";

    @Nullable private BlockPos goal;
    private int goalTicks;

    public Worker(EntityType<? extends Worker> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(JOB, 0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new WorkerGoal(this));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    // ---- zatrudnianie ----

    @Nullable
    static Job jobFor(ItemStack tool) {
        if (tool.is(ItemTags.AXES)) return Job.LUMBERJACK;
        if (tool.is(ItemTags.HOES)) return Job.FARMER;
        if (tool.is(ItemTags.PICKAXES)) return Job.MINER;
        return null;
    }

    static void tryHire(PlayerInteractEvent.EntityInteract e) {
        ItemStack tool = e.getItemStack();
        if (e.getLevel().isClientSide || !(e.getTarget() instanceof Villager v) || v.isBaby() || jobFor(tool) == null) return;
        if (v.getVillagerXp() > 0) return; // villager, z ktorym juz ktos handlowal, zostaje handlarzem
        Worker w = hire(v, tool.copyWithCount(1));
        if (w == null) return;
        tool.consume(1, e.getEntity());
        WandItem.say(e.getEntity(), w.getName().getString() + " to teraz " + w.job().label
                + (w.job() == Job.MINER ? ". Różdżką ustaw mu skrzynię i kliknij dwa rogi terenu, na którym może kopać."
                : ". Różdżką ustaw mu łóżko, skrzynię i miejsce pracy."));
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    @Nullable
    static Worker hire(Villager v, ItemStack tool) {
        v.releasePoi(MemoryModuleType.HOME);
        v.releasePoi(MemoryModuleType.JOB_SITE);
        v.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);
        v.releasePoi(MemoryModuleType.MEETING_POINT);
        Worker w = v.convertTo(Wioska.WORKER.get(), false);
        if (w == null) return null;
        if (!w.hasCustomName()) w.setCustomName(Component.literal(NAMES[w.random.nextInt(NAMES.length)]));
        w.giveTool(tool);
        w.work = w.blockPosition();
        w.lastMeal = w.level().getGameTime();
        return w;
    }

    void giveTool(ItemStack tool) {
        Job job = jobFor(tool);
        if (job != null) entityData.set(JOB, job.ordinal());
        setItemSlot(EquipmentSlot.MAINHAND, tool);
        setGuaranteedDrop(EquipmentSlot.MAINHAND);
    }

    public Job job() {
        return Job.values()[Math.floorMod(entityData.get(JOB), Job.values().length)];
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (stack.is(Wioska.MINE_WAND.get())) {
            MineWandItem.click(stack, this, player);
        } else if (stack.is(Wioska.WAND.get())) {
            WandItem.select(stack, this, player);
        } else if (FOOD.contains(stack.getItem())) {
            stack.consume(1, player);
            eat();
            WandItem.say(player, getName().getString() + " dziękuje za jedzenie.");
        } else if (job() == Job.MINER && stack.getItem() instanceof net.minecraft.world.item.BlockItem b) {
            toggle(b.getBlock(), player);
        } else if (jobFor(stack) != null) {
            ItemStack old = getMainHandItem().copy();
            giveTool(stack.copyWithCount(1));
            stack.consume(1, player);
            spawnAtLocation(old);
            WandItem.say(player, getName().getString() + " to teraz " + job().label + ".");
        } else if (stack.isEmpty() && player.isSecondaryUseActive()) {
            dismiss();
            WandItem.say(player, getName().getString() + " znów jest zwykłym villagerem.");
        } else {
            WandItem.say(player, getName().getString() + " (" + job().label + "): " + status + (isHungry() ? ", głodny" : ""));
            if (job() == Job.MINER) WandItem.say(player, "§7" + digInfo());
            WandItem.say(player, "§7Oszczędności: " + wallet / 100 + " zł. " + houseInfo());
            if (bed == null) WandItem.say(player, "§7Nie ma łóżka.");
            if (chest == null) WandItem.say(player, "§7Nie ma skrzyni, więc nie ma gdzie odnosić rzeczy.");
        }
        return InteractionResult.SUCCESS;
    }

    private void dismiss() {
        if (isSleeping()) stopSleeping();
        dropBag();
        spawnAtLocation(getMainHandItem().copy());
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        convertTo(EntityType.VILLAGER, false);
    }

    private void dropBag() {
        bag.removeAllItems().forEach(this::spawnAtLocation);
        own.removeAllItems().forEach(this::spawnAtLocation);
        for (int zl = wallet / 100; zl > 0; zl -= 64) spawnAtLocation(Market.coins(zl));
        wallet = 0;
    }

    // ---- gornik i zarobki ----

    /** Pieniadze ze skrzyni skupu (mod Drogi) i sprzedaz towaru, gdy przyjechal autem pod sklep. */
    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide || tickCount % 20 != 0) return;
        CompoundTag d = getPersistentData();
        if (d.contains("drogi_konto")) {
            wallet += d.getInt("drogi_konto");
            d.remove("drogi_konto");
            if (isHungry() && wallet >= 300) {
                wallet -= 300;
                eat();
            }
        }
        if (isPassenger() && d.contains(Garage.TRIP)) {
            status = "Jedzie autem";
            BlockPos shop = own.isEmpty() ? null : Market.find(level(), blockPosition());
            if (shop != null && shop.closerThan(blockPosition(), 14)) sellOwn(shop);
        }
    }

    void sellOwn(BlockPos shop) {
        for (int i = 0; i < own.getContainerSize(); i++) {
            ItemStack s = own.getItem(i);
            if (!s.isEmpty()) wallet += Market.money(level(), shop, s);
        }
    }

    /** Kiedy nastepna przejazdzka autem z garazu. */
    int nextDrive = 400;

    static String key(net.minecraft.world.level.block.Block b) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).toString().replace(":deepslate_", ":");
    }

    void toggle(net.minecraft.world.level.block.Block b, Player p) {
        String name = b.getName().getString(), k = key(b);
        if (!allowed.remove(k)) {
            allowed.add(k);
            WandItem.say(p, "§a" + getName().getString() + " może kopać: " + name + ".");
        } else WandItem.say(p, "§e" + getName().getString() + " nie kopie już: " + name + ".");
        if (allowed.isEmpty()) WandItem.say(p, "§7Lista jest pusta, więc kopie wszystko.");
    }

    /** Zwykla rozdzka: dwa klikniecia, glebokosc 10. */
    void corner(BlockPos p, Player player) {
        if (cornerA == null || cornerB != null) {
            cornerA = p.immutable();
            cornerB = null;
            WandItem.say(player, "§aPierwszy róg ustawiony. §fKliknij drugi. Głębokość wybierzesz różdżką kopalni.");
        } else setMine(cornerA, MineWandItem.bottom(level(), cornerA, p, WorkerGoal.MINE_DEPTH), player);
    }

    void setMine(BlockPos a, BlockPos b, @Nullable Player player) {
        cornerA = a.immutable();
        cornerB = b.immutable();
        tile = 0;
        if (player != null) WandItem.say(player, "§a" + getName().getString() + " ma nową kopalnię! §f" + digInfo());
    }

    /** Ktory kawalek 16 na 16 teraz kopie. */
    int tile;

    private String digInfo() {
        if (cornerA == null || cornerB == null) return "Nie ma terenu. Wybierz go różdżką i kliknij dwa rogi.";
        return "Teren " + (Math.abs(cornerA.getX() - cornerB.getX()) + 1) + " na " + (Math.abs(cornerA.getZ() - cornerB.getZ()) + 1)
                + ", głębokość " + (Math.abs(cornerA.getY() - cornerB.getY()) + 1) + ". Kopie: "
                + (allowed.isEmpty() ? "wszystko" : String.join(", ", allowed.stream().map(k -> net.minecraft.core.registries.BuiltInRegistries.BLOCK
                        .get(net.minecraft.resources.ResourceLocation.parse(k)).getName().getString()).toList())) + ".";
    }

    private String houseInfo() {
        if (entrance == null || bed == null) return "Zbiera na dom.";
        if (level() instanceof ServerLevel l && Garage.of(l, bed) instanceof Garage g && g.car(l) == null && wallet < Garage.PRICE) return "Zbiera na auto (" + Garage.PRICE / 100 + " zł).";
        HouseUpgrade u = HouseUpgrade.find(level(), entrance);
        if (u == null) return "Dom Custom ulepszasz Ty.";
        return u.max() ? "Dom ma najwyższy poziom!" : "Zbiera na " + HouseUpgrade.WHAT[u.level()] + " (" + HouseUpgrade.COST[u.level()] + " zł).";
    }

    // ---- dom, skrzynia, praca ----

    void moveIn(House h) {
        if (isSleeping()) stopSleeping();
        bed = h.bed();
        entrance = h.entrance();
        if (chest == null) chest = h.chest();
    }

    void setChest(BlockPos p) {
        chest = p.immutable();
    }

    void setWork(BlockPos p) {
        work = p.immutable();
    }

    @Nullable
    static Worker livingIn(ServerLevel level, BlockPos bed, Worker except) {
        for (Worker w : level.getEntitiesOfClass(Worker.class, new AABB(bed).inflate(128), w -> w != except)) {
            if (bed.equals(w.bed)) return w;
        }
        return null;
    }

    boolean isHungry() {
        return lastMeal >= 0 && level().getGameTime() - lastMeal > DAY;
    }

    void eat() {
        lastMeal = level().getGameTime();
        heal(4);
        playSound(SoundEvents.GENERIC_EAT, 0.6F, 1.0F);
    }

    boolean isNight() {
        long t = level().getDayTime() % DAY;
        return t >= 12500 && t < 23500;
    }

    // ---- chodzenie ----

    /** Idzie do celu, zwraca true na miejscu. Gdy dlugo nie moze dojsc, przenosi sie. */
    boolean goTo(BlockPos target, double reach) {
        return goTo(target, reach, 800);
    }

    boolean goTo(BlockPos target, double reach, int patience) {
        if (!target.equals(goal)) {
            goal = target.immutable();
            goalTicks = 0;
            getNavigation().stop();
        }
        double dist = Math.sqrt(Vec3.atBottomCenterOf(target).distanceToSqr(position()));
        if (dist <= reach) {
            goal = null;
            getNavigation().stop();
            return true;
        }
        goalTicks++;
        if (getNavigation().isDone() && goalTicks % 10 == 1) {
            Vec3 to = Vec3.atBottomCenterOf(target);
            if (dist > 32) {
                Vec3 step = DefaultRandomPos.getPosTowards(this, 20, 7, to, Math.PI / 3);
                if (step != null) to = step;
            }
            getNavigation().moveTo(to.x, to.y, to.z, SPEED);
        }
        if (goalTicks > patience + dist * 10) {
            goalTicks = 0;
            teleportNear(target);
        }
        return false;
    }

    private void teleportNear(BlockPos target) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(target.offset(-2, -2, -2), target.offset(2, 2, 2))) {
            if (canStand(p) && (best == null || p.distSqr(target) < best.distSqr(target))) best = p.immutable();
        }
        if (best != null) teleportTo(best.getX() + 0.5, best.getY(), best.getZ() + 0.5);
    }

    boolean canStand(BlockPos p) {
        BlockState floor = level().getBlockState(p.below());
        return floor.isFaceSturdy(level(), p.below(), net.minecraft.core.Direction.UP)
                && level().getBlockState(p).getCollisionShape(level(), p).isEmpty()
                && level().getBlockState(p.above()).getCollisionShape(level(), p.above()).isEmpty()
                && level().getFluidState(p).isEmpty();
    }

    // ---- reszta ----

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected void dropCustomDeathLoot(ServerLevel level, DamageSource src, boolean byPlayer) {
        super.dropCustomDeathLoot(level, src, byPlayer);
        dropBag();
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isSleeping() ? null : SoundEvents.VILLAGER_AMBIENT;
    }

    @Override
    protected SoundEvent getHurtSound(DamageSource s) {
        return SoundEvents.VILLAGER_HURT;
    }

    @Override
    protected SoundEvent getDeathSound() {
        return SoundEvents.VILLAGER_DEATH;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("zawod", job().ordinal());
        tag.putLong("posilek", lastMeal);
        tag.put("torba", bag.createTag(registryAccess()));
        put(tag, "lozko", bed);
        put(tag, "wejscie", entrance);
        put(tag, "skrzynia", chest);
        put(tag, "praca", work);
        put(tag, "rog_a", cornerA);
        put(tag, "rog_b", cornerB);
        tag.putInt("kawalek", tile);
        tag.putString("kopie", String.join(";", allowed));
        tag.put("na_sprzedaz", own.createTag(registryAccess()));
        tag.putInt("grosze", wallet);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(JOB, tag.getInt("zawod"));
        lastMeal = tag.contains("posilek") ? tag.getLong("posilek") : -1;
        bag.fromTag(tag.getList("torba", Tag.TAG_COMPOUND), registryAccess());
        bed = NbtUtils.readBlockPos(tag, "lozko").orElse(null);
        entrance = NbtUtils.readBlockPos(tag, "wejscie").orElse(null);
        chest = NbtUtils.readBlockPos(tag, "skrzynia").orElse(null);
        work = NbtUtils.readBlockPos(tag, "praca").orElse(null);
        cornerA = NbtUtils.readBlockPos(tag, "rog_a").orElse(null);
        cornerB = NbtUtils.readBlockPos(tag, "rog_b").orElse(null);
        tile = tag.getInt("kawalek");
        allowed.clear();
        for (String k : tag.getString("kopie").split(";")) if (!k.isEmpty()) allowed.add(k);
        own.fromTag(tag.getList("na_sprzedaz", Tag.TAG_COMPOUND), registryAccess());
        wallet = tag.getInt("grosze");
    }

    private static void put(CompoundTag tag, String key, @Nullable BlockPos p) {
        if (p != null) tag.put(key, NbtUtils.writeBlockPos(p));
    }
}
