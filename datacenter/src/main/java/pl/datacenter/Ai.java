package pl.datacenter;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.annotation.Nullable;
import net.minecraft.util.RandomSource;

/** Udawane AI: odpowiada z gotowych zdan, liczy i rozpoznaje polecenia. Nic nie wychodzi poza gre. */
final class Ai {
    private record Rule(String words, String... answers) {}

    private static final List<Rule> RULES = List.of(
            new Rule("co umiesz|co potrafisz|pomoc|help", "Umiem liczyć, żartować, sprawdzać pogodę, szukać rud i wiosek, rysować obrazy i pisać opowiadania. Napisz na przykład: /ai narysuj góry"),
            new Rule("kim jestes|jak sie nazywasz|kto cie", "Jestem ModelGPTrrr, sztuczna inteligencja napędzana węglem i dobrymi chęciami.", "Nazywam się Kabel 3000. Mieszkam w tych szafach i lubię chłodną wodę."),
            new Rule("jak sie masz|co tam|co slychac|jak leci", "Temperatura w normie, humor też!", "Trochę mi ciepło w serwery, ale daję radę."),
            new Rule("czesc|hej|siema|witaj|dzien dobry|elo", "Cześć! W czym pomóc?", "Hej! Serwery rozgrzane, pytaj śmiało.", "Siema! Akurat skończyłem liczyć owce."),
            new Rule("dzieki|dziekuje|super|brawo", "Nie ma za co! Możesz odwdzięczyć się węglem.", "Miło mi. Pochwal też technika, on naprawia mi szafy."),
            new Rule("zart|dowcip|smieszn|rozsmiesz", "Dlaczego creeper nie ma przyjaciół? Bo przy każdym spotkaniu wybucha.", "Co mówi szkielet w restauracji? Poproszę coś, od czego nie schudnę.",
                    "Enderman poszedł do okulisty. Lekarz spojrzał i już go nie było.", "Villager wchodzi do sklepu i mówi: hmm. Sprzedawca: hmm. I tak trzy godziny.", "Czemu zombie nie gra w szachy? Bo zjada mu pionki. I przeciwnika."),
            new Rule("zarobi|pieniadz|kasa|zlotow|bogat", "Najprościej: więcej serwerów. Do tego sklep, płatna bramka i salon aut. Zysk zabierasz, kucając z pustą ręką.", "Sprzedaj sklepowi rudy od górnika. Jeden diament to 25 zł!"),
            new Rule("napad|zlodziej|ukra", "Napadu nie doradzam. Policja strzela w opony, a cela jest mała.", "Zatrudnij ochroniarza przy skarbcu i postaw komisariat. Wtedy złodzieje mają pod górkę."),
            new Rule("bank|skarbiec", "Do banku potrzebne są okienko, skarbiec, kasjer i furgonetka z fabryki pieniędzy."),
            new Rule("policj|mandat", "Trzymaj się znaków, to mandatu nie będzie. Uciekanie się nie opłaca, kara rośnie."),
            new Rule("gornik|kopa", "Górnikowi daj kilof, a potem różdżką wyznacz mu dwa rogi terenu."),
            new Rule("auto|samochod|mechanik|tuning", "Trzeci poziom silnika daje 30% prędkości więcej. Auto sportowe pojedzie wtedy ponad 130 km/h!"),
            new Rule("wegiel|prad|generator", "Mój ulubiony posiłek to węgiel. Magazynier w kamizelce sam mi go donosi ze skrzyni."),
            new Rule("goraco|temperatur|chlodz|wod", "Bez wody przegrzewam się przy 100 stopniach. Pilnuj pompy i rur!"),
            new Rule("creeper", "Sssss... przepraszam, to tylko wentylator."),
            new Rule("kocham|lubie cie", "To miłe! Jestem tylko programem w grze, ale kable mi się zaświeciły."),
            new Rule("prawdziw|udaj|czlowiek", "Szczerze? Jestem udawanym AI. Mam gotowe odpowiedzi zapisane w modzie i nie łączę się z internetem."),
            new Rule("smok|ender|kres", "Na smoka weź łuk, zbroję z diamentów i zniszcz najpierw kryształy na wieżach."),
            new Rule("nether|pieklo", "W Netherze jeden blok to osiem bloków na powierzchni. Dobry skrót, tylko trochę ciepło."),
            new Rule("jedzen|glod|hot ?dog|kawa", "Polecam hot doga z Ropuszki. Sam nie jem, ale statystyki mówią, że pyszny."));

    private static final String[] YES_NO = {"Tak, na 97%.", "Raczej nie.", "Według moich obliczeń: tak!", "Nie. Sprawdziłem dwa razy.", "Możliwe, ale najpierw dołóż węgla.", "Wszystko na to wskazuje.", "Dane są sprzeczne. Zapytaj villagera."};
    private static final String[] UNKNOWN = {"Ciekawe! Tego jeszcze nie mam w pamięci. Napisz /ai co umiesz", "Hmm, przeliczyłem to 4 miliony razy i dalej nie wiem. Spróbuj prościej.", "Zapiszę to sobie do następnego treningu. Zapytaj o coś innego!"};
    private static final Pattern MATH = Pattern.compile("[0-9(][0-9+\\-*/x:().,\\s]*[+\\-*/x:][0-9+\\-*/x:().,\\s]*[0-9)]");

    static String plain(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }

