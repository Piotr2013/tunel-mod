package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Swiatla przy wyjezdzie sluzb. Zwykle zielone, a gdy obok jedzie woz na sygnale, zatrzymuja caly ruch. Redstone tez wlacza czerwone. */
public class AlarmLightBlock extends TrafficLightBlock {
    static final int RANGE = 32;

    public AlarmLightBlock(Properties p) {
        super(p);
        registerDefaultState(defaultBlockState().setValue(FACING, Direction.NORTH).setValue(PHASE, GREEN));
    }

    static boolean alarm(Level level, BlockPos p) {
        return level.hasNeighborSignal(p) || !level.getEntitiesOfClass(Vehicle.class, new AABB(p).inflate(RANGE, 12, RANGE), v -> v.kind.service() && v.siren()).isEmpty();
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        boolean stop = alarm(level, p);
        int now = s.getValue(PHASE), next = stop ? now == GREEN ? YELLOW : RED : now == RED ? READY : GREEN;
        if (next != now) level.setBlock(p, s.setValue(PHASE, next), Block.UPDATE_CLIENTS);
        level.scheduleTick(p, this, next == RED ? 60 : 20); // po przejezdzie wozu jeszcze chwile stoi czerwone
    }

    @Override
    public void appendHoverText(ItemStack s, Item.TooltipContext c, java.util.List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.sygnalizator_strazy"));
    }
}
