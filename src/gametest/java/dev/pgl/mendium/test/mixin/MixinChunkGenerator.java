package dev.pgl.mendium.test.mixin;

import dev.pgl.mendium.test.Tests;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Runs where features do, with the real region of the chunk being generated. */
@Mixin(ChunkGenerator.class)
public class MixinChunkGenerator {
    @Inject(method = "applyBiomeDecoration", at = @At("HEAD"))
    private void mendium$badFeature(WorldGenLevel region, ChunkAccess chunk, StructureManager structures, CallbackInfo ci) {
        if (chunk.getPos().equals(Tests.BAD_FEATURE_CHUNK)) Tests.badFeature(region, chunk);
    }
}
