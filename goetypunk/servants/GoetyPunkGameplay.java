package com.goetypunk.servants;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.Polarice3.Goety.common.effects.GoetyEffects;
import com.Polarice3.Goety.config.AttributesConfig;
import com.Polarice3.Goety.config.ItemConfig;
import com.Polarice3.Goety.utils.SEHelper;
import com.mega.revelationfix.common.init.ModAttributes;

import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.ItemAttributeModifierEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingFallEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * 0.0.9 玩法层：监守者铠甲 / 湮灭者铠甲 / 非原版 boss 强化。
 *
 * <p>所有数值均来自需求：监守者铠甲防御 ×2、每件 20% 灵魂折扣、每件 +5% 邪术强度与 +5% 巫法强度；
 * 监守者工具命中施加 5 秒黑暗 + 灵魂饥饿；湮灭者每件 +6% 灵魂折扣、+0.1 施法时间缩减、
 * +0.1 冷却缩减、+0.35 巫法强度、+0.15 巫法强度乘数，靴子 40% 摔落减免，全套免疫火焰/爆炸、
 * 虚空伤害 -70%、可用灵魂能量自修；非原版敌对 boss 血量 ×2、攻击 ×1.5。</p>
 */
public final class GoetyPunkGameplay {

    private static final Set<String> WARDEN_ARMOR = Set.of(
            "deeperdarker:warden_helmet",
            "deeperdarker:warden_chestplate",
            "deeperdarker:warden_leggings",
            "deeperdarker:warden_boots");

    private static final Set<String> WARDEN_TOOLS = Set.of(
            "deeperdarker:warden_sword",
            "deeperdarker:warden_axe",
            "deeperdarker:warden_pickaxe",
            "deeperdarker:warden_shovel",
            "deeperdarker:warden_hoe");

    private static final Set<String> ANNIHILATOR_ARMOR = Set.of(
            "legendary_monsters:annihilator_helmet",
            "legendary_monsters:annihilator_chestplate",
            "legendary_monsters:annihilator_leggings",
            "legendary_monsters:annihilator_boots");

    private static final String ANNIHILATOR_BOOTS = "legendary_monsters:annihilator_boots";

    /** 监守者铠甲每件的灵魂折扣（百分比）。 */
    public static final int WARDEN_SOUL_DISCOUNT = 20;
    /** 湮灭者铠甲每件的灵魂折扣（百分比）。 */
    public static final int ANNIHILATOR_SOUL_DISCOUNT = 6;

    /** 黑暗效果（1.20.1 的 srg 名是 f_216964_，不是 f_19595_——后者是村庄英雄）。 */
    private static final net.minecraft.world.effect.MobEffect DARKNESS = MobEffects.f_216964_;
    /** 火焰 / 爆炸伤害标签（f_268413_ 是 bypasses_enchantments、f_268731_ 是 witch_resistant_to，都不是伤害类型）。 */
    private static final TagKey<net.minecraft.world.damagesource.DamageType> IS_FIRE = DamageTypeTags.f_268745_;
    private static final TagKey<net.minecraft.world.damagesource.DamageType> IS_EXPLOSION = DamageTypeTags.f_268415_;

    /**
     * 属性字段必须写 srg 名（本工程直接对着 mc-srg.jar 编译）。
     * 对照表（javap 从 Attributes 静态初始化里的字符串反查得到，顺序与 Attributes.java 声明一致）：
     * f_22276_=generic.max_health、f_22281_=generic.attack_damage、f_22282_=generic.attack_knockback、
     * f_22283_=generic.attack_speed、f_22284_=generic.armor。
     * 踩坑记录：初版把 f_22282_ 当成最大生命、f_22283_ 当成攻击力，结果 boss 只是击退抗性翻倍、
     * 攻速 ×1.5，血量一点没变——而且因为字段类型一样，编译期完全不报错。
     */
    private static final Attribute ATTR_MAX_HEALTH = Attributes.f_22276_;
    private static final Attribute ATTR_ATTACK_DAMAGE = Attributes.f_22281_;
    private static final Attribute ATTR_ARMOR = Attributes.f_22284_;

    private static final TagKey<EntityType<?>> BOSSES =
            TagKey.m_203882_(Registries.f_256939_, new ResourceLocation("forge", "bosses"));

    private static final String NBT_BOSS_BUFFED = "goetypunk_boss_buffed";
    private static final double BOSS_HEALTH_FACTOR = 2.0D;
    private static final double BOSS_ATTACK_FACTOR = 1.5D;

    private GoetyPunkGameplay() {
    }

