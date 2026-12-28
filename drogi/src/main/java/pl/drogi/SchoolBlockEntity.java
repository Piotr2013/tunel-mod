package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Biurko nauczyciela. Rano schodza sie dzieci, a po trzech lekcjach koncza szkole. */
public class SchoolBlockEntity extends BlockEntity {
    static final String LESSONS = "drogi_szkola", GRADUATE = "drogi_absolwent";
    static final int NEEDED = 3;
    private static final int START = 1000, END = 7000;
    private final Map<UUID, Integer> present = new HashMap<>();
    private List<BlockPos> seats = List.of();
    private int ticks;

    public SchoolBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.SCHOOL_BE.get(), p, s);
    }

    static boolean hours(Level level) {
        long t = level.getDayTime() % 24000;
        return t >= START && t < END;
    }

    /** Laweczki, czyli wszystkie schodki w klasie. */
    static List<BlockPos> chairs(Level level, BlockPos at, int range) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-range, -1, -range), at.offset(range, 1, range))) {
            if (level.getBlockState(p).getBlock() instanceof StairBlock && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) out.add(p.immutable());
        }
        return out;
    }

    void serverTick() {
        if (++ticks % 20 != 0) return;
        if (!Staff.works(level, worldPosition)) return;
        if (!hours(level)) {
            if (!present.isEmpty()) finish();
            return;
        }
        if (seats.isEmpty() || ticks % 400 == 0) seats = chairs(level, worldPosition, 9);
        int i = 0;
        for (Villager v : level.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(64, 16, 64), v -> v.isBaby() && !v.isPassenger() && !v.isNoAi())) {
            if (i >= Math.max(8, seats.size())) break;
            BlockPos seat = seats.isEmpty() ? worldPosition : seats.get(i % seats.size());
            i++;
            if (v.isSleeping()) v.stopSleeping();
            if (v.getAge() > -END) v.setAge(-END); // nie dorosnie w srodku lekcji
            double d = v.distanceToSqr(seat.getX() + 0.5, seat.getY() + 0.5, seat.getZ() + 0.5);
            if (d > 2.5) v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(seat, 0.6F, 0));
            else {
                v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                v.getNavigation().stop();
                if (!seats.isEmpty()) sit(v, seat);
            }
            v.getLookControl().setLookAt(worldPosition.getCenter());
            if (v.distanceToSqr(worldPosition.getCenter()) < 144) present.merge(v.getUUID(), 1, Integer::sum);
        }
        if (i > 0 && ticks % 60 == 0) ((ServerLevel) level).sendParticles(ParticleTypes.ENCHANT, worldPosition.getX() + 0.5, worldPosition.getY() + 2, worldPosition.getZ() + 0.5, 12, 1.5, 0.4, 0.4, 0.2);
    }

    /** Sadza dokladnie na krzesle, przodem w strone siedziska. */
    static void sit(Villager v, BlockPos seat) {
        BlockState s = v.level().getBlockState(seat);
        if (!(s.getBlock() instanceof StairBlock)) return;
        net.minecraft.core.Direction look = s.getValue(StairBlock.FACING).getOpposite();
        double x = seat.getX() + 0.5 + look.getStepX() * 0.2, z = seat.getZ() + 0.5 + look.getStepZ() * 0.2;
        if (v.distanceToSqr(x, seat.getY() + 0.5, z) > 0.05) v.moveTo(x, seat.getY() + 0.5, z, look.toYRot(), 0);
        v.setYBodyRot(look.toYRot());
        v.setYHeadRot(look.toYRot());
    }

    /** Dzwonek: kto byl choc 10 sekund, ma zaliczona lekcje. */
    private void finish() {
        int n = 0;
        for (var e : present.entrySet()) {
            if (e.getValue() < 10 || !(((ServerLevel) level).getEntity(e.getKey()) instanceof Villager v)) continue;
            n++;
            CompoundTag t = v.getPersistentData();
            int done = t.getInt(LESSONS) + 1;
            t.putInt(LESSONS, done);
            if (done < NEEDED) v.setAge(Math.min(v.getAge(), -24000)); // doczeka jutrzejszej lekcji
            if (done != NEEDED) continue;
            t.putBoolean(GRADUATE, true);
            v.setAge(0);
            News.add(level, "Szkoła ma nowego absolwenta. Gratulacje!");
            ((ServerLevel) level).sendParticles(ParticleTypes.TOTEM_OF_UNDYING, v.getX(), v.getY() + 1, v.getZ(), 30, 0.4, 0.6, 0.4, 0.2);
            Payroll.near(level, worldPosition, "§aKolejne dziecko skończyło szkołę i jest już dorosłe! §fAbsolwent w pracy dwa razy dłużej czeka na wypłatę, zanim zastrajkuje.");
        }
        present.clear();
        level.playSound(null, worldPosition, net.minecraft.sounds.SoundEvents.BELL_BLOCK, net.minecraft.sounds.SoundSource.BLOCKS, 1, 1.4F);
        if (n > 0) Payroll.near(level, worldPosition, "§6Dzwonek! §fKoniec lekcji, dzieci w klasie: " + n + ".");
    }

    void open(Player p) {
        if (Staff.striking(level, worldPosition)) Drogi.say(p, "§eLekcje odwołane, nauczyciel strajkuje! §fWłóż wypłatę do skrzyni obok.");
        else if (!Staff.works(level, worldPosition)) Drogi.say(p, "§eNie ma nauczyciela. Zatrudnij villagera obok umową o pracę.");
        else {
            if (hours(level)) Drogi.say(p, "§6Trwa lekcja. §fDzieci: " + present.size() + ".");
            p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, new Quiz(this, pl)), Component.literal("Sprawdzian")));
        }
    }
}
