package com.eternalreturn.client.compat;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkSectionPos;

/**
 * Chunk sections built while ColorLight was still filling in its light (ColorLightBakeWaitMixin stopped waiting for it):
 * built again on the first client tick after the update is done, so their colours come out right.
 */
public final class ColorLightRebuilds {
	private static final Set<Long> SECTIONS = ConcurrentHashMap.newKeySet();
	private static volatile ReentrantLock lock;
	private static boolean registered;

	private ColorLightRebuilds() {
	}

	public static void add(ReentrantLock engineLock, BlockPos pos) {
		lock = engineLock;
		SECTIONS.add(ChunkSectionPos.asLong(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4));
	}

	/** Called once from the client initializer when ColorLight is installed. */
	public static synchronized void register() {
		if (registered) {
			return;
		}
		registered = true;
		ClientTickEvents.END_CLIENT_TICK.register(ColorLightRebuilds::tick);
	}

	private static void tick(MinecraftClient client) {
		ReentrantLock engineLock = lock;
		if (SECTIONS.isEmpty() || engineLock == null || engineLock.isLocked() || client.worldRenderer == null) {
			return;
		}
		for (var iterator = SECTIONS.iterator(); iterator.hasNext(); ) {
			long section = iterator.next();
			iterator.remove();
			client.worldRenderer.scheduleBlockRender(ChunkSectionPos.unpackX(section), ChunkSectionPos.unpackY(section), ChunkSectionPos.unpackZ(section));
		}
	}
}
