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

import net.raphimc.viabedrock.api.model.container.InventoryStation;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.IntStream;

final class CraftingPlacement {

    private CraftingPlacement() {
    }

    static boolean place(final InventoryTracker inventory, final ItemRewriter rewriter, final InventoryStation station, final int gridWidth,
                         final CraftingRecipes.Recipe recipe, final boolean useMaxItems, final InventoryClick.Plan plan) {
        final InventoryClick.Slot[] player = InventoryClick.playerSlots(inventory, false);
        final InventoryClick.Slot[] grid = new InventoryClick.Slot[gridWidth * gridWidth];
        final BedrockItem[] current = new BedrockItem[grid.length];
        for (int i = 0; i < grid.length; i++) {
            grid[i] = InventoryClick.stationInput(station, i);
            current[i] = plan.item(grid[i]);
            if (!plan.returnToInventory(grid[i], player, rewriter, false)) {
                return false;
            }
        }

        final List<CraftingRecipes.Ingredient> ingredients = recipe.inputs().stream().filter(input -> !input.empty()).toList();
        final List<Supply> supplies = collectSupplies(plan, player, rewriter);
        final int[] matched = recipe.match(current, gridWidth);
        int currentSets = 0;
        if (matched != null) {
            currentSets = Integer.MAX_VALUE;
            for (int i = 0; i < matched.length; i++) {
                if (matched[i] > 0) {
                    currentSets = Math.min(currentSets, current[i].amount() / matched[i]);
                }
            }
        }
        int amount = currentSets + 1;
        int[] assignment = findAssignment(ingredients, supplies, amount);
        if (useMaxItems) {
            int highest = supplies.stream().mapToInt(Supply::stackLimit).max().orElse(0);
            while (amount < highest) {
                final int attempt = (amount + highest + 1) / 2;
                final int[] candidate = findAssignment(ingredients, supplies, attempt);
                if (candidate == null) {
                    highest = attempt - 1;
                } else {
                    amount = attempt;
                    assignment = candidate;
                }
            }
        }
        if (assignment == null) {
            return false;
        }

        final boolean shaped = recipe.width() != 0;
        final int width = shaped ? recipe.width() : gridWidth;
        final int offset = shaped ? (gridWidth - width) / 2 + (gridWidth - recipe.height()) / 2 * gridWidth : 0;
        int ingredient = 0;
        for (int i = 0; i < recipe.inputs().size(); i++) {
            if (recipe.inputs().get(i).empty()) {
                continue;
            }
            final Supply supply = supplies.get(assignment[ingredient]);
            final InventoryClick.Slot destination = grid[offset + i / width * gridWidth + i % width];
            int remaining = amount * ingredients.get(ingredient++).count();
            for (InventoryClick.Slot source : supply.slots) {
                final int count = Math.min(InventoryClick.amount(plan.item(source)), remaining);
                if (count > 0 && !plan.transfer(source, destination, count)) {
                    return false;
                }
                remaining -= count;
                if (remaining == 0) {
                    break;
                }
            }
        }
        return true;
    }

    private static List<Supply> collectSupplies(final InventoryClick.Plan plan, final InventoryClick.Slot[] player, final ItemRewriter rewriter) {
        final List<Supply> supplies = new ArrayList<>();
        for (InventoryClick.Slot slot : player) {
            final BedrockItem item = plan.item(slot);
            if (item.isEmpty()) {
                continue;
            }
            Supply supply = supplies.stream().filter(candidate -> InventoryClick.canStack(candidate.item, item)).findFirst().orElse(null);
            if (supply == null) {
                supply = new Supply(item, rewriter.maxStackSize(item));
                supplies.add(supply);
            }
            supply.slots.add(slot);
            supply.count += item.amount();
        }
        return supplies;
    }

    private static int[] findAssignment(final List<CraftingRecipes.Ingredient> ingredients, final List<Supply> supplies, final int amount) {
        final int[] assignment = new int[ingredients.size()];
        Arrays.fill(assignment, -1);
        final int units = amount * ingredients.get(0).count();
        if (ingredients.stream().anyMatch(ingredient -> ingredient.count() != ingredients.get(0).count())) {
            final int[] remaining = supplies.stream().mapToInt(supply -> supply.count).toArray();
            final int[] required = ingredients.stream().mapToInt(input -> input.count() * amount).toArray();
            final int[] order = IntStream.range(0, required.length).boxed().sorted(Comparator.comparingInt((Integer i) -> required[i]).reversed())
                .mapToInt(Integer::intValue).toArray();
            return assignCounts(0, order, ingredients, supplies, required, remaining, assignment) ? assignment : null;
        }

        final int[] capacity = supplies.stream().mapToInt(supply -> units <= supply.stackLimit ? supply.count / units : 0).toArray();
        for (int i = 0; i < ingredients.size(); i++) {
            if (!assign(i, ingredients, supplies, capacity, assignment, new boolean[supplies.size()])) {
                return null;
            }
        }
        return assignment;
    }

    private static boolean assignCounts(final int index, final int[] order, final List<CraftingRecipes.Ingredient> ingredients, final List<Supply> supplies,
                                        final int[] required, final int[] remaining, final int[] assignment) {
        if (index == order.length) {
            return true;
        }
        final int ingredient = order[index];
        final int count = required[ingredient];
        for (int i = 0; i < supplies.size(); i++) {
            final Supply supply = supplies.get(i);
            if (count > remaining[i] || count > supply.stackLimit || !ingredients.get(ingredient).accepts(supply.item)) {
                continue;
            }
            remaining[i] -= count;
            assignment[ingredient] = i;
            if (assignCounts(index + 1, order, ingredients, supplies, required, remaining, assignment)) {
                return true;
            }
            remaining[i] += count;
        }
        return false;
    }

    // Reassign earlier ingredients when they can use an alternative that a later ingredient cannot.
    private static boolean assign(final int ingredient, final List<CraftingRecipes.Ingredient> ingredients, final List<Supply> supplies,
                                  final int[] capacity, final int[] assignment, final boolean[] visited) {
        for (int i = 0; i < supplies.size(); i++) {
            if (visited[i] || capacity[i] == 0 || !ingredients.get(ingredient).accepts(supplies.get(i).item)) {
                continue;
            }
            visited[i] = true;
            int used = 0;
            for (int assigned : assignment) {
                if (assigned == i) {
                    used++;
                }
            }
            if (used < capacity[i]) {
                assignment[ingredient] = i;
                return true;
            }
            for (int j = 0; j < assignment.length; j++) {
                if (assignment[j] == i && assign(j, ingredients, supplies, capacity, assignment, visited)) {
                    assignment[ingredient] = i;
                    return true;
                }
            }
        }
        return false;
    }

    private static final class Supply {

        private final BedrockItem item;
        private final int stackLimit;
        private final List<InventoryClick.Slot> slots = new ArrayList<>();
        private int count;

        private Supply(final BedrockItem item, final int stackLimit) {
            this.item = item;
            this.stackLimit = stackLimit;
        }

        private int stackLimit() {
            return this.stackLimit;
        }

    }

}
