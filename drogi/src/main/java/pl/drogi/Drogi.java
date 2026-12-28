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
    public static final DeferredBlock<TrafficLightBlock> LIGHT = BLOCKS.register("sygnalizator", () -> new TrafficLightBlock(metal().randomTicks().lightLevel(s -> 5)));
    public static final DeferredBlock<RoadSignBlock> SIGN_STOP = BLOCKS.register("znak_stop", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.STOP));
    public static final DeferredBlock<RoadSignBlock> SIGN_YIELD = BLOCKS.register("znak_ustap", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.YIELD));
    public static final DeferredBlock<RoadSignBlock> SIGN_NO_ENTRY = BLOCKS.register("znak_zakaz", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.NO_ENTRY));
    public static final DeferredBlock<RoadSignBlock> SIGN_ONE_WAY = BLOCKS.register("znak_jednokierunkowa", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.ONE_WAY));
    public static final DeferredBlock<RoadSignBlock> SIGN_FIRE = BLOCKS.register("znak_wyjazd_strazy", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.FIRE_EXIT));
    public static final DeferredBlock<RoadSignBlock> SIGN_CHILDREN = BLOCKS.register("znak_dzieci", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.CHILDREN));
    public static final DeferredBlock<RoadSignBlock> SIGN_ROUNDABOUT = BLOCKS.register("znak_rondo", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.ROUNDABOUT));
    public static final DeferredBlock<RoadSignBlock> SIGN_WORKS = BLOCKS.register("znak_roboty", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.WORKS));
    public static final DeferredBlock<RoadSignBlock> SIGN_DEAD_END = BLOCKS.register("znak_slepa_ulica", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.DEAD_END));
    public static final DeferredBlock<RoadSignBlock> SIGN_PARKING = BLOCKS.register("znak_parking", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.PARKING));
    public static final DeferredBlock<AlarmLightBlock> ALARM_LIGHT = BLOCKS.register("sygnalizator_strazy", () -> new AlarmLightBlock(metal().randomTicks().lightLevel(s -> 5)));
    public static final DeferredBlock<RoadSignBlock> SIGN_CROSSING = BLOCKS.register("znak_przejscie", () -> new RoadSignBlock(metal(), RoadSignBlock.Kind.CROSSING));
    public static final DeferredBlock<LineBlock> ZEBRA = BLOCKS.register("pasy", () -> new LineBlock(stone()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NoEntryBlockEntity>> NO_ENTRY_BE = BLOCK_ENTITIES.register("znak_zakaz",
            () -> BlockEntityType.Builder.of(NoEntryBlockEntity::new, SIGN_NO_ENTRY.get(), SIGN_ONE_WAY.get()).build(null));
    public static final DeferredItem<SaleWandItem> SALE_WAND = ITEMS.register("rozdzka_skupu", () -> new SaleWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<StopBlock> STOP = BLOCKS.register("przystanek", () -> new StopBlock(metal()));

    public static final DeferredBlock<FuelBlock> FUEL = BLOCKS.register("dystrybutor", () -> new FuelBlock(metal()));

    public static final DeferredBlock<CityBlock> COUNTER = BLOCKS.register("okienko", () -> new CityBlock(stone(), CityBlock.Kind.COUNTER));
    public static final DeferredBlock<CityBlock> VAULT = BLOCKS.register("skarbiec",
            () -> new CityBlock(BlockBehaviour.Properties.of().strength(50F, 1200F).sound(SoundType.NETHERITE_BLOCK), CityBlock.Kind.VAULT));
    public static final DeferredBlock<CityBlock> PRESS = BLOCKS.register("prasa", () -> new CityBlock(stone(), CityBlock.Kind.PRESS));

    public static final DeferredBlock<CityBlock> STATION = BLOCKS.register("komisariat", () -> new CityBlock(stone(), CityBlock.Kind.STATION));
    public static final DeferredBlock<CityBlock> SHOP = BLOCKS.register("lada", () -> new CityBlock(stone(), CityBlock.Kind.SHOP));
    public static final DeferredBlock<CityBlock> DEALER = BLOCKS.register("salon", () -> new CityBlock(stone(), CityBlock.Kind.DEALER));
    public static final DeferredBlock<CityBlock> GARAGE = BLOCKS.register("podnosnik", () -> new CityBlock(stone(), CityBlock.Kind.GARAGE));
    public static final DeferredBlock<BoardBlock> CITY_BOARD = BLOCKS.register("tablica_kablowo", () -> new BoardBlock(metal().noCollission(), true));
    public static final DeferredBlock<BoardBlock> BOARD = BLOCKS.register("szyld", () -> new BoardBlock(metal().noCollission(), false));
    public static final DeferredBlock<SecurityBlock> PANEL = BLOCKS.register("panel_ochrony", () -> new SecurityBlock(device(), SecurityBlock.Kind.PANEL));
    public static final DeferredBlock<SecurityBlock> CAMERA = BLOCKS.register("kamera", () -> new SecurityBlock(device(), SecurityBlock.Kind.CAMERA));
    public static final DeferredBlock<SecurityBlock> LASER = BLOCKS.register("laser", () -> new SecurityBlock(device(), SecurityBlock.Kind.LASER));
    public static final DeferredBlock<SecurityBlock> SIREN = BLOCKS.register("syrena", () -> new SecurityBlock(device(), SecurityBlock.Kind.SIREN));
    public static final DeferredBlock<SecurityBlock> READER = BLOCKS.register("czytnik_kart", () -> new SecurityBlock(device(), SecurityBlock.Kind.READER));
    public static final DeferredBlock<SecurityBlock> DETECTOR = BLOCKS.register("wykrywacz_broni", () -> new SecurityBlock(device(), SecurityBlock.Kind.DETECTOR));
    public static final DeferredBlock<SecurityBlock> LOCKER = BLOCKS.register("szafka_dowodow", () -> new SecurityBlock(device(), SecurityBlock.Kind.LOCKER));
    public static final DeferredBlock<SecurityBlock> SPIKES = BLOCKS.register("kolczatka", () -> new SecurityBlock(device(), SecurityBlock.Kind.SPIKES));
    public static final DeferredItem<CardItem> CARD = ITEMS.register("karta_dostepu", () -> new CardItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> HOTDOG = ITEMS.register("hotdog", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(8).saturationModifier(0.8F).build())));
    public static final DeferredItem<Item> COFFEE = ITEMS.register("kawa", () -> new Item(new Item.Properties()
            .food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(2).saturationModifier(0.3F).alwaysEdible()
                    .effect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, 1200), 1).build())));
    /** Skup dla innych modow, opis w pl.wioska.Market. */
    @SuppressWarnings("rawtypes")
    static final net.neoforged.neoforge.capabilities.BlockCapability<java.util.function.Function, Void> SHOP_CAP =
            net.neoforged.neoforge.capabilities.BlockCapability.createVoid(ResourceLocation.fromNamespaceAndPath(ID, "sklep"), java.util.function.Function.class);
    public static final DeferredBlock<CityBlock> HOSPITAL = BLOCKS.register("szpital", () -> new CityBlock(stone(), CityBlock.Kind.HOSPITAL));
    public static final DeferredBlock<CityBlock> FIREHOUSE = BLOCKS.register("remiza", () -> new CityBlock(stone(), CityBlock.Kind.FIREHOUSE));
    public static final DeferredBlock<HydrantBlock> HYDRANT = BLOCKS.register("hydrant", () -> new HydrantBlock(metal()));
    public static final DeferredBlock<BlazeBlock> BLAZE = BLOCKS.register("pozar", () -> new BlazeBlock(BlockBehaviour.Properties.of().noCollission().instabreak().noOcclusion()
            .lightLevel(s -> 14).sound(SoundType.WOOL).noLootTable().replaceable()));
    public static final DeferredItem<ServiceItem> EXTINGUISHER = ITEMS.register("gasnica", () -> new ServiceItem(new Item.Properties().durability(60), true));
    public static final DeferredItem<ServiceItem> MEDKIT = ITEMS.register("apteczka", () -> new ServiceItem(new Item.Properties().stacksTo(16), false));
    public static final DeferredItem<GunItem> GUN = ITEMS.register("pistolet", () -> new GunItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> AMMO = ITEMS.register("naboj", () -> new Item(new Item.Properties()));

    /** Od 1 do 200 zl, w kolejnosci Money.VALUES. */
    public static final java.util.List<DeferredItem<Money>> MONEY = java.util.Arrays.stream(Money.VALUES)
            .mapToObj(v -> ITEMS.register("zl_" + v, () -> new Money(new Item.Properties(), v))).toList();
    public static final DeferredItem<ContractItem> CONTRACT = ITEMS.register("umowa", () -> new ContractItem(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<LogisticsWandItem> WAND = ITEMS.register("rozdzka", () -> new LogisticsWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PayWandItem> PAY_WAND = ITEMS.register("rozdzka_wyplat", () -> new PayWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<BuildingItem> POLICE_PLAN = ITEMS.register("plan_komisariatu", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.POLICE));
    public static final DeferredItem<BuildingItem> BANK_PLAN = ITEMS.register("plan_banku", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.BANK));
    public static final DeferredItem<BuildingItem> FIRE_PLAN = ITEMS.register("plan_strazy", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.FIRE));
    public static final DeferredItem<BuildingItem> HOSPITAL_PLAN = ITEMS.register("plan_szpitala", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.HOSPITAL));
    public static final DeferredItem<PoliceBadgeItem> HELMET = ITEMS.register("helm_strazaka", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.FIRETRUCK));
    public static final DeferredItem<PoliceBadgeItem> MEDIC_BAG = ITEMS.register("torba_ratownika", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.AMBULANCE));
    public static final DeferredItem<PoliceBadgeItem> BADGE = ITEMS.register("odznaka", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.POLICE));
    public static final DeferredItem<RollerItem> ROLLER = ITEMS.register("walec", () -> new RollerItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<LicenseItem> LICENSE = ITEMS.register("prawo_jazdy", () -> new LicenseItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<ScheduleItem> SCHEDULE = ITEMS.register("rozklad", () -> new ScheduleItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<VehicleItem> CAR_ITEM = vehicleItem("auto", Kind.CAR);
    public static final DeferredItem<VehicleItem> TRUCK_ITEM = vehicleItem("ciezarowka", Kind.TRUCK);
    public static final DeferredItem<VehicleItem> POLICE_ITEM = vehicleItem("radiowoz", Kind.POLICE);

    public static final DeferredItem<VehicleItem> VAN_ITEM = vehicleItem("furgonetka", Kind.VAN);
    public static final DeferredItem<VehicleItem> FIRETRUCK_ITEM = vehicleItem("woz_strazacki", Kind.FIRETRUCK);
    public static final DeferredItem<VehicleItem> AMBULANCE_ITEM = vehicleItem("karetka", Kind.AMBULANCE);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> FIRETRUCK = vehicle("woz_strazacki", Kind.FIRETRUCK, 2.4F, 2.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> AMBULANCE = vehicle("karetka", Kind.AMBULANCE, 2.2F, 2.3F);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EmergencyBlockEntity>> EMERGENCY_BE = BLOCK_ENTITIES.register("sluzby",
            () -> BlockEntityType.Builder.of(EmergencyBlockEntity::new, HOSPITAL.get(), FIREHOUSE.get()).build(null));
    public static final DeferredBlock<CityBlock> POST = BLOCKS.register("poczta", () -> new CityBlock(stone(), CityBlock.Kind.POST));
    public static final DeferredBlock<MailboxBlock> MAILBOX = BLOCKS.register("skrzynka_pocztowa", () -> new MailboxBlock(metal().randomTicks()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PostBlockEntity>> POST_BE = BLOCK_ENTITIES.register("poczta",
            () -> BlockEntityType.Builder.of(PostBlockEntity::new, POST.get()).build(null));
    public static final DeferredItem<LetterItem> LETTER = ITEMS.register("list", () -> new LetterItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PoliceBadgeItem> POSTMAN_BAG = ITEMS.register("torba_listonosza", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.MAIL));
    public static final DeferredItem<BuildingItem> POST_PLAN = ITEMS.register("plan_poczty", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.POST));
    public static final DeferredItem<VehicleItem> MAIL_VAN_ITEM = vehicleItem("auto_pocztowe", Kind.MAIL);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> MAIL_VAN = vehicle("auto_pocztowe", Kind.MAIL, 2.2F, 2.3F);
    public static final DeferredBlock<BusStopBlock> BUS_STOP = BLOCKS.register("przystanek_autobusowy", () -> new BusStopBlock(metal()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BusStopBlockEntity>> BUS_STOP_BE = BLOCK_ENTITIES.register("przystanek_autobusowy",
            () -> BlockEntityType.Builder.of(BusStopBlockEntity::new, BUS_STOP.get()).build(null));
    public static final DeferredItem<PoliceBadgeItem> BUS_CAP = ITEMS.register("czapka_kierowcy", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.BUS));
    public static final DeferredItem<VehicleItem> BUS_ITEM = vehicleItem("autobus", Kind.BUS);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> BUS = vehicle("autobus", Kind.BUS, 2.5F, 2.9F);
    public static final DeferredBlock<CityBlock> SCHOOL = BLOCKS.register("szkola", () -> new CityBlock(stone(), CityBlock.Kind.SCHOOL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SchoolBlockEntity>> SCHOOL_BE = BLOCK_ENTITIES.register("szkola",
            () -> BlockEntityType.Builder.of(SchoolBlockEntity::new, SCHOOL.get()).build(null));
    public static final DeferredItem<BuildingItem> SCHOOL_PLAN = ITEMS.register("plan_szkoly", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.SCHOOL));
    public static final DeferredBlock<CityBlock> RESTAURANT = BLOCKS.register("restauracja", () -> new CityBlock(stone(), CityBlock.Kind.RESTAURANT));
    public static final DeferredItem<BuildingItem> RESTAURANT_PLAN = ITEMS.register("plan_restauracji", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.RESTAURANT));
    /** W kolejnosci cen w Diners. */
    public static final java.util.List<DeferredItem<Item>> DISHES = java.util.List.of(dish("burger", 9), dish("pizza", 10), dish("pierogi", 8), dish("zupa_pomidorowa", 6), dish("frytki", 5), dish("lemoniada", 3));
    public static final DeferredBlock<CityBlock> TOWN_HALL = BLOCKS.register("urzad", () -> new CityBlock(stone(), CityBlock.Kind.TOWN_HALL));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TownHallBlockEntity>> TOWN_HALL_BE = BLOCK_ENTITIES.register("urzad",
            () -> BlockEntityType.Builder.of(TownHallBlockEntity::new, TOWN_HALL.get()).build(null));
    public static final DeferredItem<BuildingItem> TOWN_HALL_PLAN = ITEMS.register("plan_urzedu", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.TOWN_HALL));
    public static final DeferredBlock<CityBlock> COURT = BLOCKS.register("sad", () -> new CityBlock(stone(), CityBlock.Kind.COURT));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CourtBlockEntity>> COURT_BE = BLOCK_ENTITIES.register("sad",
            () -> BlockEntityType.Builder.of(CourtBlockEntity::new, COURT.get()).build(null));
    public static final DeferredItem<BuildingItem> COURT_PLAN = ITEMS.register("plan_sadu", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.COURT));
    public static final DeferredItem<Item> ID_CARD = ITEMS.register("dowod_osobisty", () -> new Item(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<Item> BANNER = ITEMS.register("transparent", () -> new Item(new Item.Properties().stacksTo(16)));
    public static final DeferredItem<RaceFlagItem> RACE_FLAG = ITEMS.register("flaga_wyscigu", () -> new RaceFlagItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<RoadWandItem> ROAD_WAND = ITEMS.register("rozdzka_drog", () -> new RoadWandItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<PhoneItem> PHONE = ITEMS.register("telefon", () -> new PhoneItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<GazetteItem> GAZETTE = ITEMS.register("gazeta", () -> new GazetteItem(new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<RampBlock> RAMP = BLOCKS.register("rampa", () -> new RampBlock(stone().noOcclusion()));
    public static final DeferredItem<RampItem> RAMP_ITEM = ITEMS.register("rampa_droga", () -> new RampItem(new Item.Properties()));
    public static final DeferredBlock<HelipadBlock> HELIPAD = BLOCKS.register("ladowisko", () -> new HelipadBlock(stone().lightLevel(s -> 8)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<HelipadBlockEntity>> HELIPAD_BE = BLOCK_ENTITIES.register("ladowisko",
            () -> BlockEntityType.Builder.of(HelipadBlockEntity::new, HELIPAD.get()).build(null));
    public static final DeferredItem<PoliceBadgeItem> PILOT_HELMET = ITEMS.register("helm_pilota", () -> new PoliceBadgeItem(new Item.Properties().stacksTo(16), Kind.FIRE_HELI));
    public static final DeferredItem<BuildingItem> AIRPORT_PLAN = ITEMS.register("plan_lotniska", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.AIRPORT));
    public static final DeferredItem<VehicleItem> PLANE_ITEM = vehicleItem("samolot", Kind.PLANE);
    public static final DeferredItem<VehicleItem> HELI_ITEM = vehicleItem("helikopter", Kind.HELI);
    public static final DeferredItem<VehicleItem> FIRE_HELI_ITEM = vehicleItem("helikopter_gasniczy", Kind.FIRE_HELI);
    public static final DeferredItem<VehicleItem> MED_HELI_ITEM = vehicleItem("helikopter_ratunkowy", Kind.MED_HELI);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> PLANE = vehicle("samolot", Kind.PLANE, 2.6F, 2.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> HELI = vehicle("helikopter", Kind.HELI, 2.4F, 3.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> FIRE_HELI = vehicle("helikopter_gasniczy", Kind.FIRE_HELI, 2.4F, 3.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> MED_HELI = vehicle("helikopter_ratunkowy", Kind.MED_HELI, 2.4F, 3.2F);
    public static final DeferredItem<BuildingItem> FUEL_PLAN = ITEMS.register("plan_stacji_paliw", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.FUEL));
    public static final DeferredItem<BuildingItem> SHOP_PLAN = ITEMS.register("plan_ropuszki", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.SHOP));
    public static final DeferredItem<VehicleItem> CARGO_HELI_ITEM = vehicleItem("helikopter_transportowy", Kind.CARGO_HELI);
    public static final DeferredItem<VehicleItem> BANK_HELI_ITEM = vehicleItem("helikopter_bankowy", Kind.BANK_HELI);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> CARGO_HELI = vehicle("helikopter_transportowy", Kind.CARGO_HELI, 2.4F, 3.2F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> BANK_HELI = vehicle("helikopter_bankowy", Kind.BANK_HELI, 2.4F, 3.2F);
    public static final DeferredBlock<TransferBlock> TRANSFER = BLOCKS.register("przeladunek", () -> new TransferBlock(stone()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TransferBlockEntity>> TRANSFER_BE = BLOCK_ENTITIES.register("przeladunek",
            () -> BlockEntityType.Builder.of(TransferBlockEntity::new, TRANSFER.get()).build(null));
    public static final DeferredItem<BuildingItem> TRANSFER_PLAN = ITEMS.register("plan_przeladunku", () -> new BuildingItem(new Item.Properties().stacksTo(16), Building.TRANSFER));
    public static final DeferredItem<VehicleItem> SPORT_ITEM = vehicleItem("auto_sportowe", Kind.SPORT);
    public static final DeferredItem<VehicleItem> SUV_ITEM = vehicleItem("auto_terenowe", Kind.SUV);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> SPORT = vehicle("auto_sportowe", Kind.SPORT, 2.0F, 1.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> SUV = vehicle("auto_terenowe", Kind.SUV, 2.1F, 2.0F);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DeviceBlockEntity>> DEVICE_BE = BLOCK_ENTITIES.register("ochrona",
            () -> BlockEntityType.Builder.of(DeviceBlockEntity::new, PANEL.get(), CAMERA.get(), LASER.get(), SIREN.get(), READER.get(), DETECTOR.get(), LOCKER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BoardBlockEntity>> BOARD_BE = BLOCK_ENTITIES.register("szyld",
            () -> BlockEntityType.Builder.of(BoardBlockEntity::new, CITY_BOARD.get(), BOARD.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ShopBlockEntity>> SHOP_BE = BLOCK_ENTITIES.register("sklep",
            () -> BlockEntityType.Builder.of(ShopBlockEntity::new, SHOP.get(), DEALER.get(), GARAGE.get(), RESTAURANT.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> VAN = vehicle("furgonetka", Kind.VAN, 2.2F, 2.3F);
    public static final DeferredHolder<EntityType<?>, EntityType<Staff>> STAFF = ENTITIES.register("pracownik",
            () -> EntityType.Builder.of(Staff::new, MobCategory.MISC).sized(0.6F, 1.95F).eyeHeight(1.62F).clientTrackingRange(10).build("pracownik"));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<VaultBlockEntity>> VAULT_BE = BLOCK_ENTITIES.register("skarbiec",
            () -> BlockEntityType.Builder.of(VaultBlockEntity::new, VAULT.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StationBlockEntity>> STATION_BE = BLOCK_ENTITIES.register("komisariat",
            () -> BlockEntityType.Builder.of(StationBlockEntity::new, STATION.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PressBlockEntity>> PRESS_BE = BLOCK_ENTITIES.register("prasa",
            () -> BlockEntityType.Builder.of(PressBlockEntity::new, PRESS.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> CAR = vehicle("auto", Kind.CAR, 2.0F, 1.6F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> TRUCK = vehicle("ciezarowka", Kind.TRUCK, 2.4F, 2.9F);
    public static final DeferredHolder<EntityType<?>, EntityType<Vehicle>> POLICE = vehicle("radiowoz", Kind.POLICE, 2.0F, 1.6F);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TollBlockEntity>> TOLL_BE = BLOCK_ENTITIES.register("bramka",
            () -> BlockEntityType.Builder.of(TollBlockEntity::new, TOLL.get()).build(null));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<StopBlockEntity>> STOP_BE = BLOCK_ENTITIES.register("przystanek",
            () -> BlockEntityType.Builder.of(StopBlockEntity::new, STOP.get()).build(null));

    static {
        for (DeferredBlock<?> b : new DeferredBlock<?>[] {ASPHALT, LINE, BARRIER, TOLL, GARAGE_DOOR, SIGN, LIGHT, SIGN_STOP, SIGN_YIELD, SIGN_NO_ENTRY, SIGN_CROSSING, SIGN_ONE_WAY, SIGN_FIRE, SIGN_CHILDREN, SIGN_ROUNDABOUT, SIGN_WORKS, SIGN_DEAD_END, SIGN_PARKING, ALARM_LIGHT, ZEBRA, STOP, FUEL, COUNTER, VAULT, PRESS, STATION, SHOP, DEALER, GARAGE, CITY_BOARD, BOARD,
                HOSPITAL, FIREHOUSE, POST, MAILBOX, BUS_STOP, SCHOOL, RESTAURANT, TOWN_HALL, COURT, RAMP, HELIPAD, TRANSFER, HYDRANT, PANEL, CAMERA, LASER, SIREN, READER, DETECTOR, LOCKER, SPIKES}) ITEMS.registerSimpleBlockItem(b);
        Tabs.init();
    }

    public Drogi(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        ENTITIES.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        TABS.register(modBus);
        modBus.addListener(BoardPayload::register);
        modBus.addListener(PanelAction::register);
        modBus.addListener(LetterPayload::register);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent e) -> e.put(STAFF.get(), Staff.attributes().build()));
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity(
                net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.BLOCK, PRESS_BE.get(), (be, side) -> new net.neoforged.neoforge.items.wrapper.InvWrapper(be)));
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity(SHOP_CAP, SHOP_BE.get(),
                (be, none) -> (java.util.function.Function<Object, Object>) be::trade));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.RegisterCommandsEvent e) -> {
            Bank.register(e.getDispatcher());
            Incidents.register(e.getDispatcher());
            Robbery.register(e.getDispatcher());
            Race.register(e.getDispatcher());
            TownHallBlockEntity.register(e.getDispatcher());
            Court.register(e.getDispatcher());
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> ContractItem.click(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> PayWandItem.click(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> SaleWandItem.click(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> LetterItem.click(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.RightClickBlock e) -> HoldUp.click(e));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.LevelTickEvent.Post e) -> {
            if (!(e.getLevel() instanceof net.minecraft.server.level.ServerLevel l)) return;
            HoldUp.tick(l);
            Race.tick(l);
            if (l.getGameTime() % 20 != 0) return;
            SaleData.get(l).tick(l);
            Robbery.tick(l);
            Court.tick(l);
            if (l.dimension() == net.minecraft.world.level.Level.OVERWORLD) MailData.get(l).tick(l);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> LicenseItem.pick(e));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, (PlayerInteractEvent.EntityInteract e) -> PoliceBadgeItem.click(e));
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickBlock e) -> Payroll.opened(e));
    }

    private static BlockBehaviour.Properties stone() {
        return BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties device() {
        return metal().lightLevel(s -> s.getValue(SecurityBlock.ACTIVE) ? 7 : 0);
    }

    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.of().strength(1.5F, 6.0F).sound(SoundType.METAL).noOcclusion();
    }

    private static DeferredItem<Item> dish(String name, int food) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().food(new net.minecraft.world.food.FoodProperties.Builder().nutrition(food).saturationModifier(0.8F).build())));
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
