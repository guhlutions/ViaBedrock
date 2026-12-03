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
import com.viaversion.viaversion.libs.mcstructs.text.components.TranslationComponent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.Arrays;

public final class WorkbenchContainer extends StationContainer {

    private static final ContainerEnumName[] INPUTS = new ContainerEnumName[9];

    static {
        Arrays.fill(INPUTS, ContainerEnumName.CraftingInputContainer);
    }

    public WorkbenchContainer(final UserConnection user, final byte containerId, final BlockPosition position) {
        super(user, containerId, ContainerType.WORKBENCH, new TranslationComponent("container.crafting"), position, 32, 1, 0, INPUTS, "minecraft:crafting_table");
    }

    @Override
    public Result result(final BedrockItem[] inputs) {
        return this.user.get(InventoryTracker.class).getCraftingRecipes().match(inputs);
    }

}
