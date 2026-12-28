package pl.drogi;

/** Wyglad szyldu: kolor tablicy, kolor napisu, ikona i proponowana nazwa. */
public enum BoardStyle {
    PLAIN("Zwykły", 0xEDE6D6, 0x2A2622, null, ""), BANK("Bank", 0x1F2C55, 0xF2C84B, "skarbiec_przod", "Bank Kablowo"),
    POLICE("Policja", 0x2456B0, 0xFFFFFF, "komisariat_przod", "Komisariat Kablowo"), SHOP("Sklep", 0x2E8B57, 0xFFFFFF, "lada_przod", "Ropuszka"),
    DEALER("Salon aut", 0x2B2F3A, 0xE8E8F0, "salon_przod", "Salon aut"), GARAGE("Mechanik", 0xC8661E, 0x1E1A18, "podnosnik_przod", "Warsztat"),
    FUEL("Stacja paliw", 0xB3261E, 0xFFFFFF, "szyld_paliwo", "Stacja paliw"), PRESS("Fabryka", 0x2F5E4E, 0xDDF2DD, "prasa_przod", "Fabryka pieniędzy"),
    SERVERS("Data center", 0x11161F, 0x49D6F2, "szyld_ai", "Data Center Kablowo"), HOUSE("Dom", 0x6B4526, 0xF5E3C0, "szyld_dom", "Dom Piotra"),
    FIRE("Straż pożarna", 0xB01E1E, 0xFFFFFF, "remiza_przod", "Straż Pożarna Kablowo"), HOSPITAL("Szpital", 0x12805C, 0xFFFFFF, "szpital_przod", "Szpital Kablowo"),
    POST("Poczta", 0xF2C230, 0x1E3C82, "poczta_przod", "Poczta Kablowo"), SCHOOL("Szkoła", 0x8E2F2B, 0xFFF3D6, "szkola_przod", "Szkoła w Kablowie"),
    RESTAURANT("Restauracja", 0x3A2418, 0xFFC45A, "restauracja_przod", "Smaczne Kablowo"), TOWN_HALL("Urząd", 0xF4F0E6, 0xB01E2E, "urzad_przod", "Urząd Miasta Kablowo"), AIRPORT("Lotnisko", 0x24406E, 0xFFFFFF, "ladowisko", "Lotnisko Kablowo"), TRANSFER("Przeładunek", 0x3A3F48, 0xFFB43C, "przeladunek_ziemia", "Przeładunek"),
    COURT("Sąd", 0x2A1E3C, 0xF2D27A, "sad_przod", "Sąd Rejonowy Kablowo");

    public final String label;
    public final int board;
    public final int text;
    public final String icon;
    public final String name;

    BoardStyle(String label, int board, int text, String icon, String name) {
        this.label = label;
        this.board = board;
        this.text = text;
        this.icon = icon;
        this.name = name;
    }

    public static BoardStyle of(int i) {
        return values()[Math.floorMod(i, values().length)];
    }
}
