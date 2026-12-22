package dev.pgl.mendium.mixin;

import dev.pgl.mendium.LiveTickLists;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.storage.ChunkSerializer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkSerializer.class)
public class MixinChunkSerializer {
    /** Antes de salvar, limpa a lista em memória (os mods gravam a lista depois deste ponto). */
    @Inject(method = "write", at = @At("HEAD"))
    private static void mendium$dedupeBeforeSave(ServerLevel level, ChunkAccess chunk, CallbackInfoReturnable<CompoundTag> cir) {
        LiveTickLists.dedupe(chunk);
    }
}
