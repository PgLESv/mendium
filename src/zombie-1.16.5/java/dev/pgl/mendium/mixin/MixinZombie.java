package dev.pgl.mendium.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.pgl.mendium.Chunks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.NaturalSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Up to 50 attempts as far as 40 blocks away: every unloaded chunk was loaded or generated on the spot. */
@Mixin(Zombie.class)
public class MixinZombie {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/NaturalSpawner;isSpawnPositionOk(Lnet/minecraft/world/entity/SpawnPlacements$Type;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/entity/EntityType;)Z"))
    private boolean mendium$onlyReadyChunk(SpawnPlacements.Type placement, LevelReader level, BlockPos pos, EntityType<?> type, Operation<Boolean> original) {
        return Chunks.ready(level, pos) && original.call(placement, level, pos, type);
    }
}
