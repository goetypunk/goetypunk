package dev.sinistergears;

import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.registries.RegistryObject;

/** All statistics are base values, before Goety equipment, difficulty or effects. */
public enum CourtPiece {
    SOLDIER("cursed_soldier", 44, 8, 0.26, 9, 0, 0, .82f, 2.08f, 2.15, .20),
    KNIGHT("ominous_knight", 100, 16, 0.42, 20, 0, 6, 1.45f, 3.45625f, 3.15, .50),
    BISHOP("profane_bishop", 76, 11, 0.24, 0, 13, 6, .96f, 2.78f, 0, .30),
    CHARIOT("soul_chariot", 180, 20, 0.36, 28, 0, 6, 2.56f, 2.46f, 0, .90),
    QUEEN("iron_queen", 260, 24, 0.28, 40, 20, 2, 1.20f, 3.84f, 3.0, .95),
    // At rest the two vambraces span 1.615 blocks and the crown reaches 3.109.
    // Round outwards to sixteenths. Gestures never resize a moving hitbox.
    KING("false_king", 60, 10, 0.23, 0, 0, 2, 1.625f, 3.125f, 0, .40);

    public final String id;
    public final int health, armor, melee, shot, limit;
    public final double speed, reach, knockbackResistance;
    public final float width, height;
    public final RegistryObject<EntityType<CourtServant>> type;

    CourtPiece(String id, int health, int armor, double speed, int melee, int shot, int limit,
               float width, float height, double reach, double knockbackResistance) {
        this.id = id;
        this.health = health;
        this.armor = armor;
        this.speed = speed;
        this.melee = melee;
        this.shot = shot;
        this.limit = limit;
        this.width = width;
        this.height = height;
        this.reach = reach;
        this.knockbackResistance = knockbackResistance;
        this.type = SinisterGears.ENTITIES.register(id, () ->
                EntityType.Builder.<CourtServant>of(this::create, MobCategory.CREATURE)
                        .sized(width, height).clientTrackingRange(10).updateInterval(2).build(SinisterGears.id(id).toString()));
    }

    private CourtServant create(EntityType<CourtServant> type,Level level) {
        return switch (this) {
            case KNIGHT -> new KnightServant(type,level);
            case QUEEN -> new QueenServant(type,level);
            default -> new CourtServant(type,level,this);
        };
    }

    public Component title() { return Component.translatable("entity.sinistergears." + id); }
    public ResourceLocation repairMaterial() {
        return switch (this) {
            case SOLDIER, KNIGHT -> new ResourceLocation("goety","cursed_ingot");
            case BISHOP -> new ResourceLocation("minecraft","gold_ingot");
            case CHARIOT, QUEEN, KING -> new ResourceLocation("goety","dark_ingot");
        };
    }

    private AttributeSupplier attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, health)
                .add(Attributes.ARMOR, armor)
                .add(Attributes.ARMOR_TOUGHNESS, this == QUEEN ? 8 : this == CHARIOT ? 5 : 0)
                .add(Attributes.ATTACK_DAMAGE, melee == 0 ? shot : melee)
                .add(Attributes.ATTACK_KNOCKBACK, this == CHARIOT ? 2 : .45)
                .add(Attributes.KNOCKBACK_RESISTANCE, knockbackResistance)
                .add(Attributes.MOVEMENT_SPEED, speed)
                .add(Attributes.FOLLOW_RANGE, 36)
                .build();
    }

    public static void registerAttributes(EntityAttributeCreationEvent event) {
        for (var piece : values()) event.put(piece.type.get(), piece.attributes());
        event.put(RuinSentry.TYPE.get(), SOLDIER.attributes());
    }
}
