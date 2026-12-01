package com.solo.optimization;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.server.level.ParticleStatus;

import java.nio.file.Files;
import java.nio.file.Path;

public class SoloOptimization implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientLifecycleEvents.CLIENT_STARTED.register(this::applyOnce);
    }

    private void applyOnce(Minecraft mc) {
        try {
            Path flag = FabricLoader.getInstance().getConfigDir().resolve("solo_optimization.applied");
            if (Files.exists(flag)) return;

            Options o = mc.options;
            o.renderDistance().set(6);
            o.simulationDistance().set(5);
            o.particles().set(ParticleStatus.MINIMAL);
            o.cloudStatus().set(CloudStatus.OFF);
            o.entityShadows().set(false);
            o.biomeBlendRadius().set(1);
            o.framerateLimit().set(120);
            o.entityDistanceScaling().set(0.75);
            o.save();

            Files.writeString(flag, "Delete this file to re-apply Solo Optimization settings.");
        } catch (Throwable t) {
            System.err.println("[Solo Optimization] settings apply nahi hui: " + t);
        }
    }
}
