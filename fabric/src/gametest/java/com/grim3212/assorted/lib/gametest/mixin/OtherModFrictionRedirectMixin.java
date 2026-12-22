package com.grim3212.assorted.lib.gametest.mixin;

import com.grim3212.assorted.lib.gametest.FabricMixinCompatTests;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Block;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Stands in for another mod that redirects the ground friction read in {@code LivingEntity#travelInAir}
 * and needs its redirect to apply. Only one redirect can own a call, so if Assorted Lib redirects
 * it too, one of the two is dropped and the game stops while loading.
 */
@Mixin(LivingEntity.class)
public abstract class OtherModFrictionRedirectMixin {

    @Redirect(
            method = "travelInAir",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/Block;getFriction()F"),
            require = 1
    )
    private float assortedlibtest_otherModsFriction(Block block) {
        FabricMixinCompatTests.OTHER_MOD_FRICTION_READS.incrementAndGet();
        return block.getFriction();
    }
}
