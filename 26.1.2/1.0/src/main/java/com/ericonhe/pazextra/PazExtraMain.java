package com.ericonhe.pazextra;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.serialization.Codec;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRuleCategory;
import net.minecraft.world.level.gamerules.GameRuleType;

public class PazExtraMain implements ModInitializer {
	public static final String MOD_ID = "pazextra";

	private static final Identifier GIFT_ID = Identifier.parse(MOD_ID + ":random_gift");

	public static final Item RANDOM_GIFT = Registry.register(
			BuiltInRegistries.ITEM,
			GIFT_ID,
			new RandomGiftItem(new Item.Properties()
					.setId(ResourceKey.create(BuiltInRegistries.ITEM.key(), GIFT_ID))
					.stacksTo(1))
	);

	// Sun spent per gift use; adjustable via /gamerule pazextra:gift_sun_cost <n>
	public static final GameRule<Integer> GIFT_SUN_COST = Registry.register(
			BuiltInRegistries.GAME_RULE,
			Identifier.parse(MOD_ID + ":gift_sun_cost"),
			new GameRule<>(GameRuleCategory.MISC, GameRuleType.INT,
					IntegerArgumentType.integer(0), (visitor, rule) -> visitor.visitInteger(rule),
					Codec.INT, Integer::intValue, 10, FeatureFlags.VANILLA_SET)
	);

	@Override
	public void onInitialize() {
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
			ServerPlayer player = handler.getPlayer();
			if (hasGift(player)) {
				return;
			}
			ItemStack gift = new ItemStack(RANDOM_GIFT);
			if (!player.getInventory().add(gift)) {
				DropHelper.drop(player, gift);
			}
		});
	}

	private static boolean hasGift(ServerPlayer player) {
		for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
			if (stack.getItem() == RANDOM_GIFT) {
				return true;
			}
		}
		return false;
	}
}
