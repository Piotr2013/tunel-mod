package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Pomoc dla Fotki. Nie trafia do gotowego .jar. */
public final class LicenseHelp {
    public static void drive(ServerLevel l, Vehicle v) {
        var m = EntityType.VILLAGER.create(l);
        m.moveTo(v.getX(), v.getY(), v.getZ(), 0, 0);
        l.addFreshEntity(m);
        if (v.kind == Kind.POLICE) PoliceBadgeItem.hire(m);
        v.hire(m);
    }

    public static void arm(ServerLevel l, BlockPos p, BlockState s) {
        GatePostBlock.growArm(l, p, s);
    }

    public static void staff(ServerLevel l, BlockPos post, BlockPos at) {
        var m = EntityType.VILLAGER.create(l);
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        l.addFreshEntity(m);
        Staff.hire(m, post);
    }

    public static int money(net.minecraft.world.entity.player.Player p) {
        return Money.count(p.getInventory());
    }

    public static void jailed(ServerLevel l, BlockPos post, BlockPos at) {
        Staff s = Drogi.STAFF.get().create(l);
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        s.become(Staff.Role.JAILED, post);
        l.addFreshEntity(s);
    }

    public static void open(ServerLevel l, BlockPos at, net.minecraft.world.entity.player.Player p) {
        ((ShopBlockEntity) l.getBlockEntity(at)).open(p);
    }

    /** Po jednym pracowniku z kazdego zawodu, bez ruchu. */
    public static void parade(ServerLevel l, BlockPos at) {
        int i = 0;
        for (Staff.Role r : Staff.Role.values()) for (int back = 0; back < 2; back++) {
            Staff s = Drogi.STAFF.get().create(l);
            float yaw = back == 0 ? 180 : 0;
            s.moveTo(at.getX() + 0.5 + i * 1.3, at.getY() + back * 2.6, at.getZ() + 0.5 + back * 2, yaw, 0);
            s.setYBodyRot(yaw);
            s.setYHeadRot(yaw);
            s.become(r, at);
            s.setCustomName(null);
            s.setNoAi(true);
            s.setNoGravity(true);
            l.addFreshEntity(s);
            if (back == 1) i++;
        }
    }

    /** Sciana ze wszystkimi stylami szyldow i dwie tablice miasta. */
    public static void boards(ServerLevel l, BlockPos o) {
        for (int x = 0; x < 22; x++) for (int y = 0; y < 7; y++) l.setBlock(o.offset(x, y, 0), net.minecraft.world.level.block.Blocks.WHITE_CONCRETE.defaultBlockState(), 3);
        int i = 0;
        for (BoardStyle s : BoardStyle.values()) {
            BlockPos at = o.offset(i % 2 == 0 ? 5 : 14, 1 + i / 2, -1);
            l.setBlock(at, Drogi.BOARD.get().defaultBlockState(), 3);
            ((BoardBlockEntity) l.getBlockEntity(at)).set(s.name.isEmpty() ? "Własna nazwa: Żabi Staw" : s.name, i, i != 9);
            i++;
        }
        for (int n = 0; n < 2; n++) {
            BlockPos at = o.offset(8 + n * 5, 0, -7);
            l.setBlock(at, Drogi.CITY_BOARD.get().defaultBlockState(), 3);
            BoardBlockEntity be = (BoardBlockEntity) l.getBlockEntity(at);
            be.end = n == 1;
            be.changed();
        }
    }

    public static void police(ServerLevel l, BlockPos g) {
        Building.POLICE.build(l, g, net.minecraft.core.Direction.SOUTH);
        for (int i = 0; i < 2; i++) {
            Staff s = Drogi.STAFF.get().create(l);
            s.moveTo(g.getX() + 8 + i, g.getY() + 1, g.getZ() - 4);
            s.become(Staff.Role.THIEF, g);
            l.addFreshEntity(s);
            Robbery.jail(s);
        }
    }

    public static void bank(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        Building.BANK.build(l, g, net.minecraft.core.Direction.SOUTH, p);
        DeviceBlockEntity d = (DeviceBlockEntity) l.getBlockEntity(g.offset(-4, 7, 15));
        d.action(p, PanelAction.Type.ARM);
        for (int x : new int[] {-5, -2, 1}) staff(l, g.offset(x, 1, 8), g.offset(x, 1, 9));
        staff(l, g.offset(0, 1, 15), g.offset(2, 1, 14));
    }

