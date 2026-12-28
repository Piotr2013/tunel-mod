package pl.tunel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/** Zaznaczenie i ustawienia generatora kopalni. */
final class Mines {
    static final int MIN_WIDE = 11, MIN_LONG = 17, MAX_SIDE = 96, MAX_LEVELS = 6;
    /** Nazwa na przycisku i rudy; brakujace (np. bez moda Create) sa pomijane. */
    private static final Map<String, String> ORES = new LinkedHashMap<>();

    static {
        ORES.put("węgiel", "minecraft:coal_ore");
        ORES.put("żelazo", "minecraft:iron_ore");
        ORES.put("miedź", "minecraft:copper_ore");
        ORES.put("złoto", "minecraft:gold_ore");
        ORES.put("redstone", "minecraft:redstone_ore");
        ORES.put("lapis", "minecraft:lapis_ore");
        ORES.put("diamenty", "minecraft:diamond_ore");
        ORES.put("szmaragdy", "minecraft:emerald_ore");
        ORES.put("cynk", "create:zinc_ore");
    }

    static final class Selection {
        @Nullable BlockPos a, b;
        int levels = 2;
        /** Ile procent skaly to rudy. */
        int rich = 15;
        final Set<Block> fill = new LinkedHashSet<>(Set.of(Blocks.COAL_ORE, Blocks.IRON_ORE));
        long seed = System.nanoTime();
    }

    static final Map<UUID, Selection> ALL = new HashMap<>();

    static Selection of(ServerPlayer p) {
        return ALL.computeIfAbsent(p.getUUID(), k -> new Selection());
    }

    private static void say(ServerPlayer p, String text) {
        p.sendSystemMessage(Component.literal("[Kopalnia] " + text));
    }

    static void mark(ServerPlayer p, BlockPos pos) {
        if (!Mountains.allowed(p)) {
            say(p, "§cKopalnie mogą stawiać tylko operatorzy.");
            return;
        }
        Selection s = of(p);
        if (s.a == null || s.b != null) {
            s.a = pos.immutable();
            s.b = null;
            say(p, "Pierwszy róg: " + pos.toShortString() + ". §eKliknij teraz przeciwny róg.");
            return;
        }
        int w = Math.abs(pos.getX() - s.a.getX()) + 1, l = Math.abs(pos.getZ() - s.a.getZ()) + 1;
        if (Math.min(w, l) < MIN_WIDE || Math.max(w, l) < MIN_LONG) say(p, "§eZa mało miejsca: " + w + " na " + l + ". Najmniejsza kopalnia to " + MIN_WIDE + " na " + MIN_LONG + ".");
        else if (Math.max(w, l) > MAX_SIDE) say(p, "§eZa dużo: " + w + " na " + l + ". Największa kopalnia to " + MAX_SIDE + " na " + MAX_SIDE + ".");
        else {
            s.b = pos.immutable();
            menu(p);
        }
    }

