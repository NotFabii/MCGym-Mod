package io.mcgym.mod.bot;

import com.mojang.authlib.GameProfile;
import io.mcgym.mod.SingleplayerGuard;
import io.mcgym.mod.policy.McGymAction;
import io.mcgym.mod.policy.McGymKit;
import io.mcgym.mod.policy.McGymPolicy;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.function.Supplier;

/**
 * Authentic Singleplayer-only ServerPlayer PvP Bot driven by a pure-Java MCGym neural network.
 * Uses 100% genuine Minecraft 1.21.11 player physics, combat, Elytra, Fireworks, Mace Smash,
 * Shield blocking, Potions, Wind Charges, Ender Pearls, and Totems of Undying.
 *
 * Strictly NEVER controls or modifies any human LocalPlayer!
 */
public final class McGymBotPlayer extends ServerPlayer {
    public final McGymKit kit;
    public final String modelLabel;
    private final McGymPolicy policy;
    private final boolean deterministic;
    private final boolean passiveDummy;
    private final boolean showcaseFastShield;
    private final Vec3 arenaOrigin;
    private final float arenaHalf;
    private final float arenaHeight;
    private final Supplier<Player> targetSupplier;

    private final float[] obsBuf = new float[108];
    private boolean paused = false;
    private boolean prevJump = false;
    private int noJumpDelay = 0;
    private int activeFireworkTicks = 0;
    private int fireworkTriggerCd = 0;
    private int itemSwapCd = 0;
    private int potionThrowCd = 0;
    private int prevSlot = 0;
    private McGymBotConnection botConn;

    public McGymBotPlayer(
        MinecraftServer server,
        ServerLevel level,
        GameProfile profile,
        McGymKit kit,
        McGymPolicy policy,
        String modelLabel,
        boolean deterministic,
        boolean passiveDummy,
        boolean showcaseFastShield,
        Vec3 arenaOrigin,
        Supplier<Player> targetSupplier
    ) {
        super(server, level, profile, ClientInformation.createDefault());
        this.kit = kit;
        this.policy = policy;
        this.modelLabel = modelLabel;
        this.deterministic = deterministic;
        this.passiveDummy = passiveDummy;
        this.showcaseFastShield = showcaseFastShield;
        this.arenaOrigin = arenaOrigin;
        this.arenaHalf = (kit == McGymKit.STUN_SHOWCASE) ? 32.0f : (kit == McGymKit.MACE ? 24.0f : 12.0f);
        this.arenaHeight = (kit == McGymKit.STUN_SHOWCASE) ? 64.0f : (kit == McGymKit.MACE ? 40.0f : 16.0f);
        this.targetSupplier = targetSupplier;
    }

    public void attachConnection(McGymBotConnection conn) {
        this.botConn = conn;
    }

    public McGymBotConnection getBotConnection() {
        return this.botConn;
    }

    public void setPaused(boolean paused) {
        this.paused = paused;
    }

    public boolean isPaused() {
        return this.paused;
    }

    public int getActiveFireworkTicks() {
        return this.activeFireworkTicks;
    }

    public float getJumpDelayNorm() {
        return this.noJumpDelay / 10.0f;
    }

    public String getHudStateLabel() {
        if (paused) return "PAUSED";
        if (passiveDummy) return isBlocking() ? "SHIELD DUMMY" : "STUNNED";
        if (activeFireworkTicks > 0) return String.format("FW3 %.1fs", activeFireworkTicks / 20.0f);
        if (isFallFlying()) return "GLIDE";
        if (isBlocking()) return "BLOCK";
        if (fallDistance > 1.5 && !isFallFlying()) return "SMASH!";
        if (isSprinting()) return "SPRINT";
        return onGround() ? "FIGHT" : "AIR";
    }

    @Override
    public boolean isEffectiveAi() {
        return true;
    }

    @Override
    public boolean isClientAuthoritative() {
        return false;
    }

