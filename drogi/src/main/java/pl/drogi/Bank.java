package pl.drogi;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** Okienko bankowe: przyciski na czacie dzialaja tylko przy czynnym okienku. */
final class Bank {
    private static final int VAULT_RANGE = 32;

    @Nullable
    static VaultBlockEntity vault(Level level, BlockPos counter) {
        return Places.nearest(level, counter, VAULT_RANGE, VaultBlockEntity.class);
    }

    static void open(Level level, BlockPos counter, Player p) {
        VaultBlockEntity v = vault(level, counter);
        if (Staff.striking(level, counter)) {
            Drogi.say(p, "§eKasjer strajkuje! §fWłóż " + Wages.of(Staff.Role.CLERK) + " zł do skrzyni obok okienka.");
        } else if (!Staff.works(level, counter)) {
            Drogi.say(p, "§eOkienko nieczynne, nie ma kasjera. Kliknij villagera obok umową o pracę.");
        } else if (v == null) {
            Drogi.say(p, "§eBank nie ma skarbca. Postaw go do " + VAULT_RANGE + " bloków od okienka.");
        } else {
            Drogi.say(p, "§6§lBANK§r  Masz na koncie §a" + BankData.get(level).balance(p.getUUID()) + " zł§f.");
            p.sendSystemMessage(row("Wypłać: ", "wyplac 10", "10 zł", "wyplac 50", "50 zł", "wyplac 100", "100 zł", "wyplac 500", "500 zł", "wszystko", "Wypłać wszystko"));
            p.sendSystemMessage(row("", "wplac", "Wpłać wszystko", "wymien", "Wymień szmaragdy (1 = 1 zł)"));
        }
    }

    private static Component row(String title, String... pairs) {
        MutableComponent c = Component.literal(title);
        for (int i = 0; i < pairs.length; i += 2) {
            String cmd = "/bank " + pairs[i];
            c.append(Component.literal("[" + pairs[i + 1] + "]").withStyle(s -> s.withColor(ChatFormatting.AQUA)
                    .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)))).append("  ");
        }
        return c;
    }

    static void exchange(Player p, VaultBlockEntity v) {
        int n = Math.min(p.getInventory().countItem(Items.EMERALD), v.cash);
        if (n == 0) {
            Drogi.say(p, v.cash == 0 ? "§eSkarbiec jest pusty, poczekaj na furgonetkę." : "§eNie masz szmaragdów.");
            return;
        }
        p.getInventory().clearOrCountMatchingItems(i -> i.is(Items.EMERALD), n, p.inventoryMenu.getCraftSlots());
        v.add(-n);
        Money.give(p, n);
        Drogi.say(p, "§aWymieniono " + n + " szmaragdów na " + n + " zł.");
    }

    static void deposit(Player p, VaultBlockEntity v) {
        int n = Money.count(p.getInventory());
        if (n == 0) {
            Drogi.say(p, "§eNie masz przy sobie pieniędzy.");
            return;
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            if (p.getInventory().getItem(i).getItem() instanceof Money) p.getInventory().setItem(i, net.minecraft.world.item.ItemStack.EMPTY);
        }
        v.add(n);
        BankData.get(p.level()).change(p.getUUID(), n);
        Drogi.say(p, "§aWpłacono " + n + " zł. Na koncie: " + BankData.get(p.level()).balance(p.getUUID()) + " zł.");
    }

    static void withdraw(Player p, VaultBlockEntity v, int want) {
        int balance = BankData.get(p.level()).balance(p.getUUID());
        int n = Math.min(want, balance);
        if (n <= 0) Drogi.say(p, "§eNie masz pieniędzy na koncie.");
        else if (v.cash < n) Drogi.say(p, "§eW skarbcu jest tylko " + v.cash + " zł. Poczekaj na furgonetkę z fabryki.");
        else {
            v.add(-n);
            BankData.get(p.level()).change(p.getUUID(), -n);
            Money.give(p, n);
            Drogi.say(p, "§aWypłacono " + n + " zł. Zostało: " + (balance - n) + " zł.");
        }
    }

    /** Wszystko z konta, a gdy w skarbcu jest mniej, to tyle, ile w nim lezy. */
    static void withdrawAll(Player p, VaultBlockEntity v) {
        int balance = BankData.get(p.level()).balance(p.getUUID());
        if (balance > 0 && v.cash == 0) Drogi.say(p, "§eSkarbiec jest pusty, poczekaj na furgonetkę.");
        else withdraw(p, v, Math.min(balance, v.cash));
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("cennik").executes(c -> {
            c.getSource().sendSuccess(() -> Component.literal(Wages.LIST), false);
            return 1;
        }));
        d.register(Commands.literal("bank")
                .then(Commands.literal("wplac").executes(c -> run(c, Bank::deposit)))
                .then(Commands.literal("wszystko").executes(c -> run(c, Bank::withdrawAll)))
                .then(Commands.literal("wymien").executes(c -> run(c, Bank::exchange)))
                .then(Commands.literal("wyplac").then(Commands.argument("kwota", IntegerArgumentType.integer(1, 1000000))
                        .executes(c -> run(c, (p, v) -> withdraw(p, v, IntegerArgumentType.getInteger(c, "kwota")))))));
    }

    private static int run(CommandContext<CommandSourceStack> c, BiConsumer<Player, VaultBlockEntity> action) throws CommandSyntaxException {
        Player p = c.getSource().getPlayerOrException();
        for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -3, -6), p.blockPosition().offset(6, 3, 6))) {
            BlockState s = p.level().getBlockState(b);
            if (!s.is(Drogi.COUNTER.get()) || !Staff.works(p.level(), b)) continue;
            VaultBlockEntity v = vault(p.level(), b);
            if (v == null) continue;
            action.accept(p, v);
            return 1;
        }
        Drogi.say(p, "§ePodejdź do czynnego okienka w banku.");
        return 0;
    }

    private Bank() {}
}
