package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.util.Mth;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Auto, ciezarowka albo radiowoz. Prowadzi gracz (u siebie) albo villager (serwer). */
public class Vehicle extends VehicleEntity {
    private static final EntityDataAccessor<Integer> COLOR = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> SIREN = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> FUEL = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TUNE = SynchedEntityData.defineId(Vehicle.class, EntityDataSerializers.INT);
    public static final int KMH = 72;

    public final Kind kind;
    final SimpleContainer trunk;
    final List<BlockPos> route = new ArrayList<>();
    int stop;
    double speed;
    /** Srednia predkosc zmierzona na serwerze. */
    double measured;
    int wanted;
    /** Gracz, ktory prowadzil w czasie poscigu. */
    @Nullable java.util.UUID culprit;
    /** Rachunki kierowcy, ktore pokryje skrzynia wyplat. */
    int tolls;
    int fuelCost;
    boolean unpaid;
    /** Gotowka w furgonetce bankowej. */
    int cash;
    /** Napad: 0 brak, 1 dojazd, 2 rabunek, 3 powrot do auta, 4 ucieczka. */
    int heist;
    /** Predkosc pionowa samolotu albo helikoptera. */
    double lift;
    /** Obrot smigla i przechyly, tylko do rysowania. */
    public float rotor, rotorSpeed, tilt, roll;
    /** 1 = w gore, -1 = w dol. Klawisze czyta klient. */
    public static java.util.function.ToIntFunction<Player> climbKeys = p -> 0;
    private final Pilot pilot = new Pilot(this);
    @Nullable Race race;
    @Nullable Taxi taxi;
    @Nullable BlockPos vault;
    @Nullable Vehicle prey;
    @Nullable Staff accomplice;
    /** Lup gracza, ktory zabierze policja. */
    int loot;
    int hits;
    /** Miejsce postoju sluzb. */
    @Nullable BlockPos home;
    private int hitPause;
    /** Auto mieszkanca: jezdzi po okolicy, czasem do mechanika. */
    boolean civil;
    @Nullable BlockPos garage;
    /** Przestrzelone opony. */
    int slow;
    private double used;
    private int limit = LimitSignBlock.DEFAULT;
    private int limitTick = -100;
    String crime = "";
    public float wheels;
    private Vec3 lastPos;
    private float turned;
    private int lerpSteps;
    private double lx, ly, lz, lyaw;
    private final DriverAI ai = new DriverAI(this);

    public Vehicle(EntityType<? extends Vehicle> type, Level level, Kind kind) {
        super(type, level);
        this.kind = kind;
        this.trunk = new SimpleContainer(kind.slots);
        this.blocksBuilding = true;
        setFuel(tank());
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(COLOR, 0xC83232);
        b.define(SIREN, false);
        b.define(TUNE, 0);
        b.define(FUEL, 1500);
    }

    /** Czy to rajdowiec NPC w trakcie wyscigu. */
    boolean racing() {
        return race != null && mobDriver() instanceof Staff;
    }

    /** Bity: 0-1 silnik, 2 opony, 3 bak. */
    int tune() {
        return entityData.get(TUNE);
    }

    void setTune(int n) {
        entityData.set(TUNE, n);
    }

    /** Prywatne auto mieszkanca, wiadome tez u gracza. */
    public boolean isCivil() {
        return (tune() & 16) != 0;
    }

    int engine() {
        return tune() & 3;
    }

    boolean tires() {
        return (tune() & 4) != 0;
    }

    boolean bigTank() {
        return (tune() & 8) != 0;
    }

    double maxSpeed() {
        return kind.speed * (1 + 0.1 * engine());
    }

    int tank() {
        return bigTank() ? kind.tank * 3 / 2 : kind.tank;
    }

    private double offroad() {
        return kind == Kind.SUV ? tires() ? 0.85 : 0.7 : tires() ? 0.6 : 0.35;
    }

    public int color() {
        return entityData.get(COLOR);
    }

    public void setColor(int rgb) {
        entityData.set(COLOR, rgb & 0xFFFFFF);
    }

    public int fuel() {
        return entityData.get(FUEL);
    }

    void setFuel(int n) {
        entityData.set(FUEL, Mth.clamp(n, 0, tank()));
    }

    boolean waiting() {
        return ai.waiting();
    }

    String status() {
        if (kind.air()) return pilotStatus();
        return ai.status;
    }

