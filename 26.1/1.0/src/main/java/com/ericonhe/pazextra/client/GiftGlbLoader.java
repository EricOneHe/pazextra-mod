package com.ericonhe.pazextra.client;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.Direction;

/**
 * Minimal glTF 2.0 binary (.glb) reader for the gift box model.
 * Bakes the node hierarchy into world space and pairs triangles back into
 * textured quads, expressed in Minecraft model space: [0, 1]^3 with
 * 1.0 = one block = 16 pixels, bounding box centered on (0.5, 0.5, 0.5).
 */
public final class GiftGlbLoader {
	private static final String MODEL_RESOURCE = "/assets/pazextra/gltf/gift.glb";

	private static final int GLB_MAGIC = 0x46546C67; // "glTF"
	private static final int CHUNK_JSON = 0x4E4F534A; // "JSON"
	private static final int CHUNK_BIN = 0x004E4942; // "BIN\0"

	private static final int MODE_TRIANGLES = 4;
	private static final int UNSIGNED_BYTE = 5121;
	private static final int UNSIGNED_SHORT = 5123;
	private static final int UNSIGNED_INT = 5125;
	private static final int FLOAT = 5126;

	/** One textured quad in final Minecraft model space. Vertices run counter-clockwise as seen from outside. */
	public record Quad(Vector3fc[] positions, float[] us, float[] vs, Direction facing) {
	}

	private record RawQuad(Vector3f[] positions, float[] us, float[] vs, Vector3f normal) {
	}

	private static volatile List<Quad> cached;

	private GiftGlbLoader() {
	}

	public static List<Quad> quads() {
		List<Quad> result = cached;
		if (result == null) {
			synchronized (GiftGlbLoader.class) {
				result = cached;
				if (result == null) {
					result = load();
					cached = result;
				}
			}
		}
		return result;
	}

	private static List<Quad> load() {
		try (InputStream in = GiftGlbLoader.class.getResourceAsStream(MODEL_RESOURCE)) {
			if (in == null) {
				throw new IllegalStateException("Missing GLB model resource " + MODEL_RESOURCE);
			}
			return parse(in.readAllBytes());
		} catch (IOException e) {
			throw new IllegalStateException("Failed to read GLB model " + MODEL_RESOURCE, e);
		}
	}

	private record Accessor(int bufferView, int byteOffset, int componentType, int count, String type) {
		int components() {
			return switch (type) {
				case "SCALAR" -> 1;
				case "VEC2" -> 2;
				case "VEC3" -> 3;
				case "VEC4" -> 4;
				default -> throw new IllegalArgumentException("Unsupported accessor type " + type);
			};
		}
	}

	private record View(int byteOffset, int byteStride) {
	}

	private static final class Gltf {
		final ByteBuffer buf;
		final int binOffset;
		final JsonObject json;
		final Accessor[] accessors;
		final View[] views;

		Gltf(ByteBuffer buf, int binOffset, JsonObject json) {
			this.buf = buf;
			this.binOffset = binOffset;
			this.json = json;

			JsonArray acc = json.getAsJsonArray("accessors");
			this.accessors = new Accessor[acc.size()];
			for (int i = 0; i < acc.size(); i++) {
				JsonObject o = acc.get(i).getAsJsonObject();
				this.accessors[i] = new Accessor(
						o.get("bufferView").getAsInt(),
						o.has("byteOffset") ? o.get("byteOffset").getAsInt() : 0,
						o.get("componentType").getAsInt(),
						o.get("count").getAsInt(),
						o.get("type").getAsString());
			}

			JsonArray bv = json.getAsJsonArray("bufferViews");
			this.views = new View[bv.size()];
			for (int i = 0; i < bv.size(); i++) {
				JsonObject o = bv.get(i).getAsJsonObject();
				this.views[i] = new View(
						o.has("byteOffset") ? o.get("byteOffset").getAsInt() : 0,
						o.has("byteStride") ? o.get("byteStride").getAsInt() : 0);
			}
		}

		private int elementOffset(Accessor a, int index, int elementSize) {
			View v = views[a.bufferView];
			int stride = v.byteStride != 0 ? v.byteStride : elementSize;
			return binOffset + v.byteOffset + a.byteOffset + index * stride;
		}

		/** Reads a float-typed accessor as [count][components]. */
		float[][] readFloats(int accessorIndex) {
			Accessor a = accessors[accessorIndex];
			if (a.componentType != FLOAT) {
				throw new IllegalArgumentException("Expected float accessor, got componentType " + a.componentType);
			}
			int n = a.components();
			float[][] out = new float[a.count][n];
			for (int i = 0; i < a.count; i++) {
				int off = elementOffset(a, i, n * 4);
				for (int c = 0; c < n; c++) {
					out[i][c] = buf.getFloat(off + c * 4);
				}
			}
			return out;
		}

