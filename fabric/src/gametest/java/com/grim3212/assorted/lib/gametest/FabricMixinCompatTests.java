package com.grim3212.assorted.lib.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;

import java.lang.reflect.Method;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static com.grim3212.assorted.lib.gametest.LibTestSupport.WORK;

/**
 * Assorted Lib's mixins beside another mod's. {@code OtherModFrictionRedirectMixin} in this source
 * set redirects the same friction read Assorted Lib changes; if the two clash the game never gets
 * as far as running a test.
 */
public final class FabricMixinCompatTests {

    private FabricMixinCompatTests() {
    }

    /** Times the stand-in mod's redirect has answered for the ground friction. */
    public static final AtomicInteger OTHER_MOD_FRICTION_READS = new AtomicInteger();

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("fabric_friction_shares_the_call_with_another_mods_redirect", FabricMixinCompatTests::frictionSharesTheCall);
    }

    private static void frictionSharesTheCall(GameTestHelper helper) {
        boolean ours = false;
        for (Method method : LivingEntity.class.getDeclaredMethods()) {
            // Mixin renames a merged handler to <kind>$<id>$assortedlib$<name without its mod prefix>.
            ours |= method.getName().startsWith("wrapOperation$") && method.getName().endsWith("rewriteFrictionValueForWorldlyBlocks");
        }
        helper.assertTrue(ours, "Assorted Lib's friction handler was not applied to LivingEntity");

        int before = OTHER_MOD_FRICTION_READS.get();
        helper.spawn(EntityTypes.PIG, WORK);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(OTHER_MOD_FRICTION_READS.get() > before, "the other mod's friction redirect was never called for a mob standing on the ground");
            helper.succeed();
        });
    }
}
