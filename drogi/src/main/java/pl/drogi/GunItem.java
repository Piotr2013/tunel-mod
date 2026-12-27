package pl.drogi;

import java.util.List;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

/** Pistolet na naboje: prosty strzal po linii prostej. */
public class GunItem extends Item {
    private static final int RANGE = 32;

    public GunItem(Properties p) {
        super(p);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand hand) {
        ItemStack gun = p.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.consume(gun);
        if (!p.hasInfiniteMaterials()) {
            if (p.getInventory().countItem(Drogi.AMMO.get()) == 0) {
                Drogi.say(p, "§eBrak naboi.");
                return InteractionResultHolder.fail(gun);
            }
            p.getInventory().clearOrCountMatchingItems(i -> i.is(Drogi.AMMO.get()), 1, p.inventoryMenu.getCraftSlots());
        }
        p.getCooldowns().addCooldown(this, 10);
        Vec3 from = p.getEyePosition(), to = from.add(p.getLookAngle().scale(RANGE));
        to = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(level, p, from, to, p.getBoundingBox().expandTowards(to.subtract(from)).inflate(1),
                e -> e.isPickable() && !e.isSpectator() && e != p.getVehicle(), 0.2F);
        effect((ServerLevel) level, p, hit == null ? to : hit.getLocation());
        if (hit != null) {
            Entity e = hit.getEntity();
            if (e instanceof Vehicle v) Robbery.shotAt(v, p);
            else e.hurt(level.damageSources().playerAttack(p), 6);
        }
        return InteractionResultHolder.consume(gun);
    }

    static void effect(ServerLevel level, Entity by, Vec3 to) {
        Vec3 from = by.getEyePosition();
        Vec3 d = to.subtract(from);
        int n = Math.max(1, (int) (d.length() * 1.5));
        for (int i = 1; i <= n; i++) {
            Vec3 p = from.add(d.scale(i / (double) n));
            level.sendParticles(ParticleTypes.CRIT, p.x, p.y - 0.1, p.z, 1, 0, 0, 0, 0);
        }
        level.playSound(null, by, SoundEvents.FIREWORK_ROCKET_BLAST, by.getSoundSource(), 1.5F, 1.3F);
    }

    static void npc(LivingEntity by, LivingEntity at, float damage) {
        effect((ServerLevel) by.level(), by, at.getEyePosition());
        if (damage > 0) at.hurt(by.damageSources().mobAttack(by), damage);
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.pistolet"));
    }
}
