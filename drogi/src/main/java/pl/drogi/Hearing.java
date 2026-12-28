package pl.drogi;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Rozprawa: trzy rundy klotni. Najlepiej dziala odpowiedz, ktora pasuje do humoru sedziego. */
final class Hearing implements ClickMenu.Shop {
    static final int ROUNDS = 3, COSTS = 5;
    private static final int[] SLOTS = {10, 12, 14, 16};
    /** Humory po kolei: surowy, znudzony, ciekawy, rozbawiony. */
    private static final String[] MOODS = {"§cSędzia marszczy brwi i stuka młotkiem", "§7Sędzia ziewa i patrzy na zegar", "§bSędzia poprawia okulary i czyta akta", "§aSędzia ledwo powstrzymuje śmiech"};
    /** Odpowiedzi w tej samej kolejnosci: przeprosiny, krotko, dowod, zart. */
    private static final String[][] REPLIES = {
            {"Przepraszam, to się więcej nie powtórzy.", "Wysoki Sądzie, głupio wyszło. Przepraszam.", "Obiecuję jeździć spokojniej."},
            {"Krótko: nie zgadzam się.", "To nie ja. Tyle ode mnie.", "Proszę o szybki wyrok."},
            {"Mam nagranie z kamerki w aucie.", "Znak zasłaniało drzewo, oto zdjęcie.", "Radar nie miał przeglądu, oto dokument."},
            {"Goniła mnie kura!", "Wiozłem hot dogi, stygły!", "Auto samo chciało zobaczyć sąd!"}};
    /** Odpowiedz, ktora w danym humorze tylko szkodzi. */
    private static final int[] WORST = {3, 2, 3, 1};
    private static final String[] POLICE = {"Policjant: Wszystko widziałem na własne oczy!", "Policjant: Wysoki Sądzie, on się jeszcze uśmiechał!", "Policjant: Mam to w notatniku, strona trzecia!"};

    private final CourtBlockEntity court;
    final Court.Case c;
    private final List<Integer> order = new ArrayList<>(List.of(0, 1, 2, 3));
    private int variant;
    private String verdict;

    Hearing(CourtBlockEntity court, Court.Case c, Player p) {
        this.court = court;
        this.c = c;
        shuffle(p);
    }

    private void shuffle(Player p) {
        for (int i = 3; i > 0; i--) Collections.swap(order, i, p.getRandom().nextInt(i + 1));
        variant = p.getRandom().nextInt(3);
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        if (verdict != null) {
            v.setItem(13, ClickMenu.label(new ItemStack(Items.MACE), "§6Wyrok", verdict, "§7Zamknij okno"));
            return;
        }
        v.setItem(3, ClickMenu.label(new ItemStack(Items.PAPER), "§eSprawa nr " + c.id, "§fZa: " + c.crime, "§6Kara: " + c.sum + " zł", "§9" + POLICE[c.round % POLICE.length]));
        v.setItem(5, ClickMenu.label(new ItemStack(Items.PLAYER_HEAD), MOODS[c.mood], "§fRunda " + (c.round + 1) + " z " + ROUNDS, "§7Dobierz odpowiedź do humoru sędziego"));
        for (int i = 0; i < 4; i++) v.setItem(SLOTS[i], ClickMenu.label(new ItemStack(Items.WRITABLE_BOOK), "§f" + REPLIES[order.get(i)][variant], "§7Kliknij, żeby to powiedzieć"));
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        for (int i = 0; i < 4; i++) if (SLOTS[i] == slot) {
            answer(order.get(i), p);
            return;
        }
    }

    void answer(int reply, Player p) {
        Court all = Court.get((net.minecraft.server.level.ServerLevel) p.level());
        if (verdict != null || !all.has(c)) return;
        Drogi.say(p, "§e" + p.getName().getString() + ": §f" + REPLIES[reply][variant]);
        boolean good = reply == c.mood, bad = reply == WORST[c.mood];
        c.score += good ? 1 : bad ? -1 : 0;
        Drogi.say(p, good ? "§aSędzia: §fHm, to mnie przekonuje." : bad ? "§cSędzia: §fProszę się nie ośmieszać!" : "§7Sędzia: §fZapisuję.");
        p.level().playSound(null, court.getBlockPos(), good ? SoundEvents.VILLAGER_YES : bad ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_AMBIENT, SoundSource.NEUTRAL, 1, 0.8F);
        c.round++;
        c.mood = p.getRandom().nextInt(4);
        all.setDirty();
        shuffle(p);
        if (c.round >= ROUNDS) finish(all, p);
    }

    static int sentence(int sum, int score) {
        return score >= 2 ? 0 : score == 1 ? (sum + 1) / 2 : score == 0 ? sum : score == -1 ? sum + COSTS : sum * 2 + COSTS;
    }

    private void finish(Court all, Player p) {
        int due = sentence(c.sum, c.score);
        all.close(c);
        String who = p.getName().getString();
        verdict = due == 0 ? "§aNiewinny! Nic nie płacisz" : due < c.sum ? "§eKara zmniejszona do " + due + " zł" : due == c.sum ? "§eWinny. Kara zostaje: " + due + " zł"
                : c.score == -1 ? "§cWinny. Kara i koszty sądu: " + due + " zł" : "§cWinny i jeszcze obraził sąd! " + due + " zł";
        Drogi.say(p, "§6Wyrok: " + verdict + "§f.");
        if (due > 0) Police.charge(p, due, "Wyrok sądu", c.crime);
        News.add(p.level(), due == 0 ? "Sąd uniewinnił: " + who + ". Policjant wyszedł obrażony." : c.score < -1 ? who + " obraża sąd i płaci podwójnie!" : "Sąd wydał wyrok. " + who + " płaci " + due + " zł.");
        p.level().playSound(null, court.getBlockPos(), SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.6F, 1.6F);
        all.offerReturn(p);
    }

    @Override
    public boolean near(Player p) {
        return court.near(p);
    }
}
