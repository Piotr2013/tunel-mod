package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/** Pozar z akcji strazackiej. Nie rozprzestrzenia sie i nie niszczy zadnych blokow, po ok. 5 minutach sam gasnie. */
public class BlazeBlock extends Block {
    private static final int TICK = 40;

    public BlazeBlock(Properties p) {
        super(p);
    }

    @Override
    protected void onPlace(BlockState s, Level level, BlockPos p, BlockState old, boolean moved) {
        if (level.isClientSide) return;
        Incidents.fires(level).add(p.immutable());
        level.scheduleTick(p, this, TICK);
    }

    @Override
    protected void tick(BlockState s, ServerLevel level, BlockPos p, RandomSource r) {
        if (r.nextInt(6000 / TICK) == 0) {
            level.removeBlock(p, false);
            return;
        }
        Incidents.fires(level).add(p.immutable()); // po wlaczeniu serwera lista tworzy sie od nowa
        level.scheduleTick(p, this, TICK);
    }

    @Override
    protected void onRemove(BlockState s, Level level, BlockPos p, BlockState now, boolean moved) {
        if (!level.isClientSide && !now.is(this)) Incidents.fires(level).remove(p);
        super.onRemove(s, level, p, now, moved);
    }

    @Override
    protected void entityInside(BlockState s, Level level, BlockPos p, Entity e) {
        if (!level.isClientSide && e instanceof Player pl) pl.hurt(level.damageSources().inFire(), 1);
    }

    @Override
    public void animateTick(BlockState s, Level level, BlockPos p, RandomSource r) {
        if (r.nextInt(20) == 0) level.playLocalSound(p, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 1, 0.8F + r.nextFloat() * 0.4F, false);
        for (int i = 0; i < 2; i++) {
            level.addAlwaysVisibleParticle(r.nextInt(3) == 0 ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.LARGE_SMOKE,
                    p.getX() + r.nextDouble(), p.getY() + 0.6 + r.nextDouble() * 0.5, p.getZ() + r.nextDouble(), 0, 0.05, 0);
        }
    }
}
