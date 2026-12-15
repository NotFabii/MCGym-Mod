package io.mcgym.mod.bot;

import io.mcgym.mod.policy.McGymKit;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.List;

/**
 * Equips exact MCTiers 1.21.11 PvP kits matching MCSim hotbar slot layouts 1:1.
 */
public final class KitLoadout {
    private KitLoadout() {}

    public static void equip(ServerPlayer player, McGymKit kit, boolean asDummy) {
        HolderLookup.RegistryLookup<Enchantment> ench =
            player.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);

        player.getInventory().clearContent();
        player.removeAllEffects();
        player.setHealth(player.getMaxHealth());
        player.setAbsorptionAmount(0.0f);
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(kit == McGymKit.SWORD || kit == McGymKit.AXE ? 5.0f : 14.4f);
        player.stopFallFlying();
        player.stopUsingItem();

        if (asDummy) {
            // Static Shield Dummy: Full Prot IV Netherite Armor + Sword + Offhand Shield
            equipNetheriteArmor(player, ench, false);
            player.getInventory().setItem(0, enchant(new ItemStack(Items.NETHERITE_SWORD), ench, Enchantments.SHARPNESS, 5));
            player.setItemSlot(EquipmentSlot.OFFHAND, unbreakable(new ItemStack(Items.SHIELD)));
            player.getInventory().setSelectedSlot(0);
            return;
        }

