package pl.tunel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;

/** Trzyma teren wczytany podczas pracy, nawet gdy gracz odejdzie. */
final class ChunkHold {
    private static final TicketType<ChunkPos> TYPE = TicketType.create("tunel_gora", Comparator.comparingLong(ChunkPos::toLong));
    private final ServerLevel level;
    private final List<ChunkPos> held = new ArrayList<>();

    ChunkHold(ServerLevel level, int x0, int z0, int x1, int z1) {
        this.level = level;
        for (int x = x0 >> 4; x <= x1 >> 4; x++) for (int z = z0 >> 4; z <= z1 >> 4; z++) {
            ChunkPos p = new ChunkPos(x, z);
            level.getChunkSource().addRegionTicket(TYPE, p, 2, p);
            held.add(p);
        }
    }

    void release() {
        held.forEach(p -> level.getChunkSource().removeRegionTicket(TYPE, p, 2, p));
        held.clear();
    }
}
