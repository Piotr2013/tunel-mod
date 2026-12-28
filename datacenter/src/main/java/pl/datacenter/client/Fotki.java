package pl.datacenter.client;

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
import pl.datacenter.*;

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
        if (t == 40) server((l, p) -> {
            l.setDayTime(3000);
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(l, 8.5, G + 4.5, -5.5, 0, 26);
            TestHelp.build(l, new BlockPos(0, G + 1, 0), true, 64);
            TestHelp.loader(l, new BlockPos(2, G + 1, 3));
            TestHelp.technician(l, new BlockPos(5, G + 1, 2));
        });
        if (t == 400) shot("1-datacenter");
        if (t == 410) server((l, p) -> { TestHelp.fail(l, new BlockPos(8, G + 1, 6)); p.teleportTo(l, 9.8, G + 1.3, 3.4, 15, 14); });
        if (t == 450) shot("2-awaria");
        if (t == 455) server((l, p) -> p.teleportTo(l, 5.5, G + 2.6, 2.5, 25, 28));
        if (t == 620) shot("3-technik");
        if (t == 630) server((l, p) -> TestHelp.terminal(l, new BlockPos(8, G + 1, 2), p));
        if (t == 670) shot("4-terminal");
        if (t == 675) server((l, p) -> {
            p.closeContainer();
            p.teleportTo(l, 4.5, G + 1.4, -10.5, 0, 0);
            String[] topics = {"kot", "miasto", "gory", "morze"};
            for (int i = 0; i < 4; i++) {
                for (int x = 0; x < 2; x++) l.setBlock(new BlockPos(1 + i * 2 + x, G + 2, -6), Blocks.OAK_PLANKS.defaultBlockState(), 3);
                var f = new net.minecraft.world.entity.decoration.GlowItemFrame(l, new BlockPos(1 + i * 2, G + 2, -7), Direction.NORTH);
                f.setItem(TestHelp.picture(l, topics[i]), false);
                l.addFreshEntity(f);
            }
        });
        if (t == 700) mc.getConnection().sendCommand("ai ile to 12*7");
        if (t == 720) mc.getConnection().sendCommand("ai jak zrobić tłok");
        if (t == 850) shot("5-obrazy-i-czat");
        if (t == 860) server((l, p) -> {
            p.teleportTo(l, 24.5, G + 1.6, -6.5, 0, 8);
            TestHelp.loader(l, new BlockPos(23, G + 1, -2)).setNoAi(true);
            TestHelp.technician(l, new BlockPos(25, G + 1, -2)).setNoAi(true);
        });
        if (t % 100 == 0) mc.level.entitiesForRendering().forEach(x -> { if (x instanceof Technician w) System.out.println("FOTKI " + t + " magazynier=" + w.loader() + " " + w.blockPosition()); });
        if (t == 920) shot("6-pracownicy");
        if (t == 925) server((l, p) -> {
            TestHelp.generators(l, new BlockPos(-60, G + 1, 0));
            p.getAbilities().flying = true;
            p.onUpdateAbilities();
            p.teleportTo(l, -50, G + 6, -17, 8, 14);
        });
        if (t == 1040) shot("7-generatory");
        if (t == 1050) mc.stop();
    }

    private interface Scene { void run(ServerLevel l, ServerPlayer p); }

    private static void server(Scene s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> s.run(server.overworld(), server.getPlayerList().getPlayers().get(0)));
    }

    private static void hold(ServerPlayer p, ItemStack s) {
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> { });
    }
}

