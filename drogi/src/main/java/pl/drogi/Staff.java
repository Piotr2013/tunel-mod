package pl.drogi;

import java.util.EnumSet;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Pracownik miejski. Zawod zalezy od miejsca, przy ktorym go zatrudniono. */
public class Staff extends PathfinderMob {
    public enum Role {
        CLERK("Kasjer"), PRINTER("Drukarz");

        final String label;

        Role(String label) {
            this.label = label;
        }

        @Nullable
        static Role of(BlockState s) {
            if (s.is(Drogi.COUNTER.get())) return CLERK;
            if (s.is(Drogi.PRESS.get())) return PRINTER;
            return null;
        }
    }

    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(Staff.class, EntityDataSerializers.INT);
    private static final String[] NAMES = {"Alicja", "Bartek", "Celina", "Dominik", "Emilia", "Filip", "Gosia", "Hubert", "Iza", "Jacek"};
    static final int RANGE = 12;
    BlockPos post = BlockPos.ZERO;

    public Staff(EntityType<? extends Staff> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 32);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ROLE, 0);
    }

    public Role role() {
        return Role.values()[Math.floorMod(entityData.get(ROLE), Role.values().length)];
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new StayAtWork());
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    /** Najblizsze miejsce pracy, w ktorym nikogo jeszcze nie ma. */
    @Nullable
    static BlockPos vacancy(Level level, BlockPos at) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -4, -RANGE), at.offset(RANGE, 4, RANGE))) {
            if (Role.of(level.getBlockState(p)) != null && (best == null || p.distSqr(at) < best.distSqr(at)) && at(level, p) == null) best = p.immutable();
        }
        return best;
    }

    @Nullable
    private static Staff at(Level level, BlockPos post) {
        for (Staff s : level.getEntitiesOfClass(Staff.class, new AABB(post).inflate(24))) if (s.isAlive() && s.post.equals(post)) return s;
        return null;
    }

    static boolean works(Level level, BlockPos post) {
        Staff s = at(level, post);
        return s != null && s.distanceToSqr(post.getCenter()) < 36;
    }

    @Nullable
    static Staff hire(Villager v, BlockPos post) {
        Role role = Role.of(v.level().getBlockState(post));
        if (role == null) return null;
        v.releasePoi(MemoryModuleType.HOME);
        v.releasePoi(MemoryModuleType.JOB_SITE);
        v.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);
        v.releasePoi(MemoryModuleType.MEETING_POINT);
        Staff s = v.convertTo(Drogi.STAFF.get(), false);
        if (s == null) return null;
        s.entityData.set(ROLE, role.ordinal());
        s.post = post.immutable();
        s.setCustomName(Component.literal(role.label + " " + NAMES[s.random.nextInt(NAMES.length)]));
        return s;
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (p.isSecondaryUseActive() && p.getMainHandItem().isEmpty()) {
            Drogi.say(p, getName().getString() + " odchodzi z pracy.");
            setCustomName(null);
            spawnAtLocation(Drogi.CONTRACT.get());
            convertTo(EntityType.VILLAGER, false);
        } else if (role() == Role.CLERK && level().getBlockState(post).is(Drogi.COUNTER.get())) {
            Bank.open(level(), post, p);
        } else {
            Drogi.say(p, getName().getString() + ": " + (Role.of(level().getBlockState(post)) == role() ? "Pracuję tutaj." : "Moje miejsce pracy zniknęło."));
        }
        return InteractionResult.SUCCESS;
    }

    private final class StayAtWork extends Goal {
        private int ticks;

        StayAtWork() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        private double dist() {
            return distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
        }

        @Override
        public boolean canUse() {
            ticks = 0;
            return Role.of(level().getBlockState(post)) != null && dist() > 9;
        }

        @Override
        public boolean canContinueToUse() {
            return dist() > 4;
        }

        @Override
        public void tick() {
            if (getNavigation().isDone()) getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.6);
            if (++ticks < 300) return;
            for (BlockPos q : BlockPos.betweenClosed(post.offset(-2, -1, -2), post.offset(2, 1, 2))) {
                if (level().getBlockState(q.below()).isFaceSturdy(level(), q.below(), Direction.UP)
                        && level().getBlockState(q).getCollisionShape(level(), q).isEmpty()
                        && level().getBlockState(q.above()).getCollisionShape(level(), q.above()).isEmpty()) {
                    teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                    break;
                }
            }
            ticks = 0;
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
        t.putInt("zawod", entityData.get(ROLE));
        t.put("praca", NbtUtils.writeBlockPos(post));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(ROLE, t.getInt("zawod"));
        post = NbtUtils.readBlockPos(t, "praca").orElse(BlockPos.ZERO);
    }
}
