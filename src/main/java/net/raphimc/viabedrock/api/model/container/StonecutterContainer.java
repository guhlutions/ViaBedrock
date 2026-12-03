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
package net.raphimc.viabedrock.api.model.container;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.mcstructs.text.components.TranslationComponent;
import com.viaversion.viaversion.protocols.v26_2to26_3.packet.ClientboundPackets26_3;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeBook;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.List;

public final class StonecutterContainer extends StationContainer {

    private static final Layout LAYOUT = new Layout(3, 0, 1, List.of(ContainerEnumName.StonecutterInputContainer));

    private CraftingRecipeBook.StonecutterChoice selectedRecipe;
    private BedrockItem selectedInput = BedrockItem.empty();

    public StonecutterContainer(final UserConnection user, final byte containerId, final BlockPosition position) {
        super(user, containerId, ContainerType.STONECUTTER, new TranslationComponent("container.stonecutter"), position, LAYOUT,
            "minecraft:stonecutter_block", "minecraft:stonecutter");
    }

    public void selectJavaRecipe(final int button) {
        final BedrockItem input = this.hud().getItem(LAYOUT.hudSlot(0));
        final List<CraftingRecipeBook.StonecutterChoice> choices = this.recipeChoices(input);
        if (button < 0 || button >= choices.size() || !choices.get(button).acceptsInput()) {
            this.clearSelection();
            return;
        }

        // Multiple Bedrock variants may translate to the same Java item and appear in the Java list.
        int bedrockIndex = -1;
        for (int i = 0; i <= button; i++) {
            if (choices.get(i).acceptsInput()) {
                bedrockIndex++;
            }
        }
        final PacketWrapper select = PacketWrapper.create(ServerboundBedrockPackets.STONECUTTER_SET_RECIPE, this.user);
        select.write(Types.BYTE, this.containerId());
        select.write(BedrockTypes.VAR_INT, bedrockIndex);
        select.sendToServer(BedrockProtocol.class);
        this.setSelection(input, choices.get(button), button);
    }

    public void selectBedrockRecipe(final int recipeIndex) {
        final BedrockItem input = this.hud().getItem(LAYOUT.hudSlot(0));
        final List<CraftingRecipeBook.StonecutterChoice> choices = this.recipeChoices(input);
        int bedrockIndex = 0;
        for (int javaIndex = 0; javaIndex < choices.size(); javaIndex++) {
            final CraftingRecipeBook.StonecutterChoice choice = choices.get(javaIndex);
            if (choice.acceptsInput() && bedrockIndex++ == recipeIndex) {
                this.setSelection(input, choice, javaIndex);
                return;
            }
        }
        this.clearSelection();
    }

    private List<CraftingRecipeBook.StonecutterChoice> recipeChoices(final BedrockItem input) {
        return input.isEmpty() ? List.of() : this.user.get(InventoryTracker.class).getRecipeBook().stonecutterChoices(input);
    }

    private void clearSelection() {
        this.setSelection(BedrockItem.empty(), null, -1);
    }

    private void setSelection(final BedrockItem input, final CraftingRecipeBook.StonecutterChoice choice, final int javaIndex) {
        this.selectedInput = input.copy();
        this.selectedRecipe = choice;
        PacketFactory.sendJavaContainerSetContent(this.user, this);
        final PacketWrapper selection = PacketWrapper.create(ClientboundPackets26_3.CONTAINER_SET_DATA, this.user);
        selection.write(Types.VAR_INT, Byte.toUnsignedInt(this.javaContainerId()));
        selection.write(Types.SHORT, (short) 0);
        selection.write(Types.SHORT, (short) javaIndex);
        selection.send(BedrockProtocol.class);
    }

    @Override
    public Result result(final BedrockItem[] inputs) {
        final BedrockItem input = inputs[0];
        if (input.isEmpty() || input.isDifferent(this.selectedInput)) {
            this.selectedRecipe = null;
        }
        if (this.selectedRecipe == null) {
            return null;
        }
        for (CraftingRecipeBook.StonecutterChoice choice : this.recipeChoices(input)) {
            if (choice.networkId() == this.selectedRecipe.networkId() && choice.acceptsInput()) {
                return new Result(choice.networkId(), new int[]{1}, List.of(choice.result().copy()), true);
            }
        }
        return null;
    }

}
