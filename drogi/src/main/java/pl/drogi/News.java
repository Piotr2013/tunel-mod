package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Co sie dzialo w miescie. Czyta to telefon i gazeta. */
final class News extends SavedData {
    private static final int MAX = 24;
    private static final String[] QUIET = {"W Kablowie spokojny dzień. Nikt nic nie ukradł.", "Kura przeszła przez pasy. Kierowcy zachowali się wzorowo.", "Mieszkaniec znalazł 1 zł i oddał je do banku.",
            "Rekordowy hot dog w Ropuszce miał pół bloku długości.", "Kot spał na masce radiowozu cały dzień.", "Listonosz twierdzi, że zna wszystkie psy w mieście."};
    /** Od najnowszej, w postaci "dzien|tekst". */
    private final List<String> all = new ArrayList<>();

    static News get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(News::new, News::load), "drogi_wiesci");
    }

    private static News load(CompoundTag t, HolderLookup.Provider r) {
        News n = new News();
        for (Tag x : t.getList("wiesci", Tag.TAG_STRING)) n.all.add(x.getAsString());
        return n;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag l = new ListTag();
        all.forEach(x -> l.add(StringTag.valueOf(x)));
        t.put("wiesci", l);
        return t;
    }

    static long day(Level level) {
        return level.getDayTime() / 24000 + 1;
    }

    static void add(Level level, String text) {
        if (!(level instanceof ServerLevel s)) return;
        News n = get(s);
        String line = day(level) + "|" + text.replaceAll("§.", "").strip();
        n.all.remove(line);
        n.all.addFirst(line);
        while (n.all.size() > MAX) n.all.removeLast();
        n.setDirty();
    }

    /** Najnowsze wiadomosci, a gdy nic sie nie dzieje, cos z zycia miasta. */
    static List<String> latest(ServerLevel level, int count) {
        List<String> out = new ArrayList<>();
        for (String x : get(level).all) if (out.size() < count) out.add(x.substring(x.indexOf('|') + 1));
        for (int i = 0; out.size() < Math.min(3, count); i++) out.add(QUIET[Math.floorMod((int) day(level) + i * 2, QUIET.length)]);
        return out;
    }
}