    /** Ograniczenie w tym miejscu, sprawdzane co 2 sekundy. */
    int limit() {
        if (tickCount - limitTick >= 40) {
            limitTick = tickCount;
            limit = LimitSignBlock.limitAt(level(), blockPosition());
        }
        return limit;
    }

    public boolean siren() {
        return entityData.get(SIREN);
    }

    void setSiren(boolean on) {
        entityData.set(SIREN, on);
    }

    @Override
    protected Item getDropItem() {
        return kind.item();
    }

    @Override
    public float maxUpStep() {
        return 1.0F;
    }

    @Override
    public boolean isPickable() {
        return !isRemoved();
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(3);
    }

    // ---- jazda ----

    @Nullable
    @Override
    public LivingEntity getControllingPassenger() {
        return getFirstPassenger() instanceof Player p && chauffeur() == null ? p : null;
    }

    @Nullable
    public Mob mobDriver() {
        return getFirstPassenger() instanceof Mob m ? m : chauffeur();
    }

    /** Kierowca, ktoremu gracz nie zabierze kierownicy. Gra zawsze sadza gracza na pierwszym miejscu listy. */
    @Nullable
    private Mob chauffeur() {
        for (Entity e : getPassengers()) {
            if (kind == Kind.BUS && e instanceof Mob m) return m;
            if (kind.helicopter() && e instanceof net.minecraft.world.entity.npc.Villager w) return w;
            if (e instanceof Staff s && (s.role() == Staff.Role.TAXI || s.role() == Staff.Role.RACER || s.role() == Staff.Role.THIEF)) return s;
        }
        return null;
    }

    private int seat(Entity e) {
        List<Entity> all = new ArrayList<>(getPassengers());
        Mob driver = chauffeur();
        if (driver != null && all.remove(driver)) all.addFirst(driver);
        return Math.max(0, all.indexOf(e));
    }

    Vec3 forward() {
        float r = getYRot() * Mth.DEG_TO_RAD;
        return new Vec3(-Mth.sin(r), 0, Mth.cos(r));
    }

    int kmh() {
        return (int) Math.round(measured * KMH);
    }

    @Override
    public void tick() {
        if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
        if (getDamage() > 0) setDamage(getDamage() - 1);
        super.tick();
        Vec3 before = position();
        float yawBefore = getYRot();
        lerp();
        if (isControlledByLocalInstance()) {
            if (kind.air()) air();
            else if (getControllingPassenger() instanceof Player p) steer(p);
            else if (!level().isClientSide && mobDriver() != null) ai.tick();
            else speed *= 0.8;
            if (Math.abs(speed) < 0.003) speed = 0;
            double vy = onGround() ? -0.1 : Math.max(-1.5, getDeltaMovement().y - 0.08);
            if (kind.air()) vy = onGround() && lift <= 0 ? -0.08 : lift;
            else if (isInWater()) {
                vy = -0.05;
                speed *= 0.8;
            }
            if (slow > 0 && speed > maxSpeed() * 0.5) speed = maxSpeed() * 0.5;
            Vec3 f = forward();
            setDeltaMovement(f.x * speed, vy, f.z * speed);
            move(MoverType.SELF, getDeltaMovement());
            if (horizontalCollision) speed *= 0.3;
            if (kind.air() && (verticalCollision && lift > 0 || onGround() && lift < 0)) lift = 0;
            resetFallDistance();
        } else {
            setDeltaMovement(Vec3.ZERO);
        }
        turned = Mth.wrapDegrees(getYRot() - yawBefore);
        Vec3 moved = position().subtract(before);
        wheels += (float) moved.dot(forward());
        if (level().isClientSide && kind.air()) spin(moved);
        if (level().isClientSide) hud();
        else serverTick();
    }

    String pilotStatus() {
        return pilot.status;
    }

    private void air() {
        if (getControllingPassenger() instanceof Player p) fly(p.zza, p.xxa, climbKeys.applyAsInt(p));
        else if (!level().isClientSide && mobDriver() != null && kind.helicopter()) pilot.tick();
        else { // bez pilota powoli opada
            speed *= 0.96;
            lift += Mth.clamp((onGround() ? 0 : -0.18) - lift, -0.02, 0.02);
        }
    }

