package com.cartvoid.client;

/** One crater that gets the black void. Pure data: no Minecraft classes. */
final class Crater {
	/** System.currentTimeMillis() when the explosion was detected. */
	final long startMillis;

	/** Flat array: x, y, z of the destroyed block, then the direction index (see FaceGeometry). */
	volatile int[] faces = new int[0];
	volatile double top;
	volatile double bottom;
	volatile double cx;
	volatile double cz;

	Crater(long startMillis) {
		this.startMillis = startMillis;
	}

	void setShape(int[] faces, double top, double bottom, double cx, double cz) {
		this.top = top;
		this.bottom = bottom;
		this.cx = cx;
		this.cz = cz;
		this.faces = faces;
	}

	double depth() {
		return Math.max(1.0, top - bottom);
	}
}