    private static Component button(String text, String cmd, boolean on) {
        return Component.literal("[" + text + "] ").withStyle(x -> x.withColor(on ? ChatFormatting.GREEN : ChatFormatting.AQUA).withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, cmd)));
    }

    static void menu(ServerPlayer p) {
        Selection s = of(p);
        if (s.a == null || s.b == null) {
            say(p, "Kliknij generatorem dwa rogi terenu, na którym ma być kopalnia.");
            return;
        }
        say(p, "§6§lKOPALNIA§r §fTeren " + (Math.abs(s.a.getX() - s.b.getX()) + 1) + " na " + (Math.abs(s.a.getZ() - s.b.getZ()) + 1) + ". Zielone = wybrane");
        MutableComponent m = Component.literal("Poziomy: ");
        for (int i = 1; i <= MAX_LEVELS; i++) m.append(button("" + i, "/kopalnia poziomy " + i, i == s.levels));
        p.sendSystemMessage(m);
        m = Component.literal("Rudy: ");
        for (var e : ORES.entrySet()) {
            Block b = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(e.getValue())).orElse(null);
            if (b != null) m.append(button(e.getKey(), "/kopalnia ruda " + e.getKey(), s.fill.contains(b)));
        }
        for (Block b : s.fill) if (!ORES.containsValue(BuiltInRegistries.BLOCK.getKey(b).toString())) m.append(Component.literal("[" + b.getName().getString() + "] ").withStyle(ChatFormatting.GREEN));
        p.sendSystemMessage(m);
        m = Component.literal("Ile rud: ");
        int[] n = {5, 15, 30, 60, 100};
        String[] names = {"mało", "normalnie", "dużo", "bardzo dużo", "same rudy"};
        for (int i = 0; i < n.length; i++) m.append(button(names[i], "/kopalnia bogactwo " + n[i], n[i] == s.rich));
        p.sendSystemMessage(m);
        p.sendSystemMessage(Component.literal("").append(button("dodaj blok z ręki", "/kopalnia blok", false)).append(button("wyczyść rudy", "/kopalnia wyczysc", false)));
        p.sendSystemMessage(Component.literal("").append(button("§a§lZBUDUJ", "/kopalnia start", false)).append(button("zatrzymaj", "/kopalnia stop", false)).append(button("cofnij kopalnię", "/kopalnia cofnij", false)));
    }

    static void start(ServerPlayer p) {
        Selection s = of(p);
        if (s.a == null || s.b == null) {
            menu(p);
            return;
        }
        if (TunnelManager.JOBS.containsKey(p.getUUID())) {
            say(p, "§ePoczekaj, aż skończę poprzednią pracę.");
            return;
        }
        MineJob job = new MineJob(p.serverLevel(), p.getUUID(), s);
        String no = job.refuse();
        if (no != null) {
            say(p, "§e" + no);
            return;
        }
        TunnelManager.HISTORY.put(p.getUUID(), job.history);
        TunnelManager.JOBS.put(p.getUUID(), job);
        say(p, "§aBuduję kopalnię! §f" + (job.above ? "Pod ziemią jest tu za płytko, więc stanie w skale nad ziemią." : "Powstanie pod ziemią, a wejście będzie na powierzchni."));
    }

    static void register(CommandDispatcher<CommandSourceStack> d) {
        var ore = Commands.literal("ruda");
        ORES.forEach((name, id) -> ore.then(Commands.literal(name).executes(c -> set(c, (p, s) -> BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(id)).ifPresent(b -> {
            if (!s.fill.remove(b)) s.fill.add(b);
        })))));
        d.register(Commands.literal("kopalnia").requires(s -> !TunelConfig.ONLY_OPS.get() || s.hasPermission(2))
                .executes(c -> set(c, (p, s) -> { }))
                .then(Commands.literal("poziomy").then(Commands.argument("ile", IntegerArgumentType.integer(1, MAX_LEVELS)).executes(c -> set(c, (p, s) -> s.levels = IntegerArgumentType.getInteger(c, "ile")))))
                .then(Commands.literal("bogactwo").then(Commands.argument("procent", IntegerArgumentType.integer(0, 100)).executes(c -> set(c, (p, s) -> s.rich = IntegerArgumentType.getInteger(c, "procent")))))
                .then(ore)
                .then(Commands.literal("blok").executes(c -> set(c, (p, s) -> {
                    if (p.getMainHandItem().getItem() instanceof BlockItem i && usable(i.getBlock())) s.fill.add(i.getBlock());
                    else say(p, "§eWeź do ręki zwykły, pełny blok, którym ma być wypełniona kopalnia (nie skrzynię ani piasek).");
                })))
                .then(Commands.literal("wyczysc").executes(c -> set(c, (p, s) -> s.fill.clear())))
                .then(Commands.literal("start").executes(c -> {
                    start(c.getSource().getPlayerOrException());
                    return 1;
                }))
                .then(Commands.literal("stop").executes(TunelCommand::stop))
                .then(Commands.literal("cofnij").executes(TunelCommand::undo)));
    }

    /** Tylko pelne bloki bez wnetrza, ktore same nie spadaja. */
    static boolean usable(Block b) {
        return b.defaultBlockState().isSolidRender(net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && !b.defaultBlockState().hasBlockEntity() && !(b instanceof net.minecraft.world.level.block.FallingBlock) && b.defaultDestroyTime() >= 0;
    }

    private static int set(CommandContext<CommandSourceStack> c, BiConsumer<ServerPlayer, Selection> change) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        change.accept(p, of(p));
        menu(p);
        return 1;
    }

    private Mines() {}
}
