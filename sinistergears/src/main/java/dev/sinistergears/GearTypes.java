package dev.sinistergears;

import com.Polarice3.Goety.api.magic.SpellType;
import net.minecraft.world.entity.MobType;

/** Goety uses an extensible enum for spells and shared MobType instances for creatures. */
public final class GearTypes {
    public static final SpellType SPELL = SpellType.create("SINISTERGEARS_GEAR", "gear");
    public static final MobType MOB = new MobType();

    private GearTypes() {}

    // Load the enum entry on both logical sides before any of our foci are registered.
    static void init() {}
}
