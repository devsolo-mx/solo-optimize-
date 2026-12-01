package com.solo.optimization;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ParticleStatus;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/**
 * Solo Optimization - client-side FPS controller for low-end / mobile devices.
 * Made by Solo-Dev.
 */
public class SoloOptimization implements ClientModInitializer {

    public static final String CREDIT = "Made by Solo-Dev";
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    // ---------------------------------------------------------------- profiles
    public enum Profile {
        BALANCED("Balanced", 8, 6, ParticleStatus.DECREASED, 2, 1.0, 144),
        PVP("Competitive PvP", 6, 5, ParticleStatus.MINIMAL, 1, 0.75, 200),
        EXTREME("Extreme FPS", 4, 4, ParticleStatus.MINIMAL, 0, 0.5, 200),
        CUSTOM("Custom", 0, 0, ParticleStatus.MINIMAL, 0, 1.0, 0);

        public final String label;
        final int renderDistance, simDistance, blend, fps;
        final ParticleStatus particles;
        final double entityScale;

        Profile(String label, int rd, int sd, ParticleStatus p, int blend, double es, int fps) {
            this.label = label; this.renderDistance = rd; this.simDistance = sd;
            this.particles = p; this.blend = blend; this.entityScale = es; this.fps = fps;
        }

        public Profile next() {
            Profile[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    // ------------------------------------------------------------------ config
    public static class Config {
        public boolean master = true;
        public boolean firstRunDone = false;
        public Profile profile = Profile.PVP;
        public int fpsLimit = 200;          // 260 = unlimited
        public int targetFps = 90;          // adaptive render distance target
        public boolean adaptive = false;
        public boolean hud = true;
        public int baseRenderDistance = 6;  // adaptive never goes above this

        void validate() {
            if (profile == null) profile = Profile.PVP;
            fpsLimit = Math.max(30, Math.min(260, fpsLimit));
            targetFps = Math.max(30, Math.min(240, targetFps));
            baseRenderDistance = Math.max(4, Math.min(32, baseRenderDistance));
        }
    }

    public static Config config = new Config();

    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("solo_optimization.json");
    }

    public static void loadConfig() {
        try {
            Path p = configPath();
            if (Files.exists(p)) {
                Config c = GSON.fromJson(Files.readString(p), Config.class);
                if (c != null) config = c;
            }
        } catch (Throwable t) {
            System.err.println("[Solo Optimization] config load failed, using defaults: " + t);
            config = new Config();
        }
        config.validate();
    }

    public static void saveConfig() {
        try {
            config.validate();
            Files.writeString(configPath(), GSON.toJson(config));
        } catch (Throwable t) {
            System.err.println("[Solo Optimization] config save failed: " + t);
        }
    }

    // ------------------------------------------------------------ apply to game
    public static void applyProfile(Profile p) {
        if (p == Profile.CUSTOM) return;
        try {
            Options o = Minecraft.getInstance().options;
            o.renderDistance().set(p.renderDistance);
            o.simulationDistance().set(p.simDistance);
            o.particles().set(p.particles);
            o.cloudStatus().set(CloudStatus.OFF);
            o.entityShadows().set(false);
            o.biomeBlendRadius().set(p.blend);
            o.entityDistanceScaling().set(p.entityScale);
            o.framerateLimit().set(p.fps);
            o.save();
            config.fpsLimit = p.fps;
            config.baseRenderDistance = p.renderDistance;
            Stats.reset();
        } catch (Throwable t) {
            System.err.println("[Solo Optimization] applyProfile failed: " + t);
        }
    }

    public static void applyFpsLimit() {
        try {
            Options o = Minecraft.getInstance().options;
            o.framerateLimit().set(config.fpsLimit);
            o.save();
        } catch (Throwable t) {
            System.err.println("[Solo Optimization] applyFpsLimit failed: " + t);
        }
    }

    // --------------------------------------------------------------- frame stats
    public static final class Stats {
        private static final int N = 512;
        private static final long[] ring = new long[N];
        private static final long[] scratch = new long[N];
        private static int pos, count;
        private static long last, lastCalc;
        public static volatile double fps, avg, low1, ms;

        static void reset() { pos = 0; count = 0; last = 0; }

        static void frame() {
            long now = System.nanoTime();
            if (last != 0) {
                long dt = now - last;
                if (dt < 1_000_000_000L && dt > 0) {
                    ring[pos] = dt;
                    pos = (pos + 1) & (N - 1);
                    if (count < N) count++;
                }
            }
            last = now;
            if (now - lastCalc > 500_000_000L) { lastCalc = now; calc(); }
        }

        private static void calc() {
            int n = count;
            if (n < 10) return;
            long[] copy = scratch;
            long sum = 0;
            for (int i = 0; i < n; i++) { copy[i] = ring[i]; sum += copy[i]; }
            avg = 1e9 / ((double) sum / n);
            int recent = Math.min(30, n);
            long rs = 0;
            for (int i = 1; i <= recent; i++) rs += ring[(pos - i) & (N - 1)];
            double rAvg = (double) rs / recent;
            fps = 1e9 / rAvg;
            ms = rAvg / 1e6;
            Arrays.sort(copy, 0, n);
            int worst = Math.max(1, n / 100);
            long ws = 0;
            for (int i = 0; i < worst; i++) ws += copy[n - 1 - i];
            low1 = 1e9 / ((double) ws / worst);
        }
    }

    // ------------------------------------------------------------------ events
    private long lastAdapt = System.nanoTime();

    @Override
    public void onInitializeClient() {
        loadConfig();

        ClientLifecycleEvents.CLIENT_STARTED.register(mc -> {
            if (!config.firstRunDone) {
                applyProfile(config.profile);
                config.firstRunDone = true;
                saveConfig();
            }
        });

        HudRenderCallback.EVENT.register((g, delta) -> {
            Stats.frame();
            drawHud(g);
        });

        ClientTickEvents.END_CLIENT_TICK.register(this::adaptTick);

        ScreenEvents.AFTER_INIT.register((client, screen, w, h) -> {
            if (screen instanceof PauseScreen || screen instanceof TitleScreen) {
                Screens.getButtons(screen).add(
                    Button.builder(Component.literal("SOLO"), b -> client.setScreen(new SoloScreen(screen)))
                        .bounds(w - 64, 4, 60, 20).build());
            }
        });
    }

    private String hudText = "";
    private int hudWidth = 0;
    private long hudBuilt = 0;

    private void drawHud(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        if (!config.master || !config.hud || mc.options.hideGui) return;
        long now = System.nanoTime();
        if (now - hudBuilt > 500_000_000L || hudText.isEmpty()) {
            hudBuilt = now;
            Runtime rt = Runtime.getRuntime();
            long usedMb = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
            hudText = String.format("FPS %d | avg %d | 1%% %d | %.1fms | RAM %dMB | RD %d",
                (int) Stats.fps, (int) Stats.avg, (int) Stats.low1, Stats.ms, usedMb,
                mc.options.renderDistance().get());
            hudWidth = mc.font.width(hudText);
        }
        g.fill(2, 2, hudWidth + 8, 14, 0x90000000);
        g.drawString(mc.font, hudText, 5, 4, 0xFF00E5FF);
    }

    /** Adaptive render distance: lowers RD when FPS is below target, raises it back when there is headroom. */
    private void adaptTick(Minecraft mc) {
        if (!config.master || !config.adaptive || mc.level == null || mc.screen != null) return;
        long now = System.nanoTime();
        if (now - lastAdapt < 60_000_000_000L) return;          // max one change per 60s
        if (Stats.count < 200 || now - Stats.last > 2_000_000_000L) return;
        int cur = mc.options.renderDistance().get();
        int next = cur;
        if (Stats.avg < config.targetFps * 0.7 && cur > 4) next = cur - 1;
        else if (Stats.avg > config.targetFps * 1.35 && cur < config.baseRenderDistance) next = cur + 1;
        if (next != cur) {
            mc.options.renderDistance().set(next);
            Stats.reset();
        }
        lastAdapt = now;
    }
}
