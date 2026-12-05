package com.cartvoid.client;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.function.Consumer;

/**
 * Every setting of the mod. Lives in config/cartvoid.properties and is re-read automatically
 * (about every 2 seconds) while the game runs, so you can edit it live.
 * Pure Java: no Minecraft classes.
 */
public final class VoidConfig {
	// ---- general
	public boolean enabled = true;
	public boolean debugLog = false;

	// ---- detection
	public int scanRadius = 9;
	public int minCraterBlocks = 3;
	public int detectDelayTicks = 6;
	public int finalCheckTicks = 30;
	public double maxCartDistance = 64.0;

	// ---- timing (seconds)
	public double smokeClearSeconds = 2.0;
	public double extraDelaySeconds = 1.0;
	public double fadeInBlocksPerSecond = 14.0;
	public double fadeOutStartSeconds = 300.0;
	public double fadeOutDurationSeconds = 300.0;
	public double edgeSoftnessBlocks = 1.5;

	// ---- ripple
	public double rippleSpeed = 1.4;
	public double rippleFrequency = 2.0;
	public double rippleAlphaDip = 0.10;
	public double rippleGlow = 0.05;

	// ---- limits
	public int maxCraters = 24;
	public double maxRenderDistance = 72.0;

	// ---------------------------------------------------------------- static handling
	public static Consumer<String> logger = s -> { };

	private static VoidConfig current = new VoidConfig();
	private static Path path;
	private static long lastModified = Long.MIN_VALUE;

	public static VoidConfig get() {
		return current;
	}

	public static void init(Path file) {
		path = file;
		try {
			if (!Files.exists(file)) {
				Files.createDirectories(file.getParent());
				Files.writeString(file, defaultsText(), StandardCharsets.UTF_8);
			}
		} catch (IOException | RuntimeException e) {
			logger.accept("[cartvoid] could not write default config: " + e);
		}
		reload();
	}

	/** Cheap: only looks at the file's timestamp. */
	public static void pollReload() {
		if (path == null) {
			return;
		}
		try {
			long m = Files.getLastModifiedTime(path).toMillis();
			if (m != lastModified) {
				reload();
			}
		} catch (IOException ignored) {
			// file missing: keep the current settings
		}
	}

	private static void reload() {
		long m;
		try {
			m = Files.getLastModifiedTime(path).toMillis();
		} catch (IOException e) {
			return; // file missing: keep the current settings
		}
		lastModified = m; // remembered first, so a broken file is not re-read on every poll
		try {
			Properties p = new Properties();
			try (Reader r = Files.newBufferedReader(path, StandardCharsets.UTF_8)) {
				p.load(r);
			}
			current = parse(p);
			logger.accept("[cartvoid] config loaded");
		} catch (IOException | RuntimeException e) {
			logger.accept("[cartvoid] could not read config, keeping previous values: " + e);
		}
	}

	public static VoidConfig parse(Properties p) {
		VoidConfig d = new VoidConfig();
		VoidConfig c = new VoidConfig();
		c.enabled = bool(p, "enabled", d.enabled);
		c.debugLog = bool(p, "debugLog", d.debugLog);

		c.scanRadius = clamp(integer(p, "scanRadius", d.scanRadius), 4, 12);
		c.minCraterBlocks = clamp(integer(p, "minCraterBlocks", d.minCraterBlocks), 1, 500);
		c.detectDelayTicks = clamp(integer(p, "detectDelayTicks", d.detectDelayTicks), 1, 40);
		c.finalCheckTicks = clamp(integer(p, "finalCheckTicks", d.finalCheckTicks), c.detectDelayTicks + 5, 200);
		c.maxCartDistance = clamp(real(p, "maxCartDistance", d.maxCartDistance), 8.0, 256.0);

		c.smokeClearSeconds = clamp(real(p, "smokeClearSeconds", d.smokeClearSeconds), 0.0, 30.0);
		c.extraDelaySeconds = clamp(real(p, "extraDelaySeconds", d.extraDelaySeconds), 0.0, 30.0);
		c.fadeInBlocksPerSecond = clamp(real(p, "fadeInBlocksPerSecond", d.fadeInBlocksPerSecond), 1.0, 200.0);
		c.fadeOutStartSeconds = clamp(real(p, "fadeOutStartSeconds", d.fadeOutStartSeconds), 0.0, 86400.0);
		c.fadeOutDurationSeconds = clamp(real(p, "fadeOutDurationSeconds", d.fadeOutDurationSeconds), 1.0, 86400.0);
		c.edgeSoftnessBlocks = clamp(real(p, "edgeSoftnessBlocks", d.edgeSoftnessBlocks), 0.2, 10.0);

		c.rippleSpeed = clamp(real(p, "rippleSpeed", d.rippleSpeed), 0.0, 20.0);
		c.rippleFrequency = clamp(real(p, "rippleFrequency", d.rippleFrequency), 0.0, 10.0);
		c.rippleAlphaDip = clamp(real(p, "rippleAlphaDip", d.rippleAlphaDip), 0.0, 0.6);
		c.rippleGlow = clamp(real(p, "rippleGlow", d.rippleGlow), 0.0, 0.3);

		c.maxCraters = clamp(integer(p, "maxCraters", d.maxCraters), 1, 200);
		c.maxRenderDistance = clamp(real(p, "maxRenderDistance", d.maxRenderDistance), 16.0, 256.0);
		return c;
	}

