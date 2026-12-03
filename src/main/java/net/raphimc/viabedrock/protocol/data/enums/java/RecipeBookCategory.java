/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.protocol.data.enums.java;

import com.viaversion.viaversion.libs.gson.JsonElement;
import com.viaversion.viaversion.libs.gson.JsonParser;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.protocol.BedrockProtocol;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public enum RecipeBookCategory {

    CRAFTING_BUILDING_BLOCKS,
    CRAFTING_REDSTONE,
    CRAFTING_EQUIPMENT,
    CRAFTING_MISC,
    FURNACE_FOOD,
    FURNACE_BLOCKS,
    FURNACE_MISC,
    BLAST_FURNACE_BLOCKS,
    BLAST_FURNACE_MISC,
    SMOKER_FOOD,
    STONECUTTER,
    SMITHING,
    CAMPFIRE;

    private static final String RESOURCE = "/assets/viabedrock/data/java/recipe_book_categories.json";
    private static final Map<String, Map<String, RecipeBookCategory>> STATION_ITEMS = readCategories();

    public static RecipeBookCategory forCraftingItem(final int javaItemId) {
        return forItem("crafting_table", javaItemId, CRAFTING_BUILDING_BLOCKS, CRAFTING_MISC);
    }

    public static RecipeBookCategory forCookingItem(final String station, final int javaItemId) {
        return switch (Key.stripMinecraftNamespace(station)) {
            case "furnace" -> forItem("furnace", javaItemId, FURNACE_BLOCKS, FURNACE_MISC);
            case "blast_furnace" -> forItem("blast_furnace", javaItemId, BLAST_FURNACE_BLOCKS, BLAST_FURNACE_MISC);
            case "smoker" -> SMOKER_FOOD;
            case "campfire", "soul_campfire" -> CAMPFIRE;
            default -> FURNACE_MISC;
        };
    }

    private static RecipeBookCategory forItem(final String station, final int javaItemId, final RecipeBookCategory blocks, final RecipeBookCategory misc) {
        final String identifier = BedrockProtocol.MAPPINGS.getJavaItems().inverse().get(javaItemId);
        if (identifier == null) {
            return misc;
        }
        final RecipeBookCategory category = STATION_ITEMS.getOrDefault(station, Map.of()).get(identifier);
        if (category != null) {
            return category;
        }
        return BedrockProtocol.MAPPINGS.getJavaBlocks().containsKey(identifier) ? blocks : misc;
    }

    private static Map<String, Map<String, RecipeBookCategory>> readCategories() {
        try (InputStream input = RecipeBookCategory.class.getResourceAsStream(RESOURCE)) {
            if (input == null) {
                throw new IOException("Resource not found: " + RESOURCE);
            }
            final Map<String, Map<String, RecipeBookCategory>> stations = new HashMap<>();
            for (Map.Entry<String, JsonElement> station : JsonParser.parseReader(new InputStreamReader(input, StandardCharsets.UTF_8)).getAsJsonObject().entrySet()) {
                final Map<String, RecipeBookCategory> items = new HashMap<>();
                for (Map.Entry<String, JsonElement> category : station.getValue().getAsJsonObject().entrySet()) {
                    final RecipeBookCategory type = valueOf(category.getKey());
                    for (JsonElement item : category.getValue().getAsJsonArray()) {
                        items.put(item.getAsString(), type);
                    }
                }
                stations.put(station.getKey(), Map.copyOf(items));
            }
            return Map.copyOf(stations);
        } catch (IOException | RuntimeException e) {
            ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Could not load Java recipe book categories", e);
            return Map.of();
        }
    }

}
