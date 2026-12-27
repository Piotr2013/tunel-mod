package pl.drogi.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import pl.drogi.PanelAction;
import pl.drogi.PanelState;
import pl.drogi.SecurityBlock;

/** Okno panelu ochrony: przyciski, urzadzenia z podgladem kamer i dziennik. */
final class PanelScreen extends Screen {
    private static final int W = 330, H = 212, ROWS = 7;
    private final BlockPos pos;
    private CompoundTag data;
    private int page;
    private int ticks;

    PanelScreen(BlockPos pos, CompoundTag data) {
        super(Component.translatable("block.drogi.panel_ochrony"));
        this.pos = pos;
        this.data = data;
    }

    static void receive(PanelState s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof PanelScreen p && p.pos.equals(s.pos())) {
            p.data = s.data();
            p.rebuildWidgets();
        } else if (s.open()) mc.setScreen(new PanelScreen(s.pos(), s.data()));
    }

    private void send(PanelAction.Type a) {
        PacketDistributor.sendToServer(new PanelAction(pos, a.ordinal()));
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2;
    }

    private List<CompoundTag> devices() {
        List<CompoundTag> out = new ArrayList<>();
        data.getList("urzadzenia", Tag.TAG_COMPOUND).forEach(t -> out.add((CompoundTag) t));
        return out;
    }

    @Override
    protected void init() {
        int x = left() + 8, y = top() + 40;
        boolean armed = data.getBoolean("uzbrojony"), locked = data.getBoolean("blokada"), alarm = data.getInt("alarm") > 0;
        button(x, y, armed ? "Rozbrój ochronę" : "Uzbrój ochronę", PanelAction.Type.ARM);
        button(x, y + 22, locked ? "Odblokuj drzwi" : "Zablokuj drzwi", PanelAction.Type.LOCK);
        button(x, y + 44, alarm ? "Wycisz alarm" : "Włącz alarm", PanelAction.Type.ALARM);
        button(x, y + 66, "Nowa karta", PanelAction.Type.CARD);
        List<CompoundTag> all = devices();
        int pages = Math.max(1, (all.size() + ROWS - 1) / ROWS);
        page = Math.min(page, pages - 1);
        for (int i = 0; i < ROWS && page * ROWS + i < all.size(); i++) {
            CompoundTag d = all.get(page * ROWS + i);
            if (d.getInt("co") != SecurityBlock.Kind.CAMERA.ordinal()) continue;
            BlockPos cam = BlockPos.of(d.getLong("gdzie"));
            String name = d.getString("nazwa");
            addRenderableWidget(Button.builder(Component.literal("Podgląd"), b -> {
                onClose();
                CameraView.start(cam, name);
            }).bounds(left() + W - 58, top() + 41 + i * 15, 50, 14).build());
        }
        if (pages > 1) {
            addRenderableWidget(Button.builder(Component.literal("Dalej (" + (page + 1) + "/" + pages + ")"), b -> {
                page = (page + 1) % pages;
                rebuildWidgets();
            }).bounds(left() + W - 78, top() + 22, 70, 14).build());
        }
    }

    private void button(int x, int y, String text, PanelAction.Type a) {
        addRenderableWidget(Button.builder(Component.literal(text), b -> send(a)).bounds(x, y, 104, 20).build());
    }

    @Override
    public void tick() {
        if (++ticks % 20 == 0) send(PanelAction.Type.REFRESH);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        boolean alarm = data.getInt("alarm") > 0, armed = data.getBoolean("uzbrojony");
        int accent = alarm ? ticks / 5 % 2 == 0 ? 0xFFFF3B30 : 0xFF8A1A14 : armed ? 0xFF35C46A : 0xFF4A90D9;
        g.fill(x - 2, y - 2, x + W + 2, y + H + 2, accent);
        g.fill(x, y, x + W, y + H, 0xFF10161F);
        g.fill(x, y, x + W, y + 18, 0xFF1C2735);
        g.drawString(font, title, x + 8, y + 5, 0xFFFFFFFF, false);
        String status = alarm ? "ALARM! " + data.getInt("alarm") / 20 + " s" : armed ? "UZBROJONY" : "WYŁĄCZONY";
        g.drawString(font, status, x + W - 8 - font.width(status), y + 5, accent, false);
        g.drawString(font, data.getBoolean("blokada") ? "§cDrzwi zablokowane" : "§aDrzwi na kartę", x + 8, y + 26, 0xFFFFFFFF, false);
        List<CompoundTag> all = devices();
        g.drawString(font, "Urządzenia (" + all.size() + ")", x + 122, y + 26, 0xFF8FB4D8, false);
        for (int i = 0; i < ROWS; i++) {
            int ry = y + 40 + i * 15;
            g.fill(x + 118, ry, x + W - 6, ry + 14, i % 2 == 0 ? 0xFF18212D : 0xFF141C27);
            if (page * ROWS + i >= all.size()) continue;
            CompoundTag d = all.get(page * ROWS + i);
            boolean cam = d.getInt("co") == SecurityBlock.Kind.CAMERA.ordinal();
            String line = d.getString("nazwa") + ": §7" + d.getString("stan");
            g.drawString(font, font.plainSubstrByWidth(line, cam ? 146 : 200), x + 122, ry + 3, 0xFFFFFFFF, false);
        }
        g.fill(x + 6, y + 148, x + W - 6, y + H - 6, 0xFF0A0E14);
        g.drawString(font, "Dziennik", x + 10, y + 151, 0xFF8FB4D8, false);
        var log = data.getList("dziennik", Tag.TAG_STRING);
        for (int i = 0; i < Math.min(4, log.size()); i++) g.drawString(font, font.plainSubstrByWidth(log.getString(i), W - 24), x + 10, y + 162 + i * 10, i == 0 ? 0xFFFFFFFF : 0xFF9AA7B5, false);
        if (log.isEmpty()) g.drawString(font, "Spokojnie, nic się nie dzieje.", x + 10, y + 162, 0xFF9AA7B5, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
