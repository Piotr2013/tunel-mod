package pl.tunel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Zaznaczony teren i ustawienia gory kazdego gracza. */
final class Mountains {
    enum Kind { TRAWA, SKALA, SNIEG, PUSTYNIA }

    enum Tunnel { BRAK, WZDLUZ_X, WZDLUZ_Z }

    static final int MIN_SIDE = 12, MAX_SIDE = 160;

    static final class Selection {
        @Nullable BlockPos a, b;
        int height = 30;
        Kind kind = Kind.TRAWA;
        Tunnel tunnel = Tunnel.BRAK;
        long seed = System.nanoTime();

        boolean ready() {
            return a != null && b != null;
        }
    }

    static final Map<UUID, Selection> ALL = new HashMap<>();

    static Selection of(ServerPlayer p) {
        return ALL.computeIfAbsent(p.getUUID(), k -> new Selection());
    }

    static boolean allowed(ServerPlayer p) {
        return !TunelConfig.ONLY_OPS.get() || p.hasPermissions(2);
    }

    static void mark(ServerPlayer p, BlockPos pos) {
        if (!allowed(p)) {
            say(p, "§cGóry mogą stawiać tylko operatorzy.");
            return;
        }
        Selection s = of(p);
        if (s.a == null || s.b != null) {
            s.a = pos.immutable();
            s.b = null;
            say(p, "Pierwszy róg: " + pos.toShortString() + ". §eKliknij teraz przeciwny róg terenu.");
            return;
        }
        int w = Math.abs(pos.getX() - s.a.getX()) + 1, l = Math.abs(pos.getZ() - s.a.getZ()) + 1;
        if (w < MIN_SIDE || l < MIN_SIDE) say(p, "§eZa mały teren: " + w + " na " + l + ". Każdy bok musi mieć co najmniej " + MIN_SIDE + " bloków.");
        else if (w > MAX_SIDE || l > MAX_SIDE) say(p, "§eZa duży teren: " + w + " na " + l + ". Największy to " + MAX_SIDE + " na " + MAX_SIDE + ".");
        else {
            s.b = pos.immutable();
            s.height = Math.max(8, Math.min(60, Math.min(w, l) / 2));
            menu(p);
        }
    }

    static void menu(ServerPlayer p) {
        Selection s = of(p);
        if (!s.ready()) {
            say(p, "Kliknij różdżką gór dwa rogi terenu, na którym ma stanąć góra.");
            return;
        }
        say(p, "§6§lGÓRA§r §fTeren " + (Math.abs(s.a.getX() - s.b.getX()) + 1) + " na " + (Math.abs(s.a.getZ() - s.b.getZ()) + 1) + ", wysokość §a" + s.height);
        MutableComponent h = Component.literal("Wysokość: ");
        for (int n : new int[] {15, 30, 45, 60, 90}) h.append(button("" + n, "/gora wysokosc " + n, n == s.height));
        p.sendSystemMessage(h);
        MutableComponent k = Component.literal("Rodzaj: ");
        String[] kinds = {"trawa", "skała", "śnieg", "pustynia"};
        for (Kind x : Kind.values()) k.append(button(kinds[x.ordinal()], "/gora rodzaj " + x.name().toLowerCase(Locale.ROOT), x == s.kind));
        p.sendSystemMessage(k);
        MutableComponent t = Component.literal("Tunel: ");
        t.append(button("brak", "/gora tunel brak", s.tunnel == Tunnel.BRAK)).append(button("wschód-zachód", "/gora tunel wschod", s.tunnel == Tunnel.WZDLUZ_X)).append(button("północ-południe", "/gora tunel polnoc", s.tunnel == Tunnel.WZDLUZ_Z));
        p.sendSystemMessage(t);
        p.sendSystemMessage(Component.literal("").append(button("§a§lZBUDUJ", "/gora start", false)).append(button("inny kształt", "/gora losuj", false)).append(button("zatrzymaj", "/gora stop", false)).append(button("cofnij górę", "/gora cofnij", false)));
    }

