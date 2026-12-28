package pl.drogi;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.items.ItemHandlerHelper;
import javax.annotation.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Sprawy sadowe: mandaty do przyjecia, odmowy i wezwania po ucieczce przed policja. */
final class Court extends SavedData {
    static final int OFFERED = 0, SUMMONED = 1;
    static final int THINK = 600, TERM = 72000, RANGE = 1000;
    /** Nadawca wezwan. */
    static final UUID ID = UUID.nameUUIDFromBytes("drogi_sad".getBytes(java.nio.charset.StandardCharsets.UTF_8));
    static final String NAME = "Sąd Rejonowy w Kablowie";

    static final class Case {
        int id, sum, stage, round, score, mood;
        UUID who;
        String crime = "";
        long due;

        private CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("nr", id);
            t.putInt("kwota", sum);
            t.putInt("etap", stage);
            t.putInt("runda", round);
            t.putInt("punkty", score);
            t.putInt("humor", mood);
            t.putUUID("kto", who);
            t.putString("za", crime);
            t.putLong("termin", due);
            return t;
        }

        private static Case load(CompoundTag t) {
            Case c = new Case();
            c.id = t.getInt("nr");
            c.sum = t.getInt("kwota");
            c.stage = t.getInt("etap");
            c.round = t.getInt("runda");
            c.score = t.getInt("punkty");
            c.mood = Math.floorMod(t.getInt("humor"), 4);
            c.who = t.getUUID("kto");
            c.crime = t.getString("za");
            c.due = t.getLong("termin");
            return c;
        }
    }

    private final List<Case> cases = new ArrayList<>();
    private final Set<BlockPos> courts = new LinkedHashSet<>();
    private int last;
    /** Za ile sekund zacznie sie rozprawa doprowadzonego gracza. */
    private final Map<UUID, Integer> soon = new HashMap<>();
    /** Skad gracz trafil do sadu. */
    private final Map<UUID, BlockPos> from = new HashMap<>();

    static Court get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Court::new, Court::load), "drogi_sad");
    }

    static Court load(CompoundTag t, HolderLookup.Provider r) {
        Court d = new Court();
        for (Tag x : t.getList("sprawy", Tag.TAG_COMPOUND)) d.cases.add(Case.load((CompoundTag) x));
        for (long x : t.getLongArray("sady")) d.courts.add(BlockPos.of(x));
        d.last = t.getInt("ostatnia");
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag l = new ListTag();
        cases.forEach(c -> l.add(c.save()));
        t.put("sprawy", l);
        t.put("sady", new LongArrayTag(courts.stream().map(BlockPos::asLong).toList()));
        t.putInt("ostatnia", last);
        return t;
    }

    void open(BlockPos p) {
        if (courts.add(p.immutable())) setDirty();
    }

    void demolish(BlockPos p) {
        if (courts.remove(p)) setDirty();
    }

    boolean has(Case c) {
        return cases.contains(c);
    }

    void close(Case c) {
        cases.remove(c);
        setDirty();
    }

    List<Case> of(UUID who) {
        return cases.stream().filter(c -> c.who.equals(who)).toList();
    }

    /** Najblizszy sad, takze w niewczytanym terenie. */
    @Nullable
    BlockPos nearest(BlockPos at) {
        return courts.stream().filter(p -> p.closerThan(at, RANGE)).min(java.util.Comparator.comparingDouble(p -> p.distSqr(at))).orElse(null);
    }

    static String left(Level level, Case c) {
        return Math.max(0, (c.due - level.getGameTime()) / 1200) + " min";
    }

    private Case add(Player p, String crime, int sum, int stage, long due) {
        Case c = new Case();
        c.id = ++last;
        c.who = p.getUUID();
        c.crime = crime;
        c.sum = sum;
        c.stage = stage;
        c.due = due;
        c.mood = p.getRandom().nextInt(4);
        cases.add(c);
        setDirty();
        return c;
    }

    // ---- mandat ----

    @Nullable
    Case offered(Player p) {
        return of(p.getUUID()).stream().filter(c -> c.stage == OFFERED).findFirst().orElse(null);
    }

    private static MutableComponent button(String text, String command) {
        return Component.literal(text).withStyle(s -> s.withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    /** Policjant wypisuje mandat. Zwraca false, gdy w okolicy nie ma sadu i nie ma jak odmowic. */
    static boolean offer(Player p, String crime, int sum) {
        ServerLevel level = (ServerLevel) p.level();
        Court d = get(level);
        if (d.nearest(p.blockPosition()) == null) return false;
        d.accept(p); // poprzedni mandat bez odpowiedzi
        Case c = d.add(p, crime, sum, OFFERED, level.getGameTime() + THINK);
        Drogi.say(p, "§9Mandat: " + sum + " zł§f za: " + crime + ". Masz 30 sekund na decyzję, potem liczy się jako przyjęty.");
        p.sendSystemMessage(button("§a[Przyjmuję mandat]", "/mandat przyjmuje").append(Component.literal("   ")).append(button("§c[Odmawiam, idę do sądu]", "/mandat odmawiam")));
        p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, new Ticket(d, c)), Component.literal("Mandat")));
        return true;
    }

    /** Okno mandatu. */
    private record Ticket(Court d, Case c) implements ClickMenu.Shop {
        @Override
        public void fill(SimpleContainer v, Player p) {
            if (!d.has(c) || c.stage != OFFERED) return;
            v.setItem(4, ClickMenu.label(new ItemStack(Items.PAPER), "§9Mandat: " + c.sum + " zł", "§fZa: " + c.crime));
            v.setItem(11, ClickMenu.label(new ItemStack(Items.LIME_CONCRETE), "§aPrzyjmuję", "§7Płacisz i jedziesz dalej"));
            v.setItem(15, ClickMenu.label(new ItemStack(Items.RED_CONCRETE), "§cOdmawiam", "§7Trafisz do sądu i tam się pokłócisz", "§7Możesz nic nie zapłacić albo zapłacić więcej"));
        }

        @Override
        public void click(int slot, boolean shift, Player p) {
            if (slot != 11 && slot != 15 || !d.has(c) || c.stage != OFFERED) return;
            p.closeContainer();
            if (slot == 11) d.accept(p);
            else d.refuse(p);
        }

        @Override
        public boolean near(Player p) {
            return d.has(c) && c.stage == OFFERED;
        }
    }

    boolean accept(Player p) {
        Case c = offered(p);
        if (c == null) return false;
        close(c);
        Police.charge(p, c.sum, "Mandat", c.crime);
        return true;
    }

    /** Odmowa: gracz od razu staje przed sadem. */
    boolean refuse(Player p) {
        Case c = offered(p);
        ServerLevel level = (ServerLevel) p.level();
        BlockPos at = c == null ? null : nearest(p.blockPosition());
        if (at == null) return false;
        level.getChunk(at);
        if (!(level.getBlockEntity(at) instanceof CourtBlockEntity court)) {
            demolish(at); // sad zniknal bez zburzenia, np. przez komende
            return accept(p);
        }
        c.stage = SUMMONED;
        c.due = level.getGameTime() + TERM;
        setDirty();
        p.stopRiding();
        from.put(p.getUUID(), p.blockPosition());
        court.bring(p);
        soon.put(p.getUUID(), 3);
        Drogi.say(p, "§6Odmawiasz mandatu, więc trafiasz do sądu! §fZa chwilę zacznie się rozprawa. Patrz na humor sędziego i dobieraj odpowiedzi.");
        return true;
    }

    void offerReturn(Player p) {
        if (from.containsKey(p.getUUID())) p.sendSystemMessage(button("§a[Wróć do auta]", "/mandat powrot"));
    }

    private boolean goBack(ServerPlayer p) {
        BlockPos q = from.remove(p.getUUID());
        if (q == null) return false;
        p.serverLevel().getChunk(q);
        Staff.placeAt(p, q);
        return true;
    }

    // ---- wezwanie ----

    /** Policja nie dogonila kierowcy: wezwanie przychodzi poczta. Zwraca false, gdy nie ma sadu. */
    static boolean summon(Player p, String crime, int sum) {
        ServerLevel level = (ServerLevel) p.level();
        Court d = get(level);
        if (d.nearest(p.blockPosition()) == null) return false;
        Case c = d.add(p, "ucieczka przed policją, " + crime, sum, SUMMONED, level.getGameTime() + TERM);
        String name = p.getName().getString();
        MailData.Mail m = new MailData.Mail();
        m.from = ID;
        m.fromName = NAME;
        m.to = p.getUUID();
        m.toName = name;
        m.player = true;
        m.text = "WEZWANIE DO SĄDU\nSprawa nr " + c.id + "\n\nWzywamy: " + name + "\nZa: " + (c.crime.length() > 90 ? c.crime.substring(0, 88) + "..." : c.crime) + "\nDo zapłaty: " + sum + " zł\n\nMasz 60 minut. Zapłać albo kłóć się przy stole sędziego. Po terminie kara będzie podwójna.";
        MailData mail = MailData.get(level);
        if (mail.boxes.containsKey(p.getUUID()) || Places.nearest(level, p.blockPosition(), 200, PostBlockEntity.class) != null) {
            mail.post(m, level.getServer().overworld().getGameTime());
            Drogi.say(p, "§9Policja Cię nie dogoniła, ale zapisała numery. §fSąd wysłał Ci wezwanie pocztą.");
        } else {
            ItemHandlerHelper.giveItemToPlayer(p, LetterItem.received(m));
            Drogi.say(p, "§9Policja Cię nie dogoniła, ale zapisała numery. §fNie masz skrzynki, więc listonosz wręczył Ci wezwanie do sądu.");
        }
        News.add(level, "Pościg ulicami Kablowa! Kierowca uciekł, ale dostanie wezwanie do sądu.");
        return true;
    }

    /** Konczy sprawe, ktorej minal termin. */
    void expire(Case c, Player p) {
        if (c.stage == OFFERED) {
            accept(p);
            return;
        }
        close(c);
        Drogi.say(p, "§cSprawa nr " + c.id + ": termin minął. §fKara rośnie dwa razy.");
        Police.charge(p, c.sum * 2, "Zaległa kara", c.crime);
    }

    /** Raz na sekunde. */
    static void tick(ServerLevel level) {
        Court d = get(level);
        for (Case c : List.copyOf(d.cases)) if (level.getGameTime() >= c.due && level.getPlayerByUUID(c.who) instanceof Player p) d.expire(c, p);
        for (UUID id : List.copyOf(d.soon.keySet())) {
            if (d.soon.merge(id, -1, Integer::sum) > 0) continue;
            d.soon.remove(id);
            if (!(level.getPlayerByUUID(id) instanceof Player p)) continue;
            CourtBlockEntity court = Places.nearest(level, p.blockPosition(), 12, CourtBlockEntity.class);
            List<Case> l = d.of(id).stream().filter(c -> c.stage == SUMMONED).toList();
            if (court == null || l.isEmpty()) continue;
            if (court.sits(p)) court.hear(l.getLast(), p);
            else d.offerReturn(p);
        }
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("mandat")
                .then(Commands.literal("przyjmuje").executes(c -> run(c.getSource().getPlayerOrException(), 0)))
                .then(Commands.literal("odmawiam").executes(c -> run(c.getSource().getPlayerOrException(), 1)))
                .then(Commands.literal("powrot").executes(c -> run(c.getSource().getPlayerOrException(), 2)))
                .then(Commands.literal("daj").requires(s -> s.hasPermission(2)).executes(c -> run(c.getSource().getPlayerOrException(), 3)))
                .then(Commands.literal("wezwanie").requires(s -> s.hasPermission(2)).executes(c -> run(c.getSource().getPlayerOrException(), 4))));
    }

    private static int run(ServerPlayer p, int what) {
        Court d = get(p.serverLevel());
        boolean ok = switch (what) {
            case 0 -> d.accept(p);
            case 1 -> d.refuse(p);
            case 2 -> d.goBack(p);
            case 3 -> offer(p, "mandat próbny", Police.FINE);
            default -> summon(p, "próba", Police.FINE * 2);
        };
        if (what < 2 && ok) p.closeContainer();
        if (!ok) Drogi.say(p, what > 2 ? "§eW okolicy nie ma sądu. Postaw go planem sądu." : what == 2 ? "§eNie masz dokąd wracać." : "§eNie masz teraz żadnego mandatu.");
        return ok ? 1 : 0;
    }
}
