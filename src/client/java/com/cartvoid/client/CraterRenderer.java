package com.cartvoid.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.util.ARGB;
import net.minecraft.world.phys.Vec3;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;

/** Draws the black void as translucent quads on the crater surfaces. */
final class CraterRenderer {
	private CraterRenderer() {
	}

	/** Each block face is drawn as SUBDIV x SUBDIV quads so the ripple and the fade edge look smooth. */
	private static final int SUBDIV = 2;

	static void render(LevelRenderContext context) {
		VoidConfig cfg = VoidConfig.get();
		if (!cfg.enabled || CraterStore.all().isEmpty()) {
			return;
		}

		final Vec3 cam = context.levelState().cameraRenderState.pos;
		final long nowMillis = System.currentTimeMillis();

		for (Crater crater : CraterStore.all()) {
			final double t = (nowMillis - crater.startMillis) / 1000.0;
			if (t >= VoidTimeline.endTime(cfg)) {
				CraterStore.remove(crater);
				continue;
			}
			if (t < VoidTimeline.fadeInStart(cfg)) {
				continue;
			}
			final double cx = crater.cx;
			final double cz = crater.cz;
			final double dist = Math.hypot(cx - cam.x, cz - cam.z);
			if (dist > cfg.maxRenderDistance) {
				continue;
			}
			final int[] faces = crater.faces;
			if (faces.length == 0) {
				continue;
			}

			final double top = crater.top;
			final double depth = crater.depth();
			// push the quads a little further off the wall the farther away they are (depth buffer precision)
			final double eps = 0.006 + 0.0003 * dist;

			context.submitNodeCollector().submitCustomGeometry(context.poseStack(), RenderTypes.debugFilledBox(), (pose, buffer) -> {
				for (int i = 0; i + 3 < faces.length; i += 4) {
					final int px = faces[i];
					final int py = faces[i + 1];
					final int pz = faces[i + 2];
					final int dir = faces[i + 3];
					if (!faceVisible(cfg, t, top, depth, py)) {
						continue;
					}
					FaceGeometry.emit(px, py, pz, dir, SUBDIV, eps, (x, y, z) ->
						addVertex(buffer, pose, cam, cfg, t, top, depth, cx, cz, x, y, z));
				}
			});
		}
	}

	private static boolean faceVisible(VoidConfig cfg, double t, double top, double depth, int py) {
		return VoidTimeline.alpha(cfg, t, Math.max(0.0, top - py), depth) > 0.003
			|| VoidTimeline.alpha(cfg, t, Math.max(0.0, top - (py + 0.5)), depth) > 0.003
			|| VoidTimeline.alpha(cfg, t, Math.max(0.0, top - (py + 1.0)), depth) > 0.003;
	}

	private static void addVertex(VertexConsumer buffer, com.mojang.blaze3d.vertex.PoseStack.Pose pose, Vec3 cam,
			VoidConfig cfg, double t, double top, double depth, double cx, double cz, double x, double y, double z) {
		double a = VoidTimeline.alpha(cfg, t, Math.max(0.0, top - y), depth);
		double r = VoidTimeline.ripple(cfg, x, y, z, cx, cz, t);
		a *= 1.0 - cfg.rippleAlphaDip * (0.5 - 0.5 * r);
		float glow = (float) (cfg.rippleGlow * Math.max(0.0, r));
		int color = ARGB.colorFromFloat((float) VoidTimeline.clamp01(a), glow, glow, Math.min(1.0f, glow * 1.3f));
		// camera-relative coordinates in double, so far-away worlds do not jitter
		buffer.addVertex(pose, (float) (x - cam.x), (float) (y - cam.y), (float) (z - cam.z)).setColor(color);
	}
}
