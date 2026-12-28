package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/** Wszystkie listy na serwerze: w drodze, pisane i czekajace w skrzynkach. */
class MailData extends SavedData {
    static final int STAMP = 2;
    /** Gdy nie ma auta pocztowego, list i tak dojdzie po 5 minutach. */
    static final int SLOW = 6000;
    private static final String MOOD = "drogi_humor";
    static final int WRITING = 0, POSTED = 1, IN_VAN = 2;

    static final class Mail {
        UUID from, to;
        String fromName = "", toName = "", text = "";
        ItemStack gift = ItemStack.EMPTY;
        /** Adresat jest graczem. */
        boolean player;
        int stage;
        long due;
        @Nullable UUID van;

        private CompoundTag save(HolderLookup.Provider r) {
            CompoundTag t = new CompoundTag();
            t.putUUID("od", from);
            t.putUUID("do", to);
            t.putString("od_kto", fromName);
            t.putString("do_kto", toName);
            t.putString("tekst", text);
            t.put("prezent", gift.saveOptional(r));
            t.putBoolean("gracz", player);
            t.putInt("etap", stage);
            t.putLong("termin", due);
            if (van != null) t.putUUID("auto", van);
            return t;
        }

        private static Mail load(CompoundTag t, HolderLookup.Provider r) {
            Mail m = new Mail();
            m.from = t.getUUID("od");
            m.to = t.getUUID("do");
            m.fromName = t.getString("od_kto");
            m.toName = t.getString("do_kto");
            m.text = t.getString("tekst");
            m.gift = ItemStack.parseOptional(r, t.getCompound("prezent"));
            m.player = t.getBoolean("gracz");
            m.stage = t.getInt("etap");
            m.due = t.getLong("termin");
            m.van = t.hasUUID("auto") ? t.getUUID("auto") : null;
            return m;
        }
    }

    final List<Mail> moving = new ArrayList<>();
    private final Map<UUID, List<Mail>> inbox = new HashMap<>();
    /** Skrzynki graczy, tylko w zwyklym swiecie. */
    final Map<UUID, BlockPos> boxes = new HashMap<>();
    /** Kto idzie w odwiedziny i jak dlugo jeszcze probuje. */
    private final Map<UUID, Visit> visits = new HashMap<>();

    private static final class Visit {
        final UUID host;
        int left = 40;

        Visit(UUID host) {
            this.host = host;
        }
    }

