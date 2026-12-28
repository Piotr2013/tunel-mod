package pl.drogi;

import java.text.Normalizer;
import net.minecraft.util.RandomSource;

/** Jak mieszkaniec rozumie list i co odpisuje. Prosta analiza slow, bez zadnego serwisu z zewnatrz. */
final class Letters {
    enum Mood {
        RUDE("glup", "nienawidz", "brzyd", "idiot", "spadaj", "wynos", "smierdz", "okrad", "zniszcz", "beznadziej"),
        SORRY("przepras", "sorry", "sorki", "wybacz"),
        INVITE("zaprasz", "przyjdz", "wpadn", "spotk", "imprez", "odwiedz"),
        THANKS("dziek", "podziekow"),
        LOVE("kocham", "lubie", "super", "fajn", "najleps", "przyjac", "mily", "mila", "pozdraw"),
        WORK("prac", "robot", "zatrudn", "wyplat", "zarob", "pieniadz"),
        CITY("kablow", "miast", "drog", "budow", "sklep", "policj", "szpital"),
        QUESTION("?"),
        OTHER;

        private final String[] words;

        Mood(String... words) {
            this.words = words;
        }

        static Mood of(String text) {
            String t = Normalizer.normalize(text.toLowerCase(java.util.Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
            for (Mood m : values()) for (String w : m.words) if (t.contains(w)) return m;
            return OTHER;
        }

        boolean good() {
            return this == INVITE || this == THANKS || this == LOVE || this == SORRY;
        }
    }

    private static String pick(RandomSource r, String... all) {
        return all[r.nextInt(all.length)];
    }

    /** humor: ujemny, gdy ktos wczesniej pisal niemile. */
    static String answer(Mood m, int humor, String to, String gift, RandomSource r) {
        String hello = humor < 0 && m != Mood.SORRY ? "" + to + "," : pick(r, "Cześć " + to + "!", "Drogi " + to + "!", "Hej " + to + "!");
        String thanks = gift == null ? "" : pick(r, " Dziękuję za prezent: " + gift + ". Bardzo się przyda!", " Ale niespodzianka! " + gift + " to świetny prezent.");
        String body = switch (m) {
            case RUDE -> pick(r, "Zrobiło mi się przykro. Nie spodziewałem się po Tobie takiego listu.", "To nie było miłe! Pokażę ten list sąsiadom.", "Hrrm. Proszę, nie pisz do mnie więcej w ten sposób.");
            case SORRY -> humor < 0 ? pick(r, "Dobrze, wybaczam. Zapomnijmy o tym i zacznijmy od nowa.", "Przeprosiny przyjęte. Każdy ma czasem gorszy dzień.") : "Ale za co przepraszasz? Przecież nic się nie stało!";
            case INVITE -> humor < 0 ? "Nie przyjdę. Najpierw mnie przeproś." : pick(r, "Bardzo chętnie! Już zakładam buty i idę.", "Dziękuję za zaproszenie, zaraz będę!");
            case THANKS -> pick(r, "Nie ma za co! Zawsze chętnie pomogę.", "Drobiazg! Miło, że o mnie pamiętasz.");
            case LOVE -> pick(r, "Ale mi poprawiłeś humor! Też Cię bardzo lubię.", "Uśmiecham się od ucha do ucha. Kablowo ma szczęście, że tu jesteś!", "Powiesiłem Twój list na ścianie. Dziękuję!");
            case WORK -> pick(r, "Praca jest ciężka, ale ją lubię. Byle wypłata była na czas!", "Gdybyś miał dla mnie robotę, daj znać. Umiem prawie wszystko.", "Zbieram na coś ładnego, więc każda złotówka się liczy.");
            case CITY -> pick(r, "Kablowo rośnie w oczach! Sąsiedzi mówią tylko o tym, co nowego zbudujesz.", "Lubię nasze miasto. Przydałoby się jeszcze więcej drzew i ławek.", "Wieczorem, gdy palą się latarnie, jest tu najpiękniej.");
            case QUESTION -> pick(r, "Dobre pytanie! Muszę się nad tym zastanowić przy kawie.", "U mnie wszystko dobrze, dziękuję, że pytasz. A u Ciebie?", "Hrrm, tego nie wiem, ale zapytam sąsiadów.");
            case OTHER -> pick(r, "Miło dostać list! Rzadko ktoś do mnie pisze.", "Przeczytałem Twój list dwa razy. Napisz jeszcze!", "Dziękuję za list. Pozdrowienia dla Ciebie i sąsiadów.");
        };
        return hello + "\n\n" + body + thanks;
    }

    /** List, ktory mieszkaniec pisze sam z siebie. */
    static String own(String to, RandomSource r) {
        return "Cześć " + to + "!\n\n" + pick(r, "Piszę, bo podoba mi się, jak zmienia się Kablowo. Oby tak dalej!", "Wczoraj widziałem piękny zachód słońca nad drogą. Pomyślałem, że Ci o tym napiszę.",
                "Czy moglibyśmy mieć w mieście więcej kwiatów? Byłoby weselej.", "Znowu słyszałem syreny. Mam nadzieję, że złapali tych złodziei!", "Byłem dziś w sklepie i spotkałem połowę miasta. Musisz kiedyś z nami posiedzieć.",
                "Uczę się pisać listy i ten jest do Ciebie. Odpiszesz mi?");
    }

    private Letters() {}
}