    private static String idOf(ItemStack stack) {
        ResourceLocation key = ForgeRegistries.ITEMS.getKey(stack.m_41720_());
        return key == null ? "" : key.toString();
    }

    /** 判断某件物品是否属于某套护甲。 */
    public static boolean isWardenArmor(ItemStack stack) {
        return !stack.m_41619_() && WARDEN_ARMOR.contains(idOf(stack));
    }

    /** 判断某件物品是否是湮灭者护甲。 */
    public static boolean isAnnihilatorArmor(ItemStack stack) {
        return !stack.m_41619_() && ANNIHILATOR_ARMOR.contains(idOf(stack));
    }

    /** 玩家是否穿满湮灭者四件套。 */
    public static boolean hasFullAnnihilator(Player player) {
        int n = 0;
        for (ItemStack s : player.m_6168_()) {
            if (isAnnihilatorArmor(s)) {
                n++;
            }
        }
        return n >= 4;
    }

    /** 玩家是否穿着湮灭者靴子。 */
    public static boolean hasAnnihilatorBoots(Player player) {
        return ANNIHILATOR_BOOTS.equals(idOf(player.m_6844_(net.minecraft.world.entity.EquipmentSlot.FEET)));
    }

    /**
     * 计算玩家额外灵魂折扣百分比（监守者每件 20%、湮灭者每件 6%）。
     * 供 {@code SEHelper.soulDiscount} 的 mixin 调用。
     */
    public static float extraSoulDiscountPercent(LivingEntity living) {
        float pct = 0.0F;
        for (ItemStack s : living.m_6168_()) {
            if (isWardenArmor(s)) {
                pct += WARDEN_SOUL_DISCOUNT;
            } else if (isAnnihilatorArmor(s)) {
                pct += ANNIHILATOR_SOUL_DISCOUNT;
            }
        }
        return pct;
    }

