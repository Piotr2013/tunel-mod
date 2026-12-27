package pl.datacenter;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.Vec3;

/** Villager od serwerow. Kolejnosc: awarie, wegiel, przeglady. Pracuje na zmiany, wiec tez w nocy. */
public class Technician extends PathfinderMob {
    static final int RANGE = 16;
    private static final net.minecraft.network.syncher.EntityDataAccessor<Boolean> LOADER =
            net.minecraft.network.syncher.SynchedEntityData.defineId(Technician.class, net.minecraft.network.syncher.EntityDataSerializers.BOOLEAN);
    private static final int LOW_COAL = 16;
    private static final int CARRY = 32;
    private static final String[] NAMES = {"Admin Adam", "Root Robert", "Kablowy Karol", "Pingu", "Serwerowa Sara", "Bajt Bartek", "Cache Kasia", "Debug Darek"};

    private static final String[] LOADERS = {"Węglowy Wojtek", "Taczka Tomek", "Magazynier Marian", "Łopata Lucyna", "Paczka Patryk"};

    BlockPos work = BlockPos.ZERO;
    String status = "Pije kawę";
    /** Ile tickow minelo od wyplaty. */
    int wage;
    private boolean advance = true;
    ItemStack coal = ItemStack.EMPTY;

    public Technician(EntityType<? extends Technician> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LOADER, false);
    }

    /** Magazynier tylko nosi wegiel. */
    public boolean loader() {
        return entityData.get(LOADER);
    }

    private int pay() {
        return loader() ? Wages.LOADER : Wages.TECHNICIAN;
    }

    /** Czy wegiel nosi tu juz magazynier. */
    private boolean helped() {
        return !loader() && !level().getEntitiesOfClass(Technician.class, new net.minecraft.world.phys.AABB(work).inflate(24), t -> t.loader() && !t.strike() && t.isAlive()).isEmpty();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new Duty());
        goalSelector.addGoal(7, new net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    boolean strike() {
        return wage > Wages.DAY;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 100 == 1) restrictTo(work, 10); // na przerwie nie odchodzi daleko
        if (++wage < Wages.DAY && !advance || wage % 100 != 0) return;
        if (Wages.pay(this, work, pay())) {
            wage = 0;
            advance = false;
            Wages.remind(level(), work, "§a" + getName().getString() + " wziął wypłatę: " + pay() + (TerminalBlockEntity.coin() == net.minecraft.world.item.Items.EMERALD ? " szmaragdów." : " zł."));
        } else if (wage < Wages.DAY) return;
        else if ((wage - Wages.DAY) % 6000 == 0) {
            Wages.remind(level(), work, "§e" + getName().getString() + " strajkuje! §fWłóż " + pay() + " zł do terminala albo skrzyni do 8 bloków od niego.");
        }
    }

    @Nullable
    static Technician hire(Villager v) {
        return hire(v, false);
    }

    @Nullable
    static Technician hire(Villager v, boolean loader) {
        v.releasePoi(MemoryModuleType.HOME);
        v.releasePoi(MemoryModuleType.JOB_SITE);
        v.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);
        v.releasePoi(MemoryModuleType.MEETING_POINT);
        Technician t = v.convertTo(DataCenter.TECHNICIAN.get(), false);
        if (t == null) return null;
        if (!t.hasCustomName()) t.setCustomName(Component.literal(loader ? LOADERS[t.random.nextInt(LOADERS.length)] : NAMES[t.random.nextInt(NAMES.length)]));
        t.entityData.set(LOADER, loader);
        t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(loader ? net.minecraft.world.item.Items.IRON_SHOVEL : DataCenter.WRENCH.get()));
        t.setDropChance(EquipmentSlot.MAINHAND, 0);
        BlockPos terminal = TerminalBlockEntity.nearest(t.level(), t.blockPosition());
        t.work = terminal != null ? terminal : t.blockPosition();
        return t;
    }

    /** Na przerwie tez nie spaceruje po serwerach. */
    @Override
    public float getWalkTargetValue(BlockPos p, net.minecraft.world.level.LevelReader l) {
        return l.getBlockState(p.below()).getBlock() instanceof MachineBlock ? -10 : 0;
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive() && p.getMainHandItem().isEmpty()) {
            dropCoal();
            spawnAtLocation(loader() ? DataCenter.VEST.get() : DataCenter.BADGE.get());
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            DataCenter.say(p, getName().getString() + " znów jest zwykłym villagerem.");
            convertTo(EntityType.VILLAGER, false);
        } else {
            DataCenter.say(p, getName().getString() + (loader() ? " (magazynier): " : " (technik): ") + (strike() ? "§eStrajk! §fCzekam na " + pay() + " zł w terminalu albo skrzyni obok."
                    : status + ". Wypłata: " + pay() + " zł za " + Math.max(1, (Wages.DAY - wage) / 1200) + " min."
                    + (Wages.ready(this, work, pay()) ? "" : " §eNie widzę " + pay() + " zł w terminalu ani w skrzyni do 8 bloków od niego.")));
        }
        return InteractionResult.SUCCESS;
    }

    private void dropCoal() {
        if (!coal.isEmpty()) spawnAtLocation(coal);
        coal = ItemStack.EMPTY;
    }

    @Override
    protected void dropCustomDeathLoot(net.minecraft.server.level.ServerLevel l, DamageSource s, boolean b) {
        super.dropCustomDeathLoot(l, s, b);
        dropCoal();
    }

    private final class Duty extends Goal {
        private enum Task { REPAIR, FETCH, REFUEL, INSPECT }

        @Nullable private Task task;
        private BlockPos target = BlockPos.ZERO;
        private int nextScan;
        private int working;
        private int walking;

        Duty() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        private boolean begin(Task t, BlockPos p) {
            task = t;
            target = p.immutable();
            working = 0;
            walking = 0;
            stand = null;
            return true;
        }

        /** Piec, w ktorym cos lezy, a konczy sie opal. */
        private boolean hungry(net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity f) {
            ItemStack fuel = f.getItem(1);
            return !f.getItem(0).isEmpty() && (fuel.isEmpty() || GeneratorBlockEntity.fuel(fuel) > 0 && fuel.getCount() < 4);
        }

        @Override
        public boolean canUse() {
            if (strike() || tickCount < nextScan) return false;
            nextScan = tickCount + 40;
            BlockPos broken = null, old = null, gen = null, box = null, oven = null;
            long now = level().getGameTime();
            boolean carries = !helped();
            for (BlockPos p : BlockPos.betweenClosed(work.offset(-RANGE, -6, -RANGE), work.offset(RANGE, 6, RANGE))) {
                if (!level().isLoaded(p) || !level().getBlockState(p).hasBlockEntity()) continue;
                BlockEntity be = level().getBlockEntity(p);
                if (be instanceof RackBlockEntity r) {
                    if (loader()) continue;
                    if (r.claimed > now) continue;
                    if (r.broken) broken = closer(broken, p);
                    else if (r.needsService()) old = closer(old, p);
                } else if (be instanceof GeneratorBlockEntity g) {
                    if (g.coal() < (loader() ? LOW_COAL * 4 : LOW_COAL)) gen = closer(gen, p);
                } else if (be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity f) {
                    if (loader() && hungry(f)) oven = closer(oven, p);
                } else if (be instanceof Container c && !(be instanceof TerminalBlockEntity) && coalSlot(c) >= 0) {
                    box = closer(box, p);
                }
            }
            if (broken != null) {
                claim(broken, now);
                return begin(Task.REPAIR, broken);
            }
            if (oven != null) gen = oven; // piec potrzebuje malo, wiec ma pierwszenstwo
            if (!carries) gen = null;
            if (gen != null && !coal.isEmpty()) return begin(Task.REFUEL, gen);
            if (gen != null && box != null) return begin(Task.FETCH, box);
            if (old != null) {
                claim(old, now);
                return begin(Task.INSPECT, old);
            }
            status = gen != null ? "Potrzebny węgiel, a w skrzyniach pusto!" : loader() ? "Zapas węgla jest, siedzi na skrzynce" : "Wszystko działa, pije kawę";
            return false;
        }

        private void claim(BlockPos p, long now) {
            if (level().getBlockEntity(p) instanceof RackBlockEntity r) r.claimed = now + 600;
        }

        private BlockPos closer(@Nullable BlockPos a, BlockPos b) {
            return a == null || b.distToCenterSqr(position()) < a.distToCenterSqr(position()) ? b.immutable() : a;
        }

        private int coalSlot(Container c) {
            for (int i = 0; i < c.getContainerSize(); i++) if (GeneratorBlockEntity.fuel(c.getItem(i)) > 0) return i;
            return -1;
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
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (task == null) return;
            if (!walkTo(target)) return;
            getLookControl().setLookAt(target.getX() + 0.5, target.getY() + 0.5, target.getZ() + 0.5);
            int time = task == Task.REPAIR ? 80 : task == Task.INSPECT ? 40 : 10;
            if (++working % 15 == 1) swing(InteractionHand.MAIN_HAND);
            if (working < time) return;
            BlockEntity be = level().getBlockEntity(target);
            if ((task == Task.REPAIR || task == Task.INSPECT) && be instanceof RackBlockEntity r) {
                r.service();
                playSound(SoundEvents.ANVIL_USE, 0.3F, 1.6F);
            } else if (task == Task.FETCH) {
                Container c = HopperBlockEntity.getContainerAt(level(), target);
                int slot = c == null ? -1 : coalSlot(c);
                if (slot >= 0) coal = c.removeItem(slot, loader() ? 64 : CARRY);
            } else if (task == Task.REFUEL && be instanceof GeneratorBlockEntity g) {
                coal = HopperBlockEntity.addItem(null, g, coal, null);
            } else if (task == Task.REFUEL && be instanceof net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity f) {
                ItemStack in = f.getItem(1);
                int n = Math.min(8, coal.getCount());
                if (in.isEmpty()) f.setItem(1, coal.split(n));
                else if (ItemStack.isSameItemSameComponents(in, coal)) {
                    in.grow(n);
                    coal.shrink(n);
                }
                f.setChanged();
            }
            nextScan = 0;
            task = null;
        }

        @Nullable private BlockPos stand;

        private boolean free(BlockPos q) {
            return level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), Direction.UP) && !(level().getBlockState(q.below()).getBlock() instanceof MachineBlock)
                    && level().getBlockState(q).getCollisionShape(level(), q).isEmpty() && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty();
        }

        /** Staje na podlodze przed serwerem, a gdy tam nie ma miejsca, to z boku. Na serwery nie wchodzi. */
        private BlockPos spot(BlockPos p) {
            var s = level().getBlockState(p);
            Direction front = s.hasProperty(MachineBlock.FACING) ? s.getValue(MachineBlock.FACING) : Direction.NORTH;
            for (int away = 1; away <= 2; away++) for (Direction d : new Direction[] {front, front.getClockWise(), front.getCounterClockWise(), front.getOpposite()}) {
                for (int down = 0; down <= 4; down++) if (free(p.relative(d, away).below(down))) return p.relative(d, away).below(down);
            }
            return p.above();
        }

        private boolean walkTo(BlockPos p) {
            status = switch (task) {
                case REPAIR -> "Naprawia serwer";
                case FETCH -> "Idzie po węgiel";
                case REFUEL -> loader() ? "Niesie opał do pieca" : "Niesie węgiel do generatora";
                case INSPECT -> "Robi przegląd serwera";
            };
            if (stand == null || walking % 100 == 0) stand = spot(p);
            Vec3 to = Vec3.atBottomCenterOf(stand);
            if (to.subtract(position()).horizontalDistance() < 0.4 && Math.abs(to.y - getY()) < 1.1) {
                getNavigation().stop();
                return true;
            }
            if (getNavigation().isDone() && walking % 10 == 0) {
                if (to.distanceToSqr(position()) < 4) getMoveControl().setWantedPosition(to.x, to.y, to.z, 0.6); // ostatni krok dokladnie na miejsce
                else getNavigation().moveTo(to.x, to.y, to.z, 0.6);
            }
            if (++walking > 400) { // utknal: przenosi sie na miejsce
                walking = 0;
                teleportTo(to.x, to.y, to.z);
            }
            return false;
        }
    }

    @Override
    public boolean removeWhenFarAway(double d) {
        return false;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return SoundEvents.VILLAGER_AMBIENT;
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
    public void addAdditionalSaveData(CompoundTag t) {
        super.addAdditionalSaveData(t);
        t.putBoolean("magazynier", loader());
        t.putInt("od_wyplaty", wage);
        t.putBoolean("wzial_wyplate", !advance);
        t.put("praca", NbtUtils.writeBlockPos(work));
        if (!coal.isEmpty()) t.put("wegiel", coal.save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(LOADER, t.getBoolean("magazynier"));
        wage = t.getInt("od_wyplaty");
        advance = !t.getBoolean("wzial_wyplate");
        work = NbtUtils.readBlockPos(t, "praca").orElse(blockPosition());
        coal = ItemStack.parseOptional(registryAccess(), t.getCompound("wegiel"));
    }
}
