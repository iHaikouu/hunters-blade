package com.tiago.huntersblade;

import com.tiago.huntersblade.item.HuntersSwordItem;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;

public class HuntersBladeMod implements ModInitializer {

    public static final String MOD_ID = "huntersblade";

    public static final Item HUNTERS_SWORD = Registry.register(
            Registries.ITEM,
            Identifier.of(MOD_ID, "hunters_sword"),
            new HuntersSwordItem()
    );

    public static final String BONUS_TAG_PREFIX = "huntersblade_bonus_";
    public static final String CURSE_TAG = "huntersblade_cursed";

    @Override
    public void onInitialize() {

        // Tick: fome + aura + maldição se tiver espada no inventário
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayerEntity player : server.getPlayerManager().getPlayerList()) {

                boolean hasSword = hasHuntersSword(player);

                if (hasSword) {
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.HUNGER, 60, 1, true, false));
                    player.addStatusEffect(new StatusEffectInstance(StatusEffects.GLOWING, 60, 0, true, false));

                    applyCurse(player);
                } else {
                    removeCurse(player);
                }
            }
        });

        // HIT: tira metade da vida e transfere espada
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {

            if (world.isClient()) return ActionResult.PASS;

            ItemStack stack = player.getStackInHand(hand);

            if (!(stack.getItem() instanceof HuntersSwordItem)) return ActionResult.PASS;

            if (entity instanceof PlayerEntity target) {

                float currentHealth = target.getHealth();
                float newHealth = Math.max(1.0f, currentHealth / 2.0f);

                target.setHealth(newHealth);

                stack.decrement(1);

                target.getInventory().insertStack(new ItemStack(HUNTERS_SWORD));

                player.sendMessage(Text.literal("⚔ Espada transferida!"), true);
                target.sendMessage(Text.literal("☠ Você recebeu a Espada do Caçador!"), true);
            }

            return ActionResult.PASS;
        });

        // KILL: +1 coração permanente
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, damageSource) -> {

            if (!(entity instanceof ServerPlayerEntity)) return;

            if (!(damageSource.getAttacker() instanceof ServerPlayerEntity killer)) return;

            ItemStack mainHand = killer.getMainHandStack();
            if (!(mainHand.getItem() instanceof HuntersSwordItem)) return;

            int bonusHearts = getBonusHearts(killer);
            bonusHearts += 1;

            setBonusHearts(killer, bonusHearts);
            updatePlayerMaxHealth(killer);

            killer.sendMessage(Text.literal("💚 Você ganhou +1 coração permanente!"), false);
        });

        // RESPAWN: se morreu com mais de 40 corações, reseta
        ServerPlayerEvents.COPY_FROM.register((oldPlayer, newPlayer, alive) -> {

            int bonusHearts = getBonusHearts(oldPlayer);

            if (!alive && oldPlayer.getMaxHealth() > 80.0) {
                bonusHearts = 0;
            }

            setBonusHearts(newPlayer, bonusHearts);
            updatePlayerMaxHealth(newPlayer);
        });
    }

    private boolean hasHuntersSword(ServerPlayerEntity player) {
        for (int i = 0; i < player.getInventory().size(); i++) {
            ItemStack stack = player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getItem() instanceof HuntersSwordItem) {
                return true;
            }
        }
        return false;
    }

    private void applyCurse(ServerPlayerEntity player) {
        if (player.getScoreboardTags().contains(CURSE_TAG)) return;

        player.addScoreboardTag(CURSE_TAG);
        updatePlayerMaxHealth(player);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private void removeCurse(ServerPlayerEntity player) {
        if (!player.getScoreboardTags().contains(CURSE_TAG)) return;

        player.getScoreboardTags().remove(CURSE_TAG);
        updatePlayerMaxHealth(player);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }

    private int getBonusHearts(ServerPlayerEntity player) {
        for (String tag : player.getScoreboardTags()) {
            if (tag.startsWith(BONUS_TAG_PREFIX)) {
                try {
                    return Integer.parseInt(tag.replace(BONUS_TAG_PREFIX, ""));
                } catch (Exception ignored) {}
            }
        }
        return 0;
    }

    private void setBonusHearts(ServerPlayerEntity player, int hearts) {
        player.getScoreboardTags().removeIf(t -> t.startsWith(BONUS_TAG_PREFIX));
        player.addScoreboardTag(BONUS_TAG_PREFIX + hearts);
    }

    private void updatePlayerMaxHealth(ServerPlayerEntity player) {

        var attr = player.getAttributeInstance(EntityAttributes.MAX_HEALTH);
        if (attr == null) return;

        int bonusHearts = getBonusHearts(player);

        double baseHealth = 20.0;
        double bonusHealth = bonusHearts * 2.0;

        double finalHealth = baseHealth + bonusHealth;

        if (player.getScoreboardTags().contains(CURSE_TAG)) {
            finalHealth = Math.max(2.0, finalHealth / 2.0);
        }

        attr.setBaseValue(finalHealth);

        if (player.getHealth() > player.getMaxHealth()) {
            player.setHealth(player.getMaxHealth());
        }
    }
}
