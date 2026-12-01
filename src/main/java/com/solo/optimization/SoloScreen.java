package com.solo.optimization;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Solo Optimization settings screen. */
public class SoloScreen extends Screen {

    private static final int[] FPS_STEPS = {60, 90, 120, 144, 165, 200, 240, 260};
    private static final int[] TARGET_STEPS = {60, 90, 120, 144};

    private final Screen parent;
    private Button bMaster, bProfile, bFps, bTarget, bAdaptive, bHud;

    public SoloScreen(Screen parent) {
        super(Component.literal("Solo Optimization"));
        this.parent = parent;
    }

    private static int nextStep(int[] steps, int cur) {
        for (int s : steps) if (s > cur) return s;
        return steps[0];
    }

    @Override
    protected void init() {
        SoloOptimization.Config c = SoloOptimization.config;
        int colW = 150, gap = 6;
        int x0 = this.width / 2 - colW - gap / 2;
        int x1 = this.width / 2 + gap / 2;
        int scale = this.height >= 260 ? 2 : 1;
        int y0 = 8 + 32 * scale + 10;
        int step = 24;

        bMaster = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.master = !c.master; refresh();
        }).bounds(x0, y0, colW, 20).build());

        bProfile = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.profile = c.profile.next();
            SoloOptimization.applyProfile(c.profile);
            refresh();
        }).bounds(x1, y0, colW, 20).build());

        bFps = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.fpsLimit = nextStep(FPS_STEPS, c.fpsLimit);
            SoloOptimization.applyFpsLimit();
            refresh();
        }).bounds(x0, y0 + step, colW, 20).build());

        bTarget = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.targetFps = nextStep(TARGET_STEPS, c.targetFps); refresh();
        }).bounds(x1, y0 + step, colW, 20).build());

        bAdaptive = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.adaptive = !c.adaptive; refresh();
        }).bounds(x0, y0 + step * 2, colW, 20).build());

        bHud = addRenderableWidget(Button.builder(Component.empty(), b -> {
            c.hud = !c.hud; refresh();
        }).bounds(x1, y0 + step * 2, colW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Reset to Profile"), b -> {
            SoloOptimization.applyProfile(c.profile); refresh();
        }).bounds(x0, y0 + step * 3, colW, 20).build());

        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose())
            .bounds(x1, y0 + step * 3, colW, 20).build());

        refresh();
    }

    private void refresh() {
        SoloOptimization.Config c = SoloOptimization.config;
        bMaster.setMessage(Component.literal("Optimizations: " + (c.master ? "ON" : "OFF")));
        bProfile.setMessage(Component.literal("Profile: " + c.profile.label));
        bFps.setMessage(Component.literal("FPS Limit: " + (c.fpsLimit >= 260 ? "Unlimited" : String.valueOf(c.fpsLimit))));
        bTarget.setMessage(Component.literal("Target FPS: " + c.targetFps));
        bAdaptive.setMessage(Component.literal("Adaptive Distance: " + (c.adaptive ? "ON" : "OFF")));
        bHud.setMessage(Component.literal("FPS HUD: " + (c.hud ? "ON" : "OFF")));
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        g.fillGradient(0, 0, this.width, this.height, 0xFF05080F, 0xFF0A1830);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);

        int scale = this.height >= 260 ? 2 : 1;
        int lx = 8, ly = 8, size = 32 * scale;
        g.fill(lx - 1, ly - 1, lx + size + 1, ly + size + 1, 0xFF00E5FF);
        for (int y = 0; y < 32; y++) {
            for (int x = 0; x < 32; x++) {
                int px = lx + x * scale, py = ly + y * scale;
                g.fill(px, py, px + scale, py + scale, LogoData.color(x, y));
            }
        }

        int tx = lx + size + 10;
        g.drawString(this.font, "SOLO OPTIMIZATION", tx, ly + 4, 0xFF00E5FF);
        g.drawString(this.font, "FPS booster for mobile - Fabric 1.21.11", tx, ly + 18, 0xFF8FB4FF);
        g.drawString(this.font,
            String.format("FPS %d | avg %d | 1%% low %d", (int) SoloOptimization.Stats.fps,
                (int) SoloOptimization.Stats.avg, (int) SoloOptimization.Stats.low1),
            tx, ly + 32, 0xFFFFFFFF);

        String credit = SoloOptimization.CREDIT;
        g.drawString(this.font, credit, (this.width - this.font.width(credit)) / 2, this.height - 12, 0xFF00B8FF);
    }

    @Override
    public void onClose() {
        SoloOptimization.saveConfig();
        if (this.minecraft != null) this.minecraft.setScreen(parent);
    }
}
