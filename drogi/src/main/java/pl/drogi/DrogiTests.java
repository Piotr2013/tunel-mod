package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Drogi.ID)
@PrefixGameTestTemplate(false)
public final class DrogiTests {
    private static final String EMPTY = "pusty";

    private static ItemStack zl(int index, int count) {
        return new ItemStack(Drogi.MONEY.get(index).get(), count);
    }

    /** Droga w ksztalcie L, szeroka na 5. */
    private static void road(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) {
            boolean road = z >= 2 && z <= 6 && x >= 1 && x <= 22 || x >= 18 && x <= 22 && z >= 2 && z <= 22;
            h.setBlock(new BlockPos(x, 1, z), road ? Drogi.ASPHALT.get() : Blocks.GRASS_BLOCK);
        }
    }

    private static Vehicle vehicle(GameTestHelper h, Kind k, BlockPos at, float yaw) {
        Vehicle v = h.spawn(k.type(), at);
        v.setYRot(yaw);
        return v;
    }

    @GameTest(template = EMPTY, batch = "dostawa", timeoutTicks = 1500)
    public static void ciezarowkaWozi(GameTestHelper h) {
        road(h);
        BlockPos a = new BlockPos(2, 2, 7), b = new BlockPos(17, 2, 21), post = new BlockPos(10, 2, 1);
        h.setBlock(a, Drogi.STOP.get());
        h.setBlock(a.south(), Blocks.CHEST);
        h.setBlock(b, Drogi.STOP.get().defaultBlockState().setValue(StopBlock.UNLOAD, true));
        h.setBlock(b.west(), Blocks.CHEST);
        h.setBlock(post, Drogi.BARRIER.get().defaultBlockState().setValue(GatePostBlock.FACING, Direction.SOUTH));
        GatePostBlock.growArm(h.getLevel(), h.absolutePos(post), h.getBlockState(post));
        h.assertBlockPresent(Drogi.ARM.get(), new BlockPos(10, 2, 6));
        for (int y = 2; y <= 4; y++) for (int x = 18; x <= 22; x++) h.setBlock(new BlockPos(x, y, 13), Drogi.GARAGE_DOOR.get());
        ((Container) h.getLevel().getBlockEntity(h.absolutePos(a.south()))).setItem(0, new ItemStack(Items.IRON_INGOT, 10));
        Vehicle v = vehicle(h, Kind.TRUCK, new BlockPos(6, 2, 4), -90);
        v.route.add(h.absolutePos(a));
        v.route.add(h.absolutePos(b));
        h.assertTrue(v.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 9))), "kierowca nie wsiadl");
        h.succeedWhen(() -> {
            int n = ((Container) h.getLevel().getBlockEntity(h.absolutePos(b.west()))).countItem(Items.IRON_INGOT);
            h.assertTrue(n == 10, "dowieziono " + n + ", w bagazniku " + v.trunk.countItem(Items.IRON_INGOT) + ", stoi na " + h.relativePos(v.blockPosition()) + ", przystanek " + v.stop);
            h.assertTrue(!h.getBlockState(post).getValue(GatePostBlock.OPEN), "szlaban sie nie zamknal");
            h.assertTrue(!h.getBlockState(new BlockPos(20, 3, 13)).getValue(GarageDoorBlock.OPEN), "brama sie nie zamknela");
        });
    }

    @GameTest(template = EMPTY, batch = "bramka")
    public static void bramkaPobieraOplate(GameTestHelper h) {
        road(h);
        BlockPos post = new BlockPos(10, 2, 1);
        h.setBlock(post, Drogi.TOLL.get().defaultBlockState().setValue(GatePostBlock.FACING, Direction.SOUTH));
        BlockPos abs = h.absolutePos(post);
        GatePostBlock.growArm(h.getLevel(), abs, h.getBlockState(post));
        TollBlockEntity be = (TollBlockEntity) h.getLevel().getBlockEntity(abs);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        h.assertTrue(!GatePostBlock.pay(h.getLevel(), abs, be, p), "wpuscilo bez pieniedzy");
        p.getInventory().add(zl(0, 3));
        h.assertTrue(GatePostBlock.pay(h.getLevel(), abs, be, p), "nie przyjelo zaplaty");
        h.assertTrue(Money.count(p.getInventory()) == 2 && be.bank() == 1, "zla kwota");
        h.assertTrue(h.getBlockState(new BlockPos(10, 2, 4)).getValue(GateArmBlock.OPEN), "ramie sie nie podnioslo");
        h.setBlock(post, Blocks.AIR);
        h.assertBlockNotPresent(Drogi.ARM.get(), new BlockPos(10, 2, 6));
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "policja", timeoutTicks = 800)
    public static void policjaDojezdzaIDajeMandat(GameTestHelper h) {
        road(h);
        Vehicle car = vehicle(h, Kind.CAR, new BlockPos(20, 2, 20), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(car.position());
        p.getInventory().add(zl(3, 1));
        h.assertTrue(p.startRiding(car, true), "gracz nie wsiadl");
        Police.report(car, "test");
        Vehicle police = vehicle(h, Kind.POLICE, new BlockPos(3, 2, 4), -90);
        var cop = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9));
        PoliceBadgeItem.hire(cop);
        h.assertTrue(PoliceBadgeItem.board(cop) == police, "policjant nie wsiadl");
        h.succeedWhen(() -> h.assertTrue(Money.count(p.getInventory()) == 5 && car.wanted == 0,
                "zlotych " + Money.count(p.getInventory()) + ", radiowoz na " + h.relativePos(police.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "rozne")
    public static void walecZnakIZapis(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        BlockPos from = h.absolutePos(new BlockPos(10, 1, 5));
        var plan = RollerItem.plan(h.getLevel(), from, Direction.SOUTH);
        h.assertTrue(plan.size() == 40, "blokow drogi: " + plan.size());
        h.setBlock(new BlockPos(8, 2, 8), Drogi.SIGN.get().defaultBlockState().setValue(LimitSignBlock.LIMIT, 3));
        h.assertTrue(LimitSignBlock.limitAt(h.getLevel(), from) == 90, "znak nie dziala");
        Vehicle fast = vehicle(h, Kind.CAR, new BlockPos(12, 2, 12), 0), cop = vehicle(h, Kind.POLICE, new BlockPos(18, 2, 12), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.startRiding(fast, true);
        fast.measured = 1.0; // 72 km/h
        h.assertTrue(Police.findSuspect(cop) == null, "lapie mimo ograniczenia do 90");
        h.setBlock(new BlockPos(8, 2, 8), Drogi.SIGN.get().defaultBlockState().setValue(LimitSignBlock.LIMIT, 0));
        fast.tickCount += 100;
        h.assertTrue(Police.findSuspect(cop) == fast && fast.crime.contains("30"), "nie lapie przy ograniczeniu do 30");
        p.stopRiding();
        fast.setFuel(200);
        p.getInventory().add(zl(0, 1));
        FuelBlock.sell(fast, p);
        h.assertTrue(fast.fuel() == 700 && Money.count(p.getInventory()) == 0, "zle tankowanie: " + fast.fuel());
        Vehicle v = vehicle(h, Kind.TRUCK, new BlockPos(5, 2, 15), 0);
        v.setColor(0x123456);
        v.trunk.setItem(53, new ItemStack(Items.DIAMOND, 7));
        v.route.add(from);
        CompoundTag t = v.saveWithoutId(new CompoundTag());
        Vehicle copy = Kind.TRUCK.type().create(h.getLevel());
        copy.load(t);
        h.assertTrue(copy.color() == 0x123456 && copy.trunk.getItem(53).getCount() == 7 && copy.route.equals(v.route), "zapis gubi dane");
        h.succeed();
    }

    /** Kierowca placi za bramke, tankuje i czeka, az w skrzyni bedzie dosc pieniedzy. */
    @GameTest(template = EMPTY, batch = "wyplata", timeoutTicks = 2500)
    public static void kierowcaTankujePlaciICzekaNaWyplate(GameTestHelper h) {
        road(h);
        BlockPos post = new BlockPos(9, 2, 1), stop = new BlockPos(17, 2, 21), pay = new BlockPos(14, 2, 21), goods = new BlockPos(14, 2, 18);
        h.setBlock(post, Drogi.TOLL.get().defaultBlockState().setValue(GatePostBlock.FACING, Direction.SOUTH));
        GatePostBlock.growArm(h.getLevel(), h.absolutePos(post), h.getBlockState(post));
        h.setBlock(new BlockPos(15, 2, 7), Drogi.FUEL.get());
        h.setBlock(stop, Drogi.STOP.get().defaultBlockState().setValue(StopBlock.UNLOAD, true));
        h.setBlock(pay, Blocks.CHEST);
        h.setBlock(goods, Blocks.CHEST);
        StopBlockEntity be = (StopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(stop));
        be.pay = h.absolutePos(pay);
        be.goods = h.absolutePos(goods);
        h.assertTrue(Payroll.stopFor(h.getLevel(), h.absolutePos(pay)) == be, "skrzynia nie zna przystanku");
        Container money = (Container) h.getLevel().getBlockEntity(h.absolutePos(pay));
        money.setItem(0, zl(2, 1));
        Vehicle v = vehicle(h, Kind.TRUCK, new BlockPos(4, 2, 4), -90);
        v.trunk.setItem(0, new ItemStack(Items.COAL, 20));
        v.setFuel(300);
        v.route.add(h.absolutePos(stop));
        v.route.add(h.absolutePos(new BlockPos(2, 2, 7)));
        v.hire(h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9)));
        boolean[] waited = {false};
        h.onEachTick(() -> {
            if (!waited[0] && be.due > 0) {
                waited[0] = true;
                h.assertTrue(be.tolls == 1 && be.fuel == 3 && be.due == 8, "zly rachunek: " + be.tolls + " + " + be.fuel + " = " + be.due);
                h.assertTrue(Money.count(money) == 5, "zabral za wczesnie");
                money.setItem(5, zl(3, 1));
            }
        });
        h.succeedWhen(() -> {
            h.assertTrue(waited[0] && be.due == 0 && !v.unpaid, "czekal " + waited[0] + ", rachunek " + be.due + ", " + v.status() + ", paliwo " + v.fuel());
            h.assertTrue(Money.count(money) == 7, "w kasie " + Money.count(money));
            h.assertTrue(((Container) h.getLevel().getBlockEntity(h.absolutePos(goods))).countItem(Items.COAL) == 20, "towar nie w tej skrzyni");
            h.assertTrue(((TollBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(post))).bank() == 1, "bramka nie dostala pieniedzy");
        });
    }

    @GameTest(template = EMPTY, batch = "bank")
    public static void bankIReszta(GameTestHelper h) {
        road(h);
        BlockPos counter = new BlockPos(10, 2, 12), vault = new BlockPos(6, 2, 12);
        h.setBlock(counter, Drogi.COUNTER.get());
        h.setBlock(vault, Drogi.VAULT.get());
        VaultBlockEntity v = (VaultBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(vault));
        BankData bd = BankData.get(h.getLevel());
        int first = bd.firstVault();
        h.assertTrue(first == 500 && bd.firstVault() == 0 && v.cash == 0, "zapas startowy " + first);
        v.add(first);
        h.assertTrue(Bank.vault(h.getLevel(), h.absolutePos(counter)) == v && v.cash == VaultBlockEntity.START, "okienko nie widzi skarbca");
        var villager = h.spawn(EntityType.VILLAGER, new BlockPos(11, 2, 12));
        h.assertTrue(!Staff.works(h.getLevel(), h.absolutePos(counter)), "dziala bez kasjera");
        BlockPos post = Staff.vacancy(h.getLevel(), villager.blockPosition());
        h.assertTrue(h.absolutePos(counter).equals(post), "zle miejsce pracy");
        Staff s = Staff.hire(villager, post);
        h.assertTrue(s != null && s.role() == Staff.Role.CLERK && Staff.works(h.getLevel(), post), "kasjer nie pracuje");
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Items.EMERALD, 37));
        Bank.exchange(p, v);
        h.assertTrue(Money.count(p.getInventory()) == 37 && p.getInventory().countItem(Items.EMERALD) == 0 && v.cash == 463, "zla wymiana");
        h.assertTrue(Money.pay(p, 8) && Money.count(p.getInventory()) == 29 && !Money.pay(p, 30), "zla reszta: " + Money.count(p.getInventory()));
        Bank.deposit(p, v);
        h.assertTrue(Money.count(p.getInventory()) == 0 && BankData.get(h.getLevel()).balance(p.getUUID()) == 29 && v.cash == 492, "zla wplata");
        Bank.withdraw(p, v, 20);
        h.assertTrue(Money.count(p.getInventory()) == 20 && BankData.get(h.getLevel()).balance(p.getUUID()) == 9, "zla wyplata");
        for (int i = 0; i < Money.VALUES.length; i++) h.assertTrue(Money.value(zl(i, 2)) == Money.VALUES[i] * 2, "nominal " + i);
        h.succeed();
    }

    /** Drukarz drukuje, a furgonetka wiezie pieniadze przez platna bramke i nie placi. */
    @GameTest(template = EMPTY, batch = "furgonetka", timeoutTicks = 3500)
    public static void furgonetkaWieziePieniadze(GameTestHelper h) {
        road(h);
        BlockPos press = new BlockPos(3, 2, 9), vault = new BlockPos(16, 2, 20), post = new BlockPos(11, 2, 1);
        h.setBlock(press, Drogi.PRESS.get());
        h.setBlock(vault, Drogi.VAULT.get());
        h.setBlock(post, Drogi.TOLL.get().defaultBlockState().setValue(GatePostBlock.FACING, Direction.SOUTH));
        GatePostBlock.growArm(h.getLevel(), h.absolutePos(post), h.getBlockState(post));
        PressBlockEntity f = (PressBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(press));
        f.printed = 40; // dwie prasy razem maja dosc na kurs
        h.setBlock(new BlockPos(1, 2, 9), Drogi.PRESS.get());
        ((PressBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(1, 2, 9)))).printed = 40;
        f.setItem(0, new ItemStack(Items.PAPER, 1));
        Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(4, 2, 10)), h.absolutePos(press));
        Vehicle van = vehicle(h, Kind.VAN, new BlockPos(7, 2, 4), -90);
        van.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 9)));
        VaultBlockEntity v = (VaultBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(vault));
        h.succeedWhen(() -> {
            h.assertTrue(v.cash == 100 - Wages.COURIER, "skarbiec " + v.cash + ", fabryka " + f.printed + ", furgonetka " + van.cash + ", " + van.status());
            h.assertTrue(((TollBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(post))).bank() == 0 && van.tolls == 0, "furgonetka zaplacila");
        });
    }

    private static VaultBlockEntity vault(GameTestHelper h, BlockPos at, int cash) {
        h.setBlock(at, Drogi.VAULT.get());
        VaultBlockEntity v = (VaultBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        v.add(cash);
        return v;
    }

    private static long jailed(GameTestHelper h) {
        return h.getLevel().getEntitiesOfClass(Staff.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(12, 2, 12))).inflate(14), s -> s.role() == Staff.Role.JAILED).size();
    }

    /** Caly napad: czarne auto, rabunek, poscig, cela i zwrot pieniedzy. */
    @GameTest(template = EMPTY, batch = "napad", timeoutTicks = 4000)
    public static void zlodziejeTrafiajaDoCeli(GameTestHelper h) {
        road(h);
        VaultBlockEntity v = vault(h, new BlockPos(16, 2, 20), 400);
        h.setBlock(new BlockPos(3, 2, 14), Drogi.STATION.get());
        Vehicle car = Robbery.start(h.getLevel(), v.getBlockPos(), h.absolutePos(new BlockPos(3, 2, 4)), null);
        h.assertTrue(Robbery.black(car) && car.getPassengers().size() == 2, "zle auto zlodziei");
        boolean[] stolen = {false};
        h.succeedWhen(() -> {
            if (!stolen[0] && car.cash == 400 && v.cash == 0 && car.heist == 4) {
                stolen[0] = true;
                Vehicle police = vehicle(h, Kind.POLICE, new BlockPos(5, 2, 4), -90);
                police.hire(h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9)));
            }
            h.assertTrue(stolen[0] && v.cash == 400 && jailed(h) == 2, "etap " + car.heist + ", w aucie " + car.cash + ", skarbiec " + v.cash + ", w celi " + jailed(h));
        });
    }

    @GameTest(template = EMPTY, batch = "ochrona", timeoutTicks = 600)
    public static void ochronaLapieZlodzieja(GameTestHelper h) {
        road(h);
        VaultBlockEntity v = vault(h, new BlockPos(8, 2, 12), 100);
        h.setBlock(new BlockPos(3, 2, 18), Drogi.STATION.get());
        Staff guard = Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 13)), v.getBlockPos());
        h.assertTrue(guard.role() == Staff.Role.GUARD && Robbery.armed(guard), "ochroniarz bez broni");
        Staff thief = Drogi.STAFF.get().create(h.getLevel());
        thief.moveTo(h.absolutePos(new BlockPos(12, 2, 13)).getBottomCenter());
        thief.become(Staff.Role.THIEF, v.getBlockPos());
        h.getLevel().addFreshEntity(thief);
        h.succeedWhen(() -> h.assertTrue(thief.role() == Staff.Role.JAILED && guard.isAlive(), "zlodziej ma " + thief.getHealth()));
    }

    @GameTest(template = EMPTY, batch = "gracz", timeoutTicks = 500)
    public static void graczNapadaNaBank(GameTestHelper h) {
        road(h);
        VaultBlockEntity v = vault(h, new BlockPos(8, 2, 12), 300);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new BlockPos(8, 2, 14)).getBottomCenter());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Drogi.GUN.get()));
        v.startRobbery(p);
        h.assertTrue(v.robber == null && v.alarm == 0, "napad bez czarnego auta");
        Vehicle car = vehicle(h, Kind.CAR, new BlockPos(12, 2, 4), 0);
        car.setColor(Robbery.BLACK);
        v.startRobbery(p);
        h.assertTrue(v.robber == p && v.alarm > 0, "napad nie ruszyl");
        h.succeedWhen(() -> {
            h.assertTrue(Money.count(p.getInventory()) == 300 && v.cash == 0 && car.loot == 300 && car.wanted > 0, "lup " + Money.count(p.getInventory()));
            car.crime = "napad";
            Robbery.punish(car, p);
            h.assertTrue(Money.count(p.getInventory()) == 0 && v.cash == 300, "policja nie zabrala lupu");
        });
    }

    @GameTest(template = EMPTY, batch = "pensje", timeoutTicks = 1000)
    public static void pracownicyBioraPensje(GameTestHelper h) {
        road(h);
        BlockPos desk = h.absolutePos(new BlockPos(8, 2, 12));
        h.setBlock(new BlockPos(8, 2, 12), Drogi.COUNTER.get());
        h.setBlock(new BlockPos(10, 2, 12), Blocks.CHEST);
        var chest = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(10, 2, 12)));
        Staff s = Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 13)), desk);
        s.wage = Wages.DAY - 1;
        h.runAfterDelay(250, () -> {
            h.assertTrue(s.strike() && !Staff.works(h.getLevel(), desk), "pracuje bez wyplaty");
            chest.setItem(0, zl(3, 1));
        });
        h.runAfterDelay(600, () -> {
            h.assertTrue(Money.count(chest) == 4 && !s.strike() && Staff.works(h.getLevel(), desk), "w skrzyni " + Money.count(chest));
            h.succeed();
        });
    }

    private static ShopBlockEntity shop(GameTestHelper h, net.minecraft.world.level.block.Block b, BlockPos at) {
        h.setBlock(at, b);
        Staff s = Staff.hire(h.spawn(EntityType.VILLAGER, at.south()), h.absolutePos(at));
        h.assertTrue(s != null && Staff.works(h.getLevel(), h.absolutePos(at)), "nikt nie pracuje");
        return (ShopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
    }

    @GameTest(template = EMPTY, batch = "sklep")
    public static void sklepKupujeISprzedaje(GameTestHelper h) {
        road(h);
        ShopBlockEntity s = shop(h, Drogi.SHOP.get(), new BlockPos(8, 2, 12));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        ItemStack logs = new ItemStack(Items.OAK_LOG, 10);
        s.sell(logs, p);
        h.assertTrue(logs.getCount() == 2 && Money.count(p.getInventory()) == 2 && s.till == 19800, "skup: " + logs.getCount());
        p.getInventory().add(zl(3, 1));
        s.click(0, false, p);
        h.assertTrue(p.getInventory().countItem(Drogi.HOTDOG.get()) == 1 && Money.count(p.getInventory()) == 7 && s.till == 20300, "zakup hotdoga");
        var cap = h.getLevel().getCapability(Drogi.SHOP_CAP, s.getBlockPos());
        ItemStack wheat = new ItemStack(Items.WHEAT, 20);
        @SuppressWarnings("unchecked") Object paid = cap.apply(wheat);
        h.assertTrue(paid.equals(500) && wheat.isEmpty() && s.stock.get(Items.WHEAT) == 20, "mieszkaniec dostal " + paid);
        ClickMenu m = new ClickMenu(1, p.getInventory(), s);
        h.assertTrue(m.getSlot(Prices.shelf().size()).getItem().is(Items.WHEAT) && m.getSlot(Prices.shelf().size()).getItem().getCount() == 16, "nie odsprzedaje zboza");
        int before = p.getInventory().countItem(Items.BREAD);
        m.clicked(2, 0, net.minecraft.world.inventory.ClickType.PICKUP_ALL, p);
        m.clicked(2, 0, net.minecraft.world.inventory.ClickType.SWAP, p);
        m.clicked(2, 0, net.minecraft.world.inventory.ClickType.THROW, p);
        h.assertTrue(p.getInventory().countItem(Items.BREAD) == before && m.getCarried().isEmpty(), "da sie wyjac towar za darmo");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "warsztat", timeoutTicks = 900)
    public static void salonIMechanik(GameTestHelper h) {
        road(h);
        ShopBlockEntity g = shop(h, Drogi.GARAGE.get(), new BlockPos(8, 2, 12));
        Vehicle car = vehicle(h, Kind.CAR, new BlockPos(9, 2, 8), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(zl(7, 2));
        g.click(0, false, p);
        g.click(2, false, p);
        g.click(17, false, p);
        h.assertTrue(car.engine() == 1 && car.bigTank() && Math.abs(car.maxSpeed() - 1.1) < 1e-6 && car.tank() == 1500 && Robbery.black(car), "zly tuning " + car.tune());
        h.assertTrue(Money.count(p.getInventory()) == 250, "zla cena " + Money.count(p.getInventory()));
        ItemStack kept = VehicleItem.with(car.kind, car.color(), car.tune(), 1400);
        h.assertTrue(kept.is(Drogi.CAR_ITEM.get()) && kept.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag().getInt("tuning") == 9, "auto gubi tuning");
        car.discard();
        ShopBlockEntity s = shop(h, Drogi.DEALER.get(), new BlockPos(14, 2, 12));
        s.click(0, false, p);
        h.assertTrue(p.getInventory().countItem(Drogi.CAR_ITEM.get()) == 1 && Money.count(p.getInventory()) == 130, "salon");
        s.till = ShopBlockEntity.START;
        h.assertTrue(s.sellTo(h.spawn(EntityType.VILLAGER, new BlockPos(14, 2, 10))), "mieszkaniec nie kupil auta");
        Vehicle own = h.getLevel().getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(12, 2, 12))).inflate(14), v -> v.civil).getFirst();
        own.garage = g.getBlockPos();
        h.succeedWhen(() -> h.assertTrue(own.engine() == 1 && s.till == 22000, "mieszkaniec: " + own.status() + " " + own.blockPosition()));
    }

    /** Nowy pracownik bierze pierwsza wyplate od razu, takze z drugiej polowy podwojnej skrzyni, i tylko raz. */
    @GameTest(template = EMPTY, batch = "zaliczka", timeoutTicks = 600)
    public static void pierwszaWyplataOdRazu(GameTestHelper h) {
        road(h);
        h.setBlock(new BlockPos(8, 2, 12), Drogi.VAULT.get());
        var chest = Blocks.CHEST.defaultBlockState().setValue(net.minecraft.world.level.block.ChestBlock.FACING, Direction.SOUTH);
        var type = net.minecraft.world.level.block.ChestBlock.TYPE;
        h.setBlock(new BlockPos(11, 2, 12), chest.setValue(type, net.minecraft.world.level.block.state.properties.ChestType.RIGHT));
        h.setBlock(new BlockPos(12, 2, 12), chest.setValue(type, net.minecraft.world.level.block.state.properties.ChestType.LEFT));
        var left = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(11, 2, 12)));
        var right = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(new BlockPos(12, 2, 12)));
        left.setItem(0, zl(2, 1));
        right.setItem(0, zl(2, 1));
        Staff s = Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 13)), h.absolutePos(new BlockPos(8, 2, 12)));
        h.runAfterDelay(450, () -> {
            h.assertTrue(Money.count(left) + Money.count(right) == 2 && !s.strike(), "w skrzyni " + (Money.count(left) + Money.count(right)));
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "rozdzka_wyplat", timeoutTicks = 700)
    public static void wyplataZeWskazanejSkrzyni(GameTestHelper h) {
        road(h);
        BlockPos near = new BlockPos(9, 2, 14), far = new BlockPos(22, 2, 22);
        h.setBlock(new BlockPos(8, 2, 12), Drogi.VAULT.get());
        h.setBlock(near, Blocks.CHEST);
        h.setBlock(far, Blocks.BARREL);
        var a = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(near));
        var b = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(far));
        a.setItem(0, zl(4, 1));
        b.setItem(0, zl(4, 1));
        Staff s = Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 13)), h.absolutePos(new BlockPos(8, 2, 12)));
        h.assertTrue(PayWandItem.paid(s) && PayWandItem.assign(s, h.absolutePos(far), null), "nie da sie wskazac skrzyni");
        h.runAfterDelay(250, () -> {
            h.assertTrue(Money.count(a) == 20 && Money.count(b) == 12, "wzial ze zlej skrzyni: " + Money.count(a) + " " + Money.count(b));
            h.setBlock(far, Blocks.AIR); // bez wskazanej skrzyni wraca do najblizszej
            s.wage = Wages.DAY - 1;
        });
        h.runAfterDelay(600, () -> {
            h.assertTrue(Money.count(a) == 12, "nie wrocil do najblizszej: " + Money.count(a));
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "szyldy")
    public static void szyldZWlasnaNazwa(GameTestHelper h) {
        BlockPos at = new BlockPos(5, 2, 5), town = new BlockPos(9, 2, 5);
        h.setBlock(at, Drogi.BOARD.get());
        h.setBlock(town, Drogi.CITY_BOARD.get());
        BoardBlockEntity be = (BoardBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new BlockPos(5, 2, 8)).getBottomCenter());
        h.assertTrue(new BoardPayload(h.absolutePos(at), "  Żółta Łódź Piotra ", 1, false).apply(p) && be.text.equals("Żółta Łódź Piotra") && be.style == 1 && !be.lit, "zly napis: " + be.text);
        h.assertTrue(new BoardPayload(h.absolutePos(at), "x".repeat(90), 999, true).apply(p) && be.text.length() == BoardBlockEntity.MAX && be.style < BoardStyle.values().length, "za dlugi napis");
        h.assertTrue(!new BoardPayload(h.absolutePos(town), "Inne miasto", 0, true).apply(p), "da sie zmienic nazwe miasta");
        p.setPos(p.getX() + 40, p.getY(), p.getZ());
        h.assertTrue(!new BoardPayload(h.absolutePos(at), "z daleka", 0, true).apply(p), "zmiana z daleka");
        BoardBlockEntity copy = new BoardBlockEntity(BlockPos.ZERO, Drogi.BOARD.get().defaultBlockState());
        copy.loadWithComponents(be.saveWithoutMetadata(h.getLevel().registryAccess()), h.getLevel().registryAccess());
        h.assertTrue(copy.text.equals(be.text) && copy.lit, "zapis gubi napis");
        h.succeed();
    }

    /** Komisariat w kazda strone: cele, garaz z radiowozem i droga na podjazd. */
    @GameTest(template = EMPTY, batch = "komisariat", timeoutTicks = 400)
    public static void komisariatGotowyDoUzycia(GameTestHelper h) {
        var level = h.getLevel();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos g = h.absolutePos(new BlockPos(12, 1, 12)).above(50);
            var plan = Building.POLICE.plan(g, dir);
            h.assertTrue(Building.canBuild(level, g, plan), "nie da sie zbudowac " + dir);
            Building.POLICE.build(level, g, dir);
            for (var e : plan.entrySet()) h.assertTrue(level.getBlockState(e.getKey()).is(e.getValue().getBlock()), "zly blok " + dir + " " + e.getValue());
            h.assertTrue(!Building.canBuild(level, g, plan), "zniszczylby inny budynek");
            BoardBlockEntity b = (BoardBlockEntity) level.getBlockEntity(Building.local(g, dir, 0, 5, -1));
            h.assertTrue(b.text.equals("Komisariat Kablowo"), "szyld");
            Vehicle car = level.getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(Building.local(g, dir, 8, 1, 5)).inflate(2), v -> v.kind == Kind.POLICE).getFirst();
            h.assertTrue(level.noCollision(car, car.getBoundingBox().deflate(0.05)), "radiowoz stoi w scianie " + dir);
            h.assertTrue(RoadPath.find(level, car.blockPosition(), Building.local(g, dir, 8, 0, -2)) != null, "radiowoz nie wyjedzie z garazu " + dir);
            Staff thief = Drogi.STAFF.get().create(level);
            thief.moveTo(Building.local(g, dir, 0, 1, -3).getBottomCenter());
            thief.become(Staff.Role.THIEF, g);
            level.addFreshEntity(thief);
            Robbery.jail(thief);
            BlockPos in = null;
            for (int x = -4; x <= 4; x++) for (int z = 7; z <= 10; z++) if (Building.local(g, dir, x, 1, z).equals(thief.blockPosition())) in = thief.blockPosition();
            h.assertTrue(in != null && thief.role() == Staff.Role.JAILED, "zlodziej nie trafil do celi " + dir + ": " + thief.blockPosition().subtract(g));
            thief.discard();
            car.discard();
            plan.keySet().forEach(p -> level.setBlock(p, Blocks.AIR.defaultBlockState(), 2 | 16));
        }
        h.succeed();
    }

    /** Karta otwiera drzwi, blokada je trzyma, laser i kamera lapia zlodzieja, a syrena wyje. */
    @GameTest(template = EMPTY, batch = "ochrona_panel", timeoutTicks = 600)
    public static void panelLaserKartaISyrena(GameTestHelper h) {
        road(h);
        for (int x = 4; x <= 12; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 14), Blocks.STONE);
        h.setBlock(new BlockPos(8, 2, 14), Blocks.IRON_DOOR.defaultBlockState());
        h.setBlock(new BlockPos(8, 3, 14), Blocks.IRON_DOOR.defaultBlockState().setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        BlockPos panelAt = new BlockPos(5, 3, 13), readerAt = new BlockPos(9, 3, 13), laserAt = new BlockPos(12, 2, 11), sirenAt = new BlockPos(6, 4, 13);
        h.setBlock(panelAt, Drogi.PANEL.get());
        h.setBlock(readerAt, Drogi.READER.get());
        h.setBlock(laserAt, Drogi.LASER.get().defaultBlockState().setValue(SecurityBlock.FACING, Direction.WEST));
        h.setBlock(sirenAt, Drogi.SIREN.get());
        DeviceBlockEntity panel = (DeviceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(panelAt)), reader = (DeviceBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(readerAt));
        Player boss = h.makeMockPlayer(GameType.SURVIVAL), guest = h.makeMockPlayer(GameType.SURVIVAL);
        boss.setPos(h.absolutePos(new BlockPos(6, 2, 11)).getBottomCenter());
        guest.setPos(boss.position());
        guest.setUUID(java.util.UUID.randomUUID());
        panel.owner = boss.getUUID();
        h.assertTrue(!reader.swipe(guest), "wpuszcza bez karty");
        guest.getInventory().add(CardItem.of(java.util.UUID.randomUUID()));
        h.assertTrue(!reader.swipe(guest), "wpuszcza z obca karta");
        guest.getInventory().add(CardItem.of(panel.code));
        h.assertTrue(reader.swipe(guest) && h.getBlockState(new BlockPos(8, 2, 14)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "karta nie otwiera drzwi");
        panel.locked = true;
        h.assertTrue(!reader.swipe(guest) && reader.swipe(boss), "blokada nie dziala");
        panel.locked = false;
        h.assertTrue(new PanelAction(panel.getBlockPos(), PanelAction.Type.ARM.ordinal()).apply(boss) && panel.armed, "nie da sie uzbroic");
        Player other = h.makeMockPlayer(GameType.SURVIVAL);
        other.setUUID(java.util.UUID.randomUUID());
        other.setPos(boss.position());
        h.assertTrue(!new PanelAction(panel.getBlockPos(), PanelAction.Type.ARM.ordinal()).apply(other) && panel.armed, "obcy rozbraja alarm");
        h.assertTrue(panel.state().getList("urzadzenia", 10).stream().filter(x -> ((CompoundTag) x).getInt("co") >= 0).count() == 3, "panel widzi " + panel.state());
        h.runAfterDelay(100, () -> {
            h.assertTrue(panel.alarm == 0 && !h.getBlockState(new BlockPos(8, 2, 14)).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "falszywy alarm albo drzwi nie zamkniete");
            Staff thief = Drogi.STAFF.get().create(h.getLevel());
            thief.moveTo(h.absolutePos(new BlockPos(7, 2, 11)).getBottomCenter());
            thief.become(Staff.Role.THIEF, BlockPos.ZERO);
            thief.setNoAi(true);
            h.getLevel().addFreshEntity(thief);
        });
        boolean[] rang = {false};
        h.onEachTick(() -> rang[0] |= h.getBlockState(sirenAt).getValue(SecurityBlock.ACTIVE));
        h.succeedWhen(() -> h.assertTrue(h.getTick() > 100 && panel.alarm > 0 && panel.locked && rang[0] && panel.log.getFirst().contains("Laser"), "alarm " + panel.alarm + " " + panel.log));
    }

    @GameTest(template = EMPTY, batch = "bank_plan", timeoutTicks = 400)
    public static void bankGotowyDoUzycia(GameTestHelper h) {
        var level = h.getLevel();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos g = h.absolutePos(new BlockPos(12, 1, 12)).above(50);
            var plan = Building.BANK.plan(g, dir);
            h.assertTrue(Building.canBuild(level, g, plan), "nie da sie zbudowac " + dir);
            Building.BANK.build(level, g, dir);
            for (var e : plan.entrySet()) h.assertTrue(level.getBlockState(e.getKey()).is(e.getValue().getBlock()), "zly blok " + dir + " " + e.getValue());
            BlockPos vaultAt = Building.local(g, dir, 0, 1, 15);
            for (int x : new int[] {-5, -2, 1}) {
                VaultBlockEntity v = Bank.vault(level, Building.local(g, dir, x, 1, 8));
                h.assertTrue(v != null && v.getBlockPos().equals(vaultAt), "okienko nie widzi skarbca");
            }
            DeviceBlockEntity panel = (DeviceBlockEntity) level.getBlockEntity(Building.local(g, dir, -4, 7, 15));
            h.assertTrue(panel.kind() == SecurityBlock.Kind.PANEL && panel.state().getList("urzadzenia", 10).size() == 16, "urzadzen: " + panel.state().getList("urzadzenia", 10).size());
            Player p = h.makeMockPlayer(GameType.SURVIVAL);
            panel.owner = p.getUUID();
            for (int[] r : new int[][] {{3, 2, 7, 4, 1, 8}, {1, 2, 10, 0, 1, 11}, {-2, 7, 8, -3, 6, 9}}) {
                h.assertTrue(((DeviceBlockEntity) level.getBlockEntity(Building.local(g, dir, r[0], r[1], r[2]))).swipe(p)
                        && level.getBlockState(Building.local(g, dir, r[3], r[4], r[5])).getValue(net.minecraft.world.level.block.DoorBlock.OPEN), "karta nie otwiera drzwi " + r[3] + " " + dir);
            }
            Vehicle van = level.getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(Building.local(g, dir, -4, 1, 18)).inflate(2), v -> v.kind == Kind.VAN).getFirst();
            h.assertTrue(level.noCollision(van, van.getBoundingBox().deflate(0.05)) && RoadPath.find(level, van.blockPosition(), vaultAt, 10) != null, "furgonetka nie dojedzie do skarbca " + dir);
            van.discard();
            plan.keySet().forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16));
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "wyplata_kierowcy")
    public static void kierowcaBierzeZeWskazanejSkrzyni(GameTestHelper h) {
        road(h);
        BlockPos stop = new BlockPos(8, 2, 8), chest = new BlockPos(20, 2, 20);
        h.setBlock(stop, Drogi.STOP.get().defaultBlockState().setValue(StopBlock.UNLOAD, true));
        h.setBlock(chest, Blocks.CHEST);
        var c = (net.minecraft.world.Container) h.getLevel().getBlockEntity(h.absolutePos(chest));
        Vehicle truck = vehicle(h, Kind.TRUCK, new BlockPos(6, 2, 4), 0);
        truck.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 12)));
        truck.tolls = 3;
        h.assertTrue(!Payroll.settle(truck, h.absolutePos(stop)), "jedzie bez wyplaty");
        PayWandItem.assign(truck, h.absolutePos(chest), null);
        h.assertTrue(!Payroll.settle(truck, h.absolutePos(stop)), "jedzie, choc skrzynia pusta");
        c.setItem(0, zl(3, 1));
        h.assertTrue(Payroll.settle(truck, h.absolutePos(stop)) && Money.count(c) == 3 && truck.tolls == 0, "zla wyplata: " + Money.count(c));
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "straz", timeoutTicks = 3000)
    public static void strazGasiPozarIWraca(GameTestHelper h) {
        road(h);
        var level = h.getLevel();
        Vehicle truck = vehicle(h, Kind.FIRETRUCK, new BlockPos(3, 2, 4), -90);
        var m = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9));
        PoliceBadgeItem.hire(m, Kind.FIRETRUCK);
        h.assertTrue(PoliceBadgeItem.board(m, Kind.FIRETRUCK) == truck && truck.home != null, "strazak nie wsiadl");
        BlockPos at = h.absolutePos(new BlockPos(15, 2, 21));
        int n = Incidents.startFire(level, at, 7);
        h.assertTrue(n == 7 && Incidents.nearestFire(level, truck.blockPosition(), 40) != null, "pozar " + n);
        boolean[] left = {false};
        h.succeedWhen(() -> {
            left[0] |= truck.home.distToCenterSqr(truck.position()) > 25;
            h.assertTrue(left[0] && Incidents.nearestFire(level, at, 20) == null && truck.home.distToCenterSqr(truck.position()) < 9 && !truck.siren(),
                    truck.status() + ", ogni " + Incidents.fires(level).size() + ", " + h.relativePos(truck.blockPosition()));
        });
    }

    /** Potracony mieszkaniec jedzie karetka do szpitala i wraca do zdrowia z tym samym zawodem. */
    @GameTest(template = EMPTY, batch = "pogotowie", timeoutTicks = 6000)
    public static void karetkaRatujePieszego(GameTestHelper h) {
        road(h);
        var level = h.getLevel();
        BlockPos hospital = new BlockPos(2, 2, 9);
        h.setBlock(hospital, Drogi.HOSPITAL.get());
        var bed = Blocks.WHITE_BED.defaultBlockState().setValue(net.minecraft.world.level.block.BedBlock.FACING, Direction.SOUTH);
        h.setBlock(new BlockPos(5, 2, 9), bed);
        h.setBlock(new BlockPos(5, 2, 10), bed.setValue(net.minecraft.world.level.block.BedBlock.PART, net.minecraft.world.level.block.state.properties.BedPart.HEAD));
        Vehicle car = vehicle(h, Kind.AMBULANCE, new BlockPos(3, 2, 4), -90);
        var m = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 7));
        PoliceBadgeItem.hire(m, Kind.AMBULANCE);
        h.assertTrue(PoliceBadgeItem.board(m, Kind.AMBULANCE) == car, "ratownik nie wsiadl");
        var v = h.spawn(EntityType.VILLAGER, new BlockPos(16, 2, 21));
        v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER).setLevel(3));
        v.setVillagerXp(80);
        Vehicle guilty = vehicle(h, Kind.CAR, new BlockPos(20, 2, 14), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(guilty.position());
        p.startRiding(guilty, true);
        Incidents.hit(v, guilty, p);
        h.assertTrue(v.isRemoved() && guilty.wanted > 0 && Incidents.nearestCasualty(level, car.blockPosition(), 40) != null, "nie ma poszkodowanego");
        boolean[] slept = {false};
        h.succeedWhen(() -> {
            var area = new net.minecraft.world.phys.AABB(h.absolutePos(new BlockPos(12, 2, 12))).inflate(14);
            for (Staff s : level.getEntitiesOfClass(Staff.class, area, s -> s.role() == Staff.Role.PATIENT)) slept[0] |= s.isSleeping();
            boolean back = !level.getEntitiesOfClass(net.minecraft.world.entity.npc.Villager.class, area, x -> x.getVillagerXp() == 80
                    && x.getVillagerData().getProfession() == net.minecraft.world.entity.npc.VillagerProfession.FARMER && x.getVillagerData().getLevel() == 3).isEmpty();
            h.assertTrue(slept[0] && back, car.status() + ", w lozku " + slept[0] + ", wrocil " + back + ", " + h.relativePos(car.blockPosition()));
        });
    }

    @GameTest(template = EMPTY, batch = "remiza_szpital", timeoutTicks = 400)
    public static void remizaISzpitalGotowe(GameTestHelper h) {
        var level = h.getLevel();
        for (Building b : new Building[] {Building.FIRE, Building.HOSPITAL, Building.POST}) for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos g = h.absolutePos(new BlockPos(12, 1, 12)).above(50);
            var plan = b.plan(g, dir);
            h.assertTrue(Building.canBuild(level, g, plan), "nie da sie zbudowac " + b + " " + dir);
            b.build(level, g, dir);
            for (var e : plan.entrySet()) h.assertTrue(level.getBlockState(e.getKey()).is(e.getValue().getBlock()), "zly blok " + b + " " + dir + " " + e.getValue());
            Vehicle car = level.getEntitiesOfClass(Vehicle.class, new net.minecraft.world.phys.AABB(g).inflate(24, 6, 24), v -> v.home != null).getFirst();
            h.assertTrue(level.noCollision(car, car.getBoundingBox().deflate(0.05)), "woz stoi w scianie " + b + " " + dir);
            h.assertTrue(RoadPath.find(level, car.blockPosition(), Building.local(g, dir, b == Building.HOSPITAL ? 10 : 8, 0, -3)) != null, "nie wyjedzie " + b + " " + dir);
            if (b == Building.HOSPITAL) {
                Staff s = Incidents.casualty(level, Building.local(g, dir, 0, 1, 2), null);
                Incidents.admit(s, Building.local(g, dir, 0, 1, 5));
                h.assertTrue(s.isSleeping() && s.role() == Staff.Role.PATIENT, "pacjent bez lozka " + dir);
                s.discard();
            }
            car.discard();
            plan.keySet().forEach(q -> level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16));
        }
        h.succeed();
    }

    /** Auto, ktore jezdzi w kolko po drodze miedzy dwoma przystankami. */
    private static Vehicle shuttle(GameTestHelper h) {
        road(h);
        BlockPos a = new BlockPos(2, 2, 7), b = new BlockPos(17, 2, 21);
        h.setBlock(a, Drogi.STOP.get());
        h.setBlock(b, Drogi.STOP.get());
        Vehicle v = vehicle(h, Kind.CAR, new BlockPos(3, 2, 4), -90);
        v.route.add(h.absolutePos(b));
        v.route.add(h.absolutePos(a));
        h.assertTrue(v.hire(h.spawn(EntityType.VILLAGER, new BlockPos(4, 2, 9))), "kierowca nie wsiadl");
        return v;
    }

    private static net.minecraft.world.level.block.state.BlockState west(net.minecraft.world.level.block.Block b) {
        return b.defaultBlockState().setValue(RoadSignBlock.FACING, Direction.WEST);
    }

    @GameTest(template = EMPTY, batch = "swiatla", timeoutTicks = 6000)
    public static void kierowcySluchajaSwiatel(GameTestHelper h) {
        Vehicle v = shuttle(h);
        BlockPos at = new BlockPos(12, 2, 7);
        h.setBlock(at, west(Drogi.LIGHT.get()));
        double line = h.absolutePos(at).getX() + 0.5;
        double[] last = {v.getX()};
        int[] n = new int[2];
        h.onEachTick(() -> {
            int now = TrafficLightBlock.phase(h.getLevel().getGameTime(), Direction.Axis.X);
            if (last[0] < line && v.getX() >= line) {
                h.assertTrue(now != TrafficLightBlock.RED || n[0] < 0, "przejechal na czerwonym");
                n[0]++;
            }
            if (now == TrafficLightBlock.RED && v.waiting() && v.speed < 0.02) n[1]++;
            last[0] = v.getX();
        });
        h.succeedWhen(() -> h.assertTrue(n[0] >= 4 && n[1] > 40 && h.getBlockState(at).getValue(TrafficLightBlock.PHASE) == TrafficLightBlock.GREEN,
                "przejazdow " + n[0] + ", czekal " + n[1] + ", " + v.status() + " " + v.position()));
    }

    @GameTest(template = EMPTY, batch = "znaki", timeoutTicks = 3000)
    public static void kierowcySluchajaZnakow(GameTestHelper h) {
        Vehicle v = shuttle(h);
        BlockPos stop = new BlockPos(9, 2, 7), cross = new BlockPos(22, 2, 12);
        h.setBlock(stop, west(Drogi.SIGN_STOP.get()));
        h.setBlock(new BlockPos(17, 2, 13), Drogi.SIGN_CROSSING.get().defaultBlockState()); // na poludnie jedzie sie przodem do polnocnej strony znaku
        for (int x = 18; x <= 22; x++) h.setBlock(new BlockPos(x, 1, 13), Drogi.ZEBRA.get());
        var walker = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(20, 2, 13));
        double line = h.absolutePos(stop).getX() + 0.5, zebra = h.absolutePos(cross).getZ() + 0.5;
        boolean[] seen = new boolean[2];
        int[] wait = {0};
        h.onEachTick(() -> {
            if (v.getX() < line && v.getX() > line - 5 && v.speed < 0.01 && v.waiting()) seen[0] = true;
            h.assertTrue(v.getX() < line || seen[0], "nie zatrzymal sie na STOP");
            if (walker.isAlive()) {
                h.assertTrue(v.getZ() < zebra, "nie przepuscil pieszego");
                if (v.speed < 0.01 && v.getZ() > zebra - 7 && ++wait[0] > 60) walker.discard();
            }
        });
        h.succeedWhen(() -> h.assertTrue(!walker.isAlive() && v.getZ() > zebra + 3, v.status() + " " + h.relativePos(v.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "zakaz")
    public static void zakazWjazduZmieniaTrase(GameTestHelper h) {
        road(h);
        BlockPos west = h.absolutePos(new BlockPos(3, 2, 4)), south = h.absolutePos(new BlockPos(20, 2, 20));
        h.assertTrue(RoadPath.find(h.getLevel(), west, south) != null, "nie ma trasy bez znaku");
        h.setBlock(new BlockPos(12, 2, 7), west(Drogi.SIGN_NO_ENTRY.get()));
        h.assertTrue(RoadPath.find(h.getLevel(), west, south) == null, "wjezdza pod zakaz");
        h.assertTrue(RoadPath.find(h.getLevel(), south, west) != null, "zakaz dziala w zla strone");
        h.assertTrue(RoadPath.find(h.getLevel(), west, south, 5, false) != null, "sluzby nie przejada");
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "skup", timeoutTicks = 400)
    public static void skrzyniaSprzedajeSama(GameTestHelper h) {
        BlockPos chest = new BlockPos(5, 2, 5);
        h.setBlock(chest, Blocks.CHEST);
        var who = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(8, 2, 8));
        Container c = (Container) h.getLevel().getBlockEntity(h.absolutePos(chest));
        c.setItem(0, new ItemStack(Items.WHEAT, 40));
        c.setItem(3, new ItemStack(Items.DIAMOND_SWORD));
        SaleData.get(h.getLevel()).mark(h.absolutePos(chest), who.getUUID());
        BlockPos lada = new BlockPos(14, 2, 5);
        int[] first = {0};
        h.succeedWhen(() -> {
            int g = who.getPersistentData().getInt(SaleData.ACCOUNT);
            if (first[0] == 0) {
                h.assertTrue(g == 40 * 25 * 80 / 100, "hurtownia zaplacila " + g);
                h.assertTrue(c.getItem(0).isEmpty() && c.countItem(Items.DIAMOND_SWORD) == 1, "zla zawartosc skrzyni");
                first[0] = g;
                h.setBlock(lada, Drogi.SHOP.get());
                Staff s = Drogi.STAFF.get().create(h.getLevel());
                BlockPos post = h.absolutePos(lada);
                s.moveTo(post.getX() + 0.5, post.getY(), post.getZ() + 1.5);
                s.become(Staff.Role.SELLER, post);
                h.getLevel().addFreshEntity(s);
                c.setItem(1, new ItemStack(Items.COAL, 10));
            }
            ShopBlockEntity shop = (ShopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(lada));
            h.assertTrue(g == first[0] + 500 && shop.stock.getOrDefault(Items.COAL, 0) == 10, "sklep zaplacil " + (g - first[0]) + ", na polce " + shop.stock);
        });
    }

    @GameTest(template = EMPTY, batch = "garaz_domowy", timeoutTicks = 3000)
    public static void mieszkaniecWyjezdzaZGarazuIWraca(GameTestHelper h) {
        road(h);
        BlockPos marker = h.absolutePos(new BlockPos(6, 2, 10)); // wyjazd na polnoc, czyli na droge
        for (int x = 4; x <= 8; x += 4) for (int z = 10; z <= 14; z++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, z), Blocks.BRICKS);
        for (int x = 4; x <= 8; x++) for (int y = 2; y <= 4; y++) h.setBlock(new BlockPos(x, y, 14), Blocks.BRICKS);
        Vehicle v = vehicle(h, Kind.CAR, new BlockPos(6, 2, 12), 180);
        var m = h.spawn(EntityType.VILLAGER, new BlockPos(10, 2, 9));
        CompoundTag t = new CompoundTag();
        t.putLong("garaz", marker.asLong());
        t.putInt("kier", Direction.NORTH.get2DDataValue());
        m.getPersistentData().put(HouseTrip.KEY, t);
        h.assertTrue(v.hire(m), "nie wsiadl");
        double[] far = {0};
        h.succeedWhen(() -> {
            far[0] = Math.max(far[0], Math.sqrt(marker.distToCenterSqr(v.position())));
            h.assertTrue(far[0] > 10 && !m.isPassenger() && !m.isNoAi() && !m.getPersistentData().contains(HouseTrip.KEY), v.status() + " " + h.relativePos(v.blockPosition()) + " najdalej " + far[0]);
            h.assertTrue(HouseTrip.park(t).closerThan(v.blockPosition(), 1.5), "zle zaparkowal " + h.relativePos(v.blockPosition()));
        });
    }

    @GameTest(template = EMPTY, batch = "wiele_pozarow")
    public static void losowyPozarNigdyNieWywalaSerwera(GameTestHelper h) {
        road(h);
        BlockPos at = h.absolutePos(new BlockPos(9, 2, 14));
        for (int i = 0; i < 600; i++) {
            Incidents.startFire(h.getLevel(), at, 6);
            for (BlockPos p : BlockPos.betweenClosed(at.offset(-4, -2, -4), at.offset(4, 2, 4))) if (h.getLevel().getBlockState(p).is(Drogi.BLAZE.get())) h.getLevel().removeBlock(p, false);
        }
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "zakladki")
    public static void kazdyPrzedmiotMaZakladke(GameTestHelper h) {
        java.util.Set<net.minecraft.world.item.Item> shown = new java.util.HashSet<>();
        Tabs.ALL.forEach((id, l) -> {
            java.util.Set<net.minecraft.world.item.Item> own = new java.util.HashSet<>();
            l.forEach(i -> h.assertTrue(own.add(i.get().asItem()), "dwa razy w " + id + ": " + i.get().asItem()));
            shown.addAll(own);
        });
        Drogi.ITEMS.getEntries().forEach(i -> h.assertTrue(shown.contains(i.get()), "bez zakladki: " + i.getId()));
        h.succeed();
    }

    /** Zlodzieje napadaja tez stacje paliw, a po zatrzymaniu kasa wraca. */
    @GameTest(template = EMPTY, batch = "napad_stacja", timeoutTicks = 4000)
    public static void zlodziejeNapadajaNaStacje(GameTestHelper h) {
        road(h);
        BlockPos at = h.absolutePos(new BlockPos(16, 2, 20));
        h.setBlock(new BlockPos(16, 2, 20), Drogi.FUEL.get());
        h.setBlock(new BlockPos(3, 2, 14), Drogi.STATION.get());
        int full = Targets.cash(h.getLevel(), at);
        h.assertTrue(full == 120 && Targets.around(h.getLevel(), at).contains(at), "stacja nie jest celem, kasa " + full);
        Vehicle car = Robbery.start(h.getLevel(), at, h.absolutePos(new BlockPos(3, 2, 4)), null);
        boolean[] stolen = {false};
        h.succeedWhen(() -> {
            if (!stolen[0] && car.cash == full && car.heist == 4) {
                stolen[0] = true;
                h.assertTrue(Targets.cash(h.getLevel(), at) < 10 && HoldUp.at(h.getLevel(), at) != null, "bez alarmu albo kasa nietknieta");
                vehicle(h, Kind.POLICE, new BlockPos(5, 2, 4), -90).hire(h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9)));
            }
            h.assertTrue(stolen[0] && jailed(h) == 2 && Targets.cash(h.getLevel(), at) == full, "etap " + car.heist + ", w aucie " + car.cash + ", w celi " + jailed(h));
        });
    }

    @GameTest(template = EMPTY, batch = "napad_gracza", timeoutTicks = 700)
    public static void graczNapadaNaSklepIDrukarnie(GameTestHelper h) {
        road(h);
        BlockPos shop = new BlockPos(6, 2, 12), press = new BlockPos(9, 2, 12);
        h.setBlock(shop, Drogi.SHOP.get());
        h.setBlock(press, Drogi.PRESS.get());
        ((PressBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(press))).printed = 340;
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new BlockPos(8, 2, 13)).getBottomCenter());
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Drogi.GUN.get()));
        HoldUp.start(h.getLevel(), h.absolutePos(shop), p);
        h.assertTrue(HoldUp.at(h.getLevel(), h.absolutePos(shop)) == null, "napad bez czarnego auta");
        Vehicle car = vehicle(h, Kind.CAR, new BlockPos(12, 2, 4), 0);
        car.setColor(Robbery.BLACK);
        HoldUp.start(h.getLevel(), h.absolutePos(shop), p);
        HoldUp.start(h.getLevel(), h.absolutePos(press), p);
        h.succeedWhen(() -> h.assertTrue(Money.count(p.getInventory()) == 200 + 340 && car.loot == 540 && Targets.cash(h.getLevel(), h.absolutePos(shop)) == 0
                && Targets.cash(h.getLevel(), h.absolutePos(press)) == 0, "lup " + Money.count(p.getInventory()) + ", w aucie " + car.loot));
    }

    /** List ze znaczkiem i prezentem jedzie autem do mieszkanca, a odpowiedz wraca do gracza. */
    @GameTest(template = EMPTY, batch = "poczta", timeoutTicks = 5500)
    public static void listDochodziIWracaOdpowiedz(GameTestHelper h) {
        h.assertTrue(Letters.Mood.of("Zapraszam cię na imprezę") == Letters.Mood.INVITE && Letters.Mood.of("Jesteś głupi") == Letters.Mood.RUDE
                && Letters.Mood.of("DZIĘKUJĘ!") == Letters.Mood.THANKS && Letters.Mood.of("Co tam?") == Letters.Mood.QUESTION && Letters.Mood.of("abc") == Letters.Mood.OTHER, "zle rozumie listy");
        road(h);
        h.setBlock(new BlockPos(6, 2, 9), Drogi.POST.get());
        Vehicle van = vehicle(h, Kind.MAIL, new BlockPos(3, 2, 4), -90);
        var driver = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9));
        PoliceBadgeItem.hire(driver, Kind.MAIL);
        h.assertTrue(PoliceBadgeItem.board(driver, Kind.MAIL) == van && van.home != null, "listonosz nie wsiadl");
        var who = h.spawnWithNoFreeWill(EntityType.VILLAGER, new BlockPos(16, 2, 21));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Drogi.MONEY.get(2).get()));
        ItemStack letter = new ItemStack(Drogi.LETTER.get());
        LetterItem.introduce(who);
        LetterItem.address(letter, who.getUUID(), MailData.name(who), false);
        p.getInventory().selected = 5;
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, letter);
        p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.APPLE, 3));
        LetterItem.send(p, letter);
        h.assertTrue(!letter.isEmpty(), "wyslal pusty list");
        new LetterPayload(false, "Lubię Cię, jesteś super!", false).apply(p);
        LetterItem.send(p, letter);
        MailData data = MailData.get(h.getLevel());
        h.assertTrue(letter.isEmpty() && p.getOffhandItem().isEmpty() && Money.count(p.getInventory()) == 3 && data.moving.size() == 1, "list nie wyszedl, pieniedzy " + Money.count(p.getInventory()));
        boolean[] inVan = {false};
        h.succeedWhen(() -> {
            inVan[0] |= data.moving.stream().anyMatch(m -> m.stage == MailData.IN_VAN && !m.player);
            h.assertTrue(inVan[0] && who.getPersistentData().getInt("drogi_humor") == 2 && data.waiting(p.getUUID()) == 1, van.status() + ", humor " + who.getPersistentData().getInt("drogi_humor") + ", czeka " + data.waiting(p.getUUID()));
            h.assertTrue(data.collect(p) == 1, "brak listu");
            ItemStack back = p.getInventory().items.stream().filter(x -> x.getItem() instanceof LetterItem).findFirst().orElse(ItemStack.EMPTY);
            h.assertTrue(LetterItem.data(back).getString("tekst").contains(back.isEmpty() ? "?" : p.getName().getString()) && LetterItem.data(back).getString("od_kto").equals(MailData.name(who)), "zla odpowiedz " + LetterItem.data(back));
        });
    }

    @GameTest(template = EMPTY, batch = "autobus", timeoutTicks = 3000)
    public static void autobusWoziPasazerow(GameTestHelper h) {
        road(h);
        BlockPos a = new BlockPos(8, 2, 8), b = new BlockPos(16, 2, 21);
        h.setBlock(a, Drogi.BUS_STOP.get());
        h.setBlock(b, Drogi.BUS_STOP.get());
        Vehicle bus = vehicle(h, Kind.BUS, new BlockPos(3, 2, 4), -90);
        var driver = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9));
        PoliceBadgeItem.hire(driver, Kind.BUS);
        h.assertTrue(PoliceBadgeItem.board(driver, Kind.BUS) == bus, "kierowca nie wsiadl");
        var v = h.spawn(EntityType.VILLAGER, new BlockPos(9, 2, 9));
        ((BusStopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(a))).invite(v, h.absolutePos(b));
        boolean[] rode = {false}, sat = {false};
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        h.succeedWhen(() -> {
            rode[0] |= v.getVehicle() == bus;
            if (rode[0] && p.getVehicle() == null && !sat[0]) sat[0] = p.startRiding(bus, true);
            h.assertTrue(!sat[0] || bus.getControllingPassenger() == null && bus.mobDriver() == driver, "gracz zabral kierownice");
            h.assertTrue(sat[0] && rode[0] && v.getVehicle() == null && !v.isNoAi() && v.blockPosition().closerThan(h.absolutePos(b), 7) && Money.count(bus.trunk) == 2,
                    bus.status() + ", jechal " + rode[0] + ", bilety " + Money.count(bus.trunk) + ", jest w " + h.relativePos(v.blockPosition()));
        });
    }

    @GameTest(template = EMPTY, batch = "szkola", timeoutTicks = 1200)
    public static void dzieciChodzaDoSzkoly(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        BlockPos desk = new BlockPos(10, 2, 14);
        h.setBlock(desk, Drogi.SCHOOL.get());
        h.setBlock(new BlockPos(10, 2, 10), Blocks.OAK_STAIRS);
        h.setBlock(new BlockPos(8, 2, 10), Blocks.OAK_STAIRS);
        Staff teacher = Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(11, 2, 14)), h.absolutePos(desk));
        h.assertTrue(teacher.role() == Staff.Role.TEACHER, "nie jest nauczycielem");
        var kid = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 3));
        kid.setAge(-24000);
        kid.getPersistentData().putInt(SchoolBlockEntity.LESSONS, 2);
        var young = h.spawn(EntityType.VILLAGER, new BlockPos(5, 2, 3));
        young.setAge(-300);
        h.getLevel().setDayTime(2000);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        Quiz quiz = new Quiz((SchoolBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(desk)), p);
        for (int i = 0; i < 7; i++) quiz.answer(quiz.correct(), p);
        quiz.answer("nie wiem", p);
        h.assertTrue(Money.count(p.getInventory()) == Quiz.DAILY * Quiz.PRIZE, "nagrody " + Money.count(p.getInventory()));
        for (int i = 0; i < 300; i++) h.assertTrue(new java.util.HashSet<>(Quiz.ask(p.getRandom()).answers()).size() == 4, "powtorzona odpowiedz");
        h.runAfterDelay(700, () -> {
            h.assertTrue(kid.distanceToSqr(h.absolutePos(new BlockPos(9, 2, 10)).getCenter()) < 12, "dziecko nie siedzi w lawce, jest w " + h.relativePos(kid.blockPosition()));
            h.getLevel().setDayTime(7100);
        });
        h.runAfterDelay(760, () -> {
            h.assertTrue(kid.getPersistentData().getBoolean(SchoolBlockEntity.GRADUATE) && !kid.isBaby(), "nie skonczylo szkoly");
            h.assertTrue(young.isBaby() && young.getAge() < -20000 && young.getPersistentData().getInt(SchoolBlockEntity.LESSONS) == 1, "uczen doroslby przed druga lekcja, wiek " + young.getAge());
            Staff s = Staff.hire(kid, h.absolutePos(desk));
            s.wage = Wages.DAY + 50;
            h.assertTrue(!s.strike(), "absolwent strajkuje za wczesnie");
            s.wage = Wages.DAY * 2 + 50;
            h.assertTrue(s.strike(), "absolwent nigdy nie strajkuje");
            h.succeed();
        });
    }

    @GameTest(template = EMPTY, batch = "restauracja", timeoutTicks = 1500)
    public static void goscieJedzaIPlaca(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        BlockPos kitchen = new BlockPos(10, 2, 14);
        h.setBlock(kitchen, Drogi.RESTAURANT.get());
        h.setBlock(new BlockPos(6, 2, 10), Blocks.OAK_STAIRS);
        Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(11, 2, 14)), h.absolutePos(kitchen));
        var guest = h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 3));
        h.getLevel().setDayTime(2000);
        ShopBlockEntity shop = (ShopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(kitchen));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Drogi.MONEY.get(3).get()));
        shop.click(10, false, p);
        h.assertTrue(p.getInventory().countItem(Diners.dish(0)) == 1 && Money.count(p.getInventory()) == 2 && shop.till == ShopBlockEntity.START + 800, "zakup burgera");
        shop.npc();
        h.assertTrue(shop.diners.size() == 1, "nikt nie przyszedl");
        h.succeedWhen(() -> h.assertTrue(shop.till >= ShopBlockEntity.START + 1100 && shop.diners.size() == 0 && guest.getMainHandItem().isEmpty(), "kasa " + shop.till + ", gosc w " + h.relativePos(guest.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "jednokierunkowa")
    public static void jednokierunkowaDzialaWJednaStrone(GameTestHelper h) {
        road(h);
        BlockPos west = h.absolutePos(new BlockPos(3, 2, 4)), south = h.absolutePos(new BlockPos(20, 2, 20));
        h.setBlock(new BlockPos(12, 2, 7), west(Drogi.SIGN_ONE_WAY.get()));
        h.assertTrue(RoadPath.find(h.getLevel(), west, south) != null, "nie wjezdza zgodnie ze strzalka");
        h.assertTrue(RoadPath.find(h.getLevel(), south, west) == null, "jedzie pod prad");
        h.succeed();
    }

    /** Swiatla przy strazy: zielone, a przy wozie na sygnale czerwone i auto czeka. */
    @GameTest(template = EMPTY, batch = "wyjazd_strazy", timeoutTicks = 3000)
    public static void swiatlaPrzyStrazyZatrzymujaRuch(GameTestHelper h) {
        Vehicle v = shuttle(h);
        BlockPos at = new BlockPos(9, 2, 7);
        h.setBlock(at, west(Drogi.ALARM_LIGHT.get()));
        h.setBlock(new BlockPos(16, 2, 14), Blocks.STONE);
        Vehicle engine = vehicle(h, Kind.FIRETRUCK, new BlockPos(12, 2, 20), 0);
        engine.setSiren(true);
        double line = h.absolutePos(at).getX() + 0.5;
        int[] n = {0};
        h.onEachTick(() -> {
            if (n[0] < 100) {
                engine.setSiren(true);
                h.assertTrue(v.getX() < line, "wjechal przed straz");
                if (v.waiting() && v.speed < 0.01 && ++n[0] == 100) engine.discard();
            }
        });
        h.succeedWhen(() -> h.assertTrue(n[0] >= 100 && v.getX() > line + 3 && h.getBlockState(at).getValue(TrafficLightBlock.PHASE) == TrafficLightBlock.GREEN, v.status() + ", czekal " + n[0]));
    }

    @GameTest(template = EMPTY, batch = "protest", timeoutTicks = 2000)
    public static void wysokiPodatekTworzyProtest(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        BlockPos at = new BlockPos(12, 2, 20);
        h.setBlock(at, Drogi.TOWN_HALL.get());
        Staff.hire(h.spawn(EntityType.VILLAGER, new BlockPos(12, 2, 21)), h.absolutePos(at));
        TownHallBlockEntity hall = (TownHallBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        h.getLevel().setDayTime(2000);
        java.util.List<net.minecraft.world.entity.npc.Villager> all = new java.util.ArrayList<>();
        for (int i = 0; i < 4; i++) all.add(h.spawn(EntityType.VILLAGER, new BlockPos(3 + i * 5, 2, 4)));
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        hall.setMayor(p);
        hall.click(13, false, p);
        hall.collect();
        h.assertTrue(hall.tax == 3 && hall.budget == 15, "podatek " + hall.tax + ", budzet " + hall.budget);
        hall.click(20, false, p);
        h.assertTrue(p.getInventory().countItem(Drogi.ID_CARD.get()) == 0, "dowod za darmo");
        hall.click(16, false, p);
        hall.click(20, false, p);
        h.assertTrue(p.getInventory().countItem(Drogi.ID_CARD.get()) == 1 && Money.count(p.getInventory()) == 10 && hall.budget == 5, "pieniadze " + Money.count(p.getInventory()) + ", budzet " + hall.budget);
        hall.click(22, false, p);
        hall.click(22, false, p);
        h.assertTrue(Money.count(p.getInventory()) == 15 && hall.budget == 0, "zasilek dwa razy");
        h.assertTrue(hall.startProtest() && hall.protest.demand == Protest.Demand.TAX, "nie ma protestu");
        BlockPos square = Protest.square(h.getLevel(), hall);
        boolean[] stood = {false};
        h.succeedWhen(() -> {
            if (!stood[0]) {
                h.assertTrue(all.stream().allMatch(v -> v.getMainHandItem().is(Drogi.BANNER.get()) && v.blockPosition().closerThan(square, 8)), "nie wszyscy pod urzedem");
                stood[0] = true;
                hall.collect();
                h.assertTrue(hall.budget == 0, "placa podatki w czasie protestu");
                hall.click(11, false, p);
            }
            h.assertTrue(hall.protest == null && all.stream().allMatch(v -> v.getMainHandItem().isEmpty()), "protest trwa mimo nizszych podatkow");
        });
    }

    @GameTest(template = EMPTY, batch = "wyscig", timeoutTicks = 2500)
    public static void wyscigMaZwyciezce(GameTestHelper h) {
        road(h);
        BlockPos from = h.absolutePos(new BlockPos(12, 2, 4)), to = h.absolutePos(new BlockPos(20, 1, 21));
        var track = RoadPath.find(h.getLevel(), from, to, 5, false);
        Race race = Race.begin(h.getLevel(), track, 1, 60);
        Vehicle npc = race.racers.getFirst().car, mine = vehicle(h, Kind.SPORT, new BlockPos(20, 2, 12), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.getInventory().add(new ItemStack(Drogi.MONEY.get(3).get()));
        h.assertTrue(p.startRiding(mine, true) && race.join(mine, p) && Money.count(p.getInventory()) == 0 && race.pot() == 20, "nie dolaczyl");
        h.runAfterDelay(50, () -> h.assertTrue(npc.speed == 0 && npc.racing(), "falstart"));
        h.runAfterDelay(62, () -> {
            h.assertTrue(mine.wanted > 0 && npc.wanted > 0, "policja nic nie wie");
            mine.moveTo(race.finish.getX() + 0.5, race.finish.getY(), race.finish.getZ() - 1.5);
        });
        h.succeedWhen(() -> h.assertTrue(Money.count(p.getInventory()) == 20 && npc.isRemoved() && mine.race == null && !mine.isRemoved(), "pieniadze " + Money.count(p.getInventory()) + ", " + npc.status()));
    }

    @GameTest(template = EMPTY, batch = "wyscig_npc", timeoutTicks = 2500)
    public static void rajdowiecDojezdzaDoMety(GameTestHelper h) {
        road(h);
        var track = RoadPath.find(h.getLevel(), h.absolutePos(new BlockPos(9, 2, 4)), h.absolutePos(new BlockPos(20, 1, 21)), 5, false);
        Race race = Race.begin(h.getLevel(), track, 1, 20);
        h.succeedWhen(() -> h.assertTrue(race.racers.getFirst().place == 1 && race.racers.getFirst().car.isRemoved(), race.racers.getFirst().car.status() + " " + h.relativePos(race.racers.getFirst().car.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "wyscig_policja", timeoutTicks = 2500)
    public static void policjaLapieRajdowca(GameTestHelper h) {
        road(h);
        h.setBlock(new BlockPos(3, 2, 14), Drogi.STATION.get());
        var track = RoadPath.find(h.getLevel(), h.absolutePos(new BlockPos(18, 2, 8)), h.absolutePos(new BlockPos(20, 1, 21)), 5, false);
        Race race = Race.begin(h.getLevel(), track, 1, 5000);
        Police.report(race.racers.getFirst().car, Race.CRIME);
        vehicle(h, Kind.POLICE, new BlockPos(3, 2, 4), -90).hire(h.spawn(EntityType.VILLAGER, new BlockPos(3, 2, 9)));
        h.succeedWhen(() -> {
            h.assertTrue(jailed(h) == 1 && race.racers.getFirst().car.isRemoved(), "w celi " + jailed(h));
            race.countdown = 1;
        });
    }

    @GameTest(template = EMPTY, batch = "rozdzka_drog")
    public static void rozdzkaKladzieDrogeIJaCofa(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.GRASS_BLOCK);
        for (int z = 0; z < 14; z++) for (int y = 2; y < 5; y++) h.setBlock(new BlockPos(12, y, z), Blocks.OAK_PLANKS); // dom na drodze
        Player p = h.makeMockPlayer(GameType.CREATIVE);
        BlockPos a = h.absolutePos(new BlockPos(4, 1, 4)), b = h.absolutePos(new BlockPos(19, 1, 4));
        int n = RoadBuilder.between(h.getLevel(), a, b, p);
        h.assertTrue(n > 60, "polozono " + n);
        h.assertTrue(RoadPath.find(h.getLevel(), a.above(), b.above()) != null, "nie da sie przejechac");
        for (int z = 0; z < 14; z++) h.assertTrue(h.getBlockState(new BlockPos(12, 2, z)).is(Blocks.OAK_PLANKS), "zniszczony dom");
        h.assertTrue(RoadBuilder.undo(p) && !RoadBuilder.undo(p), "cofanie");
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.assertTrue(h.getBlockState(new BlockPos(x, 1, z)).is(Blocks.GRASS_BLOCK), "trawa nie wrocila " + x + " " + z);
        h.succeed();
    }

    @GameTest(template = EMPTY, batch = "droga_do_domu")
    public static void budynekLaczySieZDroga(GameTestHelper h) {
        road(h);
        for (int x = 0; x < 14; x++) h.setBlock(new BlockPos(x, 1, 12), Blocks.OAK_PLANKS);
        for (int i = 0; i < 24; i++) for (int[] c : new int[][] {{0, i}, {i, 23}, {23, i}}) h.setBlock(new BlockPos(c[0], 1, c[1]), Blocks.OAK_PLANKS); // zeby nie poszla poza pole testu
        BlockPos from = h.absolutePos(new BlockPos(6, 1, 18));
        h.assertTrue(RoadPath.find(h.getLevel(), from.above(), h.absolutePos(new BlockPos(3, 2, 4))) == null, "droga juz byla");
        int n = RoadBuilder.connect(h.getLevel(), from, java.util.Set.of(from.below(3)), null);
        h.assertTrue(n > 20 && RoadPath.find(h.getLevel(), from.above(), h.absolutePos(new BlockPos(3, 2, 4))) != null, "nie polaczylo, polozono " + n);
        h.assertTrue(RoadBuilder.connect(h.getLevel(), h.absolutePos(new BlockPos(6, 9, 18)).above(4), java.util.Set.of(), null) >= -1, "blad");
        h.succeed();
    }

    /** Taksowka przyjezdza, zabiera gracza i dowozi go na miejsce. */
    @GameTest(template = EMPTY, batch = "taksowka", timeoutTicks = 3000)
    public static void taksowkaDowoziGracza(GameTestHelper h) {
        road(h);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(h.absolutePos(new BlockPos(3, 2, 8)).getBottomCenter());
        h.getLevel().addFreshEntity(p);
        BlockPos dest = h.absolutePos(new BlockPos(16, 2, 21));
        h.assertTrue(Taxi.order(h.getLevel(), p, dest, "test") == null, "kurs za darmo");
        p.getInventory().add(new ItemStack(Drogi.MONEY.get(3).get()));
        Vehicle taxi = Taxi.order(h.getLevel(), p, dest, "test");
        h.assertTrue(taxi != null && Money.count(p.getInventory()) == 2, "nie zamowil");
        boolean[] rode = {false};
        h.succeedWhen(() -> {
            if (taxi.taxi.state == Taxi.WAITING && !rode[0]) rode[0] = p.startRiding(taxi, true);
            h.assertTrue(rode[0] && taxi.taxi.state == Taxi.DONE && p.getVehicle() == null && taxi.distanceToSqr(dest.getCenter()) < 200, taxi.status() + " " + h.relativePos(taxi.blockPosition()));
            p.discard();
        });
    }

    @GameTest(template = EMPTY, batch = "gazeta")
    public static void gazetaTelefonIWyplataWszystkiego(GameTestHelper h) {
        var level = h.getLevel();
        Robbery.alarm(level, h.absolutePos(BlockPos.ZERO), "§cNapad na test!");
        ItemStack g = new ItemStack(Drogi.GAZETTE.get());
        GazetteItem.print(level, h.absolutePos(BlockPos.ZERO), g);
        var t = LetterItem.data(g);
        h.assertTrue(t.getList("wiesci", 8).getString(0).equals("Napad na test!") && t.getList("wiesci", 8).size() >= 3 && !t.getString("zart").isEmpty(), "pusta gazeta " + t);
        Player a = h.makeMockPlayer(GameType.SURVIVAL), b = h.makeMockPlayer(GameType.SURVIVAL);
        a.setUUID(new java.util.UUID(1, 2));
        b.setUUID(new java.util.UUID(3, 4));
        BankData bank = BankData.get(level);
        bank.change(a.getUUID(), 130 - bank.balance(a.getUUID()));
        bank.change(b.getUUID(), -bank.balance(b.getUUID()));
        h.assertTrue(Phone.transfer(level, a, b, 100) && !Phone.transfer(level, a, b, 100) && bank.balance(a.getUUID()) == 30 && bank.balance(b.getUUID()) == 100, "przelew");
        BlockPos at = new BlockPos(5, 2, 5);
        h.setBlock(at, Drogi.VAULT.get());
        VaultBlockEntity v = (VaultBlockEntity) level.getBlockEntity(h.absolutePos(at));
        v.cash = 70;
        Bank.withdrawAll(b, v);
        h.assertTrue(Money.count(b.getInventory()) == 70 && bank.balance(b.getUUID()) == 30 && v.cash == 0, "wyplata wszystkiego");
        h.succeed();
    }

    private static Vehicle flying(GameTestHelper h, Kind k, BlockPos at) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        Vehicle v = vehicle(h, k, at, 0);
        var pilot = h.spawn(EntityType.VILLAGER, at.offset(3, 0, 0));
        PoliceBadgeItem.hire(pilot, Kind.FIRE_HELI);
        h.assertTrue(PoliceBadgeItem.board(pilot, Kind.FIRE_HELI) == v && v.home != null, "pilot nie wsiadl");
        return v;
    }

    @GameTest(template = EMPTY, batch = "helikopter_gasniczy", timeoutTicks = 3000)
    public static void helikopterGasiPozar(GameTestHelper h) {
        Vehicle v = flying(h, Kind.FIRE_HELI, new BlockPos(5, 2, 5));
        h.assertTrue(Incidents.startFire(h.getLevel(), h.absolutePos(new BlockPos(17, 2, 17)), 6) > 3, "nie ma pozaru");
        double[] high = {0};
        h.onEachTick(() -> high[0] = Math.max(high[0], v.getY() - h.absolutePos(new BlockPos(0, 2, 0)).getY()));
        h.succeedWhen(() -> h.assertTrue(Incidents.nearestFire(h.getLevel(), h.absolutePos(new BlockPos(12, 2, 12)), 20) == null && high[0] > 4 && v.onGround() && !v.siren() && v.blockPosition().closerThan(v.home, 3),
                v.pilotStatus() + ", wysokosc " + high[0] + ", jest w " + h.relativePos(v.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "helikopter_ratunkowy", timeoutTicks = 4000)
    public static void helikopterWozidoSzpitala(GameTestHelper h) {
        Vehicle v = flying(h, Kind.MED_HELI, new BlockPos(5, 2, 5));
        h.setBlock(new BlockPos(20, 2, 4), Drogi.HOSPITAL.get());
        h.setBlock(new BlockPos(14, 1, 5), Drogi.HELIPAD.get());
        Staff who = Incidents.casualty(h.getLevel(), h.absolutePos(new BlockPos(12, 2, 18)), null);
        boolean[] rode = {false};
        h.succeedWhen(() -> {
            rode[0] |= who.getVehicle() == v;
            h.assertTrue(rode[0] && (who.isRemoved() || who.role() == Staff.Role.PATIENT) && v.mobDriver() != null && v.onGround() && v.blockPosition().closerThan(v.home, 3), v.pilotStatus() + ", lecial " + rode[0] + ", jest w " + h.relativePos(v.blockPosition()));
        });
    }

    @GameTest(template = EMPTY, batch = "sterowanie")
    public static void samolotMusiSieRozpedzic(GameTestHelper h) {
        Vehicle p = vehicle(h, Kind.PLANE, new BlockPos(6, 2, 6), 0), c = vehicle(h, Kind.HELI, new BlockPos(16, 2, 6), 0);
        for (int i = 0; i < 20; i++) p.fly(1, 0, 1);
        h.assertTrue(p.lift <= 0.05 && p.speed > 0.2, "wzbil sie bez rozpedu " + p.lift);
        for (int i = 0; i < 80; i++) p.fly(1, 0, 1);
        h.assertTrue(p.lift > 0.3 && p.speed > 1.2, "nie wznosi sie " + p.lift + " " + p.speed);
        for (int i = 0; i < 30; i++) c.fly(0, 0, 1);
        h.assertTrue(c.lift > 0.3 && Math.abs(c.speed) < 0.01, "helikopter " + c.lift);
        for (int i = 0; i < 30; i++) c.fly(0, 0, 0);
        h.assertTrue(Math.abs(c.lift) < 0.01, "nie wisi w miejscu " + c.lift);
        h.assertTrue(p.isNoGravity() && c.isNoGravity(), "serwer wyrzuci za latanie");
        h.succeed();
    }

    /** Ciezarowka jedzie przystankami przez rampe na wyzszy poziom. */
    @GameTest(template = EMPTY, batch = "rampa", timeoutTicks = 2500)
    public static void autoWjezdzaPoRampie(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), z >= 2 && z <= 6 && x <= 22 ? Drogi.ASPHALT.get() : Blocks.GRASS_BLOCK);
        BlockPos from = h.absolutePos(new BlockPos(9, 1, 4)), next = h.absolutePos(new BlockPos(10, 1, 4));
        Direction up = Direction.fromDelta(next.getX() - from.getX(), 0, next.getZ() - from.getZ());
        RampItem.plan(h.getLevel(), from, up).forEach((p, s) -> h.getLevel().setBlock(p, s, 3));
        for (int x = 13; x <= 22; x++) for (int z = 2; z <= 6; z++) h.setBlock(new BlockPos(x, 2, z), Drogi.ASPHALT.get());
        BlockPos a = h.absolutePos(new BlockPos(3, 2, 4)), b = h.absolutePos(new BlockPos(20, 3, 4));
        h.assertTrue(RoadPath.find(h.getLevel(), a, b) != null, "nie ma trasy przez rampe");
        BlockPos stop = new BlockPos(20, 3, 7);
        h.setBlock(new BlockPos(20, 2, 7), Blocks.STONE);
        h.setBlock(stop, Drogi.STOP.get());
        Vehicle v = vehicle(h, Kind.CAR, new BlockPos(3, 2, 4), up.toYRot());
        v.setYRot(up.toYRot());
        v.route.add(h.absolutePos(stop));
        h.assertTrue(v.hire(h.spawn(EntityType.VILLAGER, new BlockPos(4, 2, 9))), "kierowca");
        double[] jump = {0, v.getY()};
        h.onEachTick(() -> {
            jump[0] = Math.max(jump[0], v.getY() - jump[1]);
            jump[1] = v.getY();
        });
        h.succeedWhen(() -> h.assertTrue(v.blockPosition().closerThan(b, 4) && v.getY() >= b.getY() - 0.1 && jump[0] < 0.4, v.status() + " " + h.relativePos(v.blockPosition()) + ", skok " + jump[0]));
    }

    @GameTest(template = EMPTY, batch = "helikopter_transport", timeoutTicks = 4000)
    public static void pilotPrzewoziTowar(GameTestHelper h) {
        Vehicle v = flying(h, Kind.HELI, new BlockPos(5, 2, 5));
        BlockPos a = new BlockPos(5, 2, 18), b = new BlockPos(18, 2, 6), pay = new BlockPos(20, 2, 8);
        h.setBlock(a, Drogi.STOP.get());
        h.setBlock(a.west(), Blocks.CHEST);
        h.setBlock(b, Drogi.STOP.get().defaultBlockState().setValue(StopBlock.UNLOAD, true));
        h.setBlock(b.east(), Blocks.CHEST);
        h.setBlock(pay, Blocks.CHEST);
        ((StopBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(b))).pay = h.absolutePos(pay);
        Container from = (Container) h.getLevel().getBlockEntity(h.absolutePos(a.west())), to = (Container) h.getLevel().getBlockEntity(h.absolutePos(b.east())), wallet = (Container) h.getLevel().getBlockEntity(h.absolutePos(pay));
        for (int i = 0; i < 27; i++) from.setItem(i, new ItemStack(Items.IRON_INGOT, 64));
        wallet.setItem(0, new ItemStack(Drogi.MONEY.get(3).get()));
        v.route.add(h.absolutePos(a));
        v.route.add(h.absolutePos(b));
        h.succeedWhen(() -> h.assertTrue(to.countItem(Items.IRON_INGOT) == 27 * 64 && from.isEmpty() && Money.count(wallet) == 10 - Payroll.SALARY && v.stop == 0,
                v.pilotStatus() + ", dowiezione " + to.countItem(Items.IRON_INGOT) + ", portfel " + Money.count(wallet) + ", jest w " + h.relativePos(v.blockPosition())));
    }

    @GameTest(template = EMPTY, batch = "gotowe_sklepy")
    public static void planyMajaWszystkoCoTrzeba(GameTestHelper h) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var plan = Building.TRANSFER.plan(BlockPos.ZERO, d);
            h.assertTrue(plan.values().stream().filter(s -> s.is(Drogi.TRANSFER.get())).count() == 1 && plan.values().stream().filter(s -> s.is(Drogi.HELIPAD.get())).count() == 1 && !plan.containsKey(Building.TRANSFER.exit(BlockPos.ZERO, d)), "zly plan przeladunku");
            var court = Building.COURT.plan(BlockPos.ZERO, d);
            h.assertTrue(court.values().stream().filter(s -> s.is(Drogi.COURT.get())).count() == 1 && !court.containsKey(Building.COURT.exit(BlockPos.ZERO, d)), "zly plan sadu");
        }
        for (Building b : new Building[] {Building.FUEL, Building.SHOP}) for (Direction d : Direction.Plane.HORIZONTAL) {
            var plan = b.plan(BlockPos.ZERO, d);
            long pumps = plan.values().stream().filter(s -> s.is(Drogi.FUEL.get())).count(), counters = plan.values().stream().filter(s -> s.is(Drogi.SHOP.get())).count(), boards = plan.values().stream().filter(s -> s.is(Drogi.BOARD.get())).count();
            h.assertTrue(counters == 1 && boards == 1 && pumps == (b == Building.FUEL ? 4 : 0), b + ": lady " + counters + ", szyldy " + boards + ", dystrybutory " + pumps);
            BlockPos lada = plan.entrySet().stream().filter(e -> e.getValue().is(Drogi.SHOP.get())).findFirst().orElseThrow().getKey();
            h.assertTrue(plan.entrySet().stream().anyMatch(e -> e.getValue().is(Blocks.BARREL) && e.getKey().closerThan(lada, 7)), "nie ma beczki na wyplate");
            h.assertTrue(!plan.containsKey(b.exit(BlockPos.ZERO, d)), "droga zaczyna sie w budynku");
        }
        h.succeed();
    }

    private static Vehicle bankHeli(GameTestHelper h, BlockPos at) {
        Vehicle v = vehicle(h, Kind.BANK_HELI, at, 0);
        var pilot = h.spawn(EntityType.VILLAGER, at.offset(2, 0, 0));
        PoliceBadgeItem.hire(pilot, Kind.FIRE_HELI);
        h.assertTrue(PoliceBadgeItem.board(pilot, Kind.FIRE_HELI) == v, "pilot nie wsiadl");
        return v;
    }

    /** Fabryka z dala od drogi: helikopter zabiera pieniadze do punktu, a furgonetka wiezie je do banku. */
    @GameTest(template = EMPTY, batch = "bank_z_nieba", timeoutTicks = 5000)
    public static void pieniadzeZHelikopteraDoAuta(GameTestHelper h) {
        road(h);
        BlockPos press = new BlockPos(3, 2, 21), point = new BlockPos(15, 2, 10), vault = new BlockPos(3, 2, 8);
        h.setBlock(press, Drogi.PRESS.get());
        h.setBlock(point, Drogi.TRANSFER.get());
        h.setBlock(vault, Drogi.VAULT.get());
        ((PressBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(press))).printed = 300;
        VaultBlockEntity bank = (VaultBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(vault));
        int had = bank.cash;
        Vehicle heli = bankHeli(h, new BlockPos(9, 2, 19));
        Vehicle van = vehicle(h, Kind.VAN, new BlockPos(6, 2, 4), -90);
        van.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 9)));
        h.succeedWhen(() -> {
            h.assertTrue(bank.cash == had + 300 - Wages.COURIER && heli.cash == 0 && van.cash == 0, "w banku " + (bank.cash - had) + ", helikopter: " + heli.pilotStatus() + ", auto: " + van.status());
            h.setBlock(point, Blocks.AIR); // nie przeszkadza kolejnym testom
            h.setBlock(vault, Blocks.AIR);
            h.setBlock(press, Blocks.AIR);
        });
    }

    /** W druga strone: furgonetka przywozi do punktu, a helikopter leci do banku bez drogi. */
    @GameTest(template = EMPTY, batch = "bank_z_ziemi", timeoutTicks = 5000)
    public static void pieniadzeZAutaDoHelikoptera(GameTestHelper h) {
        road(h);
        BlockPos press = new BlockPos(3, 2, 8), point = new BlockPos(15, 2, 10), vault = new BlockPos(3, 2, 21);
        h.setBlock(press, Drogi.PRESS.get());
        h.setBlock(point, Drogi.TRANSFER.get().defaultBlockState().setValue(TransferBlock.TO_AIR, true));
        h.setBlock(vault, Drogi.VAULT.get());
        ((PressBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(press))).printed = 300;
        VaultBlockEntity bank = (VaultBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(vault));
        int had = bank.cash;
        Vehicle heli = bankHeli(h, new BlockPos(9, 2, 19));
        Vehicle van = vehicle(h, Kind.VAN, new BlockPos(6, 2, 4), -90);
        van.hire(h.spawn(EntityType.VILLAGER, new BlockPos(8, 2, 9)));
        h.succeedWhen(() -> {
            h.assertTrue(bank.cash == had + 300 - Wages.COURIER && heli.cash == 0 && van.cash == 0, "w banku " + (bank.cash - had) + ", helikopter: " + heli.pilotStatus() + ", auto: " + van.status());
            h.setBlock(point, Blocks.AIR); // nie przeszkadza kolejnym testom
            h.setBlock(vault, Blocks.AIR);
            h.setBlock(press, Blocks.AIR);
        });
    }

    @GameTest(template = EMPTY, batch = "przeladunek_towaru")
    public static void towarPrzechodziWObieStrony(GameTestHelper h) {
        BlockPos at = new BlockPos(12, 2, 12);
        h.setBlock(at, Drogi.TRANSFER.get());
        TransferBlockEntity t = (TransferBlockEntity) h.getLevel().getBlockEntity(h.absolutePos(at));
        Vehicle truck = vehicle(h, Kind.TRUCK, new BlockPos(5, 2, 5), 0), heli = vehicle(h, Kind.CARGO_HELI, new BlockPos(18, 2, 5), 0);
        heli.trunk.setItem(3, new ItemStack(Items.DIAMOND, 40));
        t.exchange(truck);
        t.exchange(heli);
        h.assertTrue(heli.trunk.isEmpty() && t.goods.countItem(Items.DIAMOND) == 40, "helikopter nie oddal");
        t.exchange(truck);
        h.assertTrue(truck.trunk.countItem(Items.DIAMOND) == 40 && t.goods.isEmpty(), "ciezarowka nie zabrala");
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        h.useBlock(at, p);
        h.assertTrue(h.getBlockState(at).getValue(TransferBlock.TO_AIR), "klik nie zmienia kierunku");
        t.exchange(heli);
        t.exchange(truck);
        t.exchange(heli);
        h.assertTrue(heli.trunk.countItem(Items.DIAMOND) == 40 && truck.trunk.isEmpty() && t.goods.isEmpty(), "w druga strone");
        var tag = t.saveWithoutMetadata(h.getLevel().registryAccess());
        h.assertTrue(tag.contains("gotowka"), "nie zapisuje");
        h.setBlock(at, Blocks.AIR);
        h.succeed();
    }

    /** Odmowa mandatu, klotnia, wezwanie po ucieczce i termin. */
    @GameTest(template = EMPTY, batch = "sad", timeoutTicks = 200)
    public static void sadRozstrzygaMandaty(GameTestHelper h) {
        for (int x = 0; x < 24; x++) for (int z = 0; z < 24; z++) h.setBlock(new BlockPos(x, 1, z), Blocks.STONE);
        ServerLevel level = h.getLevel();
        BlockPos ground = h.absolutePos(new BlockPos(12, 1, 6));
        Direction dir = h.getTestRotation().rotate(Direction.SOUTH);
        Building.COURT.build(level, ground, dir);
        BlockPos at = Building.local(ground, dir, 0, 2, 12);
        CourtBlockEntity court = (CourtBlockEntity) level.getBlockEntity(at);
        h.assertTrue(court != null, "nie ma stolu sedziego");
        h.assertTrue(Building.local(ground, dir, 0, 1, 9).equals(court.stand()) && Building.local(ground, dir, 0, 2, 13).equals(CourtBlockEntity.chair(level, at)), "zle miejsca: " + court.stand() + ", sedzia " + CourtBlockEntity.chair(level, at));
        var v = EntityType.VILLAGER.create(level);
        v.moveTo(Building.local(ground, dir, 2, 1, 9).getCenter());
        level.addFreshEntity(v);
        Staff judge = Staff.hire(v, at);
        Court d = Court.get(level);
        Vehicle car = vehicle(h, Kind.CAR, new BlockPos(1, 2, 1), 0);
        Player p = h.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(car.position());
        p.getInventory().add(zl(4, 1));
        h.runAfterDelay(5, () -> {
            h.assertTrue(judge.role() == Staff.Role.JUDGE && Staff.works(level, at) && court.sits(p), "sedzia nie pracuje");
            // odmowa i uniewinnienie
            h.assertTrue(p.startRiding(car, true), "nie wsiadl");
            Police.report(car, "test");
            Police.fine(car);
            h.assertTrue(d.offered(p) != null && Money.count(p.getInventory()) == 20, "mandat pobrany bez pytania");
            h.assertTrue(d.refuse(p) && !p.isPassenger() && p.blockPosition().equals(court.stand()), "nie trafil do sadu: " + p.blockPosition());
            argue(h, court, d, p, true);
            h.assertTrue(d.of(p.getUUID()).isEmpty() && Money.count(p.getInventory()) == 20, "uniewinniony placi");
            // najgorsza klotnia: 5 x 2 + 5
            Court.offer(p, "test", 5);
            d.refuse(p);
            argue(h, court, d, p, false);
            h.assertTrue(Money.count(p.getInventory()) == 5, "po przegranej ma " + Money.count(p.getInventory()));
            // brak odpowiedzi oznacza zgode
            Court.offer(p, "test", 5);
            d.expire(d.offered(p), p);
            h.assertTrue(Money.count(p.getInventory()) == 0 && d.of(p.getUUID()).isEmpty(), "przyjety mandat");
            // ucieczka: wezwanie w skrzynce
            MailData mail = MailData.get(level);
            mail.boxes.put(p.getUUID(), at);
            p.startRiding(car, true);
            Police.report(car, "test");
            Police.escaped(car);
            var c = d.of(p.getUUID()).getFirst();
            var letter = mail.moving.stream().filter(m -> m.to.equals(p.getUUID())).findFirst().orElse(null);
            h.assertTrue(c.sum == 10 && letter != null && letter.fromName.equals(Court.NAME) && letter.text.contains("10 zł") && letter.text.length() <= LetterItem.MAX, "nie ma wezwania");
            court.click(10, false, p);
            h.assertTrue(d.has(c), "zaplacil bez pieniedzy");
            p.getInventory().add(zl(3, 1));
            court.click(10, false, p);
            h.assertTrue(!d.has(c) && Money.count(p.getInventory()) == 0 && Police.debt(p) == 0, "zaplata w sadzie");
            // przegapiony termin i zapis
            mail.boxes.remove(p.getUUID());
            Court.summon(p, "test", 10);
            h.assertTrue(p.getInventory().countItem(Drogi.LETTER.get()) == 1 || mail.moving.stream().filter(m -> m.to.equals(p.getUUID())).count() == 2, "nie ma drugiego wezwania");
            var saved = Court.load(d.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
            h.assertTrue(saved.of(p.getUUID()).size() == 1 && saved.nearest(at).equals(at), "nie zapisuje spraw");
            d.expire(d.of(p.getUUID()).getFirst(), p);
            h.assertTrue(Police.debt(p) == 20 && d.of(p.getUUID()).isEmpty(), "dlug " + Police.debt(p));
            mail.moving.removeIf(m -> m.to.equals(p.getUUID()));
            level.setBlock(at, Blocks.AIR.defaultBlockState(), 3);
            h.assertTrue(d.nearest(at) == null || !d.nearest(at).equals(at), "zburzony sad dalej dziala");
            h.succeed();
        });
    }

    private static void argue(GameTestHelper h, CourtBlockEntity court, Court d, Player p, boolean well) {
        Hearing x = new Hearing(court, d.of(p.getUUID()).getFirst(), p);
        for (int i = 0; i < Hearing.ROUNDS; i++) x.answer(well ? x.c.mood : new int[] {3, 2, 3, 1}[x.c.mood], p);
    }
}
