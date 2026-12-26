package de.cech12.bucketlib.item.crafting;

import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.platform.Services;
import de.cech12.bucketlib.util.BucketLibUtil;
import de.cech12.bucketlib.util.RegistryUtil;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.display.SlotDisplay;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Shared logic of the shaped and shapeless bucket filling recipes.
 */
final class BucketFillingRecipeUtil {

    private BucketFillingRecipeUtil() {}

    /** Content of a bucket filling recipe. Unused contents are null. */
    record Content(BucketFillingType fillingType, Fluid fluid, Block block, EntityType<?> entityType) {

        static final MapCodec<Content> MAP_CODEC = RecordCodecBuilder.<Content>mapCodec(instance -> instance.group(
                BucketFillingType.CODEC.fieldOf("filling_type").forGetter(Content::fillingType),
                RegistryUtil.FLUID_CODEC.optionalFieldOf("fluid").forGetter(c -> Optional.ofNullable(c.fluid)),
                RegistryUtil.BLOCK_CODEC.optionalFieldOf("block").forGetter(c -> Optional.ofNullable(c.block)),
                RegistryUtil.ENTITY_TYPE_CODEC.optionalFieldOf("entity").forGetter(c -> Optional.ofNullable(c.entityType))
        ).apply(instance, Content::fromFields)).validate(Content::validate);

        static final StreamCodec<RegistryFriendlyByteBuf, Content> STREAM_CODEC = StreamCodec.of(Content::toNetwork, Content::fromNetwork);

        static Content fromFields(BucketFillingType type, Optional<Fluid> fluid, Optional<Block> block, Optional<EntityType<?>> entity) {
            return new Content(type, fluid.orElse(null), block.orElse(null), entity.orElse(null));
        }

        private static Content fromNetwork(RegistryFriendlyByteBuf buf) {
            BucketFillingType fillingType = buf.readEnum(BucketFillingType.class);
            Fluid fluid = null;
            Block block = null;
            EntityType<?> entityType = null;
            if (fillingType == BucketFillingType.BLOCK) {
                block = Services.REGISTRY.getBlock(buf.readIdentifier());
            } else if (fillingType == BucketFillingType.ENTITY) {
                entityType = Services.REGISTRY.getEntityType(buf.readIdentifier());
                fluid = Services.REGISTRY.getFluid(buf.readIdentifier());
                if (fluid == Fluids.EMPTY) {
                    fluid = null;
                }
            } else if (fillingType == BucketFillingType.FLUID) {
                fluid = Services.REGISTRY.getFluid(buf.readIdentifier());
            }
            return new Content(fillingType, fluid, block, entityType).validate().getOrThrow(DecoderException::new);
        }

        private static void toNetwork(RegistryFriendlyByteBuf buf, Content content) {
            buf.writeEnum(content.fillingType);
            if (content.fillingType == BucketFillingType.BLOCK) {
                buf.writeIdentifier(Objects.requireNonNull(Services.REGISTRY.getBlockLocation(content.block)));
            } else if (content.fillingType == BucketFillingType.ENTITY) {
                buf.writeIdentifier(Objects.requireNonNull(Services.REGISTRY.getEntityTypeLocation(content.entityType)));
                buf.writeIdentifier(Objects.requireNonNull(Services.REGISTRY.getFluidLocation(content.fluid != null ? content.fluid : Fluids.EMPTY)));
            } else if (content.fillingType == BucketFillingType.FLUID) {
                buf.writeIdentifier(Objects.requireNonNull(Services.REGISTRY.getFluidLocation(content.fluid)));
            }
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
                case BLOCK -> bucket.canHoldBlock(this.block);
                case ENTITY -> bucket.canHoldEntity(this.entityType) && (this.fluid == null || bucket.canHoldFluid(this.fluid));
                case FLUID -> bucket.canHoldFluid(this.fluid);
                case MILK -> bucket.canMilkEntities();
            };
        }

        /** @return a copy of the (empty) bucket filled with the content of the recipe */
        ItemStack fill(ItemStack bucket) {
            return switch (this.fillingType) {
                case BLOCK -> BucketLibUtil.addBlock(bucket, this.block);
                case ENTITY -> BucketLibUtil.addEntityType(this.fluid != null ? BucketLibUtil.addFluid(bucket, this.fluid) : bucket, this.entityType);
                case FLUID -> BucketLibUtil.addFluid(bucket, this.fluid);
                case MILK -> BucketLibUtil.addMilk(bucket);
            };
        }
    }

    private static boolean isEmptyUniversalBucket(ItemStack stack) {
        return stack.getItem() instanceof UniversalBucketItem && BucketLibUtil.isEmpty(stack);
    }

    /** @return the slot of the first empty BucketLib bucket that can hold the content or -1 */
    static int targetSlot(Content content, List<ItemStack> stacks) {
        for (int i = 0; i < stacks.size(); i++) {
            ItemStack stack = stacks.get(i);
            if (isEmptyUniversalBucket(stack) && content.canBeFilledInto((UniversalBucketItem) stack.getItem())) {
                return i;
            }
        }
        return -1;
    }

    /**
     * Displayed result: the first bucket of the ingredients that can hold the content, filled with it. It is empty if no
     * bucket can hold the content (e.g. because of its config). Must not be called while the recipe is loaded, because
     * item components and tags are not available at this time.
     */
    static Optional<SlotDisplay> resultDisplay(Content content, Stream<Ingredient> ingredients) {
        //use the item instead of the holder: BucketLib ingredients list direct holders, which cannot be sent to clients
        ItemStack result = getAssembledBucket(content, ingredients.flatMap(Ingredient::items).map(holder -> new ItemStack(holder.value())).toList());
        return result.isEmpty() ? Optional.empty() : Optional.of(new SlotDisplay.ItemStackSlotDisplay(result));
    }

    /** @return the filled bucket or an empty stack if no bucket can hold the content */
    static ItemStack getAssembledBucket(Content content, List<ItemStack> stacks) {
        int target = targetSlot(content, stacks);
        return target < 0 ? ItemStack.EMPTY : content.fill(stacks.get(target).copyWithCount(1));
    }

    /** Adds the empty buckets that are not filled by the recipe to the remaining items. */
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
