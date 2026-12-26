package de.cech12.bucketlib.client;

import de.cech12.bucketlib.api.BucketLib;
import de.cech12.bucketlib.client.model.UniversalBucketModel;
import net.fabricmc.api.ClientModInitializer;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.core.Registry;

@SuppressWarnings("unused")
public class BucketLibClientMod implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        Registry.register(BuiltInClientRegistries.ITEM_MODEL_TYPE, BucketLib.id("universal_bucket"), UniversalBucketModel.Unbaked.MAP_CODEC);
    }

}