    @Override
    public void tick() {
        // Hard runtime Singleplayer guard on every single tick
        if (!SingleplayerGuard.isAllowed(this.level().getServer())) {
            this.discard();
            return;
        }
        if (!this.isAlive()) {
            super.tick();
            this.doTick();
            return;
        }

        if (this.gameMode.getGameModeForPlayer() != GameType.SURVIVAL) {
            this.setGameMode(GameType.SURVIVAL);
        }

        if (noJumpDelay > 0) noJumpDelay--;
        if (fireworkTriggerCd > 0) fireworkTriggerCd--;
        if (itemSwapCd > 0) itemSwapCd--;
        if (potionThrowCd > 0) potionThrowCd--;
        if (activeFireworkTicks > 0) {
            if (!this.isFallFlying() || this.onGround()) {
                activeFireworkTicks = 0;
            } else {
                activeFireworkTicks--;
            }
        }

        Player target = targetSupplier.get();
        if (paused || target == null || !target.isAlive() || target.isSpectator()) {
            this.xxa = 0.0f;
            this.zza = 0.0f;
            this.setJumping(false);
            this.setSprinting(false);
            this.setShiftKeyDown(false);
            if (this.isUsingItem()) this.stopUsingItem();
        } else if (passiveDummy) {
            tickPassiveShieldDummy(target);
        } else {
            tickPolicyAI(target);
        }

        super.tick();
        this.doTick();

        // Keep head & body synced cleanly for smooth client rendering
        this.setYHeadRot(this.getYRot());
        if (passiveDummy) {
            // Keep practice dummy anchored and immortal
            this.setDeltaMovement(Vec3.ZERO);
            this.setPos(arenaOrigin.x, arenaOrigin.y, arenaOrigin.z);
            this.setHealth(this.getMaxHealth());
            if (showcaseFastShield) {
                clampShieldCooldown(this, 10);
            }
        }
    }

    private void tickPassiveShieldDummy(Player target) {
        double dx = target.getX() - this.getX();
        double dz = target.getZ() - this.getZ();
        double dh = Math.hypot(dx, dz);
        if (dh > 1e-4) {
            float yaw = McGymObsBuilder.wrapDegrees((float) (Math.atan2(-dx, dz) * (180.0 / Math.PI)));
            this.setYRot(yaw);
            this.setYHeadRot(yaw);
        }
        double dy = (target.getY() + 0.9) - this.getEyeY();
        float pitch = McGymObsBuilder.clamp((float) (-Math.atan2(dy, Math.max(dh, 1e-4)) * (180.0 / Math.PI)), -45.0f, 45.0f);
        this.setXRot(pitch);
        this.xxa = 0.0f;
        this.zza = 0.0f;
        this.setJumping(false);
        this.setSprinting(false);
        this.getInventory().setSelectedSlot(0);
        if (!this.isUsingItem() && !this.getCooldowns().isOnCooldown(this.getOffhandItem())) {
            this.startUsingItem(InteractionHand.OFF_HAND);
        }
    }

    private void tickPolicyAI(Player target) {
        if (policy == null) return;

        // 1. Build exact MCSim observation vector and run pure-Java neural inference
        McGymObsBuilder.build(this, target, kit, arenaOrigin, arenaHalf, arenaHeight, obsBuf);
        McGymAction act = policy.act(obsBuf, deterministic);

        // 2. Apply look rotation deltas
        float newYaw = McGymObsBuilder.wrapDegrees(this.getYRot() + McGymObsBuilder.clamp(act.deltaYaw, -60.0f, 60.0f));
        float newPitch = McGymObsBuilder.clamp(this.getXRot() + McGymObsBuilder.clamp(act.deltaPitch, -60.0f, 60.0f), -90.0f, 90.0f);
        this.setYRot(newYaw);
        this.setXRot(newPitch);
        this.setYHeadRot(newYaw);

        // 3. Hotbar slot & Offhand selection
        int maxSlot = switch (kit) {
            case SWORD -> 0;
            case AXE -> 3;
            case DIAPOT -> 4;
            case MACE, STUN_SHOWCASE -> 7;
        };
        int desiredSlot = Math.max(0, Math.min(maxSlot, act.itemSlot));
        if (desiredSlot != this.getInventory().getSelectedSlot()) {
            if (this.isUsingItem()) this.stopUsingItem();
            this.getInventory().setSelectedSlot(desiredSlot);
        }
        if (kit == McGymKit.MACE) {
            syncMaceOffhand(act.offhandSlot == 1);
        }

        // 4. Right-click item usage (Shield, Bow, Crossbow, Potions, Wind Charge, Firework 3, Pearl, Eat, Elytra Swap)
        handleItemUse(act, desiredSlot);

        // 5. Movement inputs (LocalPlayer.modifyInput equivalent)
        this.setShiftKeyDown(act.sneak);
        boolean canSprint = act.forward > 0 && !act.sneak && !this.isUsingItem() && this.getFoodData().getFoodLevel() > 6;
        this.setSprinting(act.sprint && canSprint);

        float strafe = act.strafe * 0.98f;
        float forward = act.forward * 0.98f;
        if (act.sneak) {
            strafe *= 0.3f;
            forward *= 0.3f;
        }
        if (this.isUsingItem()) {
            strafe *= 0.2f;
            forward *= 0.2f;
        }
        this.xxa = strafe;
        this.zza = forward;

        // 6. Jump & Rising-edge Elytra deploy
        boolean jumpRising = act.jump && !prevJump;
        prevJump = act.jump;
        boolean wearingElytra = this.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
        if (jumpRising && wearingElytra && !this.onGround() && !this.isFallFlying() && this.getDeltaMovement().y < 0.0) {
            this.startFallFlying();
            this.setSprinting(false);
        }
        if (act.jump && !this.isFallFlying() && this.onGround() && noJumpDelay == 0) {
            this.setJumping(true);
            noJumpDelay = 10;
        } else {
            this.setJumping(false);
            if (!act.jump) noJumpDelay = 0;
        }

        // 7. Melee Attack (only if not actively using item, exact 3.0-block raycast)
        if (act.attack && !this.isUsingItem()) {
            this.swing(InteractionHand.MAIN_HAND, true);
            boolean inReach = McGymObsBuilder.rayHitsAabb(
                target.getBoundingBox().inflate(0.1),
                this.getEyePosition(),
                this.getLookAngle(),
                3.0
            );
            if (inReach) {
                boolean wasBlocking = target.isBlocking();
                this.attack(target);
                // If Stun Showcase fast-shield mode is enabled, clamp target's 5s shield disable to 0.5s (10 ticks)
                if (kit == McGymKit.STUN_SHOWCASE && showcaseFastShield && wasBlocking) {
                    clampShieldCooldown(target, 10);
                }
            } else {
                this.resetAttackStrengthTicker();
            }
        }

        // Reset attack cooldown on hotbar change at end of tick (exact MC 1.21.11 / 26.4 Attribute Swapping parity!)
        if (desiredSlot != prevSlot) {
            this.resetAttackStrengthTicker();
            prevSlot = desiredSlot;
        }
    }

