package com.claudedebug.gui;

import com.claudedebug.client.ClaudeDebugClient;
import com.claudedebug.modules.DetectionModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;

import java.util.function.BooleanSupplier;

public class ClaudeClickGui extends Screen {
    private static final int PANEL_MAX_WIDTH = 460;
    private static final int PANEL_PADDING = 16;
    private static final int ROW_GAP = 8;
    private static final int ACCENT_ON = 0xFF72E6C1;
    private static final int ACCENT_OFF = 0xFFFF8294;
    private static final int ACCENT_CONTROL = 0xFF8EDFFF;

    private final DetectionModule mod = ClaudeDebugClient.detection;

    private int panelLeft;
    private int panelTop;
    private int panelRight;
    private int panelBottom;
    private int detectionHeadingY;
    private int displayHeadingY;
    private int renderYLabelY;
    private int scanRadiusLabelY;
    private int seedLabelY;
    private int labelWidth;

    public ClaudeClickGui() {
        super(Text.literal("Claude Debug Standalone"));
    }

    @Override
    protected void init() {
        clearChildren();

        int panelWidth = Math.min(PANEL_MAX_WIDTH, Math.max(1, this.width - 24));
        int columns = panelWidth < 380 ? 1 : 2;
        int innerWidth = Math.max(1, panelWidth - PANEL_PADDING * 2);
        int toggleRows = (8 + columns - 1) / columns;
        int contentRows = toggleRows + 4;
        int availableHeight = Math.max(1, this.height - 24);
        int rowHeight = Math.min(30,
            (availableHeight - 136 - (toggleRows + 1) * ROW_GAP) / contentRows);
        rowHeight = Math.max(18, rowHeight);

        int panelHeight = 136 + contentRows * rowHeight + (toggleRows + 1) * ROW_GAP;
        panelLeft = (this.width - panelWidth) / 2;
        panelTop = Math.max(8, (this.height - panelHeight) / 2);
        panelRight = panelLeft + panelWidth;
        panelBottom = panelTop + panelHeight;

        int contentLeft = panelLeft + PANEL_PADDING;
        int y = panelTop + 54;
        detectionHeadingY = y;
        y += 15;

        int toggleWidth = Math.max(1, (innerWidth - ROW_GAP * (columns - 1)) / columns);
        int toggleHeight = rowHeight;
        addToggle("Hidden Glass", () -> mod.detectGlass, () -> mod.detectGlass = !mod.detectGlass,
            contentLeft, y, toggleWidth, toggleHeight);
        addToggle("Underground Players", () -> mod.detectPlayers,
            () -> mod.detectPlayers = !mod.detectPlayers,
            contentLeft + (columns == 2 ? toggleWidth + ROW_GAP : 0), y,
            toggleWidth, toggleHeight);

        y += rowHeight + ROW_GAP;
        addToggle("Activity Signs", () -> mod.detectActivity,
            () -> mod.detectActivity = !mod.detectActivity,
            contentLeft, y, toggleWidth, toggleHeight);
        addToggle("Amethyst Scan", () -> mod.detectAmethyst,
            () -> mod.detectAmethyst = !mod.detectAmethyst,
            contentLeft + (columns == 2 ? toggleWidth + ROW_GAP : 0), y,
            toggleWidth, toggleHeight);

        y += rowHeight + ROW_GAP;
        addToggle("Underground Grass", () -> mod.detectGrass,
            () -> mod.detectGrass = !mod.detectGrass,
            contentLeft, y, toggleWidth, toggleHeight);
        addToggle("Single Layer Render", () -> mod.singleLayer,
            () -> mod.singleLayer = !mod.singleLayer,
            contentLeft + (columns == 2 ? toggleWidth + ROW_GAP : 0), y,
            toggleWidth, toggleHeight);

        y += rowHeight + ROW_GAP;
        addToggle("Underground Bases", () -> mod.detectUndergroundBases,
            () -> mod.detectUndergroundBases = !mod.detectUndergroundBases,
            contentLeft, y, toggleWidth, toggleHeight);
        addToggle("Detection Alerts", () -> mod.alertsEnabled,
            () -> mod.alertsEnabled = !mod.alertsEnabled,
            contentLeft + (columns == 2 ? toggleWidth + ROW_GAP : 0), y,
            toggleWidth, toggleHeight);

        y += rowHeight + ROW_GAP;
        seedLabelY = y;
        int seedLabelWidth = innerWidth * 30 / 100;
        TextFieldWidget seedInput = new TextFieldWidget(textRenderer,
            contentLeft + seedLabelWidth + ROW_GAP, y,
            Math.max(1, innerWidth - seedLabelWidth - ROW_GAP), rowHeight,
            Text.literal("World seed"));
        seedInput.setMaxLength(20);
        seedInput.setText(mod.worldSeed);
        seedInput.setChangedListener(value -> mod.worldSeed = value.trim());
        addDrawableChild(seedInput);

        y += rowHeight + 12;
        displayHeadingY = y;
        y += 15;

        labelWidth = innerWidth * 42 / 100;
        int controlWidth = Math.max(1, (innerWidth - labelWidth - ROW_GAP * 2) / 2);
        int minusX = contentLeft + labelWidth + ROW_GAP;
        int plusX = minusX + controlWidth + ROW_GAP;

        renderYLabelY = y;
        addGlassButton(Text.literal("-"), minusX, y, controlWidth, rowHeight, ACCENT_CONTROL,
            button -> mod.renderY = Math.max(-64, mod.renderY - 1));
        addGlassButton(Text.literal("+"), plusX, y, controlWidth, rowHeight, ACCENT_CONTROL,
            button -> mod.renderY = Math.min(64, mod.renderY + 1));

        y += rowHeight + ROW_GAP;
        scanRadiusLabelY = y;
        addGlassButton(Text.literal("-"), minusX, y, controlWidth, rowHeight, ACCENT_CONTROL,
            button -> mod.scanRadius = Math.max(1, mod.scanRadius - 1));
        addGlassButton(Text.literal("+"), plusX, y, controlWidth, rowHeight, ACCENT_CONTROL,
            button -> mod.scanRadius = Math.min(12, mod.scanRadius + 1));

        y += rowHeight + ROW_GAP;
        addGlassButton(Text.literal("Close  ·  Esc"), contentLeft, y, innerWidth, rowHeight,
            ACCENT_CONTROL, button -> close());
    }

