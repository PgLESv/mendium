package dev.pgl.mendium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;

public final class Chunks {
    private static volatile boolean warnedTooFar;

    /**
     * false only when reading {@code pos} would block the server thread until the chunk loads or generates.
     * Vanilla's {@code hasChunkAt} already answers true while the chunk is still queued.
     */
    public static boolean ready(LevelReader level, BlockPos pos) {
        if (!(level instanceof ServerLevel)) return true;
        ServerLevel server = (ServerLevel) level;
        return !server.getServer().isSameThread()
                || server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }

    /** Only the first time, unless logging is on: one bad feature reads thousands of blocks. The stack trace names the mod. */
    public static void warnTooFar(int x, int z) {
        if (warnedTooFar && !Config.LOG) return;
        warnedTooFar = true;
        Config.LOGGER.warn("[{}] a mod read chunk {} {}, too far from the chunk being generated. Without this fix the server would have crashed",
                Config.MOD_ID, x, z, new Throwable("Not a crash, only shows which mod did it"));
    }
}