    /** Sterowanie gracza: gaz, skret i wznoszenie. Samolot musi sie rozpedzic, a helikopter unosi sie w miejscu. */
    void fly(float gas, float turn, int up) {
        boolean empty = fuel() == 0;
        double max = empty ? 0.2 : maxSpeed();
        if (kind == Kind.PLANE) {
            if (gas > 0 && !empty) speed = Math.min(max, speed + 0.016);
            else if (gas < 0) speed = Math.max(onGround() ? -0.1 : 0.45, speed - 0.025);
            else speed *= onGround() ? 0.97 : 0.997;
            boolean fast = speed > 0.6;
            double want = fast ? up * 0.42 * Math.min(1, speed / 1.2) : onGround() ? 0 : -0.3; // za wolno: spada
            if (empty && !onGround()) want = Math.min(want, -0.12);
            lift += Mth.clamp(want - lift, -0.025, 0.025);
            setYRot(getYRot() - turn * (float) Mth.clamp(speed * 3, 0, 2.6));
            return;
        }
        double want = onGround() && up <= 0 ? 0 : gas * max;
        speed += Mth.clamp(want - speed, -0.03, 0.025);
        double climb = empty ? -0.15 : up * 0.4;
        lift += Mth.clamp(climb - lift, -0.03, 0.03);
        setYRot(getYRot() - turn * (onGround() ? 1 : 3.6F));
    }

    private void spin(Vec3 moved) {
        boolean on = getControllingPassenger() instanceof Player || siren();
        rotorSpeed += ((on ? 1 : 0) - rotorSpeed) * 0.05F;
        rotor += rotorSpeed * (kind == Kind.PLANE ? 1.3F : 0.9F);
        double ahead = moved.dot(forward());
        float wantTilt = kind == Kind.PLANE ? (float) Mth.clamp(-moved.y * 45, -25, 25) : onGround() ? 0 : (float) Mth.clamp(ahead * 16, -14, 18);
        tilt += (wantTilt - tilt) * 0.15F;
        roll += (Mth.clamp(turned * (kind == Kind.PLANE ? 9 : 3), -32, 32) * (onGround() ? 0 : 1) - roll) * 0.12F;
        if (rotorSpeed > 0.3 && tickCount % (kind == Kind.PLANE ? 3 : 4) == 0) level().playLocalSound(getX(), getY(), getZ(), kind == Kind.PLANE ? net.minecraft.sounds.SoundEvents.NOTE_BLOCK_DIDGERIDOO.value() : net.minecraft.sounds.SoundEvents.ENDER_DRAGON_FLAP,
                net.minecraft.sounds.SoundSource.NEUTRAL, 0.35F * rotorSpeed, kind == Kind.PLANE ? 0.6F + (float) speed * 0.25F : 1.7F, false);
    }

    /** Bez tego serwer wyrzuca graczy "za latanie". */
    @Override
    public boolean isNoGravity() {
        return kind.air() || super.isNoGravity();
    }

    private void steer(Player p) {
        double max = fuel() == 0 ? 0.08 : maxSpeed() * (onRoad() ? 1 : offroad()); // na pustym baku ledwo sie toczy
        if (p.zza > 0) speed = speed < 0 ? speed + 0.06 : speed < max ? Math.min(max, speed + 0.022) : speed;
        else if (p.zza < 0) speed = speed > 0 ? speed - 0.06 : Math.max(-0.22, speed - 0.015);
        else speed *= 0.97;
        if (speed > max) speed += (max - speed) * 0.2;
        setYRot(getYRot() - p.xxa * 4.5F * (float) Mth.clamp(speed / 0.3, -1, 1));
    }

    boolean onRoad() {
        BlockPos below = BlockPos.containing(getX(), getY() - 0.3, getZ());
        return level().getBlockState(below).is(Drogi.ROAD);
    }

    private void hud() {
        if (tickCount % 4 == 0 && isControlledByLocalInstance() && getControllingPassenger() instanceof Player p) {
            p.displayClientMessage(Component.literal(Math.round(Math.abs(speed) * KMH) + " km/h  |  paliwo " + fuel() * 100 / tank() + "%" + (kind.air() ? "  |  wysokość " + Math.max(0, (int) getY() - Pilot.top(level(), Mth.floor(getX()), Mth.floor(getZ()))) : "") + (fuel() == 0 ? " §c- zatankuj!" : "")), true);
        }
    }

