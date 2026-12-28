package pl.tunel.client;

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
import pl.tunel.*;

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
        if (t == 5) {
            mc.options.renderDistance().set(12);
            server((l, p) -> { l.setDayTime(3000); p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo(l, 0, G + 40, 20, 0, 40); });
        }
        if (t == 60) server((l, p) -> { TunelTests.show(l, G); p.teleportTo(l, 40, G + 32, -30, 25, 10); });
        if (t == 110) shot("g1-rosnie");
        if (t == 1000) shot("g2-trawa");
        if (t == 1005) server((l, p) -> p.teleportTo(l, 2.5, G + 2.5, 18, 6, -2));
        if (t == 1080) shot("g3-tunel");
        if (t == 1085) server((l, p) -> p.teleportTo(l, 0.5, G + 2, 62, 0, 2));
        if (t == 1150) shot("g4-w-tunelu");
        if (t == 1155) server((l, p) -> p.teleportTo(l, 90, G + 30, -30, 0, 8));
        if (t == 1300) shot("g5-skala");
        if (t == 1305) server((l, p) -> p.teleportTo(l, 180, G + 30, -30, 0, 8));
        if (t == 1450) shot("g6-snieg");
        if (t == 1455) server((l, p) -> p.teleportTo(l, 270, G + 30, -30, 0, 8));
        if (t == 1600) shot("g7-pustynia");
        if (t == 1610) mc.stop();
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

