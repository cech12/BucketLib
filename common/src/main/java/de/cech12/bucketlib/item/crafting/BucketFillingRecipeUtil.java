package de.cech12.bucketlib.item.crafting;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.util.BucketLibUtil;
import de.cech12.bucketlib.util.RegistryUtil;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.Holder;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;

import java.util.List;
import java.util.Optional;

/**
 * Shared logic of the shaped and shapeless bucket filling recipes.
 */
final class BucketFillingRecipeUtil {

    private BucketFillingRecipeUtil() {}

    /** Content of a bucket filling recipe. Unused contents are null. */
    record Content(BucketFillingType fillingType, Holder<Fluid> fluid, Holder<Block> block, Holder<EntityType<?>> entityType) {

        static final MapCodec<Content> MAP_CODEC = RecordCodecBuilder.<Content>mapCodec(instance -> instance.group(
                BucketFillingType.CODEC.fieldOf("filling_type").forGetter(Content::fillingType),
                RegistryUtil.FLUID_CODEC.optionalFieldOf("fluid").forGetter(c -> Optional.ofNullable(c.fluid)),
                RegistryUtil.BLOCK_CODEC.optionalFieldOf("block").forGetter(c -> Optional.ofNullable(c.block)),
                RegistryUtil.ENTITY_TYPE_CODEC.optionalFieldOf("entity").forGetter(c -> Optional.ofNullable(c.entityType))
        ).apply(instance, Content::fromFields)).validate(Content::validate);

        static final StreamCodec<RegistryFriendlyByteBuf, Content> STREAM_CODEC = StreamCodec.composite(
                BucketFillingType.STREAM_CODEC, Content::fillingType,
                ByteBufCodecs.optional(RegistryUtil.STREAM_FLUID_CODEC), c -> Optional.ofNullable(c.fluid),
                ByteBufCodecs.optional(RegistryUtil.STREAM_BLOCK_CODEC), c -> Optional.ofNullable(c.block),
                ByteBufCodecs.optional(RegistryUtil.STREAM_ENTITY_TYPE_CODEC), c -> Optional.ofNullable(c.entityType),
                (type, fluid, block, entity) -> fromFields(type, fluid, block, entity).validate().getOrThrow(DecoderException::new)
        );

        static Content fromFields(BucketFillingType type, Optional<Holder<Fluid>> fluid, Optional<Holder<Block>> block,
                                  Optional<Holder<EntityType<?>>> entity) {
            return new Content(type, fluid.orElse(null), block.orElse(null), entity.orElse(null));
        }

        DataResult<Content> validate() {
            boolean missing = switch (fillingType) {
                case FLUID -> fluid == null;
                case BLOCK -> block == null;
                case ENTITY -> entityType == null;
                case MILK -> false;
            };
            return missing ? DataResult.error(() -> "Filling type " + fillingType + " requires field '" + fillingType.getSerializedName() + "'")
                    : DataResult.success(this);
        }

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

    /** Preview lists contain alternatives. A real grid instead contains one stack per slot. */
    static int targetSlot(Content content, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (isEmptyUniversalBucket(stack) && content.canBeFilledInto((UniversalBucketItem) stack.getItem())) {
                return i;
            }
        }
        return -1;
    }

    static ItemStack getAssembledBucket(Content content, List<ItemStack> stacks) {
        int target = targetSlot(content, stacks);
        return target < 0 ? ItemStack.EMPTY : content.fill(stacks.get(target).copyWithCount(1));
    }

    static NonNullList<ItemStack> remainingItems(Content content, List<ItemStack> stacks, NonNullList<ItemStack> remaining) {
        int target = targetSlot(content, stacks);
        for (int i = 0; i < stacks.size(); i++) {
            if (i != target && isEmptyUniversalBucket(stacks.get(i))) {
                remaining.set(i, stacks.get(i).copyWithCount(1));
            }
        }
        return remaining;
    }
}
