package pl.datacenter;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.Level;
import net.neoforged.fml.ModList;

/** AI szuka przepisow po polskich nazwach. Nazwy z modow czyta z ich plikow, a z gry zna te najwazniejsze. */
final class Recipes {
    private static final String VANILLA = "crafting_table=stół rzemieślniczy;furnace=piec;blast_furnace=piec hutniczy;smoker=wędzarka;chest=skrzynia;barrel=beczka;hopper=lej;"
            + "torch=pochodnia;lantern=latarnia;ladder=drabina;white_bed=łóżko;oak_door=drzwi;oak_fence=płot;oak_boat=łódka;stick=patyk;oak_planks=deski;oak_log=drewno;"
            + "wooden_pickaxe=drewniany kilof;stone_pickaxe=kamienny kilof;iron_pickaxe=żelazny kilof;diamond_pickaxe=diamentowy kilof;golden_pickaxe=złoty kilof;"
            + "wooden_sword=drewniany miecz;stone_sword=kamienny miecz;iron_sword=żelazny miecz;diamond_sword=diamentowy miecz;"
            + "iron_axe=żelazna siekiera;stone_axe=kamienna siekiera;diamond_axe=diamentowa siekiera;iron_shovel=żelazna łopata;iron_hoe=żelazna motyka;stone_hoe=kamienna motyka;"
            + "iron_helmet=żelazny hełm;iron_chestplate=żelazny napierśnik;iron_leggings=żelazne spodnie;iron_boots=żelazne buty;"
            + "diamond_helmet=diamentowy hełm;diamond_chestplate=diamentowy napierśnik;diamond_leggings=diamentowe spodnie;diamond_boots=diamentowe buty;"
            + "bow=łuk;arrow=strzała;crossbow=kusza;shield=tarcza;fishing_rod=wędka;shears=nożyce;flint_and_steel=zapalniczka;bucket=wiadro;compass=kompas;clock=zegar;"
            + "map=mapa;book=książka;bookshelf=biblioteczka;enchanting_table=stół do zaklęć;anvil=kowadło;brewing_stand=statyw alchemiczny;cauldron=kocioł;"
            + "bread=chleb;cake=ciasto;cookie=ciastko;golden_apple=złote jabłko;pumpkin_pie=ciasto z dyni;paper=papier;"
            + "piston=tłok;sticky_piston=lepki tłok;redstone_torch=pochodnia redstone;repeater=przekaźnik;comparator=komparator;observer=obserwator;dispenser=dozownik;dropper=podajnik;"
            + "lever=dźwignia;stone_button=przycisk;daylight_detector=czujnik światła;tnt=tnt;note_block=blok muzyczny;jukebox=szafa grająca;redstone_lamp=lampa redstone;"
            + "rail=tory;powered_rail=zasilane tory;minecart=wagonik;hopper_minecart=wagonik z lejem;item_frame=ramka na przedmiot;painting=obraz;armor_stand=stojak na zbroję;"
            + "glass_pane=szyba;stone_bricks=kamienne cegły;bricks=cegły;iron_bars=kraty;ender_chest=skrzynia endu;shulker_box=skrzynia shulkera;beacon=magiczna latarnia;"
            + "iron_block=blok żelaza;gold_block=blok złota;diamond_block=blok diamentu;redstone_block=blok redstone;coal_block=blok węgla;"
            // skladniki
            + "iron_ingot=sztabka żelaza;gold_ingot=sztabka złota;copper_ingot=sztabka miedzi;diamond=diament;redstone=redstone;coal=węgiel;cobblestone=bruk;stone=kamień;string=nić;"
            + "leather=skóra;feather=pióro;flint=krzemień;gunpowder=proch;iron_nugget=bryłka żelaza;gold_nugget=bryłka złota;wheat=pszenica;egg=jajko;sugar=cukier;milk_bucket=wiadro mleka;"
            + "obsidian=obsydian;glass=szkło;sand=piasek;white_wool=wełna;orange_wool=pomarańczowa wełna;slime_ball=kula szlamu;quartz=kwarc;blaze_rod=płonąca różdżka;lapis_lazuli=lazuryt;"
            + "apple=jabłko;pumpkin=dynia;oak_slab=płyta z desek;brick=cegła;clay_ball=glina;ender_eye=oko endu;netherite_ingot=sztabka netherytu;green_dye=zielony barwnik;blue_dye=niebieski barwnik;"
            + "black_dye=czarny barwnik;emerald=szmaragd;bone_meal=mączka kostna;sugar_cane=trzcina cukrowa;smooth_stone=gładki kamień;raw_iron=surowe żelazo;netherrack=netherrack;cocoa_beans=ziarna kakao;carved_pumpkin=wydrążona dynia";
    private static Map<Item, String> names;

