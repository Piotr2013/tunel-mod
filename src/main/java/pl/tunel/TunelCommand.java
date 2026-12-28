package pl.tunel;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

final class TunelCommand {
    static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tunel")
                .requires(s -> !TunelConfig.ONLY_OPS.get() || s.hasPermission(2))
                .executes(TunelCommand::help)
                .then(Commands.argument("szerokosc", IntegerArgumentType.integer(1, 15))
                        .then(Commands.argument("wysokosc", IntegerArgumentType.integer(2, 15))
                                .executes(c -> plan(c, 0))
                                .then(Commands.argument("dlugosc", IntegerArgumentType.integer(1, 2000))
                                        .executes(c -> plan(c, IntegerArgumentType.getInteger(c, "dlugosc"))))))
                .then(Commands.literal("start")
                        .executes(c -> start(c, false))
                        .then(Commands.literal("droga").executes(c -> start(c, true))))
                .then(Commands.literal("stop").executes(TunelCommand::stop))
                .then(Commands.literal("cofnij").executes(TunelCommand::undo)));
    }

    private static int help(CommandContext<CommandSourceStack> c) {
        ok(c, "Stan przodem do gory i wpisz /tunel <szerokosc> <wysokosc>, np. /tunel 5 5");
        ok(c, "Potem: /tunel start, /tunel start droga, /tunel stop, /tunel cofnij");
        return 1;
    }

    private static int plan(CommandContext<CommandSourceStack> c, int length) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (busy(c, p)) return 0;
        int max = TunelConfig.MAX_LENGTH.get();
        if (length > max) return fail(c, "Najdluzszy tunel to " + max + " blokow.");
        Direction dir = p.getDirection();
        BlockPos from = p.blockPosition().relative(dir);
        TunnelGeometry g = new TunnelGeometry(from.getX(), from.getY(), from.getZ(), dir.getStepX(), dir.getStepZ(),
                IntegerArgumentType.getInteger(c, "szerokosc"), IntegerArgumentType.getInteger(c, "wysokosc"));
        TunnelManager.PLANS.remove(p.getUUID());
        if (length > 0) {
            TunnelManager.PLANS.put(p.getUUID(), new TunnelManager.Plan(p.serverLevel(), g, length));
            return ok(c, "Tunel " + g.width() + "x" + g.height() + ", dlugosc " + length + ". Wpisz /tunel start");
        }
        TunnelManager.JOBS.put(p.getUUID(), new ScanJob(p.serverLevel(), p.getUUID(), g, max));
        return ok(c, "Mierze gore...");
    }

    private static int start(CommandContext<CommandSourceStack> c, boolean road) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (busy(c, p)) return 0;
        TunnelManager.Plan plan = TunnelManager.PLANS.remove(p.getUUID());
        if (plan == null) return fail(c, "Najpierw wpisz /tunel <szerokosc> <wysokosc>");
        TunnelHistory history = new TunnelHistory(plan.level());
        TunnelManager.HISTORY.put(p.getUUID(), history);
        TunnelManager.JOBS.put(p.getUUID(), new DigJob(plan, p.getUUID(), road, history));
        return ok(c, "Zaczynam kopac " + plan.length() + " blokow. Przerwiesz przez /tunel stop");
    }

    static int stop(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        TunnelJob job = TunnelManager.JOBS.get(c.getSource().getPlayerOrException().getUUID());
        if (job == null) return fail(c, "Nic teraz nie kopie.");
        if (job instanceof UndoJob) return fail(c, "Cofania nie da sie przerwac, poczekaj chwile.");
        TunnelManager.JOBS.remove(job.owner);
        job.cancel();
        return ok(c, "Zatrzymane.");
    }

    static int undo(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer p = c.getSource().getPlayerOrException();
        if (busy(c, p)) return 0;
        TunnelHistory h = TunnelManager.HISTORY.get(p.getUUID());
        if (h == null) return fail(c, "Nie mam czego cofnac (po restarcie serwera cofanie znika).");
        for (ServerPlayer other : h.level.players()) {
            BlockPos at = other.blockPosition();
            if (h.fast) { // kto stoi na gorze, spadnie lagodnie
                if (other.distanceToSqr(p) < 256 * 256) other.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOW_FALLING, 1200));
                continue;
            }
            if (h.original.containsKey(at) || h.original.containsKey(at.above())) {
                return fail(c, "Ktos stoi w tunelu: " + other.getGameProfile().getName() + ". Niech najpierw wyjdzie.");
            }
        }
        TunnelManager.HISTORY.remove(p.getUUID());
        TunnelManager.JOBS.put(p.getUUID(), new UndoJob(h, p.getUUID()));
        return ok(c, h.fast ? "Cofam ostatnia budowe..." : "Cofam ostatni tunel...");
    }

    private static boolean busy(CommandContext<CommandSourceStack> c, ServerPlayer p) {
        if (!TunnelManager.JOBS.containsKey(p.getUUID())) return false;
        fail(c, "Poczekaj, az skoncze poprzednia prace (albo /tunel stop).");
        return true;
    }

    private static int ok(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal("[Tunel] " + text), false);
        return 1;
    }

    private static int fail(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendFailure(Component.literal("[Tunel] " + text));
        return 0;
    }

    private TunelCommand() {}
}
