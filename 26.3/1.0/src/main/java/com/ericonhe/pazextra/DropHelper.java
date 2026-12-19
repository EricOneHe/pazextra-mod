package com.ericonhe.pazextra;

import net.minecraft.util.Prediction;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public final class DropHelper {
	private DropHelper() {
	}

	public static void drop(Player player, ItemStack stack) {
		player.drop(stack, false, Prediction.SERVER_ONLY);
	}
}