    static MailData get(Level level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(MailData::new, MailData::load), "drogi_poczta");
    }

    private static MailData load(CompoundTag t, HolderLookup.Provider r) {
        MailData d = new MailData();
        for (Tag x : t.getList("w_drodze", Tag.TAG_COMPOUND)) d.moving.add(Mail.load((CompoundTag) x, r));
        for (Tag x : t.getList("skrzynki", Tag.TAG_COMPOUND)) {
            Mail m = Mail.load((CompoundTag) x, r);
            d.inbox.computeIfAbsent(m.to, k -> new ArrayList<>()).add(m);
        }
        CompoundTag b = t.getCompound("miejsca");
        for (String k : b.getAllKeys()) d.boxes.put(UUID.fromString(k), BlockPos.of(b.getLong(k)));
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t, HolderLookup.Provider r) {
        ListTag a = new ListTag(), b = new ListTag();
        for (Mail m : moving) a.add(m.save(r));
        inbox.values().forEach(l -> l.forEach(m -> b.add(m.save(r))));
        CompoundTag c = new CompoundTag();
        boxes.forEach((id, p) -> c.putLong(id.toString(), p.asLong()));
        t.put("w_drodze", a);
        t.put("skrzynki", b);
        t.put("miejsca", c);
        return t;
    }

    int waiting(UUID who) {
        return inbox.getOrDefault(who, List.of()).size();
    }

    /** Oddaje graczowi wszystkie listy razem z prezentami. */
    int collect(Player p) {
        List<Mail> l = inbox.remove(p.getUUID());
        if (l == null) return 0;
        for (Mail m : l) {
            net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, LetterItem.received(m));
            if (!m.gift.isEmpty()) net.neoforged.neoforge.items.ItemHandlerHelper.giveItemToPlayer(p, m.gift);
        }
        setDirty();
        return l.size();
    }

    void post(Mail m, long now) {
        m.stage = POSTED;
        m.due = now + SLOW;
        moving.add(m);
        setDirty();
    }

    static String name(LivingEntity e) {
        return e.getName().getString();
    }

    @Nullable
    static LivingEntity find(MinecraftServer server, UUID id) {
        for (ServerLevel l : server.getAllLevels()) if (l.getEntity(id) instanceof LivingEntity e && e.isAlive()) return e;
        return null;
    }

    /** Raz na sekunde, z poziomu zwyklego swiata. */
    void tick(ServerLevel level) {
        long now = level.getGameTime();
        for (Mail m : List.copyOf(moving)) {
            if (now < m.due) continue;
            if (m.stage == WRITING) {
                moving.remove(m);
                post(m, now);
            } else deliver(level, m);
        }
        visits.entrySet().removeIf(e -> visit(level, e.getKey(), e.getValue()));
        if (level.random.nextInt(600) == 0 && !level.players().isEmpty()) letterFromNeighbour(level);
    }

    /** Mieszkaniec sam pisze do gracza, jesli dziala poczta. */
    private void letterFromNeighbour(ServerLevel level) {
        ServerPlayer p = level.players().get(level.random.nextInt(level.players().size()));
        if (waiting(p.getUUID()) >= 5) return;
        PostBlockEntity post = Places.nearest(level, p.blockPosition(), 96, PostBlockEntity.class);
        if (post == null || !Staff.works(level, post.getBlockPos())) return;
        List<Villager> near = level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(64), v -> !v.isBaby());
        if (near.isEmpty()) return;
        Villager v = near.get(level.random.nextInt(near.size()));
        LetterItem.introduce(v);
        post(mail(v, p.getUUID(), p.getName().getString(), Letters.own(p.getName().getString(), level.random)), level.getGameTime());
    }

    private static Mail mail(LivingEntity from, UUID to, String toName, String text) {
        Mail m = new Mail();
        m.from = from.getUUID();
        m.fromName = name(from);
        m.to = to;
        m.toName = toName;
        m.text = text;
        m.player = true;
        return m;
    }

    void deliver(ServerLevel level, Mail m) {
        MinecraftServer server = level.getServer();
        if (m.player) {
            moving.remove(m);
            inbox.computeIfAbsent(m.to, k -> new ArrayList<>()).add(m);
            if (server.getPlayerList().getPlayer(m.to) instanceof ServerPlayer p) {
                Drogi.say(p, "§eMasz nowy list! §fNapisał: " + m.fromName + ". " + (boxes.containsKey(m.to) ? "Zajrzyj do swojej skrzynki." : "Odbierz go na poczcie albo postaw własną skrzynkę."));
                p.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, 1, 1.2F);
            }
        } else {
            if (m.to.equals(Court.ID)) { // odpowiedz na wezwanie
                moving.remove(m);
                Mail back = new Mail();
                back.from = Court.ID;
                back.fromName = Court.NAME;
                back.to = m.from;
                back.toName = m.fromName;
                back.player = true;
                back.text = "Dziękujemy za list. Sąd nie przyjmuje wymówek pocztą. Proszę przyjść i pokłócić się osobiście.";
                post(back, level.getGameTime());
                return;
            }
            LivingEntity e = find(server, m.to);
            if (e == null) { // chunk z adresatem nie jest wczytany
                m.stage = POSTED;
                m.van = null;
                m.due = level.getGameTime() + 1200;
                setDirty();
                return;
            }
            moving.remove(m);
            read(e, m);
        }
        setDirty();
    }

    /** Mieszkaniec czyta list, reaguje i siada do odpowiedzi. */
    private void read(LivingEntity e, Mail m) {
        Letters.Mood mood = Letters.Mood.of(m.text);
        CompoundTag data = e.getPersistentData();
        int humor = data.getInt(MOOD);
        String gift = m.gift.isEmpty() ? null : m.gift.getHoverName().getString() + (m.gift.getCount() > 1 ? " x" + m.gift.getCount() : "");
        String text = Letters.answer(mood, humor, m.fromName, gift, e.getRandom());
        boolean comes = mood == Letters.Mood.INVITE && humor >= 0;
        humor = mood == Letters.Mood.SORRY ? Math.max(0, humor) : Math.max(-3, Math.min(3, humor + (mood == Letters.Mood.RUDE ? -2 : mood.good() ? 1 : 0) + (gift == null ? 0 : 1)));
        data.putInt(MOOD, humor);
        ServerLevel level = (ServerLevel) e.level();
        ParticleOptions p = mood == Letters.Mood.RUDE ? ParticleTypes.ANGRY_VILLAGER : mood.good() || gift != null ? ParticleTypes.HEART : ParticleTypes.HAPPY_VILLAGER;
        level.sendParticles(p, e.getX(), e.getEyeY() + 0.4, e.getZ(), 8, 0.4, 0.3, 0.4, 0);
        level.playSound(null, e, mood == Letters.Mood.RUDE ? SoundEvents.VILLAGER_NO : SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1, 1);
        if (comes) visits.put(e.getUUID(), new Visit(m.from));
        Mail back = mail(e, m.from, m.fromName, text);
        back.stage = WRITING;
        back.due = level.getServer().overworld().getGameTime() + 600 + e.getRandom().nextInt(1200);
        moving.add(back);
    }

    /** Zaproszony idzie do gracza. Zwraca true, gdy wizyta sie skonczyla. */
    private boolean visit(ServerLevel level, UUID id, Visit v) {
        LivingEntity guest = find(level.getServer(), id);
        ServerPlayer host = level.getServer().getPlayerList().getPlayer(v.host);
        if (guest == null || host == null || guest.level() != host.level() || guest.distanceTo(host) > 96 || --v.left <= 0) return true;
        if (guest.distanceTo(host) < 3.5) {
            Drogi.say(host, "§e" + name(guest) + ": §fHej, dostałem Twój list i jestem!");
            ((ServerLevel) guest.level()).sendParticles(ParticleTypes.HEART, guest.getX(), guest.getEyeY() + 0.4, guest.getZ(), 5, 0.3, 0.2, 0.3, 0);
            return true;
        }
        if (guest instanceof Villager w) w.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(host, 0.7F, 2));
        else if (guest instanceof Mob m) m.getNavigation().moveTo(host, 0.8);
        return false;
    }

    boolean visiting(UUID id) {
        return visits.containsKey(id);
    }
}
