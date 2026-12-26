package de.cech12.bucketlib.gametest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.server.level.ServerLevel;

/**
 * Test environment that sets the "infinity enchantment enabled" config option of BucketLib for all tests of a batch
 * and restores it afterward. Tests are grouped into batches by environment and batches run one after another, so tests
 * with different config values never run at the same time.
 * <p>
 * Usage in a test_environment json: {@code {"type": "bucketlib:infinity_config", "infinity_enchantment_enabled": true}}
 * <p>
 * In Minecraft 1.21.11 setup returns nothing, so the previous value is kept in this instance (one instance per
 * test_environment json, its batches never run at the same time).
 */
public final class InfinityConfigEnvironment implements TestEnvironmentDefinition {

    /** codec of this environment type */
    public static final MapCodec<InfinityConfigEnvironment> CODEC = RecordCodecBuilder.mapCodec(
            i -> i.group(Codec.BOOL.fieldOf("infinity_enchantment_enabled").forGetter(environment -> environment.infinityEnchantmentEnabled))
                    .apply(i, InfinityConfigEnvironment::new)
    );

    private final boolean infinityEnchantmentEnabled;
    private Boolean previous;

    /**
     * @param infinityEnchantmentEnabled config value that is set during the batch
     */
    public InfinityConfigEnvironment(boolean infinityEnchantmentEnabled) {
        this.infinityEnchantmentEnabled = infinityEnchantmentEnabled;
    }

    @Override
    public void setup(ServerLevel level) {
        this.previous = GameTestPlatform.INSTANCE.setInfinityEnchantmentEnabled(this.infinityEnchantmentEnabled);
    }

    @Override
    public void teardown(ServerLevel level) {
        if (this.previous != null) {
            GameTestPlatform.INSTANCE.setInfinityEnchantmentEnabled(this.previous);
            this.previous = null;
        }
    }

    @Override
    public MapCodec<InfinityConfigEnvironment> codec() {
        return CODEC;
    }

}
