package com.cartvoid.client;

/** Fade in / fade out / ripple maths. Pure Java: no Minecraft classes. */
public final class VoidTimeline {
	private VoidTimeline() {
	}

	/** Seconds after the explosion when the black starts to appear. */
	public static double fadeInStart(VoidConfig c) {
		return c.smokeClearSeconds + c.extraDelaySeconds;
	}

	/** Seconds after the explosion when the void is completely gone. */
	public static double endTime(VoidConfig c) {
		return c.fadeOutStartSeconds + c.fadeOutDurationSeconds;
	}

	/**
	 * Opacity 0..1 of a point that lies {@code depthBelowTop} blocks under the top of the crater.
	 * Both the fade in and the fade out are a soft edge that travels from top to bottom.
	 *
	 * @param t            seconds since the explosion
	 * @param totalDepth   crater depth in blocks (>= 1)
	 */
	public static double alpha(VoidConfig c, double t, double depthBelowTop, double totalDepth) {
		double soft = Math.max(0.05, c.edgeSoftnessBlocks);

		double inFront = (t - fadeInStart(c)) * c.fadeInBlocksPerSecond;
		double in = smooth(clamp01((inFront - depthBelowTop) / soft));

		double outDur = Math.max(1.0, c.fadeOutDurationSeconds);
		double outFront = (t - c.fadeOutStartSeconds) / outDur * (totalDepth + soft);
		double out = smooth(1.0 - clamp01((outFront - depthBelowTop) / soft));

		return in * out;
	}

	/** Ripple value in [-1, 1]: rings that move away from the crater centre, slightly tilted by height. */
	public static double ripple(VoidConfig c, double x, double y, double z, double cx, double cz, double t) {
		double d = Math.hypot(x - cx, z - cz);
		double phase = d * c.rippleFrequency + y * 0.6 - t * c.rippleSpeed;
		return Math.sin(phase);
	}

	public static double clamp01(double v) {
		return v < 0.0 ? 0.0 : Math.min(v, 1.0);
	}

	private static double smooth(double x) {
		return x * x * (3.0 - 2.0 * x);
	}
}
