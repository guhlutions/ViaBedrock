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

import net.raphimc.viabedrock.api.model.container.FurnaceContainer;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

final class FurnacePlacement {

    private FurnacePlacement() {
    }

    static boolean place(final InventoryTracker inventory, final ItemRewriter rewriter, final FurnaceContainer furnace, final CraftingRecipes.Recipe recipe,
                         final boolean useMaxItems, final InventoryClick.Plan plan) {
        final InventoryClick.Slot[] player = InventoryClick.playerSlots(inventory, false);
        final InventoryClick.Slot input = InventoryClick.furnaceSlot(furnace, FurnaceContainer.INGREDIENT_SLOT);
        final CraftingRecipes.Ingredient ingredient = recipe.inputs().get(0);
        final BedrockItem current = plan.item(input);
        final boolean keepCurrent = ingredient.matches(current);
        final BedrockItem selected = keepCurrent ? current : selectIngredient(plan, player, rewriter, ingredient, useMaxItems);
        if (selected.isEmpty() || !keepCurrent && !plan.returnToInventory(input, player, rewriter, false)) {
            return false;
        }

        final int room = rewriter.maxStackSize(selected) - InventoryClick.amount(plan.item(input));
        int remaining = Math.min(room, useMaxItems ? room : ingredient.count());
        for (InventoryClick.Slot source : player) {
            final BedrockItem item = plan.item(source);
            if (item.isEmpty() || !InventoryClick.canStack(item, selected)) {
                continue;
            }
            final int count = Math.min(remaining, item.amount());
            if (count > 0 && !plan.transfer(source, input, count)) {
                return false;
            }
            remaining -= count;
            if (remaining <= 0) {
                break;
            }
        }
        return true;
    }

    private static BedrockItem selectIngredient(final InventoryClick.Plan plan, final InventoryClick.Slot[] player, final ItemRewriter rewriter,
                                                final CraftingRecipes.Ingredient ingredient, final boolean useMaxItems) {
        BedrockItem selected = BedrockItem.empty();
        int largest = 0;
        for (InventoryClick.Slot source : player) {
            final BedrockItem item = plan.item(source);
            if (!ingredient.matches(item)) {
                continue;
            }
            if (!useMaxItems) {
                return item;
            }
            final int limit = rewriter.maxStackSize(item);
            int amount = 0;
            for (InventoryClick.Slot similar : player) {
                final BedrockItem stack = plan.item(similar);
                if (!stack.isEmpty() && InventoryClick.canStack(item, stack)) {
                    amount += stack.amount();
                }
            }
            if (Math.min(amount, limit) > largest) {
                selected = item;
                largest = Math.min(amount, limit);
            }
        }
        return selected;
    }

}
