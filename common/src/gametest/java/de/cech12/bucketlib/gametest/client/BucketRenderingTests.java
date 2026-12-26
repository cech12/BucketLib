package de.cech12.bucketlib.gametest.client;

import com.mojang.blaze3d.platform.NativeImage;
import de.cech12.bucketlib.api.BucketLib;
import de.cech12.bucketlib.gametest.GameTestPlatform;
import de.cech12.bucketlib.gametest.Platforms;
import de.cech12.bucketlib.gametest.TestBuckets;
import de.cech12.bucketlib.gametest.TestFluids;
import de.cech12.bucketlib.util.BucketLibUtil;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.renderer.item.TrackingItemStackRenderState;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

import java.io.IOException;
import java.io.InputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

/**
 * The client game tests: how the buckets are really rendered (model {@code bucketlib:universal_bucket}).
 * <p>
 * In the gui an item is rendered without shading, so its pixels are exactly the pixels of the textures and are compared
 * with them. In the world only the color of the content is checked.
 */
public final class BucketRenderingTests {

    /** allowed difference per color channel (rounding) */
    private static final int TOLERANCE = 2;
    /** number of pixels that must have the color of the content in the world */
    private static final int MIN_VISIBLE_PIXELS = 50;

    private static final Identifier BASE = TestBuckets.id("item/test_bucket");
    private static final Identifier LOWER_BASE = TestBuckets.id("item/lower_test_bucket");
    private static final Identifier CRACKED_BASE = BucketLib.id("item/universal_bucket_cracked_base");
    private static final Identifier FLUID_MASK = BucketLib.id("item/mask/bucket_fluid");

    /** light of the test room */
    private enum Room { BRIGHT, DARK }

    /**
     * Parts of the game window (percent) that only show the item. The arm of the player is excluded, because the skin is
     * random.
     */
    private enum Area {
        HAND(80, 50, 100, 100), DROPPED(35, 55, 62, 85);

        private final int left;
        private final int top;
        private final int right;
        private final int bottom;

        Area(int left, int top, int right, int bottom) {
            this.left = left;
            this.top = top;
            this.right = right;
            this.bottom = bottom;
        }
    }

    private BucketRenderingTests() {}

    /** @return all tests in execution order, keyed by name */
    public static Map<String, Consumer<ClientTestContext>> tests() {
        Map<String, Consumer<ClientTestContext>> tests = new LinkedHashMap<>();
        tests.put("model/every_bucket_has_a_model", BucketRenderingTests::everyBucketHasAModel);
        tests.put("model/unchanged_buckets_keep_their_model", context -> unchangedBucketsKeepTheirModel(context,
                empty(), milk(), powderSnow(), entity(EntityTypes.SALMON)));
        tests.put("model/unchanged_fluid_buckets_keep_their_model", context -> unchangedBucketsKeepTheirModel(context,
                fluid(Fluids.WATER), fluid(Fluids.LAVA)));
        tests.put("gui/empty", BucketRenderingTests::guiEmpty);
        tests.put("gui/water_and_lava", BucketRenderingTests::guiWaterAndLava);
        tests.put("gui/lighter_than_air_fluid_is_upside_down", BucketRenderingTests::guiLighterThanAir);
        tests.put("gui/milk_powder_snow_and_entities", BucketRenderingTests::guiContents);
        tests.put("gui/content_without_texture", BucketRenderingTests::guiMissingContentTexture);
        tests.put("gui/cracked", BucketRenderingTests::guiCracked);
        tests.put("gui/cracked_after_config_change", BucketRenderingTests::guiCrackedAfterConfigChange);
        tests.put("gui/not_cracked_with_infinity", BucketRenderingTests::guiNotCrackedWithInfinity);
        tests.put("gui/dyed", BucketRenderingTests::guiDyed);
        tests.put("gui/same_after_resource_reload", BucketRenderingTests::guiAfterReload);
        tests.put("world/in_hand", BucketRenderingTests::inHand);
        tests.put("world/dropped", BucketRenderingTests::dropped);
        if (Platforms.isNeoForge()) {
            // Fabric renders luminous fluids like vanilla buckets: without glowing
            tests.put("world/luminous_fluid_glows_in_the_dark", BucketRenderingTests::luminousFluidGlows);
        }
        return tests;
    }

