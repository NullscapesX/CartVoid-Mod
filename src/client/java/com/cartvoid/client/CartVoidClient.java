package com.cartvoid.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.fabricmc.loader.api.FabricLoader;

public final class CartVoidClient implements ClientModInitializer {
	public static final Logger LOGGER = LoggerFactory.getLogger("cartvoid");

	@Override
	public void onInitializeClient() {
		VoidConfig.logger = LOGGER::info;
		VoidConfig.init(FabricLoader.getInstance().getConfigDir().resolve("cartvoid.properties"));

		// Watches TNT minecarts and measures the crater when one explodes.
		ClientTickEvents.END_CLIENT_TICK.register(CartTracker::onClientTick);
		// Draws the black void faces.
		LevelRenderEvents.BEFORE_TRANSLUCENT_TERRAIN.register(CraterRenderer::render);

		LOGGER.info("[cartvoid] loaded");
	}

	static void debug(String message) {
		if (VoidConfig.get().debugLog) {
			LOGGER.info("[cartvoid] {}", message);
		}
	}
}
