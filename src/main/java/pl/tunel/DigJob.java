package pl.tunel;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Kopie tunel przekroj po przekroju. */
final class DigJob extends TunnelJob {
    /** Bez aktualizacji sasiadow: woda nie rusza, zanim nie zatkamy scian. */
    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
    private static final int TORCH_EVERY = 7;
    private static final int BARREL_SLOTS = 27;

    private final TunnelGeometry g;
    private final int length;
    private final boolean road;
    private final TunnelHistory history;
    private final List<ItemStack> loot = new ArrayList<>();
    private final ItemStack tool = new ItemStack(Items.NETHERITE_PICKAXE);
    private int d;
    private int cell;
    private int skipped;

    DigJob(TunnelManager.Plan plan, UUID owner, boolean road, TunnelHistory history) {
        super(plan.level(), owner);
        this.g = plan.geometry();
        this.length = plan.length();
        this.road = road;
        this.history = history;
    }

    @Override
    boolean tick() {
        int budget = TunelConfig.BLOCKS_PER_TICK.get();
        int cells = g.width() * g.height();
        while (budget-- > 0) {
            if (cell == 0) sealSlice(d);
            digCell(pos(d, cell % g.width(), g.height() - 1 - cell / g.width()));
            if (++cell < cells) continue;
            cell = 0;
            finishSlice(d);
            if (++d >= length) {
                flushLoot(length - 1, true);
                say("Gotowe! Wykopano " + length + " blokow tunelu. Urobek jest w beczkach w prawej scianie.");
                if (skipped > 0) say("Zostawilem " + skipped + " blokow, ktorych nie wolno niszczyc (np. skrzynie, maszyny).");
                return true;
            }
        }
        status("Kopie: " + d + "/" + length);
        return false;
    }

    @Override
    void cancel() {
        flushLoot(Math.max(0, d - 1), true);
    }

    private BlockPos pos(int depth, int w, int h) {
        return new BlockPos(g.blockX(depth, w), g.blockY(h), g.blockZ(depth, w));
    }

    /** Skrzyn, maszyn (tez z Create) i bedrocku nie ruszamy. */
    private boolean isProtected(BlockPos p, BlockState s) {
        return s.hasBlockEntity() || (!s.isAir() && s.getFluidState().isEmpty() && s.getDestroySpeed(level, p) < 0);
    }

    private boolean change(BlockPos p, BlockState to) {
        BlockState old = level.getBlockState(p);
        if (isProtected(p, old)) return false;
        if (!level.setBlock(p, to, QUIET)) return false;
        history.original.putIfAbsent(p, old);
        return true;
    }

    private void digCell(BlockPos p) {
        BlockState s = level.getBlockState(p);
        if (s.isAir()) return;
        if (isProtected(p, s)) {
            skipped++;
            return;
        }
        List<ItemStack> drops = Block.getDrops(s, level, p, null, null, tool);
        if (change(p, Blocks.AIR.defaultBlockState())) drops.forEach(this::addLoot);
    }

    /** Zatyka wode i lawe dookola oraz przed kopanym przekrojem. */
    private void sealSlice(int depth) {
        for (int w = -1; w <= g.width(); w++) {
            for (int h = -1; h <= g.height(); h++) {
                boolean inside = w >= 0 && w < g.width() && h >= 0 && h < g.height();
                if (inside) {
                    sealFluid(pos(depth + 1, w, h));
                    if (depth == 0) sealFluid(pos(-1, w, h));
                    continue;
                }
                BlockPos p = pos(depth, w, h);
                sealFluid(p);
                if (h == g.height() && level.getBlockState(p).getBlock() instanceof FallingBlock) cobble(p);
            }
        }
    }

    private void sealFluid(BlockPos p) {
        if (!level.getFluidState(p).isEmpty()) cobble(p);
    }

    private void cobble(BlockPos p) {
        change(p, Blocks.COBBLESTONE.defaultBlockState());
    }

    private void finishSlice(int depth) {
        for (int w = 0; w < g.width(); w++) {
            BlockPos floor = pos(depth, w, -1);
            if (road) {
                change(floor, Blocks.SMOOTH_STONE.defaultBlockState());
            } else if (level.getBlockState(floor).getCollisionShape(level, floor).isEmpty()) {
                cobble(floor);
            }
        }
        if (depth % TORCH_EVERY == 0) placeTorch(depth);
        flushLoot(depth, false);
    }

    /** w rosnie w prawo, wiec pochodnia na lewej scianie patrzy w prawo. */
    private Direction right() {
        if (g.dz() < 0) return Direction.EAST;
        if (g.dz() > 0) return Direction.WEST;
        return g.dx() > 0 ? Direction.SOUTH : Direction.NORTH;
    }

    private void placeTorch(int depth) {
        int h = Math.min(2, g.height() - 1);
        BlockPos torch = pos(depth, 0, h);
        BlockPos wall = pos(depth, -1, h);
        Direction right = right();
        if (!level.getBlockState(torch).isAir()) return;
        if (!level.getBlockState(wall).isFaceSturdy(level, wall, right)) cobble(wall);
        if (!level.getBlockState(wall).isFaceSturdy(level, wall, right)) return;
        change(torch, Blocks.WALL_TORCH.defaultBlockState().setValue(WallTorchBlock.FACING, right));
    }

    private void addLoot(ItemStack add) {
        for (ItemStack have : loot) {
            if (add.isEmpty()) return;
            if (ItemStack.isSameItemSameComponents(have, add)) {
                int n = Math.min(add.getCount(), have.getMaxStackSize() - have.getCount());
                if (n > 0) {
                    have.grow(n);
                    add.shrink(n);
                }
            }
        }
        if (!add.isEmpty()) loot.add(add.copy());
    }

    /** Beczki stoja we wnece w prawej scianie, wiec nie blokuja przejazdu. */
    private void flushLoot(int depth, boolean all) {
        for (int h = 0; h < g.height() && (loot.size() >= BARREL_SLOTS || all && !loot.isEmpty()); h++) {
            BlockPos p = pos(depth, g.width(), h);
            BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, right().getOpposite());
            if (!change(p, barrel)) continue;
            history.barrels.add(p);
            if (level.getBlockEntity(p) instanceof BarrelBlockEntity be) {
                int n = Math.min(BARREL_SLOTS, loot.size());
                for (int i = 0; i < n; i++) be.setItem(i, loot.get(i));
                loot.subList(0, n).clear();
            }
        }
        if (all) {
            BlockPos p = pos(depth, 0, 0);
            for (ItemStack s : loot) Containers.dropItemStack(level, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, s);
            loot.clear();
        }
    }
}
