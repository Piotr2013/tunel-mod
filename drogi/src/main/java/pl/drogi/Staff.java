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
        CLERK("Kasjer"), PRINTER("Drukarz"), GUARD("Ochroniarz"), THIEF("Złodziej"), JAILED("Aresztowany"),
        SELLER("Sprzedawca"), DEALER("Sprzedawca aut"), MECHANIC("Mechanik"),
        DOCTOR("Lekarz"), INJURED("Poszkodowany"), PATIENT("Pacjent"), POSTAL("Pocztowiec"), TEACHER("Nauczyciel"), COOK("Kucharz"), OFFICIAL("Urzędnik"), RACER("Rajdowiec"), TAXI("Taksówkarz"), JUDGE("Sędzia");

        final String label;

        Role(String label) {
            this.label = label;
        }

        @Nullable
        static Role of(BlockState s) {
            if (s.is(Drogi.COUNTER.get())) return CLERK;
            if (s.is(Drogi.PRESS.get())) return PRINTER;
            if (s.is(Drogi.VAULT.get())) return GUARD;
            if (s.is(Drogi.HOSPITAL.get())) return DOCTOR;
            if (s.is(Drogi.SHOP.get())) return SELLER;
            if (s.is(Drogi.POST.get())) return POSTAL;
            if (s.is(Drogi.SCHOOL.get())) return TEACHER;
            if (s.is(Drogi.TOWN_HALL.get())) return OFFICIAL;
            if (s.is(Drogi.COURT.get())) return JUDGE;
            if (s.is(Drogi.RESTAURANT.get())) return COOK;
            if (s.is(Drogi.DEALER.get())) return DEALER;
            if (s.is(Drogi.GARAGE.get())) return MECHANIC;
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
        for (Staff s : level.getEntitiesOfClass(Staff.class, new AABB(post).inflate(24))) if (s.isAlive() && s.post.equals(post) && Wages.of(s.role()) > 0) return s;
        return null;
    }

    /** Pracownik wraca na miejsce i patrzy przed siebie. */
    static void attention(Level level, BlockPos post) {
        Staff s = at(level, post);
        if (s != null) placeAt(s, post);
    }

    static boolean works(Level level, BlockPos post) {
        Staff s = at(level, post);
        return s != null && !s.strike() && s.distanceToSqr(post.getCenter()) < 36;
    }

    @Nullable
    static Staff hire(Villager v, BlockPos post) {
        Role role = Role.of(v.level().getBlockState(post));
        if (role == null) return null;
        boolean graduate = v.getPersistentData().getBoolean(SchoolBlockEntity.GRADUATE);
        v.releasePoi(MemoryModuleType.HOME);
        v.releasePoi(MemoryModuleType.JOB_SITE);
        v.releasePoi(MemoryModuleType.POTENTIAL_JOB_SITE);
        v.releasePoi(MemoryModuleType.MEETING_POINT);
        Staff s = v.convertTo(Drogi.STAFF.get(), false);
        if (s == null) return null;
        s.become(role, post);
        if (role == Role.JUDGE) placeAt(s, post);
        if (graduate) s.getPersistentData().putBoolean(SchoolBlockEntity.GRADUATE, true);
        return s;
    }

    void become(Role role, BlockPos post) {
        entityData.set(ROLE, role.ordinal());
        this.post = post.immutable();
        setCustomName(Component.literal(role.label + (role == Role.THIEF || role == Role.JAILED || role == Role.INJURED || role == Role.PATIENT || role == Role.RACER || role == Role.TAXI ? "" : " " + NAMES[random.nextInt(NAMES.length)])));
        boolean gun = role == Role.GUARD || role == Role.THIEF;
        setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, gun ? new net.minecraft.world.item.ItemStack(Drogi.GUN.get()) : net.minecraft.world.item.ItemStack.EMPTY);
        setDropChance(net.minecraft.world.entity.EquipmentSlot.MAINHAND, 0);
        sentence = 0;
        care = 0;
        wage = 0;
        advance = true;
    }

    /** Ile tickow minelo od wyplaty. */
    int wage;
    /** Pierwsza wyplate bierze od razu, gdy tylko lezy w skrzyni. */
    private boolean advance = true;

    boolean strike() {
        return wage > Wages.DAY * (getPersistentData().getBoolean(SchoolBlockEntity.GRADUATE) ? 2 : 1); // absolwent jest cierpliwszy
    }

    static boolean striking(Level level, BlockPos post) {
        Staff s = at(level, post);
        return s != null && s.strike();
    }

    private String missing() {
        int due = Wages.of(role());
        return due == 0 || Wages.ready(this, post, due) ? "" : " §eNie widzę " + due + " zł w skrzyni do 8 bloków od miejsca pracy. Możesz wskazać skrzynię różdżką wypłat.";
    }

    private void payday() {
        int due = Wages.of(role());
        if (due == 0 || ++wage < Wages.DAY && !advance || wage % 100 != 0) return;
        if (Wages.pay(this, post, due)) {
            wage = 0;
            advance = false;
            Wages.remind(level(), post, "§a" + getName().getString() + " wziął wypłatę: " + due + " zł.");
        } else if (wage < Wages.DAY) return;
        else if (strike() && (wage - Wages.DAY) % 6000 < 100 && wage % 100 == 0) {
            Wages.remind(level(), post, "§e" + getName().getString() + " strajkuje! §fWłóż " + due + " zł do skrzyni do 8 bloków od miejsca pracy.");
        }
    }

    /** Dane mieszkanca sprzed wypadku. */
    @Nullable CompoundTag before;
    private int care;

    /** Poszkodowany lezy i czeka, a pacjent zdrowieje w szpitalu. */
    @Override
    public void tick() {
        super.tick();
        Role r = role();
        if (r == Role.INJURED) setPose(isPassenger() ? net.minecraft.world.entity.Pose.STANDING : net.minecraft.world.entity.Pose.SLEEPING);
        if (level().isClientSide || r != Role.INJURED && r != Role.PATIENT) return;
        setNoAi(true);
        care++;
        if (r == Role.INJURED && care > 12000 && !isPassenger()) Incidents.release(this, null);
        if (r == Role.PATIENT && care > (works(level(), post) ? 1200 : 3600)) Incidents.release(this, post);
    }

    private static final int SENTENCE = 6000;
    private int sentence;

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 100 == 0) heal(1);
        payday();
        if (role() == Role.JAILED && ++sentence > SENTENCE) {
            setCustomName(null);
            convertTo(EntityType.VILLAGER, false); // po odsiadce wraca do uczciwego zycia
        } else if ((role() == Role.THIEF || role() == Role.RACER || role() == Role.TAXI) && !isPassenger() && tickCount > 6000) {
            discard();
        } else if (tickCount % 20 == 0 && (role() == Role.GUARD || role() == Role.THIEF)) {
            shoot();
        }
    }

    private void shoot() {
        if (strike()) return;
        Role enemy = role() == Role.GUARD ? Role.THIEF : Role.GUARD;
        for (Staff s : level().getEntitiesOfClass(Staff.class, getBoundingBox().inflate(14), x -> x.role() == enemy && !x.isPassenger())) {
            if (!hasLineOfSight(s)) continue;
            getLookControl().setLookAt(s);
            GunItem.npc(this, s, enemy == Role.THIEF ? 3 : Math.min(2, s.getHealth() - 1)); // ochroniarz nigdy nie ginie
            return;
        }
        if (role() == Role.GUARD && level().getBlockEntity(post) instanceof VaultBlockEntity v && v.robber != null && hasLineOfSight(v.robber)) {
            GunItem.npc(this, v.robber, 3);
        }
    }

    @Override
    public boolean hurt(DamageSource by, float amount) {
        if (role() == Role.INJURED || role() == Role.PATIENT) return false;
        if (!level().isClientSide && role() == Role.THIEF && amount >= getHealth()) {
            if (by.getEntity() instanceof Player p) {
                Money.give(p, 50);
                Drogi.say(p, "§aZłapany! §fDostajesz 50 zł nagrody.");
            }
            Robbery.jail(this);
            return true;
        }
        return super.hurt(by, amount);
    }

    static void placeAt(net.minecraft.world.entity.LivingEntity e, BlockPos post) {
        Level level = e.level();
        if (e instanceof Staff s && s.role() == Role.JUDGE && CourtBlockEntity.chair(level, post) instanceof BlockPos q) {
            float yaw = level.getBlockState(post).getValue(CityBlock.FACING).toYRot();
            e.moveTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5, yaw, 0);
            e.setYBodyRot(yaw);
            e.setYHeadRot(yaw);
            return;
        }
        for (BlockPos q : BlockPos.betweenClosed(post.offset(-2, -1, -2), post.offset(2, 1, 2))) {
            if (level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP) && level.getBlockState(q).getCollisionShape(level, q).isEmpty()
                    && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty()) {
                e.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
                return;
            }
        }
        e.teleportTo(post.getX() + 0.5, post.getY() + 1, post.getZ() + 0.5);
    }

    @Override
    protected InteractionResult mobInteract(Player p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (role() == Role.INJURED) {
            if (p.getMainHandItem().is(Drogi.MEDKIT.get())) ServiceItem.heal(this, p, p.getMainHandItem());
            else Drogi.say(p, "Poszkodowany: Ała... §fPotrzebna karetka albo apteczka.");
        } else if (role() == Role.PATIENT) {
            Drogi.say(p, "Pacjent: Już mi lepiej, dziękuję!");
        } else if (role() == Role.THIEF || role() == Role.JAILED) {
            Drogi.say(p, role() == Role.THIEF ? "Złodziej: Nic nie widziałeś!" : "Aresztowany: Jeszcze " + (SENTENCE - sentence) / 1200 + " min odsiadki...");
        } else if (p.isSecondaryUseActive() && p.getMainHandItem().isEmpty()) {
            Drogi.say(p, getName().getString() + " odchodzi z pracy.");
            setCustomName(null);
            spawnAtLocation(Drogi.CONTRACT.get());
            convertTo(EntityType.VILLAGER, false);
        } else if (strike()) {
            Drogi.say(p, "§e" + getName().getString() + ": Strajk! §fCzekam na " + Wages.of(role()) + " zł w skrzyni obok.");
        } else if ((role() == Role.CLERK || role() == Role.SELLER || role() == Role.DEALER || role() == Role.MECHANIC || role() == Role.COOK || role() == Role.TEACHER || role() == Role.OFFICIAL) && !missing().isEmpty() && p.isSecondaryUseActive()) {
            Drogi.say(p, getName().getString() + ":" + missing());
        } else if (role() == Role.CLERK && level().getBlockState(post).is(Drogi.COUNTER.get())) {
            Bank.open(level(), post, p);
        } else if (role() == Role.POSTAL && missing().isEmpty() && level().getBlockEntity(post) instanceof PostBlockEntity office) {
            office.open(p);
        } else if (role() == Role.RACER) {
            Drogi.say(p, "Rajdowiec: Nie wiem, o czym mówisz. Jaki wyścig?");
        } else if (role() == Role.OFFICIAL && level().getBlockEntity(post) instanceof TownHallBlockEntity hall) {
            hall.open(p);
        } else if (role() == Role.JUDGE && level().getBlockEntity(post) instanceof CourtBlockEntity court) {
            court.open(p);
        } else if (role() == Role.TEACHER && level().getBlockEntity(post) instanceof SchoolBlockEntity school) {
            school.open(p);
        } else if (level().getBlockEntity(post) instanceof ShopBlockEntity shop && Role.of(level().getBlockState(post)) == role()) {
            shop.open(p);
        } else {
            Drogi.say(p, getName().getString() + ": " + (Role.of(level().getBlockState(post)) == role() ? "Pracuję tutaj. Wypłata: " + Wages.of(role()) + " zł za " + Math.max(1, (Wages.DAY - wage) / 1200) + " min." + missing() : "Moje miejsce pracy zniknęło."));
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
            if (role() == Role.THIEF) return Targets.is(level().getBlockState(post)) && dist() > 9;
            if (role() == Role.JAILED) return level().getBlockState(post).is(Drogi.STATION.get()) && dist() > 9;
            return Role.of(level().getBlockState(post)) == role() && dist() > 9;
        }

        @Override
        public boolean canContinueToUse() {
            return dist() > 4;
        }

        @Override
        public void tick() {
            if (getNavigation().isDone()) getNavigation().moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5, 0.6);
            if (++ticks < 300) return;
            placeAt(Staff.this, post);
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
        t.putInt("odsiadka", sentence);
        t.putInt("leczenie", care);
        if (before != null) t.put("przed_wypadkiem", before);
        t.putInt("od_wyplaty", wage);
        t.putBoolean("wzial_wyplate", !advance);
        t.put("praca", NbtUtils.writeBlockPos(post));
    }

    @Override
    public void readAdditionalSaveData(CompoundTag t) {
        super.readAdditionalSaveData(t);
        entityData.set(ROLE, t.getInt("zawod"));
        sentence = t.getInt("odsiadka");
        care = t.getInt("leczenie");
        before = t.contains("przed_wypadkiem") ? t.getCompound("przed_wypadkiem") : null;
        wage = t.getInt("od_wyplaty");
        advance = !t.getBoolean("wzial_wyplate");
        post = NbtUtils.readBlockPos(t, "praca").orElse(BlockPos.ZERO);
    }
}