    private void handleItemUse(McGymAction act, int slot) {
        if (kit == McGymKit.SWORD) {
            if (this.isUsingItem()) this.stopUsingItem();
            return;
        }

        ItemStack main = this.getMainHandItem();
        ItemStack off = this.getOffhandItem();

        if (kit == McGymKit.AXE) {
            if (slot == 0 || slot == 1) {
                toggleShield(act.useItem && off.is(Items.SHIELD));
            } else if (slot == 2 && main.is(Items.CROSSBOW)) {
                if (act.useItem) {
                    if (CrossbowItem.isCharged(main)) {
                        this.gameMode.useItem(this, this.level(), main, InteractionHand.MAIN_HAND);
                    } else if (!this.isUsingItem()) {
                        this.startUsingItem(InteractionHand.MAIN_HAND);
                    } else if (this.getTicksUsingItem() >= 25) {
                        this.releaseUsingItem();
                    }
                } else if (this.isUsingItem()) {
                    this.stopUsingItem();
                }
            } else if (slot == 3 && main.is(Items.BOW)) {
                if (act.useItem) {
                    if (!this.isUsingItem()) this.startUsingItem(InteractionHand.MAIN_HAND);
                } else if (this.isUsingItem()) {
                    this.releaseUsingItem();
                }
            } else if (this.isUsingItem()) {
                this.stopUsingItem();
            }
            return;
        }

        if (kit == McGymKit.DIAPOT) {
            if (slot >= 1 && slot <= 3) {
                if (this.isUsingItem()) this.stopUsingItem();
                if (act.useItem && potionThrowCd == 0) {
                    refillHotbarPotion(slot);
                    ItemStack pot = this.getMainHandItem();
                    if (pot.is(Items.SPLASH_POTION)) {
                        this.gameMode.useItem(this, this.level(), pot, InteractionHand.MAIN_HAND);
                        potionThrowCd = 6;
                    }
                }
            } else if (slot == 4 && main.is(Items.GOLDEN_CARROT)) {
                if (act.useItem && this.getFoodData().needsFood()) {
                    if (!this.isUsingItem()) this.startUsingItem(InteractionHand.MAIN_HAND);
                } else if (this.isUsingItem()) {
                    this.stopUsingItem();
                }
            } else if (this.isUsingItem()) {
                this.stopUsingItem();
            }
            return;
        }

        // MACE & STUN_SHOWCASE
        if (slot <= 3) {
            toggleShield(act.useItem && off.is(Items.SHIELD));
        } else if (slot == 4) {
            if (this.isUsingItem()) this.stopUsingItem();
            if (kit == McGymKit.STUN_SHOWCASE) {
                if (act.useItem && this.isFallFlying() && activeFireworkTicks == 0 && fireworkTriggerCd == 0) {
                    if (main.isEmpty() || !main.is(Items.FIREWORK_ROCKET) || main.getCount() < 16) {
                        this.getInventory().setItem(4, KitLoadout.fireworkDuration3(64));
                        main = this.getMainHandItem();
                    }
                    // Spawn genuine vanilla Flight Duration 3 FireworkRocketEntity attached to the bot!
                    FireworkRocketEntity rocket = new FireworkRocketEntity(this.level(), main, this);
                    this.level().addFreshEntity(rocket);
                    main.shrink(1);
                    activeFireworkTicks = 44;
                    fireworkTriggerCd = 10;
                }
            } else if (act.useItem && main.is(Items.WIND_CHARGE) && !this.getCooldowns().isOnCooldown(main)) {
                this.gameMode.useItem(this, this.level(), main, InteractionHand.MAIN_HAND);
            }
        } else if (slot == 5) {
            if (this.isUsingItem()) this.stopUsingItem();
            if (act.useItem && main.is(Items.ENDER_PEARL) && !this.getCooldowns().isOnCooldown(main)) {
                this.gameMode.useItem(this, this.level(), main, InteractionHand.MAIN_HAND);
            }
        } else if (slot == 6) {
            if (act.useItem && main.is(Items.GOLDEN_APPLE)) {
                if (!this.isUsingItem()) this.startUsingItem(InteractionHand.MAIN_HAND);
            } else if (this.isUsingItem()) {
                this.stopUsingItem();
            }
        } else if (slot == 7) {
            if (this.isUsingItem()) this.stopUsingItem();
            if (act.useItem && itemSwapCd == 0) {
                ItemStack chest = this.getItemBySlot(EquipmentSlot.CHEST);
                ItemStack hotbar7 = this.getInventory().getItem(7);
                if (!hotbar7.isEmpty() && (hotbar7.is(Items.ELYTRA) || hotbar7.is(Items.NETHERITE_CHESTPLATE))) {
                    this.setItemSlot(EquipmentSlot.CHEST, hotbar7.copy());
                    this.getInventory().setItem(7, chest.copy());
                    if (!this.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
                        this.stopFallFlying();
                        this.activeFireworkTicks = 0;
                    }
                    itemSwapCd = 4;
                }
            }
        }
    }

