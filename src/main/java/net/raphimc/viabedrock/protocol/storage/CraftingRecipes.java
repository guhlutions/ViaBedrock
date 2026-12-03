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

import com.viaversion.viaversion.util.Key;
import io.netty.buffer.ByteBuf;
import net.raphimc.viabedrock.api.model.container.InventoryStation;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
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

public final class CraftingRecipes {

    private static final int MAX_GRID_WIDTH = 3;
    private static final int MAX_GRID_SIZE = MAX_GRID_WIDTH * MAX_GRID_WIDTH;
    private static final int ANY_DATA = Short.MAX_VALUE;

    private final Map<Integer, Recipe> recipes = new LinkedHashMap<>();
    private List<Recipe> orderedRecipes = List.of();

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
        readRecipes(buffer, rewriter, taggedItems, true, updates);
        readRecipes(buffer, rewriter, taggedItems, false, updates);
        // Remaining lists contain other stations and recipes that require special result calculation.
        if (clear) {
            this.recipes.clear();
        }
        this.recipes.putAll(updates);
        this.orderedRecipes = this.recipes.values().stream().sorted(Comparator.comparingInt(Recipe::priority).thenComparingInt(Recipe::networkId)).toList();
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
        for (Recipe recipe : this.orderedRecipes) {
            if (recipe.occupied() == occupied) {
                final int[] consumption = recipe.match(items, gridWidth);
                if (consumption != null) {
                    return new InventoryStation.Result(recipe.networkId(), consumption, recipe.outputs(), true);
                }
            }
        }
        return null;
    }

    private static void readRecipes(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems,
                                    final boolean shaped, final Map<Integer, Recipe> recipes) {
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
            final String block = BedrockTypes.STRING.read(buffer);
            final int priority = BedrockTypes.VAR_INT.read(buffer);
            final boolean symmetric = shaped && buffer.readBoolean();
            if (buffer.readBoolean()) { // Optional unlock requirement.
                BedrockTypes.VAR_INT.read(buffer); // Unlock context.
                if (buffer.readBoolean()) {
                    readIngredients(buffer, rewriter, taggedItems);
                }
            }
            final int networkId = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
            if (networkId == 0 || !Key.namespaced(block).equals("minecraft:crafting_table") || outputs.isEmpty()
                || outputs.stream().anyMatch(item -> item.isEmpty() || !rewriter.getItems().containsValue(item.identifier()))
                || inputs.isEmpty() || inputs.size() > MAX_GRID_SIZE
                || shaped && (width < 1 || height < 1 || width > MAX_GRID_WIDTH || height > MAX_GRID_WIDTH || inputs.size() != width * height)) {
                continue;
            }
            final int occupied = (int) inputs.stream().filter(input -> !input.empty()).count();
            if (occupied > 0 && (shaped || occupied == inputs.size())) {
                recipes.put(networkId, new Recipe(identifier, networkId, priority, width, height, symmetric, occupied, inputs, outputs));
            }
        }
    }

    private static List<Ingredient> readIngredients(final ByteBuf buffer, final ItemRewriter rewriter, final Map<String, Set<Integer>> taggedItems) {
        final int size = readCount(buffer);
        final List<Ingredient> inputs = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            final int variant = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
            int data = ANY_DATA;
            Set<Integer> ids = Set.of();
            if (variant == 0) {
                BedrockTypes.VAR_INT.read(buffer); // Marker for an empty descriptor.
            } else if (variant == 1) {
                final String type = BedrockTypes.STRING.read(buffer);
                final String value = BedrockTypes.STRING.read(buffer);
                switch (type) {
                    case "name" -> {
                        final int metadata = BedrockTypes.VAR_INT.read(buffer);
                        data = metadata < 0 || metadata >= ANY_DATA ? ANY_DATA : metadata;
                        final Integer id = rewriter.getItems().get(Key.namespaced(value));
                        if (id != null && id != 0) {
                            ids = Set.of(id);
                        }
                    }
                    case "item_tag" -> {
                        BedrockTypes.VAR_INT.read(buffer);
                        ids = taggedItems.getOrDefault(Key.namespaced(value), Set.of());
                    }
                    case "molang" -> buffer.skipBytes(2); // Version. MoLang predicates require Bedrock's evaluator.
                    default -> throw new IllegalArgumentException("Unknown recipe ingredient descriptor " + type);
                }
            } else {
                throw new IllegalArgumentException("Unknown recipe ingredient variant " + variant);
            }
            inputs.add(new Ingredient(variant == 0, ids, data, BedrockTypes.VAR_INT.read(buffer)));
        }
        return inputs;
    }

    private static int readCount(final ByteBuf buffer) {
        final int count = BedrockTypes.UNSIGNED_VAR_INT.read(buffer);
        if (count < 0 || count > buffer.readableBytes()) {
            throw new IllegalArgumentException("Invalid crafting data list length " + count);
        }
        return count;
    }

    record Ingredient(boolean empty, Set<Integer> ids, int data, int count) {

        short displayData() {
            return (short) (this.data == ANY_DATA ? 0 : this.data);
        }

        boolean matches(final BedrockItem item) {
            return this.empty ? item.isEmpty() : !item.isEmpty() && this.count > 0 && item.amount() >= this.count
                && this.ids.contains(item.identifier()) && (this.data == ANY_DATA || item.data() == this.data);
        }

    }

    record Recipe(String identifier, int networkId, int priority, int width, int height, boolean symmetric, int occupied, List<Ingredient> inputs, List<BedrockItem> outputs) {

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
