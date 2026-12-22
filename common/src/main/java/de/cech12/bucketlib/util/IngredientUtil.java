package de.cech12.bucketlib.util;

import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.platform.Services;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Loader independent logic of the BucketLib ingredients (block, entity, empty and fluid ingredients of both loaders).
 * Not part of the API.
 */
public final class IngredientUtil {

    private IngredientUtil() {}

    /**
     * @return true if the stack is a vanilla bucket or a BucketLib bucket with the block (or a block of the tag). An
     * ingredient without block and tag (e.g. unknown block id of a removed mod) matches nothing.
     */
    public static boolean matchesBlock(@Nullable ItemStack stack, @Nullable Block block, @Nullable TagKey<Block> tag) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Block stackBlock = BucketLibUtil.getBlock(stack);
        //every block of a tag matches, not only the first one
        return RegistryUtil.getBucketBlocks().stream()
                .filter(bucketBlock -> block != null ? bucketBlock.block() == block : tag != null && bucketBlock.block().defaultBlockState().is(tag))
                .anyMatch(bucketBlock -> stack.getItem() == bucketBlock.bucketItem() || stackBlock == bucketBlock.block());
    }

    /**
     * @return true if the stack is a vanilla bucket or a BucketLib bucket with the entity (or an entity of the tag). An
     * ingredient without entity and tag (e.g. unknown entity id of a removed mod) matches nothing.
     */
    public static boolean matchesEntity(@Nullable ItemStack stack, @Nullable EntityType<?> entityType, @Nullable TagKey<EntityType<?>> tag) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        EntityType<?> stackEntityType = BucketLibUtil.getEntityType(stack);
        //every entity of a tag matches, not only the first one
        return RegistryUtil.getBucketEntities().stream()
                .filter(bucketEntity -> entityType != null ? bucketEntity.entityType() == entityType : tag != null && bucketEntity.entityType().builtInRegistryHolder().is(tag))
                .anyMatch(bucketEntity -> stack.getItem() == bucketEntity.bucketItem() || stackEntityType == bucketEntity.entityType());
    }

    /**
     * @param item   item of the ingredient (null if unknown or not set)
     * @param itemId id of the item of the ingredient (also set if the item is unknown, e.g. of a removed mod)
     * @param tag    item tag of the ingredient
     * @return true if the stack is an empty bucket of the ingredient. Without item and tag every empty bucket (vanilla
     * and BucketLib) matches, an unknown item matches nothing.
     */
    public static boolean matchesEmpty(@Nullable ItemStack stack, @Nullable Item item, @Nullable Identifier itemId, @Nullable TagKey<Item> tag) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        Item stackItem = stack.getItem();
        boolean matches;
        if (itemId == null && tag == null) {
            matches = stackItem == Items.BUCKET || stackItem instanceof UniversalBucketItem;
        } else {
            //an item or tag can also contain empty buckets of other mods
            matches = item != null && stackItem == item || tag != null && stackItem.builtInRegistryHolder().is(tag);
        }
        return matches && !isFilledBucketItem(stackItem) && BucketLibUtil.isEmpty(stack);
    }

    /** @return true for bucket items that always contain milk, a block or an entity (their content is not stored in the stack) */
    private static boolean isFilledBucketItem(Item item) {
        return item == Items.MILK_BUCKET
                || RegistryUtil.getBucketBlocks().stream().anyMatch(bucketBlock -> bucketBlock.bucketItem() == item)
                || RegistryUtil.getBucketEntities().stream().anyMatch(bucketEntity -> bucketEntity.bucketItem() == item);
    }

    /** @return the items of an empty ingredient (see {@link #matchesEmpty}) */
    public static List<Holder<Item>> getEmptyItems(@Nullable Item item, @Nullable Identifier itemId, @Nullable TagKey<Item> tag) {
        Set<Item> candidates = new LinkedHashSet<>();
        if (itemId == null && tag == null) {
            candidates.add(Items.BUCKET);
            candidates.addAll(Services.REGISTRY.getRegisteredBuckets());
        }
        if (item != null) {
            candidates.add(item);
        }
        if (tag != null) {
            BuiltInRegistries.ITEM.getTagOrEmpty(tag).forEach(holder -> candidates.add(holder.value()));
        }
        List<Holder<Item>> items = new ArrayList<>();
        for (Item candidate : candidates) {
            if (matchesEmpty(new ItemStack(candidate), item, itemId, tag)) {
                items.add(Holder.direct(candidate));
            }
        }
        return items;
    }

    /** @return the vanilla buckets and BucketLib buckets that can hold the fluid (or a fluid of the tag) */
    public static List<Holder<Item>> getFluidItems(@Nullable Fluid fluid, @Nullable TagKey<Fluid> tag) {
        List<Fluid> fluids = new ArrayList<>();
        if (tag != null) {
            BuiltInRegistries.FLUID.getTagOrEmpty(tag).forEach(holder -> fluids.add(holder.value()));
        } else if (fluid != null) {
            fluids.add(fluid);
        }
        List<Holder<Item>> items = new ArrayList<>();
        for (Fluid bucketFluid : fluids) {
            Item vanillaBucket = getVanillaBucket(bucketFluid);
            if (vanillaBucket != null) { //skip fluids that have no vanilla bucket
                items.add(Holder.direct(vanillaBucket));
                Services.REGISTRY.getRegisteredBuckets().stream()
                        .filter(bucket -> bucket.canHoldFluid(bucketFluid))
                        .forEach(bucket -> items.add(Holder.direct(bucket)));
            }
        }
        return items;
    }

    @Nullable
    private static Item getVanillaBucket(Fluid fluid) {
        Item bucketItem;
        try {
            bucketItem = BuiltInRegistries.ITEM.getValue(fluid.getBucket());
        } catch (IllegalArgumentException ex) {
            return null; //incompatible fluid (e.g. "noBucket" fluids of Registrate), logged by UniversalBucketItem.canHoldFluid
        }
        if (bucketItem instanceof BucketItem vanillaBucket && Services.BUCKET.getFluidOfBucketItem(vanillaBucket) == fluid) {
            return bucketItem;
        }
        return null;
    }

}
