package dev.singleplayer.chunkfinder;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class ChunkfinderScreen extends Screen {
    private static final int PANEL_WIDTH = 360;
    private static final int BUTTON_WIDTH = 156;
    private static final int BUTTON_HEIGHT = 24;

    private final BaseFinder finder;

    public ChunkfinderScreen(BaseFinder finder) {
        super(Text.literal("Singleplayer Chunkfinder"));
        this.finder = finder;
    }

    @Override
    protected void init() {
        clearChildren();
        int left = (width - PANEL_WIDTH) / 2;
        int top = Math.max(12, (height - 184) / 2);
        int gap = 8;
        int rightColumn = left + BUTTON_WIDTH + gap;

        addDrawableChild(ButtonWidget.builder(scanText(), button -> {
            finder.scanEnabled = !finder.scanEnabled;
            button.setMessage(scanText());
        }).dimensions(left, top, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(alertText(), button -> {
            finder.alertsEnabled = !finder.alertsEnabled;
            button.setMessage(alertText());
        }).dimensions(rightColumn, top, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        int y = top + BUTTON_HEIGHT + gap;
        addDrawableChild(ButtonWidget.builder(Text.literal("Radius  -"), button -> {
            finder.scanRadius = Math.max(1, finder.scanRadius - 1);
            button.setMessage(Text.literal("Radius  " + finder.scanRadius + " chunks"));
        }).dimensions(left, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Radius  " + finder.scanRadius + " chunks"), button -> {
            finder.scanRadius = Math.min(8, finder.scanRadius + 1);
            button.setMessage(Text.literal("Radius  " + finder.scanRadius + " chunks"));
        }).dimensions(rightColumn, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        y += BUTTON_HEIGHT + gap;
        addDrawableChild(ButtonWidget.builder(Text.literal("Top Y  -"), button -> {
            finder.maxY = Math.max(-32, finder.maxY - 16);
            button.setMessage(Text.literal("Top Y  " + finder.maxY));
        }).dimensions(left, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Top Y  " + finder.maxY), button -> {
            finder.maxY = Math.min(320, finder.maxY + 16);
            button.setMessage(Text.literal("Top Y  " + finder.maxY));
        }).dimensions(rightColumn, y, BUTTON_WIDTH, BUTTON_HEIGHT).build());

        y += BUTTON_HEIGHT + gap * 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("Close"), button -> close())
            .dimensions(left, y, PANEL_WIDTH, BUTTON_HEIGHT).build());
    }

    private Text scanText() {
        return Text.literal("Base scan  " + (finder.scanEnabled ? "ON" : "OFF"));
    }

    private Text alertText() {
        return Text.literal("Alerts  " + (finder.alertsEnabled ? "ON" : "OFF"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fillGradient(0, 0, width, height, 0xC0091118, 0xE00D1820);
        int left = (width - PANEL_WIDTH) / 2;
        int top = Math.max(12, (height - 184) / 2);
        context.fill(left, top - 28, left + PANEL_WIDTH, top + 160, 0xE5212C32);
        context.drawCenteredTextWithShadow(textRenderer, title, width / 2, top - 20, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
            Text.literal("Singleplayer only  |  scanning loaded chunks"),
            width / 2, top + 88, 0xFFB8C6C8);
        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
