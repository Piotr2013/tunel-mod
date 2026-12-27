package pl.drogi;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

/** Gasnica i apteczka dla gracza, gdy sluzby sa za daleko. */
public class ServiceItem extends Item {
    private final boolean fire;

    public ServiceItem(Properties p, boolean fire) {
        super(p);
        this.fire = fire;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack s = p.getItemInHand(hand);
        if (!(level instanceof ServerLevel l)) return InteractionResultHolder.success(s);
        if (fire) spray(l, p, s, hand);
        else {
            Staff c = Incidents.nearestCasualty(l, p.blockPosition(), 4);
            if (c == null) {
                Drogi.say(p, "Podejdź do poszkodowanego, żeby użyć apteczki.");
                return InteractionResultHolder.fail(s);
            }
            heal(c, p, s);
        }
        return InteractionResultHolder.success(s);
    }

    static void heal(Staff c, Player p, ItemStack kit) {
        kit.consume(1, p);
        if (c.before == null) { // za wlasne potracenie nagrody nie ma
            Money.give(p, 20);
            Drogi.say(p, "§aUratowano człowieka! §fDostajesz 20 zł.");
        } else Drogi.say(p, "§aPieszy opatrzony, wraca do domu.");
        Incidents.release(c, null);
    }

    private static void spray(ServerLevel level, Player p, ItemStack s, InteractionHand hand) {
        Vec3 from = p.getEyePosition().subtract(0, 0.3, 0), look = p.getLookAngle();
        Incidents.line(level, from.add(look), from.add(look.scale(6)), ParticleTypes.CLOUD);
        level.playSound(null, p, net.minecraft.sounds.SoundEvents.FIRE_EXTINGUISH, p.getSoundSource(), 0.7F, 1.6F);
        p.getCooldowns().addCooldown(s.getItem(), 8);
        s.hurtAndBreak(1, p, hand == InteractionHand.MAIN_HAND ? EquipmentSlot.MAINHAND : EquipmentSlot.OFFHAND);
        int n = 0;
        for (BlockPos b : BlockPos.betweenClosed(p.blockPosition().offset(-6, -3, -6), p.blockPosition().offset(6, 4, 6))) {
            Vec3 d = b.getCenter().subtract(from);
            if (n >= 3 || d.length() > 6.5 || d.normalize().dot(look) < 0.8) continue;
            boolean ours = level.getBlockState(b).is(Drogi.BLAZE.get());
            if (!ours && !level.getBlockState(b).is(Blocks.FIRE)) continue;
            Incidents.extinguish(level, b.immutable());
            n++;
            if (ours && Incidents.nearestFire(level, b, 16) == null) {
                Money.give(p, 30);
                Drogi.say(p, "§aPożar ugaszony! §fDostajesz 30 zł.");
            }
        }
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable(fire ? "tooltip.drogi.gasnica" : "tooltip.drogi.apteczka"));
    }
}