    /**
     * Tests that fail because of a known bug, with the issue. They are executed, but only count as failed as soon as
     * they pass (the bug is fixed), see TESTING.md.
     *
     * @return issues keyed by test name
     */
    public static Map<String, String> knownIssues() {
        return Map.of("model/unchanged_fluid_buckets_keep_their_model", "KI-25 #131 the model of fluid buckets is baked again for each frame");
    }

    // buckets

    private static ItemStack empty() {
        return new ItemStack(TestBuckets.TEST_BUCKET.item());
    }

    private static ItemStack fluid(Fluid fluid) {
        return fluid(TestBuckets.TEST_BUCKET, fluid);
    }

    private static ItemStack fluid(TestBuckets.Definition bucket, Fluid fluid) {
        ItemStack stack = BucketLibUtil.addFluid(new ItemStack(bucket.item()), fluid);
        if (BucketLibUtil.getFluid(stack) != fluid) {
            throw new IllegalStateException(bucket.name() + " cannot be filled with " + fluid);
        }
        return stack;
    }

    private static ItemStack milk() {
        return BucketLibUtil.addMilk(empty());
    }

    private static ItemStack powderSnow() {
        return BucketLibUtil.addBlock(empty(), Blocks.POWDER_SNOW);
    }

    private static ItemStack entity(EntityType<?> type) {
        return BucketLibUtil.addEntityType(fluid(Fluids.WATER), type);
    }

    // model

    private static void everyBucketHasAModel(ClientTestContext context) {
        for (TestBuckets.Definition bucket : TestBuckets.ALL) {
            for (ItemDisplayContext display : ItemDisplayContext.values()) {
                context.run(() -> {
                    ItemStackRenderState state = new ItemStackRenderState();
                    context.minecraft.getItemModelResolver().updateForTopItem(state, new ItemStack(bucket.item()), display,
                            context.minecraft.level, null, 0);
                    context.assertTrue(!state.isEmpty(), bucket.name() + " has no model for " + display);
                    var particle = state.pickParticleMaterial(RandomSource.create());
                    context.assertTrue(particle != null && !particle.sprite().contents().name().equals(MissingTextureAtlasSprite.getLocation()),
                            bucket.name() + " has no particle texture for " + display);
                });
            }
        }
    }

    /**
     * The game compares the identity of the models to render an item of the gui only once. A new model for each frame
     * would also need more and more memory.
     */
    private static void unchangedBucketsKeepTheirModel(ClientTestContext context, ItemStack... stacks) {
        for (ItemStack stack : stacks) {
            Object first = context.get(() -> modelIdentity(context, stack));
            Object second = context.get(() -> modelIdentity(context, stack));
            context.assertTrue(first.equals(second), stack + " got another model although it did not change");
        }
    }

    private static Object modelIdentity(ClientTestContext context, ItemStack stack) {
        TrackingItemStackRenderState state = new TrackingItemStackRenderState();
        context.minecraft.getItemModelResolver().updateForTopItem(state, stack, ItemDisplayContext.GUI, context.minecraft.level, null, 0);
        return state.getModelIdentity();
    }

    // gui

    private static void guiEmpty(ClientTestContext context) {
        assertPixels(context, "empty", layers(context, BASE), context.renderInGui(empty()).getFirst());
    }

    private static void guiWaterAndLava(ClientTestContext context) {
        List<RenderedItem> items = context.renderInGui(fluid(Fluids.WATER), fluid(Fluids.LAVA));
        assertFluid(context, "water", layers(context, BASE), items.get(0), BucketRenderingTests::isBlue);
        assertFluid(context, "lava", layers(context, BASE), items.get(1), BucketRenderingTests::isOrange);
    }

