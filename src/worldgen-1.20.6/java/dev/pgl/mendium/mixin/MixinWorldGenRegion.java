package dev.pgl.mendium.mixin;

import dev.pgl.mendium.Chunks;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.EmptyLevelChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A feature that reads too far from the chunk being generated crashed the server. It now finds an empty chunk there.
 * Vanilla also crashed on optional reads, although their callers expect null: that is how it looks up a distant biome.
 * Higher priority than Lithium, which until 1.20.6 replaces two of these methods with its own, that also throw.
 */
@Mixin(value = WorldGenRegion.class, priority = 1500)
public abstract class MixinWorldGenRegion {
    @Shadow @Final private ServerLevel level;

    @Unique
    private ChunkAccess mendium$emptyChunk(int x, int z) {
        Chunks.warnTooFar(x, z);
        return new EmptyLevelChunk(this.level, new ChunkPos(x, z), ((LevelReader) (Object) this).getBiome(new BlockPos(x << 4, 64, z << 4)));
    }

    @Inject(method = "getChunk(IILnet/minecraft/world/level/chunk/status/ChunkStatus;Z)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At(value = "NEW", target = "java/lang/IllegalStateException"), cancellable = true)
    private void mendium$insteadOfCrashing(int x, int z, ChunkStatus status, boolean required, CallbackInfoReturnable<ChunkAccess> cir) {
        cir.setReturnValue(required ? mendium$emptyChunk(x, z) : null);
    }

    @Inject(method = "getChunk(II)Lnet/minecraft/world/level/chunk/ChunkAccess;", at = @At(value = "NEW", target = "java/lang/NullPointerException"), cancellable = true, expect = 0)
    private void mendium$insteadOfCrashingLithium(int x, int z, CallbackInfoReturnable<ChunkAccess> cir) {
        cir.setReturnValue(mendium$emptyChunk(x, z));
    }

    @Inject(method = "getBlockState", at = @At(value = "NEW", target = "java/lang/NullPointerException"), cancellable = true, expect = 0)
    private void mendium$insteadOfCrashingLithium(BlockPos pos, CallbackInfoReturnable<BlockState> cir) {
        cir.setReturnValue(mendium$emptyChunk(pos.getX() >> 4, pos.getZ() >> 4).getBlockState(pos));
    }
}