    public static void use(ServerLevel l, BlockPos at, net.minecraft.world.entity.player.Player p) {
        ((DeviceBlockEntity) l.getBlockEntity(at)).use(p);
    }

    /** Przod i tyl kazdego munduru, zlodziej, sprzedawca aut oraz kierowcy w autach. */
    public static void uniforms(ServerLevel l, BlockPos at) {
        String[] names = {"Policjant Test", "Kierowca Test"};
        int i = 0;
        for (String n : names) for (int back = 0; back < 2; back++) {
            var v = EntityType.VILLAGER.create(l);
            v.setVillagerData(v.getVillagerData().setProfession(net.minecraft.world.entity.npc.VillagerProfession.FARMER));
            stand(l, v, at, i++, back);
            v.setCustomName(net.minecraft.network.chat.Component.literal(n));
        }
        for (Staff.Role r : new Staff.Role[] {Staff.Role.THIEF, Staff.Role.DEALER}) for (int back = 0; back < 2; back++) {
            Staff s = Drogi.STAFF.get().create(l);
            stand(l, s, at, i++, back);
            s.become(r, at);
            s.setCustomName(null);
        }
        Kind[] cars = {Kind.POLICE, Kind.TRUCK, Kind.VAN};
        for (int n = 0; n < 3; n++) {
            Vehicle c = cars[n].type().create(l);
            c.moveTo(at.getX() + 10.5 + n * 3.6, at.getY(), at.getZ() + 0.5, 180, 0);
            if (cars[n] == Kind.VAN) c.setColor(0x2B3A4A);
            l.addFreshEntity(c);
            var v = EntityType.VILLAGER.create(l);
            v.moveTo(c.position());
            l.addFreshEntity(v);
            c.hire(v);
        }
    }

    private static void stand(ServerLevel l, net.minecraft.world.entity.Mob m, BlockPos at, int i, int back) {
        float yaw = back == 0 ? 180 : 0;
        m.moveTo(at.getX() + 0.5 + i * 1.15, at.getY(), at.getZ() + 0.5, yaw, 0);
        m.setYBodyRot(yaw);
        m.setYHeadRot(yaw);
        m.setNoAi(true);
        l.addFreshEntity(m);
    }

    public static void building(ServerLevel l, Building b, BlockPos g) {
        b.build(l, g, net.minecraft.core.Direction.SOUTH);
    }

    public static void ward(ServerLevel l, BlockPos g) {
        staff(l, g.offset(0, 1, 5), g.offset(0, 1, 6));
        for (int i = 0; i < 4; i++) Incidents.admit(Incidents.casualty(l, g.offset(0, 1, 2), null), g.offset(0, 1, 5));
    }

    /** Woz strazacki przy pozarze i karetka przy poszkodowanym na glownej drodze. */
    public static void action(ServerLevel l, int g) {
        for (int i = 0; i < 2; i++) {
            Vehicle c = (i == 0 ? Kind.FIRETRUCK : Kind.AMBULANCE).type().create(l);
            c.moveTo(1, g + 1, i == 0 ? -4 : -34, 0, 0);
            l.addFreshEntity(c);
            var m = EntityType.VILLAGER.create(l);
            m.moveTo(c.position());
            l.addFreshEntity(m);
            PoliceBadgeItem.hire(m, c.kind);
            c.hire(m);
        }
        Incidents.startFire(l, new BlockPos(6, g + 1, 4), 30);
        Incidents.casualty(l, new BlockPos(6, g + 1, -10), null);
    }

    public static void crew(ServerLevel l, BlockPos at) {
        int i = 0;
        for (Kind k : new Kind[] {Kind.FIRETRUCK, Kind.AMBULANCE}) for (int back = 0; back < 2; back++) {
            var v = EntityType.VILLAGER.create(l);
            stand(l, v, at, i++, back);
            PoliceBadgeItem.hire(v, k);
        }
        for (int back = 0; back < 2; back++) {
            Staff s = Drogi.STAFF.get().create(l);
            stand(l, s, at, i++, back);
            s.become(Staff.Role.DOCTOR, at);
        }
    }