    private void serverTick() {
        Vec3 now = position();
        double d = lastPos == null ? 0 : now.subtract(lastPos).horizontalDistance();
        lastPos = now;
        measured += (Math.min(d, 3) - measured) * 0.15;
        if (!kind.ownColors() && !civil && !kind.air() || mobDriver() == null) used += Math.min(d, 3); // policja tankuje na koszt panstwa
        if (used >= 1) {
            setFuel(fuel() - (int) used);
            used -= (int) used;
        }
        if (tickCount % 2 == 0 && wanted <= 0 && !kind.service() && !kind.air() && getControllingPassenger() instanceof Player) {
            String crime = Signs.offence(this);
            if (crime != null && !level().getEntitiesOfClass(Vehicle.class, getBoundingBox().inflate(64, 24, 64), o -> o.kind == Kind.POLICE && o.mobDriver() != null).isEmpty()) Police.report(this, crime);
        }
        if (hitPause > 0) hitPause--;
        else if (measured > 0.35 && getControllingPassenger() instanceof Player driver) {
            for (var w : level().getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, getBoundingBox().inflate(0.25), w -> !w.isPassenger() && !w.isBaby() && w.isAlive())) {
                Incidents.hit(w, this, driver);
                hitPause = 40;
                break;
            }
        }
        if (civil && !isCivil()) setTune(tune() | 16);
        if (slow > 0) slow--;
        if (!kind.service() && measured > 0.05 && level().getBlockState(blockPosition()).getBlock() instanceof SecurityBlock b
                && b.kind == SecurityBlock.Kind.SPIKES && level().getBlockState(blockPosition()).getValue(SecurityBlock.ACTIVE)) {
            if (slow == 0) level().playSound(null, this, net.minecraft.sounds.SoundEvents.FIREWORK_ROCKET_BLAST, net.minecraft.sounds.SoundSource.NEUTRAL, 1, 0.6F);
            slow = 200; // przebite opony
        }
        if (heist == 0 && race == null && taxi == null && mobDriver() instanceof Staff t && (t.role() == Staff.Role.TAXI || t.role() == Staff.Role.THIEF || t.role() == Staff.Role.RACER)) {
            Robbery.vanish(this); // napad przerwany wylaczeniem serwera
            return;
        }
        if (wanted > 0 && getControllingPassenger() instanceof Player w) culprit = w.getUUID();
        if (wanted > 0 && --wanted == 0) Police.escaped(this);
        if (!kind.air() && getControllingPassenger() instanceof Player p) gates(p);
        if (kind.air() && getControllingPassenger() instanceof Player p) {
            Pilot.assist(this, p);
            setSiren(true);
        } else if (mobDriver() == null) setSiren(false);
    }

    /** Bramy garazowe otwieraja sie same, a platna bramke mozna (nielegalnie) staranowac. */
    private void gates(Player p) {
        Vec3 f = forward();
        for (int i = 1; i <= 4; i++) {
            BlockPos at = BlockPos.containing(getX() + f.x * i, getY() + 0.5, getZ() + f.z * i);
            BlockState s = level().getBlockState(at);
            if (s.getBlock() instanceof GarageDoorBlock && !s.getValue(GarageDoorBlock.OPEN)) GarageDoorBlock.openFor(level(), at, 40);
            if (kind == Kind.VAN && s.getBlock() instanceof GateArmBlock && !s.getValue(GateArmBlock.OPEN)) {
                BlockPos post = GateArmBlock.post(level(), at);
                if (post != null) GatePostBlock.openFor(level(), post, 40); // furgonetka banku nie placi
                return;
            }
            if (i <= 2 && measured > 0.3 && s.getBlock() instanceof GateArmBlock && !s.getValue(GateArmBlock.OPEN)) {
                BlockPos post = GateArmBlock.post(level(), at);
                if (post != null && level().getBlockEntity(post) instanceof TollBlockEntity be && !be.isOwner(p)) {
                    GatePostBlock.openFor(level(), post, 40);
                    Police.report(this, "staranowanie bramki");
                }
            }
        }
    }

    @Override
    public void lerpTo(double x, double y, double z, float yaw, float pitch, int steps) {
        lx = x;
        ly = y;
        lz = z;
        lyaw = yaw;
        lerpSteps = 4;
    }

    private void lerp() {
        if (isControlledByLocalInstance()) {
            lerpSteps = 0;
            syncPacketPositionCodec(getX(), getY(), getZ());
        }
        if (lerpSteps > 0) {
            lerpPositionAndRotationStep(lerpSteps, lx, ly, lz, lyaw, 0);
            lerpSteps--;
        }
    }

    // ---- pasazerowie ----

    @Override
    protected boolean canAddPassenger(Entity e) {
        return getPassengers().size() < kind.seats;
    }

    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity e, EntityDimensions d, float scale) {
        int i = seat(e);
        if (kind.air()) return new Vec3(i % 2 == 0 ? 0.4 : -0.4, e instanceof Player ? 0.75 : 0.5, kind == Kind.PLANE ? 0.7 - i / 2 * 1.1 : 1.0 - i / 2 * 1.05).yRot(-getYRot() * Mth.DEG_TO_RAD);
        double side = kind == Kind.BUS && i > 0 ? i % 2 == 0 ? 0.72 : -0.72 : i % 2 == 0 ? 0.42 : -0.42;
        double front = kind == Kind.BUS ? i == 0 ? 2.05 : 0.95 - (i - 1) / 2 * 1.05 : kind == Kind.TRUCK || kind == Kind.FIRETRUCK ? 1.45 : kind == Kind.AMBULANCE && i > 0 ? -0.6 : kind == Kind.VAN || kind == Kind.AMBULANCE ? 0.85 : i < 2 ? 0.15 : -0.75;
        double up = kind == Kind.BUS ? 0.85 : kind == Kind.TRUCK || kind == Kind.FIRETRUCK ? 0.9 : kind == Kind.VAN || kind == Kind.AMBULANCE ? 0.65 : kind == Kind.SUV ? 0.62 : 0.38;
        if (!(e instanceof Player)) up -= kind == Kind.BUS ? 0.35 : kind == Kind.TRUCK || kind == Kind.FIRETRUCK ? 0.4 : kind == Kind.VAN || kind == Kind.AMBULANCE ? 0.5 : 0.63; // villager nie zgina nog, wiec siedzi nizej
        return new Vec3(side, up, front).yRot(-getYRot() * Mth.DEG_TO_RAD);
    }

    @Override
    protected void positionRider(Entity e, MoveFunction move) {
        super.positionRider(e, move);
        if (e instanceof Player) {
            e.setYRot(e.getYRot() + turned);
            e.setYHeadRot(e.getYHeadRot() + turned);
        } else {
            e.setYRot(getYRot());
            e.setYHeadRot(getYRot());
        }
        if (e instanceof LivingEntity l) l.yBodyRot = getYRot();
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity e) {
        Vec3 f = forward();
        for (int side = 1; side >= -1; side -= 2) {
            Vec3 p = position().add(f.z * 1.9 * side, 0.1, -f.x * 1.9 * side);
            if (level().noCollision(e, e.getDimensions(e.getPose()).makeBoundingBox(p))) return p;
        }
        return super.getDismountLocationForPassenger(e);
    }

    @Override
    protected void removePassenger(Entity e) {
        super.removePassenger(e);
        if (e instanceof Mob m) m.setNoAi(false);
        if (!level().isClientSide && kind.air() && e instanceof Player p && !onGround() && !isRemoved()) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 600));
            Drogi.say(p, "§bSpadochron otwarty! §fSpadasz powoli.");
        }
    }

    boolean hire(Mob m) {
        if (!getPassengers().isEmpty() || !m.startRiding(this, true)) return false;
        m.setNoAi(true); // kierowca siedzi i nie probuje nigdzie isc
        m.setPersistenceRequired();
        if ((kind.service() || kind == Kind.MAIL || kind == Kind.BUS || kind.air()) && home == null) home = blockPosition();
        return true;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand) {
        ItemStack held = p.getItemInHand(hand);
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (held.getItem() instanceof LicenseItem) return LicenseItem.use(held, this, p);
        if (held.getItem() instanceof PoliceBadgeItem) return PoliceBadgeItem.use(held, this, p);
        if (held.getItem() instanceof ScheduleItem) return ScheduleItem.use(held, this, p);
        if (p.isSecondaryUseActive()) {
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> kind.slots == 54 ? ChestMenu.sixRows(id, inv, trunk)
                    : ChestMenu.threeRows(id, inv, trunk), getDisplayName()));
            return InteractionResult.CONSUME;
        }
        if (held.getItem() instanceof DyeItem dye && !kind.ownColors()) {
            setColor(dye.getDyeColor().getTextureDiffuseColor());
            held.consume(1, p);
            return InteractionResult.CONSUME;
        }
        if (kind == Kind.BUS && mobDriver() != null) {
            if (getPassengers().size() >= kind.seats) {
                Drogi.say(p, "§eAutobus jest pełny.");
                return InteractionResult.CONSUME;
            }
            if (!p.hasInfiniteMaterials() && !Money.pay(p, BusStopBlockEntity.TICKET)) {
                Drogi.say(p, "§cBilet kosztuje " + BusStopBlockEntity.TICKET + " zł.");
                return InteractionResult.CONSUME;
            }
            if (!p.hasInfiniteMaterials()) Money.stacks(BusStopBlockEntity.TICKET).forEach(trunk::addItem);
            Drogi.say(p, "§aZapraszam! §f" + status() + ". Wysiadasz, wciskając Shift.");
        }
        if (kind.air() && getPassengers().isEmpty()) Drogi.say(p, kind == Kind.PLANE ? "§bSamolot: §fW = gaz, S = hamulec, A i D = skręt. Rozpędź się na pasie, potem Spacja = w górę, Ctrl = w dół."
                : "§bHelikopter: §fSpacja = w górę, Ctrl = w dół, W i S = przód i tył, A i D = obrót." + (kind == Kind.FIRE_HELI ? " Przeleć nad ogniem, a woda zrzuci się sama." : kind == Kind.MED_HELI ? " Wyląduj obok rannego, a potem przy szpitalu." : kind == Kind.BANK_HELI ? " Wyląduj przy fabryce pieniędzy, a potem przy banku albo punkcie przeładunku." : ""));
        return p.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
    }

    // ---- zapis ----

    @Override
    public void destroy(Item drop) {
        kill();
        if (level().getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOENTITYDROPS)) spawnAtLocation(VehicleItem.with(kind, color(), tune() & 15, fuel()));
    }

    @Override
    public void remove(RemovalReason r) {
        if (!level().isClientSide && r.shouldDestroy()) {
            Containers.dropContents(level(), this, trunk);
            Money.stacks(cash).forEach(this::spawnAtLocation);
            cash = 0;
        }
        super.remove(r);
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        t.putInt("kolor", color());
        t.put("bagaznik", saveTrunk());
        t.put("trasa", new LongArrayTag(route.stream().mapToLong(BlockPos::asLong).toArray()));
        t.putInt("przystanek", stop);
        t.putInt("tuning", tune());
        t.putBoolean("mieszkanca", civil);
        if (home != null) t.putLong("baza", home.asLong());
        t.putInt("paliwo", fuel());
        t.putInt("gotowka", cash);
        t.putInt("rachunek_przejazdy", tolls);
        t.putInt("rachunek_paliwo", fuelCost);
        t.putBoolean("czeka_na_wyplate", unpaid);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        setTune(t.getInt("tuning"));
        civil = t.getBoolean("mieszkanca");
        home = t.contains("baza") ? BlockPos.of(t.getLong("baza")) : null;
        if (t.contains("kolor")) setColor(t.getInt("kolor"));
        net.minecraft.core.NonNullList<ItemStack> items = net.minecraft.core.NonNullList.withSize(kind.slots, ItemStack.EMPTY);
        net.minecraft.world.ContainerHelper.loadAllItems(t.getCompound("bagaznik"), items, registryAccess());
        for (int i = 0; i < items.size(); i++) trunk.setItem(i, items.get(i));
        route.clear();
        if (t.contains("trasa", Tag.TAG_LONG_ARRAY)) for (long l : t.getLongArray("trasa")) route.add(BlockPos.of(l));
        stop = t.getInt("przystanek");
        setFuel(t.contains("paliwo") ? t.getInt("paliwo") : tank());
        cash = t.getInt("gotowka");
        tolls = t.getInt("rachunek_przejazdy");
        fuelCost = t.getInt("rachunek_paliwo");
        unpaid = t.getBoolean("czeka_na_wyplate");
    }

    private CompoundTag saveTrunk() {
        return net.minecraft.world.ContainerHelper.saveAllItems(new CompoundTag(), trunk.getItems(), registryAccess());
    }
}
