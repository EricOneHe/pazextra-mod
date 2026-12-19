package com.ericonhe.pazextra.client;

import com.mojang.blaze3d.platform.Transparency;

import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;

/** Builds the MaterialInfo for the gift quads; the factory signature differs between 26.1.x and 26.3. */
final class GiftMaterialHelper {
	private GiftMaterialHelper() {
	}

	static BakedQuad.MaterialInfo create(Material.Baked material) {
		// tintIndex -1 = untinted, no shade direction override (null = use the quad direction),
		// lightEmission = 0. TRANSPARENT (cutout, no blending) picks the cutout item sheet;
		// the texture alpha is 0/255.
		return BakedQuad.MaterialInfo.of(material, Transparency.TRANSPARENT, -1, null, 0);
	}
}