    private static Component button(String text, String cmd, boolean on) {
        return Component.literal("[" + text + "] ").withStyle(x -> x.withColor(on ? ChatFormatting.GREEN : ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)));
    }

    static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("[Góry] " + text));
    }

    /** Ramka zaznaczenia i orientacyjny szczyt, widoczne z rozdzka w rece. */
    static void outline(ServerPlayer p) {
        Selection s = ALL.get(p.getUUID());
        if (s != null) frame(p, s.a, s.b, s.height);
    }

    static void frame(ServerPlayer p, @Nullable BlockPos a, @Nullable BlockPos end, int height) {
        if (a == null) return;
        ServerLevel l = p.serverLevel();
        BlockPos b = end != null ? end : a;
        int x0 = Math.min(a.getX(), b.getX()), x1 = Math.max(a.getX(), b.getX()) + 1, z0 = Math.min(a.getZ(), b.getZ()), z1 = Math.max(a.getZ(), b.getZ()) + 1;
        double y = Math.max(a.getY(), b.getY()) + 1.2;
        int step = Math.max(1, (x1 - x0 + z1 - z0) / 60);
        for (int x = x0; x <= x1; x += step) for (int z : new int[] {z0, z1}) dot(l, p, x, y, z);
        for (int z = z0; z <= z1; z += step) for (int x : new int[] {x0, x1}) dot(l, p, x, y, z);
        if (end != null && height > 0) for (int i = 0; i <= height; i += 3) dot(l, p, (x0 + x1) / 2.0, y + i, (z0 + z1) / 2.0);
    }

    private static void dot(ServerLevel l, ServerPlayer p, double x, double y, double z) {
        l.sendParticles(p, ParticleTypes.HAPPY_VILLAGER, true, x, y, z, 1, 0, 0, 0, 0);
    }

    static void start(ServerPlayer p) {
        Selection s = of(p);
        if (!s.ready()) {
            menu(p);
            return;
        }
        if (TunnelManager.JOBS.containsKey(p.getUUID())) {
            say(p, "§ePoczekaj, aż skończę poprzednią pracę.");
            return;
        }
        MountainJob job = new MountainJob(p.serverLevel(), p.getUUID(), s);
        String no = job.refuse();
        if (no != null) {
            say(p, "§e" + no);
            return;
        }
        TunnelManager.HISTORY.put(p.getUUID(), job.history);
        TunnelManager.JOBS.put(p.getUUID(), job);
        say(p, "§aGóra rośnie! §fCofniesz ją przez /gora cofnij" + (job.roads ? ". Przez teren biegnie droga, więc zostawiam nad nią tunel." : "."));
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("gora").requires(s -> !TunelConfig.ONLY_OPS.get() || s.hasPermission(2))
                .executes(c -> set(c, (p, s) -> { }))
                .then(Commands.literal("wysokosc").then(Commands.argument("bloki", IntegerArgumentType.integer(5, 200))
                        .executes(c -> set(c, (p, s) -> s.height = IntegerArgumentType.getInteger(c, "bloki")))))
                .then(kinds())
                .then(Commands.literal("tunel").then(Commands.literal("brak").executes(c -> set(c, (p, s) -> s.tunnel = Tunnel.BRAK)))
                        .then(Commands.literal("wschod").executes(c -> set(c, (p, s) -> s.tunnel = Tunnel.WZDLUZ_X)))
                        .then(Commands.literal("polnoc").executes(c -> set(c, (p, s) -> s.tunnel = Tunnel.WZDLUZ_Z))))
                .then(Commands.literal("losuj").executes(c -> set(c, (p, s) -> s.seed = System.nanoTime())))
                .then(Commands.literal("start").executes(c -> {
                    start(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("stop").executes(TunelCommand::stop))
                .then(Commands.literal("cofnij").executes(TunelCommand::undo)));
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> kinds() {
        var l = Commands.literal("rodzaj");
        for (Kind k : Kind.values()) l.then(Commands.literal(k.name().toLowerCase(Locale.ROOT)).executes(c -> set(c, (p, s) -> s.kind = k)));
        return l;
    }

    private static int set(CommandContext<CommandSourceStack> c, BiConsumer<ServerPlayer, Selection> change) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        change.accept(p, of(p));
        menu(p);
        return 1;
    }

    private Mountains() {}
}