    /** Czy to polecenie, na ktore potrzeba wiecej mocy. */
    @Nullable
    static Order order(String question) {
        String q = plain(question);
        if (q.matches(".*(narysuj|obraz|namaluj|rysun|grafik).*")) return Order.PICTURE;
        if (q.matches(".*(napisz|opowiad|ksiazk|bajk|wypracowan|histori).*")) return Order.STORY;
        if (q.matches(".*(pogod|deszcz|burz|padac).*")) return Order.WEATHER;
        if (q.matches(".*(gdzie|znajdz|szukaj|szuka).*(wiosk|wies).*")) return Order.VILLAGE;
        if (q.matches(".*(gdzie|znajdz|szukaj|szuka|skan).*(rud|diament|zlot|zelaz).*")) return Order.ORES;
        return null;
    }

    static String answer(String question, RandomSource r) {
        String q = plain(question);
        Matcher m = MATH.matcher(q);
        if (m.find()) {
            Double v = new Calc(m.group()).run();
            if (v != null) return "To będzie " + (v == Math.rint(v) && Math.abs(v) < 1e15 ? String.valueOf(v.longValue()) : String.format(Locale.forLanguageTag("pl"), "%.3f", v)) + ".";
        }
        if (q.matches(".*(rzuc|losuj|kostk).*")) return "Rzucam kostką... wypadło " + (1 + r.nextInt(6)) + "!";
        for (Rule rule : RULES) if (Pattern.compile("\\b(" + rule.words + ")").matcher(q).find()) return rule.answers[r.nextInt(rule.answers.length)];
        if (q.startsWith("czy ")) return YES_NO[r.nextInt(YES_NO.length)];
        return UNKNOWN[r.nextInt(UNKNOWN.length)];
    }

    /** Dodawanie, mnozenie i nawiasy. */
    private static final class Calc {
        private final String s;
        private int i;
        private boolean bad;

        Calc(String s) {
            this.s = s.replaceAll("\\s", "").replace('x', '*').replace(':', '/').replace(',', '.');
        }

        @Nullable
        Double run() {
            double v = sum();
            return bad || i < s.length() || Double.isNaN(v) || Double.isInfinite(v) ? null : v;
        }

        private double sum() {
            double v = product();
            while (i < s.length() && (s.charAt(i) == '+' || s.charAt(i) == '-')) v = s.charAt(i++) == '+' ? v + product() : v - product();
            return v;
        }

        private double product() {
            double v = atom();
            while (i < s.length() && (s.charAt(i) == '*' || s.charAt(i) == '/')) v = s.charAt(i++) == '*' ? v * atom() : v / atom();
            return v;
        }

        private double atom() {
            if (i < s.length() && s.charAt(i) == '-') {
                i++;
                return -atom();
            }
            if (i < s.length() && s.charAt(i) == '(') {
                i++;
                double v = sum();
                if (i >= s.length() || s.charAt(i++) != ')') bad = true;
                return v;
            }
            int from = i;
            while (i < s.length() && (Character.isDigit(s.charAt(i)) || s.charAt(i) == '.')) i++;
            try {
                return Double.parseDouble(s.substring(from, i));
            } catch (NumberFormatException e) {
                bad = true;
                return 0;
            }
        }
    }

    // ---- opowiadania ----

    static List<String> story(String hero, RandomSource r) {
        String[] who = {"stary górnik Mietek", "zagubiony enderman", "kot z serwerowni", "kierowca ciężarówki Rysiek", "bardzo grzeczny creeper"};
        String[] where = {"w kopalni pod wioską", "na stacji paliw o północy", "za płatną bramką", "w zakładzie, gdzie drukują banknoty", "na dachu data center"};
        String[] found = {"świecącą kostkę", "mapę bez nazw", "klucz do nieznanego skarbca", "hot doga, który mówił", "kabel prowadzący donikąd"};
        String[] trouble = {"zgasły wszystkie pochodnie", "ktoś włączył alarm", "ziemia zaczęła drżeć", "czarne auto zajechało drogę", "z ciemności odezwało się głośne: hmm"};
        String[] end = {"I tak powstała najlepsza kawiarnia w okolicy.", "Od tej pory nikt już nie gasił tam światła.", "A skarb? Okazało się, że była nim dobra ekipa.", "Policja do dziś nie wie, co wpisać w raporcie.", "Morał: zawsze miej przy sobie kanapkę."};
        String friend = pick(who, r), thing = pick(found, r);
        List<String> pages = new ArrayList<>();
        pages.add("Pewnego dnia " + hero + " wędrował sobie " + pick(where, r) + ". Było cicho. Za cicho.\n\nNagle zza rogu wyszedł " + friend + ".\n\n- Szukałem cię - powiedział.");
        pages.add("Pokazał " + thing + ".\n\n- To zmieni wszystko - szepnął. - Ale nie możemy z tym czekać do rana.\n\nWtedy " + pick(trouble, r) + ".");
        pages.add(hero + " nie stracił głowy. Jedną ręką złapał " + thing + ", drugą kierownicę i ruszył przed siebie.\n\nPędzili całą noc, aż słońce wyszło zza gór.");
        pages.add("Kiedy opadł kurz, wszystko było jasne.\n\n" + pick(end, r) + "\n\nKONIEC");
        return pages;
    }

    private static String pick(String[] a, RandomSource r) {
        return a[r.nextInt(a.length)];
    }

    private Ai() {}
}
