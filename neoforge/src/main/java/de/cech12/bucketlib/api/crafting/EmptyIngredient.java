package de.cech12.bucketlib.api.crafting;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.util.IngredientUtil;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;
import org.jetbrains.annotations.NotNull;

import java.util.Optional;
import java.util.stream.Stream;

public class EmptyIngredient implements ICustomIngredient {

    protected Item item;
    protected TagKey<Item> tag;
    /** id of the item (also if the item is unknown, e.g. of a removed mod) */
    private final Identifier itemId;
    private Holder<Item>[] matchingStacks;

    public EmptyIngredient(Item item, TagKey<Item> tag) {
        this(item, item != null ? BuiltInRegistries.ITEM.getKey(item) : null, tag);
    }

    private EmptyIngredient(Item item, Identifier itemId, TagKey<Item> tag) {
        this.item = item;
        this.itemId = itemId;
        this.tag = tag;
    }

    public EmptyIngredient(Item item) {
        this(item, null);
    }

    public EmptyIngredient(TagKey<Item> tag) {
        this(null, tag);
    }

    public EmptyIngredient() {
        this((Item) null, null);
    }

    public EmptyIngredient(Optional<Identifier> itemOptional, Optional<TagKey<Item>> tagOptional) {
        this(itemOptional.map(BuiltInRegistries.ITEM::get).filter(Optional::isPresent).map(itemReference -> itemReference.get().value()).orElse(null), itemOptional.orElse(null), tagOptional.orElse(null));
    }

    @Override
    public boolean test(@NotNull ItemStack itemStack) {
        return IngredientUtil.matchesEmpty(itemStack, this.item, this.itemId, this.tag);
    }

    @Override
    @NotNull
    public Stream<Holder<Item>> items() {
        if (this.matchingStacks == null) {
            this.matchingStacks = IngredientUtil.getEmptyItems(this.item, this.itemId, this.tag).toArray(new Holder[0]);
        }
        return Stream.of(this.matchingStacks);
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    @NotNull
    public IngredientType<?> getType() {
        return TYPE;
    }

    public static final MapCodec<EmptyIngredient> CODEC = RecordCodecBuilder.mapCodec(builder ->
            builder.group(
                    Identifier.CODEC.optionalFieldOf("item").forGetter(i -> Optional.ofNullable(i.itemId)),
                    TagKey.codec(BuiltInRegistries.ITEM.key()).optionalFieldOf("tag").forGetter(i -> Optional.ofNullable(i.tag))
            ).apply(builder, EmptyIngredient::new)
    );

    public static final IngredientType<EmptyIngredient> TYPE = new IngredientType<>(CODEC);

}
