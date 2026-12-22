package dev.pgl.mendium;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelReader;

public final class Chunks {
    /**
     * false só quando ler {@code pos} travaria a thread do servidor esperando o chunk carregar ou gerar.
     * O {@code hasChunkAt} do jogo já responde true com o chunk ainda na fila.
     */
    public static boolean ready(LevelReader level, BlockPos pos) {
        return !(level instanceof ServerLevel server)
                || !server.getServer().isSameThread()
                || server.getChunkSource().getChunkNow(pos.getX() >> 4, pos.getZ() >> 4) != null;
    }
}