    private static AttributeModifier mod(String name, double amount, AttributeModifier.Operation op) {
        UUID uuid = UUID.nameUUIDFromBytes(("goetypunk:" + name).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        return new AttributeModifier(uuid, "goetypunk." + name, amount, op);
    }

    private static void add(ItemAttributeModifierEvent event, Attribute attribute, double amount, String name) {
        if (attribute != null) {
            event.addModifier(attribute, mod(name, amount, AttributeModifier.Operation.ADDITION));
        }
    }

    @SubscribeEvent
    public static void onItemAttributes(ItemAttributeModifierEvent event) {
        ItemStack stack = event.getItemStack();
        if (stack.m_41619_()) {
            return;
        }
        String key = idOf(stack);

        if (WARDEN_ARMOR.contains(key)) {
            // 防御力 ×2：把本件护甲原有的 ADDITION 防御逐条翻倍
            // （不能用 MULTIPLY_BASE，四件套会叠成 ×5）
            Attribute armorAttr = ATTR_ARMOR;
            Collection<AttributeModifier> existing = new ArrayList<>(event.getModifiers().get(armorAttr));
            for (AttributeModifier m : existing) {
                event.removeModifier(armorAttr, m);
                event.addModifier(armorAttr, new AttributeModifier(m.m_22209_(), m.m_22214_(),
                        m.m_22218_() * 2.0D, m.m_22217_()));
            }
            add(event, AttributeRegistry.ELDRITCH_SPELL_POWER.get(), 0.05D, "warden_eldritch");
            add(event, ModAttributes.SPELL_POWER.get(), 0.05D, "warden_spell_power");
        } else if (ANNIHILATOR_ARMOR.contains(key)) {
            add(event, ModAttributes.CAST_DURATION.get(), 0.1D, "annihilator_cast");
            add(event, ModAttributes.SPELL_COOLDOWN.get(), 0.1D, "annihilator_cooldown");
            add(event, ModAttributes.SPELL_POWER.get(), 0.35D, "annihilator_spell_power");
            add(event, ModAttributes.SPELL_POWER_MULTIPLIER.get(), 0.15D, "annihilator_spell_power_mult");
        }
    }

    @SubscribeEvent
    public static void onLivingAttack(net.minecraftforge.event.entity.living.LivingAttackEvent event) {
        // 湮灭者全套：直接取消火焰 / 爆炸伤害（避免击退与后续判定）
        if (event.getEntity() instanceof Player player && hasFullAnnihilator(player)) {
            if (event.getSource().m_269533_(IS_FIRE)
                    || event.getSource().m_269533_(IS_EXPLOSION)) {
                event.setCanceled(true);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();

        // 监守者工具 / 监守者之剑：命中施加 5 秒黑暗 + 灵魂饥饿
        if (event.getSource().m_7639_() instanceof LivingEntity attacker) {
            ItemStack weapon = attacker.m_21205_();
            if (!weapon.m_41619_() && WARDEN_TOOLS.contains(idOf(weapon))) {
                target.m_7292_(new MobEffectInstance(DARKNESS, 100, 0));
                target.m_7292_(new MobEffectInstance(GoetyEffects.SOUL_HUNGER.get(), 100, 0));
            }
        }

        // 湮灭者全套：虚空伤害 -70%
        if (target instanceof Player player && hasFullAnnihilator(player)) {
            if ("outOfWorld".equals(event.getSource().m_19385_())) {
                event.setAmount(event.getAmount() * 0.3F);
            }
        }
    }

    @SubscribeEvent
    public static void onLivingFall(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && hasAnnihilatorBoots(player)) {
            event.setDamageMultiplier(event.getDamageMultiplier() * 0.6F);
        }
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        Player player = event.player;
        if (player.m_9236_().f_46443_ || player.f_19797_ % 20 != 0) {
            return;
        }
        if (!ItemConfig.SoulRepair.get() || !SEHelper.getSoulsContainer(player)) {
            return;
        }
        int base = ItemConfig.ItemsRepairAmount.get();
        for (ItemStack stack : player.m_6168_()) {
            if (stack.m_41619_() || !isAnnihilatorArmor(stack) || !stack.m_41768_()) {
                continue;
            }
            if (SEHelper.getSoulsAmount(player, base)) {
                stack.m_41721_(stack.m_41773_() - 1);
                SEHelper.decreaseSouls(player, base);
            }
        }
    }

    // Goety 的 setConfigurableAttributes 会在读取实体时把部分基础属性改回配置值。
    // 仅恢复被重置的那一项。其它已保存的属性和当前血量不得随区块重载改变。
    private static void restoreIfReset(AttributeInstance attribute, double configured, double factor) {
        if (attribute != null && attribute.m_22115_() == configured) {
            attribute.m_22100_(configured * factor);
        }
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().f_46443_) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob) || !(mob instanceof Enemy)) {
            return;
        }
        // 玩家自己的仆从（goetyawaken:*_servant 等）也挂在 forge:bosses 标签里，
        // 必须排除，否则召唤物会被一起翻倍，等于凭空多给玩家一支 boss 军队。
        if (mob instanceof com.Polarice3.Goety.api.entities.IOwned) {
            return;
        }
        EntityType<?> type = mob.m_6095_();
        ResourceLocation key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        if (key == null || "minecraft".equals(key.m_135827_())) {
            return;
        }
        if (!type.m_204039_(BOSSES)) {
            return;
        }
        AttributeInstance hp = mob.m_21051_(ATTR_MAX_HEALTH);
        AttributeInstance atk = mob.m_21051_(ATTR_ATTACK_DAMAGE);
        // m_128471_ = getBoolean，兼容 1.6.0 已写入的布尔标记。
        if (mob.getPersistentData().m_128471_(NBT_BOSS_BUFFED)) {
            switch (key.toString()) {
                case "goety:apostle" ->
                    restoreIfReset(hp, AttributesConfig.ApostleHealth.get(), BOSS_HEALTH_FACTOR);
                case "goety:vizier" -> {
                    restoreIfReset(hp, AttributesConfig.VizierHealth.get(), BOSS_HEALTH_FACTOR);
                    restoreIfReset(atk, AttributesConfig.VizierDamage.get(), BOSS_ATTACK_FACTOR);
                }
            }
            return;
        }
        if (hp != null) {
            // 先判断是否满血。结构在首次载入区块时也会经过这里，不能只判断刷怪蛋。
            // SRG 1.20.1 中 m_21223_ 是当前生命，m_21233_ 才是生效后的生命上限。
            float previousMax = mob.m_21233_();
            boolean full = previousMax > 0.0F && mob.m_21223_() >= previousMax;
            hp.m_22100_(hp.m_22115_() * BOSS_HEALTH_FACTOR);
            if (full) {
                mob.m_21153_(mob.m_21233_());
            }
        }
        if (atk != null) {
            atk.m_22100_(atk.m_22115_() * BOSS_ATTACK_FACTOR);
        }
        mob.getPersistentData().m_128379_(NBT_BOSS_BUFFED, true);
    }

    /** 给所有静态注册用的入口（仅供 ServantsMod 调用，防止未使用告警）。 */
    public static List<String> trackedArmor() {
        List<String> all = new ArrayList<>(WARDEN_ARMOR);
        all.addAll(ANNIHILATOR_ARMOR);
        return all;
    }
}
