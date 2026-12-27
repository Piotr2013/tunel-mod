package pl.drogi.client;

import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;
import pl.drogi.DeviceBlockEntity;
import pl.drogi.SecurityBlock;

/** Podglad z kamery: obraz widac oczami kamery, Shift konczy. */
final class CameraView {
    @Nullable private static ArmorStand eye;
    private static BlockPos pos = BlockPos.ZERO;
    private static String name = "";
    private static int age;

    static void init() {
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderHandEvent e) -> e.setCanceled(eye != null || e.isCanceled()));
        NeoForge.EVENT_BUS.addListener((RenderGuiEvent.Post e) -> hud(e.getGuiGraphics()));
    }

    static void start(BlockPos at, String label) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockState(at).getBlock() instanceof SecurityBlock)) return;
        pos = at;
        name = label;
        age = 0;
        var d = mc.level.getBlockState(at).getValue(SecurityBlock.FACING);
        Vec3 lens = DeviceBlockEntity.lens(at, d);
        ArmorStand s = new ArmorStand(mc.level, lens.x, lens.y, lens.z);
        s.moveTo(lens.x + d.getStepX() * 0.25, lens.y - s.getEyeHeight(), lens.z + d.getStepZ() * 0.25, d.toYRot(), 22);
        s.setYHeadRot(d.toYRot());
        s.yHeadRotO = d.toYRot();
        eye = s;
        mc.setCameraEntity(s);
    }

    static void stop() {
        Minecraft mc = Minecraft.getInstance();
        eye = null;
        if (mc.player != null) mc.setCameraEntity(mc.player);
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (eye == null) return;
        age++;
        if (mc.player == null || mc.level == null) {
            eye = null;
            return;
        }
        boolean broken = !(mc.level.getBlockState(pos).getBlock() instanceof SecurityBlock);
        if (broken || mc.player.hurtTime > 0 || age > 5 && mc.options.keyShift.isDown() || mc.getCameraEntity() != eye) stop();
    }

    private static void hud(GuiGraphics g) {
        if (eye == null) return;
        Minecraft mc = Minecraft.getInstance();
        int w = g.guiWidth(), h = g.guiHeight();
        for (int y = 0; y < h; y += 3) g.fill(0, y, w, y + 1, 0x16000000);
        g.drawString(mc.font, (age / 10 % 2 == 0 ? "§c● " : "  ") + "§f" + name, 10, 10, 0xFFFFFFFF);
        String t = "Shift: wyjście";
        g.drawString(mc.font, t, w - 10 - mc.font.width(t), 10, 0xFFFFFFFF);
        for (int i = 0; i < 4; i++) { // narozniki kadru
            int x = i % 2 == 0 ? 6 : w - 26, y = i < 2 ? 6 : h - 8;
            g.fill(x, y, x + 20, y + 1, 0xCCFFFFFF);
        }
    }

    private CameraView() {}
}
