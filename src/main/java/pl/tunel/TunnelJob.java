package pl.tunel;

import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

abstract class TunnelJob {
    final ServerLevel level;
    final UUID owner;

    TunnelJob(ServerLevel level, UUID owner) {
        this.level = level;
        this.owner = owner;
    }

    /** Zwraca true, gdy praca skonczona. */
    abstract boolean tick();

    /** Wywolywane przy /tunel stop i przy wylaczaniu serwera. */
    void cancel() {}

    void say(String text) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) p.sendSystemMessage(Component.literal("[Tunel] " + text));
    }

    void status(String text) {
        ServerPlayer p = level.getServer().getPlayerList().getPlayer(owner);
        if (p != null) p.displayClientMessage(Component.literal(text), true);
    }
}