    private static void guiLighterThanAir(ClientTestContext context) {
        RenderedItem item = context.renderInGui(fluid(TestFluids.HOT_GAS.fluid())).getFirst();
        // the fluid has no texture, so it is rendered with the pink and black one
        assertFluid(context, "lighter than air", layers(context, BASE), item.rotated(), BucketRenderingTests::isMissingTexture);
    }

    private static void guiContents(ClientTestContext context) {
        List<RenderedItem> items = context.renderInGui(milk(), powderSnow(), entity(EntityTypes.SALMON), entity(EntityTypes.AXOLOTL));
        assertPixels(context, "milk", layers(context, BASE, content("milk")), items.get(0));
        assertPixels(context, "powder snow", layers(context, BASE, content("powder_snow")), items.get(1));
        assertPixels(context, "salmon", layers(context, LOWER_BASE, content("salmon")), items.get(2));
        assertPixels(context, "axolotl", layers(context, LOWER_BASE, content("axolotl")), items.get(3));
    }

    private static void guiMissingContentTexture(ClientTestContext context) {
        assertPixels(context, "pig", layers(context, LOWER_BASE, BucketLib.id("item/bucket_content/missing_lower_content")),
                context.renderInGui(entity(EntityTypes.PIG)).getFirst());
    }

    private static void guiCracked(ClientTestContext context) {
        List<RenderedItem> items = context.renderInGui(new ItemStack(TestBuckets.CRACKING_BUCKET.item()),
                fluid(TestBuckets.CRACKING_BUCKET, Fluids.WATER), fluid(TestBuckets.CRACKING_BUCKET, Fluids.LAVA),
                fluid(TestBuckets.LOWER_CRACKING_BUCKET, Fluids.WATER), fluid(TestBuckets.CRACKING_FLUIDS_BUCKET, Fluids.WATER));
        assertPixels(context, "empty", layers(context, BASE), items.get(0));
        assertFluid(context, "too cold to crack", layers(context, BASE), items.get(1), BucketRenderingTests::isBlue);
        assertFluid(context, "cracked by lava", layers(context, CRACKED_BASE), items.get(2), BucketRenderingTests::isOrange);
        assertFluid(context, "cracked by a cold fluid", layers(context, CRACKED_BASE), items.get(3), null);
        assertFluid(context, "cracked by a cracking fluid", layers(context, CRACKED_BASE), items.get(4), null);
    }

    private static void guiCrackedAfterConfigChange(ClientTestContext context) {
        ItemStack stack = fluid(TestBuckets.CONFIG_BUCKET, Fluids.WATER);
        try {
            assertFluid(context, "default config", layers(context, BASE), context.renderInGui(stack).getFirst(), BucketRenderingTests::isBlue);
            context.run(() -> TestBuckets.Config.upperCrackingTemperature = 100);
            assertFluid(context, "water cracks", layers(context, CRACKED_BASE), context.renderInGui(stack).getFirst(), null);
            context.run(TestBuckets.Config::reset);
            assertFluid(context, "default config again", layers(context, BASE), context.renderInGui(stack).getFirst(), BucketRenderingTests::isBlue);
        } finally {
            context.run(TestBuckets.Config::reset);
        }
    }

