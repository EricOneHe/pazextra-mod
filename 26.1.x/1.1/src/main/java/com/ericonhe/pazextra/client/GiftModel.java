package com.ericonhe.pazextra.client;

import net.minecraft.client.resources.model.UnbakedModel;
import net.minecraft.client.resources.model.cuboid.ItemTransforms;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.resources.Identifier;

/**
 * Wraps the JSON model of the gift item and swaps its geometry for the 3D GLB mesh.
 * Everything else (display transforms, gui light, texture slots, parent) is delegated,
 * so the item keeps the normal block-style display transforms from minecraft:block/block.
 */
public final class GiftModel implements UnbakedModel {
	private final UnbakedModel base;
	private final UnbakedGeometry geometry = new GiftGeometry();

	public GiftModel(UnbakedModel base) {
		this.base = base;
	}

	@Override
	public Boolean ambientOcclusion() {
		return base.ambientOcclusion();
	}

	@Override
	public GuiLight guiLight() {
		return base.guiLight();
	}

	@Override
	public ItemTransforms transforms() {
		return base.transforms();
	}

	@Override
	public TextureSlots.Data textureSlots() {
		return base.textureSlots();
	}

	@Override
	public UnbakedGeometry geometry() {
		return geometry;
	}

	@Override
	public Identifier parent() {
		return base.parent();
	}
}
