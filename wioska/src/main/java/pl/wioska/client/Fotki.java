package pl.wioska.client;

import java.util.Map;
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
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.wioska.HiddenChestBlockEntity;
import pl.wioska.HouseBuilder;
import pl.wioska.TestTools;
import pl.wioska.Wioska;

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
        if (t == 40) server(this::scene);
        if (t == 300) shot("1-wioska");
        if (t == 310) server((l, p) -> { hold(p, new ItemStack(Wioska.WAND.get())); p.teleportTo(l, 4.5, G + 3, -7.5, -30, 12); });
        if (t == 380) shot("2-znaczniki");
        if (t == 390) server((l, p) -> { hold(p, new ItemStack(Wioska.PLAN_SMALL.get())); p.teleportTo(l, -20.5, G + 1, -6.5, 0, 24); });
        if (t == 450) shot("3-podglad");
        if (t == 460) server((l, p) -> { hold(p, ItemStack.EMPTY); p.teleportTo(l, 23.6, G + 1.6, 7.6, 180, 20); });
        if (t == 520) shot("4-skrzynki-i-pracownicy");
        if (t == 530) server((l, p) -> { l.setDayTime(14000); p.teleportTo(l, 0.5, G + 1, 1.6, 0, 20); });
        if (t == 1100) shot("5-noc-w-domu");
        if (t == 1105) server((l, p) -> { l.setDayTime(3000); TestTools.parade(l, new BlockPos(-60, G + 1, -30)); p.teleportTo(l, -56.4, G + 1.2, -34.6, 0, 6); });
        if (t == 1200) shot("6-stroje");
        if (t == 1205) server((l, p) -> {
            ItemStack s = new ItemStack(Wioska.MINE_WAND.get());
            var tag = new net.minecraft.nbt.CompoundTag();
            tag.putLong("a", new BlockPos(-70, G, -60).asLong());
            tag.putLong("b", new BlockPos(-48, G, -42).asLong());
            s.set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(tag));
            hold(p, s);
            p.teleportTo(l, -59.5, G + 9, -76.5, 0, 24);
        });
        if (t == 1270) shot("7-kopalnia");
        if (t == 1280) mc.stop();
    }

    private interface Scene { void run(ServerLevel l, ServerPlayer p); }

    private static void server(Scene s) {
        var server = Minecraft.getInstance().getSingleplayerServer();
        server.execute(() -> s.run(server.overworld(), server.getPlayerList().getPlayers().get(0)));
    }

    private static void hold(ServerPlayer p, ItemStack s) {
        p.setItemInHand(InteractionHand.MAIN_HAND, s);
    }

    private void scene(ServerLevel l, ServerPlayer p) {
        l.setDayTime(3000);
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.teleportTo(l, 6.5, G + 7, -16.5, 0, 22);
        HouseBuilder.build(l, HouseBuilder.plan(HouseBuilder.Size.LARGE, new BlockPos(0, G, 0), Direction.SOUTH));
        Map<BlockPos, BlockState> medium = HouseBuilder.plan(HouseBuilder.Size.MEDIUM, new BlockPos(18, G, 0), Direction.SOUTH);
        HouseBuilder.build(l, medium);
        for (int x = 11; x <= 15; x++) for (int z = -10; z <= -6; z++) {
            boolean water = x == 13 && z == -8;
            l.setBlock(new BlockPos(x, G, z), water ? Blocks.WATER.defaultBlockState() : Blocks.FARMLAND.defaultBlockState(), 2);
            if (!water) l.setBlock(new BlockPos(x, G + 1, z), ((CropBlock) Blocks.WHEAT).getStateForAge(x == 11 ? 7 : 3), 2);
        }
        for (int i = 0; i < 3; i++) {
            BlockPos c = new BlockPos(22 + i, G + 1, 4);
            l.setBlock(c, Wioska.HIDDEN_CHEST.get().defaultBlockState(), 3);
            if (i > 0 && l.getBlockEntity(c) instanceof HiddenChestBlockEntity be) {
                be.setLook((i == 1 ? Blocks.STONE_BRICKS : Blocks.GRASS_BLOCK).defaultBlockState());
            }
        }
        BlockPos bed = null;
        for (var e : HouseBuilder.plan(HouseBuilder.Size.LARGE, new BlockPos(0, G, 0), Direction.SOUTH).entrySet()) {
            if (e.getValue().getBlock() instanceof BedBlock) bed = e.getKey();
        }
        for (int i = 0; i < 4; i++) {
            Villager v = EntityType.VILLAGER.create(l);
            v.moveTo(i < 2 ? 5.5 + i * 2 : 22.8 + (i - 2) * 1.5, G + 1, i < 2 ? -5.5 : 2.8, 180, 0);
            l.addFreshEntity(v);
            TestTools.hire(v, new ItemStack(i % 2 == 0 ? Items.IRON_AXE : Items.IRON_HOE), i == 0 ? bed : null, i >= 2);
        }
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), c -> { });
    }
}