		int[] readIndices(int accessorIndex) {
			Accessor a = accessors[accessorIndex];
			int size = switch (a.componentType) {
				case UNSIGNED_BYTE -> 1;
				case UNSIGNED_SHORT -> 2;
				case UNSIGNED_INT -> 4;
				default -> throw new IllegalArgumentException("Unsupported index componentType " + a.componentType);
			};
			int[] out = new int[a.count];
			for (int i = 0; i < a.count; i++) {
				int off = elementOffset(a, i, size);
				out[i] = switch (size) {
					case 1 -> buf.get(off) & 0xFF;
					case 2 -> buf.getShort(off) & 0xFFFF;
					default -> buf.getInt(off);
				};
			}
			return out;
		}
	}

	private static List<Quad> parse(byte[] data) {
		ByteBuffer buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN);
		if (data.length < 12 || buf.getInt(0) != GLB_MAGIC) {
			throw new IllegalStateException("Not a GLB (glTF binary) file");
		}

		int totalLength = Math.min(buf.getInt(8), data.length);
		JsonObject json = null;
		int binOffset = -1;
		int cursor = 12;
		while (cursor + 8 <= totalLength) {
			int chunkLength = buf.getInt(cursor);
			int chunkType = buf.getInt(cursor + 4);
			int chunkStart = cursor + 8;
			if (chunkType == CHUNK_JSON) {
				json = JsonParser.parseString(new String(data, chunkStart, chunkLength, StandardCharsets.UTF_8))
						.getAsJsonObject();
			} else if (chunkType == CHUNK_BIN) {
				binOffset = chunkStart;
			}
			cursor = chunkStart + chunkLength;
		}
		if (json == null || binOffset < 0) {
			throw new IllegalStateException("GLB file has no JSON or BIN chunk");
		}

		Gltf gltf = new Gltf(buf, binOffset, json);
		JsonArray nodes = json.getAsJsonArray("nodes");
		JsonArray meshes = json.getAsJsonArray("meshes");

		// Collect (world transform, mesh) for every mesh node reachable from the scene.
		List<Matrix4f> nodeWorld = new ArrayList<>();
		List<Integer> nodeMesh = new ArrayList<>();
		int sceneIndex = json.has("scene") ? json.get("scene").getAsInt() : 0;
		JsonObject scene = json.getAsJsonArray("scenes").get(sceneIndex).getAsJsonObject();
		Matrix4f identity = new Matrix4f();
		for (JsonElement root : scene.getAsJsonArray("nodes")) {
			walkNodes(nodes, root.getAsInt(), identity, nodeWorld, nodeMesh);
		}

		List<RawQuad> raw = new ArrayList<>();
		float minX = Float.MAX_VALUE;
		float minY = Float.MAX_VALUE;
		float minZ = Float.MAX_VALUE;
		float maxX = -Float.MAX_VALUE;
		float maxY = -Float.MAX_VALUE;
		float maxZ = -Float.MAX_VALUE;

		for (int i = 0; i < nodeWorld.size(); i++) {
			Matrix4f world = nodeWorld.get(i);
			Matrix3f normalMatrix = new Matrix3f(world).invert().transpose();
			JsonObject mesh = meshes.get(nodeMesh.get(i)).getAsJsonObject();

			for (JsonElement primElement : mesh.getAsJsonArray("primitives")) {
				JsonObject prim = primElement.getAsJsonObject();
				int mode = prim.has("mode") ? prim.get("mode").getAsInt() : MODE_TRIANGLES;
				if (mode != MODE_TRIANGLES) {
					continue;
				}

				JsonObject attrs = prim.getAsJsonObject("attributes");
				float[][] positions = gltf.readFloats(attrs.get("POSITION").getAsInt());
				float[][] nor = gltf.readFloats(attrs.get("NORMAL").getAsInt());
				float[][] uv = gltf.readFloats(attrs.get("TEXCOORD_0").getAsInt());
				int[] indices = gltf.readIndices(prim.get("indices").getAsInt());

				Vector3f[] worldPos = new Vector3f[positions.length];
				for (int v = 0; v < positions.length; v++) {
					worldPos[v] = world.transformPosition(new Vector3f(positions[v][0], positions[v][1], positions[v][2]));
				}
				Vector3f[] worldNor = new Vector3f[nor.length];
				for (int v = 0; v < nor.length; v++) {
					worldNor[v] = normalMatrix.transform(new Vector3f(nor[v][0], nor[v][1], nor[v][2])).normalize();
				}

				int triCount = indices.length / 3;
				boolean[] used = new boolean[triCount];
				for (int t = 0; t < triCount; t++) {
					if (used[t]) {
						continue;
					}
					used[t] = true;
					int a = indices[t * 3];
					int b = indices[t * 3 + 1];
					int c = indices[t * 3 + 2];

					// Find the partner triangle sharing a reversed edge, then merge into a quad.
					int[][] edges = {{a, b}, {b, c}, {c, a}};
					int[] quad = null;
					for (int e = 0; e < 3 && quad == null; e++) {
						int u = edges[e][0];
						int v = edges[e][1];
						for (int t2 = t + 1; t2 < triCount; t2++) {
							if (used[t2]) {
								continue;
							}
							int oa = indices[t2 * 3];
							int ob = indices[t2 * 3 + 1];
							int oc = indices[t2 * 3 + 2];
							if (!hasDirectedEdge(oa, ob, oc, v, u)) {
								continue;
							}
							used[t2] = true;
							int x = thirdVertex(a, b, c, u, v);
							int y = thirdVertex(oa, ob, oc, u, v);
							quad = new int[] {v, x, u, y};
							break;
						}
					}
					if (quad == null) {
						continue;
					}

					Vector3f[] qPos = new Vector3f[4];
					float[] qUs = new float[4];
					float[] qVs = new float[4];
					Vector3f qNor = new Vector3f();
					for (int k = 0; k < 4; k++) {
						int vi = quad[k];
						qPos[k] = worldPos[vi];
						qUs[k] = uv[vi][0];
						qVs[k] = uv[vi][1];
						qNor.add(worldNor[vi]);
						minX = Math.min(minX, qPos[k].x);
						minY = Math.min(minY, qPos[k].y);
						minZ = Math.min(minZ, qPos[k].z);
						maxX = Math.max(maxX, qPos[k].x);
						maxY = Math.max(maxY, qPos[k].y);
						maxZ = Math.max(maxZ, qPos[k].z);
					}
					raw.add(new RawQuad(qPos, qUs, qVs, qNor.normalize()));
				}
			}
		}

