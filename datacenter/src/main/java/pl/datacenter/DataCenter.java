package pl.datacenter;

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
import net.neoforged.bus.api.EventPriority;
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

@Mod(DataCenter.ID)
public final class DataCenter {
    public static final String ID = "datacenter";
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ID);
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ID);
    static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ID);
    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final DeferredBlock<MachineBlock> GENERATOR = machine("generator_weglowy", MachineBlock.Kind.GENERATOR);
    public static final DeferredBlock<MachineBlock> BIG_GENERATOR = generator(Tier.BIG);
    public static final DeferredBlock<MachineBlock> TURBINE = generator(Tier.TURBINE);
    public static final DeferredBlock<MachineBlock> PLANT = generator(Tier.PLANT);
    public static final DeferredBlock<PartBlock> PART = BLOCKS.register("czesc_generatora", () -> new PartBlock(metal().noLootTable()
            .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).lightLevel(s -> s.getValue(PartBlock.LIT) && s.getValue(PartBlock.LOOK) == PartBlock.Look.WINDOW ? 12 : 0)));
    public static final DeferredBlock<MachineBlock> RACK = machine("serwer", MachineBlock.Kind.RACK);
    public static final DeferredBlock<MachineBlock> TERMINAL = machine("terminal_ai", MachineBlock.Kind.TERMINAL);
    public static final DeferredBlock<MachineBlock> PUMP = machine("pompa", MachineBlock.Kind.PUMP);
    public static final DeferredBlock<ConduitBlock> CABLE = BLOCKS.register("kabel", () -> new ConduitBlock(metal().noOcclusion().sound(SoundType.WOOL), false));
    public static final DeferredBlock<ConduitBlock> PIPE = BLOCKS.register("rura", () -> new ConduitBlock(metal().noOcclusion().sound(SoundType.COPPER), true));

    public static final DeferredItem<BadgeItem> BADGE = ITEMS.register("identyfikator", () -> new BadgeItem(new Item.Properties().stacksTo(16), false));
    public static final DeferredItem<BadgeItem> VEST = ITEMS.register("kamizelka", () -> new BadgeItem(new Item.Properties().stacksTo(16), true));
    public static final DeferredItem<Item> WRENCH = ITEMS.registerSimpleItem("klucz_serwisowy", new Item.Properties().stacksTo(1));

    public static final DeferredHolder<EntityType<?>, EntityType<Technician>> TECHNICIAN = ENTITIES.register("technik",
            () -> EntityType.Builder.of(Technician::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("technik"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GeneratorBlockEntity>> GENERATOR_BE = BLOCK_ENTITIES.register("generator_weglowy",
            () -> BlockEntityType.Builder.of(GeneratorBlockEntity::new, GENERATOR.get(), BIG_GENERATOR.get(), TURBINE.get(), PLANT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PartBlockEntity>> PART_BE = BLOCK_ENTITIES.register("czesc_generatora",
            () -> BlockEntityType.Builder.of(PartBlockEntity::new, PART.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RackBlockEntity>> RACK_BE = BLOCK_ENTITIES.register("serwer",
            () -> BlockEntityType.Builder.of(RackBlockEntity::new, RACK.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TerminalBlockEntity>> TERMINAL_BE = BLOCK_ENTITIES.register("terminal_ai",
            () -> BlockEntityType.Builder.of(TerminalBlockEntity::new, TERMINAL.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PumpBlockEntity>> PUMP_BE = BLOCK_ENTITIES.register("pompa",
            () -> BlockEntityType.Builder.of(PumpBlockEntity::new, PUMP.get()).build(null));

    static {
        for (DeferredBlock<?> b : new DeferredBlock<?>[] {GENERATOR, BIG_GENERATOR, TURBINE, PLANT, RACK, TERMINAL, PUMP, CABLE, PIPE}) ITEMS.registerSimpleBlockItem(b);
        TABS.register("datacenter", () -> CreativeModeTab.builder().title(Component.translatable("itemGroup.datacenter"))
                .icon(() -> new ItemStack(RACK.get()))
                .displayItems((params, out) -> {
                    ITEMS.getEntries().forEach(i -> out.accept(i.get()));
                    out.accept(Items.COAL);
                    out.accept(Items.VILLAGER_SPAWN_EGG);
                }).build());
    }

    public DataCenter(IEventBus bus) {
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        BLOCK_ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> e.put(TECHNICIAN.get(), Technician.attributes().build()));
        bus.addListener((RegisterCapabilitiesEvent e) -> {
            // standardowa energia, woda i przedmioty: dzialaja tez kable, rury i lejki z innych modow
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, GENERATOR_BE.get(), (be, side) -> be.energy);
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, GENERATOR_BE.get(), (be, side) -> new InvWrapper(be));
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, PART_BE.get(), (be, side) -> be.generator() instanceof GeneratorBlockEntity g ? g.energy : null);
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, PART_BE.get(), (be, side) -> be.generator() instanceof GeneratorBlockEntity g ? new InvWrapper(g) : null);
            e.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, RACK_BE.get(), (be, side) -> be.energy);
            e.registerBlockEntity(Capabilities.FluidHandler.BLOCK, RACK_BE.get(), (be, side) -> be.water);
            e.registerBlockEntity(Capabilities.ItemHandler.BLOCK, TERMINAL_BE.get(), (be, side) -> new InvWrapper(be));
        });
        // zwykly czat tez dziala: "ai, opowiedz zart"
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.ServerChatEvent e) -> {
            var m = java.util.regex.Pattern.compile("(?i)^ai[ ,:]+(.{2,})$").matcher(e.getRawText().trim());
            if (!m.matches()) return;
            var p = e.getPlayer();
            p.server.execute(() -> {
                TerminalBlockEntity t = TerminalBlockEntity.around(p.level(), p.blockPosition());
                if (t != null) t.ask(p, m.group(1));
            });
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) -> e.getDispatcher().register(
                net.minecraft.commands.Commands.literal("ai").then(net.minecraft.commands.Commands.argument("pytanie", com.mojang.brigadier.arguments.StringArgumentType.greedyString()).executes(c -> {
                    var p = c.getSource().getPlayerOrException();
                    TerminalBlockEntity t = TerminalBlockEntity.around(p.level(), p.blockPosition());
                    if (t == null) say(p, "§eW promieniu 64 bloków nie ma terminala AI.");
                    else t.ask(p, com.mojang.brigadier.arguments.StringArgumentType.getString(c, "pytanie"));
                    return 1;
                }))));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> BadgeItem.hire(e));
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(2.0F, 6.0F).sound(SoundType.METAL);
    }

    private static DeferredBlock<MachineBlock> generator(Tier t) {
        return BLOCKS.register(t.id, () -> new MachineBlock(metal().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK)
                .lightLevel(s -> s.getValue(MachineBlock.STATUS) == Status.ON ? 12 : 0), MachineBlock.Kind.GENERATOR, t));
    }

    private static DeferredBlock<MachineBlock> machine(String name, MachineBlock.Kind kind) {
        return BLOCKS.register(name, () -> new MachineBlock(metal().lightLevel(s -> s.getValue(MachineBlock.STATUS) == Status.ON ? 8 : 0), kind));
    }

    static void say(net.minecraft.world.entity.player.Player p, String text) {
        p.sendSystemMessage(Component.literal("[Data Center] " + text));
    }
}
