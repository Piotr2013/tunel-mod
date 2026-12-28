package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Magazyn przeladunku: pieniadze bankowe i zwykly towar czekaja tu na drugi pojazd. */
public class TransferBlockEntity extends BlockEntity {
    static final int RANGE = 240;
    int cash;
    final SimpleContainer goods = new SimpleContainer(54);

    public TransferBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.TRANSFER_BE.get(), p, s);
        goods.addListener(c -> setChanged());
    }

    boolean toAir() {
        return getBlockState().getValue(TransferBlock.TO_AIR);
    }

    /** Auto albo helikopter z rozkladem: oddaje albo zabiera towar, zaleznie od kierunku. */
    void exchange(Vehicle v) {
        boolean drop = TransferBlock.drops(getBlockState(), v.kind);
        SimpleContainer from = drop ? v.trunk : goods, to = drop ? goods : v.trunk;
        for (int i = 0; i < from.getContainerSize(); i++) if (!from.getItem(i).isEmpty()) from.setItem(i, to.addItem(from.getItem(i)));
        from.setChanged();
        to.setChanged();
        done();
    }

    void done() {
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.BARREL_CLOSE, SoundSource.BLOCKS, 1, 0.9F);
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("gotowka", cash);
        ContainerHelper.saveAllItems(t, goods.getItems(), r);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        NonNullList<ItemStack> l = NonNullList.withSize(54, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, l, r);
        for (int i = 0; i < 54; i++) goods.getItems().set(i, l.get(i));
        cash = t.getInt("gotowka");
    }
}
