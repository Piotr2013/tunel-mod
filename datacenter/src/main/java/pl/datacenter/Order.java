package pl.datacenter;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapId;
import net.minecraft.world.level.saveddata.maps.MapItemSavedData;
import net.minecraft.world.level.storage.ServerLevelData;

/** Zlecenia gracza dla AI. Koszt to moc: jeden serwer daje 20 punktow na sekunde. */
enum Order {
    WEATHER("Prognoza pogody", 200, Items.CLOCK), PICTURE("Obraz na mapie", 900, Items.PAINTING), STORY("Opowiadanie w książce", 600, Items.WRITABLE_BOOK),
    ORES("Skan rud pod Tobą", 1200, Items.DIAMOND_PICKAXE), VILLAGE("Szukanie wioski", 1200, Items.COMPASS);

    final String label;
    final int cost;
    final Item icon;

    Order(String label, int cost, Item icon) {
        this.label = label;
        this.cost = cost;
        this.icon = icon;
    }

    /** Wynik: tekst na czat i ewentualnie przedmiot. */
    record Result(String text, ItemStack item) {}

    Result finish(ServerLevel l, BlockPos at, String hero, String topic) {
        return switch (this) {
            case WEATHER -> new Result(weather(l), ItemStack.EMPTY);
            case ORES -> new Result(ores(l, at), ItemStack.EMPTY);
            case VILLAGE -> new Result(village(l, at), ItemStack.EMPTY);
            case STORY -> new Result("Opowiadanie gotowe. Miłej lektury!", book(hero, l.random));
            case PICTURE -> new Result("Obraz gotowy. Powieś go w ramce na przedmiot!", picture(l, Ai.plain(topic)));
        };
    }

    private static String weather(ServerLevel l) {
        ServerLevelData d = (ServerLevelData) l.getLevelData();
        int rain = Math.max(d.getClearWeatherTime(), d.getRainTime());
        String when = minutes(rain);
        if (d.isRaining()) return (d.isThundering() ? "Teraz burza" : "Teraz pada") + ". Przejaśni się za " + when + ".";
        return "Teraz sucho. Deszcz spodziewany za " + when + ".";
    }

    private static String minutes(int ticks) {
        int m = ticks / 1200;
        return m == 0 ? "mniej niż minutę" : "około " + m + " min";
    }

