package pl.datacenter;

import java.util.Arrays;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

/** Ekran terminala. Klik w ikone zleca AI zadanie, niczego nie da sie wyjac. */
final class OrderMenu extends ChestMenu {
    private static final int SIZE = 27;
    private final SimpleContainer view;
    private final TerminalBlockEntity terminal;

    OrderMenu(int id, Inventory inv, TerminalBlockEntity t) {
        this(id, inv, t, new SimpleContainer(SIZE));
    }

    private OrderMenu(int id, Inventory inv, TerminalBlockEntity t, SimpleContainer view) {
        super(MenuType.GENERIC_9x3, id, inv, view, 3);
        this.view = view;
        this.terminal = t;
        refresh();
    }

    private static ItemStack icon(net.minecraft.world.item.Item i, String name, String... lore) {
        ItemStack s = new ItemStack(i);
        s.set(DataComponents.CUSTOM_NAME, Component.literal(name).withStyle(Style.EMPTY.withItalic(false)));
        s.set(DataComponents.LORE, new ItemLore(Arrays.stream(lore).map(l -> (Component) Component.literal(l).withStyle(Style.EMPTY.withItalic(false))).toList()));
        return s;
    }

    private void refresh() {
        view.clearContent();
        int n = terminal.online();
        view.setItem(4, icon(n > 0 ? Items.LIME_CONCRETE : Items.RED_CONCRETE, n > 0 ? "§aAI działa" : "§cAI śpi", "§fSerwery online: " + n,
                terminal.order == null ? "§7Teraz zarabia na siebie" : "§bRobi: " + terminal.order.label + ", " + (100 - terminal.left * 100 / terminal.order.cost) + "%"));
        for (Order o : Order.values()) {
            view.setItem(11 + o.ordinal(), icon(o.icon, "§f" + o.label, "§7Czas: " + (n == 0 ? "potrzebny działający serwer" : "około " + Math.max(1, o.cost / 20 / n) + " s"), "§eKliknij, żeby zlecić"));
        }
        view.setItem(22, icon(Items.NAME_TAG, "§bPorozmawiaj z AI", "§fNapisz na czacie: /ai i pytanie", "§7Na przykład: /ai opowiedz żart", "§7albo: /ai ile to 12*7"));
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player p) {
        if (slot >= 0 && slot < SIZE) {
            int i = slot - 11;
            if (type == ClickType.PICKUP && i >= 0 && i < Order.values().length) terminal.request(p, Order.values()[i], "");
            refresh();
            sendAllDataToRemote();
        } else if (type == ClickType.PICKUP || type == ClickType.THROW || type == ClickType.SWAP) {
            super.clicked(slot, button, type, p);
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player p) {
        return !terminal.isRemoved() && p.distanceToSqr(terminal.getBlockPos().getCenter()) < 100;
    }
}
