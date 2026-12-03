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

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.UnlockedRecipesPacketPayload_PacketType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class CraftingRecipeBook {

    private static final int CRAFTING_SHAPELESS = 0;
    private static final int CRAFTING_SHAPED = 1;
    private static final int CRAFTING_MISC = 3;
    private static final int EMPTY_SLOT = 0;
    private static final int ITEM_SLOT = 4;
    private static final int ITEM_STACK_SLOT = 5;
    private static final int COMPOSITE_SLOT = 10;

    private final UserConnection user;
    private final CraftingRecipes craftingRecipes;
    private final Set<String> unlocked = new HashSet<>();
    private Map<Integer, Display> displayed = new LinkedHashMap<>();

    CraftingRecipeBook(final UserConnection user, final CraftingRecipes craftingRecipes) {
        this.user = user;
        this.craftingRecipes = craftingRecipes;
    }

    public void update(final UnlockedRecipesPacketPayload_PacketType type, final String[] identifiers) {
        if (type == UnlockedRecipesPacketPayload_PacketType.Empty) {
            return;
        }
        if (type == UnlockedRecipesPacketPayload_PacketType.InitiallyUnlockedRecipes || type == UnlockedRecipesPacketPayload_PacketType.RemoveAllUnlockedRecipes) {
            this.unlocked.clear();
        }
        for (String identifier : identifiers) {
            switch (type) {
                case InitiallyUnlockedRecipes, NewlyUnlockedRecipes -> this.unlocked.add(Key.namespaced(identifier));
                case RemoveUnlockedRecipes -> this.unlocked.remove(Key.namespaced(identifier));
                default -> { }
            }
        }
        this.synchronize(type == UnlockedRecipesPacketPayload_PacketType.NewlyUnlockedRecipes);
    }

    public void synchronize(final boolean newlyUnlocked) {
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        final GameRulesStorage gameRules = this.user.get(GameRulesStorage.class);
        if (rewriter == null || gameRules == null) {
            return;
        }
        final boolean showAll = !gameRules.<Boolean>getGameRule("recipesUnlock");
        final Map<Integer, Display> visible = new LinkedHashMap<>();
        final List<Display> additions = new ArrayList<>();
        for (CraftingRecipes.Recipe recipe : this.craftingRecipes.recipes()) {
            if (!showAll && !this.unlocked.contains(recipe.identifier())) {
                continue;
            }
            final Display previous = this.displayed.get(recipe.networkId());
            if (previous != null && previous.recipe() == recipe) {
                visible.put(recipe.networkId(), previous);
                continue;
            }
            final Display display = createDisplay(recipe, rewriter);
            if (display != null) {
                visible.put(recipe.networkId(), display);
                additions.add(display);
            }
        }

        final int[] removals = this.displayed.keySet().stream().filter(id -> !visible.containsKey(id)).mapToInt(Integer::intValue).toArray();
        if (removals.length > 0) {
            final PacketWrapper remove = PacketWrapper.create(ClientboundPackets26_3.RECIPE_BOOK_REMOVE, this.user);
            remove.write(Types.VAR_INT_ARRAY_PRIMITIVE, removals);
            remove.send(BedrockProtocol.class);
        }
        if (!additions.isEmpty()) {
            final byte flags = newlyUnlocked ? (byte) (gameRules.<Boolean>getGameRule("showRecipeMessages") ? 3 : 2) : 0;
            final PacketWrapper add = PacketWrapper.create(ClientboundPackets26_3.RECIPE_BOOK_ADD, this.user);
            add.write(Types.VAR_INT, additions.size());
            for (Display display : additions) {
                add.write(Types.VAR_INT, display.recipe().networkId());
                writeDisplay(add, display);
                add.write(Types.OPTIONAL_VAR_INT, null); // recipe group
                add.write(Types.VAR_INT, CRAFTING_MISC);
                add.write(Types.BOOLEAN, true); // crafting requirements are present
                add.write(Types.VAR_INT, display.recipe().occupied());
                for (int[] ingredient : display.ingredients()) {
                    if (ingredient.length > 0) {
                        add.write(Types.HOLDER_SET, HolderSet.of(ingredient));
                    }
                }
                add.write(Types.BYTE, flags);
            }
            add.write(Types.BOOLEAN, false); // merge into the existing book
            add.send(BedrockProtocol.class);
        }
        this.displayed = visible;
    }

    Display display(final int id) {
        return this.displayed.get(id);
    }

    void showGhost(final int containerId, final Display display) {
        final PacketWrapper ghost = PacketWrapper.create(ClientboundPackets26_3.PLACE_GHOST_RECIPE, this.user);
        ghost.write(Types.VAR_INT, containerId);
        writeDisplay(ghost, display);
        ghost.send(BedrockProtocol.class);
    }

    private static Display createDisplay(final CraftingRecipes.Recipe recipe, final ItemRewriter rewriter) {
        final List<int[]> ingredients = new ArrayList<>();
        for (CraftingRecipes.Ingredient input : recipe.inputs()) {
            if (input.empty()) {
                ingredients.add(new int[0]);
                continue;
            }
            final int[] ids = input.ids().stream().mapToInt(id -> rewriter.javaItem(new BedrockItem(id, input.displayData(), (byte) 1)).identifier())
                .filter(id -> id > 0).distinct().sorted().toArray();
            // Java's crafting book requires one item per occupied slot.
            if (input.count() != 1 || ids.length == 0) {
                return null;
            }
            ingredients.add(ids);
        }
        final Item result = rewriter.javaItem(recipe.outputs().get(0).copy());
        return result.isEmpty() ? null : new Display(recipe, ingredients, result);
    }

    private static void writeDisplay(final PacketWrapper packet, final Display display) {
        final CraftingRecipes.Recipe recipe = display.recipe();
        final boolean shaped = recipe.width() != 0;
        packet.write(Types.VAR_INT, shaped ? CRAFTING_SHAPED : CRAFTING_SHAPELESS);
        if (shaped) {
            packet.write(Types.VAR_INT, recipe.width());
            packet.write(Types.VAR_INT, recipe.height());
        }
        packet.write(Types.VAR_INT, display.ingredients().size());
        for (int[] ingredient : display.ingredients()) {
            if (ingredient.length == 0) {
                packet.write(Types.VAR_INT, EMPTY_SLOT);
            } else {
                if (ingredient.length > 1) {
                    packet.write(Types.VAR_INT, COMPOSITE_SLOT);
                    packet.write(Types.VAR_INT, ingredient.length);
                }
                for (int itemId : ingredient) {
                    packet.write(Types.VAR_INT, ITEM_SLOT);
                    packet.write(Types.VAR_INT, itemId);
                }
            }
        }
        packet.write(Types.VAR_INT, ITEM_STACK_SLOT);
        packet.write(VersionedTypes.V26_3.itemTemplate(), display.result());
        packet.write(Types.VAR_INT, ITEM_SLOT);
        packet.write(Types.VAR_INT, BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:crafting_table"));
    }

    record Display(CraftingRecipes.Recipe recipe, List<int[]> ingredients, Item result) {
    }

}