    private static String ores(ServerLevel l, BlockPos at) {
        int iron = 0, gold = 0, diamonds = 0;
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.getX() - 24, l.getMinBuildHeight(), at.getZ() - 24, at.getX() + 24, Math.min(at.getY() + 8, 80), at.getZ() + 24)) {
            if (!l.isLoaded(p)) continue;
            BlockState s = l.getBlockState(p);
            if (s.isAir()) continue;
            if (s.is(BlockTags.IRON_ORES)) iron++;
            else if (s.is(BlockTags.GOLD_ORES)) gold++;
            else if (s.is(BlockTags.DIAMOND_ORES)) {
                diamonds++;
                if (best == null || p.distSqr(at) < best.distSqr(at)) best = p.immutable();
            }
        }
        return "Do 24 bloków od Ciebie: żelazo " + iron + ", złoto " + gold + ", diamenty " + diamonds + "."
                + (best == null ? "" : " Najbliższy diament: " + best.getX() + " / " + best.getY() + " / " + best.getZ() + ".");
    }

    private static String village(ServerLevel l, BlockPos at) {
        BlockPos p = l.findNearestMapStructure(StructureTags.VILLAGE, at, 40, false);
        return p == null ? "Nie widzę żadnej wioski w pobliżu." : "Najbliższa wioska: X " + p.getX() + ", Z " + p.getZ()
                + ", czyli około " + (int) Math.sqrt(p.atY(0).distSqr(at.atY(0))) + " bloków stąd.";
    }

    private static ItemStack book(String hero, RandomSource r) {
        ItemStack s = new ItemStack(Items.WRITTEN_BOOK);
        List<Filterable<Component>> pages = Ai.story(hero, r).stream().map(t -> Filterable.passThrough((Component) Component.literal(t))).toList();
        s.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(Filterable.passThrough("Przygoda nr " + (1 + r.nextInt(999))), "AI", 0, pages, true));
        return s;
    }

    // ---- obrazy ----

    private static ItemStack picture(ServerLevel l, String topic) {
        MapId id = l.getFreeMapId();
        MapItemSavedData map = MapItemSavedData.createFresh(0, 0, (byte) 0, false, false, l.dimension()).locked();
        int style = topic.contains("kot") ? 0 : topic.contains("miast") || topic.contains("noc") ? 1 : topic.contains("gor") || topic.contains("zachod") ? 2
                : topic.contains("morz") || topic.contains("wod") ? 3 : l.random.nextInt(4);
        long seed = l.random.nextLong();
        for (int x = 0; x < 128; x++) for (int y = 0; y < 128; y++) map.setColor(x, y, switch (style) {
            case 0 -> cat(x, y);
            case 1 -> city(x, y, seed);
            case 2 -> mountains(x, y, seed);
            default -> sea(x, y, seed);
        });
        l.setMapData(id, map);
        ItemStack s = new ItemStack(Items.FILLED_MAP);
        s.set(DataComponents.MAP_ID, id);
        s.set(DataComponents.ITEM_NAME, Component.literal("Obraz AI: " + new String[] {"Kot z serwerowni", "Miasto nocą", "Góry o zachodzie", "Morze"}[style]));
        return s;
    }

    private static byte c(MapColor m, int shade) {
        return m.getPackedId(shade <= 0 ? MapColor.Brightness.LOWEST : shade == 1 ? MapColor.Brightness.LOW : shade == 2 ? MapColor.Brightness.NORMAL : MapColor.Brightness.HIGH);
    }

    /** Powtarzalna liczba 0-99 dla pola. */
    private static int noise(int a, int b, long seed) {
        long h = seed + a * 341873128712L + b * 132897987541L;
        h = (h ^ h >>> 29) * 0xBF58476D1CE4E5B9L;
        return (int) Math.floorMod(h ^ h >>> 32, 100L);
    }

    private static byte sunset(int y, int dither) {
        int band = y / 12 + dither;
        return switch (Math.min(band, 6)) {
            case 0, 1 -> c(MapColor.COLOR_PURPLE, 1);
            case 2 -> c(MapColor.COLOR_MAGENTA, 2);
            case 3 -> c(MapColor.COLOR_PINK, 2);
            case 4 -> c(MapColor.COLOR_ORANGE, 2);
            default -> c(MapColor.COLOR_YELLOW, 3);
        };
    }

    private static byte mountains(int x, int y, long seed) {
        double off = (seed & 255) / 10.0;
        int far = (int) (66 + 12 * Math.sin(x * 0.07 + off) + 6 * Math.sin(x * 0.19 + off));
        int near = (int) (88 + 14 * Math.sin(x * 0.05 + off * 2) + 5 * Math.sin(x * 0.23));
        if (y > 118) return c(MapColor.COLOR_GREEN, (x + y) % 5 == 0 ? 2 : 1);
        if (y > near) return y < near + 7 + noise(x, 1, seed) % 5 ? c(MapColor.SNOW, 3) : c(MapColor.STONE, noise(x / 3, y / 3, seed) % 2);
        if (y > far) return c(MapColor.COLOR_BLUE, y < far + 4 ? 2 : 0);
        if (Math.hypot(x - 86, y - 48) < 13) return c(MapColor.GOLD, 3);
        return sunset(y, y % 12 > 7 && (x + y) % 2 == 0 ? 1 : 0);
    }

    private static byte city(int x, int y, long seed) {
        if (y > 116) return x % 16 < 8 && y == 121 ? c(MapColor.SNOW, 3) : c(MapColor.COLOR_BLACK, 2);
        int b = x / 14, h = 40 + noise(b, 7, seed) * 55 / 100, in = x % 14;
        if (y > 116 - h && in > 0) {
            boolean window = in % 4 >= 2 && y % 7 >= 3 && y > 120 - h && in < 13;
            return window ? noise(b * 20 + in / 4, y / 7, seed) < 60 ? c(MapColor.COLOR_YELLOW, 3) : c(MapColor.COLOR_GRAY, 0) : c(noise(b, 3, seed) < 50 ? MapColor.COLOR_GRAY : MapColor.COLOR_BLUE, 1);
        }
        if (Math.hypot(x - 100, y - 18) < 9 && Math.hypot(x - 104, y - 15) >= 8) return c(MapColor.SNOW, 3);
        return noise(x, y, seed) == 0 ? c(MapColor.SNOW, 3) : c(MapColor.LAPIS, y < 40 ? 0 : 1);
    }

    private static byte sea(int x, int y, long seed) {
        if (y < 58) return Math.hypot(x - 64, y - 57) < 17 ? c(MapColor.COLOR_ORANGE, 3) : sunset(y + 14, y % 12 > 7 && (x + y) % 2 == 0 ? 1 : 0);
        if (Math.abs(x - 64) < 17 - (y - 58) / 6 && noise(x / 5, y, seed) < 60) return c(MapColor.COLOR_ORANGE, 2);
        if (x > 18 && x < 44 && y > 84 && y < 92 && x - 18 > (y - 84) && 44 - x > y - 84) return c(MapColor.WOOD, 2);
        if (x == 31 && y > 62 && y < 85) return c(MapColor.WOOD, 0);
        if (y > 64 && y < 82 && x > 31 && x - 31 < (y - 62) * 0.7) return c(MapColor.SNOW, 3);
        return c(MapColor.WATER, noise(x / 6, y, seed) < 25 ? 3 : y > 95 ? 0 : 1);
    }

    private static byte cat(int x, int y) {
        MapColor fur = MapColor.COLOR_ORANGE;
        double head = Math.hypot((x - 64) / 1.15, y - 66);
        for (int s = -1; s <= 1; s += 2) {
            double ex = (x - 64) * s, ear = y - 22;
            if (Math.hypot(ex - 15, (y - 60) * 0.8) < 7) return Math.abs(ex - 15) < 2 ? c(MapColor.COLOR_BLACK, 0) : Math.hypot(ex - 13, y - 57) < 1.6 ? c(MapColor.SNOW, 3) : c(MapColor.COLOR_LIGHT_GREEN, 3);
            if (ear > 0 && ear < 30 && Math.abs(ex - 26) < ear * 0.42) return Math.abs(ex - 26) < ear * 0.42 - 4 ? c(MapColor.COLOR_PINK, 2) : c(fur, 1);
            if (ex > 18 && ex < 52 && (Math.abs(y - 78 - (ex - 18) * 0.12) < 0.8 || Math.abs(y - 84 - (ex - 18) * 0.25) < 0.8)) return c(MapColor.SNOW, 3);
        }
        if (y > 71 && y < 77 && Math.abs(x - 64) < 77 - y) return c(MapColor.COLOR_PINK, 3);
        if (y >= 77 && y < 86 && Math.abs(Math.hypot(Math.abs(x - 64) - 6, y - 78) - 6) < 1 && y > 78) return c(MapColor.COLOR_BLACK, 0);
        if (Math.hypot(x - 64, (y - 82) * 1.2) < 15) return c(MapColor.TERRACOTTA_WHITE, 3);
        if (head < 38) return y < 52 && Math.abs(x - 64) % 9 < 3 && Math.abs(x - 64) < 20 ? c(fur, 0) : c(fur, head > 35 ? 1 : 2);
        if (Math.hypot((x - 64) / 1.3, y - 132) < 34) return c(fur, (y / 5) % 3 == 0 ? 0 : 2);
        return c(MapColor.COLOR_CYAN, (x / 16 + y / 16) % 2 + 1);
    }
}
