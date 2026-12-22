package dev.pgl.mendium.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.pgl.mendium.Chunks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Neighbouring comparators are notified on every spawner, vault or container change, which waited for the chunk next door. */
@Mixin(Level.class)
public class MixinLevel {
    @WrapOperation(method = "updateNeighbourForOutputSignal", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;hasChunkAt(Lnet/minecraft/core/BlockPos;)Z"))
    private boolean mendium$onlyReadyChunk(Level level, BlockPos pos, Operation<Boolean> original) {
        return original.call(level, pos) && Chunks.ready(level, pos);
    }

    /** Second block (behind a solid one): vanilla does not even check that its chunk exists. */
    @WrapOperation(method = "updateNeighbourForOutputSignal", at = @At(value = "INVOKE", ordinal = 1, target = "Lnet/minecraft/world/level/Level;getBlockState(Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
    private BlockState mendium$onlyReadySecondChunk(Level level, BlockPos pos, Operation<BlockState> original) {
        return Chunks.ready(level, pos) ? original.call(level, pos) : Blocks.AIR.defaultBlockState();
    }
}
