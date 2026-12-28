package pl.drogi;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** Lada sklepu, biurko salonu aut albo podnosnik mechanika. Kazde ma kase i wlasciciela. */
public class ShopBlockEntity extends BlockEntity implements ClickMenu.Shop {
    static final int START = 20000;
    private static final int MAX_STOCK = 512;
    private static final int[] ENGINE = {60, 120, 200};
    private static final int TIRES = 70, TANK = 80, PAINT = 10;
    private static final DyeColor[] PAINTS = {DyeColor.WHITE, DyeColor.RED, DyeColor.ORANGE, DyeColor.YELLOW, DyeColor.LIME,
            DyeColor.LIGHT_BLUE, DyeColor.BLUE, DyeColor.PURPLE, DyeColor.BLACK};

    private record CarOffer(Kind kind, DyeColor color, int zl) {}

    private static final List<CarOffer> CARS = List.of(
            new CarOffer(Kind.CAR, DyeColor.RED, 120), new CarOffer(Kind.CAR, DyeColor.WHITE, 120), new CarOffer(Kind.CAR, DyeColor.GREEN, 120),
            new CarOffer(Kind.CAR, DyeColor.BLUE, 120), new CarOffer(Kind.CAR, DyeColor.BLACK, 120), new CarOffer(Kind.SUV, DyeColor.GREEN, 260),
            new CarOffer(Kind.SUV, DyeColor.GRAY, 260), new CarOffer(Kind.SUV, DyeColor.ORANGE, 260), new CarOffer(Kind.TRUCK, DyeColor.BLUE, 300),
            new CarOffer(Kind.SPORT, DyeColor.RED, 400), new CarOffer(Kind.SPORT, DyeColor.YELLOW, 400), new CarOffer(Kind.SPORT, DyeColor.BLACK, 400),
            new CarOffer(Kind.HELI, DyeColor.RED, 900), new CarOffer(Kind.HELI, DyeColor.BLACK, 900), new CarOffer(Kind.PLANE, DyeColor.WHITE, 1000), new CarOffer(Kind.PLANE, DyeColor.BLUE, 1000));

    /** Kasa w groszach. */
    int till = START;
    @Nullable UUID owner;
    final Map<Item, Integer> stock = new LinkedHashMap<>();
    private int ticks;
    @Nullable private Villager customer;
    private int patience;

