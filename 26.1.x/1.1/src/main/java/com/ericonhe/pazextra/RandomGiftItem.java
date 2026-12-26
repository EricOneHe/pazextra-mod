package com.ericonhe.pazextra;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

public class RandomGiftItem extends Item {
	private static final Identifier SUN_ID = Identifier.parse("plantz:sun");

	// Item pool from Plants & Zombies 1.5.2 (superset of 1.5.1); entries missing
	// at runtime are filtered out, so the same code works on every target version.
	private static final String[] PLANTZ_POOL = {
			"all_star_spawn_egg", "almanac", "backup_dancer_spawn_egg", "baron_staff",
			"baron_von_bats_spawn_egg", "black_balloon", "black_mailbox", "blue_balloon",
			"blue_garden_gnome", "blue_mailbox", "blueprint", "bot_blueprint", "brain",
			"brainz_alloy", "brainz_alloy_block", "brainz_alloy_door", "brainz_alloy_fence",
			"brainz_alloy_slab", "brainz_alloy_stairs", "brainz_alloy_trapdoor", "brainz_flag",
			"brainzium", "brown_balloon", "brown_mailbox", "browncoat_spawn_egg", "coffin",
			"cone", "cyan_balloon", "cyan_mailbox", "digger_zombie_spawn_egg",
			"disco_zombie_spawn_egg", "door_shield", "ducky_tube", "dye_blaster",
			"electric_slide_spawn_egg", "electro_turret_spawn_egg", "engineer_zombie_spawn_egg",
			"football_helmet", "gardening_glove", "gargantuar_spawn_egg", "gnome_spawn_egg",
			"golden_garden_gnome", "grave_digger_spawn_egg", "gravestone", "gray_balloon",
			"gray_mailbox", "green_balloon", "green_garden_gnome", "green_mailbox",
			"imp_spawn_egg", "lawn_flamingo", "letter", "light_blue_balloon",
			"light_blue_mailbox", "light_gray_balloon", "light_gray_mailbox", "lime_balloon",
			"lime_mailbox", "magenta_balloon", "magenta_mailbox", "mail_collection_box",
			"mailbox", "music_disc_grassy_groove", "newspaper", "newspaper_zombie_spawn_egg",
			"orange_balloon", "orange_mailbox", "party_hat", "pink_balloon", "pink_mailbox",
			"pirate_captain_ghost_spawn_egg", "pirate_captain_spawn_egg", "plant_pot",
			"plant_pot_helmet", "plant_pot_minecart", "plantz_flag", "purple_balloon",
			"purple_mailbox", "ra_zombie_spawn_egg", "red_balloon", "red_garden_gnome",
			"red_mailbox", "reinforced_brainz_alloy_block", "reward_letter",
			"robo_zombie_spawn_egg", "roller_skates", "seed_packet", "soldier_zombie_spawn_egg",
			"sun_battery", "sun_bottle", "sun_staff", "super_brainz_spawn_egg", "taco",
			"time_machine", "treaded_brainz_alloy_block", "watering_can", "white_balloon",
			"yellow_balloon", "yellow_garden_gnome", "yellow_mailbox", "zen_plant_pot",
			"zombat_spawn_egg", "zombie_banner", "zombie_drone_spawn_egg",
			"zombie_goat_spawn_egg", "zombie_turret_spawn_egg", "zombie_yeti_spawn_egg"
	};

	private static final String[] VANILLA_POOL = {
			"diamond", "diamond_block", "emerald", "emerald_block", "golden_apple",
			"enchanted_golden_apple", "iron_ingot", "iron_block", "gold_ingot", "gold_block",
			"copper_ingot", "netherite_ingot", "netherite_scrap", "netherite_block",
			"ancient_debris", "ender_pearl", "ender_eye", "blaze_rod", "shulker_shell",
			"totem_of_undying", "elytra", "nether_star", "beacon", "experience_bottle",
			"saddle", "name_tag", "amethyst_shard", "redstone", "lapis_lazuli", "coal",
			"string", "bone", "gunpowder", "slime_ball", "glowstone_dust", "obsidian",
			"trident"
	};

	private static List<Item> cachedPool;

	public RandomGiftItem(Properties properties) {
		super(properties);
	}

	@Override
	public InteractionResult use(Level level, Player player, InteractionHand hand) {
		if (level.isClientSide()) {
			return InteractionResult.PASS;
		}
		if (!(level instanceof ServerLevel serverLevel)) {
			return InteractionResult.PASS;
		}

		int sunCost = serverLevel.getGameRules().get(PazExtraMain.GIFT_SUN_COST);
		if (trySpendSun(player, sunCost)) {
			ItemStack reward = new ItemStack(rollReward(level));
			// Inventory.add() empties the passed stack on success, so read the name first.
			Component rewardName = reward.getHoverName();
			if (!player.getInventory().add(reward)) {
				DropHelper.drop(player, reward);
			}
			player.sendSystemMessage(Component.translatable("message.pazextra.gift.success", rewardName));
			level.playSound(player, player.getX(), player.getY(), player.getZ(),
					SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 1.0F, 1.0F);
		} else {
			player.sendSystemMessage(Component.translatable("message.pazextra.gift.no_sun", sunCost));
			level.playSound(player, player.getX(), player.getY(), player.getZ(),
					SoundEvents.VILLAGER_NO, SoundSource.PLAYERS, 1.0F, 1.0F);
		}
		return InteractionResult.SUCCESS;
	}

	private static boolean trySpendSun(Player player, int sunCost) {
		if (sunCost <= 0) {
			return true;
		}
		Item sunItem = BuiltInRegistries.ITEM.getOptional(SUN_ID).orElse(null);
		if (sunItem == null) {
			return false;
		}

		List<ItemStack> items = player.getInventory().getNonEquipmentItems();
		int available = 0;
		for (ItemStack stack : items) {
			if (stack.getItem() == sunItem) {
				available += stack.getCount();
			}
		}
		if (available < sunCost) {
			return false;
		}

		int remaining = sunCost;
		for (ItemStack stack : items) {
			if (remaining <= 0) {
				break;
			}
			if (stack.getItem() == sunItem) {
				int take = Math.min(remaining, stack.getCount());
				stack.shrink(take);
				remaining -= take;
			}
		}
		return true;
	}

	private static Item rollReward(Level level) {
		List<Item> pool = cachedPool;
		if (pool == null || pool.isEmpty()) {
			pool = buildPool();
			cachedPool = pool;
		}
		return pool.get(level.getRandom().nextInt(pool.size()));
	}

	private static List<Item> buildPool() {
		List<Item> pool = new ArrayList<>();
		for (String id : PLANTZ_POOL) {
			BuiltInRegistries.ITEM.getOptional(Identifier.parse("plantz:" + id)).ifPresent(pool::add);
		}
		for (String id : VANILLA_POOL) {
			BuiltInRegistries.ITEM.getOptional(Identifier.parse("minecraft:" + id)).ifPresent(pool::add);
		}
		return pool;
	}
}
