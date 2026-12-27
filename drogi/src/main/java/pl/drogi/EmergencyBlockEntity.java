package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Remiza albo recepcja szpitala. To one losuja akcje w okolicy. */
public class EmergencyBlockEntity extends BlockEntity {
    /** Srednio co 10 minut. */
    private static final int CHANCE = 600;
    private int ticks;

    public EmergencyBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.EMERGENCY_BE.get(), p, s);
        ticks = Math.floorMod(p.hashCode(), 20);
    }

    boolean fire() {
        return getBlockState().is(Drogi.FIREHOUSE.get());
    }

    void serverTick() {
        if (++ticks % 20 != 0 || level.random.nextInt(CHANCE) != 0) return;
        if (level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 96, false) == null || busy()) return;
        Incidents.begin((ServerLevel) level, worldPosition, fire());
    }

    private boolean busy() {
        return fire() ? Incidents.nearestFire(level, worldPosition, Incidents.RANGE) != null : Incidents.nearestCasualty(level, worldPosition, Incidents.RANGE) != null;
    }

    void describe(Player p) {
        if (fire()) {
            BlockPos f = Incidents.nearestFire(level, worldPosition, Incidents.RANGE);
            Drogi.say(p, "§cRemiza. §f" + (f == null ? "Spokojnie, nic się nie pali." : "§ePożar! §fX " + f.getX() + ", Z " + f.getZ() + "."));
        } else {
            int n = level.getEntitiesOfClass(Staff.class, new net.minecraft.world.phys.AABB(worldPosition).inflate(24), s -> s.role() == Staff.Role.PATIENT).size();
            Staff s = Incidents.nearestCasualty(level, worldPosition, Incidents.RANGE);
            Drogi.say(p, "§aSzpital. §fPacjentów: " + n + "." + (s == null ? "" : " §eKtoś czeka na karetkę: §fX " + s.getBlockX() + ", Z " + s.getBlockZ() + ".")
                    + (Staff.works(level, worldPosition) ? " Lekarz na miejscu, leczenie trwa minutę." : " §eBrak lekarza, leczenie trwa 3 minuty. Zatrudnij go umową."));
        }
    }
}
