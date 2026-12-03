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

import java.util.List;

public final class SmithingContainer extends StationContainer {

    private static final Layout LAYOUT = new Layout(List.of(53, 51, 52), 0, 3,
        List.of(ContainerEnumName.SmithingTableTemplateContainer, ContainerEnumName.SmithingTableInputContainer,
            ContainerEnumName.SmithingTableMaterialContainer));

    public SmithingContainer(final UserConnection user, final byte containerId, final BlockPosition position) {
        super(user, containerId, ContainerType.SMITHING_TABLE, new TranslationComponent("container.upgrade"), position, LAYOUT, "minecraft:smithing_table");
    }

    @Override
    public Result result(final BedrockItem[] inputs) {
        return this.user.get(InventoryTracker.class).getCraftingRecipes().matchSmithing(inputs);
    }

}
