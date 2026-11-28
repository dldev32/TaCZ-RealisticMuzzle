package dev.realisticmuzzle.client;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.tacz.guns.client.resource.pojo.model.BedrockModelPOJO;
import com.tacz.guns.client.resource.pojo.model.BonesItem;
import com.tacz.guns.client.resource.pojo.model.GeometryModelNew;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Map;

public final class LauncherMuzzles {
    private static final String MUZZLE_BONE = "muzzle_flash";
    // Pivots are in Bedrock model units. Each locator follows the bone carrying the barrel.
    private static final Map<ResourceLocation, Locator> LOCATORS = Map.of(
            ResourceLocation.fromNamespaceAndPath("tacz", "gun/m320_geo"), new Locator("barrel", 9.875f, -8.75f),
            ResourceLocation.fromNamespaceAndPath("tacz", "gun/lod/m320"), new Locator("lod", 9.875f, -8.75f),
            ResourceLocation.fromNamespaceAndPath("tacz", "gun/rpg7_geo"), new Locator("Gunbody", 5.45313f, -9.125f),
            ResourceLocation.fromNamespaceAndPath("tacz", "gun/lod/rpg7"), new Locator("rpg_lod", 5.375f, -9.125f)
    );

    private LauncherMuzzles() {}

    public static void addMissingLocator(ResourceLocation id, BedrockModelPOJO model, Gson gson) {
        Locator locator = LOCATORS.get(id);
        if (locator == null) {
            return;
        }
        GeometryModelNew geometry = model.getGeometryModelNew();
        List<BonesItem> bones = geometry == null ? null : geometry.getBones();
        if (bones == null || bones.stream().anyMatch(bone -> MUZZLE_BONE.equals(bone.getName()))
                || bones.stream().noneMatch(bone -> locator.parent.equals(bone.getName()))) {
            return;
        }

        JsonArray pivot = new JsonArray(3);
        pivot.add(0);
        pivot.add(locator.y);
        pivot.add(locator.z);
        JsonObject bone = new JsonObject();
        bone.addProperty("name", MUZZLE_BONE);
        bone.addProperty("parent", locator.parent);
        bone.add("pivot", pivot);
        bones.add(gson.fromJson(bone, BonesItem.class));
    }

    private record Locator(String parent, float y, float z) {}
}
