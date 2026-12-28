package pl.drogi.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import pl.drogi.LetterItem;

/** Pierwsza strona gazety. */
final class GazetteScreen extends Screen {
    private static final int W = 270, H = 204, INK = 0xFF2A2622, GREY = 0xFF6E665A;
    private final CompoundTag data;

    GazetteScreen(ItemStack s) {
        super(Component.translatable("item.drogi.gazeta"));
        data = LetterItem.data(s);
    }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(width / 2 - 60, (height + H) / 2 - 6, 120, 18).build());
    }

    private int text(GuiGraphics g, String s, int x, int y, int w, int max, int color, boolean bold) {
        List<FormattedCharSequence> lines = font.split(Component.literal(s).withStyle(st -> st.withBold(bold)), w);
        for (int i = 0; i < Math.min(max, lines.size()); i++) g.drawString(font, lines.get(i), x, y + i * 9, color, false);
        return y + Math.min(max, lines.size()) * 9;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = (width - W) / 2, y = (height - H) / 2 - 12;
        g.fill(x + 3, y + 3, x + W + 3, y + H + 3, 0x66000000);
        g.fill(x, y, x + W, y + H, 0xFFEDE8DA);
        g.pose().pushPose();
        g.pose().translate(x + W / 2.0F, y + 7, 0);
        g.pose().scale(2, 2, 1);
        String name = "GŁOS KABLOWA";
        g.drawString(font, name, -font.width(name) / 2, 0, INK, false);
        g.pose().popPose();
        g.fill(x + 8, y + 26, x + W - 8, y + 27, INK);
        g.drawString(font, "Dzień " + Math.max(1, data.getLong("dzien")), x + 10, y + 30, GREY, false);
        String right = "Pogoda: " + data.getString("pogoda");
        g.drawString(font, right, x + W - 10 - font.width(right), y + 30, GREY, false);
        g.fill(x + 8, y + 41, x + W - 8, y + 42, INK);
        var news = data.getList("wiesci", Tag.TAG_STRING);
        if (news.isEmpty()) {
            text(g, "Ten numer jeszcze się drukuje. Otwórz gazetę za chwilę.", x + 10, y + 48, W - 20, 3, INK, true);
            return;
        }
        int at = text(g, news.getString(0), x + 10, y + 47, W - 20, 3, INK, true) + 4;
        for (int i = 1; i < news.size() && at < y + H - 62; i++) {
            g.fill(x + 10, at + 3, x + 12, at + 5, 0xFFB01E2E);
            at = text(g, news.getString(i), x + 16, at, W - 26, 2, INK, false) + 3;
        }
        int foot = y + H - 44, half = (W - 24) / 2;
        g.fill(x + 8, foot - 12, x + W - 8, foot - 11, GREY);
        text(g, data.getString("miasto"), x + 10, foot - 9, W - 20, 1, GREY, false);
        g.fill(x + 8, foot + 2, x + 8 + half, foot + 38, 0xFFDDD5BF);
        text(g, data.getString("zart"), x + 11, foot + 5, half - 6, 4, INK, false);
        g.fill(x + W - 8 - half, foot + 2, x + W - 8, foot + 38, 0xFFB01E2E);
        text(g, data.getString("reklama"), x + W - 5 - half, foot + 7, half - 6, 3, 0xFFFFF6E0, true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
