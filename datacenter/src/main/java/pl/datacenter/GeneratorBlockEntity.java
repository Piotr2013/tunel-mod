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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.EnergyStorage;
import net.neoforged.neoforge.energy.IEnergyStorage;

/** Spala wegiel i wysyla prad kablami. */
public class GeneratorBlockEntity extends BaseContainerBlockEntity implements Machine {
    /** Miara wegla: tyle jest warta jedna sztuka. */
    static final int COAL_TICKS = 1600;

    static final class Battery extends EnergyStorage {
        Battery(Tier t) {
            super(t.capacity(), 0, t.output());
        }

        void produce(int n) {
            energy = Math.min(capacity, energy + n);
        }

        void set(int n) {
            energy = Math.min(capacity, n);
        }
    }

    final Tier tier;
    final Battery energy;
    private NonNullList<ItemStack> items;
    int burn;
    private List<Network.End> net = List.of();
    private int ticks;

    public GeneratorBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.GENERATOR_BE.get(), p, s);
        tier = ((MachineBlock) s.getBlock()).tier;
        energy = new Battery(tier);
        items = NonNullList.withSize(tier.slots, ItemStack.EMPTY);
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
        boolean room = energy.getEnergyStored() < tier.capacity();
        if (burn <= 0 && room) {
            for (ItemStack s : items) {
                if (fuel(s) > 0) {
                    burn = fuel(s) / COAL_TICKS * tier.coalTicks;
                    s.shrink(1);
                    setChanged();
                    break;
                }
            }
        }
        if (burn > 0 && room) {
            burn--;
            energy.produce(tier.power);
            setChanged();
        }
        if (ticks++ % 20 == 0) {
            net = Network.find(level, cells(), false);
            light(burn > 0);
        }
        push();
    }

    java.util.List<BlockPos> cells() {
        return tier.cells(worldPosition, getBlockState().getValue(MachineBlock.FACING));
    }

    /** Zapala okna i kominy razem ze sterowaniem. */
    private void light(boolean on) {
        if ((getBlockState().getValue(MachineBlock.STATUS) == Status.ON) == on) return;
        MachineBlock.setStatus(this, on ? Status.ON : Status.OFF);
        if (tier.size > 1) for (BlockPos p : cells()) {
            BlockState s = level.getBlockState(p);
            if (s.is(DataCenter.PART.get()) && s.getValue(PartBlock.LIT) != on) level.setBlock(p, s.setValue(PartBlock.LIT, on), Block.UPDATE_CLIENTS);
        }
    }

    private void push() {
        if (net.isEmpty() || energy.getEnergyStored() == 0) return;
        int share = Math.max(1, Math.min(tier.output(), energy.getEnergyStored()) / net.size());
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
        p.displayClientMessage(Component.literal((burn > 0 ? "§aPali się" : "§cBrak węgla") + " §7| prąd " + energy.getEnergyStored() * 100 / tier.capacity() + "% | moc " + tier.power + " na tick, węgiel: " + coal()), true);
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
        items = NonNullList.withSize(tier.slots, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
        burn = t.getInt("palenie");
        energy.set(t.getInt("prad"));
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.datacenter." + tier.id);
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
        return new ChestMenu(switch (tier) {
            case SMALL -> MenuType.GENERIC_9x1;
            case BIG -> MenuType.GENERIC_9x2;
            case TURBINE -> MenuType.GENERIC_9x3;
            case PLANT -> MenuType.GENERIC_9x6;
        }, id, inv, this, tier.slots / 9);
    }

    @Override
    public int getContainerSize() {
        return tier.slots;
    }
}
