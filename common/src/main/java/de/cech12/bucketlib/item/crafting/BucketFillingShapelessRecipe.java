package de.cech12.bucketlib.item.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.item.crafting.BucketFillingRecipeUtil.Content;
import net.minecraft.core.NonNullList;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import net.minecraft.world.item.crafting.display.ShapelessCraftingRecipeDisplay;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Optional;

public class BucketFillingShapelessRecipe extends ShapelessRecipe {

    private static final MapCodec<BucketFillingShapelessRecipe> MAP_CODEC = RecordCodecBuilder.mapCodec((instance) ->
            instance.group(
                    CommonInfo.MAP_CODEC.forGetter((recipe) -> recipe.commonInfo),
                    CraftingBookInfo.MAP_CODEC.forGetter((recipe) -> recipe.bookInfo),
                    Ingredient.CODEC.listOf(1, 9).fieldOf("ingredients").forGetter((o) -> o.ingredients),
                    Content.MAP_CODEC.forGetter(recipe -> recipe.content)
            ).apply(instance, BucketFillingShapelessRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BucketFillingShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
            CommonInfo.STREAM_CODEC, (recipe) -> recipe.commonInfo,
            CraftingBookInfo.STREAM_CODEC, (recipe) -> recipe.bookInfo,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), (o) -> o.ingredients,
            Content.STREAM_CODEC, recipe -> recipe.content,
            BucketFillingShapelessRecipe::new
    );
    public static final RecipeSerializer<BucketFillingShapelessRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final Recipe.CommonInfo commonInfo;
    private final CraftingRecipe.CraftingBookInfo bookInfo;
    private final List<Ingredient> ingredients;
    private final Content content;

    public BucketFillingShapelessRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, List<Ingredient> ingredients, BucketFillingType fillingType, Optional<Holder<Fluid>> fluid, Optional<Holder<Block>> block, Optional<Holder<EntityType<?>>> entityType) {
        this(commonInfo, bookInfo, ingredients, Content.fromFields(fillingType, fluid, block, entityType).validate().getOrThrow(IllegalArgumentException::new));
    }

    private BucketFillingShapelessRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, List<Ingredient> ingredients, Content content) {
        super(commonInfo, bookInfo, null, ingredients); //the result depends on the used bucket, see assemble and display
        this.commonInfo = commonInfo;
        this.bookInfo = bookInfo;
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
    public ItemStack assemble(CraftingInput input) {
        return BucketFillingRecipeUtil.getAssembledBucket(content, input.items());
    }

    @Override
    @NotNull
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer<ShapelessRecipe>) (Object) SERIALIZER;
    }

}