    private void toggleShield(boolean wantBlock) {
        ItemStack off = this.getOffhandItem();
        if (wantBlock && off.is(Items.SHIELD) && !this.getCooldowns().isOnCooldown(off)) {
            if (!this.isUsingItem()) {
                this.startUsingItem(InteractionHand.OFF_HAND);
            }
        } else if (this.isUsingItem() && this.getUseItem().is(Items.SHIELD)) {
            this.stopUsingItem();
        }
    }

    private void syncMaceOffhand(boolean wantTotem) {
        ItemStack off = this.getOffhandItem();
        if (wantTotem && !off.is(Items.TOTEM_OF_UNDYING)) {
            int totSlot = findSlot(Items.TOTEM_OF_UNDYING);
            if (totSlot >= 0) {
                ItemStack tot = this.getInventory().getItem(totSlot);
                this.getInventory().setItem(totSlot, off.copy());
                this.setItemSlot(EquipmentSlot.OFFHAND, tot.copy());
                if (this.isUsingItem() && this.getUseItem().is(Items.SHIELD)) this.stopUsingItem();
            }
        } else if (!wantTotem && !off.is(Items.SHIELD)) {
            int shSlot = findSlot(Items.SHIELD);
            if (shSlot >= 0) {
                ItemStack sh = this.getInventory().getItem(shSlot);
                this.getInventory().setItem(shSlot, off.copy());
                this.setItemSlot(EquipmentSlot.OFFHAND, sh.copy());
            }
        }
    }

    private void refillHotbarPotion(int slot) {
        if (!this.getInventory().getItem(slot).isEmpty()) return;
        for (int i = 9; i < 36; i++) {
            ItemStack st = this.getInventory().getItem(i);
            if (st.is(Items.SPLASH_POTION)) {
                this.getInventory().setItem(slot, st.copy());
                this.getInventory().setItem(i, ItemStack.EMPTY);
                return;
            }
        }
    }

    private int findSlot(net.minecraft.world.item.Item item) {
        for (int i = 0; i < 36; i++) {
            if (this.getInventory().getItem(i).is(item)) return i;
        }
        return -1;
    }

    private static void clampShieldCooldown(Player target, int ticks) {
        ItemStack shieldRef = new ItemStack(Items.SHIELD);
        if (target.getCooldowns().isOnCooldown(shieldRef)) {
            target.getCooldowns().addCooldown(shieldRef, ticks);
        }
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        BotManager.onBotDied(this);
    }
}
