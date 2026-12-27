package pl.tunel;

import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/** Szuka wyjscia po drugiej stronie gory, po kilka przekrojow na tick. */
final class ScanJob extends TunnelJob {
    private static final int SLICES_PER_TICK = 4;
    private final TunnelGeometry g;
    private final ExitFinder finder;

    ScanJob(ServerLevel level, UUID owner, TunnelGeometry g, int maxLength) {
        super(level, owner);
        this.g = g;
        this.finder = new ExitFinder(maxLength);
    }

    @Override
    boolean tick() {
        for (int i = 0; i < SLICES_PER_TICK; i++) {
            int d = finder.index();
            switch (finder.accept(isOpen(d), hasSky(d))) {
                case SEARCHING -> { }
                case NO_MOUNTAIN -> {
                    say("Nie widze przed Toba zadnej gory. Stan blizej i patrz prosto na nia.");
                    return true;
                }
                case TOO_LONG -> {
                    say("Nie znalazlem wyjscia w limicie. Mozesz podac dlugosc sam: /tunel "
                            + g.width() + " " + g.height() + " <dlugosc>");
                    return true;
                }
                case FOUND -> {
                    TunnelGeometry start = g.forward(finder.entry());
                    int len = finder.length();
                    TunnelManager.PLANS.put(owner, new TunnelManager.Plan(level, start, len));
                    int mid = (g.width() - 1) / 2;
                    say("Tunel " + g.width() + "x" + g.height() + ", dlugosc " + len + " blokow. Wyjscie: "
                            + start.blockX(len, mid) + " " + g.y() + " " + start.blockZ(len, mid));
                    say("Wpisz /tunel start albo /tunel start droga");
                    return true;
                }
            }
        }
        status("Mierze gore... " + finder.index());
        return false;
    }

    private boolean isOpen(int d) {
        for (int w = 0; w < g.width(); w++) {
            for (int h = 0; h < g.height(); h++) {
                BlockPos pos = new BlockPos(g.blockX(d, w), g.blockY(h), g.blockZ(d, w));
                BlockState s = level.getBlockState(pos);
                if (s.is(BlockTags.LEAVES) || s.is(BlockTags.LOGS)) continue;
                if (!s.getFluidState().isEmpty() || !s.getCollisionShape(level, pos).isEmpty()) return false;
            }
        }
        return true;
    }

    private boolean hasSky(int d) {
        int mid = (g.width() - 1) / 2;
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, g.blockX(d, mid), g.blockZ(d, mid))
                <= g.y() + g.height();
    }
}
