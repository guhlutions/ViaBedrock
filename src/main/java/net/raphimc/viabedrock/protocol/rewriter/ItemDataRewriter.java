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
package net.raphimc.viabedrock.protocol.rewriter;

import com.viaversion.nbt.tag.*;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.data.StructuredData;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantments;
import com.viaversion.viaversion.api.minecraft.item.data.FireworkExplosion;
import com.viaversion.viaversion.api.minecraft.item.data.PotionContents;
import com.viaversion.viaversion.api.minecraft.item.data.PotionEffect;
import com.viaversion.viaversion.api.minecraft.item.data.SuspiciousStewEffect;
import com.viaversion.viaversion.protocols.v1_20_3to1_20_5.data.Potions1_20_5;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.util.RegistryUtil;
import net.raphimc.viabedrock.api.util.TextUtil;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.DyeColor;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Enchant_Type;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.MapTracker;

import java.util.Arrays;
import java.util.logging.Level;

public final class ItemDataRewriter {

    // Bedrock item auxiliary values in registry order, with durations in ticks.
    private static final StewEffect[] STEW_EFFECTS = {
        new StewEffect("minecraft:night_vision", 100),
        new StewEffect("minecraft:jump_boost", 100),
        new StewEffect("minecraft:weakness", 140),
        new StewEffect("minecraft:blindness", 140),
        new StewEffect("minecraft:poison", 220),
        new StewEffect("minecraft:saturation", 6),
        new StewEffect("minecraft:saturation", 6),
        new StewEffect("minecraft:fire_resistance", 60),
        new StewEffect("minecraft:regeneration", 140),
        new StewEffect("minecraft:wither", 140),
        new StewEffect("minecraft:night_vision", 100),
        new StewEffect("minecraft:blindness", 140),
        new StewEffect("minecraft:nausea", 140)
    };

    static boolean hasMetadataComponent(final String identifier, final int metadata) {
        return switch (identifier) {
            case "minecraft:suspicious_stew" -> metadata >= 0 && metadata < STEW_EFFECTS.length;
            case "minecraft:firework_star" -> DyeColor.getByBedrockId(metadata) != null;
            default -> false;
        };
    }

    static void applyMappedPotion(final StructuredDataContainer data, final CompoundTag tag) {
        if (tag == null || !(tag.get("Potion") instanceof StringTag potion)) {
            return;
        }
        final int potionId = Potions1_20_5.keyToId(potion.getValue());
        if (potionId >= 0) {
            data.set(StructuredDataKey.POTION_CONTENTS1_21_2, new PotionContents(potionId, null, new PotionEffect[0]));
        } else if (potion.getValue().equals("minecraft:freezing") || potion.getValue().equals("minecraft:long_freezing")) {
            // Java 26.3 has no Freezing effect registry entry. The Bedrock server applies the effect.
            data.set(StructuredDataKey.POTION_CONTENTS1_21_2, new PotionContents(null, 0x98DFF4, new PotionEffect[0], potion.getValue()));
            if (potion.getValue().equals("minecraft:long_freezing")) {
                data.set(StructuredDataKey.LORE, new Tag[]{TextUtil.stringToNbt("§7Extended")});
            }
        }
    }

