package pl.datacenter;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Spala wegiel i wysyla prad kablami. */
public class GeneratorBlockEntity extends BaseContainerBlockEntity implements Machine {
    static final int POWER = 160;
    static final int COAL_TICKS = 1600;
    private static final int CAPACITY = 40000;
    private static final int OUTPUT = 640;

    static final class Battery extends EnergyStorage {
        Battery() {
            super(CAPACITY, 0, OUTPUT);
        }

        void produce(int n) {
            energy = Math.min(capacity, energy + n);
        }

        void set(int n) {
            energy = Math.min(capacity, n);
        }
    }

    final Battery energy = new Battery();
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    int burn;
    private List<Network.End> net = List.of();
    private int ticks;

    public GeneratorBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.GENERATOR_BE.get(), p, s);
    }

    static int fuel(ItemStack s) {
        return s.is(ItemTags.COALS) ? COAL_TICKS : s.is(Items.COAL_BLOCK) ? COAL_TICKS * 10 : 0;
    }

    int coal() {
        int n = 0;
        for (ItemStack s : items) n += s.getCount() * fuel(s) / COAL_TICKS;
        return n;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        return fuel(s) > 0;
    }

    @Override
    public void serverTick() {
        boolean room = energy.getEnergyStored() < CAPACITY;
        if (burn <= 0 && room) {
            for (ItemStack s : items) {
                if (fuel(s) > 0) {
                    burn = fuel(s);
                    s.shrink(1);
                    setChanged();
                    break;
                }
            }
        }
        if (burn > 0 && room) {
            burn--;
            energy.produce(POWER);
            setChanged();
        }
        if (ticks++ % 20 == 0) {
            net = Network.find(level, worldPosition, false);
            MachineBlock.setStatus(this, burn > 0 ? Status.ON : Status.OFF);
        }
        push();
    }

    private void push() {
        if (net.isEmpty() || energy.getEnergyStored() == 0) return;
        int share = Math.max(1, Math.min(OUTPUT, energy.getEnergyStored()) / net.size());
        for (Network.End e : net) {
            IEnergyStorage to = level.getCapability(Capabilities.EnergyStorage.BLOCK, e.pos(), e.side());
            if (to == null || !to.canReceive()) continue;
            int sent = to.receiveEnergy(energy.extractEnergy(share, true), false);
            energy.extractEnergy(sent, false);
        }
    }

    @Override
    public void clicked(Player p) {
        p.openMenu(this);
        p.displayClientMessage(Component.literal((burn > 0 ? "§aPali się" : "§cBrak węgla") + " §7| prąd " + energy.getEnergyStored() * 100 / CAPACITY + "%"), true);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        ContainerHelper.saveAllItems(t, items, r);
        t.putInt("palenie", burn);
        t.putInt("prad", energy.getEnergyStored());
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
        burn = t.getInt("palenie");
        energy.set(t.getInt("prad"));
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.datacenter.generator_weglowy");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> l) {
        items = l;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inv, this, 1);
    }

    @Override
    public int getContainerSize() {
        return 9;
    }
}
