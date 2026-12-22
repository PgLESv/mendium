package dev.pgl.mendium.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.pgl.mendium.Chunks;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.LevelReader;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Até 50 tentativas a 40 blocos de distância: cada chunk não carregado era carregado ou gerado na hora. */
@Mixin(Zombie.class)
public class MixinZombie {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/SpawnPlacements;isSpawnPositionOk(Lnet/minecraft/world/entity/EntityType;Lnet/minecraft/world/level/LevelReader;Lnet/minecraft/core/BlockPos;)Z"))
    private boolean mendium$onlyReadyChunk(EntityType<?> type, LevelReader level, BlockPos pos, Operation<Boolean> original) {
        return Chunks.ready(level, pos) && original.call(type, level, pos);
    }
}
