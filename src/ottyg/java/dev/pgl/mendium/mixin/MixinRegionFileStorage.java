package dev.pgl.mendium.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.pgl.mendium.TickListFilter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileStorage;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import java.io.DataInputStream;
import java.io.IOException;

@Mixin(RegionFileStorage.class)
public class MixinRegionFileStorage {
    /** Filters the chunk before its NBT becomes objects, so a 1 GB chunk is never fully loaded. */
    @WrapOperation(method = "read", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/chunk/storage/RegionFile;getChunkDataInputStream(Lnet/minecraft/world/level/ChunkPos;)Ljava/io/DataInputStream;"))
    private DataInputStream mendium$dedupeOnRead(RegionFile file, ChunkPos pos, Operation<DataInputStream> original) throws IOException {
        DataInputStream raw = original.call(file, pos);
        return raw == null ? null : TickListFilter.filterChunk(raw, pos);
    }
}
