package com.cartvoid.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/** All active craters. */
final class CraterStore {
	private CraterStore() {
	}

	private static final List<Crater> LIST = new CopyOnWriteArrayList<>();

	static List<Crater> all() {
		return LIST;
	}

	static void add(Crater c, int max) {
		LIST.add(c);
		while (LIST.size() > max) {
			LIST.remove(0);
		}
	}

	static void remove(Crater c) {
		LIST.remove(c);
	}

	static void clear() {
		LIST.clear();
	}
}
