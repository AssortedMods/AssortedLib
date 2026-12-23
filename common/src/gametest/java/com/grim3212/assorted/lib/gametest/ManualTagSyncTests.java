package com.grim3212.assorted.lib.gametest;

import com.grim3212.assorted.lib.manual.ManualIngredientTags;
import com.grim3212.assorted.lib.manual.ManualSlot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.NonNullList;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.level.ItemLike;

import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The manual's tag notes on a dedicated server. 1.21.1 sends recipe ingredients to clients as plain item
 * lists, so a client has to be told by the server which tags an ingredient was written with; without that
 * the gold slot and its "accepts any" line only ever showed in single player.
 */
final class ManualTagSyncTests {

    private ManualTagSyncTests() {
    }

    static void register(BiConsumer<String, Consumer<GameTestHelper>> out) {
        out.accept("manual_tags_reach_a_client_of_a_dedicated_server", ManualTagSyncTests::tagsReachAClientOfADedicatedServer);
        out.accept("manual_tags_survive_an_ingredient_that_cannot_be_written", ManualTagSyncTests::tagsSurviveAnIngredientThatCannotBeWritten);
    }

    private static void tagsReachAClientOfADedicatedServer(GameTestHelper helper) {
        Map<List<ResourceLocation>, List<TagKey<Item>>> table = ManualIngredientTags.table(helper.getLevel().getServer());

        // The table survives the wire format the packet uses.
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        new ManualIngredientTags.Packet(table).encode(buf);
        Map<List<ResourceLocation>, List<TagKey<Item>>> received = ManualIngredientTags.Packet.decode(buf).tags();
        helper.assertValueEqual(received, table, "the tag table after a trip through the packet");

        // A chest's planks, as a client of a dedicated server gets them: every plank, listed one by one.
        Ingredient asWritten = Ingredient.of(ItemTags.PLANKS);
        Ingredient asSent = Ingredient.of(Arrays.stream(asWritten.getItems()).map(ItemStack::getItem).toArray(ItemLike[]::new));
        ManualSlot slot = ManualSlot.of(asSent);

        ManualIngredientTags.clear();
        try {
            helper.assertTrue(slot.tags().isEmpty(), "a plain item list named tags before the server sent any: " + slot.tags());
            ManualIngredientTags.apply(received);
            helper.assertTrue(slot.tags().contains(ItemTags.PLANKS), "the slot did not name #minecraft:planks once the server's tags arrived: " + slot.tags());
            helper.assertTrue(slot.isChoice(), "the planks slot was not drawn as a choice");
        } finally {
            ManualIngredientTags.clear();
        }
        helper.succeed();
    }

    /** Reading tags runs for every recipe as a player joins, so an ingredient that throws must not stop it. */
    private static void tagsSurviveAnIngredientThatCannotBeWritten(GameTestHelper helper) {
        Ingredient unwritable = unwritable();
        helper.assertTrue(ManualSlot.of(unwritable).tags().isEmpty(), "an ingredient that cannot be written named tags");

        // The server's table skips that recipe and still reads the rest.
        Map<List<ResourceLocation>, List<TagKey<Item>>> table = ManualIngredientTags.table(List.of(
                recipe("unwritable", unwritable), recipe("planks", Ingredient.of(ItemTags.PLANKS))));
        helper.assertTrue(table.values().contains(List.of(ItemTags.PLANKS)), "the recipe beside an unwritable one lost its tags: " + table);
        helper.succeed();
    }

    private static RecipeHolder<?> recipe(String name, Ingredient ingredient) {
        return new RecipeHolder<>(ResourceLocation.fromNamespaceAndPath("assortedlib_test", name),
                new ShapelessRecipe("", CraftingBookCategory.MISC, new ItemStack(Items.STICK), NonNullList.of(Ingredient.EMPTY, ingredient)));
    }

    /** An ingredient its codec throws on. By reflection, as only NeoForge opens the value type. */
    private static Ingredient unwritable() {
        try {
            Class<?> valueType = Class.forName(Ingredient.class.getName() + "$Value");
            List<ItemStack> items = List.of(new ItemStack(Items.STICK));
            Object value = Proxy.newProxyInstance(valueType.getClassLoader(), new Class<?>[]{valueType}, (proxy, method, args) -> switch (method.getName()) {
                case "getItems" -> items;
                case "hashCode" -> System.identityHashCode(proxy);
                case "equals" -> proxy == args[0];
                default -> "an unwritable value";
            });
            Method fromValues = Ingredient.class.getDeclaredMethod("fromValues", Stream.class);
            fromValues.setAccessible(true);
            return (Ingredient) fromValues.invoke(null, Stream.of(value));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("could not build an ingredient that cannot be written", e);
        }
    }
}