    private void addToggle(String label, BooleanSupplier value, Runnable toggle,
                           int x, int y, int width, int height) {
        boolean enabled = value.getAsBoolean();
        addGlassButton(toggleText(label, enabled), x, y, width, height,
            enabled ? ACCENT_ON : ACCENT_OFF, widget -> {
                toggle.run();
                boolean updated = value.getAsBoolean();
                widget.setMessage(toggleText(label, updated));
                ((GlassButton) widget).setAccent(updated ? ACCENT_ON : ACCENT_OFF);
            });
    }

    private GlassButton addGlassButton(Text message, int x, int y, int width, int height,
                                       int accent, ButtonWidget.PressAction action) {
        GlassButton button = new GlassButton(x, y, width, height, message, action, accent);
        return addDrawableChild(button);
    }

    private Text toggleText(String label, boolean enabled) {
        return Text.literal(label + "  ")
            .append(Text.literal(enabled ? "ON" : "OFF")
                .formatted(enabled ? Formatting.GREEN : Formatting.RED));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fillGradient(0, 0, this.width, this.height, 0x76050A12, 0xA00B1420);

        context.fill(panelLeft + 4, panelTop + 6, panelRight + 4, panelBottom + 6, 0x50000000);
        context.fill(panelLeft - 1, panelTop - 1, panelRight + 1, panelBottom + 1, 0x806FEAFF);
        context.fillGradient(panelLeft, panelTop, panelRight, panelBottom,
            0xE42C394A, 0xE417202D);
        context.fill(panelLeft + 2, panelTop + 2, panelRight - 2, panelTop + 3, 0xA8FFFFFF);
        context.fill(panelLeft + 1, panelTop + 1, panelLeft + 2, panelBottom - 1, 0x6097EFFF);
        context.fill(panelRight - 2, panelTop + 1, panelRight - 1, panelBottom - 1, 0x406FEAFF);

        context.drawCenteredTextWithShadow(textRenderer,
            Text.literal("CLAUDE DEBUG").formatted(Formatting.WHITE),
            this.width / 2, panelTop + 13, 0xFFFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,
            Text.literal("STANDALONE  ·  RIGHT SHIFT TO TOGGLE  ·  ESC TO CLOSE")
                .formatted(Formatting.GRAY),
            this.width / 2, panelTop + 31, 0xFFB7C7D8);

        context.drawTextWithShadow(textRenderer,
            Text.literal("DETECTION").formatted(Formatting.AQUA),
            panelLeft + PANEL_PADDING, detectionHeadingY, 0xFF8EDFFF);
        context.drawTextWithShadow(textRenderer,
            Text.literal("DISPLAY").formatted(Formatting.AQUA),
            panelLeft + PANEL_PADDING, displayHeadingY, 0xFF8EDFFF);
        context.drawTextWithShadow(textRenderer,
            Text.literal("WORLD SEED").formatted(Formatting.WHITE),
            panelLeft + PANEL_PADDING, seedLabelY + 6, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer,
            Text.literal("RENDER Y  " + mod.renderY).formatted(Formatting.WHITE),
            panelLeft + PANEL_PADDING, renderYLabelY + 6, 0xFFFFFFFF);
        context.drawTextWithShadow(textRenderer,
            Text.literal("SCAN RADIUS  " + mod.scanRadius).formatted(Formatting.WHITE),
            panelLeft + PANEL_PADDING, scanRadiusLabelY + 6, 0xFFFFFFFF);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    private final class GlassButton extends ButtonWidget.Text {
        private int accent;

        private GlassButton(int x, int y, int width, int height,
                            net.minecraft.text.Text message,
                            PressAction action, int accent) {
            super(x, y, width, height, message, action, DEFAULT_NARRATION_SUPPLIER);
            this.accent = accent;
        }

        private void setAccent(int accent) {
            this.accent = accent;
        }

        @Override
        protected void drawIcon(DrawContext context, int mouseX, int mouseY, float delta) {
            int fill = !active ? 0x50333D49 : hovered ? 0xA04B667A : 0x70404F61;
            context.fill(getX(), getY() + 2, getRight(), getBottom() + 2, 0x38000000);
            context.fill(getX(), getY(), getRight(), getBottom(), fill);
            context.fillGradient(getX() + 1, getY() + 1, getRight() - 1,
                getY() + Math.max(2, getHeight() / 2), 0x42FFFFFF, 0x08FFFFFF);
            context.fill(getX(), getY(), getRight(), getY() + 1, 0x70FFFFFF);
            context.fill(getX(), getY(), getX() + 2, getBottom(), accent);
            context.fill(getX() + 2, getBottom() - 1, getRight(), getBottom(), 0x40FFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, getMessage(),
                getX() + getWidth() / 2, getY() + (getHeight() - 8) / 2, 0xFFFFFFFF);
        }
    }
}
