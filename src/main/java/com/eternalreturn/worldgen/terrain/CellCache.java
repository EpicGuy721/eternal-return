package com.eternalreturn.worldgen.terrain;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * A fixed-size cache of values keyed by a grid cell, shared by the world generation threads without locks: each cell has
 * one slot (picked by a mixed hash of its coordinates), and a newer cell simply replaces an older one in its slot. Reads
 * never wait, so many threads asking at once (C2ME's workers all looking up sinkholes for every biome sample) don't queue
 * behind each other as they did behind a synchronized map. A value is only ever computed from the world seed and the
 * biome layout, so two threads computing the same cell at once get equal values and either may win.
 */
public final class CellCache<V> {
	private record Entry<V>(int x, int z, V value) {
	}

	private final AtomicReferenceArray<Entry<V>> slots;
	private final int mask;

	/** @param size the number of slots, a power of two */
	public CellCache(int size) {
		if (Integer.bitCount(size) != 1) {
			throw new IllegalArgumentException("size must be a power of two");
		}
		this.slots = new AtomicReferenceArray<>(size);
		this.mask = size - 1;
	}

	/** The cached value of this cell, or null. */
	public V get(int x, int z) {
		Entry<V> entry = this.slots.get(this.slot(x, z));
		return entry != null && entry.x == x && entry.z == z ? entry.value : null;
	}

	public void put(int x, int z, V value) {
		this.slots.set(this.slot(x, z), new Entry<>(x, z, value));
	}

	private int slot(int x, int z) {
		long h = x * 0x9E3779B97F4A7C15L + z * 0xC2B2AE3D27D4EB4FL;
		h ^= h >>> 29;
		h *= 0xBF58476D1CE4E5B9L;
		h ^= h >>> 32;
		return (int) h & this.mask;
	}
}
