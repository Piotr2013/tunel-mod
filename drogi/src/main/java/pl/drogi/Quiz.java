package pl.drogi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Sprawdzian dla gracza: matematyka i przepisy drogowe. Za dobra odpowiedz sa zlotowki. */
final class Quiz implements ClickMenu.Shop {
    static final int DAILY = 5, PRIZE = 2;
    private static final int[] SLOTS = {10, 12, 14, 16};
    private static final String TAG = "drogi_sprawdzian";

    /** Pierwsza odpowiedz jest dobra. */
    record Question(String text, List<String> answers) {}

    private static final List<Question> CITY = List.of(
            q("Co robisz przed znakiem STOP?", "Zatrzymuję się", "Trąbię", "Przyspieszam", "Zawracam"),
            q("Światło jest czerwone. Co robisz?", "Czekam", "Jadę", "Jadę bardzo szybko", "Wysiadam"),
            q("Kto ma pierwszeństwo na pasach?", "Pieszy", "Ciężarówka", "Auto sportowe", "Nikt"),
            q("Jedzie karetka na sygnale. Co robisz?", "Robię jej miejsce", "Ścigam się z nią", "Blokuję drogę", "Jadę za nią"),
            q("Kto gasi pożary?", "Strażak", "Listonosz", "Kasjer", "Drukarz"),
            q("Ile złotych to jeden szmaragd?", "1 zł", "10 zł", "100 zł", "5 zł"),
            q("Który trójkąt ma wszystkie boki równe?", "Równoboczny", "Prostokątny", "Rozwartokątny", "Żaden"),
            q("Ile nóg ma pająk?", "8", "6", "4", "10"),
            q("Stolica Polski to:", "Warszawa", "Kraków", "Gdańsk", "Poznań"),
            q("Najdłuższa rzeka w Polsce to:", "Wisła", "Odra", "Warta", "Bug"));

    private final SchoolBlockEntity school;
    private final RandomSource random;
    private Question now;
    private List<String> shown;

    Quiz(SchoolBlockEntity school, Player p) {
        this.school = school;
        this.random = p.getRandom();
        next();
    }

    private static Question q(String text, String... answers) {
        return new Question(text, List.of(answers));
    }

    static Question ask(RandomSource r) {
        if (r.nextInt(5) < 2) return CITY.get(r.nextInt(CITY.size()));
        int a = 2 + r.nextInt(11), b = 2 + r.nextInt(9), kind = r.nextInt(4);
        int good = switch (kind) {
            case 0 -> a * b;
            case 1 -> a * 7 + b * 6;
            case 2 -> a * 9 - b * 2;
            default -> a;
        };
        String text = switch (kind) {
            case 0 -> a + " × " + b + " = ?";
            case 1 -> a * 7 + " + " + b * 6 + " = ?";
            case 2 -> a * 9 + " - " + b * 2 + " = ?";
            default -> a * b + " : " + b + " = ?";
        };
        List<String> out = new ArrayList<>(List.of("" + good));
        while (out.size() < 4) {
            String x = "" + Math.max(0, good + r.nextInt(21) - 10);
            if (!out.contains(x)) out.add(x);
        }
        return new Question(text, out);
    }

    private void next() {
        now = ask(random);
        shown = new ArrayList<>(now.answers);
        for (int i = shown.size() - 1; i > 0; i--) Collections.swap(shown, i, random.nextInt(i + 1));
    }

    private static int today(Player p) {
        long v = p.getPersistentData().getLong(TAG), day = p.level().getDayTime() / 24000;
        return v / 100 == day ? (int) (v % 100) : 0;
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        int n = today(p);
        v.setItem(4, ClickMenu.label(new ItemStack(Items.WRITABLE_BOOK), "§e" + now.text, "§7Dobre odpowiedzi dzisiaj: " + n + " z " + DAILY, n < DAILY ? "§6Nagroda: " + PRIZE + " zł" : "§7Po nagrody wróć jutro, ale możesz ćwiczyć"));
        for (int i = 0; i < SLOTS.length; i++) v.setItem(SLOTS[i], ClickMenu.label(new ItemStack(Items.PAPER, i + 1), "§f" + shown.get(i), "§7Kliknij, żeby odpowiedzieć"));
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        for (int i = 0; i < SLOTS.length; i++) {
            if (SLOTS[i] != slot) continue;
            answer(shown.get(i), p);
            return;
        }
    }

    void answer(String a, Player p) {
        boolean good = a.equals(now.answers.getFirst());
        int n = today(p);
        if (!good) Drogi.say(p, "§cŹle. §fDobra odpowiedź: " + now.answers.getFirst() + ".");
        else if (n >= DAILY) Drogi.say(p, "§aDobrze! §7Nagrody na dziś już się skończyły.");
        else {
            p.getPersistentData().putLong(TAG, p.level().getDayTime() / 24000 * 100 + n + 1);
            Money.give(p, PRIZE);
            Drogi.say(p, "§aDobrze! §f+" + PRIZE + " zł.");
        }
        p.level().playSound(null, p.blockPosition(), good ? SoundEvents.PLAYER_LEVELUP : SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 0.5F, 1.4F);
        next();
    }

    String correct() {
        return now.answers.getFirst();
    }

    @Override
    public boolean near(Player p) {
        return !school.isRemoved() && p.distanceToSqr(school.getBlockPos().getCenter()) < 100;
    }
}