		if (raw.isEmpty()) {
			throw new IllegalStateException("GLB model contains no triangle quads");
		}

		// Center the bounding box on the center of the Minecraft model cube.
		float cx = (minX + maxX) * 0.5f;
		float cy = (minY + maxY) * 0.5f;
		float cz = (minZ + maxZ) * 0.5f;
		List<Quad> quads = new ArrayList<>(raw.size());
		for (RawQuad rq : raw) {
			Vector3fc[] positions = new Vector3fc[4];
			for (int k = 0; k < 4; k++) {
				positions[k] = new Vector3f(
						rq.positions[k].x - cx + 0.5f,
						rq.positions[k].y - cy + 0.5f,
						rq.positions[k].z - cz + 0.5f);
			}
			Direction facing = Direction.getApproximateNearest(rq.normal.x, rq.normal.y, rq.normal.z);
			quads.add(new Quad(positions, rq.us, rq.vs, facing));
		}
		return quads;
	}

	private static void walkNodes(JsonArray nodes, int index, Matrix4fc parent,
			List<Matrix4f> outWorld, List<Integer> outMesh) {
		JsonObject node = nodes.get(index).getAsJsonObject();
		Matrix4f world = new Matrix4f(parent).mul(localMatrix(node));
		if (node.has("mesh")) {
			outWorld.add(world);
			outMesh.add(node.get("mesh").getAsInt());
		}
		if (node.has("children")) {
			for (JsonElement child : node.getAsJsonArray("children")) {
				walkNodes(nodes, child.getAsInt(), world, outWorld, outMesh);
			}
		}
	}

	private static Matrix4f localMatrix(JsonObject node) {
		if (node.has("matrix")) {
			JsonArray arr = node.getAsJsonArray("matrix");
			float[] m = new float[16];
			for (int i = 0; i < 16; i++) {
				m[i] = arr.get(i).getAsFloat();
			}
			return new Matrix4f().set(m);
		}
		Matrix4f m = new Matrix4f();
		if (node.has("translation")) {
			JsonArray t = node.getAsJsonArray("translation");
			m.translation(t.get(0).getAsFloat(), t.get(1).getAsFloat(), t.get(2).getAsFloat());
		}
		if (node.has("rotation")) {
			JsonArray r = node.getAsJsonArray("rotation");
			m.rotate(new Quaternionf(r.get(0).getAsFloat(), r.get(1).getAsFloat(), r.get(2).getAsFloat(), r.get(3).getAsFloat()));
		}
		if (node.has("scale")) {
			JsonArray s = node.getAsJsonArray("scale");
			m.scale(s.get(0).getAsFloat(), s.get(1).getAsFloat(), s.get(2).getAsFloat());
		}
		return m;
	}

	private static boolean hasDirectedEdge(int a, int b, int c, int from, int to) {
		return (a == from && b == to) || (b == from && c == to) || (c == from && a == to);
	}

	private static int thirdVertex(int a, int b, int c, int u, int v) {
		if (a != u && a != v) {
			return a;
		}
		if (b != u && b != v) {
			return b;
		}
		return c;
	}
}
