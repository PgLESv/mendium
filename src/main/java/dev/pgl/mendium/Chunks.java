package dev.pgl.mendium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;

public final class Chunks {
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
}
