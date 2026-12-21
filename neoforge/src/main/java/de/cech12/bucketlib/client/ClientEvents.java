package de.cech12.bucketlib.client;

import de.cech12.bucketlib.api.BucketLib;
import de.cech12.bucketlib.client.model.UniversalBucketModel;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.minecraft.client.core.registries.ClientRegistries;
import net.neoforged.neoforge.registries.RegisterEvent;

@SuppressWarnings("unused")
@EventBusSubscriber(modid= BucketLib.MOD_ID, value= Dist.CLIENT)
public class ClientEvents {

    private ClientEvents() {}

    @SubscribeEvent
    static void registerItemModels(RegisterEvent event) {
        event.register(ClientRegistries.ITEM_MODEL_TYPE, BucketLib.id("universal_bucket"), () -> UniversalBucketModel.Unbaked.MAP_CODEC);
    }

}
