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
package net.raphimc.viabedrock.tool.generator;

import com.viaversion.viaversion.libs.gson.JsonArray;
import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.libs.gson.JsonParser;
import net.raphimc.viabedrock.tool.ToolPaths;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class RecipeBookCategoryGenerator {

    static void generate(final Path clientJar) throws IOException {
        final Map<String, Map<String, String>> stations = new TreeMap<>();
        try (ZipFile jar = new ZipFile(clientJar.toFile())) {
            for (ZipEntry file : jar.stream().filter(entry -> entry.getName().startsWith("data/minecraft/recipe/") && entry.getName().endsWith(".json")).toList()) {
                try (InputStreamReader input = new InputStreamReader(jar.getInputStream(file), StandardCharsets.UTF_8)) {
                    final JsonObject recipe = JsonParser.parseReader(input).getAsJsonObject();
                    final String type = recipe.get("type").getAsString();
                    final String category = recipe.has("category") ? recipe.get("category").getAsString() : "misc";
                    final RecipeCategory classification = classify(type, category);
                    if (classification != null && recipe.has("result")) {
                        final JsonObject result = recipe.getAsJsonObject("result");
                        if (result.has("id")) {
                            // An item may also be the result of a special recipe, such as dyeing armor.
                            stations.computeIfAbsent(classification.station(), ignored -> new TreeMap<>())
                                .merge(result.get("id").getAsString(), classification.category(), (previous, next) -> previous.endsWith("_MISC") ? next : previous);
                        }
                    }
                }
            }
        }

        final JsonObject output = new JsonObject();
        for (Map.Entry<String, Map<String, String>> station : stations.entrySet()) {
            final Map<String, JsonArray> groups = new TreeMap<>();
            for (Map.Entry<String, String> item : station.getValue().entrySet()) {
                groups.computeIfAbsent(item.getValue(), ignored -> new JsonArray()).add(item.getKey());
            }
            final JsonObject stationOutput = new JsonObject();
            groups.forEach(stationOutput::add);
            output.add(station.getKey(), stationOutput);
        }
        ToolPaths.writeJson(ToolPaths.JAVA_DATA.resolve("recipe_book_categories.json"), output);
    }

    private static RecipeCategory classify(final String type, final String category) {
        if (type.startsWith("minecraft:crafting_")) {
            final String craftingCategory = switch (category) {
                case "building" -> "CRAFTING_BUILDING_BLOCKS";
                case "redstone" -> "CRAFTING_REDSTONE";
                case "equipment" -> "CRAFTING_EQUIPMENT";
                default -> "CRAFTING_MISC";
            };
            return new RecipeCategory("crafting_table", craftingCategory);
        }
        return switch (type) {
            case "minecraft:smelting" -> {
                final String furnaceCategory = switch (category) {
                    case "food" -> "FURNACE_FOOD";
                    case "blocks" -> "FURNACE_BLOCKS";
                    default -> "FURNACE_MISC";
                };
                yield new RecipeCategory("furnace", furnaceCategory);
            }
            case "minecraft:blasting" -> new RecipeCategory("blast_furnace", category.equals("blocks") ? "BLAST_FURNACE_BLOCKS" : "BLAST_FURNACE_MISC");
            default -> null;
        };
    }

    private RecipeBookCategoryGenerator() {
    }

    private record RecipeCategory(String station, String category) {
    }

}
