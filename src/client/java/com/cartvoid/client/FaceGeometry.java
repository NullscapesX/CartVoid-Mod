package com.cartvoid.client;

/**
 * Geometry for the black faces and a compact block-position key. Pure Java: no Minecraft classes.
 *
 * A "face" belongs to a destroyed block P and one direction d: the solid block next to P in direction d
 * has a surface turned towards P, and that surface is what gets painted. The quad is wound
 * counter-clockwise when seen from inside the crater (the same winding vanilla uses for front faces).
 */
public final class FaceGeometry {
	private FaceGeometry() {
	}

	public static final int UP = 0, DOWN = 1, NORTH = 2, SOUTH = 3, WEST = 4, EAST = 5;

	/** Direction from the destroyed block towards the solid neighbour that owns the painted face. */
	public static final int[][] DIR = {
		{0, 1, 0}, {0, -1, 0}, {0, 0, -1}, {0, 0, 1}, {-1, 0, 0}, {1, 0, 0}
	};
	/** Corner of the face (relative to the destroyed block) that the quad starts from. */
	static final int[][] ORIGIN = {
		{0, 1, 0}, {0, 0, 0}, {0, 0, 0}, {0, 0, 1}, {0, 0, 0}, {1, 0, 0}
	};
	/** First edge direction of the quad. */
	static final int[][] U = {
		{1, 0, 0}, {0, 0, 1}, {1, 0, 0}, {0, 1, 0}, {0, 1, 0}, {0, 0, 1}
	};
	/** Second edge direction of the quad (U x V points into the crater). */
	static final int[][] V = {
		{0, 0, 1}, {1, 0, 0}, {0, 1, 0}, {1, 0, 0}, {0, 0, 1}, {0, 1, 0}
	};

	public interface VertexSink {
		void vertex(double x, double y, double z);
	}

	/**
	 * Emits {@code subdiv * subdiv} quads (4 vertices each) covering the face, pushed {@code eps} blocks into
	 * the crater so they never fight with the terrain for depth.
	 */
	public static void emit(int px, int py, int pz, int dir, int subdiv, double eps, VertexSink sink) {
		final double ox = px + ORIGIN[dir][0] - DIR[dir][0] * eps;
		final double oy = py + ORIGIN[dir][1] - DIR[dir][1] * eps;
		final double oz = pz + ORIGIN[dir][2] - DIR[dir][2] * eps;
		final double step = 1.0 / subdiv;
		for (int i = 0; i < subdiv; i++) {
			final double a0 = i * step;
			final double a1 = (i + 1) * step;
			for (int j = 0; j < subdiv; j++) {
				final double b0 = j * step;
				final double b1 = (j + 1) * step;
				corner(ox, oy, oz, dir, a0, b0, sink);
				corner(ox, oy, oz, dir, a1, b0, sink);
				corner(ox, oy, oz, dir, a1, b1, sink);
				corner(ox, oy, oz, dir, a0, b1, sink);
			}
		}
	}

	private static void corner(double ox, double oy, double oz, int dir, double a, double b, VertexSink sink) {
		sink.vertex(
			ox + U[dir][0] * a + V[dir][0] * b,
			oy + U[dir][1] * a + V[dir][1] * b,
			oz + U[dir][2] * a + V[dir][2] * b);
	}

	// ---------------------------------------------------------------- block keys
	private static final int OFF_XZ = 1 << 25;
	private static final int OFF_Y = 2048;

	public static long pack(int x, int y, int z) {
		return (((long) (x + OFF_XZ) & 0x3FFFFFFL) << 38)
			| (((long) (z + OFF_XZ) & 0x3FFFFFFL) << 12)
			| ((long) (y + OFF_Y) & 0xFFFL);
	}

	public static int unpackX(long k) {
		return (int) ((k >>> 38) & 0x3FFFFFFL) - OFF_XZ;
	}

	public static int unpackZ(long k) {
		return (int) ((k >>> 12) & 0x3FFFFFFL) - OFF_XZ;
	}

	public static int unpackY(long k) {
		return (int) (k & 0xFFFL) - OFF_Y;
	}
}
