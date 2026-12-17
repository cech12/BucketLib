package de.cech12.bucketlib.item.crafting;

import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.util.BucketLibUtil;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

import java.util.List;

/**
 * Shared logic of the shaped and shapeless bucket filling recipes.
 */
final class BucketFillingRecipeUtil {

    private BucketFillingRecipeUtil() {}

    /** Content of a bucket filling recipe. Unused contents are null. */
    record Content(BucketFillingType fillingType, Holder<Fluid> fluid, Holder<Block> block, Holder<EntityType<?>> entityType) {

        /** @return true if the bucket can hold the content of the recipe */
        boolean canBeFilledInto(UniversalBucketItem bucket) {
            return switch (this.fillingType) {
                case BLOCK -> bucket.canHoldBlock(this.block.value());
                case ENTITY -> bucket.canHoldEntity(this.entityType.value()) && (this.fluid == null || bucket.canHoldFluid(this.fluid.value()));
                case FLUID -> bucket.canHoldFluid(this.fluid.value());
                case MILK -> bucket.canMilkEntities();
            };
        }

        /** @return a copy of the (empty) bucket filled with the content of the recipe */
        ItemStack fill(ItemStack bucket) {
            return switch (this.fillingType) {
                case BLOCK -> BucketLibUtil.addBlock(bucket, this.block.value());
                case ENTITY -> BucketLibUtil.addEntityType(this.fluid != null ? BucketLibUtil.addFluid(bucket, this.fluid.value()) : bucket, this.entityType.value());
                case FLUID -> BucketLibUtil.addFluid(bucket, this.fluid.value());
                case MILK -> BucketLibUtil.addMilk(bucket);
            };
        }
    }

    private static boolean isEmptyUniversalBucket(ItemStack stack) {
        return stack.getItem() instanceof UniversalBucketItem && BucketLibUtil.isEmpty(stack);
    }

    /** @return a copy (count 1) of the first empty BucketLib bucket or an empty stack */
    static ItemStack getAffectedBucket(List<ItemStack> itemStacks) {
        for (ItemStack stack : itemStacks) {
            if (isEmptyUniversalBucket(stack)) {
                return stack.copyWithCount(1);
            }
        }
        return ItemStack.EMPTY;
    }

    /** @return true if the first empty BucketLib bucket of the stacks can hold the content */
    static boolean matches(Content content, List<ItemStack> itemStacks) {
        ItemStack bucket = getAffectedBucket(itemStacks);
        return !bucket.isEmpty() && content.canBeFilledInto((UniversalBucketItem) bucket.getItem());
    }

    /**
     * @return the first empty bucket that can hold the content, filled with it, or an empty stack (an ingredient may
     * also list buckets that cannot hold it)
     */
    static ItemStack getAssembledBucket(Content content, List<ItemStack> itemStacks) {
        for (ItemStack stack : itemStacks) {
            if (isEmptyUniversalBucket(stack) && content.canBeFilledInto((UniversalBucketItem) stack.getItem())) {
                return content.fill(stack.copyWithCount(1));
            }
        }
        return ItemStack.EMPTY;
    }

}
