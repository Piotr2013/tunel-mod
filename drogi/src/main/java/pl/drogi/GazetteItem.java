package pl.drogi;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Glos Kablowa: numer drukuje sie w chwili, gdy gazeta trafia do reki, i juz sie nie zmienia. */
public class GazetteItem extends Item {
    private static final String[] JOKES = {"Dlaczego creeper nie ma prawa jazdy? Bo wybucha na każdym czerwonym.", "Co mówi villager w autobusie? Hmmm.", "Jak nazywa się szybki listonosz? Ekspres.",
            "Czemu szkielet nie poszedł na napad? Nie miał ciała do tego.", "Co je enderman w restauracji? Nic, ciągle znika przed rachunkiem.", "Dlaczego świnia nie ma auta? Bo woli marchewkę na kiju."};
    private static final String[] ADS = {"Restauracja zaprasza na pierogi!", "Salon aut: sportowe od 400 zł.", "Szkoła szuka chętnych na sprawdzian.", "Poczta: znaczek tylko 2 zł.", "Mechanik wymieni opony od ręki.", "Bank Kablowo: Twoje złotówki śpią spokojnie."};
    /** Okno gazety, ustawiane tylko po stronie klienta. */
    public static Consumer<ItemStack> screen = s -> { };

    public GazetteItem(Properties p) {
        super(p);
    }

    static void print(ServerLevel level, BlockPos at, ItemStack s) {
        CompoundTag t = new CompoundTag();
        long day = News.day(level);
        t.putLong("dzien", day);
        ListTag l = new ListTag();
        News.latest(level, 5).forEach(x -> l.add(StringTag.valueOf(x)));
        t.put("wiesci", l);
        t.putString("pogoda", level.isThundering() ? "burza" : level.isRaining() ? "deszcz" : "słonecznie");
        TownHallBlockEntity h = Places.nearest(level, at, 200, TownHallBlockEntity.class);
        t.putString("miasto", h == null ? "Miasto nie ma jeszcze urzędu." : "Zadowolenie mieszkańców: " + h.happy + "%. Podatek: " + h.tax + " zł.");
        t.putString("zart", JOKES[Math.floorMod((int) day, JOKES.length)]);
        t.putString("reklama", ADS[Math.floorMod((int) day * 5 + 1, ADS.length)]);
        LetterItem.set(s, t);
    }

    @Override
    public void inventoryTick(ItemStack s, Level level, Entity e, int slot, boolean selected) {
        if (level instanceof ServerLevel server && !LetterItem.data(s).contains("dzien")) print(server, e.blockPosition(), s);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (level.isClientSide) screen.accept(s);
        return InteractionResultHolder.sidedSuccess(s, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        long day = LetterItem.data(s).getLong("dzien");
        t.add(day > 0 ? Component.literal("§7Numer z dnia " + day) : Component.translatable("tooltip.drogi.gazeta"));
    }
}
