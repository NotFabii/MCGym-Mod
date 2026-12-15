package io.mcgym.mod.bot;

import io.mcgym.mod.policy.McGymKit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownSplashPotion;
import net.minecraft.world.entity.projectile.hurtingprojectile.windcharge.WindCharge;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Exact 108-dimensional egocentric observation builder mirroring `MCSim/include/mcsim/step.hpp` 1:1.
 * Indices 0..43 = Sword, 0..75 = Axe/DiaPot, 0..107 = ElyMace & Stun Showcase.
 */
public final class McGymObsBuilder {
    private static final float DEG_TO_RAD = (float) (Math.PI / 180.0);
    private static final float RAD_TO_DEG = (float) (180.0 / Math.PI);

    private McGymObsBuilder() {}

    public static void build(
        McGymBotPlayer self,
        Player opp,
        Vec3 oppVelocity,
        McGymKit kit,
        Vec3 arenaOrigin,
        float arenaHalf,
        float arenaHeight,
        float[] out
    ) {
        for (int i = 0; i < out.length; i++) out[i] = 0.0f;

        float invH = 1.0f / Math.max(arenaHalf, 1.0f);
        float invY = 1.0f / Math.max(arenaHeight, 1.0f);

        double relX = self.getX() - arenaOrigin.x;
        double relY = Math.max(0.0, self.getY() - arenaOrigin.y);
        double relZ = self.getZ() - arenaOrigin.z;

        float yaw = wrapDegrees(self.getYRot());
        float pitch = clamp(self.getXRot(), -90.0f, 90.0f);
        float yawRad = yaw * DEG_TO_RAD;
        float sy = (float) Math.sin(yawRad);
        float cy = (float) Math.cos(yawRad);
        float fwdX = -sy, fwdZ = cy;
        float rgtX = -cy, rgtZ = -sy;

        Vec3 sv = self.getDeltaMovement();
        float selfVfwd = (float) (sv.x * fwdX + sv.z * fwdZ);
        float selfVrgt = (float) (sv.x * rgtX + sv.z * rgtZ);

        // 0..19: Self base state
        out[0]  = clamp((float) relX * invH, -1.5f, 1.5f);
        out[1]  = clamp((float) relY * invY, 0.0f, 1.5f);
        out[2]  = clamp((float) relZ * invH, -1.5f, 1.5f);
        out[3]  = selfVfwd;
        out[4]  = (float) sv.y;
        out[5]  = selfVrgt;
        out[6]  = sy;
        out[7]  = cy;
        out[8]  = pitch / 90.0f;
        out[9]  = self.onGround() ? 1.0f : 0.0f;
        out[10] = self.isSprinting() ? 1.0f : 0.0f;
        out[11] = self.isShiftKeyDown() ? 1.0f : 0.0f;
        out[12] = self.getHealth() / 20.0f;
        // doTick() increments attackStrengthTicker +1 before post-move attack runs (matches MCSim end-of-tick +1)
        out[13] = self.getAttackStrengthScale(1.0f);
        out[14] = self.hurtTime / 10.0f;
        out[15] = Math.max(0.0f, self.invulnerableTime - 10) / 10.0f;
        out[16] = Math.min((float) self.fallDistance / 4.0f, 1.0f);
        out[17] = self.getJumpDelayNorm();
        out[18] = self.getFoodData().getFoodLevel() / 20.0f;
        out[19] = self.getFoodData().getSaturationLevel() / 20.0f;

        // Relative vector to opponent
        float rdx = (float) (opp.getX() - self.getX());
        float rdy = (float) (opp.getY() - self.getY());
        float rdz = (float) (opp.getZ() - self.getZ());
        float distHoriz = (float) Math.hypot(rdx, rdz);
        float dist3d = (float) Math.sqrt(rdx * rdx + rdy * rdy + rdz * rdz);

        float relFwd = rdx * fwdX + rdz * fwdZ;
        float relRgt = rdx * rgtX + rdz * rgtZ;

        Vec3 ov = oppVelocity;
        float oppVfwd = (float) (ov.x * fwdX + ov.z * fwdZ);
        float oppVrgt = (float) (ov.x * rgtX + ov.z * rgtZ);

        // MCSim always uses standing (1.62) / crouching (1.27) eye height even while Elytra gliding!
        // Vanilla getEyeY() drops to 0.40 while gliding, which corrupts pitchErr/aabbDist by +1.22 blocks on dives.
        Vec3 eyePos = simEyePosition(self);
        float selfEyeY = (float) eyePos.y;
        float oppMidY = (float) opp.getY() + (opp.isShiftKeyDown() ? 0.75f : 0.9f);
        float targetDy = oppMidY - selfEyeY;

        float targetYaw = (float) (Math.atan2(-rdx, rdz) * RAD_TO_DEG);
        float yawErr = wrapDegrees(targetYaw - yaw);
        float yawErrRad = yawErr * DEG_TO_RAD;
        float targetPitch = (float) (-Math.atan2(targetDy, Math.max(distHoriz, 1e-5f)) * RAD_TO_DEG);
        float pitchErr = targetPitch - pitch;

        float oppYawRad = wrapDegrees(opp.getYRot()) * DEG_TO_RAD;
        float oppFx = (float) -Math.sin(oppYawRad);
        float oppFz = (float) Math.cos(oppYawRad);
        float oppFacingDot = (oppFx * (-rdx) + oppFz * (-rdz)) / Math.max(distHoriz, 1e-5f);

        AABB oppBox = opp.getBoundingBox();
        float aabbDist = (float) Math.sqrt(aabbDistSqr(oppBox, eyePos));
        boolean aimOnTarget = rayHitsAabb(oppBox, eyePos, self.getLookAngle(), 3.0);

        float dxPos = clamp((arenaHalf - (float) relX) * invH, 0.0f, 2.0f);
        float dxNeg = clamp((arenaHalf + (float) relX) * invH, 0.0f, 2.0f);
        float dzPos = clamp((arenaHalf - (float) relZ) * invH, 0.0f, 2.0f);
        float dzNeg = clamp((arenaHalf + (float) relZ) * invH, 0.0f, 2.0f);

        // 20..43: Opponent & Arena spatial features
        out[20] = relFwd * 0.1f;
        out[21] = rdy * 0.25f;
        out[22] = relRgt * 0.1f;
        out[23] = dist3d * 0.1f;
        out[24] = oppVfwd;
        out[25] = (float) ov.y;
        out[26] = oppVrgt;
        out[27] = (float) Math.sin(yawErrRad);
        out[28] = (float) Math.cos(yawErrRad);
        out[29] = clamp(pitchErr / 90.0f, -1.0f, 1.0f);
        out[30] = oppFacingDot;
        out[31] = opp.onGround() ? 1.0f : 0.0f;
        out[32] = opp.isSprinting() ? 1.0f : 0.0f;
        out[33] = opp.isShiftKeyDown() ? 1.0f : 0.0f;
        out[34] = opp.getHealth() / 20.0f;
        out[35] = opp.getAttackStrengthScale(0.0f);
        out[36] = opp.hurtTime / 10.0f;
        out[37] = Math.max(0.0f, opp.invulnerableTime - 10) / 10.0f;
        out[38] = Math.min(aabbDist / 3.0f, 4.0f);
        out[39] = aimOnTarget ? 1.0f : 0.0f;
        out[40] = dxPos;
        out[41] = dxNeg;
        out[42] = dzPos;
        out[43] = dzNeg;

        if (out.length <= 44) return;

        // 44..55: Self kit/item/shield/potion/buff state
        ItemStack shieldRef = new ItemStack(Items.SHIELD);
        out[44] = self.getInventory().getSelectedSlot() * 0.25f;
        out[45] = self.isUsingItem() ? 1.0f : 0.0f;
        out[46] = normalizedUseProgress(self);
        out[47] = self.isBlocking() ? 1.0f : 0.0f;
        out[48] = self.getCooldowns().getCooldownPercent(shieldRef, 0.0f);
        out[49] = isCrossbowLoaded(self) ? 1.0f : 0.0f;
        out[50] = countItem(self, Items.ARROW) / 6.0f;
        out[51] = countSplashPotions(self) / 28.0f;
        out[52] = countItem(self, Items.SPLASH_POTION) > 0 ? 0.33f : 0.0f;
        out[53] = countItem(self, Items.SPLASH_POTION) > 0 ? 0.33f : 0.0f;
        out[54] = effectTicks(self, MobEffects.SPEED) / 1800.0f;
        out[55] = effectTicks(self, MobEffects.STRENGTH) / 1800.0f;

        // 56..65: Opponent kit/item/shield/potion/buff state
        out[56] = opp.getInventory().getSelectedSlot() * 0.25f;
        out[57] = opp.isUsingItem() ? 1.0f : 0.0f;
        out[58] = normalizedUseProgress(opp);
        out[59] = opp.isBlocking() ? 1.0f : 0.0f;
        out[60] = opp.getCooldowns().getCooldownPercent(shieldRef, 0.0f);
        out[61] = isCrossbowLoaded(opp) ? 1.0f : 0.0f;
        out[62] = countItem(opp, Items.ARROW) / 6.0f;
        out[63] = countSplashPotions(opp) / 28.0f;
        out[64] = effectTicks(opp, MobEffects.SPEED) / 1800.0f;
        out[65] = effectTicks(opp, MobEffects.STRENGTH) / 1800.0f;

        // 66..75: Nearest active combat projectile + kit_id
        // CRITICAL: Filter strictly to MCSim projectile types (Arrow, SplashPotion, WindCharge, EnderPearl).
        // Never include FireworkRocketEntity (extends Projectile!) — otherwise the bot's own attached
        // firework leaks into obs[66..74] and completely corrupts Stun Showcase flight & dive-bombing!
        AABB scanBox = self.getBoundingBox().inflate(32.0);
        List<Projectile> projs = self.level().getEntitiesOfClass(
            Projectile.class,
            scanBox,
            p -> !p.onGround() && p.isAlive() && (
                p instanceof AbstractArrow
                || p instanceof ThrownSplashPotion
                || p instanceof WindCharge
                || p instanceof ThrownEnderpearl
            )
        );
        Projectile bestProj = null;
        double bestD2 = Double.MAX_VALUE;
        Projectile ownPearl = null;
        Projectile oppPearl = null;

        for (Projectile pr : projs) {
            boolean isOwn = pr.getOwner() == self;
            double d2 = pr.distanceToSqr(self);
            if (!isOwn && pr instanceof AbstractArrow) d2 *= 0.25;
            if (d2 < bestD2) {
                bestD2 = d2;
                bestProj = pr;
            }
            if (pr instanceof ThrownEnderpearl) {
                if (isOwn && (ownPearl == null || pr.tickCount > ownPearl.tickCount)) ownPearl = pr;
                if (!isOwn && (oppPearl == null || pr.tickCount > oppPearl.tickCount)) oppPearl = pr;
            }
        }

        if (bestProj != null) {
            float px = (float) (bestProj.getX() - self.getX());
            float py = (float) (bestProj.getY() - self.getY());
            float pz = (float) (bestProj.getZ() - self.getZ());
            Vec3 pv = bestProj.getDeltaMovement();
            out[66] = 1.0f;
            out[67] = (bestProj instanceof AbstractArrow) ? 1.0f : 0.0f;
            out[68] = (bestProj.getOwner() != self) ? 1.0f : 0.0f;
            out[69] = (px * fwdX + pz * fwdZ) * 0.1f;
            out[70] = py * 0.25f;
            out[71] = (px * rgtX + pz * rgtZ) * 0.1f;
            out[72] = (float) (pv.x * fwdX + pv.z * fwdZ);
            out[73] = (float) pv.y;
            out[74] = (float) (pv.x * rgtX + pv.z * rgtZ);
        }
        out[75] = kit.kitId * 0.5f;

        if (out.length <= 76) return;

        // 76..95: ElyMace & Stun Showcase state
        boolean selfEly = self.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
        boolean oppEly = opp.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA);
        boolean selfTotemOff = self.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
        boolean oppTotemOff = opp.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
        boolean selfCanSmash = self.fallDistance > 1.5 && !self.isFallFlying();
        boolean oppCanSmash = opp.fallDistance > 1.5 && !opp.isFallFlying();

