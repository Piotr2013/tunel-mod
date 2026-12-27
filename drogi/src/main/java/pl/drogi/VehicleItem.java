package pl.drogi;

import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class VehicleItem extends Item {
    private final Kind kind;

    public VehicleItem(Properties p, Kind kind) {
        super(p);
        this.kind = kind;
    }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level level = c.getLevel();
        if (level.isClientSide) return InteractionResult.SUCCESS;
        Vehicle v = kind.type().create(level);
        if (v == null) return InteractionResult.FAIL;
        Vec3 at = Vec3.atBottomCenterOf(c.getClickedPos().relative(c.getClickedFace()));
        v.moveTo(at.x, at.y, at.z, c.getHorizontalDirection().toYRot(), 0);
        if (kind == Kind.VAN) v.setColor(0x2B3A4A);
        if (kind == Kind.TRUCK) v.setColor(0x2F6FB5);
        if (!level.noCollision(v, v.getBoundingBox().deflate(0.05))) {
            if (c.getPlayer() != null) c.getPlayer().displayClientMessage(Component.literal("§cZa mało miejsca na pojazd"), true);
            return InteractionResult.FAIL;
        }
        level.addFreshEntity(v);
        c.getItemInHand().consume(1, c.getPlayer());
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack s, TooltipContext c, List<Component> t, TooltipFlag f) {
        t.add(Component.translatable("tooltip.drogi.pojazd"));
    }
}
