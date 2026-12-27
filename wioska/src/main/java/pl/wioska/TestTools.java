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

    private TestTools() {}
}
