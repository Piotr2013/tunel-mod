package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Cennik wyplat. Pracownik bierze pensje co 5 minut ze skrzyni obok miejsca pracy. */
final class Wages {
    static final int DAY = 6000;
    static final int COURIER = 2;
    private static final int RANGE = 8;

    /** Policja jest na koszt panstwa, a zlodzieje nic nie dostaja od graczy. */
    static int of(Staff.Role r) {
        return switch (r) {
            case CLERK -> 6;
            case PRINTER, POSTAL -> 5;
            case GUARD, JUDGE -> 8;
            case SELLER, COOK -> 6;
            case DEALER, MECHANIC, DOCTOR, TEACHER, OFFICIAL -> 7;
            case RACER, TAXI, THIEF, JAILED, INJURED, PATIENT -> 0;
        };
    }

    /** Podwojna skrzynia liczy sie jako jedna. */
    private static Container box(Level level, BlockPos p, Container c) {
        var s = level.getBlockState(p);
        if (!(s.getBlock() instanceof net.minecraft.world.level.block.ChestBlock chest)) return c;
        Container both = net.minecraft.world.level.block.ChestBlock.getContainer(chest, s, level, p, true);
        return both == null ? c : both;
    }

    static boolean pay(Entity who, BlockPos post, int amount) {
        return look(who, post, amount, true);
    }

    /** Czy w zasiegu lezy cala wyplata. */
    static boolean ready(Entity who, BlockPos post, int amount) {
        return look(who, post, amount, false);
    }

    /** Skrzynia wskazana rozdzka wyplat z moda Drogi. */
    private static Container chosen(Entity who) {
        var t = who.getPersistentData();
        if (!t.contains("drogi_wyplata")) return null;
        BlockPos p = BlockPos.of(t.getLong("drogi_wyplata"));
        if (who.level().isLoaded(p) && !(who.level().getBlockEntity(p) instanceof Container)) t.remove("drogi_wyplata"); // ktos zabral skrzynie
        return who.level().isLoaded(p) && who.level().getBlockEntity(p) instanceof Container c ? box(who.level(), p, c) : null;
    }

    private static boolean look(Entity who, BlockPos post, int amount, boolean take) {
        Level level = who.level();
        Container own = chosen(who);
        if (own != null) return take ? Money.take(level, BlockPos.of(who.getPersistentData().getLong("drogi_wyplata")), own, amount) : Money.count(own) >= amount;
        for (BlockPos p : BlockPos.betweenClosed(post.offset(-RANGE, -3, -RANGE), post.offset(RANGE, 3, RANGE))) {
            if (!level.getBlockState(p).hasBlockEntity()) continue;
            BlockEntity be = level.getBlockEntity(p);
            if (!(be instanceof Container c) || be instanceof PressBlockEntity || be instanceof DeviceBlockEntity) continue;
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
            §fKasjer: §a6 zł§f co 5 min
            Drukarz: §a5 zł§f co 5 min
            Pocztowiec: §a5 zł§f co 5 min
            Ochroniarz: §a8 zł§f co 5 min
            Sprzedawca w sklepie: §a6 zł§f co 5 min
            Sprzedawca aut: §a7 zł§f co 5 min
            Mechanik: §a7 zł§f co 5 min
            Technik data center: §a5 zł§f co 5 min
            Magazynier data center: §a4 zł§f co 5 min
            Kierowca: §a4 zł§f za kurs + paliwo i bramki
            Konwojent: §a2 zł§f za kurs, bank płaci sam
            Lekarz: §a7 zł§f co 5 min
            Nauczyciel: §a7 zł§f co 5 min
            Kucharz: §a6 zł§f co 5 min
            Urzędnik: §a7 zł§f co 5 min
            Kierowca autobusu: §a0 zł§f, żyje z napiwków
            Policjant, strażak, ratownik, listonosz: §a0 zł§f, płaci państwo
            §7Pieniądze wkładaj do skrzyni do 8 bloków od miejsca pracy albo wskaż inną różdżką wypłat.""";

    private Wages() {}
}
