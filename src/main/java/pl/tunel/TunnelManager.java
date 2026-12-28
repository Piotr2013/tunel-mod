package pl.tunel;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/** Jedna praca na gracza; plan i cofanie trzymane w pamieci do restartu serwera. */
final class TunnelManager {
    record Plan(ServerLevel level, TunnelGeometry geometry, int length) {}

    private static final Logger LOG = LogUtils.getLogger();
    static final Map<UUID, TunnelJob> JOBS = new HashMap<>();
    static final Map<UUID, Plan> PLANS = new HashMap<>();
    static final Map<UUID, TunnelHistory> HISTORY = new HashMap<>();

    static void tick(MinecraftServer server) {
        for (Map.Entry<UUID, TunnelJob> e : List.copyOf(JOBS.entrySet())) {
            boolean done;
            try {
                done = e.getValue().tick();
            } catch (RuntimeException ex) {
                LOG.error("Blad podczas pracy przy tunelu", ex);
                e.getValue().say("Cos poszlo nie tak, zatrzymuje prace. Szczegoly sa w logu serwera.");
                done = true;
            }
            if (done) JOBS.remove(e.getKey(), e.getValue());
        }
    }

    static void shutdown() {
        JOBS.values().forEach(TunnelJob::cancel);
        JOBS.clear();
        PLANS.clear();
        HISTORY.clear();
        Mountains.ALL.clear();
        Mines.ALL.clear();
    }

    private TunnelManager() {}
}
