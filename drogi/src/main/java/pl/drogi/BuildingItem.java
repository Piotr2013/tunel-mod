package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/** Plan gotowego budynku: zielona ramka pokazuje, gdzie stanie, klik go buduje. */
public class BuildingItem extends Item {
    public final Building building;

    public BuildingItem(Properties p, Building b) {
        super(p);
        this.building = b;
    }

    public static BlockPos ground(Level level, BlockPos clicked) {
        return level.getBlockState(clicked).canBeReplaced() ? clicked.below() : clicked;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Player p = c.getPlayer();
        if (p == null) return InteractionResult.PASS;
        if (!(c.getLevel() instanceof ServerLevel level)) return InteractionResult.SUCCESS;
        BlockPos ground = ground(level, c.getClickedPos());
        if (!Building.canBuild(level, ground, building.plan(ground, c.getHorizontalDirection()))) {
            p.displayClientMessage(Component.literal("§cTu się nie zmieści. Ramka musi być zielona, wyrównaj teren."), true);
            return InteractionResult.FAIL;
        }
        building.build(level, ground, c.getHorizontalDirection(), p);
        level.playSound(null, ground, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.5F, 0.8F);
        Drogi.say(p, switch (building) {
            case POLICE -> "§aKomisariat gotowy! §fRadiowóz stoi w garażu, kliknij odznaką villagera obok. Podjazd połącz z drogą.";
            case BANK -> "§aBank gotowy! §fZatrudnij kasjerów i ochroniarza umową, a do furgonetki z tyłu daj kierowcę. Asfalt za bankiem połącz z drogą do fabryki.";
            case FIRE -> "§aRemiza gotowa! §fWóz stoi w garażu, kliknij hełmem strażaka villagera obok. Podjazd połącz z drogą.";
            case POST -> "§aPoczta gotowa! §fZatrudnij pocztowca umową, a listonosza torbą listonosza, auto stoi w garażu. Podjazd połącz z drogą. Napisz list i wrzuć go do skrzynki.";
            case FUEL -> "§aStacja paliw gotowa! §fPodjedź autem do dystrybutora. W sklepiku zatrudnij sprzedawcę umową, a wypłatę włóż do beczki za ladą.";
            case SHOP -> "§aRopuszka gotowa! §fZatrudnij sprzedawcę umową, a wypłatę włóż do beczki za ladą. Zysk zabierasz, klikając ladę z Shiftem.";
            case TRANSFER -> "§aPunkt przeładunku gotowy! §fKliknij blok ze strzałką, żeby wybrać kierunek: z helikoptera do auta albo z auta do helikoptera.";
            case COURT -> "§aSąd gotowy! §fZatrudnij sędziego umową, a wypłatę włóż do beczki za stołem. Teraz możesz odmówić mandatu i się kłócić. Próba bez pościgu: /mandat daj";
            case AIRPORT -> "§aLotnisko gotowe! §fW hangarze stoi samolot, a na ladowisku helikopter. Wsiądź pustą ręką, sterowanie pokaże się na czacie.";
            case TOWN_HALL -> "§aUrząd gotowy, zostajesz burmistrzem! §fZatrudnij urzędnika umową. W okienku ustawisz podatki, a gdy będą za wysokie, mieszkańcy przyjdą protestować.";
            case SCHOOL -> "§aSzkoła gotowa! §fZatrudnij nauczyciela umową. Dzieci przychodzą rano, a Ty możesz zrobić sprawdzian przy biurku. Do przystanku przed wejściem doprowadź drogę.";
            case RESTAURANT -> "§aRestauracja gotowa! §fZatrudnij kucharza umową. Goście zajmują krzesła i płacą, a zysk zabierasz, klikając kuchnię z Shiftem.";
            case HOSPITAL -> "§aSzpital gotowy! §fKaretka stoi w garażu, kliknij torbą ratownika villagera obok, a lekarza zatrudnij umową. Podjazd połącz z drogą.";
        });
        if (building == Building.POLICE || building == Building.BANK) {
            Drogi.say(p, "Dostajesz 2 karty dostępu. Ochronę włączysz w panelu" + (building == Building.POLICE ? " w biurze." : " na piętrze, za drzwiami na kartę."));
        } else if (building == Building.FIRE || building == Building.HOSPITAL) Drogi.say(p, "Losowe akcje pojawią się same, średnio co 10 minut, gdy ktoś jest w pobliżu.");
        News.add(level, "Nowe miejsce w mieście: " + building.title() + "!");
        if (!p.isSecondaryUseActive()) {
            int n = RoadBuilder.connect(level, building.exit(ground, c.getHorizontalDirection()), building.plan(ground, c.getHorizontalDirection()).keySet(), p);
            if (n > 0) Drogi.say(p, "§aDroga do budynku też gotowa! §fCofniesz ją różdżką dróg: Shift + klik. Budynek bez drogi postawisz, trzymając Shift.");
            else if (n < 0) Drogi.say(p, "§eNie znalazłem drogi do " + RoadBuilder.NEAR + " bloków stąd. §fPołącz budynek różdżką dróg.");
        }
        c.getItemInHand().consume(1, p);
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.plan"));
    }
}
