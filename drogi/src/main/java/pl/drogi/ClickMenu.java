package pl.drogi;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

/** Okno zakupow: wyglada jak skrzynia, ale klik w towar go kupuje, a niczego nie da sie wyjac. */
final class ClickMenu extends ChestMenu {
    static final int SIZE = 27;

    interface Shop {
        void fill(SimpleContainer view, Player p);

        void click(int slot, boolean shift, Player p);

        default void sell(ItemStack own, Player p) {}

        boolean near(Player p);
    }

    private final SimpleContainer view;
    private final Shop shop;
    private final Player player;

    ClickMenu(int id, Inventory inv, Shop shop) {
        this(id, inv, shop, new SimpleContainer(SIZE));
    }

    private ClickMenu(int id, Inventory inv, Shop shop, SimpleContainer view) {
        super(MenuType.GENERIC_9x3, id, inv, view, 3);
        this.view = view;
        this.shop = shop;
        this.player = inv.player;
        refresh();
    }

    private void refresh() {
        view.clearContent();
        shop.fill(view, player);
    }

    static ItemStack label(ItemStack s, String name, String... lore) {
        if (name != null) s.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(Style.EMPTY.withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(java.util.Arrays.stream(lore)
                .map(l -> (Component) Component.literal(l).withStyle(Style.EMPTY.withItalic(false))).toList()));
        return s;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        boolean shift = type == ClickType.QUICK_MOVE;
        if (slot >= 0 && slot < SIZE) {
            if (type == ClickType.PICKUP || shift) act(() -> shop.click(slot, shift, p));
        } else if (shift && slot >= SIZE) {
            act(() -> shop.sell(getSlot(slot).getItem(), p));
        } else if (type == ClickType.PICKUP || type == ClickType.THROW || type == ClickType.SWAP) {
            super.clicked(slot, button, type, p);
        }
    }

    private void act(Runnable r) {
        r.run();
        refresh();
        sendAllDataToRemote();
    }

    @Override
    public ItemStack quickMoveStack(Player p, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return shop.near(p);
    }
}
