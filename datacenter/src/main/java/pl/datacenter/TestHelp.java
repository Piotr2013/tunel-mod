package pl.datacenter;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Buduje przykladowe data center do testow i zdjec. Nie trafia do gotowego .jar. */
public final class TestHelp {
    /** o = rog na wysokosci podlogi. Generator, kabel, 3 serwery, rura, pompa, terminal i skrzynia z weglem. */
    public static void build(ServerLevel l, BlockPos o, boolean water, int coal) {
        BlockState n = DataCenter.RACK.get().defaultBlockState();
        l.setBlock(o.offset(2, 0, 6), DataCenter.GENERATOR.get().defaultBlockState(), 3);
        for (int i = 0; i < 3; i++) l.setBlock(o.offset(7 + i, 0, 6), n, 3);
        for (int x = 3; x <= 6; x++) l.setBlock(o.offset(x, 0, 6), DataCenter.CABLE.get().defaultBlockState(), 3);
        l.setBlock(o.offset(14, -1, 6), Blocks.WATER.defaultBlockState(), 3);
        l.setBlock(o.offset(14, 0, 6), DataCenter.PUMP.get().defaultBlockState(), 3);
        if (water) for (int x = 10; x <= 13; x++) l.setBlock(o.offset(x, 0, 6), DataCenter.PIPE.get().defaultBlockState(), 3);
        l.setBlock(o.offset(8, 0, 2), DataCenter.TERMINAL.get().defaultBlockState().setValue(MachineBlock.FACING, Direction.NORTH), 3);
        l.setBlock(o.offset(0, 0, 3), Blocks.BARREL.defaultBlockState(), 3);
        if (l.getBlockEntity(o.offset(0, 0, 3)) instanceof BarrelBlockEntity b && coal > 0) b.setItem(0, new ItemStack(Items.COAL, coal));
        for (int x = 3; x <= 13; x++) { // odswiez polaczenia
            BlockPos p = o.offset(x, 0, 6);
            l.setBlock(p, net.minecraft.world.level.block.Block.updateFromNeighbourShapes(l.getBlockState(p), l, p), 3);
        }
    }

    public static Technician technician(ServerLevel l, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(l);
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        l.addFreshEntity(v);
        return Technician.hire(v);
    }

    public static Technician loader(ServerLevel l, BlockPos at) {
        Villager v = EntityType.VILLAGER.create(l);
        v.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        l.addFreshEntity(v);
        return Technician.hire(v, true);
    }

    /** Klik terminala i od razu gotowy obraz do reki. */
    public static void terminal(ServerLevel l, BlockPos p, net.minecraft.world.entity.player.Player who) {
        ((TerminalBlockEntity) l.getBlockEntity(p)).clicked(who);
    }

    public static ItemStack picture(ServerLevel l, String topic) {
        return Order.PICTURE.finish(l, BlockPos.ZERO, "Test", topic).item();
    }

    public static void fail(ServerLevel l, BlockPos p) {
        if (l.getBlockEntity(p) instanceof RackBlockEntity r) r.fail();
    }

    /** Wszystkie rozmiary generatorow obok siebie, rozpalone. */
    public static void generators(ServerLevel l, BlockPos o) {
        int x = 0;
        for (MachineBlock b : new MachineBlock[] {DataCenter.GENERATOR.get(), DataCenter.BIG_GENERATOR.get(), DataCenter.TURBINE.get(), DataCenter.PLANT.get()}) {
            BlockPos at = o.offset(x, 0, 0);
            BlockState s = b.defaultBlockState();
            l.setBlock(at, s, 3);
            MachineBlock.assemble(l, at, s);
            ((GeneratorBlockEntity) l.getBlockEntity(at)).setItem(0, new ItemStack(Items.COAL_BLOCK, 64));
            x += b.tier.size + 4;
        }
    }

    private TestHelp() {}
}
