package com.claudedebug.gui;

import com.claudedebug.client.ClaudeDebugClient;
import com.claudedebug.modules.DetectionModule;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.SliderWidget;
import net.minecraft.text.Text;

/**
 * Simple but functional ClickGUI.
 * Opens with the keybind (default Right Shift).
 * Fully independent of Meteor.
 */
public class ClaudeClickGui extends Screen {

    private final DetectionModule mod = ClaudeDebugClient.detection;

    public ClaudeClickGui() {
        super(Text.literal("Claude Debug"));
    }

    @Override
    protected void init() {
        int centerX = this.width / 2;
        int y = 40;
        int w = 220;
        int h = 20;
        int gap = 24;

        // Toggle buttons
        addDrawableChild(ButtonWidget.builder(
            Text.literal("Hidden Glass: " + onOff(mod.detectGlass)),
            b -> {
                mod.detectGlass = !mod.detectGlass;
                b.setMessage(Text.literal("Hidden Glass: " + onOff(mod.detectGlass)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Underground Players: " + onOff(mod.detectPlayers)),
            b -> {
                mod.detectPlayers = !mod.detectPlayers;
                b.setMessage(Text.literal("Underground Players: " + onOff(mod.detectPlayers)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Activity Signs: " + onOff(mod.detectActivity)),
            b -> {
                mod.detectActivity = !mod.detectActivity;
                b.setMessage(Text.literal("Activity Signs: " + onOff(mod.detectActivity)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Amethyst Scan: " + onOff(mod.detectAmethyst)),
            b -> {
                mod.detectAmethyst = !mod.detectAmethyst;
                b.setMessage(Text.literal("Amethyst Scan: " + onOff(mod.detectAmethyst)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Underground Grass: " + onOff(mod.detectGrass)),
            b -> {
                mod.detectGrass = !mod.detectGrass;
                b.setMessage(Text.literal("Underground Grass: " + onOff(mod.detectGrass)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Single Layer Render: " + onOff(mod.singleLayer)),
            b -> {
                mod.singleLayer = !mod.singleLayer;
                b.setMessage(Text.literal("Single Layer Render: " + onOff(mod.singleLayer)));
            }).dimensions(centerX - w/2, y, w, h).build());
        y += gap + 10;

        // Simple Y level control via buttons
        addDrawableChild(ButtonWidget.builder(
            Text.literal("Render Y: " + mod.renderY + "  [-]"),
            b -> {
                mod.renderY = Math.max(-64, mod.renderY - 1);
                b.setMessage(Text.literal("Render Y: " + mod.renderY + "  [-]"));
            }).dimensions(centerX - w/2, y, w/2 - 4, h).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("[+]"),
            b -> {
                mod.renderY = Math.min(64, mod.renderY + 1);
            }).dimensions(centerX + 4, y, w/2 - 4, h).build());
        y += gap;

        addDrawableChild(ButtonWidget.builder(
            Text.literal("Scan Radius: " + mod.scanRadius + "  [-]"),
            b -> {
                mod.scanRadius = Math.max(1, mod.scanRadius - 1);
                b.setMessage(Text.literal("Scan Radius: " + mod.scanRadius + "  [-]"));
            }).dimensions(centerX - w/2, y, w/2 - 4, h).build());

        addDrawableChild(ButtonWidget.builder(
            Text.literal("[+]"),
            b -> {
                mod.scanRadius = Math.min(12, mod.scanRadius + 1);
            }).dimensions(centerX + 4, y, w/2 - 4, h).build());
        y += gap + 15;

        // Close button
        addDrawableChild(ButtonWidget.builder(
            Text.literal("Close (or press key again)"),
            b -> close()
        ).dimensions(centerX - w/2, y, w, h).build());
    }

    private String onOff(boolean v) {
        return v ? "§aON" : "§cOFF";
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        // Dark background
        context.fill(0, 0, this.width, this.height, 0xCC000000);

        // Title
        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("§6Claude Debug §7– Standalone"),
            this.width / 2, 15, 0xFFFFFF);

        context.drawCenteredTextWithShadow(this.textRenderer,
            Text.literal("§8Keybind is in Minecraft Controls menu (default Right Shift)"),
            this.width / 2, this.height - 20, 0xAAAAAA);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false; // keep the world running
    }
}