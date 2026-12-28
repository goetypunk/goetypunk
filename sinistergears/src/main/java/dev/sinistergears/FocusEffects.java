package dev.sinistergears;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class FocusEffects {
    private static final DustParticleOptions BRASS = new DustParticleOptions(new Vector3f(1f, 0.62f, 0.21f), 1.35f);
    private static final DustParticleOptions VIOLET = new DustParticleOptions(new Vector3f(0.63f, 0.24f, 1f), 1.15f);

    private FocusEffects() {}

    /** Two colours mark the leading teeth and the following soul-fire vanes. */
    static void rotor(ServerLevel level, Vec3 center, double radius, int direction) {
        for (int i = 0; i < 32; ++i) {
            double angle = direction * i * (2 * Math.PI / 32);
            double x = Math.cos(angle);
            double z = Math.sin(angle);
            boolean tooth = i % 4 < 2;
            double r = radius * (tooth ? 1 : 0.82);
            level.sendParticles(tooth ? BRASS : VIOLET, center.x + x * r, center.y, center.z + z * r,
                    2, 0.065, 0.05, 0.065, 0);
            if (i % 4 == 0) {
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, center.x + x * radius * 0.64, center.y,
                        center.z + z * radius * 0.64, 0, -direction * z, 0.06, direction * x, 0.24);
            }
        }
    }

    static void arc(ServerLevel level, Vec3 eye, Vec3 target, boolean electric) {
        int samples = Math.min(16, (int) Math.ceil(eye.distanceTo(target) * 2));
        for (int i = 1; i < samples; i++) {
            Vec3 point = eye.lerp(target, (double) i / samples);
            level.sendParticles(electric ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.SOUL_FIRE_FLAME,
                    point.x, point.y, point.z, 1, 0.05, 0.05, 0.05, 0);
        }
    }
}
