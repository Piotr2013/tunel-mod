package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.phys.AABB;

/** Ekran telefonu: aplikacje, lista miejsc i przelewy. */
final class Phone implements ClickMenu.Shop {
    private enum Page { HOME, PLACES, PEOPLE }

    private static final int[] SERVICE = {20, 22, 24};
    private static final Kind[] CARS = {Kind.POLICE, Kind.FIRETRUCK, Kind.AMBULANCE};
    private Page page = Page.HOME;
    private List<BoardBlockEntity> places = List.of();
    private List<ServerPlayer> people = List.of();

    private static ServerLevel level(Player p) {
        return (ServerLevel) p.level();
    }

    private static String far(Player p, BlockPos at) {
        double dx = at.getX() - p.getX(), dz = at.getZ() - p.getZ();
        String side = Math.abs(dx) > Math.abs(dz) ? dx > 0 ? "na wschód" : "na zachód" : dz > 0 ? "na południe" : "na północ";
        return (int) Math.sqrt(dx * dx + dz * dz) + " m " + side;
    }

    private static Vehicle nearest(Player p, Kind k) {
        return p.level().getEntitiesOfClass(Vehicle.class, new AABB(p.blockPosition()).inflate(200), v -> v.kind == k && v.mobDriver() != null).stream()
                .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        ServerLevel level = level(p);
        switch (page) {
            case HOME -> home(v, p, level);
            case PLACES -> {
                places = Taxi.places(level, p.blockPosition());
                for (int i = 0; i < places.size(); i++) {
                    BoardBlockEntity b = places.get(i);
                    v.setItem(i, ClickMenu.label(new ItemStack(Drogi.BOARD.get()), "§f" + b.text, "§7" + far(p, b.getBlockPos()), "§6Taksówka: " + Taxi.PRICE + " zł §7- kliknij, żeby zamówić"));
                }
                if (places.isEmpty()) v.setItem(13, ClickMenu.label(new ItemStack(Items.BARRIER), "§eW okolicy nie ma szyldów", "§7Taksówka jeździ do miejsc z szyldem"));
                back(v);
            }
            case PEOPLE -> {
                people = new ArrayList<>(level.getServer().getPlayerList().getPlayers());
                people.remove(p);
                for (int i = 0; i < Math.min(18, people.size()); i++) {
                    ItemStack head = new ItemStack(Items.PLAYER_HEAD);
                    head.set(DataComponents.PROFILE, new ResolvableProfile(people.get(i).getGameProfile()));
                    v.setItem(i, ClickMenu.label(head, "§f" + people.get(i).getName().getString(), "§7Klik: przelej 10 zł", "§7Shift + klik: przelej 100 zł"));
                }
                if (people.isEmpty()) v.setItem(13, ClickMenu.label(new ItemStack(Items.BARRIER), "§eNikogo innego nie ma na serwerze"));
                v.setItem(18, ClickMenu.label(new ItemStack(Items.GOLD_INGOT), "§6Na koncie: " + BankData.get(level).balance(p.getUUID()) + " zł"));
                back(v);
            }
        }
    }

    private static void back(SimpleContainer v) {
        v.setItem(26, ClickMenu.label(new ItemStack(Items.ARROW), "§fWróć"));
    }

