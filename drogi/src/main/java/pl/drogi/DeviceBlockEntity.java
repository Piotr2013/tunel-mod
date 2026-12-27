package pl.drogi;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** Jedno urzadzenie ochrony. Panel pamieta stan, reszta pyta najblizszy panel. */
public class DeviceBlockEntity extends BaseContainerBlockEntity {
    static final int RANGE = 32;
    static final int ALARM = 600;
    public static final int BEAM = 10;
    private static final int LOG = 6;

    @Nullable UUID owner;
    /** Panel: kod kart, uzbrojenie, blokada, alarm i dziennik. */
    UUID code = UUID.randomUUID();
    boolean armed;
    boolean locked;
    int alarm;
    final List<String> log = new ArrayList<>();
    private NonNullList<ItemStack> items = NonNullList.withSize(27, ItemStack.EMPTY);
    @Nullable private BlockPos link;
    private int ticks;
    private int open;
    private int wrong;
    String sees = "";

    public DeviceBlockEntity(BlockPos p, BlockState s) {
        super(Drogi.DEVICE_BE.get(), p, s);
        ticks = Math.floorMod(p.hashCode(), 100);
    }

    public SecurityBlock.Kind kind() {
        return ((SecurityBlock) getBlockState().getBlock()).kind;
    }

    private Direction facing() {
        return getBlockState().getValue(SecurityBlock.FACING);
    }

    /** Najblizszy panel w zasiegu, dla panelu on sam. */
    @Nullable
    DeviceBlockEntity panel() {
        if (kind() == SecurityBlock.Kind.PANEL) return this;
        if (link != null && level.getBlockEntity(link) instanceof DeviceBlockEntity d && d.kind() == SecurityBlock.Kind.PANEL && ticks % 100 != 0) return d;
        link = null;
        for (DeviceBlockEntity d : Places.all(level, worldPosition, RANGE, DeviceBlockEntity.class)) {
            if (d.kind() == SecurityBlock.Kind.PANEL) {
                link = d.worldPosition;
                return d;
            }
        }
        return null;
    }

