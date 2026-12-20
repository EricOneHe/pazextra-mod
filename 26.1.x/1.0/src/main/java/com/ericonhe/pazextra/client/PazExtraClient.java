package com.ericonhe.pazextra.client;

import com.ericonhe.pazextra.PazExtraMain;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.model.loading.v1.ModelLoadingPlugin;
import net.minecraft.resources.Identifier;

public final class PazExtraClient implements ClientModInitializer {
	public static final Identifier GIFT_MODEL_ID = Identifier.parse(PazExtraMain.MOD_ID + ":item/random_gift");

	@Override
	public void onInitializeClient() {
		ModelLoadingPlugin.register(pluginContext ->
				pluginContext.modifyModelOnLoad().register((model, context) ->
						GIFT_MODEL_ID.equals(context.id()) ? new GiftModel(model) : model));
	}
}
