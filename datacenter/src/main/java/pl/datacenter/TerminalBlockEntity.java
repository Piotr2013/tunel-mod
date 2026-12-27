package pl.datacenter;

import java.util.HashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** Zbiera moc serwerow i zamienia wykonane zlecenia na szmaragdy. */
public class TerminalBlockEntity extends BaseContainerBlockEntity implements Machine {
    static final int RANGE = 16;
    /** Jeden serwer robi 20 punktow na sekunde, czyli zlecenie w 2 minuty. */
    static final int JOB = 2400;
    private static final String[] JOBS = {"Trenuje model do rozpoznawania creeperów", "Generuje obrazki kotów", "Odpowiada na pytania villagerów",
            "Tłumaczy język endermanów", "Planuje trasy ciężarówek", "Przewiduje pogodę", "Pisze żarty o zombie", "Szuka diamentów na mapach"};

    private NonNullList<ItemStack> items = NonNullList.withSize(9, ItemStack.EMPTY);
    private final Map<BlockPos, Long> racks = new HashMap<>();
    int progress;
    int done;
    /** Zlecenie gracza ma pierwszenstwo przed zarabianiem. */
    @Nullable Order order;
    int left;
    private String topic = "";
    @Nullable private java.util.UUID client;
    private String clientName = "";

    private record Reply(java.util.UUID to, String text, long at) {}

    private final java.util.List<Reply> replies = new java.util.ArrayList<>();

    public TerminalBlockEntity(BlockPos p, BlockState s) {
        super(DataCenter.TERMINAL_BE.get(), p, s);
    }

