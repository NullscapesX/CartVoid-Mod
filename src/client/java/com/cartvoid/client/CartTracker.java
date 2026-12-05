package com.cartvoid.client;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Detects TNT minecart explosions without touching any packet code:
 * <ol>
 *   <li>every few ticks it remembers which solid blocks surround each TNT minecart,</li>
 *   <li>when a TNT minecart disappears it compares that memory with the world a few ticks later,</li>
 *   <li>solid blocks that turned into air are the crater, and the faces next to them get the void.</li>
 * </ol>
 * A cart that is simply picked up or leaves range destroys no blocks, so it creates nothing.
 */
final class CartTracker {
	private CartTracker() {
	}

	private static final int SNAP_INTERVAL_TICKS = 4;
	private static final int SNAP_HISTORY = 6;
	/** The snapshot used must be at least this old when the cart vanishes (blocks may already have changed). */
	private static final int SNAP_MIN_AGE_TICKS = 8;
	private static final int MAX_FACES = 12000;

	private static final Map<Integer, Tracked> TRACKED = new HashMap<>();
	private static final List<Pending> PENDING = new ArrayList<>();
	private static final Map<EntityType<?>, Boolean> IS_TNT_CART = new IdentityHashMap<>();
	private static final Set<Integer> SEEN = new HashSet<>();
	private static final BlockPos.MutableBlockPos POS = new BlockPos.MutableBlockPos();

	private static long tick;
	private static ClientLevel lastLevel;

	// ---------------------------------------------------------------- tick entry point
	static void onClientTick(Minecraft mc) {
		tick++;
		ClientLevel level = mc.level;
		if (level != lastLevel) {
			reset();
			lastLevel = level;
		}

		if (tick % 40 == 0) {
			VoidConfig.pollReload();
		}

		VoidConfig cfg = VoidConfig.get();
		if (level == null || mc.player == null) {
			return;
		}
		if (!cfg.enabled) {
			TRACKED.clear();
			PENDING.clear();
			return;
		}

		trackCarts(mc, level, cfg);
		processPending(level, cfg);
	}

	private static void reset() {
		TRACKED.clear();
		PENDING.clear();
		SEEN.clear();
		CraterStore.clear();
	}

	// ---------------------------------------------------------------- tracking
	private static boolean isTntMinecart(Entity e) {
		EntityType<?> type = e.getType();
		Boolean cached = IS_TNT_CART.get(type);
		if (cached == null) {
			cached = "minecraft:tnt_minecart".equals(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
			IS_TNT_CART.put(type, cached);
		}
		return cached;
	}

	private static void trackCarts(Minecraft mc, ClientLevel level, VoidConfig cfg) {
		SEEN.clear();
		for (Entity e : level.entitiesForRendering()) {
			if (e.isRemoved() || !isTntMinecart(e)) {
				continue;
			}
			int id = e.getId();
			SEEN.add(id);

			Tracked t = TRACKED.get(id);
			if (t == null) {
				t = new Tracked();
				TRACKED.put(id, t);
			}
			t.x = e.getX();
			t.y = e.getY();
			t.z = e.getZ();

			if (t.history.isEmpty() || tick - t.lastSnapTick >= SNAP_INTERVAL_TICKS) {
				t.history.addLast(Snapshot.take(level,
					(int) Math.floor(t.x), (int) Math.floor(t.y), (int) Math.floor(t.z), cfg.scanRadius, tick));
				t.lastSnapTick = tick;
				while (t.history.size() > SNAP_HISTORY) {
					t.history.removeFirst();
				}
			}
		}

		// carts that were there before and are gone now
		Iterator<Map.Entry<Integer, Tracked>> it = TRACKED.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Integer, Tracked> entry = it.next();
			if (SEEN.contains(entry.getKey())) {
				continue;
			}
			Tracked t = entry.getValue();
			it.remove();

			double dx = t.x - mc.player.getX();
			double dz = t.z - mc.player.getZ();
			if (dx * dx + dz * dz > cfg.maxCartDistance * cfg.maxCartDistance) {
				continue; // left our range: we cannot verify anything
			}
			Snapshot snap = pickSnapshot(t.history);
			if (snap == null) {
				continue;
			}
			PENDING.add(new Pending(tick, System.currentTimeMillis(), snap));
			CartVoidClient.debug(String.format("TNT minecart vanished near %.1f %.1f %.1f, checking for a crater", t.x, t.y, t.z));
		}
	}

	private static Snapshot pickSnapshot(ArrayDeque<Snapshot> history) {
		Iterator<Snapshot> newestFirst = history.descendingIterator();
		while (newestFirst.hasNext()) {
			Snapshot s = newestFirst.next();
			if (tick - s.tick >= SNAP_MIN_AGE_TICKS) {
				return s;
			}
		}
		return history.peekFirst(); // cart was only tracked briefly: use the oldest we have
	}

	// ---------------------------------------------------------------- measuring the crater
	private static void processPending(ClientLevel level, VoidConfig cfg) {
		Iterator<Pending> it = PENDING.iterator();
		while (it.hasNext()) {
			Pending p = it.next();
			long age = tick - p.startTick;
			if (!p.firstDone && age >= cfg.detectDelayTicks) {
				p.firstDone = true;
				evaluate(level, p, cfg, "first");
			}
			if (age >= cfg.finalCheckTicks) {
				evaluate(level, p, cfg, "final");
				it.remove();
			}
		}
	}

