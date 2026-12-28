package pl.tunel;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;

/** Co bylo w danym miejscu przed kopaniem oraz gdzie stanely beczki z urobkiem. */
final class TunnelHistory {
    final ServerLevel level;
    final Map<BlockPos, BlockState> original = new LinkedHashMap<>();
    final Set<BlockPos> barrels = new HashSet<>();

    /** Gora: cofa sie szybko. */
    boolean fast;

    TunnelHistory(ServerLevel level) {
        this.level = level;
    }
}
