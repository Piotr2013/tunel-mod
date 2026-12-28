package pl.drogi.client;

import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import pl.drogi.LetterItem;
import pl.drogi.LetterPayload;

/** Kartka listu: pisanie wlasnego albo czytanie odebranego. */
final class LetterScreen extends Screen {
    private static final int W = 230, H = 170;
    private final CompoundTag data;
    private final boolean offhand;
    private final boolean received;
    private String text;

    LetterScreen(ItemStack s, InteractionHand hand) {
        super(Component.translatable("item.drogi.list"));
        data = LetterItem.data(s);
        offhand = hand == InteractionHand.OFF_HAND;
        received = data.getBoolean("odebrany");
        text = data.getString("tekst");
    }

    private int left() {
        return (width - W) / 2;
    }

    private int top() {
        return (height - H) / 2 - 10;
    }

    @Override
    protected void init() {
        int x = left(), y = top();
        if (received) {
            addRenderableWidget(Button.builder(Component.literal("Odpisz"), b -> {
                PacketDistributor.sendToServer(new LetterPayload(offhand, "", true));
                onClose();
            }).bounds(x, y + H + 6, 113, 20).build());
            addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> onClose()).bounds(x + 117, y + H + 6, 113, 20).build());
            return;
        }
        MultiLineEditBox box = new MultiLineEditBox(font, x + 10, y + 34, W - 20, H - 56, Component.literal("Napisz coś miłego, zaproś albo zapytaj..."), title);
        box.setCharacterLimit(LetterItem.MAX);
        box.setValue(text);
        box.setValueListener(s -> text = s);
        addRenderableWidget(box);
        setInitialFocus(box);
        addRenderableWidget(Button.builder(Component.literal("Zapisz list"), b -> {
            PacketDistributor.sendToServer(new LetterPayload(offhand, text, false));
            onClose();
        }).bounds(x, y + H + 6, W, 20).build());
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float partial) {
        super.renderBackground(g, mx, my, partial);
        int x = left(), y = top();
        g.fill(x - 1, y - 1, x + W + 1, y + H + 1, 0xFF6B5638);
        g.fill(x, y, x + W, y + H, 0xFFF4EAD0);
        for (int i = 0; i < W / 10; i++) g.fill(x + i * 10, y, x + i * 10 + 5, y + 3, i % 2 == 0 ? 0xFFC83232 : 0xFF2F5FB0); // brzeg koperty
        String who = received ? "Od: " + data.getString("od_kto") : data.contains("do_kto") ? "Do: " + data.getString("do_kto") : "Do: ? (kliknij listem osobę)";
        g.drawString(font, who, x + 10, y + 12, 0xFF3A2C1A, false);
        g.fill(x + W - 34, y + 8, x + W - 12, y + 30, 0xFFF2C230); // znaczek
        g.fill(x + W - 31, y + 11, x + W - 15, y + 27, 0xFF1E3C82);
        g.drawCenteredString(font, "2", x + W - 23, y + 15, 0xFFFFFF);
        if (!received) return;
        List<FormattedCharSequence> lines = font.split(Component.literal(text), W - 24);
        for (int i = 0; i < Math.min(13, lines.size()); i++) g.drawString(font, lines.get(i), x + 12, y + 38 + i * 10, 0xFF3A2C1A, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
