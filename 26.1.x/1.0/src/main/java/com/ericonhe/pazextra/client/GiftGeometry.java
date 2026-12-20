package com.ericonhe.pazextra.client;

import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.block.dispatch.ModelState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.ModelBaker;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.geometry.QuadCollection;
import net.minecraft.client.resources.model.geometry.UnbakedGeometry;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.TextureSlots;
import net.minecraft.core.Direction;
import org.joml.Vector3f;
import org.joml.Vector3fc;

/** Bakes the GLB gift box mesh into item model quads. */
public final class GiftGeometry implements UnbakedGeometry {
	private static final String TEXTURE_SLOT = "layer0";

	@Override
	public QuadCollection bake(TextureSlots textureSlots, ModelBaker baker, ModelState state, ModelDebugName debugName) {
		Material.Baked material = baker.materials().resolveSlot(textureSlots, TEXTURE_SLOT, debugName);
		TextureAtlasSprite sprite = material.sprite();
		BakedQuad.MaterialInfo materialInfo = baker.interner().materialInfo(GiftMaterialHelper.create(material));

		QuadCollection.Builder builder = new QuadCollection.Builder();
		for (GiftGlbLoader.Quad quad : GiftGlbLoader.quads()) {
			// The GLB material is double sided, so emit the front and the back winding.
			builder.addUnculledFace(buildQuad(quad, sprite, materialInfo, baker, false));
			builder.addUnculledFace(buildQuad(quad, sprite, materialInfo, baker, true));
		}
		return builder.build();
	}

	private static BakedQuad buildQuad(GiftGlbLoader.Quad quad, TextureAtlasSprite sprite,
			BakedQuad.MaterialInfo materialInfo, ModelBaker baker, boolean back) {
		Vector3fc[] positions = quad.positions();
		Vector3fc[] verts = new Vector3fc[4];
		long[] uvs = new long[4];
		for (int i = 0; i < 4; i++) {
			int src = back ? (4 - i) & 3 : i;
			verts[i] = baker.interner().vector(new Vector3f(positions[src]));
			uvs[i] = UVPair.pack(sprite.getU(quad.us()[src]), sprite.getV(quad.vs()[src]));
		}
		Direction facing = back ? quad.facing().getOpposite() : quad.facing();
		return new BakedQuad(verts[0], verts[1], verts[2], verts[3],
				uvs[0], uvs[1], uvs[2], uvs[3], facing, materialInfo);
	}
}