    /** Skrzyzowanie ze swiatlami, pasami i autami oraz rzad znakow obok. */
    public static void crossroads(ServerLevel l, BlockPos c) {
        for (int a = -24; a <= 24; a++) for (int b = -3; b <= 3; b++) {
            boolean zebra = Math.abs(a) == 5 || Math.abs(a) == 6;
            boolean line = b == 0 && Math.abs(a) > 6;
            l.setBlock(c.offset(a, 0, b), zebra ? Drogi.ZEBRA.get().defaultBlockState().setValue(LineBlock.AXIS, net.minecraft.core.Direction.Axis.X)
                    : line ? Drogi.LINE.get().defaultBlockState().setValue(LineBlock.AXIS, net.minecraft.core.Direction.Axis.X) : Drogi.ASPHALT.get().defaultBlockState(), 2);
        }
        for (int a = -24; a <= 24; a++) for (int b = -3; b <= 3; b++) if (Math.abs(a) > 3) {
            boolean zebra = Math.abs(a) == 5 || Math.abs(a) == 6;
            l.setBlock(c.offset(b, 0, a), (zebra ? Drogi.ZEBRA.get() : b == 0 && Math.abs(a) > 6 ? Drogi.LINE.get() : Drogi.ASPHALT.get()).defaultBlockState(), 2);
        }
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) { // d = kierunek jazdy, slup po prawej przed pasami
            BlockPos p = c.above().relative(d, -7).relative(d.getClockWise(), 4);
            l.setBlock(p, Drogi.LIGHT.get().defaultBlockState().setValue(TrafficLightBlock.FACING, d.getOpposite()), 3);
            for (int i = 0; i < 2; i++) {
                Vehicle v = (i == 0 ? Kind.CAR : Kind.SUV).type().create(l);
                BlockPos at = c.above().relative(d, -12 - i * 6).relative(d.getClockWise(), 1);
                v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, d.toYRot(), 0);
                v.setColor(0x3060A0 + d.get2DDataValue() * 0x301020 + i * 0x402000);
                v.civil = true;
                l.addFreshEntity(v);
                var m = EntityType.VILLAGER.create(l);
                m.moveTo(v.position());
                l.addFreshEntity(m);
                v.hire(m);
            }
        }
        int i = 0;
        for (var b : java.util.List.of(Drogi.SIGN_STOP, Drogi.SIGN_YIELD, Drogi.SIGN_NO_ENTRY, Drogi.SIGN_CROSSING, Drogi.LIGHT)) l.setBlock(c.offset(39 + 2 * i++, 1, -2), b.get().defaultBlockState(), 3);
    }

    /** Kazdy pojazd osobno na placu, przodem na poludnie, z villagerem za kierownica. */
    public static void showroom(ServerLevel l, BlockPos o) {
        int i = 0;
        for (Kind k : Kind.values()) {
            BlockPos c = o.offset(30 * i++, 0, 0);
            l.getChunk(c);
            for (int x = -7; x <= 7; x++) for (int z = -7; z <= 7; z++) l.setBlock(c.offset(x, 0, z), net.minecraft.world.level.block.Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState(), 2);
            Vehicle v = k.type().create(l);
            v.moveTo(c.getX() + 0.5, c.getY() + 1, c.getZ() + 0.5, 0, 0);
            if (!k.ownColors()) v.setColor(switch (k) { case CAR -> 0xC83232; case SPORT -> 0xF2C230; case SUV -> 0x2F7D46; default -> 0x2F6FB5; });
            if (k == Kind.VAN) v.setColor(0x2B3A4A);
            v.civil = k == Kind.CAR || k == Kind.SPORT || k == Kind.SUV;
            l.addFreshEntity(v);
            var m = EntityType.VILLAGER.create(l);
            m.moveTo(v.position());
            l.addFreshEntity(m);
            if (k.service()) PoliceBadgeItem.hire(m, k);
            v.hire(m);
        }
    }

    public static void mail(ServerLevel l, BlockPos g) {
        staff(l, g.offset(0, 1, 4), g.offset(0, 1, 6));
        l.setBlock(g.offset(3, 1, -2), Drogi.MAILBOX.get().defaultBlockState().setValue(MailboxBlock.FULL, true), 2);
        BlockPos at = g.offset(-12, 1, -20);
        var v = EntityType.VILLAGER.create(l);
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        l.addFreshEntity(v);
        v.setNoAi(true);
        PoliceBadgeItem.hire(v, Kind.MAIL);
        Staff.Role[] roles = {Staff.Role.POSTAL, Staff.Role.THIEF, Staff.Role.JAILED};
        for (int i = 0; i < 3; i++) {
            Staff s = Drogi.STAFF.get().create(l);
            s.moveTo(at.getX() + 1.9 + i * 1.4, at.getY(), at.getZ() + 0.5, 180, 0);
            s.setYHeadRot(180);
            s.yBodyRot = 180;
            s.become(roles[i], at);
            s.setNoAi(true);
            l.addFreshEntity(s);
        }
    }

    public static void letter(net.minecraft.world.entity.player.Player p, boolean received) {
        ItemStack s = new ItemStack(Drogi.LETTER.get());
        var t = new net.minecraft.nbt.CompoundTag();
        t.putString("do_kto", "Zosia");
        t.putString("od_kto", "Zosia");
        t.putBoolean("odebrany", received);
        t.putString("tekst", received ? Letters.answer(Letters.Mood.LOVE, 0, "Piotr", "Jabłko x3", p.getRandom()) : "Cześć Zosiu! Zapraszam Cię jutro na otwarcie nowej poczty w Kablowie.");
        LetterItem.set(s, t);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
    }

    public static void fresh(ServerLevel l, BlockPos school, BlockPos food) {
        staff(l, school.offset(-1, 1, 12), school.offset(0, 1, 12));
        staff(l, food.offset(0, 1, 8), food.offset(0, 1, 9));
        for (int i = 0; i < 9; i++) {
            var v = EntityType.VILLAGER.create(l);
            v.setAge(-24000);
            v.moveTo(school.getX() - 4 + i, school.getY() + 1, school.getZ() + 8.5, 0, 0);
            l.addFreshEntity(v);
        }
        for (int i = 0; i < 6; i++) {
            var v = EntityType.VILLAGER.create(l);
            v.moveTo(food.getX() - 2 + i % 3, food.getY() + 1, food.getZ() + 4 + i / 3, 0, 0);
            l.addFreshEntity(v);
        }
        if (l.getBlockEntity(food.offset(0, 1, 8)) instanceof ShopBlockEntity s) l.getServer().tell(new net.minecraft.server.TickTask(l.getServer().getTickCount() + 380, () -> { for (int i = 0; i < 5; i++) s.npc(); }));
        Vehicle bus = Kind.BUS.type().create(l);
        bus.moveTo(food.getX() + 15.5, food.getY() + 1, food.getZ() - 20.5, 0, 0);
        l.addFreshEntity(bus);
        for (int i = 0; i < 7; i++) {
            var v = EntityType.VILLAGER.create(l);
            v.moveTo(bus.position());
            l.addFreshEntity(v);
            if (i == 0) {
                PoliceBadgeItem.hire(v, Kind.BUS);
                bus.hire(v);
            } else {
                v.startRiding(bus, true);
                v.setNoAi(true);
            }
        }
    }

    public static void quiz(ServerLevel l, BlockPos school, net.minecraft.world.entity.player.Player p) {
        if (l.getBlockEntity(school.offset(-1, 1, 12)) instanceof SchoolBlockEntity s) s.open(p);
    }

    public static void signs(ServerLevel l, BlockPos at) {
        int i = 0;
        for (var b : java.util.List.of(Drogi.SIGN_ONE_WAY, Drogi.SIGN_FIRE, Drogi.SIGN_CHILDREN, Drogi.SIGN_ROUNDABOUT, Drogi.SIGN_WORKS, Drogi.SIGN_DEAD_END, Drogi.SIGN_PARKING, Drogi.ALARM_LIGHT)) {
            l.setBlock(at.offset(i * 3 / 2, 0, 0), b.get().defaultBlockState(), 3);
            i++;
        }
        l.setBlock(at.offset(12, 0, 0), Drogi.ALARM_LIGHT.get().defaultBlockState(), 3);
        l.setBlock(at.offset(12, -1, 0), net.minecraft.world.level.block.Blocks.REDSTONE_BLOCK.defaultBlockState(), 3);
    }

    public static void hall(ServerLevel l, BlockPos g) {
        staff(l, g.offset(0, 1, 8), g.offset(0, 1, 9));
        for (int i = 0; i < 8; i++) {
            var v = EntityType.VILLAGER.create(l);
            v.moveTo(g.getX() - 8 + i * 2, g.getY() + 1, g.getZ() - 8.5, 0, 0);
            l.addFreshEntity(v);
        }
    }

    private static TownHallBlockEntity office(ServerLevel l, BlockPos g) {
        return (TownHallBlockEntity) l.getBlockEntity(g.offset(0, 1, 8));
    }

    public static void openHall(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        office(l, g).budget = 86;
        office(l, g).open(p);
    }

    public static void protest(ServerLevel l, BlockPos g) {
        office(l, g).tax = 3;
        office(l, g).startProtest();
    }

    public static void race(ServerLevel l, BlockPos g) {
        java.util.List<BlockPos> track = new java.util.ArrayList<>();
        for (int x = -4; x <= 4; x++) for (int z = -20; z <= 40; z++) l.setBlock(g.offset(x, 0, z), Drogi.ASPHALT.get().defaultBlockState(), 2);
        for (int z = 0; z < 40; z++) track.add(g.offset(0, 1, z));
        Race.begin(l, track, 3, 4000);
    }

    public static void town(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        for (int x = -60; x <= 60; x++) for (int z = -2; z <= 2; z++) l.setBlock(g.offset(x, 0, z - 20), Drogi.ASPHALT.get().defaultBlockState(), 2);
        Building[] all = {Building.TOWN_HALL, Building.FIRE, Building.SCHOOL, Building.POST};
        int[][] at = {{0, 14}, {-44, 8}, {34, 18}, {-14, -44}};
        for (int i = 0; i < all.length; i++) {
            var dir = i == 3 ? net.minecraft.core.Direction.NORTH : net.minecraft.core.Direction.SOUTH;
            BlockPos q = g.offset(at[i][0], 0, at[i][1]);
            all[i].build(l, q, dir);
            RoadBuilder.connect(l, all[i].exit(q, dir), all[i].plan(q, dir).keySet(), p);
        }
        News.add(l, "Policja zatrzymała ulicznego rajdowca. Auto przepadło.");
        News.add(l, "Festyn w Kablowie! Były fajerwerki i dużo śmiechu.");
        News.add(l, "Napad na stację paliw! Złodzieje przyjechali czarnym autem.");
    }

    public static void hold(net.minecraft.world.entity.player.Player p, ItemStack s) {
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, s);
    }

    public static void phone(ServerLevel l, net.minecraft.world.entity.player.Player p) {
        hold(p, new ItemStack(Drogi.PHONE.get()));
        p.getMainHandItem().use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND);
    }

    private static Vehicle put(ServerLevel l, Kind k, double x, double y, double z, float yaw) {
        Vehicle v = k.type().create(l);
        v.moveTo(x, y, z, yaw, 0);
        l.addFreshEntity(v);
        return v;
    }

    public static void airport(ServerLevel l, BlockPos g) {
        building(l, Building.AIRPORT, g);
        int y = g.getY() + 1;
        for (int i = 0; i < 2; i++) {
            Vehicle v = put(l, i == 0 ? Kind.FIRE_HELI : Kind.MED_HELI, g.getX() - 14.5 + i * 8, y, g.getZ() - 4, 160);
            var m = EntityType.VILLAGER.create(l);
            m.moveTo(v.position());
            l.addFreshEntity(m);
            PoliceBadgeItem.hire(m, Kind.FIRE_HELI);
            v.hire(m);
        }
        put(l, Kind.PLANE, g.getX() + 6, y, g.getZ() - 3, 150).setColor(0xF4F4F0);
        BlockPos r = g.offset(-60, 0, 6);
        for (int x = 0; x < 30; x++) for (int z = 0; z < 5; z++) {
            l.setBlock(r.offset(x - 8, 0, z), Drogi.ASPHALT.get().defaultBlockState(), 2);
            if (x >= 16) for (int h = 1; h <= 2; h++) l.setBlock(r.offset(x - 8, h, z), Drogi.ASPHALT.get().defaultBlockState(), 2);
        }
        for (int i = 0; i < 2; i++) RampItem.plan(l, r.offset(i * 4, i, 2), net.minecraft.core.Direction.EAST).forEach((p, s) -> l.setBlock(p, s, 3));
        Vehicle c = put(l, Kind.SUV, r.getX() + 2.5, y + 1, r.getZ() + 2.5, -90);
        c.setColor(0xD87A20);
    }

    public static void board(ServerLevel l, net.minecraft.world.entity.player.Player p, BlockPos at) {
        p.getAbilities().flying = false;
        p.onUpdateAbilities();
        ((net.minecraft.server.level.ServerPlayer) p).teleportTo(l, at.getX(), at.getY(), at.getZ() - 2, 0, 0);
        p.startRiding(put(l, Kind.HELI, at.getX(), at.getY(), at.getZ(), 0), true);
    }

    public static void shops(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        for (int x = -50; x <= 50; x++) for (int z = -2; z <= 2; z++) l.setBlock(g.offset(x, 0, z - 18), Drogi.ASPHALT.get().defaultBlockState(), 2);
        int i = 0;
        for (Building b : new Building[] {Building.FUEL, Building.SHOP}) {
            BlockPos q = g.offset(i++ == 0 ? -16 : 14, 0, 0);
            var dir = net.minecraft.core.Direction.SOUTH;
            b.build(l, q, dir);
            RoadBuilder.connect(l, b.exit(q, dir), b.plan(q, dir).keySet(), p);
            for (var e : b.plan(q, dir).entrySet()) if (e.getValue().is(Drogi.SHOP.get())) staff(l, e.getKey(), e.getKey().south());
        }
        put(l, Kind.CAR, g.getX() - 16, g.getY() + 1, g.getZ() + 5.5, 90).setColor(0x2C64C8);
        put(l, Kind.SUV, g.getX() + 10.5, g.getY() + 1, g.getZ() - 3, 0).setColor(0xD87A20);
    }

    public static void transfer(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        for (int x = -40; x <= 20; x++) for (int z = -2; z <= 2; z++) l.setBlock(g.offset(x, 0, z - 14), Drogi.ASPHALT.get().defaultBlockState(), 2);
        var dir = net.minecraft.core.Direction.SOUTH;
        Building.TRANSFER.build(l, g, dir);
        RoadBuilder.connect(l, Building.TRANSFER.exit(g, dir), Building.TRANSFER.plan(g, dir).keySet(), p);
        put(l, Kind.BANK_HELI, g.getX() + 0.5, g.getY() + 1, g.getZ() + 11.5, 90);
        put(l, Kind.VAN, g.getX() + 0.5, g.getY() + 1, g.getZ() + 2.5, 90).setColor(0x2B3A4A);
        put(l, Kind.CARGO_HELI, g.getX() + 26, g.getY() + 1, g.getZ() + 1, 140);
        put(l, Kind.BANK_HELI, g.getX() + 34, g.getY() + 1, g.getZ() + 1, 140);
    }

    public static void court(ServerLevel l, BlockPos g, net.minecraft.world.entity.player.Player p) {
        building(l, Building.COURT, g);
        staff(l, g.offset(0, 2, 12), g.offset(2, 1, 9));
        for (int i = 0; i < 4; i++) {
            var m = EntityType.VILLAGER.create(l);
            BlockPos seat = g.offset(new int[] {-5, -3, 3, 4}[i], 1, i % 2 == 0 ? 6 : 4);
            m.moveTo(seat.getX() + 0.5, seat.getY() + 0.5, seat.getZ() + 0.5, 0, 0);
            m.setNoAi(true);
            l.addFreshEntity(m);
            SchoolBlockEntity.sit(m, seat);
        }
    }

    /** Prawdziwy gracz: mandat, odmowa i rozprawa po trzech sekundach. */
    public static void refuse(ServerLevel l, net.minecraft.world.entity.player.Player p) {
        Court.offer(p, "jazda 87 km/h przy ograniczeniu do 50", Police.FINE);
    }

    public static void refused(ServerLevel l, net.minecraft.world.entity.player.Player p) {
        p.closeContainer();
        Court.get(l).refuse(p);
    }
}
