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
    private static final int LOW_COAL = 16;
    private static final int CARRY = 32;
    private static final String[] NAMES = {"Admin Adam", "Root Robert", "Kablowy Karol", "Pingu", "Serwerowa Sara", "Bajt Bartek", "Cache Kasia", "Debug Darek"};

    BlockPos work = BlockPos.ZERO;
    String status = "Pije kawę";
    /** Ile tickow minelo od wyplaty. */
    int wage;
    ItemStack coal = ItemStack.EMPTY;

    public Technician(EntityType<? extends Technician> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 48);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new Duty());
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
        if (++wage < Wages.DAY || wage % 200 != 0) return;
        if (Wages.pay(level(), work, Wages.TECHNICIAN)) wage = 0;
        else if ((wage - Wages.DAY) % 6000 == 0) {
            Wages.remind(level(), work, "§e" + getName().getString() + " strajkuje! §fWłóż " + Wages.TECHNICIAN + " zł do terminala albo skrzyni do 8 bloków od niego.");
        }
    }

    @Nullable
    static Technician hire(Villager v) {
        v.releasePoi(MemoryModuleType.HOME);
        v.releasePoi(MemoryModuleType.JOB_SITE);
        v.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);
        v.releasePoi(MemoryModuleType.MEETING_POINT);
        Technician t = v.convertTo(DataCenter.TECHNICIAN.get(), false);
        if (t == null) return null;
        if (!t.hasCustomName()) t.setCustomName(Component.literal(NAMES[t.random.nextInt(NAMES.length)]));
        t.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(DataCenter.WRENCH.get()));
        t.setDropChance(EquipmentSlot.MAINHAND, 0);
        BlockPos terminal = TerminalBlockEntity.nearest(t.level(), t.blockPosition());
        t.work = terminal != null ? terminal : t.blockPosition();
        return t;
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive() && p.getMainHandItem().isEmpty()) {
            dropCoal();
            spawnAtLocation(DataCenter.BADGE.get());
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            DataCenter.say(p, getName().getString() + " znów jest zwykłym villagerem.");
            convertTo(EntityType.VILLAGER, false);
        } else {
            DataCenter.say(p, getName().getString() + " (technik): " + (strike() ? "§eStrajk! §fCzekam na " + Wages.TECHNICIAN + " zł w terminalu albo skrzyni obok."
                    : status + ". Wypłata: " + Wages.TECHNICIAN + " zł za " + Math.max(1, (Wages.DAY - wage) / 1200) + " min."));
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
            return true;
        }

        @Override
        public boolean canUse() {
            if (strike() || tickCount < nextScan) return false;
            nextScan = tickCount + 40;
            BlockPos broken = null, old = null, gen = null, box = null;
            long now = level().getGameTime();
            for (BlockPos p : BlockPos.betweenClosed(work.offset(-RANGE, -6, -RANGE), work.offset(RANGE, 6, RANGE))) {
                if (!level().isLoaded(p) || !level().getBlockState(p).hasBlockEntity()) continue;
                BlockEntity be = level().getBlockEntity(p);
                if (be instanceof RackBlockEntity r) {
                    if (r.claimed > now) continue;
                    if (r.broken) broken = closer(broken, p);
                    else if (r.needsService()) old = closer(old, p);
                } else if (be instanceof GeneratorBlockEntity g) {
                    if (g.coal() < LOW_COAL) gen = closer(gen, p);
                } else if (be instanceof Container c && !(be instanceof TerminalBlockEntity) && coalSlot(c) >= 0) {
                    box = closer(box, p);
                }
            }
            if (broken != null) {
                claim(broken, now);
                return begin(Task.REPAIR, broken);
            }
            if (gen != null && !coal.isEmpty()) return begin(Task.REFUEL, gen);
            if (gen != null && box != null) return begin(Task.FETCH, box);
            if (old != null) {
                claim(old, now);
                return begin(Task.INSPECT, old);
            }
            status = gen != null ? "Generator prosi o węgiel, a w skrzyniach pusto!" : "Wszystko działa, pije kawę";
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
                if (slot >= 0) coal = c.removeItem(slot, CARRY);
            } else if (task == Task.REFUEL && be instanceof GeneratorBlockEntity g) {
                coal = HopperBlockEntity.addItem(null, g, coal, null);
            }
            nextScan = 0;
            task = null;
        }

        private boolean walkTo(BlockPos p) {
            status = switch (task) {
                case REPAIR -> "Naprawia serwer";
                case FETCH -> "Idzie po węgiel";
                case REFUEL -> "Niesie węgiel do generatora";
                case INSPECT -> "Robi przegląd serwera";
            };
            Vec3 to = Vec3.atBottomCenterOf(p);
            if (to.subtract(position()).horizontalDistance() < 2.3 && Math.abs(to.y - getY()) < 3) {
                getNavigation().stop();
                return true;
            }
            if (getNavigation().isDone() && walking % 10 == 0) getNavigation().moveTo(to.x, to.y, to.z, 0.6);
            if (++walking > 600) { // utknal: przenosi sie obok
                walking = 0;
                for (BlockPos q : BlockPos.betweenClosed(p.offset(-2, -1, -2), p.offset(2, 1, 2))) {
                    if (level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), Direction.UP)
                            && level().getBlockState(q).getCollisionShape(level(), q).isEmpty()
                            && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()) {
                        teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                        break;
                    }
                }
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
        t.putInt("od_wyplaty", wage);
        t.put("praca", NbtUtils.writeBlockPos(work));
        if (!coal.isEmpty()) t.put("wegiel", coal.save(registryAccess()));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        wage = t.getInt("od_wyplaty");
        work = NbtUtils.readBlockPos(t, "praca").orElse(blockPosition());
        coal = ItemStack.parseOptional(registryAccess(), t.getCompound("wegiel"));
    }
}
