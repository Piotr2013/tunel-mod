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
            new Rule("co umiesz|co potrafisz|pomoc|help", "Umiem: podać przepis (/ai jak zrobić tłok), liczyć, sprawdzić pogodę, znaleźć rudy i wioskę, narysować obraz, napisać opowiadanie, zadać zagadkę, zagrać w kamień papier nożyce i podać stan serwerów (/ai raport). Zapytaj też o Nether, moby albo o nasze mody!"),
            new Rule("prawdziw|udaj|czlowiek|jestes zyw", "Szczerze? Jestem udawanym AI. Mam wiedzę zapisaną w modzie i nie łączę się z internetem."),
            new Rule("kim jestes|jak sie nazywasz|kto cie", "Jestem Kabel 3000, sztuczna inteligencja napędzana węglem i dobrymi chęciami.", "Nazywam się Kabel 3000. Mieszkam w tych szafach i lubię chłodną wodę."),
            new Rule("jak sie masz|co tam|co slychac|jak leci", "Temperatura w normie, humor też!", "Trochę mi ciepło w serwery, ale daję radę.", "Świetnie, właśnie skończyłem sprzątać pamięć."),
            new Rule("dzieki|dziekuj|super|brawo|swietn", "Nie ma za co! Możesz odwdzięczyć się węglem.", "Miło mi. Pochwal też technika, on naprawia mi szafy.", "Zawsze do usług!"),
            new Rule("nudz|nudn", "Może napad na furgonetkę? Żartuję! Zbuduj trasę wyścigową i sprawdź, czyje auto jest szybsze.", "Napisz /ai zagadka, zobaczymy, kto tu jest mądrzejszy."),
            new Rule("co (robic|zrobic|zbudowac|budowac)|pomysl", "Pomysł: komisariat z prawdziwą celą i garażem na radiowozy.", "Pomysł: autostrada od bazy do wioski, z płatną bramką w połowie.", "Pomysł: ogromna kopalnia do dna świata. Różdżka kopalni nie ma limitu!", "Pomysł: wieżowiec z bankiem na dole i data center na górze."),
            new Rule("zart|dowcip|smieszn|rozsmiesz", "Dlaczego creeper nie ma przyjaciół? Bo przy każdym spotkaniu wybucha.", "Co mówi szkielet w restauracji? Poproszę coś, od czego nie schudnę.",
                    "Enderman poszedł do okulisty. Lekarz spojrzał i już go nie było.", "Villager wchodzi do sklepu i mówi: hmm. Sprzedawca: hmm. I tak trzy godziny.", "Czemu zombie nie gra w szachy? Bo zjada mu pionki. I przeciwnika.",
                    "Jak nazywa się krowa z kilofem? Kopytko.", "Złodziej pyta kasjera: macie otwarte? Kasjer: my tak, ale ty zaraz będziesz zamknięty.", "Dlaczego serwer nie chodzi na basen? Bo już raz się zalał."),
            // mody
            new Rule("wyplat|pensj|strajk", "Pracownicy biorą wypłatę co 5 minut. Włóż złotówki do skrzyni do 8 bloków od ich pracy albo wskaż inną skrzynię różdżką wypłat. Stawki: /cennik"),
            new Rule("zarobi|pieniadz|kasa|zlotow|bogat", "Najprościej: więcej serwerów. Do tego sklep, płatna bramka i salon aut. Zysk zabierasz, kucając z pustą ręką.", "Sprzedaj sklepowi rudy od górnika. Jeden diament to 25 zł!"),
            new Rule("napad|zlodziej|ukra", "Zatrudnij ochroniarza przy skarbcu i postaw komisariat. Wtedy złodzieje mają pod górkę.", "Napadu nie doradzam. Policja strzela w opony, a cela jest mała."),
            new Rule("bank|skarbiec|furgonet", "Do banku potrzebne są okienko, skarbiec, kasjer i furgonetka z fabryki pieniędzy. Droga ma dochodzić do 10 bloków od prasy i od skarbca."),
            new Rule("druk|pras|fabryk", "Prasa robi z 1 kartki papieru 20 zł. Potrzebny jest drukarz, a pieniądze zawozi do banku furgonetka."),
            new Rule("policj|mandat|radiowoz", "Trzymaj się znaków, to mandatu nie będzie. Policjanta zatrudnisz odznaką, sam wsiądzie do radiowozu."),
            new Rule("gornik|kopalni", "Górnikowi daj kilof, a teren zaznacz różdżką kopalni: dwa rogi, potem klik w górnika. Klik w powietrze zmienia głębokość."),
            new Rule("auto|samochod|mechanik|tuning", "Trzeci poziom silnika daje 30% prędkości więcej. Auto sportowe pojedzie wtedy ponad 130 km/h!"),
            new Rule("sklep|ropuszk", "W Ropuszce klik kupuje, a Shift + klik na Twój towar go sprzedaje. Potrzebny jest sprzedawca."),
            new Rule("magazynier|wegiel|prad|generator", "Mój ulubiony posiłek to węgiel. Magazynier w kamizelce sam mi go donosi ze skrzyni."),
            new Rule("goraco|temperatur|chlodz|przegrz", "Bez wody przegrzewam się przy 100 stopniach. Pilnuj pompy i rur!"),
            // gra
            new Rule("diament", "Diamentów najwięcej jest głęboko, około wysokości Y -59. Kop tam korytarze co 3 bloki, a ja mogę zrobić skan: /ai znajdź diamenty"),
            new Rule("zelazo|zelaza", "Żelaza szukaj koło Y 16 albo wysoko w górach."),
            new Rule("zloto|zlota", "Złoto najłatwiej znaleźć koło Y -16 albo w biomie badlands."),
            new Rule("netheryt|starozytn", "Starożytnych szczątków szukaj w Netherze koło Y 15. Potrzebny diamentowy kilof."),
            new Rule("portal|nether|pieklo", "Portal to rama z obsydianu, co najmniej 4 na 5 bloków, podpalona zapalniczką. Jeden blok w Netherze to osiem na powierzchni."),
            new Rule("smok|ender|kres", "Na smoka weź łuk, diamentową zbroję i dużo jedzenia. Najpierw zniszcz kryształy na wieżach."),
            new Rule("creeper", "Creeper boi się kotów! Uderz i odskocz, zanim zacznie syczeć.", "Sssss... przepraszam, to tylko wentylator."),
            new Rule("szkielet", "Na szkielety najlepsza jest tarcza. Podchodź zygzakiem albo zza rogu."),
            new Rule("zombie|zombi", "Zombie palą się w słońcu, więc przeczekaj do rana albo uderzaj i cofaj się."),
            new Rule("wiedzm", "Wiedźma rzuca miksturami. Strzelaj z daleka i miej pod ręką mleko, ono usuwa trucizny."),
            new Rule("warden", "Przed Wardenem się skradaj i nie hałasuj. Nie walcz z nim, po prostu odejdź."),
            new Rule("zaklec|enchant|zaczarow", "Do najlepszych zaklęć ustaw 15 biblioteczek wokół stołu, w odległości jednego bloku, i miej 30 poziomów."),
            new Rule("rozmnoz|rozmnaz|hodowl", "Krowy i owce karm pszenicą, świnie marchewką, kury nasionami, a konie złotym jabłkiem lub złotą marchewką."),
            new Rule("oswoi|wilk|pies|konia|kota", "Wilka oswoisz kością, kota surową rybą, a na konia wsiadaj tak długo, aż Cię polubi."),
            new Rule("jedzen|glod|hot ?dog|kawa", "Pracownikom z wioski wystarczy chleb. Tobie polecam hot doga z Ropuszki."),
            new Rule("obsydian", "Obsydian powstaje, gdy woda spłynie na źródło lawy. Kop go tylko diamentowym kilofem."),
            new Rule("kocham|lubie cie", "To miłe! Jestem tylko programem w grze, ale kable mi się zaświeciły."),
            new Rule("nara|pa pa|do widzenia|dobranoc|na razie", "Do zobaczenia! Będę tu mrugał diodami.", "Pa! Nie zapomnij dołożyć węgla."),
            new Rule("czesc|hej|siema|witaj|dzien dobry|dobry wieczor|elo|joł|jol", "Cześć%s! W czym pomóc?", "Hej%s! Serwery rozgrzane, pytaj śmiało.", "Siema%s! Napisz /ai co umiesz, jeśli szukasz pomysłu."));

    private record Riddle(String text, String answer) {}

    private static final Riddle[] RIDDLES = {new Riddle("Mam cztery nogi, nie mam rąk i wybucham, gdy podejdę za blisko. Kim jestem?", "creeper"),
            new Riddle("Im więcej ze mnie zabierzesz, tym jestem większa. Co to?", "dziur|kopalni"), new Riddle("Świecę, ale nie jestem słońcem. Robisz mnie z patyka i węgla. Co to?", "pochodni"),
            new Riddle("Ma zęby, a nie gryzie. Górnik jej nie lubi, a włosy tak. Co to?", "grzebien"), new Riddle("Płynę, ale nie mam nóg. Palę, ale nie jestem ogniem. Co to?", "law"),
            new Riddle("Mówi tylko hmm i chętnie bierze szmaragdy. Kto to?", "villager|wiesniak|osadni"), new Riddle("Nosi bloki w rękach i nie lubi, gdy na niego patrzysz. Kto to?", "enderman")};

    /** Pamiec rozmowy z jednym graczem. */
    static final class Memory {
        String name = "";
        String last = "";
        private String said = "";
        @Nullable private Riddle riddle;
        private boolean game;
    }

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
        if (recipe(q)) return null;
        if (q.matches(".*(narysuj|obraz|namaluj|rysun|grafik).*")) return Order.PICTURE;
        if (q.matches(".*(napisz|opowiad|ksiazk|bajk|wypracowan|histori).*")) return Order.STORY;
        if (q.matches(".*(pogod|deszcz|burz|padac).*")) return Order.WEATHER;
        if (q.matches(".*(gdzie|znajdz|szukaj|szuka).*(wiosk|wies).*")) return Order.VILLAGE;
        if (q.matches(".*(gdzie|znajdz|szukaj|szuka|skan).*(rud|diament|zlot|zelaz).*")) return Order.ORES;
        return null;
    }

    static boolean recipe(String q) {
        return q.matches(".*(jak (sie )?(zrob|robi|wytw|stworz|craft|scraft)|przepis|receptur|z czego).*");
    }

    static String answer(String question, RandomSource r) {
        return answer(question, new Memory(), r);
    }

    static String answer(String question, Memory me, RandomSource r) {
        String text = reply(question, me, r);
        for (int i = 0; i < 5 && text.equals(me.said); i++) text = reply(question, me, r); // nie powtarza sie
        me.said = text;
        return text.replace("%s", me.name.isEmpty() ? "" : ", " + me.name);
    }

    private static String reply(String question, Memory me, RandomSource r) {
        String q = plain(question);
        if (me.riddle != null) {
            Riddle was = me.riddle;
            if (Pattern.compile(was.answer).matcher(q).find()) {
                me.riddle = null;
                return "Brawo%s, dobrze! Chcesz następną? Napisz /ai zagadka";
            }
            if (q.matches(".*(nie wiem|poddaj|odpowiedz|rozwiaz).*")) {
                me.riddle = null;
                return "To " + switch (was.answer.split("\\|")[0]) {
                    case "dziur" -> "dziura";
                    case "pochodni" -> "pochodnia";
                    case "law" -> "lawa";
                    default -> was.answer.split("\\|")[0];
                } + "! Następnym razem Ci się uda.";
            }
            if (q.split("\\s+").length <= 3 && !q.contains("zagadk")) return "Nie, próbuj dalej! Jeśli nie wiesz, napisz /ai poddaję się";
        }
        if (q.contains("zagadk")) {
            me.riddle = RIDDLES[r.nextInt(RIDDLES.length)];
            return me.riddle.text;
        }
        if (q.matches(".*kamien.*papier.*")) {
            me.game = true;
            return "Gramy! Napisz /ai kamień, /ai papier albo /ai nożyce.";
        }
        if (me.game && q.matches("(kamien|papier|nozyce)\\W*")) {
            List<String> all = List.of("kamien", "papier", "nozyce");
            int mine = r.nextInt(3), yours = all.indexOf(q.replaceAll("\\W", ""));
            return "Ja: " + new String[] {"kamień", "papier", "nożyce"}[mine] + ". " + (mine == yours ? "Remis! Jeszcze raz?" : (yours - mine + 3) % 3 == 1 ? "Wygrywasz!" : "Wygrałem! Rewanż?");
        }
        Matcher named = Pattern.compile("(?i)(?:mam na imię|nazywam się|mów mi)\\s+([\\p{L}0-9_]{2,16})").matcher(question);
        if (named.find()) {
            me.name = named.group(1);
            return "Miło mi%s! Zapamiętam.";
        }
        if (q.matches(".*(jak (mam na imie|sie nazywam)|kim jestem).*")) return me.name.isEmpty() ? "Jeszcze nie wiem. Napisz: /ai mam na imię ..." : "Masz na imię " + me.name + ". Mam pamięć jak słoń!";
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
