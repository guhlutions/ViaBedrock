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
import net.raphimc.viabedrock.protocol.data.enums.java.RecipeBookCategory;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

public final class CraftingRecipeBook {

    private static final int CRAFTING_SHAPELESS = 0;
    private static final int CRAFTING_SHAPED = 1;
    private static final int COOKING = 2;
    private static final int SMITHING = 4;
    private static final int EMPTY_SLOT = 0;
    private static final int ANY_FUEL_SLOT = 1;
    private static final int ITEM_SLOT = 4;
    private static final int ITEM_STACK_SLOT = 5;
    private static final int COMPOSITE_SLOT = 10;

    private final UserConnection user;
    private final CraftingRecipes craftingRecipes;
    private final Set<String> unlocked = new HashSet<>();
    private Map<Integer, Display> translated = Map.of();
    private Map<Integer, Display> displayed = Map.of();
    private List<Display> stonecutting = List.of();
    private boolean sentRecipeProperties;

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
        final GameRulesStorage gameRules = this.user.get(GameRulesStorage.class);
        if (gameRules == null) {
            return;
        }
        final boolean showAll = !gameRules.<Boolean>getGameRule("recipesUnlock");
        final Map<Integer, Display> visible = new LinkedHashMap<>();
        final List<Display> additions = new ArrayList<>();
        for (Display display : this.translated.values()) {
            final CraftingRecipes.Recipe recipe = display.recipe();
            if (display.category() == RecipeBookCategory.STONECUTTER || !showAll && !recipe.alwaysUnlocked() && !this.unlocked.contains(recipe.identifier())) {
                continue;
            }
            visible.put(recipe.networkId(), display);
            if (this.displayed.get(recipe.networkId()) != display) {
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
                add.write(Types.VAR_INT, display.category().ordinal());
                add.write(Types.BOOLEAN, true); // crafting requirements are present
                add.write(Types.VAR_INT, display.recipe().inputs().stream().filter(input -> !input.empty()).mapToInt(CraftingRecipes.Ingredient::count).sum());
                for (int i = 0; i < display.ingredients().size(); i++) {
                    if (display.ingredients().get(i).length > 0) {
                        final HolderSet alternatives = HolderSet.of(display.ingredients().get(i));
                        for (int count = 0; count < display.recipe().inputs().get(i).count(); count++) {
                            add.write(Types.HOLDER_SET, alternatives);
                        }
                    }
                }
                add.write(Types.BYTE, flags);
            }
            add.write(Types.BOOLEAN, false); // merge into the existing book
            add.send(BedrockProtocol.class);
        }
        this.displayed = visible;
    }

    public void updateRecipes() {
        final ItemRewriter rewriter = this.user.get(ItemRewriter.class);
        final Map<Integer, Display> translated = new LinkedHashMap<>();
        for (CraftingRecipes.Recipe recipe : this.craftingRecipes.recipes()) {
            final Display previous = this.translated.get(recipe.networkId());
            final Display display = previous != null && previous.recipe() == recipe ? previous : createDisplay(recipe, rewriter);
            if (display != null) {
                translated.put(recipe.networkId(), display);
            }
        }
        this.translated = translated;
        this.sendRecipeProperties();
        this.synchronize(false);
    }

    private void sendRecipeProperties() {
        final Map<String, Set<Integer>> properties = new LinkedHashMap<>();
        final List<Display> stonecutting = new ArrayList<>();
        for (Display display : this.translated.values()) {
            if (display.recipe().isCooking()) {
                final String station = display.recipe().station().equals("soul_campfire") ? "campfire" : display.recipe().station();
                addProperty(properties, station + "_input", display.ingredients().get(0));
            } else if (display.category() == RecipeBookCategory.SMITHING) {
                addProperty(properties, "smithing_template", display.ingredients().get(0));
                addProperty(properties, "smithing_base", display.ingredients().get(1));
                addProperty(properties, "smithing_addition", display.ingredients().get(2));
            } else if (display.category() == RecipeBookCategory.STONECUTTER) {
                stonecutting.add(display);
            }
        }
        this.stonecutting = List.copyOf(stonecutting);
        if (this.sentRecipeProperties || !properties.isEmpty() || !stonecutting.isEmpty()) {
            final PacketWrapper update = PacketWrapper.create(ClientboundPackets26_3.UPDATE_RECIPES, this.user);
            update.write(Types.VAR_INT, properties.size());
            for (Map.Entry<String, Set<Integer>> property : properties.entrySet()) {
                update.write(Types.STRING, Key.namespaced(property.getKey()));
                update.write(Types.VAR_INT_ARRAY_PRIMITIVE, property.getValue().stream().mapToInt(Integer::intValue).toArray());
            }
            update.write(Types.VAR_INT, stonecutting.size());
            for (Display display : stonecutting) {
                update.write(Types.HOLDER_SET, HolderSet.of(display.ingredients().get(0)));
                writeResult(update, display);
            }
            update.send(BedrockProtocol.class);
            this.sentRecipeProperties = true;
        }
    }

    private static void addProperty(final Map<String, Set<Integer>> properties, final String name, final int[] ids) {
        final Set<Integer> values = properties.computeIfAbsent(name, ignored -> new TreeSet<>());
        for (int id : ids) {
            values.add(id);
        }
    }

    public List<StonecutterChoice> stonecutterChoices(final BedrockItem input) {
        if (input.isEmpty() || this.stonecutting.isEmpty()) {
            return List.of();
        }
        final int javaId = this.user.get(ItemRewriter.class).javaItem(input.copy()).identifier();
        return this.stonecutting.stream()
            .filter(display -> Arrays.binarySearch(display.ingredients().get(0), javaId) >= 0)
            .map(display -> new StonecutterChoice(display.recipe().networkId(), display.recipe().outputs().get(0).copy(), display.recipe().inputs().get(0).matches(input)))
            .toList();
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
        if (!recipe.isCrafting() && !recipe.isCooking() && !recipe.station().equals("stonecutter") && !recipe.station().equals("smithing_table")) {
            return null;
        }
        if ((recipe.isCooking() || recipe.station().equals("stonecutter")) && recipe.inputs().size() != 1) {
            return null;
        }
        final List<int[]> ingredients = new ArrayList<>();
        final List<List<Item>> ingredientPreviews = new ArrayList<>();
        for (CraftingRecipes.Ingredient input : recipe.inputs()) {
            if (input.empty()) {
                ingredients.add(new int[0]);
                ingredientPreviews.add(List.of());
                continue;
            }
            if (input.count() < 1 || input.count() > 99) {
                return null;
            }
            final List<Item> alternatives = input.items().stream().sorted(Comparator.comparingInt(CraftingRecipes.IngredientItem::id).thenComparingInt(CraftingRecipes.IngredientItem::data))
                .map(item -> rewriter.javaItem(new BedrockItem(item.id(), item.displayData(), (byte) input.count())))
                .filter(item -> !item.isEmpty()).distinct().toList();
            if (alternatives.isEmpty()) {
                return null;
            }
            ingredients.add(alternatives.stream().mapToInt(Item::identifier).distinct().sorted().toArray());
            final boolean needsStack = input.count() != 1 || alternatives.stream().anyMatch(item -> !item.dataContainer().isEmpty());
            ingredientPreviews.add(needsStack ? alternatives : List.of());
        }
        final List<Item> results = recipe.outputs().stream().map(item -> rewriter.javaItem(item.copy())).filter(item -> !item.isEmpty()).toList();
        if (results.isEmpty() && !recipe.station().equals("smithing_table")) {
            return null;
        }
        final RecipeBookCategory category;
        if (recipe.isCrafting()) {
            category = RecipeBookCategory.forCraftingItem(results.get(0).identifier());
        } else if (recipe.isCooking()) {
            category = RecipeBookCategory.forCookingItem(recipe.station(), results.get(0).identifier());
        } else {
            category = recipe.station().equals("stonecutter") ? RecipeBookCategory.STONECUTTER : RecipeBookCategory.SMITHING;
        }
        return new Display(recipe, ingredients, ingredientPreviews, results, category);
    }

    private static void writeDisplay(final PacketWrapper packet, final Display display) {
        final CraftingRecipes.Recipe recipe = display.recipe();
        if (recipe.isCooking()) {
            packet.write(Types.VAR_INT, COOKING);
            writeIngredient(packet, display, 0);
            packet.write(Types.VAR_INT, ANY_FUEL_SLOT);
            writeResult(packet, display);
            writeItemSlot(packet, BedrockProtocol.MAPPINGS.getJavaItems().get(Key.namespaced(recipe.station())));
            packet.write(Types.VAR_INT, switch (recipe.station()) {
                case "blast_furnace", "smoker" -> 100;
                case "campfire", "soul_campfire" -> 600;
                default -> 200;
            });
            packet.write(Types.FLOAT, 0F); // Bedrock awards the experience itself.
            return;
        }
        if (display.category() == RecipeBookCategory.SMITHING) {
            packet.write(Types.VAR_INT, SMITHING);
            writeIngredient(packet, display, 0);
            writeIngredient(packet, display, 1);
            writeIngredient(packet, display, 2);
            writeResult(packet, display);
            writeItemSlot(packet, BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:smithing_table"));
            return;
        }
        final boolean shaped = recipe.width() != 0;
        packet.write(Types.VAR_INT, shaped ? CRAFTING_SHAPED : CRAFTING_SHAPELESS);
        if (shaped) {
            packet.write(Types.VAR_INT, recipe.width());
            packet.write(Types.VAR_INT, recipe.height());
        }
        packet.write(Types.VAR_INT, display.ingredients().size());
        for (int i = 0; i < display.ingredients().size(); i++) {
            writeIngredient(packet, display, i);
        }
        writeResult(packet, display);
        writeItemSlot(packet, BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:crafting_table"));
    }

    private static void writeIngredient(final PacketWrapper packet, final Display display, final int index) {
        final int[] ingredient = display.ingredients().get(index);
        if (ingredient.length == 0) {
            packet.write(Types.VAR_INT, EMPTY_SLOT);
            return;
        }
        final List<Item> previews = display.ingredientPreviews().get(index);
        if (previews.isEmpty()) {
            writeCompositeHeader(packet, ingredient.length);
            for (int id : ingredient) {
                writeItemSlot(packet, id);
            }
        } else {
            writeStacks(packet, previews);
        }
    }

    private static void writeResult(final PacketWrapper packet, final Display display) {
        if (display.results().isEmpty()) {
            writeIngredient(packet, display, 1); // The smithing base is also the trim result item type.
            return;
        }
        writeStacks(packet, display.results());
    }

    private static void writeStacks(final PacketWrapper packet, final List<Item> items) {
        writeCompositeHeader(packet, items.size());
        for (Item item : items) {
            packet.write(Types.VAR_INT, ITEM_STACK_SLOT);
            packet.write(VersionedTypes.V26_3.itemTemplate(), item);
        }
    }

    private static void writeCompositeHeader(final PacketWrapper packet, final int size) {
        if (size > 1) {
            packet.write(Types.VAR_INT, COMPOSITE_SLOT);
            packet.write(Types.VAR_INT, size);
        }
    }

    private static void writeItemSlot(final PacketWrapper packet, final int id) {
        packet.write(Types.VAR_INT, ITEM_SLOT);
        packet.write(Types.VAR_INT, id);
    }

    record Display(CraftingRecipes.Recipe recipe, List<int[]> ingredients, List<List<Item>> ingredientPreviews, List<Item> results, RecipeBookCategory category) {
    }

    public record StonecutterChoice(int networkId, BedrockItem result, boolean acceptsInput) {
    }

}
