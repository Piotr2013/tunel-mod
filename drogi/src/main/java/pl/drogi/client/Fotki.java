package pl.drogi.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.drogi.*;

/** Tylko do sprawdzania wygladu podczas budowania. Nie trafia do gotowego .jar. */
public final class Fotki {
    private static final int G = -61;
    private boolean creating;
    private int t;

    public Fotki() {
        NeoForge.EVENT_BUS.addListener(this::tick);
    }

    private void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (!creating && mc.screen instanceof TitleScreen title) {
            creating = true;
            mc.createWorldOpenFlows().createFreshLevel("fotki",
                    new LevelSettings("fotki", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                    new WorldOptions(1, false, false),
                    r -> r.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions(), title);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        t++;
        if (String.valueOf(System.getenv("MSG")).contains("auta]")) {
            cars(mc);
            return;
        }
        if (String.valueOf(System.getenv("MSG")).contains("nowe]")) {
            fresh(mc);
            return;
        }
        if (t == 40) server(this::scene);
        if (t == 160) shot("1-droga");
        if (t == 165) server((l, p) -> p.teleportTo(l, 2.2, G + 2.2, -16.5, 40, 14));
        if (t == 215) shot("2-pojazdy");
        if (t == 220) server((l, p) -> p.teleportTo(l, 12.5, G + 2.5, 8.5, 0, 8));
        if (t == 270) shot("3-garaz");
        if (t == 271) server((l, p) -> { for (int i = 0; i < 8; i++) p.getInventory().setItem(i, new ItemStack(Drogi.MONEY.get(i).get(), i + 1)); p.teleportTo(l, 21.5, G + 2, -10.5, 0, 12); });
        if (t == 298) shot("8-bank");
        if (t == 299) server((l, p) -> { p.teleportTo(l, 30.5, G + 1, -30.5, 0, 0); p.getInventory().clearContent(); p.setGameMode(GameType.SURVIVAL); p.getInventory().add(new ItemStack(Drogi.MONEY.get(3).get(), 2)); });
        if (t == 310) server((l, p) -> { car = spawn(l, Kind.CAR, 30.5, -28.5, 0); p.startRiding(car, true); });
        if (t == 320) mc.options.keyUp.setDown(true);
        if (t == 385) { log("jazda"); shot("4-za-kierownica"); mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK); }
        if (t > 385 && t < 800 && t % 20 == 0) log("poscig");
        if (t == 440) { shot("5-poscig"); mc.options.keyUp.setDown(false); mc.options.keyDown.setDown(true); }
        if (t == 458) mc.options.keyDown.setDown(false);
        if (t == 520) shot("6-mandat");
        if (t == 700) { shot("7-po-mandacie"); }
        if (t == 705) server((l, p) -> { p.stopRiding(); p.setGameMode(GameType.CREATIVE); p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(l, -20.5, G + 3.2, -12.5, 0, 18); p.getInventory().add(new ItemStack(Items.OAK_LOG, 32)); });
        if (t == 706) mc.options.setCameraType(net.minecraft.client.CameraType.FIRST_PERSON);
        if (t == 780) shot("9-miasto");
        if (t >= 785 && t <= 875 && (t - 785) % 30 == 0) { int i = (t - 785) / 30; server((l, p) -> { if (i < 3) LicenseHelp.open(l, new BlockPos(-23 + i * 3, G + 1, -6), p); else p.closeContainer(); }); }
        if (t >= 810 && t <= 870 && (t - 810) % 30 == 0) shot("1" + (t - 810) / 30 + "-okno");
        if (t == 880) server((l, p) -> { LicenseHelp.parade(l, new BlockPos(-60, G + 1, -30)); p.getInventory().clearContent(); p.teleportTo(l, -55.0, G + 1.4, -37.2, 0, 2); });
        if (t == 960) shot("13-stroje");
        if (t == 970) server((l, p) -> {
            LicenseHelp.boards(l, new BlockPos(-100, G + 1, -30));
            p.teleportTo(l, -89.5, G + 3.2, -40.5, 0, 0);
        });
        if (t == 1050) shot("14-szyldy");
        if (t == 1055) server((l, p) -> { l.setDayTime(16000); p.teleportTo(l, -89.5, G + 2.2, -47.5, 0, 0); });
        if (t == 1120) shot("15-szyldy-noc");
        if (t == 1125) mc.setScreen(new BoardScreen((BoardBlockEntity) mc.level.getBlockEntity(new BlockPos(-86, G + 2, -31))));
        if (t == 1140) shot("16-okno-szyldu");
        if (t == 1150) server((l, p) -> { l.setDayTime(3000); p.closeContainer(); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); LicenseHelp.police(l, new BlockPos(-150, G, -30)); p.teleportTo(l, -147, G + 5.5, -46, 0, 14); });
        if (t == 1152) mc.setScreen(null);
        if (t == 1240) shot("17-komisariat");
        if (t == 1245) server((l, p) -> p.teleportTo(l, -148.5, G + 2.2, -28.5, 25, 18));
        if (t == 1290) shot("18-biuro-i-cele");
        if (t == 1295) server((l, p) -> p.teleportTo(l, -146.4, G + 2.2, -25.2, 30, 25));
        if (t == 1340) shot("19-cela");
        if (t == 1345) server((l, p) -> { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Drogi.POLICE_PLAN.get())); p.teleportTo(l, -190.5, G + 1, -40, 0, 26); });
        if (t == 1400) shot("20-podglad");
        if (t == 1410) server((l, p) -> { p.getInventory().clearContent(); LicenseHelp.bank(l, new BlockPos(-150, G, -100), p); p.teleportTo(l, -141, G + 7.5, -121, 22, 12); });
        if (t == 1500) shot("21-bank");
        if (t == 1505) server((l, p) -> p.teleportTo(l, -152.5, G + 2.6, -98.2, -20, 14));
        if (t == 1550) shot("22-hol");
        if (t == 1555) server((l, p) -> p.teleportTo(l, -147.6, G + 2.2, -87.6, 45, 16));
        if (t == 1600) shot("23-skarbiec");
        if (t == 1605) server((l, p) -> p.teleportTo(l, -153.5, G + 6, -86.5, 0, 5));
        if (t == 1650) shot("24-centrum");
        if (t == 1655) server((l, p) -> LicenseHelp.use(l, new BlockPos(-154, G + 7, -85), p));
        if (t == 1720) shot("25-panel");
        if (t == 1725) { mc.setScreen(null); CameraView.start(new BlockPos(-154, G + 3, -99), "Kamera 2"); }
        if (t == 1760) shot("26-podglad-kamery");
        if (t == 1765) server((l, p) -> { CameraViewStop(); p.getInventory().clearContent(); LicenseHelp.uniforms(l, new BlockPos(-220, G + 1, -30)); p.teleportTo(l, -215.6, G + 1.3, -35.2, 0, 6); });
        if (t == 1850) shot("27-mundury");
        if (t == 1855) server((l, p) -> p.teleportTo(l, -206.5, G + 1.5, -37.5, 0, 8));
        if (t == 1900) shot("28-w-autach");
        if (t == 1905) server((l, p) -> { LicenseHelp.building(l, Building.FIRE, new BlockPos(-300, G, -30)); LicenseHelp.building(l, Building.HOSPITAL, new BlockPos(-300, G, -90)); p.teleportTo(l, -291, G + 7, -52, 8, 12); });
        if (t == 1990) shot("29-remiza");
        if (t == 1995) server((l, p) -> p.teleportTo(l, -291, G + 7, -112, 8, 12));
        if (t == 2070) shot("30-szpital");
        if (t == 2075) server((l, p) -> { LicenseHelp.ward(l, new BlockPos(-300, G, -90)); p.teleportTo(l, -294.5, G + 2.6, -81.5, 50, 18); });
        if (t == 2130) shot("31-sala");
        if (t == 2135) server((l, p) -> { LicenseHelp.action(l, G); p.teleportTo(l, 12.5, G + 4.5, -16, 28, 16); });
        if (t == 2400) shot("32-akcja");
        if (t == 2405) server((l, p) -> { LicenseHelp.crew(l, new BlockPos(-340, G + 1, -30)); p.teleportTo(l, -336.6, G + 1.3, -35.0, 0, 6); });
        if (t == 2470) shot("33-ekipa");
        if (t == 2480) server((l, p) -> { LicenseHelp.crossroads(l, new BlockPos(-420, G, -30)); p.teleportTo(l, -434, G + 9, -47, -40, 24); });
        if (t == 2700) shot("34-skrzyzowanie");
        if (t == 2705) server((l, p) -> p.teleportTo(l, -418.5, G + 1.4, -43.5, 20, -4));
        if (t == 2790) shot("35-swiatla");
        if (t == 2795) server((l, p) -> p.teleportTo(l, -376.5, G + 1.6, -36.5, 0, 0));
        if (t == 2860) shot("36-znaki");
        if (t == 2870) mc.stop();
    }

    private Vehicle car;

    private void log(String what) {
        var p = Minecraft.getInstance().player;
        System.out.println("FOTKI " + t + " " + what + " z=" + p.getZ() + " jedzie=" + (p.getVehicle() instanceof Vehicle) + " szmaragdy=" + LicenseHelp.money(p));
    }

    private static Vehicle spawn(ServerLevel l, Kind k, double x, double z, float yaw) {
        Vehicle v = k.type().create(l);
        v.moveTo(x, G + 1, z, yaw, 0);
        l.addFreshEntity(v);
        return v;
    }

    private interface Scene { void run(ServerLevel l, ServerPlayer p); }

    private static void server(Scene s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> s.run(server.overworld(), server.getPlayerList().getPlayers().get(0)));
    }

    private static void hold(ServerPlayer p, ItemStack s) {
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
    }

    private static void place(ServerLevel l, int x, int y, int z, BlockState s) { l.setBlock(new BlockPos(x, G + y, z), s, 3); }

    private void scene(ServerLevel l, ServerPlayer p) {
        l.setDayTime(3000);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(l, 11.5, G + 8, -20.5, 35, 28);
        for (int z = -40; z <= 40; z++) for (int x = -2; x <= 2; x++) place(l, x, 0, z, (x == 0 ? Drogi.LINE : Drogi.ASPHALT).get().defaultBlockState());
        for (int z = -40; z <= 160; z++) for (int x = 28; x <= 32; x++) place(l, x, 0, z, (x == 30 ? Drogi.LINE : Drogi.ASPHALT).get().defaultBlockState());
        place(l, 19, 1, -6, Drogi.PRESS.get().defaultBlockState());
        place(l, 21, 1, -6, Drogi.COUNTER.get().defaultBlockState());
        place(l, 23, 1, -6, Drogi.VAULT.get().defaultBlockState());
        spawn(l, Kind.VAN, 26, -3, 100).setColor(0x2B3A4A);
        LicenseHelp.staff(l, new BlockPos(19, G + 1, -6), new BlockPos(18, G + 1, -7));
        place(l, 17, 1, -6, Drogi.STATION.get().defaultBlockState());
        spawn(l, Kind.CAR, 15, -2, 60).setColor(0x101014);
        LicenseHelp.staff(l, new BlockPos(23, G + 1, -6), new BlockPos(24, G + 1, -7));
        LicenseHelp.jailed(l, new BlockPos(17, G + 1, -6), new BlockPos(16, G + 1, -7));
        LicenseHelp.staff(l, new BlockPos(21, G + 1, -6), new BlockPos(21, G + 1, -5));
        for (int i = 0; i < 3; i++) {
            place(l, -23 + i * 3, 1, -6, (i == 0 ? Drogi.SHOP : i == 1 ? Drogi.DEALER : Drogi.GARAGE).get().defaultBlockState());
            LicenseHelp.staff(l, new BlockPos(-23 + i * 3, G + 1, -6), new BlockPos(-23 + i * 3, G + 1, -5));
        }
        spawn(l, Kind.SPORT, -24, -1, 130).setColor(0xE03131);
        spawn(l, Kind.SUV, -17, 0, 215).setColor(0x5C7F3A);
        gate(l, new BlockPos(3, G + 1, 2), Drogi.BARRIER.get());
        gate(l, new BlockPos(3, G + 1, 9), Drogi.TOLL.get());
        place(l, 3, 1, -4, Drogi.SIGN.get().defaultBlockState());
        place(l, 33, 1, -20, Drogi.SIGN.get().defaultBlockState());
        place(l, 3, 1, -9, Drogi.STOP.get().defaultBlockState());
        place(l, 4, 1, -9, Blocks.BARREL.defaultBlockState());
        place(l, -4, 1, -12, Drogi.FUEL.get().defaultBlockState().setValue(FuelBlock.FACING, Direction.EAST));
        for (int x = 9; x <= 16; x++) for (int y = 1; y <= 4; y++) for (int z = 14; z <= 20; z++) {
            boolean door = z == 14 && x >= 11 && x <= 14 && y <= 3;
            boolean wall = z == 14 || z == 20 || x == 9 || x == 16 || y == 4;
            if (door) place(l, x, y, z, Drogi.GARAGE_DOOR.get().defaultBlockState().setValue(GarageDoorBlock.TOP, y == 3));
            else if (wall) place(l, x, y, z, Blocks.BRICKS.defaultBlockState());
        }
        spawn(l, Kind.CAR, 1.2, -13, 0).setColor(0x2F9E44);
        Vehicle truck = spawn(l, Kind.TRUCK, -1.2, -6, 180);
        truck.setColor(0x2F6FB5);
        LicenseHelp.drive(l, truck);
        spawn(l, Kind.POLICE, 1.2, -8, 20);
        spawn(l, Kind.CAR, 7.5, 10.5, 60).setColor(0xF2C230);
        LicenseHelp.drive(l, spawn(l, Kind.POLICE, 31.5, 4, 0));
    }

    private static void gate(ServerLevel l, BlockPos at, GatePostBlock b) {
        BlockState s = b.defaultBlockState().setValue(GatePostBlock.FACING, Direction.WEST);
        l.setBlock(at, s, 3);
        LicenseHelp.arm(l, at, s);
    }

    private static void CameraViewStop() {
        Minecraft.getInstance().execute(CameraView::stop);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> { });
    }

    /** Portret kazdego pojazdu z kierowca: przod i lewy bok. */
    private void cars(Minecraft mc) {
        if (t == 5) {
            mc.options.hideGui = true;
            mc.options.fov().set(45);
            mc.getWindow().setWindowed(1280, 720);
            server((l, p) -> { l.setDayTime(4000); p.getAbilities().flying = true; p.onUpdateAbilities(); LicenseHelp.showroom(l, new BlockPos(-300, G, 0)); });
        }
        int i = (t - 40) / 70, at = (t - 40) % 70;
        if (t < 40) return;
        if (i >= Kind.values().length) {
            mc.stop();
            return;
        }
        Kind k = Kind.values()[i];
        double d = k == Kind.TRUCK || k == Kind.FIRETRUCK ? 10.5 : k == Kind.VAN || k == Kind.AMBULANCE ? 8 : 6.6;
        if (at == 0) server((l, p) -> {
            double cx = -300 + i * 30 + 0.5, cz = 0.5, x = cx + d * 0.62, z = cz + d * 0.785;
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(l, x, G + 1 + d * 0.2, z, (float) Math.toDegrees(Math.atan2(x - cx, cz - z)), 11);
        });
        if (at == 60) shot("auto-" + k.name().toLowerCase(java.util.Locale.ROOT));
    }

    /** Zdjecia tylko nowych rzeczy: poczta, auto pocztowe, listy i zlodziej z bliska. */
    private void fresh(Minecraft mc) {
        if (t == 5) {
            mc.options.fov().set(60);
            mc.getWindow().setWindowed(1280, 720);
            server((l, p) -> { l.setDayTime(4000); p.getAbilities().flying = true; p.onUpdateAbilities(); LicenseHelp.building(l, Building.POST, new BlockPos(-300, G, 0)); LicenseHelp.mail(l, new BlockPos(-300, G, 0)); p.teleportTo(l, -291.5, G + 6, -14, 22, 18); });
        }
        
        if (t == 95) server((l, p) -> p.teleportTo(l, -297.5, G + 1.1, 1.3, 25, 8));
        if (t == 140) shot("n2-okienko");
        if (t == 145) server((l, p) -> p.teleportTo(l, -296.0, G + 1, -5.0, 20, 14));
        if (t == 190) shot("n3-skrzynka");
        if (t == 195) server((l, p) -> p.teleportTo(l, -309.5, G + 1.4, -24.2, 0, 4));
        if (t == 250) shot("n4-ekipa");
        if (t == 255) server((l, p) -> LicenseHelp.letter(p, false));
        if (t == 275) LetterItem.screen.accept(mc.player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
        if (t == 295) shot("n5-pisanie");
        if (t == 300) { mc.setScreen(null); server((l, p) -> LicenseHelp.letter(p, true)); }
        if (t == 320) LetterItem.screen.accept(mc.player.getMainHandItem(), net.minecraft.world.InteractionHand.MAIN_HAND);
        if (t == 340) shot("n6-czytanie");
        if (t == 345) mc.setScreen(new net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen(mc.player, mc.player.connection.enabledFeatures(), true));
        if (t == 370) shot("n7-zakladki");
        if (t == 372) for (var c : java.util.List.copyOf(mc.screen.children())) if (c instanceof net.minecraft.client.gui.components.Button b && b.getMessage().getString().equals(">")) b.onPress();
        if (t == 390) shot("n8-zakladki2");
        if (t == 395) { mc.setScreen(null); server((l, p) -> p.teleportTo(l, -291.5, G + 6, -14, 22, 18)); }
        if (t == 450) shot("n1-poczta");
        if (t == 455) server((l, p) -> { var v = Kind.MAIL.type().create(l); v.moveTo(-318, G + 1, -10, -35, 0); l.addFreshEntity(v); p.teleportTo(l, -313.5, G + 2.2, -4.5, 142, 14); });
        if (t == 510) shot("n9-auto");
        if (t == 520) mc.stop();
    }
}
