package de.cech12.bucketlib.api.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.BucketLibMod;
import de.cech12.bucketlib.api.BucketLib;
import de.cech12.bucketlib.util.BucketLibUtil;
import de.cech12.bucketlib.util.RegistryUtil;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredient;
import net.fabricmc.fabric.api.recipe.v1.ingredient.CustomIngredientSerializer;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

public class BlockIngredient implements CustomIngredient {

    protected final Block block;
    protected final TagKey<Block> tag;
    private List<Holder<Item>> matchingStacks;

    private BlockIngredient(Block block, TagKey<Block> tag) {
        this.block = block;
        this.tag = tag;
    }

    public BlockIngredient(Optional<Identifier> blockOptional, Optional<TagKey<Block>> tagOptional) {
        this(blockOptional.map(BuiltInRegistries.BLOCK::get).filter(Optional::isPresent).map(reference -> reference.get().value()).orElse(null), tagOptional.orElse(null));
    }

    public BlockIngredient(Block block) {
        this(block, null);
    }

    public BlockIngredient(TagKey<Block> tag) {
        this(null, tag);
    }

    @Override
    public boolean test(ItemStack itemStack) {
        if (itemStack == null || itemStack.isEmpty()) {
            return false;
        }
        List<RegistryUtil.BucketBlock> bucketBlocks;
        if (this.block != null) {
            RegistryUtil.BucketBlock bucketBlock = RegistryUtil.getBucketBlock(this.block);
            if (bucketBlock == null) {
                return false;
            }
            bucketBlocks = List.of(bucketBlock);
        } else if (this.tag != null) {
            bucketBlocks = RegistryUtil.getBucketBlocks().stream().filter(bucketBlock -> bucketBlock.block().defaultBlockState().is(this.tag)).toList();
        } else {
            //unknown block id (e.g. of a removed mod)
            return false;
        }
        if (bucketBlocks.isEmpty()) {
            return false;
        }
        //every block of a tag matches, not only the first one
        for (RegistryUtil.BucketBlock bucketBlock : bucketBlocks) {
            if (itemStack.getItem() == bucketBlock.bucketItem() || BucketLibUtil.getBlock(itemStack) == bucketBlock.block()) {
                return true;
            }
        }
        return false;
    }

    @Override
    public Stream<Holder<Item>> items() {
        if (this.matchingStacks == null) {
            this.matchingStacks = new ArrayList<>();
            List<Block> blocks = new ArrayList<>();
            if (this.tag != null) {
                BuiltInRegistries.BLOCK.getTagOrEmpty(this.tag).forEach(block -> blocks.add(block.value()));
            } else if (this.block != null) {
                blocks.add(this.block);
            }
            List<RegistryUtil.BucketBlock> bucketBlocks = RegistryUtil.getBucketBlocks().stream().filter(bucketBlock -> blocks.contains(bucketBlock.block())).toList();
            //vanilla buckets
            for (RegistryUtil.BucketBlock bucketBlock : bucketBlocks) {
                this.matchingStacks.add(Holder.direct(bucketBlock.bucketItem()));
            }
            //bucket lib buckets
            for (RegistryUtil.BucketBlock bucketBlock : bucketBlocks) {
                BucketLibMod.getRegisteredBuckets().forEach(bucket -> {
                    if (bucket.canHoldBlock(bucketBlock.block())) {
                        //this.matchingStacks.add(BucketLibUtil.addBlock(new ItemStack(bucket), bucketBlock.block()));
                        this.matchingStacks.add(Holder.direct(bucket));
                    }
                });
            }
        }
        return this.matchingStacks.stream();
    }

    @Override
    public boolean requiresTesting() {
        return true;
    }

    @Override
    public CustomIngredientSerializer<?> getSerializer() {
        return Serializer.INSTANCE;
    }

    public static final class Serializer implements CustomIngredientSerializer<BlockIngredient> {

        public static final Serializer INSTANCE = new Serializer();
        public static final Identifier NAME = BucketLib.id("block");

        private static final MapCodec<BlockIngredient> CODEC = RecordCodecBuilder.mapCodec(builder ->
                builder.group(
                        Identifier.CODEC.optionalFieldOf("block").forGetter(i -> Optional.ofNullable(i.block).map(BuiltInRegistries.BLOCK::getKey)),
                        TagKey.codec(BuiltInRegistries.BLOCK.key()).optionalFieldOf("tag").forGetter(i -> Optional.ofNullable(i.tag))
                ).apply(builder, BlockIngredient::new)
        );

        private static final StreamCodec<RegistryFriendlyByteBuf, BlockIngredient> PACKET_CODEC = StreamCodec.of(
                de.cech12.bucketlib.api.crafting.BlockIngredient.Serializer::write,
                de.cech12.bucketlib.api.crafting.BlockIngredient.Serializer::read);

        private Serializer() {}

        @Override
        public Identifier getIdentifier() {
            return NAME;
        }

        @Override
        public MapCodec<BlockIngredient> getCodec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, BlockIngredient> getStreamCodec() {
            return PACKET_CODEC;
        }

        private static BlockIngredient read(RegistryFriendlyByteBuf buffer) {
            String block = buffer.readUtf();
            String tagId = buffer.readUtf();
            if (!tagId.isEmpty()) {
                TagKey<Block> tag = TagKey.create(Registries.BLOCK, Identifier.parse(tagId));
                return new BlockIngredient(tag);
            }
            //no or unknown block (e.g. of a removed mod): the ingredient matches nothing
            return new BlockIngredient(block.isEmpty() ? Optional.empty() : Optional.of(Identifier.parse(block)), Optional.empty());
        }

        private static void write(@NotNull RegistryFriendlyByteBuf buffer, @NotNull BlockIngredient ingredient) {
            buffer.writeUtf(ingredient.block != null ? Objects.requireNonNull(BuiltInRegistries.BLOCK.getKey(ingredient.block)).toString() : "");
            buffer.writeUtf(ingredient.tag != null ? ingredient.tag.location().toString() : "");
        }
    }

}
