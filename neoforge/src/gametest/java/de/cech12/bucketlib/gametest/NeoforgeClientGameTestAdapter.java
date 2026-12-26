package de.cech12.bucketlib.gametest;

import de.cech12.bucketlib.gametest.client.ClientGameTestRunner;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;

/**
 * Thin NeoForge adapter for the common client game tests. Only loaded on the client.
 */
@EventBusSubscriber(modid = TestBuckets.NAMESPACE, value = Dist.CLIENT)
public final class NeoforgeClientGameTestAdapter {

    private NeoforgeClientGameTestAdapter() {}

    @SubscribeEvent
    static void start(FMLClientSetupEvent event) {
        ClientGameTestRunner.start();
    }

}
