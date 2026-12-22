package dev.pgl.mendium.mixin;

import dev.pgl.mendium.LiveTickLists;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.SerializableChunkData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SerializableChunkData.class)
public class MixinChunkSerializer {
    /** Cleans the in-memory list before saving (the mods write it after this point). */
    @Inject(method = "copyOf", at = @At("HEAD"))
    private static void mendium$dedupeBeforeSave(ServerLevel level, ChunkAccess chunk, CallbackInfoReturnable<SerializableChunkData> cir) {
        LiveTickLists.dedupe(chunk);
    }
}