	private static void evaluate(ClientLevel level, Pending p, VoidConfig cfg, String stage) {
		long[] removed = p.snapshot.removedBlocks(level);
		if (removed.length < cfg.minCraterBlocks) {
			CartVoidClient.debug("(" + stage + ") only " + removed.length + " destroyed blocks, no void");
			return;
		}
		boolean created = p.crater == null;
		if (created) {
			p.crater = new Crater(p.startMillis);
		}
		applyShape(level, p.crater, removed);
		if (created) {
			CraterStore.add(p.crater, cfg.maxCraters);
		}
		CartVoidClient.debug("(" + stage + ") crater " + (created ? "created" : "updated") + ": "
			+ removed.length + " blocks, " + (p.crater.faces.length / 4) + " faces");
	}

	private static void applyShape(ClientLevel level, Crater crater, long[] removed) {
		Set<Long> set = new HashSet<>(removed.length * 2);
		for (long k : removed) {
			set.add(k);
		}

		int[] buf = new int[1024];
		int n = 0;
		int minY = Integer.MAX_VALUE;
		int maxY = Integer.MIN_VALUE;
		double sumX = 0.0;
		double sumZ = 0.0;

		for (long k : removed) {
			int x = FaceGeometry.unpackX(k);
			int y = FaceGeometry.unpackY(k);
			int z = FaceGeometry.unpackZ(k);
			minY = Math.min(minY, y);
			maxY = Math.max(maxY, y);
			sumX += x + 0.5;
			sumZ += z + 0.5;

			for (int d = 0; d < 6; d++) {
				if (n >= MAX_FACES * 4) {
					break;
				}
				int nx = x + FaceGeometry.DIR[d][0];
				int ny = y + FaceGeometry.DIR[d][1];
				int nz = z + FaceGeometry.DIR[d][2];
				if (set.contains(FaceGeometry.pack(nx, ny, nz))) {
					continue; // the neighbour was destroyed too: nothing to paint there
				}
				POS.set(nx, ny, nz);
				BlockState state = level.getBlockState(POS);
				if (state.isAir() || !state.isCollisionShapeFullBlock(level, POS)) {
					continue; // only paint full solid blocks
				}
				if (n + 4 > buf.length) {
					buf = Arrays.copyOf(buf, buf.length * 2);
				}
				buf[n++] = x;
				buf[n++] = y;
				buf[n++] = z;
				buf[n++] = d;
			}
		}
		crater.setShape(Arrays.copyOf(buf, n), maxY + 1.0, minY, sumX / removed.length, sumZ / removed.length);
	}

	// ---------------------------------------------------------------- data holders
	private static final class Tracked {
		double x;
		double y;
		double z;
		long lastSnapTick;
		final ArrayDeque<Snapshot> history = new ArrayDeque<>();
	}

	private static final class Pending {
		final long startTick;
		final long startMillis;
		final Snapshot snapshot;
		boolean firstDone;
		Crater crater;

		Pending(long startTick, long startMillis, Snapshot snapshot) {
			this.startTick = startTick;
			this.startMillis = startMillis;
			this.snapshot = snapshot;
		}
	}

	/** Which blocks around a point were full solid blocks at a given tick. */
	private static final class Snapshot {
		final long tick;
		final int ox;
		final int oy;
		final int oz;
		final int n;
		final BitSet solid;

		private Snapshot(long tick, int ox, int oy, int oz, int n, BitSet solid) {
			this.tick = tick;
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.n = n;
			this.solid = solid;
		}

		static Snapshot take(ClientLevel level, int cx, int cy, int cz, int r, long tick) {
			int n = 2 * r + 1;
			int ox = cx - r;
			int oy = cy - r;
			int oz = cz - r;
			BitSet bits = new BitSet(n * n * n);
			for (int dy = 0; dy < n; dy++) {
				for (int dz = 0; dz < n; dz++) {
					for (int dx = 0; dx < n; dx++) {
						POS.set(ox + dx, oy + dy, oz + dz);
						BlockState s = level.getBlockState(POS);
						if (!s.isAir() && s.isCollisionShapeFullBlock(level, POS)) {
							bits.set((dy * n + dz) * n + dx);
						}
					}
				}
			}
			return new Snapshot(tick, ox, oy, oz, n, bits);
		}

		/** Positions (packed) that were solid in the snapshot and are real air now. */
		long[] removedBlocks(ClientLevel level) {
			long[] out = new long[32];
			int count = 0;
			for (int i = solid.nextSetBit(0); i >= 0; i = solid.nextSetBit(i + 1)) {
				int dx = i % n;
				int dz = (i / n) % n;
				int dy = i / (n * n);
				int x = ox + dx;
				int y = oy + dy;
				int z = oz + dz;
				POS.set(x, y, z);
				BlockState s = level.getBlockState(POS);
				// VOID_AIR is what an unloaded chunk reports: not a destroyed block
				if (s.isAir() && !s.is(Blocks.VOID_AIR)) {
					if (count == out.length) {
						out = Arrays.copyOf(out, count * 2);
					}
					out[count++] = FaceGeometry.pack(x, y, z);
				}
			}
			return Arrays.copyOf(out, count);
		}
	}
}
