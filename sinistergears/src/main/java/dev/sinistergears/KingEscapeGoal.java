package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;

/** Short emergency run, above normal avoidance and owner following. Never
 * changes orders, sets an attack target, or suspends the King's decree. */
final class KingEscapeGoal extends Goal {
    private static final int RUN_TICKS=70;
    private static final double SPEED=1.48;
    private static final int[] TURNS={0,45,-45,90,-90,135,-135,180};
    private final CourtServant king;
    private Vec3 incident,source,step;
    private int until,replan;
    private boolean burning,buried,water;

    KingEscapeGoal(CourtServant king) {
        this.king=king;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }

    void alarm(DamageSource harm) {
        // A projectile may be at the King's feet. Run away from the shooter.
        Vec3 at=harm.getEntity()!=null ? harm.getEntity().position() : harm.getSourcePosition();
        boolean heat=harm.is(DamageTypeTags.IS_FIRE) || king.isOnFire();
        boolean wall=harm.is(DamageTypes.IN_WALL) || king.isInWall();
        // Keep the original direction through periodic burn damage. Do not
        // remember the burning King's new position as another fire each second.
        if (at==null && heat && burning && !wall && king.tickCount<until) return;
        incident=king.position();
        source=at!=null ? at : nearbyCause(wall);
        burning=heat;
        buried=wall;
        until=king.tickCount+RUN_TICKS;
        replan=0;
    }

    private Vec3 nearbyCause(boolean wall) {
        if (wall) {
            for (var shape:king.level().getBlockCollisions(king,king.getBoundingBox().deflate(.001)))
                if (shape.bounds().intersects(king.getBoundingBox())) return shape.bounds().getCenter();
        }
        Vec3 point=hazard(king,king.getBoundingBox().inflate(.35,.05,.35));
        return point==null ? king.position() : point;
    }

    private static boolean harmful(BlockState state) {
        return state.is(BlockTags.FIRE) || state.getFluidState().is(FluidTags.LAVA)
                || state.is(Blocks.MAGMA_BLOCK) || CampfireBlock.isLitCampfire(state)
                || state.is(Blocks.CACTUS) || state.is(Blocks.SWEET_BERRY_BUSH)
                || state.is(Blocks.WITHER_ROSE) || state.is(Blocks.POWDER_SNOW);
    }

    private static Vec3 hazard(CourtServant king,AABB box) {
        BlockPos lo=BlockPos.containing(box.minX,box.minY-.025,box.minZ);
        BlockPos hi=BlockPos.containing(box.maxX,box.maxY,box.maxZ);
        if (!king.level().hasChunksAt(lo,hi) || !king.level().getWorldBorder().isWithinBounds(box)) return box.getCenter();
        for (var pos:BlockPos.betweenClosed(lo,hi)) {
            if (harmful(king.level().getBlockState(pos))) return Vec3.atCenterOf(pos);
        }
        return null;
    }

    static boolean safePath(CourtServant king,Path path) {
        // Wide sleeves can touch a hazard in the neighbouring column even
        // when the navigator's centre line is dry.
        for (int i=1;i<path.getNodeCount();i++) {
            Vec3 node=path.getEntityPosAtNode(king,i);
            var box=king.getBoundingBox().move(node.subtract(king.position())).deflate(.002);
            if (hazard(king,box)!=null) return false;
        }
        return true;
    }

    private Vec3 direction() {
        Vec3 away=king.position().subtract(source).multiply(1,0,1);
        return away.lengthSqr()<.001 ? Vec3.directionFromRotation(0,king.getYRot()) : away.normalize();
    }

    /** Walk out of an overlapping block or fire before asking the pathfinder
     * for a long route. A path starting inside a solid is often empty. */
    private Vec3 localExit() {
        AABB start=king.getBoundingBox().deflate(.002);
        Vec3 preferred=direction();
        for (double d=.5;d<=3.5;d+=.5) for (int angle:TURNS) {
            Vec3 delta=preferred.yRot((float)Math.toRadians(angle)).scale(d);
            AABB end=start.move(delta);
            if (hazard(king,end)!=null || !king.level().noCollision(king,end)) continue;
            // A collision already enclosing the King can be walked out of.
            // A second wall and an unsupported drop must still stop him.
            boolean clear=true;
            for (var obstacle:king.level().getBlockCollisions(king,start.expandTowards(delta))) {
                if (!start.intersects(obstacle.bounds())) { clear=false; break; }
            }
            if (!clear) continue;
            for (double step=.5;step<=d;step+=.5) {
                var feet=king.position().add(delta.scale(step/d));
                var floor=new AABB(feet.x-.2,feet.y-1.05,feet.z-.2,feet.x+.2,feet.y,feet.z+.2);
                if (!king.level().getBlockCollisions(king,floor).iterator().hasNext()) { clear=false; break; }
            }
            if (clear) return king.position().add(delta);
        }
        return null;
    }

    private Path findWater() {
        int searches=0;
        for (BlockPos p:BlockPos.withinManhattan(king.blockPosition(),7,2,7)) {
            if (!king.level().hasChunkAt(p) || !king.level().getFluidState(p).is(FluidTags.WATER)
                    || !king.level().getBlockState(p.below()).isSolid()
                    || !king.level().getFluidState(p.above()).isEmpty()) continue;
            // Only a shallow, reachable edge. Never dive toward an underground pool.
            Path path=king.getNavigation().createPath(p.immutable(),0);
            if (path!=null && path.canReach() && path.getNodeCount()>=2 && safePath(king,path)) return path;
            if (++searches>=6) break;
        }
        return null;
    }

    private void plan() {
        king.getNavigation().stop();
        replan=king.tickCount+10;
        water=false;
        step=null;
        if (buried || king.isInWall() || hazard(king,king.getBoundingBox().deflate(.002))!=null) {
            step=localExit();
            if (step!=null) return;
        }
        Path path=burning && king.isOnFire() ? findWater() : null;
        water=path!=null;
        if (path==null) path=KingRetreatGoal.route(king,direction(),7);
        if (path!=null) king.getNavigation().moveTo(path,SPEED);
    }

    @Override public boolean canUse() {
        return king.tickCount<until && !king.isPassenger() && !king.pacified();
    }
    @Override public boolean canContinueToUse() { return canUse(); }
    @Override public boolean requiresUpdateEveryTick() { return true; }
    @Override public void start() { plan(); }
    @Override public void tick() {
        if (replan==0) plan();
        if (burning && king.isInWaterOrRain() && !king.isInWall()) {
            until=0;
            king.getNavigation().stop();
            return;
        }
        if (step!=null) {
            if (step.subtract(king.position()).horizontalDistanceSqr()>.04 && king.tickCount<replan) {
                king.getMoveControl().setWantedPosition(step.x,step.y,step.z,SPEED);
                return;
            }
            buried=king.isInWall();
            plan();
            return;
        }
        if (!water && incident.distanceToSqr(king.position())>=36 && !king.isInWall()) {
            until=0;
            king.getNavigation().stop();
        } else if (king.tickCount>=replan && (king.getNavigation().isDone() || king.horizontalCollision || king.isInWall())) {
            plan();
        }
    }
    @Override public void stop() {
        king.getNavigation().stop();
        step=null;
    }
}