    public ShopBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.SHOP_BE.get(), p, s);
    }

    CityBlock.Kind kind() {
        return ((CityBlock) getBlockState().getBlock()).kind;
    }

    // ---- gracz ----

    void open(Player p) {
        if (p.isSecondaryUseActive() && p.getUUID().equals(owner)) {
            int n = Math.max(0, (till - START) / 100);
            till -= n * 100;
            setChanged();
            Money.give(p, n);
            Drogi.say(p, n > 0 ? "§aZabrano zysk: " + n + " zł." : "Nie ma jeszcze zysku. W kasie zostaje zawsze 200 zł na skup i resztę.");
            return;
        }
        String who = switch (kind()) {
            case DEALER -> "sprzedawcy aut";
            case GARAGE -> "mechanika";
            case RESTAURANT -> "kucharza";
            default -> "sprzedawcy";
        };
        if (Staff.striking(level, worldPosition)) Drogi.say(p, "§eZamknięte, pracownik strajkuje! §fWłóż wypłatę do skrzyni obok.");
        else if (!Staff.works(level, worldPosition)) Drogi.say(p, "§eZamknięte, nie ma " + who + ". Zatrudnij villagera obok umową o pracę.");
        else if (kind() == CityBlock.Kind.GARAGE && car() == null) Drogi.say(p, "Podjedź autem do 8 bloków od podnośnika.");
        else p.openMenu(new SimpleMenuProvider((id, inv, pl) -> new ClickMenu(id, inv, this), Component.translatable(getBlockState().getBlock().getDescriptionId())));
    }

    @Override
    public boolean near(Player p) {
        return !isRemoved() && p.distanceToSqr(worldPosition.getCenter()) < 100;
    }

    @Override
    public void fill(SimpleContainer v, Player p) {
        switch (kind()) {
            case DEALER -> {
                for (int i = 0; i < CARS.size(); i++) {
                    CarOffer c = CARS.get(i);
                    v.setItem(i, ClickMenu.label(new ItemStack(c.kind.item()), "§f" + new ItemStack(c.kind.item()).getHoverName().getString() + ", " + colorName(c.color), "§f" + (int) Math.round(c.kind.speed * Vehicle.KMH) + " km/h, miejsca: "
                            + c.kind.seats + ", bagażnik: " + c.kind.slots, c.kind.air() ? "§7Lata!" : c.kind == Kind.SUV ? "§7Dobrze jeździ też poza drogą" : "§7Najlepiej jeździ po drodze", "§6" + c.zl + " zł §7- kliknij, żeby kupić"));
                }
            }
            case GARAGE -> {
                Vehicle c = car();
                if (c == null) return;
                v.setItem(0, ClickMenu.label(new ItemStack(Items.REDSTONE_BLOCK), "§fSilnik, poziom " + c.engine() + " z 3", "§7+10% prędkości na poziom",
                        c.engine() < 3 ? "§6" + ENGINE[c.engine()] + " zł" : "§aNajmocniejszy!"));
                v.setItem(1, ClickMenu.label(new ItemStack(Items.SLIME_BALL), "§fOpony terenowe", "§7Szybciej poza drogą", c.tires() ? "§aZałożone" : "§6" + TIRES + " zł"));
                v.setItem(2, ClickMenu.label(new ItemStack(Items.CAULDRON), "§fWiększy bak", "§7+50% paliwa", c.bigTank() ? "§aZałożony" : "§6" + TANK + " zł"));
                v.setItem(3, ClickMenu.label(new ItemStack(Items.LAVA_BUCKET), "§fTankowanie do pełna", "§7W baku: " + c.fuel() * 100 / c.tank() + "%", "§6" + FuelBlock.price(c.tank() - c.fuel()) + " zł"));
                if (!c.kind.ownColors()) for (int i = 0; i < PAINTS.length; i++) {
                    v.setItem(9 + i, ClickMenu.label(new ItemStack(DyeItem.byColor(PAINTS[i])), "§fLakier: " + colorName(PAINTS[i]), "§6" + PAINT + " zł"));
                }
            }
            case RESTAURANT -> {
                for (int i = 0; i < Diners.PRICES.length; i++) v.setItem(10 + i, ClickMenu.label(new ItemStack(Diners.dish(i)), null, "§6" + Diners.PRICES[i] + " zł §7- kliknij, żeby zamówić"));
                v.setItem(22, ClickMenu.label(new ItemStack(Items.OAK_SIGN), "§aMenu", "§fPrzy stolikach je teraz osób: " + diners.size()));
            }
            default -> {
                List<Prices.Offer> all = offers();
                for (int i = 0; i < Math.min(26, all.size()); i++) v.setItem(i, ClickMenu.label(all.get(i).goods().copy(), null, "§6" + all.get(i).zl() + " zł §7- kliknij, żeby kupić"));
                v.setItem(26, ClickMenu.label(new ItemStack(Items.OAK_SIGN), "§aSkup", "§fShift + klik na swój towar, żeby go sprzedać", "§7Drewno, zboże, warzywa, kamień, rudy, diamenty"));
            }
        }
    }

    private List<Prices.Offer> offers() {
        List<Prices.Offer> all = new java.util.ArrayList<>(Prices.shelf());
        stock.forEach((i, n) -> {
            Prices.Offer o = Prices.resale(i, n);
            if (o != null) all.add(o);
        });
        return all;
    }

    private boolean charge(Player p, int zl) {
        if (!Staff.works(level, worldPosition)) {
            Drogi.say(p, "§eZamknięte, nikt nie obsługuje.");
            return false;
        }
        if (!Money.pay(p, zl)) {
            Drogi.say(p, "§cTo kosztuje " + zl + " zł, a masz " + Money.count(p.getInventory()) + " zł.");
            return false;
        }
        if (!p.hasInfiniteMaterials()) till += zl * 100;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.5F, 1.3F);
        return true;
    }

    @Override
    public void click(int slot, boolean shift, Player p) {
        switch (kind()) {
            case DEALER -> {
                if (slot >= CARS.size()) return;
                CarOffer c = CARS.get(slot);
                if (!charge(p, c.zl)) return;
                net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, VehicleItem.with(c.kind, c.color.getTextureDiffuseColor() & 0xFFFFFF, 0, c.kind.tank));
                Drogi.say(p, "§aGratulacje, auto jest Twoje! §fPostaw je na ziemi.");
            }
            case GARAGE -> {
                Vehicle c = car();
                if (c != null) tune(c, slot, p);
            }
            case RESTAURANT -> {
                int i = slot - 10;
                if (i < 0 || i >= Diners.PRICES.length) return;
                for (int n = shift ? 4 : 1; n > 0 && charge(p, Diners.PRICES[i]); n--) net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(Diners.dish(i)));
            }
            default -> {
                List<Prices.Offer> all = offers();
                if (slot >= Math.min(26, all.size())) return;
                Prices.Offer o = all.get(slot);
                Item i = o.goods().getItem();
                boolean resold = slot >= Prices.shelf().size();
                for (int n = shift ? 8 : 1; n > 0; n--) {
                    if (resold && stock.getOrDefault(i, 0) < o.goods().getCount() || !charge(p, o.zl())) return;
                    if (resold) stock.merge(i, -o.goods().getCount(), Integer::sum);
                    net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, o.goods().copy());
                }
            }
        }
    }

    private void tune(Vehicle c, int slot, Player p) {
        if (slot == 0 && c.engine() < 3 && charge(p, ENGINE[c.engine()])) c.setTune(c.tune() + 1);
        else if (slot == 1 && !c.tires() && charge(p, TIRES)) c.setTune(c.tune() | 4);
        else if (slot == 2 && !c.bigTank() && charge(p, TANK)) c.setTune(c.tune() | 8);
        else if (slot == 3 && c.tank() - c.fuel() > 0 && charge(p, FuelBlock.price(c.tank() - c.fuel()))) c.setFuel(c.tank());
        else if (slot >= 9 && slot < 9 + PAINTS.length && !c.kind.ownColors() && charge(p, PAINT)) c.setColor(PAINTS[slot - 9].getTextureDiffuseColor());
        else return;
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    @Nullable
    private Vehicle car() {
        return level.getEntitiesOfClass(Vehicle.class, new AABB(worldPosition).inflate(8), v -> v.mobDriver() == null)
                .stream().min(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(worldPosition.getCenter()))).orElse(null);
    }

    static String colorName(DyeColor c) {
        return switch (c) {
            case WHITE -> "biały";
            case RED -> "czerwony";
            case ORANGE -> "pomarańczowy";
            case YELLOW -> "żółty";
            case LIME -> "limonkowy";
            case GREEN -> "zielony";
            case GRAY -> "szary";
            case LIGHT_BLUE -> "błękitny";
            case BLUE -> "niebieski";
            case PURPLE -> "fioletowy";
            case BLACK -> "czarny";
            default -> c.getName();
        };
    }

    // ---- skup ----

    @Override
    public void sell(ItemStack own, Player p) {
        if (kind() != CityBlock.Kind.SHOP || own.isEmpty() || !Staff.works(level, worldPosition)) return;
        int g = Prices.buys(own);
        if (g == 0) {
            Drogi.say(p, "§eTego sklep nie skupuje.");
            return;
        }
        int zl = Math.min(g * own.getCount(), till) / 100;
        if (zl == 0) {
            Drogi.say(p, till < 100 ? "§eW kasie nie ma pieniędzy." : "§eZa mało na 1 zł. Przynieś co najmniej " + (99 + g) / g + " sztuk.");
            return;
        }
        int n = (zl * 100 + g - 1) / g; // tylko tyle sztuk, ile potrzeba na pelne zlotowki
        String name = own.getHoverName().getString();
        put(own.getItem(), n);
        own.shrink(n);
        till -= zl * 100;
        setChanged();
        Money.give(p, zl);
        Drogi.say(p, "§aSprzedano: " + name + " x" + n + " za " + zl + " zł.");
    }

    private void put(Item i, int n) {
        stock.merge(i, n, (a, b) -> Math.min(MAX_STOCK, a + b));
    }

    /** Dla mieszkancow z moda Wioska, opis w pl.wioska.Market. */
    Object trade(Object what) {
        if (kind() != CityBlock.Kind.SHOP || !Staff.works(level, worldPosition)) return what instanceof Boolean ? false : 0;
        if (what instanceof Boolean) return true;
        if (what instanceof ItemStack s) {
            int g = Prices.buys(s);
            if (g == 0) return 0;
            int n = Math.min(s.getCount(), till / g);
            if (n == 0) return 0;
            put(s.getItem(), n);
            s.shrink(n);
            till -= g * n;
            setChanged();
            return g * n;
        }
        if (what instanceof Integer budget && budget >= 300) {
            till += 300;
            setChanged();
            return 300;
        }
        return 0;
    }

    // ---- klienci NPC ----

    final Diners diners = new Diners();

    void serverTick() {
        ticks++;
        if (kind() == CityBlock.Kind.RESTAURANT) {
            diners.tick(this, ticks);
            return;
        }
        if (customer != null && ticks % 20 == 0) serve();
        int every = kind() == CityBlock.Kind.SHOP ? 2400 : kind() == CityBlock.Kind.DEALER ? 6000 : 3000;
        if (ticks % every == 0 && level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 64, false) != null) npc();
    }

    void npc() {
        if (!Staff.works(level, worldPosition)) return;
        if (kind() == CityBlock.Kind.RESTAURANT) {
            diners.invite(this);
            return;
        }
        if (kind() == CityBlock.Kind.GARAGE) {
            for (Vehicle v : level.getEntitiesOfClass(Vehicle.class, new AABB(worldPosition).inflate(64), v -> v.civil && v.mobDriver() != null && v.garage == null && v.engine() < 3)) {
                v.garage = worldPosition;
                return;
            }
            return;
        }
        List<Villager> near = level.getEntitiesOfClass(Villager.class, new AABB(worldPosition).inflate(24), v -> !v.isBaby() && !v.isSleeping() && !v.isPassenger() && !v.isNoAi());
        if (near.isEmpty()) return;
        customer = near.get(level.random.nextInt(near.size()));
        patience = 400;
    }

    private void serve() {
        Villager v = customer;
        patience -= 20;
        if (!v.isAlive() || v.isPassenger() || !Staff.works(level, worldPosition)) {
            customer = null;
            return;
        }
        if (v.distanceToSqr(worldPosition.getCenter()) > 14 && patience > 0) {
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(worldPosition, 0.6F, 2));
            return;
        }
        customer = null;
        if (kind() == CityBlock.Kind.DEALER && !sellTo(v)) return;
        if (kind() == CityBlock.Kind.SHOP) till += 100 * (1 + level.random.nextInt(4));
        setChanged();
        ((ServerLevel) level).sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.6, v.getZ(), 8, 0.4, 0.4, 0.4, 0);
        level.playSound(null, worldPosition, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1, 1);
    }

    /** Mieszkaniec kupuje auto i od razu nim odjezdza. Wlasciciel dostaje prowizje. */
    boolean sellTo(Villager v) {
        BlockPos road = RoadPath.nearest(level, worldPosition, 12);
        if (road == null || level.getEntitiesOfClass(Vehicle.class, new AABB(worldPosition).inflate(96), x -> x.civil).size() >= 3) return false;
        CarOffer c = CARS.get(level.random.nextInt(12));
        Vehicle car = (c.kind == Kind.TRUCK ? Kind.CAR : c.kind).type().create(level);
        car.moveTo(road.getX() + 0.5, road.getY() + 1, road.getZ() + 0.5, 0, 0);
        car.setColor(c.color == DyeColor.BLACK ? 0x7A3E9D : c.color.getTextureDiffuseColor()); // czarne auta maja tylko zlodzieje i gracze
        car.civil = true;
        level.addFreshEntity(car);
        v.releasePoi(MemoryModuleType.HOME);
        car.hire(v);
        till += 2000;
        return true;
    }

    /** Auto mieszkanca dojechalo do warsztatu. */
    void service(Vehicle v) {
        if (!Staff.works(level, worldPosition) || v.engine() >= 3) return;
        v.setTune(v.tune() + 1);
        till += 1000;
        setChanged();
        level.playSound(null, worldPosition, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.5F, 1.4F);
    }

    // ---- zapis ----

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        t.putInt("kasa", till);
        if (owner != null) t.putUUID("wlasciciel", owner);
        CompoundTag s = new CompoundTag();
        stock.forEach((i, n) -> s.putInt(BuiltInRegistries.ITEM.getKey(i).toString(), n));
        t.put("towar", s);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        till = t.contains("kasa") ? t.getInt("kasa") : START;
        owner = t.hasUUID("wlasciciel") ? t.getUUID("wlasciciel") : null;
        stock.clear();
        CompoundTag s = t.getCompound("towar");
        for (String k : s.getAllKeys()) BuiltInRegistries.ITEM.getOptional(ResourceLocation.parse(k)).ifPresent(i -> stock.put(i, s.getInt(k)));
    }
}
