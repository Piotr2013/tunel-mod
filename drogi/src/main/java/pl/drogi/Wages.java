package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Cennik wyplat. Pracownik bierze pensje raz na dzien ze skrzyni obok miejsca pracy. */
final class Wages {
    static final int DAY = 24000;
    static final int COURIER = 2;
    private static final int RANGE = 8;

    /** Policja jest na koszt panstwa, a zlodzieje nic nie dostaja od graczy. */
    static int of(Staff.Role r) {
        return switch (r) {
            case CLERK -> 6;
            case PRINTER -> 5;
            case GUARD -> 8;
            case SELLER -> 6;
            case DEALER, MECHANIC -> 7;
            case THIEF, JAILED -> 0;
        };
    }

    /** Podwojna skrzynia liczy sie jako jedna. */
    private static Container box(Level level, BlockPos p, Container c) {
        var s = level.getBlockState(p);
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chest)) return c;
        Container both = net.minecraft.world.level.block.ChestBlock.getContainer(chest, s, level, p, true);
        return both == null ? c : both;
    }

    static boolean pay(Level level, BlockPos post, int amount) {
        return look(level, post, amount, true);
    }

    /** Czy w zasiegu lezy cala wyplata. */
    static boolean ready(Level level, BlockPos post, int amount) {
        return look(level, post, amount, false);
    }

    private static boolean look(Level level, BlockPos post, int amount, boolean take) {
        for (BlockPos p : BlockPos.betweenClosed(post.offset(-RANGE, -3, -RANGE), post.offset(RANGE, 3, RANGE))) {
            if (!level.getBlockState(p).hasBlockEntity()) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (!(be instanceof Container c) || be instanceof PressBlockEntity) continue;
            c = box(level, p, c);
            if (take ? Money.take(level, p.immutable(), c, amount) : Money.count(c) >= amount) return true;
        }
        return false;
    }

    static void remind(Level level, BlockPos post, String text) {
        for (Player p : level.players()) if (p.blockPosition().closerThan(post, 48)) Drogi.say(p, text);
    }

    static final String LIST = """
            §6§lCENNIK WYPŁAT
            §fKasjer: §a6 zł§f na dzień
            Drukarz: §a5 zł§f na dzień
            Ochroniarz: §a8 zł§f na dzień
            Sprzedawca w sklepie: §a6 zł§f na dzień
            Sprzedawca aut: §a7 zł§f na dzień
            Mechanik: §a7 zł§f na dzień
            Technik data center: §a5 zł§f na dzień
            Magazynier data center: §a4 zł§f na dzień
            Kierowca: §a4 zł§f za kurs + paliwo i bramki
            Konwojent: §a2 zł§f za kurs, bank płaci sam
            Policjant: §a0 zł§f, płaci mu państwo
            §7Dzień to 20 minut. Pieniądze wkładaj do skrzyni do 8 bloków od miejsca pracy.""";

    private Wages() {}
}
