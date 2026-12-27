package pl.drogi.client;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import pl.drogi.BoardBlockEntity;
import pl.drogi.BoardPayload;
import pl.drogi.BoardStyle;

/** Okno szyldu: nazwa, styl i podswietlenie, z podgladem. */
final class BoardScreen extends Screen {
    private final BoardBlockEntity be;
    private EditBox name;
    private int style;
    private boolean lit;
    private String text;

    BoardScreen(BoardBlockEntity be) {
        super(Component.translatable("block.drogi.szyld"));
        this.be = be;
        style = be.style;
        lit = be.lit;
        text = be.text;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 10;
        name = new EditBox(font, x, y, 200, 20, Component.literal("Nazwa"));
        name.setMaxLength(BoardBlockEntity.MAX);
        name.setValue(text);
        name.setHint(Component.literal("Wpisz nazwę budynku"));
        name.setResponder(s -> text = s);
        addRenderableWidget(name);
        setInitialFocus(name);
        addRenderableWidget(Button.builder(styleName(), b -> {
            BoardStyle old = BoardStyle.of(style);
            style = (style + 1) % BoardStyle.values().length;
            if (text.isBlank() || text.equals(old.name)) name.setValue(BoardStyle.of(style).name); // podpowiedz, dopoki nie ma wlasnej nazwy
            b.setMessage(styleName());
        }).bounds(x, y + 26, 98, 20).build());
        addRenderableWidget(Button.builder(light(), b -> {
            lit = !lit;
            b.setMessage(light());
        }).bounds(x + 102, y + 26, 98, 20).build());
        addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> save()).bounds(x, y + 52, 200, 20).build());
    }

    private Component styleName() {
        return Component.literal("Styl: " + BoardStyle.of(style).label);
    }

    private Component light() {
        return Component.literal("Światło: " + (lit ? "tak" : "nie"));
    }

    private void save() {
        PacketDistributor.sendToServer(new BoardPayload(be.getBlockPos(), text, style, lit));
        onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == 257 || key == 335) { // Enter
            save();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        super.render(g, mx, my, partial);
        BoardStyle s = BoardStyle.of(style);
        String shown = text.isBlank() ? "..." : text;
        int w = Math.max(120, font.width(shown) + (s.icon == null ? 16 : 40)), x = width / 2 - w / 2, y = height / 2 - 48;
        g.drawCenteredString(font, title, width / 2, y - 14, 0xFFFFFF);
        g.fill(x - 1, y - 1, x + w + 1, y + 25, 0xFF000000 | s.text);
        g.fill(x, y, x + w, y + 24, 0xFF000000 | s.board);
        if (s.icon != null) g.blit(BoardRenderer.icon(s), x + 4, y + 4, 0, 0, 16, 16, 16, 16);
        g.drawString(font, shown, x + (s.icon == null ? (w - font.width(shown)) / 2 : 24 + (w - 24 - font.width(shown)) / 2 - 2), y + 8, 0xFF000000 | s.text, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