    private static synchronized Map<Item, String> names() {
        if (names != null) return names;
        Map<Item, String> out = new LinkedHashMap<>();
        ModList.get().getMods().forEach(m -> {
            Path p = m.getOwningFile().getFile().findResource("assets/" + m.getModId() + "/lang/pl_pl.json");
            if (m.getModId().equals("minecraft") || !Files.exists(p)) return;
            try {
                JsonObject j = JsonParser.parseString(Files.readString(p, StandardCharsets.UTF_8)).getAsJsonObject();
                for (String k : j.keySet()) {
                    String[] part = k.split("\\.", 3);
                    if (part.length < 3 || !part[0].equals("item") && !part[0].equals("block") || !j.get(k).isJsonPrimitive()) continue;
                    ResourceLocation id = ResourceLocation.tryBuild(part[1], part[2]);
                    if (id != null) BuiltInRegistries.ITEM.getOptional(id).ifPresent(i -> out.put(i, j.get(k).getAsString()));
                }
            } catch (IOException | RuntimeException e) {
                // zly plik jezykowy innego moda: po prostu nie znamy jego nazw
            }
        });
        for (String s : VANILLA.split(";")) {
            String[] kv = s.split("=");
            BuiltInRegistries.ITEM.getOptional(ResourceLocation.withDefaultNamespace(kv[0])).ifPresent(i -> out.put(i, kv[1]));
        }
        return names = out;
    }

    static String name(Item i) {
        String n = names().get(i);
        return n != null ? n.toLowerCase(java.util.Locale.ROOT) : i.getDescription().getString();
    }

    private static String stem(String w) {
        return w.length() >= 7 ? w.substring(0, w.length() - 2) : w.length() >= 5 ? w.substring(0, w.length() - 1) : w;
    }

    /** Polska odmiana: porownuje poczatki slow, np. furgonetke i furgonetka. */
    private static boolean same(String a, String b) {
        String x = stem(a), y = stem(b);
        return a.equals(b) || x.length() >= 3 && y.length() >= 3 && (x.startsWith(y) || y.startsWith(x)) && Math.abs(a.length() - b.length()) <= 3;
    }

    @Nullable
    static Item find(String plainQuestion) {
        String[] q = plainQuestion.replaceAll("[^a-z0-9 ]", " ").trim().split("\\s+");
        Item best = null;
        double score = 0;
        for (Map.Entry<Item, String> e : names().entrySet()) {
            String[] n = Ai.plain(e.getValue()).replaceAll("[^a-z0-9 ]", " ").trim().split("\\s+");
            int hit = 0, letters = 0;
            for (String word : n) for (String asked : q) {
                if (word.length() > 1 && same(word, asked)) {
                    hit++;
                    letters += word.length();
                    break;
                }
            }
            if (hit == 0) continue;
            double s = letters * (0.5 + hit / (double) n.length);
            if (s > score) {
                score = s;
                best = e.getKey();
            }
        }
        return best;
    }

    static String explain(Level level, Item item) {
        String title = "§e" + name(item) + "§f: ";
        CraftingRecipe found = null;
        for (RecipeHolder<CraftingRecipe> h : level.getRecipeManager().getAllRecipesFor(RecipeType.CRAFTING)) {
            CraftingRecipe r = h.value();
            if (!r.getResultItem(level.registryAccess()).is(item) || r.getIngredients().stream().allMatch(Ingredient::isEmpty)) continue;
            if (found == null || r instanceof ShapedRecipe && !(found instanceof ShapedRecipe)) found = r;
        }
        if (found == null) {
            for (var h : level.getRecipeManager().getAllRecipesFor(RecipeType.SMELTING)) {
                if (h.value().getResultItem(level.registryAccess()).is(item)) return title + "przepal w piecu " + first(h.value().getIngredients().getFirst()) + ".";
            }
            return "Nie znam przepisu na: " + name(item) + ". Może da się to tylko znaleźć albo kupić.";
        }
        Map<String, Integer> count = new LinkedHashMap<>();
        for (Ingredient i : found.getIngredients()) if (!i.isEmpty()) count.merge(first(i), 1, Integer::sum);
        List<String> parts = new ArrayList<>();
        count.forEach((n, c) -> parts.add(c + "x " + n));
        StringBuilder out = new StringBuilder(title + String.join(", ", parts) + ".");
        if (found instanceof ShapedRecipe s && s.getIngredients().size() > 1) {
            for (int y = 0; y < s.getHeight(); y++) {
                List<String> row = new ArrayList<>();
                for (int x = 0; x < s.getWidth(); x++) {
                    Ingredient i = s.getIngredients().get(y * s.getWidth() + x);
                    row.add(i.isEmpty() ? "puste" : first(i));
                }
                out.append("\n§7  rząd ").append(y + 1).append(": §f").append(String.join(" §8| §f", row));
            }
        }
        int made = found.getResultItem(level.registryAccess()).getCount();
        if (made > 1) out.append("\n§7  Wychodzi: ").append(made).append(" szt.");
        return out.toString();
    }

    private static String first(Ingredient i) {
        ItemStack[] all = i.getItems();
        if (all.length == 0) return "?";
        for (ItemStack s : all) if (names().containsKey(s.getItem())) return name(s.getItem());
        return name(all[0].getItem());
    }

    private Recipes() {}
}
