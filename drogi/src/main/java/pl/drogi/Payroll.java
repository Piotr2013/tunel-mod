package pl.drogi;

import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Wyplaty kierowcow: przejazdy + paliwo + 4 zl za kurs. */
final class Payroll {
    static final int SALARY = 4;
    private static final int REMIND_TICKS = 1200;

    /** Zwraca true, gdy kierowca dostal pieniadze i moze jechac. */
    static boolean settle(Vehicle v, BlockPos stop) {
        Level level = v.level();
        if (!(level.getBlockEntity(stop) instanceof StopBlockEntity be)) return true;
        be.tolls = v.tolls;
        be.fuel = v.fuelCost;
        int cost = be.cost();
        be.due = cost;
        be.setChanged();
        BlockPos own = v.getPersistentData().contains(PayWandItem.KEY) ? BlockPos.of(v.getPersistentData().getLong(PayWandItem.KEY)) : null;
        if (own != null && HopperBlockEntity.getContainerAt(level, own) == null) {
            v.getPersistentData().remove(PayWandItem.KEY); // ktos zabral te skrzynie
            own = null;
        }
        BlockPos pay = own != null ? own : be.pay; // skrzynia z rozdzki wyplat jest wazniejsza
        Container chest = pay == null ? null : HopperBlockEntity.getContainerAt(level, pay);
        String who = v.mobDriver() == null ? "Kierowca" : v.mobDriver().getName().getString();
        if (chest == null) {
            remind(be, "§e" + who + " czeka na wypłatę (" + cost + " zł), ale nie ma skrzyni wypłat. Różdżką wypłat kliknij skrzynię z pieniędzmi, a potem jego auto.");
            return false;
        }
        int have = Money.count(chest);
        if (have < cost) {
            remind(be, "§e" + who + " czeka na wypłatę! Dołóż " + (cost - have) + " zł do skrzyni wypłat (" + pay.toShortString() + ").");
            return false;
        }
        Money.take(level, pay, chest, cost);
        be.due = 0;
        be.nextReminder = 0;
        v.tolls = 0;
        v.fuelCost = 0;
        if (have - cost < cost) {
            tell(level, be, "§6W skrzyni wypłat zostało " + (have - cost) + " zł, a następny kurs kosztuje ok. " + cost + ". Dołóż " + (cost - (have - cost)) + " zł.");
        }
        return true;
    }

    private static void remind(StopBlockEntity be, String text) {
        long now = be.getLevel().getGameTime();
        if (now < be.nextReminder) return;
        be.nextReminder = now + REMIND_TICKS;
        tell(be.getLevel(), be, text);
    }

    /** Do wlasciciela, a gdy go nie ma, do graczy w okolicy. */
    static void tell(Level level, StopBlockEntity be, String text) {
        Player owner = be.owner == null || level.getServer() == null ? null : level.getServer().getPlayerList().getPlayer(be.owner);
        if (owner != null) Drogi.say(owner, text);
        else near(level, be.getBlockPos(), text);
    }

    static void near(Level level, BlockPos at, String text) {
        for (Player p : level.players()) if (p.blockPosition().closerThan(at, 64)) Drogi.say(p, text);
    }

    /** Przystanek, ktory uzywa tej skrzyni do wyplat. */
    @Nullable
    static StopBlockEntity stopFor(Level level, BlockPos chest) {
        BlockState s = level.getBlockState(chest);
        BlockPos other = s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE
                ? chest.relative(ChestBlock.getConnectedDirection(s)) : chest;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos c = chest.offset(x * 16, 0, z * 16);
            if (!level.isLoaded(c)) continue;
            for (BlockEntity be : level.getChunkAt(c).getBlockEntities().values()) {
                if (be instanceof StopBlockEntity stop && (chest.equals(stop.pay) || other.equals(stop.pay))) return stop;
            }
        }
        return null;
    }

    static void opened(PlayerInteractEvent.RightClickBlock e) {
        if (e.getLevel().isClientSide || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND
                || e.getItemStack().getItem() instanceof LogisticsWandItem) return;
        if (!(e.getLevel().getBlockEntity(e.getPos()) instanceof Container c)) return;
        StopBlockEntity stop = stopFor(e.getLevel(), e.getPos());
        if (stop == null) return;
        int cost = stop.cost(), have = Money.count(c);
        Container whole = HopperBlockEntity.getContainerAt(e.getLevel(), e.getPos());
        if (whole != null) have = Money.count(whole);
        Drogi.say(e.getEntity(), "§bSkrzynia wypłat. §fKurs kosztuje " + cost + " zł: przejazdy " + stop.tolls + " + paliwo " + stop.fuel + " + wypłata " + SALARY + ".");
        Drogi.say(e.getEntity(), have < cost ? "§eW środku jest " + have + " zł, dołóż co najmniej " + (cost - have) + " zł."
                : "§aW środku jest " + have + " zł, wystarczy na " + have / cost + " kursów.");
    }

    private Payroll() {}
}