	public static String defaultsText() {
		VoidConfig d = new VoidConfig();
		StringBuilder s = new StringBuilder();
		s.append("# Cart Void settings. Save the file while the game is running and it reloads by itself.\n");
		s.append("# Times are in seconds, sizes in blocks. Bad values are clamped to a safe range.\n\n");

		s.append("# Master switch.\nenabled=").append(d.enabled).append("\n");
		s.append("# Writes what the mod detects into logs/latest.log (useful to report problems).\ndebugLog=").append(d.debugLog).append("\n\n");

		s.append("# --- Detection\n");
		s.append("# How far around a TNT minecart the mod remembers blocks (4-12). Must cover the blast.\nscanRadius=").append(d.scanRadius).append("\n");
		s.append("# Minimum number of destroyed solid blocks before a void is created.\nminCraterBlocks=").append(d.minCraterBlocks).append("\n");
		s.append("# Ticks (20 = 1 second) to wait after the cart vanishes before measuring the crater.\ndetectDelayTicks=").append(d.detectDelayTicks).append("\n");
		s.append("# Ticks after the cart vanishes for a second measurement (catches late block updates, high ping).\nfinalCheckTicks=").append(d.finalCheckTicks).append("\n");
		s.append("# Ignore carts that vanish farther than this from you.\nmaxCartDistance=").append(fmt(d.maxCartDistance)).append("\n\n");

		s.append("# --- Timing\n");
		s.append("# Estimated time the explosion smoke lasts.\nsmokeClearSeconds=").append(fmt(d.smokeClearSeconds)).append("\n");
		s.append("# Extra wait after the smoke is gone. Fade in starts at smokeClearSeconds + extraDelaySeconds.\nextraDelaySeconds=").append(fmt(d.extraDelaySeconds)).append("\n");
		s.append("# Fade in speed: how many blocks per second the black travels from top to bottom.\nfadeInBlocksPerSecond=").append(fmt(d.fadeInBlocksPerSecond)).append("\n");
		s.append("# Seconds after the explosion when the fade out begins (300 = 5 minutes).\nfadeOutStartSeconds=").append(fmt(d.fadeOutStartSeconds)).append("\n");
		s.append("# How long the fade out takes, top to bottom.\nfadeOutDurationSeconds=").append(fmt(d.fadeOutDurationSeconds)).append("\n");
		s.append("# Softness (in blocks) of the moving fade edge.\nedgeSoftnessBlocks=").append(fmt(d.edgeSoftnessBlocks)).append("\n\n");

		s.append("# --- Ripple (constant animation)\n");
		s.append("# Ripple speed (radians per second). 0 = no movement.\nrippleSpeed=").append(fmt(d.rippleSpeed)).append("\n");
		s.append("# Ripple density (radians per block). Higher = tighter rings.\nrippleFrequency=").append(fmt(d.rippleFrequency)).append("\n");
		s.append("# How much the black thins out at the ripple troughs (0 = perfectly solid, 0.6 max).\nrippleAlphaDip=").append(fmt(d.rippleAlphaDip)).append("\n");
		s.append("# How much the ripple crests lighten the black (0 = pure black, 0.3 max).\nrippleGlow=").append(fmt(d.rippleGlow)).append("\n\n");

		s.append("# --- Limits\n");
		s.append("# Most voids kept at once (oldest is dropped first).\nmaxCraters=").append(d.maxCraters).append("\n");
		s.append("# Voids farther than this from the camera are not drawn.\nmaxRenderDistance=").append(fmt(d.maxRenderDistance)).append("\n");
		return s.toString();
	}

	private static String fmt(double v) {
		return String.format(Locale.ROOT, "%s", v);
	}

	private static boolean bool(Properties p, String key, boolean def) {
		String v = p.getProperty(key);
		if (v == null) {
			return def;
		}
		v = v.trim().toLowerCase(Locale.ROOT);
		if (v.equals("true")) {
			return true;
		}
		if (v.equals("false")) {
			return false;
		}
		return def;
	}

	private static int integer(Properties p, String key, int def) {
		String v = p.getProperty(key);
		if (v == null) {
			return def;
		}
		try {
			return Integer.parseInt(v.trim());
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static double real(Properties p, String key, double def) {
		String v = p.getProperty(key);
		if (v == null) {
			return def;
		}
		try {
			double r = Double.parseDouble(v.trim());
			return Double.isNaN(r) || Double.isInfinite(r) ? def : r;
		} catch (NumberFormatException e) {
			return def;
		}
	}

	private static int clamp(int v, int lo, int hi) {
		return Math.max(lo, Math.min(hi, v));
	}

	private static double clamp(double v, double lo, double hi) {
		return Math.max(lo, Math.min(hi, v));
	}
}
