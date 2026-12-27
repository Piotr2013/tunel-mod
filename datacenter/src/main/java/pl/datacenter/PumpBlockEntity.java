package pl.datacenter;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/** Musi dotykac zrodla wody. Wody nie ubywa. */
public class PumpBlockEntity extends BlockEntity implements Machine {
    private static final int FLOW = 100;
    private int ticks;
    private List<Network.End> net = List.of();

    public PumpBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.PUMP_BE.get(), p, s);
    }

    private boolean hasWater() {
        for (Direction d : Direction.values()) {
            FluidState f = level.getFluidState(worldPosition.relative(d));
            if (f.is(FluidTags.WATER) && f.isSource()) return true;
        }
        return false;
    }

    @Override
    public void serverTick() {
        if (ticks % 40 == 0) net = Network.find(level, worldPosition, true);
        if (ticks++ % 10 != 0) return;
        boolean wet = hasWater();
        MachineBlock.setStatus(this, wet ? Status.ON : Status.OFF);
        if (!wet) return;
        for (Network.End e : net) {
            IFluidHandler to = level.getCapability(Capabilities.FluidHandler.BLOCK, e.pos(), e.side());
            if (to != null) to.fill(new FluidStack(Fluids.WATER, FLOW), IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Override
    public void clicked(Player p) {
        DataCenter.say(p, hasWater() ? "§aPompa pracuje. Podłączonych urządzeń: " + net.size() + "." : "§cPompa musi dotykać źródła wody.");
    }
}
