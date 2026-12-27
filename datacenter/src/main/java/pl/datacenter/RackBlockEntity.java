package pl.datacenter;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.fluids.capability.templates.FluidTank;

/** Jeden serwer AI: je prad, grzeje sie, pije wode i czasem sie psuje. */
public class RackBlockEntity extends BlockEntity implements Machine {
    static final int USE = 40;
    static final int COLD = 20;
    static final int MAX_TEMP = 100;
    /** Po tylu tickach od przegladu serwer pracuje o polowe wolniej. */
    static final int SERVICE_TICKS = 6000;
    private static final int BREAK_CHANCE = 900;

    static final class Input extends EnergyStorage {
        Input() {
            super(8000, 1000, 0);
        }

        boolean use(int n) {
            if (energy < n) return false;
            energy -= n;
            return true;
        }

        void set(int n) {
            energy = Math.min(capacity, n);
        }
    }

    final Input energy = new Input();
    final FluidTank water = new FluidTank(2000, f -> f.is(Fluids.WATER));
    int temp = COLD;
    boolean broken;
    long serviced;
    long claimed;
    private int ticks;
    @Nullable private BlockPos terminal;

    public RackBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.RACK_BE.get(), p, s);
        ticks = Math.floorMod(p.hashCode(), 20);
    }

    boolean fresh() {
        return level.getGameTime() - serviced < SERVICE_TICKS;
    }

    boolean needsService() {
        return level.getGameTime() - serviced > SERVICE_TICKS / 2;
    }

    @Override
    public void serverTick() {
        ticks++;
        boolean on = !broken && energy.use(USE);
        if (ticks % 10 == 0) {
            if (on) temp += 2;
            if (temp > COLD && water.getFluidAmount() >= 5) {
                water.drain(5, net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE);
                temp -= 6;
            } else if (!on) temp--;
            temp = Math.max(COLD, temp);
            setChanged();
        }
        if (on && temp >= MAX_TEMP) fail();
        if (ticks % 20 != 0) return;
        if (on && level.random.nextInt(fresh() ? BREAK_CHANCE * 2 : BREAK_CHANCE) == 0) fail();
        MachineBlock.setStatus(this, broken ? Status.BROKEN : on ? Status.ON : Status.OFF);
        if (!on || broken) return;
        if (terminal == null || !(level.getBlockEntity(terminal) instanceof TerminalBlockEntity)) {
            terminal = ticks % 100 == 0 ? TerminalBlockEntity.nearest(level, worldPosition) : null;
        }
        if (terminal != null && level.getBlockEntity(terminal) instanceof TerminalBlockEntity t) t.compute(worldPosition, fresh() ? 20 : 10);
    }

    void fail() {
        broken = true;
        MachineBlock.setStatus(this, Status.BROKEN);
        level.playSound(null, worldPosition, SoundEvents.REDSTONE_TORCH_BURNOUT, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    void service() {
        broken = false;
        temp = Math.min(temp, 60);
        serviced = level.getGameTime();
        claimed = 0;
        MachineBlock.setStatus(this, Status.OFF);
        setChanged();
    }

    @Override
    public void clicked(Player p) {
        String state = broken ? (temp >= MAX_TEMP - 10 ? "§cprzegrzany, potrzebny technik" : "§cawaria, potrzebny technik")
                : energy.getEnergyStored() < USE ? "§cbrak prądu" : "§adziała";
        DataCenter.say(p, "Serwer: " + state + "§f | " + temp + "°C | woda " + water.getFluidAmount() * 100 / water.getCapacity() + "%"
                + (water.isEmpty() ? " §c(podłącz rurę!)" : "") + "§f | przegląd: " + (fresh() ? "§aważny" : "§enieważny, pracuje wolniej"));
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("prad", energy.getEnergyStored());
        t.put("woda", water.writeToNBT(r, new CompoundTag()));
        t.putInt("temperatura", temp);
        t.putBoolean("awaria", broken);
        t.putLong("przeglad", serviced);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        energy.set(t.getInt("prad"));
        water.readFromNBT(r, t.getCompound("woda"));
        temp = Math.max(COLD, t.getInt("temperatura"));
        broken = t.getBoolean("awaria");
        serviced = t.getLong("przeglad");
    }

    @Override
    public void setLevel(net.minecraft.world.level.Level l) {
        super.setLevel(l);
        if (serviced == 0) serviced = l.getGameTime();
    }
}
