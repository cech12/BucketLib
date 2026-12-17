package de.cech12.bucketlib.item.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.util.RegistryUtil;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapelessRecipe;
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
                    BucketFillingType.CODEC.fieldOf("filling_type").forGetter((recipe) -> recipe.fillingType),
                    RegistryUtil.FLUID_CODEC.optionalFieldOf("fluid").forGetter(recipe -> Optional.ofNullable(recipe.fluid)),
                    RegistryUtil.BLOCK_CODEC.optionalFieldOf("block").forGetter(recipe -> Optional.ofNullable(recipe.block)),
                    RegistryUtil.ENTITY_TYPE_CODEC.optionalFieldOf("entity").forGetter(recipe -> Optional.ofNullable(recipe.entityType))
            ).apply(instance, BucketFillingShapelessRecipe::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, BucketFillingShapelessRecipe> STREAM_CODEC = StreamCodec.composite(
            CommonInfo.STREAM_CODEC, (recipe) -> recipe.commonInfo,
            CraftingBookInfo.STREAM_CODEC, (recipe) -> recipe.bookInfo,
            Ingredient.CONTENTS_STREAM_CODEC.apply(ByteBufCodecs.list()), (o) -> o.ingredients,
            BucketFillingType.STREAM_CODEC, (recipe) -> recipe.fillingType,
            ByteBufCodecs.optional(RegistryUtil.STREAM_FLUID_CODEC), (recipe) -> Optional.ofNullable(recipe.fluid),
            ByteBufCodecs.optional(RegistryUtil.STREAM_BLOCK_CODEC), (recipe) -> Optional.ofNullable(recipe.block),
            ByteBufCodecs.optional(RegistryUtil.STREAM_ENTITY_TYPE_CODEC), (recipe) -> Optional.ofNullable(recipe.entityType),
            BucketFillingShapelessRecipe::new
    );
    public static final RecipeSerializer<BucketFillingShapelessRecipe> SERIALIZER = new RecipeSerializer<>(MAP_CODEC, STREAM_CODEC);

    private final Recipe.CommonInfo commonInfo;
    private final CraftingRecipe.CraftingBookInfo bookInfo;
    private final List<Ingredient> ingredients;
    private final BucketFillingType fillingType;
    private final Holder<Fluid> fluid;
    private final Holder<Block> block;
    private final Holder<EntityType<?>> entityType;

    public BucketFillingShapelessRecipe(Recipe.CommonInfo commonInfo, CraftingRecipe.CraftingBookInfo bookInfo, List<Ingredient> ingredients, BucketFillingType fillingType, Optional<Holder<Fluid>> fluid, Optional<Holder<Block>> block, Optional<Holder<EntityType<?>>> entityType) {
        super(commonInfo, bookInfo, ItemStackTemplate.fromNonEmptyStack(getAssembledBucket(new BucketFillingRecipeUtil.Content(fillingType, fluid.orElse(null), block.orElse(null), entityType.orElse(null)), ingredients.stream().map(ingredient -> ingredient.items().map(itemHolder -> new ItemStack(itemHolder.value())).toList()).flatMap(List::stream).toList())), ingredients);
        this.commonInfo = commonInfo;
        this.bookInfo = bookInfo;
        this.ingredients = ingredients;
        this.fillingType = fillingType;
        this.fluid = fluid.orElse(null);
        this.block = block.orElse(null);
        this.entityType = entityType.orElse(null);
    }

    private BucketFillingRecipeUtil.Content content() {
        return new BucketFillingRecipeUtil.Content(this.fillingType, this.fluid, this.block, this.entityType);
    }

    private static ItemStack getAssembledBucket(BucketFillingRecipeUtil.Content content, List<ItemStack> itemStacks) {
        ItemStack bucket = BucketFillingRecipeUtil.getAssembledBucket(content, itemStacks);
        if (bucket.isEmpty()) {
            throw new IllegalStateException("BucketFillingShapelessRecipe was used for a non UniversalBucketItem. This is not supported!");
        }
        return bucket;
    }

    /**
     * Used to check if a recipe matches current crafting inventory
     */
    @Override
    public boolean matches(@NotNull CraftingInput input, @NotNull Level level) {
        return BucketFillingRecipeUtil.matches(this.content(), input.items()) && super.matches(input, level);
    }

    /**
     * Returns an Item that is the result of this recipe
     */
    @Override
    @NotNull
    public ItemStack assemble(CraftingInput input) {
        return getAssembledBucket(this.content(), input.items());
    }

    @Override
    @NotNull
    public RecipeSerializer<ShapelessRecipe> getSerializer() {
        return (RecipeSerializer<ShapelessRecipe>) (Object) SERIALIZER;
    }

}
