package pl.drogi;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

/** Goscie restauracji: zajmuja krzeslo, jedza i placa. */
final class Diners {
    static final int[] PRICES = {8, 9, 7, 5, 4, 3};

    private static final class Guest {
        final BlockPos seat;
        final int dish;
        int left = 900;
        int eating;

        Guest(BlockPos seat, int dish) {
            this.seat = seat;
            this.dish = dish;
        }
    }

    private final Map<UUID, Guest> guests = new HashMap<>();

    static Item dish(int i) {
        return Drogi.DISHES.get(i).get();
    }

    void tick(ShopBlockEntity shop, int ticks) {
        ServerLevel level = (ServerLevel) shop.getLevel();
        BlockPos at = shop.getBlockPos();
        if (ticks % 20 != 0) return;
        guests.entrySet().removeIf(e -> !(level.getEntity(e.getKey()) instanceof Villager v) || !v.isAlive() || step(shop, level, v, e.getValue()));
        long t = level.getDayTime() % 24000;
        boolean meal = t > 5000 && t < 8000 || t > 10000 && t < 12500; // obiad i kolacja
        if (ticks % (meal ? 200 : 1000) == 0 && level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), 64, false) != null) invite(shop);
    }

    void invite(ShopBlockEntity shop) {
        var level = shop.getLevel();
        if (!Staff.works(level, shop.getBlockPos())) return;
        List<BlockPos> free = new ArrayList<>(SchoolBlockEntity.chairs(level, shop.getBlockPos(), 10));
        guests.values().forEach(g -> free.remove(g.seat));
        List<Villager> near = level.getEntitiesOfClass(Villager.class, new AABB(shop.getBlockPos()).inflate(40, 12, 40),
                v -> !v.isBaby() && !v.isSleeping() && !v.isPassenger() && !v.isNoAi() && !guests.containsKey(v.getUUID()));
        if (free.isEmpty() || near.isEmpty()) return;
        guests.put(near.get(level.random.nextInt(near.size())).getUUID(), new Guest(free.get(level.random.nextInt(free.size())), level.random.nextInt(PRICES.length)));
    }

    int size() {
        return guests.size();
    }

    /** true = gosc skonczyl albo zrezygnowal. */
    private boolean step(ShopBlockEntity shop, ServerLevel level, Villager v, Guest g) {
        ItemStack held = v.getMainHandItem();
        boolean open = Staff.works(level, shop.getBlockPos()) && !v.isPassenger() && !v.isSleeping();
        if (open && v.distanceToSqr(g.seat.getX() + 0.5, g.seat.getY() + 0.5, g.seat.getZ() + 0.5) > 2.5) {
            v.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(g.seat, 0.6F, 0));
            g.left -= 20;
            if (g.left > 0) return false;
            open = false;
        }
        if (open) {
            v.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
            v.getNavigation().stop();
            SchoolBlockEntity.sit(v, g.seat);
            if (held.isEmpty()) v.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(dish(g.dish)));
            g.eating += 20;
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, new ItemStack(dish(g.dish))), v.getX(), v.getEyeY() - 0.2, v.getZ(), 5, 0.15, 0.1, 0.15, 0.03);
            if (g.eating % 40 == 0) level.playSound(null, v.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 0.5F, 1);
            if (g.eating < 200) return false;
            shop.till += PRICES[g.dish] * 100;
            shop.setChanged();
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, v.getX(), v.getY() + 1.6, v.getZ(), 8, 0.4, 0.4, 0.4, 0);
        }
        if (held.is(dish(g.dish))) v.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return true;
    }
}