        switch (kit) {
            case SWORD -> {
                equipDiamondArmor(player, ench, false);
                player.getInventory().setItem(0, unbreakable(new ItemStack(Items.DIAMOND_SWORD)));
                player.getInventory().setSelectedSlot(0);
            }
            case AXE -> {
                equipDiamondArmor(player, ench, false);
                player.getInventory().setItem(0, unbreakable(new ItemStack(Items.DIAMOND_SWORD)));
                player.getInventory().setItem(1, unbreakable(new ItemStack(Items.DIAMOND_AXE)));
                player.getInventory().setItem(2, unbreakable(new ItemStack(Items.CROSSBOW)));
                player.getInventory().setItem(3, unbreakable(new ItemStack(Items.BOW)));
                player.getInventory().setItem(9, new ItemStack(Items.ARROW, 6));
                player.setItemSlot(EquipmentSlot.OFFHAND, unbreakable(new ItemStack(Items.SHIELD)));
                player.getInventory().setSelectedSlot(0);
            }
            case DIAPOT -> {
                equipDiamondArmor(player, ench, true);
                ItemStack sword = unbreakable(new ItemStack(Items.DIAMOND_SWORD));
                enchant(sword, ench, Enchantments.SHARPNESS, 5);
                player.getInventory().setItem(0, sword);
                player.getInventory().setItem(1, splashPotion(Potions.STRONG_HEALING));
                player.getInventory().setItem(2, splashPotion(Potions.STRONG_SWIFTNESS));
                player.getInventory().setItem(3, splashPotion(Potions.STRONG_STRENGTH));
                player.getInventory().setItem(4, new ItemStack(Items.GOLDEN_CARROT, 64));
                // Fill remaining inventory with 27 Splash Heal II + 2 Speed II + 2 Strength II (MCTiers exact counts!)
                int slot = 9;
                for (int i = 0; i < 2; i++) player.getInventory().setItem(slot++, splashPotion(Potions.STRONG_SWIFTNESS));
                for (int i = 0; i < 2; i++) player.getInventory().setItem(slot++, splashPotion(Potions.STRONG_STRENGTH));
                for (int i = 0; i < 27 && slot < 36; i++) player.getInventory().setItem(slot++, splashPotion(Potions.STRONG_HEALING));
                player.getInventory().setSelectedSlot(0);
            }
            case MACE -> {
                equipNetheriteArmor(player, ench, true); // Starts wearing Elytra!
                ItemStack sword = enchant(unbreakable(new ItemStack(Items.NETHERITE_SWORD)), ench, Enchantments.SHARPNESS, 5);
                ItemStack axe = enchant(unbreakable(new ItemStack(Items.NETHERITE_AXE)), ench, Enchantments.SHARPNESS, 5);
                ItemStack densityMace = unbreakable(new ItemStack(Items.MACE));
                enchant(densityMace, ench, Enchantments.DENSITY, 5);
                enchant(densityMace, ench, Enchantments.WIND_BURST, 1);
                ItemStack breachMace = unbreakable(new ItemStack(Items.MACE));
                enchant(breachMace, ench, Enchantments.BREACH, 4);
                ItemStack chest = enchant(unbreakable(new ItemStack(Items.NETHERITE_CHESTPLATE)), ench, Enchantments.PROTECTION, 4);

                player.getInventory().setItem(0, sword);
                player.getInventory().setItem(1, axe);
                player.getInventory().setItem(2, densityMace);
                player.getInventory().setItem(3, breachMace);
                player.getInventory().setItem(4, new ItemStack(Items.WIND_CHARGE, 64));
                player.getInventory().setItem(5, new ItemStack(Items.ENDER_PEARL, 16));
                player.getInventory().setItem(6, new ItemStack(Items.GOLDEN_APPLE, 16));
                player.getInventory().setItem(7, chest);
                player.getInventory().setItem(8, unbreakable(new ItemStack(Items.SHIELD)));
                player.getInventory().setItem(9, new ItemStack(Items.TOTEM_OF_UNDYING, 1));
                player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.TOTEM_OF_UNDYING, 1));
                player.getInventory().setSelectedSlot(0);
            }
            case STUN_SHOWCASE -> {
                equipNetheriteArmor(player, ench, true); // Starts wearing Elytra!
                ItemStack sword = enchant(unbreakable(new ItemStack(Items.NETHERITE_SWORD)), ench, Enchantments.SHARPNESS, 5);
                ItemStack axe = enchant(unbreakable(new ItemStack(Items.NETHERITE_AXE)), ench, Enchantments.SHARPNESS, 5);
                ItemStack wb2Mace = unbreakable(new ItemStack(Items.MACE));
                enchant(wb2Mace, ench, Enchantments.DENSITY, 5);
                enchant(wb2Mace, ench, Enchantments.WIND_BURST, 2); // Wind Burst II!
                ItemStack breachMace = unbreakable(new ItemStack(Items.MACE));
                enchant(breachMace, ench, Enchantments.BREACH, 4);
                ItemStack rockets = fireworkDuration3(64);
                ItemStack chest = enchant(unbreakable(new ItemStack(Items.NETHERITE_CHESTPLATE)), ench, Enchantments.PROTECTION, 4);

                player.getInventory().setItem(0, sword);
                player.getInventory().setItem(1, axe);
                player.getInventory().setItem(2, wb2Mace);
                player.getInventory().setItem(3, breachMace);
                player.getInventory().setItem(4, rockets);
                player.getInventory().setItem(7, chest);
                player.setItemSlot(EquipmentSlot.OFFHAND, unbreakable(new ItemStack(Items.SHIELD)));
                player.getInventory().setSelectedSlot(0);
            }
        }
    }

    public static ItemStack fireworkDuration3(int count) {
        ItemStack stack = new ItemStack(Items.FIREWORK_ROCKET, count);
        stack.set(DataComponents.FIREWORKS, new Fireworks(3, List.of()));
        return stack;
    }

    private static ItemStack splashPotion(Holder<Potion> potion) {
        return PotionContents.createItemStack(Items.SPLASH_POTION, potion);
    }

    private static void equipDiamondArmor(ServerPlayer player, HolderLookup.RegistryLookup<Enchantment> ench, boolean prot4) {
        ItemStack h = unbreakable(new ItemStack(Items.DIAMOND_HELMET));
        ItemStack c = unbreakable(new ItemStack(Items.DIAMOND_CHESTPLATE));
        ItemStack l = unbreakable(new ItemStack(Items.DIAMOND_LEGGINGS));
        ItemStack b = unbreakable(new ItemStack(Items.DIAMOND_BOOTS));
        if (prot4) {
            enchant(h, ench, Enchantments.PROTECTION, 4);
            enchant(c, ench, Enchantments.PROTECTION, 4);
            enchant(l, ench, Enchantments.PROTECTION, 4);
            enchant(b, ench, Enchantments.PROTECTION, 4);
        }
        player.setItemSlot(EquipmentSlot.HEAD, h);
        player.setItemSlot(EquipmentSlot.CHEST, c);
        player.setItemSlot(EquipmentSlot.LEGS, l);
        player.setItemSlot(EquipmentSlot.FEET, b);
    }

    private static void equipNetheriteArmor(ServerPlayer player, HolderLookup.RegistryLookup<Enchantment> ench, boolean startElytra) {
        ItemStack h = enchant(unbreakable(new ItemStack(Items.NETHERITE_HELMET)), ench, Enchantments.PROTECTION, 4);
        ItemStack c = startElytra
            ? unbreakable(new ItemStack(Items.ELYTRA))
            : enchant(unbreakable(new ItemStack(Items.NETHERITE_CHESTPLATE)), ench, Enchantments.PROTECTION, 4);
        ItemStack l = enchant(unbreakable(new ItemStack(Items.NETHERITE_LEGGINGS)), ench, Enchantments.PROTECTION, 4);
        ItemStack b = enchant(unbreakable(new ItemStack(Items.NETHERITE_BOOTS)), ench, Enchantments.PROTECTION, 4);
        enchant(b, ench, Enchantments.FEATHER_FALLING, 4);
        player.setItemSlot(EquipmentSlot.HEAD, h);
        player.setItemSlot(EquipmentSlot.CHEST, c);
        player.setItemSlot(EquipmentSlot.LEGS, l);
        player.setItemSlot(EquipmentSlot.FEET, b);
    }

    private static ItemStack enchant(ItemStack stack, HolderLookup.RegistryLookup<Enchantment> lookup, ResourceKey<Enchantment> key, int level) {
        lookup.get(key).ifPresent(holder -> stack.enchant(holder, level));
        return stack;
    }

    private static ItemStack unbreakable(ItemStack stack) {
        stack.set(DataComponents.UNBREAKABLE, net.minecraft.util.Unit.INSTANCE);
        return stack;
    }
}
