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
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import com.viaversion.viaversion.libs.mcstructs.text.components.TranslationComponent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;

public final class FurnaceContainer extends MenuContainer {

    public static final int INGREDIENT_SLOT = 0;
    public static final int RESULT_SLOT = 2;

    public FurnaceContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position) {
        super(user, containerId, type, title != null ? title : new TranslationComponent("container." + recipeStation(type)), position, 3,
            recipeStation(type));
    }

    public String recipeStation() {
        return recipeStation(this.type());
    }

    public int cookingDuration() {
        return this.type() == ContainerType.FURNACE ? 200 : 100;
    }

    public ContainerEnumName stackContainer(final int slot) {
        return switch (slot) {
            case INGREDIENT_SLOT -> switch (this.type()) {
                case BLAST_FURNACE -> ContainerEnumName.BlastFurnaceIngredientContainer;
                case SMOKER -> ContainerEnumName.SmokerIngredientContainer;
                default -> ContainerEnumName.FurnaceIngredientContainer;
            };
            case 1 -> ContainerEnumName.FurnaceFuelContainer;
            case RESULT_SLOT -> ContainerEnumName.FurnaceResultContainer;
            default -> throw new IllegalArgumentException("Invalid furnace slot " + slot);
        };
    }

    private static String recipeStation(final ContainerType type) {
        return switch (type) {
            case FURNACE -> "furnace";
            case BLAST_FURNACE -> "blast_furnace";
            case SMOKER -> "smoker";
            default -> throw new IllegalArgumentException("Invalid furnace container type " + type);
        };
    }

}