    private void home(SimpleContainer v, Player p, ServerLevel level) {
        long t = level.getDayTime() % 24000, min = (t * 60 / 1000 + 360) % 1440;
        v.setItem(4, ClickMenu.label(new ItemStack(Items.CLOCK), String.format("§f§l%02d:%02d", min / 60, min % 60), "§7Dzień " + News.day(level), "§7Pogoda: " + (level.isThundering() ? "burza" : level.isRaining() ? "deszcz" : "słonecznie")));
        v.setItem(10, ClickMenu.label(new ItemStack(Items.GOLD_INGOT), "§6Bank", "§fNa koncie: " + BankData.get(level).balance(p.getUUID()) + " zł", "§fPrzy sobie: " + Money.count(p.getInventory()) + " zł", "§7Kliknij, żeby zrobić przelew"));
        v.setItem(11, ClickMenu.label(new ItemStack(Drogi.CAR_ITEM.get()), "§eTaksówka i mapa", "§fMiejsca w mieście i kurs za " + Taxi.PRICE + " zł", "§7Kliknij, żeby wybrać dokąd"));
        v.setItem(12, ClickMenu.label(new ItemStack(Drogi.GAZETTE.get()), "§fWiadomości", News.latest(level, 5).stream().map(x -> "§7• " + (x.length() > 60 ? x.substring(0, 58) + "..." : x)).toArray(String[]::new)));
        TownHallBlockEntity h = Places.nearest(level, p.blockPosition(), 200, TownHallBlockEntity.class);
        v.setItem(14, ClickMenu.label(new ItemStack(Drogi.TOWN_HALL.get()), "§fUrząd miasta", h == null ? new String[] {"§7W okolicy nie ma urzędu"}
                : new String[] {"§fZadowolenie: " + h.happy + "%", "§fPodatek: " + h.tax + " zł", h.protest == null ? "§7Spokój na ulicach" : "§cProtest: " + h.protest.demand.text}));
        BusStopBlockEntity stop = Places.nearest(level, p.blockPosition(), 200, BusStopBlockEntity.class);
        Vehicle bus = nearest(p, Kind.BUS);
        v.setItem(15, ClickMenu.label(new ItemStack(Drogi.BUS_ITEM.get()), "§aAutobus", stop == null ? "§7W okolicy nie ma przystanku" : "§fPrzystanek " + stop.title() + ": " + far(p, stop.getBlockPos()),
                bus == null ? "§7Żaden autobus teraz nie jeździ" : "§f" + bus.status() + " §7(" + (int) p.distanceTo(bus) + " m stąd)"));
        int mail = MailData.get(level).waiting(p.getUUID());
        v.setItem(16, ClickMenu.label(new ItemStack(Drogi.LETTER.get(), Math.max(1, Math.min(64, mail))), "§fPoczta", mail > 0 ? "§aCzeka listów: " + mail : "§7Nie ma nowych listów"));
        List<Court.Case> cases = Court.get(level).of(p.getUUID());
        v.setItem(13, ClickMenu.label(new ItemStack(Drogi.COURT.get()), "§5Sąd", cases.isEmpty() ? new String[] {"§7Nie masz żadnych spraw"}
                : cases.stream().map(c -> "§eNr " + c.id + ": §f" + c.sum + " zł, zostało " + Court.left(level, c)).toArray(String[]::new)));
        String[] names = {"§9997 Policja", "§c998 Straż pożarna", "§a999 Pogotowie"};
        ItemStack[] icons = {new ItemStack(Drogi.BADGE.get()), new ItemStack(Drogi.HELMET.get()), new ItemStack(Drogi.MEDIC_BAG.get())};
        for (int i = 0; i < 3; i++) {
            Vehicle c = nearest(p, CARS[i]);
            v.setItem(SERVICE[i], ClickMenu.label(icons[i], names[i], c == null ? "§eNikt nie ma teraz dyżuru" : "§f" + c.status(), c == null ? "§7Zatrudnij kogoś w tej służbie" : "§7Najbliższy wóz: " + (int) p.distanceTo(c) + " m stąd"));
        }
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        ServerLevel level = level(p);
        if (page != Page.HOME && slot == 26) {
            page = Page.HOME;
        } else if (page == Page.HOME) {
            if (slot == 10) page = Page.PEOPLE;
            else if (slot == 11) page = Page.PLACES;
            else return;
        } else if (page == Page.PLACES && slot < places.size()) {
            BoardBlockEntity b = places.get(slot);
            if (Taxi.order(level, p, b.getBlockPos(), b.text) != null) p.closeContainer();
        } else if (page == Page.PEOPLE && slot < Math.min(18, people.size())) {
            transfer(level, p, people.get(slot), shift ? 100 : 10);
        } else return;
        level.playSound(null, p.blockPosition(), SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.PLAYERS, 0.4F, 1.6F);
    }

    static boolean transfer(ServerLevel level, Player from, Player to, int n) {
        BankData bank = BankData.get(level);
        if (bank.balance(from.getUUID()) < n) {
            Drogi.say(from, "§eNa koncie masz tylko " + bank.balance(from.getUUID()) + " zł. Najpierw wpłać pieniądze w banku.");
            return false;
        }
        bank.change(from.getUUID(), -n);
        bank.change(to.getUUID(), n);
        Drogi.say(from, "§aPrzelano " + n + " zł. §fOdbiorca: " + to.getName().getString() + ".");
        Drogi.say(to, "§aPrzelew: +" + n + " zł na konto. §fOd: " + from.getName().getString() + ".");
        return true;
    }

    @Override
    public boolean near(Player p) {
        return p.getMainHandItem().getItem() instanceof PhoneItem || p.getOffhandItem().getItem() instanceof PhoneItem;
    }
}
