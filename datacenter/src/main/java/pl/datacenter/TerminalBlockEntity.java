package pl.datacenter;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Zbiera moc serwerow i zamienia wykonane zlecenia na szmaragdy. */
public class TerminalBlockEntity extends BaseContainerBlockEntity implements Machine {
    static final int RANGE = 16;
    /** Jeden serwer robi 20 punktow na sekunde, czyli zlecenie w 2 minuty. */
    static final int JOB = 2400;
    private static final String[] JOBS = {"Trenuje model do rozpoznawania creeperów", "Generuje obrazki kotów", "Odpowiada na pytania villagerów",
            "Tłumaczy język endermanów", "Planuje trasy ciężarówek", "Przewiduje pogodę", "Pisze żarty o zombie", "Szuka diamentów na mapach"};

    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    private final Map<BlockPos, Long> racks = new HashMap<>();
    int progress;
    int done;

    public TerminalBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.TERMINAL_BE.get(), p, s);
    }

    @Nullable
    static BlockPos nearest(Level level, BlockPos at) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -8, -RANGE), at.offset(RANGE, 8, RANGE))) {
            if (level.isLoaded(p) && level.getBlockState(p).is(DataCenter.TERMINAL.get()) && (best == null || p.distSqr(at) < best.distSqr(at))) best = p.immutable();
        }
        return best;
    }

    void compute(BlockPos rack, int points) {
        racks.put(rack.immutable(), level.getGameTime());
        progress += points;
        setChanged();
    }

    /** Zlotowka z moda Drogi, a bez niego szmaragd. */
    private static net.minecraft.world.item.Item coin() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("drogi", "zl_1")).orElse(Items.EMERALD);
    }

    int online() {
        racks.values().removeIf(t -> level.getGameTime() - t > 40);
        return racks.size();
    }

    @Override
    public void serverTick() {
        if (level.getGameTime() % 20 == 0) MachineBlock.setStatus(this, online() > 0 ? Status.ON : Status.OFF);
        if (progress < JOB) return;
        ItemStack left = HopperBlockEntity.addItem(null, this, new ItemStack(coin()), null);
        if (!left.isEmpty()) {
            progress = JOB; // kasa pelna, czeka na odbior
            return;
        }
        progress -= JOB;
        done++;
        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    @Override
    public void clicked(Player p) {
        int n = online();
        DataCenter.say(p, "Serwery online: " + (n == 0 ? "§c0" : "§a" + n) + "§f | zlecenie " + (done + 1) + ": " + progress * 100 / JOB + "%");
        DataCenter.say(p, n == 0 ? "§7AI śpi. Sprawdź prąd, wodę i awarie serwerów." : "§b" + JOBS[done % JOBS.length] + "...");
        int gems = 0;
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = removeItemNoUpdate(i);
            gems += s.getCount();
            if (!s.isEmpty()) ItemHandlerHelper.giveItemToPlayer(p, s);
        }
        if (gems > 0) DataCenter.say(p, "§aZarobek AI: " + gems + (coin() == Items.EMERALD ? " szmaragdów." : " zł."));
        setChanged();
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        ContainerHelper.saveAllItems(t, items, r);
        t.putInt("postep", progress);
        t.putInt("zlecenia", done);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
        progress = t.getInt("postep");
        done = t.getInt("zlecenia");
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.datacenter.terminal_ai");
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
