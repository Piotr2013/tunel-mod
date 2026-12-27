package pl.drogi;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.state.BlockState;

/** Pomoc dla Fotki. Nie trafia do gotowego .jar. */
public final class LicenseHelp {
    public static void drive(ServerLevel l, Vehicle v) {
        var m = EntityType.VILLAGER.create(l);
        m.moveTo(v.getX(), v.getY(), v.getZ(), 0, 0);
        l.addFreshEntity(m);
        if (v.kind == Kind.POLICE) PoliceBadgeItem.hire(m);
        v.hire(m);
    }

    public static void arm(ServerLevel l, BlockPos p, BlockState s) {
        GatePostBlock.growArm(l, p, s);
    }

    public static void staff(ServerLevel l, BlockPos post, BlockPos at) {
        var m = EntityType.VILLAGER.create(l);
        m.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        l.addFreshEntity(m);
        Staff.hire(m, post);
    }

    public static int money(net.minecraft.world.entity.player.Player p) {
        return Money.count(p.getInventory());
    }

    public static void jailed(ServerLevel l, BlockPos post, BlockPos at) {
        Staff s = Drogi.STAFF.get().create(l);
        s.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 180, 0);
        s.become(Staff.Role.JAILED, post);
        l.addFreshEntity(s);
    }

    public static void open(ServerLevel l, BlockPos at, net.minecraft.world.entity.player.Player p) {
        ((ShopBlockEntity) l.getBlockEntity(at)).open(p);
    }

    /** Po jednym pracowniku z kazdego zawodu, bez ruchu. */
    public static void parade(ServerLevel l, BlockPos at) {
        int i = 0;
        for (Staff.Role r : Staff.Role.values()) for (int back = 0; back < 2; back++) {
            Staff s = Drogi.STAFF.get().create(l);
            float yaw = back == 0 ? 180 : 0;
            s.moveTo(at.getX() + 0.5 + i * 1.3, at.getY() + back * 2.6, at.getZ() + 0.5 + back * 2, yaw, 0);
            s.setYBodyRot(yaw);
            s.setYHeadRot(yaw);
            s.become(r, at);
            s.setCustomName(null);
            s.setNoAi(true);
            s.setNoGravity(true);
            l.addFreshEntity(s);
            if (back == 1) i++;
        }
    }
}
