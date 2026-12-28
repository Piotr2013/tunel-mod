package pl.drogi;

import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Urzad miasta: podatki, budzet, dowody, zasilki i zadowolenie mieszkancow. */
public class TownHallBlockEntity extends BlockEntity implements ClickMenu.Shop {
    static final int RANGE = 96;
    static final int FESTIVAL = 40, ID_CARD = 5, BENEFIT = 5;
    private static final int[] WOOL = {10, 11, 12, 13};
    int budget;
    int tax = 1;
    int happy = 70;
    @Nullable UUID mayor;
    private String mayorName = "";
    private int ticks;
    private int sinceTax;
    @Nullable Protest protest;

    public TownHallBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.TOWN_HALL_BE.get(), p, s);
    }

    void setMayor(Player p) {
        mayor = p.getUUID();
        mayorName = p.getName().getString();
        setChanged();
    }

    private int people() {
        return level.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(RANGE), v -> !v.isBaby()).size()
                + level.getEntitiesOfClass(Staff.class, new AABB(worldPosition).inflate(RANGE), s -> Wages.of(s.role()) > 0).size();
    }

    int strikers() {
        return level.getEntitiesOfClass(Staff.class, new AABB(worldPosition).inflate(RANGE), s -> Wages.of(s.role()) > 0 && s.strike()).size();
    }

    void serverTick() {
        ServerLevel server = (ServerLevel) level;
        if (++ticks % 20 != 0) return;
        if (ticks % 200 == 0) Protest.cleanUp(server, worldPosition, protest);
        if (protest != null && protest.tick(server)) protest = null;
        if (level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), RANGE, false) == null || !Staff.works(level, worldPosition)) return;
        if (ticks % 400 == 0) {
            int want = Mth.clamp(90 - tax * 20 - strikers() * 10, 0, 100);
            happy += Integer.signum(want - happy) * Math.min(5, Math.abs(want - happy));
            setChanged();
        }
        if ((sinceTax += 20) >= Wages.DAY) collect();
        long t = level.getDayTime() % 24000;
        if (protest == null && t > 1000 && t < 11000 && level.random.nextInt(happy < 40 ? 300 : happy < 65 ? 900 : 4800) == 0) startProtest();
    }

    /** Podatek od kazdego doroslego mieszkanca. W czasie protestu nikt nie placi. */
    void collect() {
        sinceTax = 0;
        int n = protest != null ? 0 : people() * tax;
        budget += n;
        setChanged();
        if (tax > 0) Payroll.near(level, worldPosition, protest != null ? "§eMieszkańcy protestują i nie płacą podatków!" : "§6Urząd zebrał podatki: " + n + " zł. §fW budżecie jest " + budget + " zł.");
    }

    boolean startProtest() {
        if (protest != null) return false;
        protest = Protest.start((ServerLevel) level, this);
        return protest != null;
    }

    void cheer(int n) {
        happy = Mth.clamp(happy + n, 0, 100);
        setChanged();
    }

    // ---- okienko ----

    void open(Player p) {
        if (Staff.striking(level, worldPosition)) {
            Drogi.say(p, "§eZamknięte, urzędnik strajkuje! §fWłóż wypłatę do skrzyni obok.");
            return;
        }
        if (!Staff.works(level, worldPosition)) {
            Drogi.say(p, "§eZamknięte, nie ma urzędnika. Zatrudnij villagera obok umową o pracę.");
            return;
        }
        if (mayor == null) {
            setMayor(p);
            Drogi.say(p, "§6Zostajesz burmistrzem!");
        }
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, this), Component.literal("Urząd miasta")));
    }

    private static String rate(int tax) {
        return tax == 0 ? "bez podatków" : tax + " zł od osoby co 5 min";
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        boolean boss = p.getUUID().equals(mayor);
        v.setItem(4, ClickMenu.label(new ItemStack(Items.BELL), "§6Kablowo", "§fBurmistrz: " + (mayorName.isEmpty() ? "nikt" : mayorName), "§fMieszkańców: " + people(), "§fZadowolenie: " + (happy < 40 ? "§c" : happy < 65 ? "§e" : "§a") + happy + "%",
                "§fBudżet: §6" + budget + " zł", "§fPodatek: " + rate(tax), protest != null ? "§cTrwa protest: " + protest.demand.text : "§7Spokój na ulicach"));
        var wool = List.of(Items.LIME_DYE, Items.YELLOW_DYE, Items.ORANGE_DYE, Items.RED_DYE);
        for (int i = 0; i < 4; i++) v.setItem(WOOL[i], ClickMenu.label(new ItemStack(wool.get(i)), "§fPodatek: " + rate(i), i == tax ? "§aObowiązuje teraz" : boss ? "§7Kliknij, żeby ustawić" : "§7Ustawia burmistrz", i >= 2 ? "§cWysoki podatek złości mieszkańców" : "§7Mieszkańcy nie narzekają"));
        v.setItem(15, ClickMenu.label(new ItemStack(Items.FIREWORK_ROCKET), "§dFestyn", "§6" + FESTIVAL + " zł z budżetu", "§fMieszkańcy będą weselsi, a protest się skończy", boss ? "§7Kliknij, żeby urządzić" : "§7Urządza burmistrz"));
        v.setItem(16, ClickMenu.label(new ItemStack(Items.CHEST), "§6Wypłać budżet", "§f" + budget + " zł", boss ? "§7Kliknij, żeby zabrać" : "§7Tylko dla burmistrza"));
        v.setItem(20, ClickMenu.label(new ItemStack(Drogi.ID_CARD.get()), "§fDowód osobisty", "§6" + ID_CARD + " zł §7- kliknij, żeby wyrobić"));
        v.setItem(22, ClickMenu.label(new ItemStack(Items.BREAD), "§fZasiłek", "§6" + BENEFIT + " zł §7raz dziennie, z budżetu miasta"));
        v.setItem(24, ClickMenu.label(new ItemStack(Drogi.BANNER.get()), "§fTransparent", "§61 zł §7- weź go na protest i poprzyj mieszkańców"));
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        boolean boss = p.getUUID().equals(mayor);
        for (int i = 0; i < 4; i++) if (WOOL[i] == slot && denied(boss, p)) return;
        for (int i = 0; i < 4; i++) if (WOOL[i] == slot) setTax(i);
        switch (slot) {
            case 15 -> {
                if (denied(boss, p)) return;
                if (budget < FESTIVAL) Drogi.say(p, "§eW budżecie jest tylko " + budget + " zł.");
                else {
                    budget -= FESTIVAL;
                    festival();
                }
            }
            case 16 -> {
                if (denied(boss, p) || budget == 0) return;
                Money.give(p, budget);
                Drogi.say(p, "§aZabrano z budżetu " + budget + " zł.");
                budget = 0;
                setChanged();
            }
            case 20 -> {
                if (!Money.pay(p, ID_CARD)) {
                    Drogi.say(p, "§cDowód kosztuje " + ID_CARD + " zł.");
                    return;
                }
                budget += p.hasInfiniteMaterials() ? 0 : ID_CARD;
                net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, ClickMenu.label(new ItemStack(Drogi.ID_CARD.get()), "§fDowód osobisty: " + p.getName().getString(),
                        "§7Mieszkaniec Kablowa", "§7Numer: KBL " + String.format("%06d", Math.floorMod(p.getUUID().hashCode(), 1000000)), "§7Wydano w dniu " + (level.getDayTime() / 24000 + 1)));
                setChanged();
            }
            case 22 -> benefit(p);
            case 24 -> {
                if (Money.pay(p, 1)) net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Drogi.BANNER.get()));
                else Drogi.say(p, "§cTransparent kosztuje 1 zł.");
            }
            default -> { }
        }
    }

    private boolean denied(boolean boss, Player p) {
        if (!boss) Drogi.say(p, "§eO tym decyduje burmistrz: " + mayorName + ".");
        return !boss;
    }

    void setTax(int n) {
        if (n == tax) return;
        boolean lower = n < tax;
        tax = n;
        setChanged();
        Payroll.near(level, worldPosition, "§6Nowy podatek w mieście: §f" + rate(tax) + ".");
        News.add(level, "Burmistrz zmienia podatek: " + rate(tax) + ".");
        if (lower && protest != null && protest.demand == Protest.Demand.TAX) protest.won();
    }

    void festival() {
        cheer(35);
        News.add(level, "Festyn w Kablowie! Były fajerwerki i dużo śmiechu.");
        if (protest != null) protest.won();
        level.playSound(null, worldPosition, SoundEvents.FIREWORK_ROCKET_LARGE_BLAST, SoundSource.BLOCKS, 2, 1);
        BlockPos at = Protest.square(level, this);
        for (int i = 0; i < 6; i++) ((ServerLevel) level).sendParticles(ParticleTypes.FIREWORK, at.getX() + level.random.nextInt(9) - 4, at.getY() + 5 + level.random.nextInt(5), at.getZ() + level.random.nextInt(9) - 4, 40, 0.2, 0.2, 0.2, 0.25);
        Payroll.near(level, worldPosition, "§dFestyn w Kablowie! §fMieszkańcy się cieszą.");
    }

    private void benefit(Player p) {
        long day = level.getDayTime() / 24000 + 1;
        if (p.getPersistentData().getLong("drogi_zasilek") == day) Drogi.say(p, "§eZasiłek na dziś już odebrany. Przyjdź jutro.");
        else if (budget < BENEFIT) Drogi.say(p, "§eW budżecie miasta nie ma pieniędzy na zasiłki.");
        else {
            p.getPersistentData().putLong("drogi_zasilek", day);
            budget -= BENEFIT;
            setChanged();
            Money.give(p, BENEFIT);
            Drogi.say(p, "§aZasiłek: " + BENEFIT + " zł.");
        }
    }

    @Override
    public boolean near(Player p) {
        return !isRemoved() && p.distanceToSqr(worldPosition.getCenter()) < 100;
    }

    static void register(com.mojang.brigadier.CommandDispatcher<net.minecraft.commands.CommandSourceStack> d) {
        d.register(net.minecraft.commands.Commands.literal("protest").requires(s -> s.hasPermission(2)).executes(c -> {
            TownHallBlockEntity h = Places.nearest(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()), RANGE, TownHallBlockEntity.class);
            boolean ok = h != null && h.startProtest();
            c.getSource().sendSuccess(() -> Component.literal(ok ? "[Drogi] Mieszkańcy idą pod urząd." : "[Drogi] Potrzebny urząd do 96 bloków i co najmniej 2 mieszkańców."), false);
            return ok ? 1 : 0;
        }));
    }

    // ---- zapis ----

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("budzet", budget);
        t.putInt("podatek", tax);
        t.putInt("zadowolenie", happy);
        t.putInt("od_podatku", sinceTax);
        if (mayor != null) t.putUUID("burmistrz", mayor);
        t.putString("burmistrz_nick", mayorName);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        budget = t.getInt("budzet");
        tax = t.contains("podatek") ? Mth.clamp(t.getInt("podatek"), 0, 3) : 1;
        happy = t.contains("zadowolenie") ? t.getInt("zadowolenie") : 70;
        sinceTax = t.getInt("od_podatku");
        mayor = t.hasUUID("burmistrz") ? t.getUUID("burmistrz") : null;
        mayorName = t.getString("burmistrz_nick");
    }
}