        out[76] = self.isFallFlying() ? 1.0f : 0.0f;
        out[77] = selfEly ? 1.0f : 0.0f;
        out[78] = selfTotemOff ? 1.0f : 0.0f;
        out[79] = clamp(self.getAbsorptionAmount() / 8.0f, 0.0f, 1.5f);
        out[80] = clamp(effectTicks(self, MobEffects.REGENERATION) / 900.0f, 0.0f, 1.0f);
        if (kit == McGymKit.STUN_SHOWCASE) {
            out[81] = clamp(countItem(self, Items.FIREWORK_ROCKET) / 64.0f, 0.0f, 1.5f);
            out[85] = clamp(self.getActiveFireworkTicks() / 44.0f, 0.0f, 1.0f);
        } else {
            out[81] = clamp(countItem(self, Items.WIND_CHARGE) / 64.0f, 0.0f, 1.5f);
            out[85] = self.getCooldowns().getCooldownPercent(new ItemStack(Items.WIND_CHARGE), 0.0f);
        }
        out[82] = clamp(countItem(self, Items.ENDER_PEARL) / 16.0f, 0.0f, 1.5f);
        out[83] = clamp(countItem(self, Items.GOLDEN_APPLE) / 16.0f, 0.0f, 4.0f);
        out[84] = clamp((countItem(self, Items.TOTEM_OF_UNDYING) + (selfTotemOff ? 1 : 0)) / 2.0f, 0.0f, 2.0f);
        out[86] = self.getCooldowns().getCooldownPercent(new ItemStack(Items.ENDER_PEARL), 0.0f);
        out[87] = selfCanSmash ? 1.0f : 0.0f;
        out[88] = opp.isFallFlying() ? 1.0f : 0.0f;
        out[89] = oppEly ? 1.0f : 0.0f;
        out[90] = oppTotemOff ? 1.0f : 0.0f;
        out[91] = clamp(opp.getAbsorptionAmount() / 8.0f, 0.0f, 1.5f);
        out[92] = clamp((countItem(opp, Items.TOTEM_OF_UNDYING) + (oppTotemOff ? 1 : 0)) / 2.0f, 0.0f, 2.0f);
        out[93] = clamp((float) opp.fallDistance / 16.0f, 0.0f, 2.0f);
        out[94] = oppCanSmash ? 1.0f : 0.0f;
        float projExt = 0.0f;
        if (bestProj instanceof WindCharge) projExt = 1.0f;
        else if (bestProj instanceof ThrownEnderpearl) projExt = -1.0f;
        out[95] = projExt;

