package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Preview the next wheel stroke. The actual displacement is still resolved by
 * Entity.move, including a one-block step and all entity/block collisions. */
final class RamCourse {
    private RamCourse() {}

    static boolean clear(CourtServant cart,Vec3 heading,Vec3 step) {
        var world=cart.level();
        AABB swept=cart.getBoundingBox().expandTowards(step).deflate(1.e-5);
        if (!world.getWorldBorder().isWithinBounds(swept) || !world.hasChunksAt(
                BlockPos.containing(swept.minX,swept.minY,swept.minZ),
                BlockPos.containing(swept.maxX,swept.maxY+1,swept.maxZ))) return false;
        // A step must leave room for the whole chassis and roof. A wall, a
        // fence or a low lintel therefore ends the run without phasing through.
        if (world.getBlockCollisions(cart,swept).iterator().hasNext()
                && world.getBlockCollisions(cart,swept.move(0,1,0)).iterator().hasNext()) return false;
        // A 2.56-block wheelbase can span a one-cell joint. Check between
        // ticks too: at full speed the centre can skip an entire sampling pad.
        Vec3 end=cart.position().add(step);
        if (floor(cart,end) && floor(cart,cart.position().add(step.scale(.5)))) return true;
        Vec3 probe=heading.scale(.125/Math.max(Math.abs(heading.x),Math.abs(heading.z)));
        Vec3 gap=floor(cart,end) ? cart.position().add(step.scale(.5)) : end;
        // Count a continuous gap on BOTH sides of the centre. Counting only
        // the distance left to the far bank would also allow wider ravines.
        int missing=1;
        for (int sign:new int[]{1,-1}) {
            for (int n=1;!floor(cart,gap.add(probe.scale(n*sign)));n++)
                if (++missing>8) return false;
        }
        return true;
    }

    private static boolean floor(CourtServant cart,Vec3 at) {
        if (!cart.level().hasChunkAt(BlockPos.containing(at))) return false;
        var probe=new AABB(at.x-.015,at.y-1.06,at.z-.015,at.x+.015,at.y+.02,at.z+.015);
        return cart.level().getBlockCollisions(cart,probe).iterator().hasNext();
    }
}
