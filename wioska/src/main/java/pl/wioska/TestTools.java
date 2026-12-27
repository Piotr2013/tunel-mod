package pl.wioska;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.item.ItemStack;

/** Pomoc dla Fotki. Nie trafia do gotowego .jar. */
public final class TestTools {
    public static void hire(Villager v, ItemStack tool, BlockPos bed, boolean still) {
        Worker w = Worker.hire(v, tool);
        if (bed != null) w.moveIn(House.scan(w.level(), House.bedHead(bed, w.level().getBlockState(bed))));
        if (still) w.setNoAi(true);
    }

    public static void parade(net.minecraft.server.level.ServerLevel l, BlockPos at) {
        net.minecraft.world.item.Item[] tools = {net.minecraft.world.item.Items.IRON_AXE, net.minecraft.world.item.Items.IRON_HOE, net.minecraft.world.item.Items.IRON_PICKAXE};
        for (int i = 0; i < 6; i++) {
            Worker w = Wioska.WORKER.get().create(l);
            float yaw = i < 3 ? 180 : 0;
            w.moveTo(at.getX() + 0.5 + i * 1.3, at.getY(), at.getZ() + 0.5, yaw, 0);
            w.setYBodyRot(yaw);
            w.setYHeadRot(yaw);
            w.giveTool(new ItemStack(tools[i % 3]));
            w.setNoAi(true);
            l.addFreshEntity(w);
        }
    }

    private TestTools() {}
}
