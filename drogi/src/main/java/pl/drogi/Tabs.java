package pl.drogi;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/** Zakladki w trybie kreatywnym: kazdy temat ma swoja. */
final class Tabs {
    static final Map<String, List<Supplier<? extends ItemLike>>> ALL = new LinkedHashMap<>();

    @SafeVarargs
    private static void tab(String id, Supplier<? extends ItemLike> icon, Supplier<? extends ItemLike>... items) {
        List<Supplier<? extends ItemLike>> list = new ArrayList<>(List.of(items));
        ALL.put(id, list);
        String key = id.equals("drogi") ? "itemGroup.drogi" : "itemGroup.drogi." + id;
        Drogi.TABS.register(id, () -> {
            CreativeModeTab.Builder b = CreativeModeTab.builder().title(Component.translatable(key)).icon(() -> new ItemStack(icon.get()))
                    .displayItems((params, out) -> list.forEach(i -> out.accept(i.get())));
            if (!id.equals("drogi")) b.withTabsBefore(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Drogi.ID, "drogi"));
            return b.build();
        });
    }

    static void init() {
        tab("drogi", Drogi.LIGHT, Drogi.ASPHALT, Drogi.LINE, Drogi.ZEBRA, Drogi.ROLLER, Drogi.ROAD_WAND, Drogi.RAMP_ITEM, Drogi.RAMP, Drogi.LIGHT, Drogi.SIGN, Drogi.SIGN_STOP, Drogi.SIGN_YIELD, Drogi.SIGN_NO_ENTRY, Drogi.SIGN_CROSSING, Drogi.SIGN_ONE_WAY, Drogi.SIGN_FIRE, Drogi.SIGN_CHILDREN, Drogi.SIGN_ROUNDABOUT, Drogi.SIGN_WORKS, Drogi.SIGN_DEAD_END, Drogi.SIGN_PARKING, Drogi.ALARM_LIGHT,
                Drogi.BARRIER, Drogi.TOLL, Drogi.GARAGE_DOOR, Drogi.STOP, Drogi.FUEL, Drogi.CITY_BOARD, Drogi.BOARD);
        tab("auta", Drogi.CAR_ITEM, Drogi.CAR_ITEM, Drogi.SPORT_ITEM, Drogi.SUV_ITEM, Drogi.TRUCK_ITEM, Drogi.VAN_ITEM, Drogi.MAIL_VAN_ITEM, Drogi.BUS_ITEM, Drogi.POLICE_ITEM, Drogi.FIRETRUCK_ITEM, Drogi.AMBULANCE_ITEM,
                Drogi.FUEL_PLAN, Drogi.LICENSE, Drogi.SCHEDULE, Drogi.DEALER, Drogi.GARAGE, () -> Items.VILLAGER_SPAWN_EGG);
        List<Supplier<? extends ItemLike>> bank = new ArrayList<>(List.<Supplier<? extends ItemLike>>of(Drogi.BANK_PLAN, Drogi.COUNTER, Drogi.VAULT, Drogi.PRESS, () -> Items.PAPER, Drogi.VAN_ITEM, Drogi.BANK_HELI_ITEM, Drogi.TRANSFER_PLAN, Drogi.TRANSFER));
        bank.addAll(Drogi.MONEY);
        tab("bank", Drogi.MONEY.get(6), bank.toArray(Supplier[]::new));
        tab("policja", Drogi.BADGE, Drogi.POLICE_PLAN, Drogi.STATION, Drogi.BADGE, Drogi.POLICE_ITEM, Drogi.PANEL, Drogi.CAMERA, Drogi.LASER, Drogi.SIREN, Drogi.READER, Drogi.CARD, Drogi.DETECTOR, Drogi.LOCKER, Drogi.SPIKES,
                Drogi.GUN, Drogi.AMMO);
        tab("straz", Drogi.HELMET, Drogi.FIRE_PLAN, Drogi.FIREHOUSE, Drogi.HELMET, Drogi.FIRETRUCK_ITEM, Drogi.EXTINGUISHER, Drogi.HYDRANT, Drogi.ALARM_LIGHT, Drogi.SIGN_FIRE);
        tab("szpital", Drogi.MEDKIT, Drogi.HOSPITAL_PLAN, Drogi.HOSPITAL, Drogi.MEDIC_BAG, Drogi.AMBULANCE_ITEM, Drogi.MEDKIT);
        tab("praca", Drogi.CONTRACT, Drogi.SHOP_PLAN, Drogi.FUEL_PLAN, Drogi.CONTRACT, Drogi.SHOP, Drogi.HOTDOG, Drogi.COFFEE, Drogi.WAND, Drogi.PAY_WAND, Drogi.SALE_WAND);
        tab("poczta", Drogi.LETTER, Drogi.POST_PLAN, Drogi.POST, Drogi.MAILBOX, Drogi.LETTER, Drogi.POSTMAN_BAG, Drogi.MAIL_VAN_ITEM);
        tab("autobusy", Drogi.BUS_ITEM, Drogi.BUS_ITEM, Drogi.BUS_STOP, Drogi.BUS_CAP);
        tab("szkola", Drogi.SCHOOL, Drogi.SCHOOL_PLAN, Drogi.SCHOOL, Drogi.CONTRACT, Drogi.SIGN_CHILDREN);
        List<Supplier<? extends ItemLike>> food = new ArrayList<>(List.<Supplier<? extends ItemLike>>of(Drogi.RESTAURANT_PLAN, Drogi.RESTAURANT, Drogi.CONTRACT));
        food.addAll(Drogi.DISHES);
        tab("urzad", Drogi.TOWN_HALL, Drogi.TOWN_HALL_PLAN, Drogi.TOWN_HALL, Drogi.CONTRACT, Drogi.ID_CARD, Drogi.BANNER);
        tab("sad", Drogi.COURT, Drogi.COURT_PLAN, Drogi.COURT, Drogi.CONTRACT, Drogi.LETTER, Drogi.MAILBOX);
        tab("telefon", Drogi.PHONE, Drogi.PHONE, Drogi.GAZETTE);
        tab("lotnictwo", Drogi.HELI_ITEM, Drogi.AIRPORT_PLAN, Drogi.PLANE_ITEM, Drogi.HELI_ITEM, Drogi.CARGO_HELI_ITEM, Drogi.BANK_HELI_ITEM, Drogi.FIRE_HELI_ITEM, Drogi.MED_HELI_ITEM, Drogi.PILOT_HELMET, Drogi.HELIPAD, Drogi.TRANSFER_PLAN, Drogi.TRANSFER, Drogi.STOP, Drogi.SCHEDULE);
        tab("wyscigi", Drogi.RACE_FLAG, Drogi.RACE_FLAG, Drogi.SPORT_ITEM, Drogi.SPIKES, Drogi.BADGE, Drogi.POLICE_ITEM);
        tab("restauracja", Drogi.DISHES.getFirst(), food.toArray(Supplier[]::new));
    }

    private Tabs() {}
}
