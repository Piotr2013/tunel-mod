package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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

/** Fabryka pieniedzy: papier zamienia w banknoty. Gotowe pieniadze wydaje tylko furgonetce. */
public class PressBlockEntity extends BaseContainerBlockEntity {
    static final int PER_SHEET = 20;
    static final int SHEET_TICKS = 200;
    static final int MAX = 5000;
    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    int printed;
    private int progress;

    public PressBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.PRESS_BE.get(), p, s);
    }

    void serverTick() {
        if (printed >= MAX || countItem(Items.PAPER) == 0) return;
        if (progress % 20 == 0 && !Staff.works(level, worldPosition)) return;
        if (++progress < SHEET_TICKS) return;
        progress = 0;
        for (ItemStack s : items) {
            if (s.is(Items.PAPER)) {
                s.shrink(1);
                break;
            }
        }
        printed += PER_SHEET;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.UI_STONECUTTER_TAKE_RESULT, SoundSource.BLOCKS, 0.7F, 0.8F);
    }

    void describe(Player p) {
        Drogi.say(p, "Fabryka pieniędzy: gotowe §6" + printed + " zł§f, czeka na furgonetkę."
                + (Staff.striking(level, worldPosition) ? " §eDrukarz strajkuje, włóż wypłatę do skrzyni obok." : !Staff.works(level, worldPosition) ? " §eBrakuje drukarza, zatrudnij go umową o pracę." : countItem(Items.PAPER) == 0 ? " §eDołóż papieru." : " §aDrukuje."));
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        return s.is(Items.PAPER);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        ContainerHelper.saveAllItems(t, items, r);
        t.putInt("gotowe", printed);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
        printed = t.getInt("gotowe");
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.drogi.prasa");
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