    // BedrockTag can be null
    public static void handleItem(final UserConnection user, final BedrockItem bedrockItem, final String identifier, final CompoundTag bedrockTag, final Item javaItem) {
        final int metadata = Short.toUnsignedInt(bedrockItem.data());
        if (identifier.equals("minecraft:suspicious_stew") && hasMetadataComponent(identifier, metadata)) {
            final StewEffect effect = STEW_EFFECTS[metadata];
            final int effectId = BedrockProtocol.MAPPINGS.getJavaEffects().get(effect.identifier());
            javaItem.dataContainer().set(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffect[]{new SuspiciousStewEffect(effectId, effect.duration())});
        } else if (identifier.equals("minecraft:firework_star")) {
            final CompoundTag explosion = bedrockTag != null ? bedrockTag.getCompoundTag("FireworksItem") : null;
            final DyeColor defaultColor = DyeColor.getByBedrockId(metadata);
            if (explosion != null || defaultColor != null) {
                javaItem.dataContainer().set(StructuredDataKey.FIREWORK_EXPLOSION, rewriteFireworkExplosion(explosion, defaultColor));
            }
        }

        if (bedrockTag != null) {

            if (bedrockTag.get("Trim") instanceof CompoundTag trim) {
                ArmorTrimRewriter.rewrite(user, trim, javaItem);
            }

            if (bedrockTag.get("Damage") instanceof NumberTag durability) {
                javaItem.dataContainer().set(StructuredDataKey.DAMAGE, durability.asInt());
            }

            if (bedrockTag.get("map_uuid") instanceof NumberTag uuidTag) {
                javaItem.dataContainer().set(StructuredDataKey.MAP_ID, user.get(MapTracker.class).getJavaId(uuidTag.asLong()));
            }

            if (bedrockTag.get("ench") instanceof ListTag<?> enchantments) {

                final StructuredData<Enchantments> enchantmentsData = javaItem.dataContainer().getData(StructuredDataKey.ENCHANTMENTS1_21_5);
                final Enchantments javaEnchantments;
                if (enchantmentsData == null || enchantmentsData.isEmpty()) {
                    javaEnchantments = new Enchantments(true);
                } else {
                    javaEnchantments = enchantmentsData.value();
                }

                //TODO: Empty list gives an enchantment glint, but no entries in lore
                for (Tag enchantment : enchantments) {
                    if (enchantment instanceof CompoundTag compoundTag) {
                        //id and lvl must be a short. Else bedrock defaults to protection (id 0) and lvl 0 (TODO: implement the fallback)
                        if (compoundTag.get("id") instanceof ShortTag idTag && compoundTag.get("lvl") instanceof ShortTag levelTag) {
                            final Enchant_Type bedrockId = Enchant_Type.getByValue(idTag.asInt());
                            final int level = levelTag.asInt();

                            if (bedrockId == null) {
                                ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Unknown enchantment with id " + idTag.asInt() + " and level " + level);
                                continue;
                            }

                            final String javaEnchantmentId = BedrockProtocol.MAPPINGS.getBedrockToJavaEnchantments().get(bedrockId);

                            //Update the java item with the enchantment
                            if (javaEnchantmentId != null) {
                                final CompoundTag enchantmentsRegistry = (CompoundTag) BedrockProtocol.MAPPINGS.getJavaRegistries().get("minecraft:enchantment");
                                final CompoundTag enchantmentEntry = (CompoundTag) enchantmentsRegistry.get(javaEnchantmentId);
                                if (enchantmentEntry == null) {
                                    ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Enchantment entry is null for enchantment " + javaEnchantmentId);
                                } else {
                                    final int javaId = RegistryUtil.getRegistryIndex(enchantmentsRegistry, enchantmentEntry);
                                    javaEnchantments.add(javaId, level);
                                }
                            } else {
                                ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Unknown enchantment with id " + bedrockId + " and level " + level);
                            }
                        }
                    }
                }

                javaItem.dataContainer().set(StructuredDataKey.ENCHANTMENTS1_21_5, javaEnchantments);
            }

        }
    }

    private static FireworkExplosion rewriteFireworkExplosion(final CompoundTag explosion, final DyeColor defaultColor) {
        final int[] defaultColors = defaultColor == null ? new int[0] : new int[]{defaultColor.fireworkColor()};
        if (explosion == null) {
            return new FireworkExplosion(0, defaultColors, new int[0], false, false);
        }
        final int shape = Byte.toUnsignedInt(explosion.getByte("FireworkType", (byte) 0));
        return new FireworkExplosion(shape < FireworkExplosion.SHAPES.length ? shape : 0,
            rewriteFireworkColors(explosion.getByteArrayTag("FireworkColor"), defaultColors),
            rewriteFireworkColors(explosion.getByteArrayTag("FireworkFade"), new int[0]),
            explosion.getBoolean("FireworkTrail", false), explosion.getBoolean("FireworkFlicker", false));
    }

    private static int[] rewriteFireworkColors(final ByteArrayTag colors, final int[] fallback) {
        if (colors == null) {
            return fallback;
        }
        final byte[] value = colors.getValue();
        final int[] rewritten = new int[value.length];
        int size = 0;
        for (byte color : value) {
            final DyeColor dye = DyeColor.getByBedrockId(color);
            if (dye != null) {
                rewritten[size++] = dye.fireworkColor();
            }
        }
        return size == value.length ? rewritten : Arrays.copyOf(rewritten, size);
    }

    private ItemDataRewriter() {
    }

    private record StewEffect(String identifier, int duration) {
    }

}
