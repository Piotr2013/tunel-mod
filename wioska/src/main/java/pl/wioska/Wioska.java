package pl.wioska;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Wioska.ID)
public final class Wioska {
    public static final String ID = "wioska";

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredBlock<MarkerBlock> ENTRANCE = BLOCKS.register("znacznik_wejscia", () -> new MarkerBlock(marker()));
    public static final DeferredBlock<MarkerBlock> GARAGE = BLOCKS.register("znacznik_garazu", () -> new MarkerBlock(marker()));
    public static final DeferredBlock<HiddenChestBlock> HIDDEN_CHEST = BLOCKS.register("ukryta_skrzynka",
            () -> new HiddenChestBlock(BlockBehaviour.Properties.of().strength(2.5F).sound(SoundType.WOOD)));

    public static final DeferredItem<?> ENTRANCE_ITEM = ITEMS.registerSimpleBlockItem(ENTRANCE);
    public static final DeferredItem<?> GARAGE_ITEM = ITEMS.registerSimpleBlockItem(GARAGE);
    public static final DeferredItem<?> HIDDEN_CHEST_ITEM = ITEMS.registerSimpleBlockItem(HIDDEN_CHEST);
    public static final DeferredItem<WandItem> WAND = ITEMS.register("rozdzka", () -> new WandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<MineWandItem> MINE_WAND = ITEMS.register("rozdzka_kopalni", () -> new MineWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<KitItem> KIT = ITEMS.register("zestaw_custom", () -> new KitItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<HousePlanItem> PLAN_SMALL = plan("plan_maly", HouseBuilder.Size.SMALL);
    public static final DeferredItem<HousePlanItem> PLAN_MEDIUM = plan("plan_sredni", HouseBuilder.Size.MEDIUM);
    public static final DeferredItem<HousePlanItem> PLAN_LARGE = plan("plan_duzy", HouseBuilder.Size.LARGE);

    public static final DeferredHolder<EntityType<?>, EntityType<Worker>> WORKER = ENTITIES.register("pracownik",
            () -> EntityType.Builder.of(Worker::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F)
                    .clientTrackingRange(10).build("pracownik"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HiddenChestBlockEntity>> HIDDEN_CHEST_BE =
            BLOCK_ENTITIES.register("ukryta_skrzynka",
                    () -> BlockEntityType.Builder.of(HiddenChestBlockEntity::new, HIDDEN_CHEST.get()).build(null));

    static {
        TABS.register("wioska", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.wioska"))
                .icon(() -> new ItemStack(WAND.get()))
                .displayItems((params, out) -> {
                    out.accept(WAND);
                    out.accept(MINE_WAND);
                    out.accept(PLAN_SMALL);
                    out.accept(PLAN_MEDIUM);
                    out.accept(PLAN_LARGE);
                    out.accept(KIT);
                    out.accept(ENTRANCE_ITEM);
                    out.accept(GARAGE_ITEM);
                    out.accept(HIDDEN_CHEST_ITEM);
                    out.accept(Items.IRON_AXE);
                    out.accept(Items.IRON_HOE);
                    out.accept(Items.IRON_PICKAXE);
                    out.accept(Items.VILLAGER_SPAWN_EGG);
                }).build());
    }

    public Wioska(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(WORKER.get(), Worker.attributes().build()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlockEntity(
                Capabilities.ItemHandler.BLOCK, HIDDEN_CHEST_BE.get(), (be, side) -> new InvWrapper(be)));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> Worker.tryHire(e));
    }

    private static BlockBehaviour.Properties marker() {
        return BlockBehaviour.Properties.of().instabreak().noCollission().noOcclusion().noTerrainParticles()
                .pushReaction(PushReaction.DESTROY);
    }

    private static DeferredItem<HousePlanItem> plan(String name, HouseBuilder.Size size) {
        return ITEMS.register(name, () -> new HousePlanItem(new Item.Properties().stacksTo(16), size));
    }
}
