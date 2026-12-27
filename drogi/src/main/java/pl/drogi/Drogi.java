package pl.drogi;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(Drogi.ID)
public final class Drogi {
    public static final String ID = "drogi";
    /** Po czym jezdza kierowcy. Jest tu tez gladki kamien, czyli droga z moda Tunel. */
    public static final TagKey<Block> ROAD = BlockTags.create(ResourceLocation.fromNamespaceAndPath(ID, "droga"));

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredBlock<Block> ASPHALT = BLOCKS.registerSimpleBlock("asfalt", stone());
    public static final DeferredBlock<LineBlock> LINE = BLOCKS.register("asfalt_linia", () -> new LineBlock(stone()));
    public static final DeferredBlock<GatePostBlock> BARRIER = BLOCKS.register("szlaban", () -> new GatePostBlock(metal(), false));
    public static final DeferredBlock<GatePostBlock> TOLL = BLOCKS.register("bramka", () -> new GatePostBlock(metal(), true));
    public static final DeferredBlock<GateArmBlock> ARM = BLOCKS.register("ramie", () -> new GateArmBlock(metal().noLootTable()));
    public static final DeferredBlock<GarageDoorBlock> GARAGE_DOOR = BLOCKS.register("brama_garazowa", () -> new GarageDoorBlock(metal()));
    public static final DeferredBlock<LimitSignBlock> SIGN = BLOCKS.register("znak_predkosci", () -> new LimitSignBlock(metal()));
    public static final DeferredBlock<StopBlock> STOP = BLOCKS.register("przystanek", () -> new StopBlock(metal()));

    public static final DeferredBlock<FuelBlock> FUEL = BLOCKS.register("dystrybutor", () -> new FuelBlock(metal()));

    public static final DeferredItem<LogisticsWandItem> WAND = ITEMS.register("rozdzka", () -> new LogisticsWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PoliceBadgeItem> BADGE = ITEMS.register("odznaka", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<RollerItem> ROLLER = ITEMS.register("walec", () -> new RollerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<LicenseItem> LICENSE = ITEMS.register("prawo_jazdy", () -> new LicenseItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<ScheduleItem> SCHEDULE = ITEMS.register("rozklad", () -> new ScheduleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<VehicleItem> CAR_ITEM = vehicleItem("auto", Kind.CAR);
    public static final DeferredItem<VehicleItem> TRUCK_ITEM = vehicleItem("ciezarowka", Kind.TRUCK);
    public static final DeferredItem<VehicleItem> POLICE_ITEM = vehicleItem("radiowoz", Kind.POLICE);

    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> CAR = vehicle("auto", Kind.CAR, 2.0F, 1.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> TRUCK = vehicle("ciezarowka", Kind.TRUCK, 2.4F, 2.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> POLICE = vehicle("radiowoz", Kind.POLICE, 2.0F, 1.6F);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TollBlockEntity>> TOLL_BE = BLOCK_ENTITIES.register("bramka",
            () -> BlockEntityType.Builder.of(TollBlockEntity::new, TOLL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StopBlockEntity>> STOP_BE = BLOCK_ENTITIES.register("przystanek",
            () -> BlockEntityType.Builder.of(StopBlockEntity::new, STOP.get()).build(null));

    static {
        for (DeferredBlock<?> b : new DeferredBlock<?>[] {ASPHALT, LINE, BARRIER, TOLL, GARAGE_DOOR, SIGN, STOP, FUEL}) ITEMS.registerSimpleBlockItem(b);
        TABS.register("drogi", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.drogi"))
                .icon(() -> new ItemStack(CAR_ITEM.get()))
                .displayItems((params, out) -> {
                    ITEMS.getEntries().forEach(i -> out.accept(i.get()));
                    out.accept(Items.VILLAGER_SPAWN_EGG);
                    out.accept(Items.EMERALD);
                }).build());
    }

    public Drogi(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> LicenseItem.pick(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> PoliceBadgeItem.click(e));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> Payroll.opened(e));
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion();
    }

    private static DeferredItem<VehicleItem> vehicleItem(String name, Kind kind) {
        return ITEMS.register(name, () -> new VehicleItem(new Item.Properties().stacksTo(1), kind));
    }

    private static DeferredHolder<EntityType<?>, EntityType<Vehicle>> vehicle(String name, Kind kind, float w, float h) {
        return ENTITIES.register(name, () -> EntityType.Builder.<Vehicle>of((t, l) -> new Vehicle(t, l, kind), MobCategory.MISC)
                .sized(w, h).clientTrackingRange(10).updateInterval(2).build(name));
    }

    static void say(net.minecraft.world.entity.player.Player p, String text) {
        p.sendSystemMessage(Component.literal("[Drogi] " + text));
    }
}