        // 96..107: Own & Opponent Ender Pearl tracking + exact altitudes
        if (ownPearl != null) {
            float px = (float) (ownPearl.getX() - self.getX());
            float py = (float) Math.max(0.0, ownPearl.getY() - arenaOrigin.y);
            float pz = (float) (ownPearl.getZ() - self.getZ());
            out[96] = 1.0f;
            out[97] = clamp((px * fwdX + pz * fwdZ) * 0.05f, -3.0f, 3.0f);
            out[98] = clamp(py * 0.05f, 0.0f, 3.0f);
            out[99] = clamp((px * rgtX + pz * rgtZ) * 0.05f, -3.0f, 3.0f);
            out[100] = clamp((float) ownPearl.getDeltaMovement().y, -3.0f, 3.0f);
            out[101] = clamp((float) ownPearl.distanceTo(opp) * 0.05f, 0.0f, 4.0f);
        }
        if (oppPearl != null) {
            float px = (float) (oppPearl.getX() - self.getX());
            float py = (float) Math.max(0.0, oppPearl.getY() - arenaOrigin.y);
            float pz = (float) (oppPearl.getZ() - self.getZ());
            out[102] = 1.0f;
            out[103] = clamp((px * fwdX + pz * fwdZ) * 0.05f, -3.0f, 3.0f);
            out[104] = clamp(py * 0.05f, 0.0f, 3.0f);
            out[105] = clamp((px * rgtX + pz * rgtZ) * 0.05f, -3.0f, 3.0f);
        }
        out[106] = clamp((float) relY * 0.05f, 0.0f, 3.0f);
        out[107] = clamp((float) Math.max(0.0, opp.getY() - arenaOrigin.y) * 0.05f, 0.0f, 3.0f);
    }

    private static float normalizedUseProgress(Player p) {
        if (!p.isUsingItem()) return 0.0f;
        ItemStack stack = p.getUseItem();
        int t = p.getTicksUsingItem();
        if (stack.is(Items.SHIELD)) return Math.min(1.0f, t / 5.0f);
        if (stack.is(Items.BOW)) return Math.min(1.0f, t / 20.0f);
        if (stack.is(Items.CROSSBOW)) return Math.min(1.0f, t / 25.0f);
        return Math.min(1.0f, t / 32.0f);
    }

    private static boolean isCrossbowLoaded(Player p) {
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(Items.CROSSBOW) && CrossbowItem.isCharged(s)) return true;
        }
        return false;
    }

    private static int countItem(Player p, Item item) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.is(item)) total += s.getCount();
        }
        return total;
    }

    private static int countSplashPotions(Player p) {
        return countItem(p, Items.SPLASH_POTION);
    }

    private static float effectTicks(Player p, net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect) {
        MobEffectInstance inst = p.getEffect(effect);
        return inst != null ? inst.getDuration() : 0.0f;
    }

    public static Vec3 simEyePosition(Player p) {
        double eyeH = p.isShiftKeyDown() ? 1.27 : 1.62;
        return new Vec3(p.getX(), p.getY() + eyeH, p.getZ());
    }

    public static boolean rayHitsAabb(AABB box, Vec3 origin, Vec3 dir, double maxDist) {
        Vec3 end = origin.add(dir.scale(maxDist));
        return box.contains(origin) || box.clip(origin, end).isPresent();
    }

    public static double aabbDistSqr(AABB box, Vec3 p) {
        double dx = Math.max(0.0, Math.max(box.minX - p.x, p.x - box.maxX));
        double dy = Math.max(0.0, Math.max(box.minY - p.y, p.y - box.maxY));
        double dz = Math.max(0.0, Math.max(box.minZ - p.z, p.z - box.maxZ));
        return dx * dx + dy * dy + dz * dz;
    }

    public static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }

    public static float clamp(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }
}
