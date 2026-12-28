package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;

/** Stol sedziego. Pokazuje sprawy gracza: mozna zaplacic od razu albo sie klocic. */
public class CourtBlockEntity extends BlockEntity implements ClickMenu.Shop {
    public CourtBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.COURT_BE.get(), p, s);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel s) Court.get(s).open(worldPosition);
    }

    private static boolean free(Level level, BlockPos q) {
        return level.getBlockState(q.below()).isFaceSturdy(level, q.below(), Direction.UP) && level.getBlockState(q).getCollisionShape(level, q).isEmpty()
                && level.getBlockState(q.above()).getCollisionShape(level, q.above()).isEmpty();
    }

    private Direction front() {
        return getBlockState().getValue(CityBlock.FACING);
    }

    /** Miejsce oskarzonego: przed stolem, twarza do sedziego. */
    BlockPos stand() {
        for (int d : new int[] {3, 2, 4, 1}) for (int y : new int[] {-1, 0}) if (free(level, worldPosition.relative(front(), d).above(y))) return worldPosition.relative(front(), d).above(y);
        return null;
    }

    /** Miejsce sedziego: za stolem. */
    static BlockPos chair(Level level, BlockPos post) {
        BlockState s = level.getBlockState(post);
        BlockPos q = s.getBlock() instanceof CityBlock ? post.relative(s.getValue(CityBlock.FACING).getOpposite()) : post;
        return free(level, q) ? q : null;
    }

    void bring(Player p) {
        Staff.attention(level, worldPosition);
        BlockPos q = stand();
        if (q == null) Staff.placeAt(p, worldPosition);
        else if (p instanceof net.minecraft.server.level.ServerPlayer s) s.teleportTo((ServerLevel) level, q.getX() + 0.5, q.getY(), q.getZ() + 0.5, front().getOpposite().toYRot(), -5);
        else p.teleportTo(q.getX() + 0.5, q.getY(), q.getZ() + 0.5);
    }

    /** Czy sedzia moze teraz sadzic. Gdy nie, mowi dlaczego. */
    boolean sits(Player p) {
        if (Staff.striking(level, worldPosition)) Drogi.say(p, "§eSędzia strajkuje! §fWłóż wypłatę do beczki obok. Do tego czasu możesz tylko zapłacić.");
        else if (!Staff.works(level, worldPosition)) Drogi.say(p, "§eSąd nie ma sędziego. §fZatrudnij villagera obok umową o pracę. Do tego czasu możesz tylko zapłacić.");
        else return true;
        return false;
    }

    private List<Court.Case> cases(Player p) {
        return Court.get((ServerLevel) level).of(p.getUUID()).stream().filter(c -> c.stage == Court.SUMMONED).limit(7).toList();
    }

    void open(Player p) {
        if (cases(p).isEmpty()) Drogi.say(p, "§6Sąd: §fnie masz żadnych spraw. Oby tak dalej!");
        else p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, this), Component.literal("Sąd: Twoje sprawy")));
    }

    void hear(Court.Case c, Player p) {
        if (!sits(p)) return;
        Staff.attention(level, worldPosition);
        Hearing h = new Hearing(this, c, p);
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, h), Component.literal("Rozprawa: " + p.getName().getString())));
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        List<Court.Case> l = cases(p);
        for (int i = 0; i < l.size(); i++) {
            Court.Case c = l.get(i);
            v.setItem(1 + i, ClickMenu.label(new ItemStack(Items.PAPER), "§eSprawa nr " + c.id, "§fZa: " + c.crime, "§6Do zapłaty: " + c.sum + " zł", "§7Zostało " + Court.left(level, c)));
            v.setItem(10 + i, ClickMenu.label(new ItemStack(Items.GOLD_INGOT), "§aZapłać " + c.sum + " zł", "§7Sprawa będzie zamknięta"));
            v.setItem(19 + i, ClickMenu.label(new ItemStack(Items.GOAT_HORN), "§cKłóć się przed sądem", "§7Możesz nic nie zapłacić albo zapłacić więcej"));
        }
        if (l.isEmpty()) v.setItem(13, ClickMenu.label(new ItemStack(Items.LIME_DYE), "§aNie masz już żadnych spraw"));
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        List<Court.Case> l = cases(p);
        int i = slot % 9 - 1;
        if (i < 0 || i >= l.size() || slot < 9) return;
        if (slot >= 18) hear(l.get(i), p);
        else if (!Money.pay(p, l.get(i).sum)) Drogi.say(p, "§cMasz za mało pieniędzy. §fPotrzeba " + l.get(i).sum + " zł.");
        else {
            Court.get((ServerLevel) level).close(l.get(i));
            Drogi.say(p, "§aZapłacono " + l.get(i).sum + " zł. §fSprawa zamknięta.");
        }
    }

    @Override
    public boolean near(Player p) {
        return !isRemoved() && p.distanceToSqr(worldPosition.getCenter()) < 100;
    }
}