    private static void guiNotCrackedWithInfinity(ClientTestContext context) {
        ItemStack stack = fluid(TestBuckets.CRACKING_FLUIDS_BUCKET, Fluids.WATER);
        ItemStack infinite = stack.copy();
        boolean previous = context.get(() -> {
            infinite.enchant(context.minecraft.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.INFINITY), 1);
            infinite.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, false);
            return GameTestPlatform.INSTANCE.setInfinityEnchantmentEnabled(true);
        });
        try {
            // both buckets have the same content and must not share their model
            List<RenderedItem> items = context.renderInGui(stack, infinite, stack);
            assertFluid(context, "without Infinity", layers(context, CRACKED_BASE), items.get(0), null);
            assertFluid(context, "with Infinity", layers(context, BASE), items.get(1), BucketRenderingTests::isBlue);
            assertFluid(context, "without Infinity again", layers(context, CRACKED_BASE), items.get(2), null);
        } finally {
            context.run(() -> GameTestPlatform.INSTANCE.setInfinityEnchantmentEnabled(previous));
        }
    }

    private static void guiDyed(ClientTestContext context) {
        ItemStack undyed = new ItemStack(TestBuckets.COLORED_BUCKET.item());
        ItemStack red = undyed.copy();
        red.set(DataComponents.DYED_COLOR, new DyedItemColor(0xFF4040));
        ItemStack redMilk = BucketLibUtil.addMilk(red.copy());
        List<RenderedItem> items = context.renderInGui(undyed, red, redMilk);
        int[][] base = layers(context, BASE);
        // default color of assets/bucketlibtest/items/colored_bucket.json
        assertPixels(context, "undyed", tinted(base, -6919786), items.get(0));
        assertPixels(context, "dyed", tinted(base, 0xFF4040), items.get(1));
        assertPixels(context, "only the bucket is dyed, not the content", overlay(tinted(base, 0xFF4040), layers(context, content("milk"))), items.get(2));
    }

    private static void guiAfterReload(ClientTestContext context) {
        guiEmpty(context);
        guiContents(context);
        context.reloadResources();
        guiEmpty(context);
        guiContents(context);
        guiWaterAndLava(context);
        guiCracked(context);
        guiDyed(context);
    }

    // world

    private static void inHand(ClientTestContext context) {
        enterRoom(context, Room.BRIGHT);
        assertContentVisible(context, Area.HAND, stack -> holdItem(context, stack));
        holdItem(context, ItemStack.EMPTY);
    }

    private static void dropped(ClientTestContext context) {
        enterRoom(context, Room.BRIGHT);
        assertContentVisible(context, Area.DROPPED, stack -> dropItem(context, stack));
        dropItem(context, ItemStack.EMPTY);
    }

    private static void luminousFluidGlows(ClientTestContext context) {
        enterRoom(context, Room.DARK);
        IntPredicate isBright = color -> brightness(color) > 100;
        holdItem(context, fluid(Fluids.WATER));
        assertNotVisible(context, "glowing water", Area.HAND, isBright);
        holdItem(context, fluid(Fluids.LAVA));
        assertVisible(context, "glowing lava", Area.HAND, isBright.and(BucketRenderingTests::isLavaInWorld));
        holdItem(context, ItemStack.EMPTY);
    }

    /** The content must be visible at the place where the item is shown. Nothing else in this area has its color. */
    private static void assertContentVisible(ClientTestContext context, Area area, Consumer<ItemStack> show) {
        show.accept(empty());
        assertNotVisible(context, "water in an empty bucket", area, BucketRenderingTests::isWaterInWorld);
        assertNotVisible(context, "lava in an empty bucket", area, BucketRenderingTests::isLavaInWorld);
        show.accept(fluid(Fluids.WATER));
        assertVisible(context, "water", area, BucketRenderingTests::isWaterInWorld);
        assertNotVisible(context, "lava in a water bucket", area, BucketRenderingTests::isLavaInWorld);
        show.accept(fluid(Fluids.LAVA));
        assertVisible(context, "lava", area, BucketRenderingTests::isLavaInWorld);
        assertNotVisible(context, "water in a lava bucket", area, BucketRenderingTests::isWaterInWorld);
    }

    /** Puts the player into a closed room, so that nothing but the item changes. */
    private static void enterRoom(ClientTestContext context, Room room) {
        Block wall = room == Room.BRIGHT ? Blocks.SEA_LANTERN : Blocks.STONE;
        context.runOnServer(player -> {
            BlockPos center = new BlockPos(0, 100, 0);
            BlockPos.betweenClosed(center.offset(-4, -4, -4), center.offset(4, 4, 4)).forEach(pos ->
                    player.level().setBlockAndUpdate(pos, wall.defaultBlockState()));
            BlockPos.betweenClosed(center.offset(-2, 0, -2), center.offset(2, 2, 2)).forEach(pos ->
                    player.level().setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState()));
            player.teleportTo(player.level(), 0.5, 100, -0.5, java.util.Set.of(), 0, 20, true);
        });
        context.waitFor("room is known by the client", () -> context.minecraft.level.getBlockState(new BlockPos(0, 99, 0)).is(wall)
                && context.minecraft.player.distanceToSqr(0.5, 100, -0.5) < 0.1);
    }

    private static void holdItem(ClientTestContext context, ItemStack stack) {
        context.runOnServer(player -> player.setItemInHand(InteractionHand.MAIN_HAND, stack.copy()));
        context.waitFor("item in hand", () -> ItemStack.matches(context.minecraft.player.getMainHandItem(), stack));
        // the item is raised by an animation
        ClientTestContext.sleep(1000);
    }

    private static void dropItem(ClientTestContext context, ItemStack stack) {
        context.runOnServer(player -> {
            player.level().getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(5)).forEach(ItemEntity::discard);
            if (!stack.isEmpty()) {
                ItemEntity entity = new ItemEntity(player.level(), 0.5, 100, 0.9, stack.copy(), 0, 0, 0);
                entity.setNeverPickUp();
                player.level().addFreshEntity(entity);
            }
        });
        context.waitFor("dropped item", () -> {
            List<ItemEntity> entities = context.minecraft.level.getEntitiesOfClass(ItemEntity.class, context.minecraft.player.getBoundingBox().inflate(5));
            return stack.isEmpty() ? entities.isEmpty() : entities.size() == 1 && ItemStack.matches(entities.getFirst().getItem(), stack);
        });
    }

    /** Dropped items rotate, so the content is not visible in each frame. */
    private static void assertVisible(ClientTestContext context, String what, Area area, IntPredicate color) {
        int count = 0;
        for (int attempt = 0; attempt < 20; attempt++) {
            count = countPixels(context, area, color);
            if (count >= MIN_VISIBLE_PIXELS) {
                return;
            }
        }
        throw new AssertionError(what + " is not visible: " + count + " pixels, expected at least " + MIN_VISIBLE_PIXELS);
    }

    private static void assertNotVisible(ClientTestContext context, String what, Area area, IntPredicate color) {
        int count = countPixels(context, area, color);
        context.assertTrue(count == 0, what + " is visible: " + count + " pixels");
    }

    private static int countPixels(ClientTestContext context, Area area, IntPredicate color) {
        try (NativeImage image = context.screenshot()) {
            int count = 0;
            for (int y = image.getHeight() * area.top / 100; y < image.getHeight() * area.bottom / 100; y++) {
                for (int x = image.getWidth() * area.left / 100; x < image.getWidth() * area.right / 100; x++) {
                    if (color.test(image.getPixel(x, y) & 0xFFFFFF)) {
                        count++;
                    }
                }
            }
            return count;
        }
    }

    // colors

    private static int red(int color) {
        return color >> 16 & 0xFF;
    }

    private static int green(int color) {
        return color >> 8 & 0xFF;
    }

    private static int blue(int color) {
        return color & 0xFF;
    }

    private static int brightness(int color) {
        return Math.max(red(color), Math.max(green(color), blue(color)));
    }

    private static boolean isBlue(int color) {
        return blue(color) > red(color) + 30 && blue(color) > green(color) + 20;
    }

    private static boolean isOrange(int color) {
        return red(color) > green(color) + 20 && red(color) > blue(color) + 80;
    }

    /** Items are shaded in the world, so only the ratio of the color channels is compared. */
    private static boolean isWaterInWorld(int color) {
        return blue(color) > 30 && blue(color) * 10 > red(color) * 14 && blue(color) * 10 > green(color) * 12;
    }

    private static boolean isLavaInWorld(int color) {
        return red(color) > 40 && red(color) > blue(color) * 3 && red(color) * 10 > green(color) * 15;
    }

    private static boolean isMissingTexture(int color) {
        return color == 0 || red(color) > 0xF0 && green(color) < 0x10 && blue(color) > 0xF0;
    }

    // expected pixels (ARGB) of the gui tests

    private static Identifier content(String name) {
        return Identifier.withDefaultNamespace("item/bucket_content/" + name);
    }

    /** @return the pixels of the textures, drawn on top of each other */
    private static int[][] layers(ClientTestContext context, Identifier... textures) {
        int[][] result = new int[RenderedItem.SIZE][RenderedItem.SIZE];
        for (Identifier texture : textures) {
            Identifier file = texture.withPath(path -> "textures/" + path + ".png");
            try (InputStream stream = context.minecraft.getResourceManager().open(file); NativeImage image = NativeImage.read(stream)) {
                int[][] layer = new int[RenderedItem.SIZE][RenderedItem.SIZE];
                for (int y = 0; y < RenderedItem.SIZE; y++) {
                    for (int x = 0; x < RenderedItem.SIZE; x++) {
                        layer[y][x] = image.getPixel(x, y);
                    }
                }
                result = overlay(result, layer);
            } catch (IOException e) {
                throw new AssertionError("Cannot read the texture " + file, e);
            }
        }
        return result;
    }

    /** All textures of the tests are either opaque or transparent. */
    private static int[][] overlay(int[][] bottom, int[][] top) {
        int[][] result = new int[RenderedItem.SIZE][RenderedItem.SIZE];
        for (int y = 0; y < RenderedItem.SIZE; y++) {
            for (int x = 0; x < RenderedItem.SIZE; x++) {
                result[y][x] = top[y][x] >>> 24 == 0 ? bottom[y][x] : top[y][x];
            }
        }
        return result;
    }

    private static int[][] tinted(int[][] pixels, int tint) {
        int[][] result = new int[RenderedItem.SIZE][RenderedItem.SIZE];
        for (int y = 0; y < RenderedItem.SIZE; y++) {
            for (int x = 0; x < RenderedItem.SIZE; x++) {
                int color = pixels[y][x];
                result[y][x] = color & 0xFF000000 | red(color) * red(tint) / 255 << 16
                        | green(color) * green(tint) / 255 << 8 | blue(color) * blue(tint) / 255;
            }
        }
        return result;
    }

    private static void assertPixels(ClientTestContext context, String what, int[][] expected, RenderedItem item) {
        for (int y = 0; y < RenderedItem.SIZE; y++) {
            for (int x = 0; x < RenderedItem.SIZE; x++) {
                assertPixel(context, what, expected[y][x], item, x, y);
            }
        }
    }

    /**
     * The fluid must be drawn exactly in the area of the fluid mask, everything else is the bucket.
     *
     * @param color expected color of the fluid, null for each color that is not the one of the bucket
     */
    private static void assertFluid(ClientTestContext context, String what, int[][] bucket, RenderedItem item, IntPredicate color) {
        int[][] mask = layers(context, FLUID_MASK);
        for (int y = 0; y < RenderedItem.SIZE; y++) {
            for (int x = 0; x < RenderedItem.SIZE; x++) {
                if (mask[y][x] >>> 24 == 0) {
                    assertPixel(context, what, bucket[y][x], item, x, y);
                } else {
                    int pixel = item.pixels()[y][x];
                    context.assertTrue(color != null ? color.test(pixel) : !isSimilar(bucket[y][x], pixel),
                            what + ": wrong color of the fluid at " + x + "," + y + item);
                }
            }
        }
    }

    private static void assertPixel(ClientTestContext context, String what, int expected, RenderedItem item, int x, int y) {
        boolean transparent = expected >>> 24 == 0;
        context.assertTrue(transparent ? item.isTransparent(x, y) : isSimilar(expected, item.pixels()[y][x]),
                what + ": expected " + (transparent ? "nothing" : String.format("%06x", expected & 0xFFFFFF)) + " at " + x + "," + y + item);
    }

    private static boolean isSimilar(int expected, int actual) {
        return Math.abs(red(expected) - red(actual)) <= TOLERANCE && Math.abs(green(expected) - green(actual)) <= TOLERANCE
                && Math.abs(blue(expected) - blue(actual)) <= TOLERANCE;
    }

}