    @Nullable
    static BlockPos nearest(Level level, BlockPos at) {
        BlockPos best = null;
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-RANGE, -8, -RANGE), at.offset(RANGE, 8, RANGE))) {
            if (level.isLoaded(p) && level.getBlockState(p).is(DataCenter.TERMINAL.get()) && (best == null || p.distSqr(at) < best.distSqr(at))) best = p.immutable();
        }
        return best;
    }

    void compute(BlockPos rack, int points) {
        racks.put(rack.immutable(), level.getGameTime());
        if (order != null) left -= points;
        else progress += points;
        setChanged();
    }

    /** Zlotowka z moda Drogi, a bez niego szmaragd. */
    static net.minecraft.world.item.Item coin() {
        return net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("drogi", "zl_1")).orElse(Items.EMERALD);
    }

    int online() {
        racks.values().removeIf(t -> level.getGameTime() - t > 40);
        return racks.size();
    }

    @Override
    public void serverTick() {
        if (level.getGameTime() % 20 == 0) MachineBlock.setStatus(this, online() > 0 ? Status.ON : Status.OFF);
        for (var it = replies.iterator(); it.hasNext(); ) {
            Reply r = it.next();
            if (level.getGameTime() < r.at) continue;
            it.remove();
            Player p = level.getPlayerByUUID(r.to);
            if (p != null) talk(p, r.text);
        }
        if (order != null && left <= 0) deliver();
        if (progress < JOB) return;
        ItemStack left = HopperBlockEntity.addItem(null, this, new ItemStack(coin()), null);
        if (!left.isEmpty()) {
            progress = JOB; // kasa pelna, czeka na odbior
            return;
        }
        progress -= JOB;
        done++;
        level.playSound(null, worldPosition, SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.2F);
    }

    /** Terminal w promieniu 64 blokow, najlepiej taki z dzialajacymi serwerami. */
    @Nullable
    static TerminalBlockEntity around(Level level, BlockPos at) {
        TerminalBlockEntity best = null;
        for (int x = -5; x <= 5; x++) for (int z = -5; z <= 5; z++) {
            var c = level.getChunkSource().getChunkNow((at.getX() >> 4) + x, (at.getZ() >> 4) + z);
            if (c == null) continue;
            for (var be : c.getBlockEntities().values()) {
                if (!(be instanceof TerminalBlockEntity t) || !t.getBlockPos().closerThan(at, 64)) continue;
                if (best == null || t.online() > 0 && best.online() == 0
                        || t.online() > 0 == best.online() > 0 && t.getBlockPos().distSqr(at) < best.getBlockPos().distSqr(at)) best = t;
            }
        }
        return best;
    }

    static void talk(Player p, String text) {
        p.sendSystemMessage(Component.literal("§b[AI] §f" + text));
    }

    /** Pamiec rozmow, wspolna dla terminali, do wylaczenia serwera. */
    private static final Map<java.util.UUID, Ai.Memory> MEMORY = new HashMap<>();

    private static Ai.Memory memory(Player p) {
        return MEMORY.computeIfAbsent(p.getUUID(), x -> new Ai.Memory());
    }

    /** Odpowiedzi z prawdziwych danych ze swiata. */
    @Nullable
    String live(Player p, String q) {
        if (Ai.recipe(q)) {
            net.minecraft.world.item.Item i = Recipes.find(q.replaceAll("jak|sie|zrobic|zrobie|robi|wytworzyc|stworzyc|przepis|receptura|craftowac|scraftowac|z czego|jest| na ", " "));
            return i == null ? "Nie wiem, o jaki przedmiot chodzi. Napisz np. /ai jak zrobić piec" : Recipes.explain(level, i);
        }
        if (q.matches(".*(raport|status|stan serwer|jak serwery).*")) return report();
        if (q.matches(".*(ktora godzina|jaka godzina|kiedy noc|kiedy dzien|ile do nocy).*")) {
            long t = (level.getDayTime() + 6000) % 24000;
            long night = Math.floorMod(12500 - level.getDayTime() % 24000, 24000L);
            return "Jest " + t / 1000 + ":" + String.format("%02d", t % 1000 * 60 / 1000) + " czasu gry. Noc za około " + night / 1200 + " min.";
        }
        if (q.matches(".*(gdzie jestem|wspolrzedne|koordynaty|pozycja).*")) return "Jesteś na X " + p.getBlockX() + ", Y " + p.getBlockY() + ", Z " + p.getBlockZ() + ".";
        if (q.matches(".*(kto gra|kto jest online|ilu graczy|kto jest na serwerze).*") && level.getServer() != null) {
            var all = level.getServer().getPlayerList().getPlayers().stream().map(x -> x.getName().getString()).toList();
            return "Teraz grają (" + all.size() + "): " + String.join(", ", all) + ".";
        }
        if (q.matches(".*(ile mam (pieniedzy|kasy|zl)).*")) return "Masz przy sobie " + Wages.count(p.getInventory()) + (coin() == Items.EMERALD ? " szmaragdów." : " zł. O konto w banku zapytaj w okienku.");
        if (q.matches(".*(co trzymam|co mam w rece|co to jest).*") && !p.getMainHandItem().isEmpty()) return "Trzymasz: " + Recipes.name(p.getMainHandItem().getItem()) + " x" + p.getMainHandItem().getCount() + ".";
        return null;
    }

    private String report() {
        int hot = 0, broken = 0, dry = 0, all = 0;
        for (BlockPos b : BlockPos.betweenClosed(worldPosition.offset(-RANGE, -8, -RANGE), worldPosition.offset(RANGE, 8, RANGE))) {
            if (!level.getBlockState(b).is(DataCenter.RACK.get()) || !(level.getBlockEntity(b) instanceof RackBlockEntity r)) continue;
            all++;
            hot = Math.max(hot, r.temp);
            if (r.broken) broken++;
            if (r.water.isEmpty()) dry++;
        }
        return "Serwery: " + online() + " z " + all + " działa. Najcieplejszy ma " + hot + "°C." + (broken > 0 ? " §cZepsute: " + broken + ", potrzebny technik!§f" : "")
                + (dry > 0 ? " §eBez wody: " + dry + ".§f" : "") + (broken + dry == 0 && all > 0 ? " §aWszystko w porządku.§f" : "") + " Zlecenia zrobione: " + done + ".";
    }

    void ask(Player p, String question) {
        String plain = Ai.plain(question);
        Ai.Memory me = memory(p);
        if (plain.matches("(jeszcze (raz|jeden|jedno|jedna)|kolejn\\w*|nastepn\\w*|powtorz)\\W*") && !me.last.isEmpty()) question = me.last;
        else me.last = question;
        p.sendSystemMessage(Component.literal("§7[" + p.getName().getString() + "] " + question));
        int n = online();
        if (n == 0) {
            talk(p, "§7Zzz... Serwery nie działają. Sprawdź prąd, wodę i awarie.");
            return;
        }
        Order o = Ai.order(question);
        if (o != null) {
            request(p, o, question);
            return;
        }
        String text = live(p, Ai.plain(question));
        if (text == null) text = Ai.answer(question, memory(p), level.random);
        progress = Math.max(0, progress - 40); // myslenie tez kosztuje moc
        p.displayClientMessage(Component.literal("§bAI myśli..."), true);
        replies.add(new Reply(p.getUUID(), text, level.getGameTime() + Math.max(10, 60 / n)));
    }

    void request(Player p, Order o, String topic) {
        if (online() == 0) talk(p, "§7Zzz... Serwery nie działają. Sprawdź prąd, wodę i awarie.");
        else if (order != null) talk(p, "Chwila, kończę jeszcze: " + order.label + " dla " + clientName + ".");
        else {
            order = o;
            left = o.cost;
            this.topic = topic;
            client = p.getUUID();
            clientName = p.getName().getString();
            setChanged();
            talk(p, "Przyjęte: " + o.label + ". Zajmie mi to około " + Math.max(1, o.cost / 20 / online()) + " s.");
        }
    }

    private void deliver() {
        Order o = order;
        order = null;
        left = 0;
        Player p = client == null ? null : level.getPlayerByUUID(client);
        Order.Result r = o.finish((net.minecraft.server.level.ServerLevel) level, p == null ? worldPosition : p.blockPosition(), clientName, topic);
        if (p != null) talk(p, r.text());
        if (!r.item().isEmpty()) {
            if (p != null) ItemHandlerHelper.giveItemToPlayer(p, r.item());
            else {
                ItemStack rest = HopperBlockEntity.addItem(null, this, r.item(), null); // klient wyszedl, praca czeka w terminalu
                if (!rest.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, worldPosition.above(), rest);
            }
        }
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.8F, 1.5F);
        setChanged();
    }

    @Override
    public void clicked(Player p) {
        int n = online();
        DataCenter.say(p, "Serwery online: " + (n == 0 ? "§c0" : "§a" + n) + "§f | zlecenie " + (done + 1) + ": " + progress * 100 / JOB + "%");
        DataCenter.say(p, n == 0 ? "§7AI śpi. Sprawdź prąd, wodę i awarie serwerów." : "§b" + JOBS[done % JOBS.length] + "...");
        int gems = Wages.count(this);
        for (int i = 0; i < items.size(); i++) {
            ItemStack s = removeItemNoUpdate(i);
            if (!s.isEmpty()) ItemHandlerHelper.giveItemToPlayer(p, s);
        }
        if (gems > 0) DataCenter.say(p, "§aZarobek AI: " + gems + (coin() == Items.EMERALD ? " szmaragdów." : " zł."));
        setChanged();
        p.openMenu(new net.minecraft.world.SimpleMenuProvider((id, inv, pl) -> new OrderMenu(id, inv, this), getDefaultName()));
    }

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        ContainerHelper.saveAllItems(t, items, r);
        t.putInt("postep", progress);
        t.putInt("zlecenia", done);
        if (order == null) return;
        t.putString("zlecenie", order.name());
        t.putInt("zostalo", left);
        t.putString("temat", topic);
        t.putString("klient_nazwa", clientName);
        if (client != null) t.putUUID("klient", client);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        items = NonNullList.withSize(9, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
        progress = t.getInt("postep");
        done = t.getInt("zlecenia");
        order = null;
        for (Order o : Order.values()) if (o.name().equals(t.getString("zlecenie"))) order = o;
        left = t.getInt("zostalo");
        topic = t.getString("temat");
        clientName = t.getString("klient_nazwa");
        client = t.hasUUID("klient") ? t.getUUID("klient") : null;
    }

    @Override
    protected Component getDefaultName() {
        return Component.translatable("block.datacenter.terminal_ai");
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> l) {
        items = l;
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inv) {
        return new ChestMenu(MenuType.GENERIC_9x1, id, inv, this, 1);
    }

    @Override
    public int getContainerSize() {
        return 9;
    }
}