    boolean allowed(Player p) {
        if (p.getUUID().equals(owner)) return true;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) if (code.equals(CardItem.code(p.getInventory().getItem(i)))) return true;
        return false;
    }

    // ---- praca ----

    void serverTick() {
        ticks++;
        SecurityBlock.Kind k = kind();
        if (k == SecurityBlock.Kind.PANEL) {
            if (alarm > 0 && --alarm == 0) {
                locked = false;
                note("Koniec alarmu, drzwi odblokowane");
            }
            SecurityBlock.setActive(level, worldPosition, alarm > 0);
            return;
        }
        if (k == SecurityBlock.Kind.LOCKER) return;
        if (k == SecurityBlock.Kind.READER) {
            if (open > 0 && --open == 0) SecurityBlock.setActive(level, worldPosition, false);
            return;
        }
        DeviceBlockEntity panel = ticks % 5 == 0 || k == SecurityBlock.Kind.SIREN ? panel() : null;
        if (k == SecurityBlock.Kind.SIREN) {
            boolean on = panel != null && panel.alarm > 0;
            SecurityBlock.setActive(level, worldPosition, on && ticks / 10 % 2 == 0);
            if (on && ticks % 20 == 0) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 3, ticks % 40 == 0 ? 0.6F : 0.9F);
            return;
        }
        if (ticks % 5 != 0) return;
        boolean on = panel != null && panel.armed;
        if (k != SecurityBlock.Kind.DETECTOR) SecurityBlock.setActive(level, worldPosition, on);
        switch (k) {
            case LASER -> {
                if (!on) return;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, beam(level, worldPosition, facing()))) {
                    if (stranger(panel, e)) panel.trigger("Laser przecięty: " + e.getName().getString());
                }
            }
            case CAMERA -> {
                List<String> names = new ArrayList<>();
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(worldPosition).inflate(14), this::visible)) {
                    if (!(e instanceof Player) && !(e instanceof Staff)) continue;
                    names.add(e.getName().getString());
                    if (on && stranger(panel, e)) panel.trigger("Kamera widzi: " + e.getName().getString());
                }
                sees = names.isEmpty() ? "pusto" : String.join(", ", names.subList(0, Math.min(3, names.size()))) + (names.size() > 3 ? " +" + (names.size() - 3) : "");
            }
            case DETECTOR -> {
                boolean gun = false;
                for (Player p : level.getEntitiesOfClass(Player.class, new AABB(worldPosition).setMaxY(worldPosition.getY() + 2))) {
                    if (!p.getInventory().contains(s -> s.getItem() instanceof GunItem)) continue;
                    gun = true;
                    if (panel != null && panel.armed && !panel.allowed(p)) panel.trigger("Broń przy wejściu: " + p.getName().getString());
                }
                if (gun && !getBlockState().getValue(SecurityBlock.ACTIVE)) level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1, 2);
                SecurityBlock.setActive(level, worldPosition, gun);
            }
            default -> { }
        }
    }

    /** Gracz bez karty albo zlodziej. Pracownicy i mieszkancy sa u siebie. */
    private static boolean stranger(DeviceBlockEntity panel, LivingEntity e) {
        return e instanceof Player p && !p.isSpectator() && !panel.allowed(p) || e instanceof Staff s && s.role() == Staff.Role.THIEF;
    }

    private boolean visible(LivingEntity e) {
        Vec3 from = lens(worldPosition, facing()), to = e.getEyePosition(), d = to.subtract(from);
        Vec3 f = Vec3.atLowerCornerOf(facing().getNormal());
        return new Vec3(d.x, 0, d.z).normalize().dot(f) > 0.5
                && level.clip(new ClipContext(from, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, e)).getType() == HitResult.Type.MISS;
    }

    public static Vec3 lens(BlockPos p, Direction d) {
        return p.getCenter().add(d.getStepX() * 0.3, 0.05, d.getStepZ() * 0.3);
    }

    /** Promien lasera do pierwszej sciany. */
    public static AABB beam(BlockGetter level, BlockPos p, Direction d) {
        int n = 0;
        while (n < BEAM && level.getBlockState(p.relative(d, n + 1)).getCollisionShape(level, p.relative(d, n + 1)).isEmpty()) n++;
        Vec3 a = p.getCenter().subtract(d.getStepX() * 0.25, 0, d.getStepZ() * 0.25), b = p.getCenter().add(d.getStepX() * (n + 0.5), 0, d.getStepZ() * (n + 0.5));
        return new AABB(a, b).inflate(0.03);
    }

    void trigger(String what) {
        if (alarm > ALARM - 100) return;
        boolean fresh = alarm == 0;
        alarm = ALARM;
        locked = true;
        if (fresh) {
            note(what);
            Robbery.alarm(level, worldPosition, what);
        }
        setChanged();
    }

    void note(String text) {
        long t = (level.getDayTime() + 6000) % 24000;
        log.addFirst(String.format("%d:%02d ", t / 1000, t % 1000 * 60 / 1000) + text);
        while (log.size() > LOG) log.removeLast();
        setChanged();
    }

    // ---- gracz ----

    void use(Player p) {
        DeviceBlockEntity panel = panel();
        switch (kind()) {
            case PANEL -> {
                if (owner == null) owner = p.getUUID();
                ItemStack held = p.getMainHandItem();
                if (!allowed(p)) {
                    denied(p, "Brak dostępu do panelu.");
                } else if (held.getItem() instanceof CardItem && !code.equals(CardItem.code(held))) {
                    CardItem.register(held, code);
                    Drogi.say(p, "§aKarta zarejestrowana. §fOtwiera teraz wszystkie czytniki tego panelu.");
                } else if (p instanceof ServerPlayer sp) PacketDistributor.sendToPlayer(sp, new PanelState(worldPosition, true, state()));
            }
            case READER -> swipe(p);
            case LOCKER -> {
                if (panel != null ? panel.allowed(p) : owner == null || p.getUUID().equals(owner)) p.openMenu(this);
                else denied(p, "Szafka z dowodami jest zamknięta. Potrzebna karta dostępu.");
            }
            case CAMERA -> Drogi.say(p, panel == null ? "§eKamera nie widzi panelu ochrony w promieniu " + RANGE + " bloków." : "Kamera widzi: " + sees + ". Podgląd jest w panelu ochrony.");
            default -> Drogi.say(p, kind().label + (panel == null ? ": §ebrak panelu ochrony w promieniu " + RANGE + " bloków." : panel.armed ? ": §auzbrojony." : ": nieuzbrojony. Włącz ochronę w panelu."));
        }
    }

    boolean swipe(Player p) {
        DeviceBlockEntity panel = panel();
        if (panel == null) {
            Drogi.say(p, "§eCzytnik nie widzi panelu ochrony w promieniu " + RANGE + " bloków.");
            return false;
        }
        if (panel.allowed(p) && (!panel.locked || p.getUUID().equals(panel.owner))) {
            wrong = 0;
            open = 60;
            SecurityBlock.setActive(level, worldPosition, true);
            level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 0.7F, 1.6F);
            return true;
        }
        denied(p, panel.locked ? "Blokada! Drzwi otworzy tylko właściciel." : "Brak dostępu. Potrzebna karta.");
        if (!panel.locked && ++wrong >= 3 && panel.armed) {
            wrong = 0;
            panel.trigger("Próba włamania: " + p.getName().getString());
        }
        return false;
    }

    private void denied(Player p, String text) {
        level.playSound(null, worldPosition, SoundEvents.NOTE_BLOCK_BASS.value(), SoundSource.BLOCKS, 1, 0.5F);
        Drogi.say(p, "§c" + text);
    }

    /** Dane do okna panelu. */
    CompoundTag state() {
        CompoundTag t = new CompoundTag();
        t.putBoolean("uzbrojony", armed);
        t.putBoolean("blokada", locked);
        t.putInt("alarm", alarm);
        ListTag devices = new ListTag();
        int[] n = new int[SecurityBlock.Kind.values().length];
        for (DeviceBlockEntity d : Places.all(level, worldPosition, RANGE, DeviceBlockEntity.class)) {
            if (d == this || d.panel() != this) continue;
            CompoundTag x = new CompoundTag();
            x.putLong("gdzie", d.worldPosition.asLong());
            x.putInt("co", d.kind().ordinal());
            x.putString("nazwa", d.kind().label + " " + ++n[d.kind().ordinal()]);
            x.putString("stan", switch (d.kind()) {
                case CAMERA -> "widzi: " + d.sees;
                case READER -> locked ? "zablokowany" : d.open > 0 ? "otwarty" : "zamknięty";
                case SIREN -> alarm > 0 ? "WYJE" : "cisza";
                case LOCKER -> d.isEmpty() ? "pusta" : "są dowody";
                default -> armed ? "uzbrojony" : "wyłączony";
            });
            devices.add(x);
        }
        for (VaultBlockEntity v : Places.all(level, worldPosition, RANGE, VaultBlockEntity.class)) {
            CompoundTag x = new CompoundTag();
            x.putInt("co", -1);
            x.putString("nazwa", "Skarbiec");
            x.putString("stan", v.cash + " zł" + (v.alarm > 0 ? ", NAPAD!" : ""));
            devices.add(x);
        }
        t.put("urzadzenia", devices);
        ListTag lines = new ListTag();
        log.forEach(l -> lines.add(StringTag.valueOf(l)));
        t.put("dziennik", lines);
        return t;
    }

    void action(Player p, PanelAction.Type a) {
        String who = p.getName().getString();
        switch (a) {
            case ARM -> {
                armed = !armed;
                note((armed ? "Uzbroił: " : "Rozbroił: ") + who);
            }
            case LOCK -> {
                locked = !locked;
                note((locked ? "Zablokował drzwi: " : "Odblokował drzwi: ") + who);
            }
            case ALARM -> {
                if (alarm > 0) {
                    alarm = 0;
                    locked = false;
                    note("Wyłączył alarm: " + who);
                } else trigger("Alarm ręczny: " + who);
            }
            case CARD -> {
                net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, CardItem.of(code));
                note("Nowa karta: " + who);
            }
            case REFRESH -> { }
        }
    }

    // ---- zapis i szafka ----

    @Override
    protected void saveAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.saveAdditional(t, r);
        if (owner != null) t.putUUID("wlasciciel", owner);
        t.putUUID("kod", code);
        t.putBoolean("uzbrojony", armed);
        t.putBoolean("blokada", locked);
        t.putInt("alarm", alarm);
        ListTag lines = new ListTag();
        log.forEach(l -> lines.add(StringTag.valueOf(l)));
        t.put("dziennik", lines);
        ContainerHelper.saveAllItems(t, items, r);
    }

    @Override
    protected void loadAdditional(CompoundTag t, HolderLookup.Provider r) {
        super.loadAdditional(t, r);
        owner = t.hasUUID("wlasciciel") ? t.getUUID("wlasciciel") : null;
        if (t.hasUUID("kod")) code = t.getUUID("kod");
        armed = t.getBoolean("uzbrojony");
        locked = t.getBoolean("blokada");
        alarm = t.getInt("alarm");
        log.clear();
        t.getList("dziennik", Tag.TAG_STRING).forEach(x -> log.add(x.getAsString()));
        items = NonNullList.withSize(27, ItemStack.EMPTY);
        ContainerHelper.loadAllItems(t, items, r);
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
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
        return ChestMenu.threeRows(id, inv, this);
    }

    @Override
    public int getContainerSize() {
        return 27;
    }

    /** Lejki nie wyciagna dowodow. */
    @Override
    public boolean canTakeItem(net.minecraft.world.Container to, int slot, ItemStack s) {
        return false;
    }

    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        return kind() == SecurityBlock.Kind.LOCKER;
    }
}
