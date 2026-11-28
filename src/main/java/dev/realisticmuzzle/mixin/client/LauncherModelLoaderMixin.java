package dev.realisticmuzzle.mixin.client;

import com.google.gson.Gson;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.resource.manager.LazyJsonDataManager;
import dev.realisticmuzzle.client.LauncherMuzzles;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(value = LazyJsonDataManager.class, remap = false)
abstract class LauncherModelLoaderMixin {
    @Shadow public abstract Gson getGson();

    @ModifyExpressionValue(method = "loadResourceFromElement", at = @At(value = "INVOKE",
            target = "Lcom/tacz/guns/resource/manager/LazyJsonDataManager;parseJson(Lcom/google/gson/JsonElement;)Ljava/lang/Object;"))
    private Object realisticMuzzle$addLauncherLocator(Object data, @Local(argsOnly = true) ResourceLocation modelId) {
        if (data instanceof BedrockModelPOJO model) {
            LauncherMuzzles.addMissingLocator(modelId, model, getGson());
        }
        return data;
    }
}
