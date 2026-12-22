package dev.pgl.mendium.mixin;

import io.github.apace100.apoli.component.PowerHolderComponent;
import io.github.apace100.apoli.power.type.ModifyPlayerSpawnPowerType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * O Apoli confere se a cama está obstruída (carregando o chunk dela) antes de ver se o jogador tem um poder que
 * muda o spawn. Sem o poder, a resposta não muda nada: getRespawnDimension e isRespawnForced devolvem o original.
 * Prioridade maior que a do Apoli porque o método alvo é adicionado pelo mixin dele.
 */
@Mixin(value = ServerPlayer.class, priority = 1500)
public class MixinServerPlayerApoli {
    /** No renascimento o Apoli usa a resposta de verdade, com ou sem poder. */
    @Unique
    private boolean mendium$needsRealAnswer;

    @Inject(method = "apoli$hasRealRespawnPoint", at = @At("HEAD"), remap = false)
    private void mendium$realAnswerStart(CallbackInfoReturnable<Boolean> cir) {
        this.mendium$needsRealAnswer = true;
    }

    @Inject(method = "apoli$hasRealRespawnPoint", at = @At("RETURN"), remap = false)
    private void mendium$realAnswerEnd(CallbackInfoReturnable<Boolean> cir) {
        this.mendium$needsRealAnswer = false;
    }

    @Inject(method = "apoli$hasObstructedOriginalSpawnPoint", at = @At("HEAD"), cancellable = true, remap = false)
    private void mendium$skipWithoutSpawnPower(CallbackInfoReturnable<Boolean> cir) {
        if (!this.mendium$needsRealAnswer && !PowerHolderComponent.hasPowerType((Entity) (Object) this, ModifyPlayerSpawnPowerType.class)) {
            cir.setReturnValue(false);
        }
    }
}
