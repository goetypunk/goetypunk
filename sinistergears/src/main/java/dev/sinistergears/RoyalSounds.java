package dev.sinistergears;

import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

final class RoyalSounds {
    static final DeferredRegister<SoundEvent> SOUNDS =
            DeferredRegister.create(ForgeRegistries.SOUND_EVENTS,SinisterGears.ID);
    static final RegistryObject<SoundEvent> REIGN=event("crown_reign"), MADNESS=event("crown_madness"),
            TURN=event("crown_turn"),
            WIND=event("crown_ratchet"), BEAM=event("crown_laser"), IMPACT=event("crown_crash"),
            BOLT=event("crown_release"),
            MOVE=event("counterking.move"), LAND=event("counterking.land"),
            STRIKE=event("counterking.strike"), SHATTER=event("counterking.shatter");
    private static RegistryObject<SoundEvent> event(String name){
        return SOUNDS.register(name,()->SoundEvent.createVariableRangeEvent(SinisterGears.id(name)));
    }
    private RoyalSounds(){}
}
