package com.example.spectatordeath;

import java.util.Optional;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.gamerules.GameRules;

public class SpectatorDeathMod implements ModInitializer {
    @Override
    public void onInitialize() {
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (!(entity instanceof ServerPlayer player)) {
                return true; // mob mati seperti biasa
            }

            if (!player.isSpectator()) {
                handleDeath(player);
            }
            revive(player);
            return false; // batalkan kematian, jadi layar respawn tidak muncul
        });
    }

    private void handleDeath(ServerPlayer player) {
        ServerLevel level = player.level();

        // Pesan kematian di chat
        if (level.getGameRules().get(GameRules.SHOW_DEATH_MESSAGES)) {
            level.getServer().getPlayerList().broadcastSystemMessage(
                    player.getCombatTracker().getDeathMessage(), false);
        }

        player.awardStat(Stats.DEATHS);
        player.setLastDeathLocation(Optional.of(
                GlobalPos.of(level.dimension(), player.blockPosition())));

        // Jatuhkan item dan XP, kecuali keepInventory aktif
        if (!level.getGameRules().get(GameRules.KEEP_INVENTORY)) {
            Inventory inventory = player.getInventory();
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                if (EnchantmentHelper.has(inventory.getItem(i),
                        EnchantmentEffectComponents.PREVENT_EQUIPMENT_DROP)) {
                    inventory.removeItemNoUpdate(i); // Curse of Vanishing
                }
            }
            inventory.dropAll();

            int xp = Math.min(player.experienceLevel * 7, 100);
            ExperienceOrb.award(level, player.position(), xp);
            player.setExperienceLevels(0);
            player.setExperiencePoints(0);
        }

        player.setGameMode(GameType.SPECTATOR);
    }

    private void revive(ServerPlayer player) {
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        player.getFoodData().setSaturation(5.0F);
        player.removeAllEffects();
        player.clearFire();
        player.setAirSupply(player.getMaxAirSupply());
        player.resetFallDistance();

        // Kalau jatuh ke void, pindahkan ke atas agar tidak terus kena damage
        int minY = player.level().getMinY();
        if (player.getY() < minY) {
            player.teleportTo(player.getX(), minY + 10, player.getZ());
        }
    }
}
