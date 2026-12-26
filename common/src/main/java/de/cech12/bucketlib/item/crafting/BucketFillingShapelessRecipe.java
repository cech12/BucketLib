package de.cech12.bucketlib.item.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.item.crafting.BucketFillingRecipeUtil.Content;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public class BucketFillingShapelessRecipe extends ShapelessRecipe {

    private final CraftingBookCategory category;
    private final List<Ingredient> ingredients;
    private final Content content;

    public BucketFillingShapelessRecipe(String group, CraftingBookCategory category, List<Ingredient> ingredients, BucketFillingType fillingType, Optional<Fluid> fluid, Optional<Block> block, Optional<EntityType<?>> entityType) {
        this(group, category, ingredients, Content.fromFields(fillingType, fluid, block, entityType).validate().getOrThrow(IllegalArgumentException::new));
    }

    private BucketFillingShapelessRecipe(String group, CraftingBookCategory category, List<Ingredient> ingredients, Content content) {
        super(group, category, ItemStack.EMPTY, ingredients); //the result depends on the used bucket, see assemble and display
        this.category = category;
        this.ingredients = ingredients;
        this.content = content;
    }

    /**
     * Calculated on demand, because item components and tags are not available while the recipe is loaded. A recipe
     * without a bucket that can hold the content is not displayed.
     */
    @Override
    @NotNull
    public List<RecipeDisplay> display() {
        return BucketFillingRecipeUtil.resultDisplay(this.content, this.ingredients.stream())
                .<RecipeDisplay>map(result -> new ShapelessCraftingRecipeDisplay(
                        this.ingredients.stream().map(Ingredient::display).toList(),
                        result,
                        new SlotDisplay.ItemSlotDisplay(Items.CRAFTING_TABLE)))
                .stream().toList();
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingInput input) {
        return BucketFillingRecipeUtil.remainingItems(content, input.items(), super.getRemainingItems(input));
    }

    /**
     * Used to check if a recipe matches current crafting inventory
     */
    @Override
    public boolean matches(@NotNull CraftingInput input, @NotNull Level level) {
        return super.matches(input, level) && BucketFillingRecipeUtil.targetSlot(content, input.items()) >= 0;
    }

    /**
     * Returns an Item that is the result of this recipe
     */
    @Override
    @NotNull
    public ItemStack assemble(@NotNull CraftingInput input, @NotNull HolderLookup.Provider provider) {
        return BucketFillingRecipeUtil.getAssembledBucket(content, input.items());
    }

    @Override
    @NotNull
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer<ShapelessRecipe>) (Object) Serializer.INSTANCE;
    }

    public static class Serializer implements RecipeSerializer<BucketFillingShapelessRecipe> {

        public static final Serializer INSTANCE = new Serializer();

        private static final MapCodec<BucketFillingShapelessRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
                Codec.STRING.optionalFieldOf("group", "").forGetter(ShapelessRecipe::group),
                CraftingBookCategory.CODEC.fieldOf("category").orElse(CraftingBookCategory.MISC).forGetter(recipe -> recipe.category),
                Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter(recipe -> recipe.ingredients),
                Content.MAP_CODEC.forGetter(recipe -> recipe.content)
        ).apply(instance, BucketFillingShapelessRecipe::new));

        private static final StreamCodec<RegistryFriendlyByteBuf, BucketFillingShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.STRING_UTF8, ShapelessRecipe::group,
                CraftingBookCategory.STREAM_CODEC, recipe -> recipe.category,
                Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), recipe -> recipe.ingredients,
                Content.STREAM_CODEC, recipe -> recipe.content,
                BucketFillingShapelessRecipe::new);

        private Serializer() {
        }

        @Override
        @NotNull
        public MapCodec<BucketFillingShapelessRecipe> codec() {
            return CODEC;
        }

        @Override
        @NotNull
        public StreamCodec<RegistryFriendlyByteBuf, BucketFillingShapelessRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }

}
