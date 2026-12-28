package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Mieszkancy z transparentami pod urzedem. Rozchodza sie, gdy dostana to, czego chca, albo gdy im sie znudzi. */
final class Protest {
    enum Demand {
        TAX("niższe podatki", "Za wysokie podatki!", "Oddajcie nasze złotówki!", "Nie damy się skubać!"),
        WAGES("wypłaty dla strajkujących", "Gdzie nasze wypłaty?!", "Praca to nie zabawa!", "Zapłaćcie ludziom!"),
        FUN("festyn", "Nudno w Kablowie!", "Chcemy festynu!", "Więcej zabawy, mniej asfaltu!");

        final String text;
        final String[] shouts;

        Demand(String text, String... shouts) {
            this.text = text;
            this.shouts = shouts;
        }
    }

    private static final int MAX = 10;
    /** Tyle sekund gracz musi stac z transparentem, zeby urzad ustapil. */
    static final int SUPPORT = 60;
    final Demand demand;
    final List<UUID> people = new ArrayList<>();
    private final TownHallBlockEntity hall;
    private final BlockPos square;
    private final Direction out;
    private int left = 180;
    private int support;
    private boolean won;

    private Protest(TownHallBlockEntity hall, Demand demand) {
        this.hall = hall;
        this.demand = demand;
        this.square = square(hall.getLevel(), hall);
        this.out = hall.getBlockState().getValue(CityBlock.FACING);
    }

    /** Plac przed urzedem: pierwsze miejsce pod golym niebem przed okienkiem. */
    static BlockPos square(Level level, TownHallBlockEntity hall) {
        BlockPos p = hall.getBlockPos();
        Direction d = hall.getBlockState().getValue(CityBlock.FACING);
        for (int i = 2; i <= 24; i++) if (level.canSeeSky(p.relative(d, i)) && level.canSeeSky(p.relative(d, i + 1))) return p.relative(d, i + 3);
        return p.relative(d, 4);
    }

    @Nullable
    static Protest start(ServerLevel level, TownHallBlockEntity hall) {
        List<Villager> all = level.getEntitiesOfClass(Villager.class, new AABB(hall.getBlockPos()).inflate(64),
                v -> !v.isBaby() && !v.isSleeping() && !v.isPassenger() && !v.isNoAi() && v.getMainHandItem().isEmpty());
        if (all.size() < 2) return null;
        Protest p = new Protest(hall, hall.tax >= 2 ? Demand.TAX : hall.strikers() > 0 ? Demand.WAGES : Demand.FUN);
        for (int i = 0; i < MAX && !all.isEmpty(); i++) {
            Villager v = all.remove(level.random.nextInt(all.size()));
            v.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Drogi.BANNER.get()));
            p.people.add(v.getUUID());
        }
        Robbery.alarm(level, hall.getBlockPos(), "Protest pod urzędem! Mieszkańcy chcą: " + p.demand.text + ".");
        return p;
    }

    void won() {
        won = true;
    }

    private BlockPos spot(Level level, int i) {
        BlockPos p = square.relative(out, i / 5 * 2).relative(out.getClockWise(), (i % 5 - 2) * 2);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        return Math.abs(y - p.getY()) <= 4 ? p.atY(y) : p;
    }

    /** Co sekunde. true = koniec. */
    boolean tick(ServerLevel level) {
        if (demand == Demand.WAGES && hall.strikers() == 0) won = true;
        boolean helped = false;
        for (Player p : level.players()) if (p.blockPosition().closerThan(square, 14) && (p.getMainHandItem().is(Drogi.BANNER.get()) || p.getOffhandItem().is(Drogi.BANNER.get()))) helped = true;
        if (helped && ++support >= SUPPORT && !won) {
            Payroll.near(level, square, "§aUrząd ustępuje przed protestem! §fPoparcie graczy pomogło.");
            won = true;
            if (demand == Demand.TAX) hall.setTax(hall.tax - 1);
        }
        people.removeIf(id -> !(level.getEntity(id) instanceof Villager v) || !v.isAlive() || v.isPassenger());
        if (won || --left <= 0 || people.isEmpty()) {
            for (UUID id : people) if (level.getEntity(id) instanceof Villager v) {
                drop(v);
                if (won) level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.6, v.getZ(), 8, 0.4, 0.4, 0.4, 0);
            }
            hall.cheer(won ? 20 : -10);
            News.add(level, won ? "Protest zakończony sukcesem. Mieszkańcy dostali: " + demand.text + "." : "Protest nic nie dał. Mieszkańcy wrócili źli do domów.");
            Payroll.near(level, square, won ? "§aProtest zakończony, mieszkańcy są zadowoleni!" : "§eProtestujący rozeszli się źli do domów.");
            return true;
        }
        for (int i = 0; i < people.size(); i++) {
            Villager v = (Villager) level.getEntity(people.get(i));
            if (v.isSleeping()) v.stopSleeping();
            BlockPos at = spot(level, i);
            if (v.distanceToSqr(at.getX() + 0.5, at.getY(), at.getZ() + 0.5) > 3) {
                v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(at, 0.7F, 1));
                continue;
            }
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            v.getNavigation().stop();
            float yaw = out.getOpposite().toYRot();
            v.setYRot(yaw);
            v.setYBodyRot(yaw);
            v.setYHeadRot(yaw);
            if (level.random.nextInt(3) == 0) {
                v.getJumpControl().jump();
                level.sendParticles(ParticleTypes.ANGRY_VILLAGER, v.getX(), v.getEyeY() + 0.6, v.getZ(), 1, 0.2, 0.1, 0.2, 0);
            }
        }
        if (left % 2 == 0) level.playSound(null, square, SoundEvents.VILLAGER_NO, SoundSource.NEUTRAL, 1, 0.8F + level.random.nextFloat() * 0.4F);
        if (left % 12 == 0) for (Player p : level.players()) {
            if (p.blockPosition().closerThan(square, 32)) p.displayClientMessage(net.minecraft.network.chat.Component.literal("§6Protestujący: §f" + demand.shouts[level.random.nextInt(demand.shouts.length)]), false);
        }
        return false;
    }

    private static void drop(Villager v) {
        if (v.getMainHandItem().is(Drogi.BANNER.get())) v.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    /** Po wczytaniu swiata protest znika, wiec transparenty tez musza. */
    static void cleanUp(ServerLevel level, BlockPos at, @Nullable Protest now) {
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(at).inflate(TownHallBlockEntity.RANGE))) if (now == null || !now.people.contains(v.getUUID())) drop(v);
    }
}
