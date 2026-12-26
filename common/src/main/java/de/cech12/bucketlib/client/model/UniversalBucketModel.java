package de.cech12.bucketlib.client.model;

import com.google.common.collect.Maps;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import de.cech12.bucketlib.api.BucketLib;
import de.cech12.bucketlib.api.BucketLibTags;
import de.cech12.bucketlib.api.item.UniversalBucketItem;
import de.cech12.bucketlib.client.ClientServices;
import de.cech12.bucketlib.util.BucketLibUtil;
import net.minecraft.client.color.item.Constant;
import net.minecraft.client.color.item.ItemTintSource;
import net.minecraft.client.color.item.ItemTintSources;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.block.model.ItemTransforms;
import net.minecraft.client.renderer.item.CompositeModel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.Material;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public abstract class UniversalBucketModel implements ItemModel {

    private static final Map<Identifier, Identifier> TEXTURE_MAP = Maps.newHashMap();

    private static final Identifier ITEM_GENERATED_ID = Identifier.withDefaultNamespace("item/generated");

    private static final Material MISSING_LOWER_CONTENT_MATERIAL = getItemMaterial(getContentTexture(BucketLib.id("missing_lower_content")));
    private static final Material DEFAULT_FLUID_MASK = getItemMaterial(getItemTexture(BucketLib.id("mask/bucket_fluid")));
    private static final Material UNIVERSAL_BUCKET_BASE = getItemMaterial(getItemTexture(BucketLib.id("universal_bucket_base")));
    private static final Material UNIVERSAL_BUCKET_CRACKED_BASE = getItemMaterial(getItemTexture(BucketLib.id("universal_bucket_cracked_base")));
    private static final Material UNIVERSAL_BUCKET_LOWER_BASE = getItemMaterial(getItemTexture(BucketLib.id("universal_bucket_lower_base")));
    private static final Material UNIVERSAL_BUCKET_CRACKED_LOWER_BASE = getItemMaterial(getItemTexture(BucketLib.id("universal_bucket_cracked_lower_base")));

    private static final ModelDebugName DEBUG_NAME = () -> "UniversalBucketModel";

    private final Unbaked unbakedModel;
    private final Map<ModelKey, ItemModel> cache = new HashMap<>(); // contains all the baked models since they'll never change

    protected final BakingContext bakingContext;
    protected final ItemTransforms itemTransforms;

    protected UniversalBucketModel(UniversalBucketModel.Unbaked unbakedModel, BakingContext bakingContext) {
        this.unbakedModel = unbakedModel;
        this.bakingContext = bakingContext;
        this.itemTransforms = bakingContext.blockModelBaker().getModel(ITEM_GENERATED_ID).getTopTransforms();
    }

    private static Material getItemMaterial(Identifier id) {
        return new Material(TextureAtlas.LOCATION_ITEMS, id);
    }

    private ItemModel bakeModelForFluid(Fluid fluid, Identifier otherContent, boolean isCracked, boolean isLower) {
        var sprites = bakingContext.blockModelBaker().sprites();

        ItemTintSource bucketTint = (!unbakedModel.tints().isEmpty()) ? unbakedModel.tints().getFirst() : new Constant(-1);
        Material particleLocation = unbakedModel.textures().particle().map(UniversalBucketModel::getItemMaterial).orElse(null);

        Material baseLocation;
        if (isLower) {
            if (isCracked) {
                baseLocation = unbakedModel.textures().crackedLowerBase().map(UniversalBucketModel::getItemMaterial).orElse(UNIVERSAL_BUCKET_CRACKED_LOWER_BASE);
            } else {
                baseLocation = unbakedModel.textures().lowerBase().map(UniversalBucketModel::getItemMaterial).orElse(UNIVERSAL_BUCKET_LOWER_BASE);
            }
        } else {
            if (isCracked) {
                baseLocation = unbakedModel.textures().crackedBase().map(UniversalBucketModel::getItemMaterial).orElse(UNIVERSAL_BUCKET_CRACKED_BASE);
            } else {
                baseLocation = unbakedModel.textures().base().map(UniversalBucketModel::getItemMaterial).orElse(UNIVERSAL_BUCKET_BASE);
            }
        }

        Material otherContentLocation = null;
        Material fluidLocation = null;
        Material fluidMaskLocation = null;
        if (otherContent != null) {
            otherContentLocation = UniversalBucketModel.getItemMaterial(getContentTexture(otherContent));
        }
        if (fluid != Fluids.EMPTY) {
            fluidLocation = UniversalBucketModel.getItemMaterial(getContentTexture(BuiltInRegistries.FLUID.getKey(fluid)));
            if (isCracked) {
                fluidMaskLocation = unbakedModel.textures().crackedFluidMask().map(UniversalBucketModel::getItemMaterial).orElse(DEFAULT_FLUID_MASK);
            } else {
                fluidMaskLocation = unbakedModel.textures().fluidMask().map(UniversalBucketModel::getItemMaterial).orElse(DEFAULT_FLUID_MASK);
            }
        }
        //oversteer fluid texture if available
        if (otherContentLocation == null && fluidLocation != null && !MissingTextureAtlasSprite.getLocation().equals(sprites.get(fluidLocation, DEBUG_NAME).contents().name())) {
            otherContentLocation = fluidLocation;
        }

        TextureAtlasSprite baseSprite = sprites.get(baseLocation, DEBUG_NAME);
        TextureAtlasSprite otherContentSprite = null;
        if (otherContentLocation != null) {
            otherContentSprite = sprites.get(otherContentLocation, DEBUG_NAME);
            //if content texture is missing - fallback to pink content texture
            if (MissingTextureAtlasSprite.getLocation().equals(otherContentSprite.contents().name())) {
                otherContentSprite = sprites.get(MISSING_LOWER_CONTENT_MATERIAL, DEBUG_NAME);
            }
        }
        TextureAtlasSprite fluidSprite = fluid != Fluids.EMPTY ? ClientServices.CLIENT.getFluidTextureMaterial(sprites, DEBUG_NAME, fluid) : null;
        TextureAtlasSprite fluidMaskSprite = (fluidMaskLocation != null && fluidSprite != null) ? sprites.get(fluidMaskLocation, DEBUG_NAME) : null;

        TextureAtlasSprite particleSprite = particleLocation != null ? sprites.get(particleLocation, DEBUG_NAME) : null;
        if (particleSprite == null){
            particleSprite = baseSprite;
        }

        List<ItemModel> itemModels = specialBaking(fluid, bucketTint, baseSprite, otherContentSprite, fluidSprite, fluidMaskSprite, particleSprite);

        return new CompositeModel(itemModels);
    }

    abstract List<ItemModel> specialBaking(Fluid fluid, ItemTintSource bucketTint, TextureAtlasSprite baseSprite, TextureAtlasSprite otherContentSprite, TextureAtlasSprite fluidSprite, TextureAtlasSprite fluidMaskSprite, TextureAtlasSprite particleSprite);

    @Override
    public void update(@NotNull ItemStackRenderState renderState, ItemStack stack, @NotNull ItemModelResolver modelResolver, @NotNull ItemDisplayContext displayContext, @Nullable ClientLevel level, @Nullable ItemOwner itemOwner, int integer) {
        if (stack.getItem() instanceof UniversalBucketItem bucket) {
            boolean containsEntityType = false;
            String content = BucketLibUtil.getEntityTypeString(stack);
            if (content != null) {
                containsEntityType = true;
            } else {
                content = BucketLibUtil.getContentString(stack);
            }
            Fluid fluid = Fluids.EMPTY;
            if (content == null) {
                fluid = BucketLibUtil.getFluid(stack);
                Identifier location = BuiltInRegistries.FLUID.getKey(fluid);
                content = !BuiltInRegistries.FLUID.getDefaultKey().equals(location) ? location.toString() : null;
            }
            //config changes and enchantments can change the cracked state of a bucket with the same content
            boolean isCracked = bucket.isCracked(stack);
            //the server can change the tag without a reload of the models
            boolean isFlippable = !fluid.defaultFluidState().is(BucketLibTags.Fluids.NO_FLIPPING);
            ModelKey key = new ModelKey(content, fluid, isCracked, containsEntityType, isFlippable);
            ItemModel bakedModel = cache.get(key);
            if (bakedModel == null) {
                bakedModel = this.bakeModelForFluid(fluid, ((content != null && fluid == Fluids.EMPTY) ? Identifier.parse(content) : null), isCracked, containsEntityType);
                cache.put(key, bakedModel);
            }
            bakedModel.update(renderState, stack, modelResolver, displayContext, level, itemOwner, integer);
        }

    }

    public static Identifier getContentTexture(Identifier id) {
        return getItemTexture(id.withPath(String.format("bucket_content/%s", id.getPath())));
    }

    public static Identifier getItemTexture(Identifier id) {
        Identifier texture = TEXTURE_MAP.get(id);
        if (texture == null) {
            texture = id.withPath(String.format("item/%s", id.getPath()));
            TEXTURE_MAP.put(id, texture);
        }
        return texture;
    }

    /** everything that changes the look of a bucket, except the tints */
    private record ModelKey(@Nullable String content, Fluid fluid, boolean isCracked, boolean isLower, boolean isFlippable) {}

    public record Unbaked(Textures textures, List<ItemTintSource> tints) implements ItemModel.Unbaked {

        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance -> instance
                .group(Textures.CODEC.fieldOf("textures").forGetter(Unbaked::textures), ItemTintSources.CODEC.listOf().optionalFieldOf("tints", List.of()).forGetter(Unbaked::tints))
                .apply(instance, Unbaked::new));

        @Override
        @NotNull
        public MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        @NotNull
        public ItemModel bake(@NotNull ItemModel.BakingContext bakingContext) {
            return ClientServices.CLIENT.createItemModel(this, bakingContext);
        }

        @Override
        public void resolveDependencies(@NotNull Resolver resolver) {
            //no dependencies
        }

        public record Textures(
                Optional<Identifier> particle,
                Optional<Identifier> base,
                Optional<Identifier> lowerBase,
                Optional<Identifier> fluidMask,
                Optional<Identifier> crackedBase,
                Optional<Identifier> crackedLowerBase,
                Optional<Identifier> crackedFluidMask) {
            public static final Codec<Textures> CODEC = RecordCodecBuilder.<Textures>create(
                            instance -> instance
                                    .group(
                                            Identifier.CODEC.optionalFieldOf("particle").forGetter(Textures::particle),
                                            Identifier.CODEC.optionalFieldOf("base").forGetter(Textures::base),
                                            Identifier.CODEC.optionalFieldOf("lowerBase").forGetter(Textures::lowerBase),
                                            Identifier.CODEC.optionalFieldOf("fluidMask").forGetter(Textures::fluidMask),
                                            Identifier.CODEC.optionalFieldOf("crackedBase").forGetter(Textures::crackedBase),
                                            Identifier.CODEC.optionalFieldOf("crackedLowerBase").forGetter(Textures::crackedLowerBase),
                                            Identifier.CODEC.optionalFieldOf("crackedFluidMask").forGetter(Textures::crackedFluidMask))
                                    .apply(instance, Textures::new))
                    .validate(textures -> {
                        if (textures.base.isPresent()) {
                            return DataResult.success(textures);
                        }
                        return DataResult.error(() -> "Universal bucket model requires at least a base texture.");
                    });
        }

    }

}
