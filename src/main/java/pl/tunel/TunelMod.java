package pl.tunel;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(TunelMod.ID)
public final class TunelMod {
    public static final String ID = "tunel";
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);
    public static final DeferredItem<MountainWandItem> WAND = ITEMS.register("rozdzka_gor", () -> new MountainWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<MineWandItem> MINE_WAND = ITEMS.register("generator_kopalni", () -> new MineWandItem(new Item.Properties().stacksTo(1)));

    static {
        TABS.register("tunel", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.tunel")).icon(() -> new ItemStack(WAND.get()))
                .displayItems((params, out) -> {
                    out.accept(WAND.get());
                    out.accept(MINE_WAND.get());
                }).build());
    }

    public TunelMod(IEventBus modBus, ModContainer container) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        container.registerConfig(ModConfig.Type.COMMON, TunelConfig.SPEC);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> TunelCommand.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> Mountains.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> Mines.register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> TunnelManager.tick(e.getServer()));
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> TunnelManager.shutdown());
        if (Boolean.getBoolean("tunel.fotki")) { // tylko przy budowaniu na GitHubie
            try {
                Class.forName("pl.tunel.client.Fotki").getConstructor().newInstance();
            } catch (ReflectiveOperationException ex) {
                throw new IllegalStateException(ex);
            }
        }
    }
}
