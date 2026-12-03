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
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.viaversion.util.Key;
import io.netty.buffer.ByteBuf;
import net.raphimc.viabedrock.api.item.ItemUpgrader;
import net.raphimc.viabedrock.api.model.container.InventoryStation;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.RecipeUnlockingContext;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ArmorTrimRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class CraftingRecipes {

    private static final int MAX_GRID_WIDTH = 3;
    private static final int MAX_GRID_SIZE = MAX_GRID_WIDTH * MAX_GRID_WIDTH;
    private static final int ANY_DATA = Short.MAX_VALUE;
    private static final Set<String> COOKING_STATIONS = Set.of("furnace", "blast_furnace", "smoker", "campfire", "soul_campfire");
    private static final UUID MAP_CLONING_UUID = UUID.fromString("85939755-ba10-4d9d-a4cc-efb7a8e943c4");
    private static final String MAP_CLONING = "minecraft:cloning_crafting_recipeId";

    private final Map<Integer, Recipe> recipes = new LinkedHashMap<>();
    private List<Recipe> orderedRecipes = List.of();
    private List<Recipe> gridRecipes = List.of();
    private List<Recipe> smithingRecipes = List.of();
    private ItemRewriter rewriter;

    List<Recipe> recipes() {
        return this.orderedRecipes;
    }

    public void read(final ByteBuf buffer, final ItemRewriter rewriter) {
        final Map<Integer, Recipe> updates = new LinkedHashMap<>();
        final Map<String, Set<Integer>> taggedItems = new HashMap<>();
        BedrockProtocol.MAPPINGS.getBedrockItemTags().forEach((identifier, tags) -> {
            final Integer id = rewriter.getItems().get(identifier);
            if (id != null && id != 0) {
                for (String tag : tags) {
                    taggedItems.computeIfAbsent(tag, ignored -> new HashSet<>()).add(id);
                }
            }
        });
        final boolean clear = buffer.getBoolean(buffer.writerIndex() - 1);
        readRecipes(buffer, rewriter, taggedItems, true, false, updates);
        readRecipes(buffer, rewriter, taggedItems, false, false, updates);
        readMultiRecipes(buffer, rewriter, updates);
        readRecipes(buffer, rewriter, taggedItems, false, true, updates);
        readRecipes(buffer, rewriter, taggedItems, false, false, null); // Education Edition chemistry.
        readRecipes(buffer, rewriter, taggedItems, true, false, null);
        readSmithingRecipes(buffer, rewriter, taggedItems, false, updates);
        readSmithingRecipes(buffer, rewriter, taggedItems, true, updates);
        // The remaining lists define brewing mixes and Education Edition material reducers.
        if (clear) {
            this.recipes.clear();
        }
        this.recipes.putAll(updates);
        this.rewriter = rewriter;
        this.orderedRecipes = this.recipes.values().stream().sorted(Comparator.comparingInt(Recipe::priority).thenComparingInt(Recipe::networkId)).toList();
        this.gridRecipes = this.orderedRecipes.stream().filter(Recipe::isCrafting).toList();
        this.smithingRecipes = this.orderedRecipes.stream().filter(recipe -> recipe.station().equals("smithing_table")).toList();
    }

    public InventoryStation.Result match(final BedrockItem[] items, final int gridWidth) {
        int occupied = 0;
        for (BedrockItem item : items) {
            if (!item.isEmpty()) {
                occupied++;
            }
        }
        if (occupied == 0) {
            return null;
        }
        for (Recipe recipe : this.gridRecipes) {
            if (recipe.occupied() == occupied) {
                final int[] consumption = recipe.match(items, gridWidth);
                if (consumption != null) {
                    final List<BedrockItem> outputs = recipe.outputs(items, consumption);
                    if (!outputs.isEmpty()) {
                        return new InventoryStation.Result(recipe.networkId(), consumption, outputs, true);
                    }
                }
            }
        }
        return null;
    }

    public InventoryStation.Result matchSmithing(final BedrockItem[] items) {
        if (items.length != 3 || items[0].isEmpty() || items[1].isEmpty() || items[2].isEmpty()) {
            return null;
        }
        for (Recipe recipe : this.smithingRecipes) {
            if (recipe.inputs().get(0).matches(items[0]) && recipe.inputs().get(1).matches(items[1]) && recipe.inputs().get(2).matches(items[2])) {
                final BedrockItem output = recipe.outputs().isEmpty() ? ArmorTrimRewriter.trim(this.rewriter, items[0], items[1], items[2])
                    : copyWithUserData(recipe.outputs().get(0), items[1]);
                if (output != null) {
                    final int[] consumption = recipe.inputs().stream().mapToInt(Ingredient::count).toArray();
                    return new InventoryStation.Result(recipe.networkId(), consumption, List.of(output), true);
                }
            }
        }
        return null;
    }

    private static BedrockItem copyWithUserData(final BedrockItem target, final BedrockItem source) {
        final BedrockItem result = target.copy();
        if (source.tag() != null) {
            final CompoundTag data = source.tag().copy();
            if (result.tag() != null) {
                data.putAll(result.tag());
            }
            result.setTag(data);
        }
        if (result.canPlace().length == 0) {
            result.setCanPlace(source.canPlace().clone());
        }
        if (result.canBreak().length == 0) {
            result.setCanBreak(source.canBreak().clone());
        }
        return result;
    }

    private static void readMultiRecipes(final ByteBuf buffer, final ItemRewriter rewriter, final Map<Integer, Recipe> recipes) {
        final Integer filledMap = rewriter.getItems().get("minecraft:filled_map");
        final Integer emptyMap = rewriter.getItems().get("minecraft:empty_map");
        final int count = readCount(buffer);
        for (int i = 0; i < count; i++) {
            final UUID id = BedrockTypes.UUID.read(buffer);
            final int networkId = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
            if (MAP_CLONING_UUID.equals(id) && networkId != 0 && filledMap != null && emptyMap != null) {
                final List<Ingredient> inputs = List.of(new Ingredient(false, Set.of(new IngredientItem(filledMap, ANY_DATA)), 1),
                    new Ingredient(false, Set.of(new IngredientItem(emptyMap, ANY_DATA)), 1));
                recipes.put(networkId, new Recipe(MAP_CLONING, "crafting_table", networkId, 0, 0, 0, false, 2,
                    inputs, List.of(new BedrockItem(filledMap, (short) 0, (byte) 2)), Set.of(filledMap), true));
            }
        }
    }

    private static void readRecipes(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems,
                                    final boolean shaped, final boolean transfersData, final Map<Integer, Recipe> recipes) {
        final int count = readCount(buffer);
        for (int i = 0; i < count; i++) {
            final String identifier = Key.namespaced(BedrockTypes.STRING.read(buffer));
            final int width = shaped ? BedrockTypes.VAR_INT.read(buffer) : 0;
            final int height = shaped ? BedrockTypes.VAR_INT.read(buffer) : 0;
            final List<Ingredient> inputs = readIngredients(buffer, rewriter, taggedItems);
            final int outputCount = readCount(buffer);
            final List<BedrockItem> outputs = new ArrayList<>();
            for (int j = 0; j < outputCount; j++) {
                outputs.add(rewriter.readRecipeResult(buffer));
            }
            buffer.skipBytes(16); // UUID
            final String station = Key.stripMinecraftNamespace(BedrockTypes.STRING.read(buffer));
            final int priority = BedrockTypes.VAR_INT.read(buffer);
            final boolean symmetric = shaped && buffer.readBoolean();
            final boolean alwaysUnlocked;
            if (buffer.readBoolean()) { // Optional unlock requirement.
                alwaysUnlocked = BedrockTypes.VAR_INT.read(buffer) == RecipeUnlockingContext.AlwaysUnlocked.getValue();
                if (buffer.readBoolean()) {
                    readIngredients(buffer, rewriter, taggedItems);
                }
            } else {
                alwaysUnlocked = false;
            }
            final int networkId = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
            if (recipes == null || networkId == 0 || outputs.isEmpty() || outputs.stream().anyMatch(item -> !validOutput(item, rewriter))
                || inputs.isEmpty() || inputs.size() > MAX_GRID_SIZE
                || shaped && (width < 1 || height < 1 || width > MAX_GRID_WIDTH || height > MAX_GRID_WIDTH || inputs.size() != width * height)) {
                continue;
            }
            final int occupied = (int) inputs.stream().filter(input -> !input.empty()).count();
            if (occupied > 0 && (shaped || occupied == inputs.size())) {
                final Set<Integer> dataSources = transfersData ? dataSources(inputs, outputs.get(0), rewriter) : Set.of();
                recipes.put(networkId, new Recipe(identifier, station, networkId, priority, width, height, symmetric, occupied, inputs, outputs, dataSources, alwaysUnlocked));
            }
        }
    }

    private static void readSmithingRecipes(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems,
                                            final boolean trim, final Map<Integer, Recipe> recipes) {
        final int count = readCount(buffer);
        for (int i = 0; i < count; i++) {
            final String identifier = Key.namespaced(BedrockTypes.STRING.read(buffer));
            final List<Ingredient> inputs = List.of(readIngredient(buffer, rewriter, taggedItems), readIngredient(buffer, rewriter, taggedItems), readIngredient(buffer, rewriter, taggedItems));
            final List<BedrockItem> outputs = trim ? List.of() : List.of(rewriter.readRecipeResult(buffer));
            final String station = Key.stripMinecraftNamespace(BedrockTypes.STRING.read(buffer));
            final int networkId = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
            if (networkId != 0 && "smithing_table".equals(station) && (trim || validOutput(outputs.get(0), rewriter))) {
                recipes.put(networkId, new Recipe(identifier, station, networkId, 0, 0, 0, false, 3, inputs, outputs, Set.of(), true));
            }
        }
    }

    private static Set<Integer> dataSources(final List<Ingredient> ingredients, final BedrockItem output, final ItemRewriter rewriter) {
        final String outputName = rewriter.getItems().inverse().get(output.identifier());
        for (String family : List.of("shulker_box", "bundle", "harness", "cushion")) {
            if (outputName.endsWith(family)) {
                final Set<Integer> sources = new HashSet<>();
                ingredients.stream().flatMap(ingredient -> ingredient.items().stream()).map(IngredientItem::id)
                    .filter(id -> rewriter.getItems().inverse().get(id).endsWith(family)).forEach(sources::add);
                return sources;
            }
        }
        return Set.of();
    }

    private static boolean validOutput(final BedrockItem item, final ItemRewriter rewriter) {
        return !item.isEmpty() && rewriter.getItems().containsValue(item.identifier());
    }

    private static List<Ingredient> readIngredients(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems) {
        final int size = readCount(buffer);
        final List<Ingredient> inputs = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            inputs.add(readIngredient(buffer, rewriter, taggedItems));
        }
        return inputs;
    }

    private static Ingredient readIngredient(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems) {
        final int variant = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
        final Set<IngredientItem> items = new HashSet<>();
        if (variant == 0) {
            BedrockTypes.VAR_INT.read(buffer); // Marker for an empty descriptor.
        } else if (variant == 1) {
            final String type = BedrockTypes.STRING.read(buffer);
            final String value = BedrockTypes.STRING.read(buffer);
            switch (type) {
                case "name" -> {
                    final int metadata = BedrockTypes.VAR_INT.read(buffer);
                    addItemVariants(items, rewriter, Key.namespaced(value), metadata < 0 || metadata >= ANY_DATA ? ANY_DATA : metadata);
                }
                case "item_tag" -> {
                    BedrockTypes.VAR_INT.read(buffer);
                    for (int id : taggedItems.getOrDefault(Key.namespaced(value), Set.of())) {
                        addItemVariants(items, rewriter, rewriter.getItems().inverse().get(id), ANY_DATA);
                    }
                }
                case "molang" -> buffer.skipBytes(2); // Version. MoLang predicates require Bedrock's evaluator.
                default -> throw new IllegalArgumentException("Unknown recipe ingredient descriptor " + type);
            }
        } else {
            throw new IllegalArgumentException("Unknown recipe ingredient variant " + variant);
        }
        return new Ingredient(variant == 0, Set.copyOf(items), BedrockTypes.VAR_INT.read(buffer));
    }

    private static void addItemVariants(final Set<IngredientItem> items, final ItemRewriter rewriter, final String identifier, final int data) {
        addItem(items, rewriter, identifier, data);
        final ItemUpgrader upgrader = BedrockProtocol.MAPPINGS.getBedrockItemUpgrader();
        if (data == ANY_DATA) {
            upgrader.forEachMetadataVariant(identifier, (target, meta) -> {
                addItem(items, rewriter, identifier, meta);
                addItem(items, rewriter, target, ANY_DATA);
            });
        } else {
            addItem(items, rewriter, upgrader.upgradeMetaItem(identifier, data), ANY_DATA);
        }
    }

    private static void addItem(final Set<IngredientItem> items, final ItemRewriter rewriter, final String identifier, final int data) {
        if (identifier != null) {
            final Integer id = rewriter.getItems().get(identifier);
            if (id != null && id != 0) {
                items.add(new IngredientItem(id, data));
            }
        }
    }

    private static int readCount(final ByteBuf buffer) {
        final int count = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
        if (count < 0 || count > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid crafting data list length " + count);
        }
        return count;
    }

    record IngredientItem(int id, int data) {

        short displayData() {
            return (short) (this.data == ANY_DATA ? 0 : this.data);
        }

    }

    record Ingredient(boolean empty, Set<IngredientItem> items, int count) {

        boolean matches(final BedrockItem item) {
            return this.empty ? item.isEmpty() : this.count > 0 && item.amount() >= this.count && this.accepts(item);
        }

        boolean accepts(final BedrockItem item) {
            return !item.isEmpty() && (this.items.contains(new IngredientItem(item.identifier(), ANY_DATA)) || this.items.contains(new IngredientItem(item.identifier(), item.data())));
        }

    }

    record Recipe(String identifier, String station, int networkId, int priority, int width, int height, boolean symmetric, int occupied,
                  List<Ingredient> inputs, List<BedrockItem> outputs, Set<Integer> dataSources, boolean alwaysUnlocked) {

        boolean isCrafting() {
            return this.station.equals("crafting_table");
        }

        boolean isCooking() {
            return COOKING_STATIONS.contains(this.station);
        }

        List<BedrockItem> outputs(final BedrockItem[] grid, final int[] consumption) {
            for (int i = 0; i < grid.length; i++) {
                if (consumption[i] > 0 && this.dataSources.contains(grid[i].identifier())) {
                    final BedrockItem source = grid[i];
                    if (this.identifier.equals(MAP_CLONING) && (source.tag() == null || !(source.tag().get("map_uuid") instanceof NumberTag))) {
                        return List.of();
                    }
                    final BedrockItem result = copyWithUserData(this.outputs.get(0), source);
                    if (this.identifier.equals(MAP_CLONING)) {
                        result.setData(source.data());
                    }
                    final List<BedrockItem> outputs = new ArrayList<>(this.outputs);
                    outputs.set(0, result);
                    return outputs;
                }
            }
            return this.outputs;
        }

        boolean fits(final int gridWidth) {
            return this.width == 0 ? this.inputs.size() <= gridWidth * gridWidth : this.width <= gridWidth && this.height <= gridWidth;
        }

        int[] match(final BedrockItem[] items, final int gridWidth) {
            final int[] consumption = new int[items.length];
            if (this.width == 0) {
                return this.matchShapeless(items, consumption, 0) ? consumption : null;
            }
            for (int y = 0; y <= gridWidth - this.height; y++) {
                for (int x = 0; x <= gridWidth - this.width; x++) {
                    if (this.matchShape(items, consumption, gridWidth, x, y, false) || !this.symmetric && this.matchShape(items, consumption, gridWidth, x, y, true)) {
                        return consumption;
                    }
                }
            }
            return null;
        }

        private boolean matchShape(final BedrockItem[] items, final int[] consumption, final int gridWidth, final int x, final int y, final boolean mirror) {
            for (int i = 0; i < items.length; i++) {
                final int column = i % gridWidth - x;
                final int row = i / gridWidth - y;
                if (column < 0 || column >= this.width || row < 0 || row >= this.height) {
                    if (!items[i].isEmpty()) {
                        return false;
                    }
                    consumption[i] = 0;
                } else {
                    final Ingredient input = this.inputs.get(row * this.width + (mirror ? this.width - 1 - column : column));
                    if (!input.matches(items[i])) {
                        return false;
                    }
                    consumption[i] = input.empty() ? 0 : input.count();
                }
            }
            return true;
        }

        private boolean matchShapeless(final BedrockItem[] items, final int[] consumption, final int ingredient) {
            if (ingredient == this.inputs.size()) {
                return true;
            }
            final Ingredient input = this.inputs.get(ingredient);
            for (int i = 0; i < items.length; i++) {
                if (consumption[i] == 0 && input.matches(items[i])) {
                    consumption[i] = input.count();
                    if (this.matchShapeless(items, consumption, ingredient + 1)) {
                        return true;
                    }
                    consumption[i] = 0;
                }
            }
            return false;
        }

    }

}
