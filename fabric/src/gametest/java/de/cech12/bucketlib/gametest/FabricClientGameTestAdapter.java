package de.cech12.bucketlib.gametest;

import de.cech12.bucketlib.gametest.client.ClientGameTestRunner;
import net.fabricmc.api.ClientModInitializer;

/**
 * Thin Fabric adapter for the common client game tests. Only part of the gametest source set.
 */
public final class FabricClientGameTestAdapter implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ClientGameTestRunner.start();
    }

}
