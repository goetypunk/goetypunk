package dev.sinistergears;

import com.Polarice3.Goety.utils.MobUtil;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Short, walkable firing lanes. A bolt has its own cooldown independent of the feet. */
final class BishopFootwork {
    // 1.9.0 stored this base value on each existing bishop. The first
    // impulse of an evasive step must scale with the new pace too.
    static final double OLD_SPEED=.24;
    private static final double DODGE_IMPULSE=.415*CourtPiece.BISHOP.speed/OLD_SPEED;
    private final CourtServant bishop;
    private int side, nextStep, nextScan, hurtAt;
    private boolean retreating;

    BishopFootwork(CourtServant bishop) {
        this.bishop=bishop;
        side=(bishop.getId()&1)==0 ? 1 : -1;
        hurtAt=bishop.getLastHurtByMobTimestamp();
    }

    // At width .96 the navigator's waypoint tolerance can equal the
    // distance between a block centre and its waypoint exactly. The move
    // controller aims at the centre, but a strict < keeps the old node alive.
    // Consume only an already reached node, never a step up or a corner.
    static void reached(CourtServant bishop,Path path) {
        if (path==null || path.isDone() || !bishop.onGround()) return;
        Vec3 delta=path.getNextEntityPos(bishop).subtract(bishop.position());
        if (Math.abs(delta.y)<.13 && delta.horizontalDistanceSqr()<.23*.23) path.advance();
    }

    void tick(LivingEntity target) {
        int now=bishop.tickCount;
        Vec3 line=target.position().subtract(bishop.position()).multiply(1,0,1);
        double range=line.length();
        Vec3 forward=range>.01 ? line.scale(1/range) : Vec3.directionFromRotation(0,bishop.getYRot());
        Vec3 lateral=new Vec3(forward.z,0,-forward.x);
        boolean hurt=hurtAt!=bishop.getLastHurtByMobTimestamp();
        hurtAt=bishop.getLastHurtByMobTimestamp();
        Vec3 evade=null;
        if (now>=nextScan) {
            evade=incoming();
            nextScan=now+(evade==null ? 3 : 9);
        }
        boolean close=range<7;
        if (evade==null && !hurt && now<nextStep && (!close || retreating)) return;
        retreating=close;
        // Don't resume a previous chase into the attacker when both flanks are blocked.
        bishop.getNavigation().stop();
        if (evade!=null && (sidestep(evade) || sidestep(evade.scale(-1)))) {
            nextStep=now+11;
            return;
        }
        // Open distance in melee, circle at medium range and close the gap
        // near the limit of our shot. Reverse the sidestep on each traverse.
        double advance=close ? -3.4 : range>16 ? 3 : 0;
        double width=close ? 2.4 : 3.8;
        double speed=close || hurt ? 1.22 : .96;
        for (int sign:new int[]{side,-side}) {
            if (walk(lateral.scale(sign*width).add(forward.scale(advance)),speed)) {
                side=-sign;
                nextStep=now+16;
                return;
            }
        }
        // A wall behind the bishop can invalidate both diagonal retreats.
        // Try the space along the wall before giving up. Commit to that side
        // long enough to get round the attacker instead of doubling back.
        if (advance!=0 && walk(forward.scale(advance),speed)) {
            nextStep=now+10;
            return;
        }
        if (close) {
            for (int sign:new int[]{side,-side}) {
                Vec3 slide=lateral.scale(sign*4);
                if (walk(slide.add(forward.scale(-1.5)),speed) || walk(slide,speed)) {
                    side=sign;
                    nextStep=now+22;
                    return;
                }
            }
        }
        if (!walk(lateral.scale(side*2),speed)) walk(lateral.scale(-side*2),speed);
        nextStep=now+10;
    }

    private boolean sidestep(Vec3 out) {
        if (!bishop.onGround()) return false;
        // A path may begin by returning to the centre of the current block.
        // Check the direct first stride separately, including the ground below
        // both shoes. Never dash into a wall, through another mob or off a ledge.
        var world=bishop.level();
        var feet=bishop.getBoundingBox();
        var lane=feet.expandTowards(out.scale(1.38)).deflate(.005);
        if (KingEscapeGoal.hazard(bishop,lane)!=null || !world.noCollision(bishop,lane)) return false;
        for (int i=1;i<=4;i++) {
            var support=feet.deflate(.29,0,.29).move(out.scale(i*.345)).move(0,-.16,0);
            if (!world.getBlockCollisions(bishop,support).iterator().hasNext()) return false;
        }
        if (!walk(out.scale(3.5),1.34) && !walk(out.scale(1.9),1.34)) return false;
        // Accelerate out of the missile's line. Regular drag and collision
        // still apply, and the step cannot be repeated during these nine ticks.
        Vec3 v=bishop.getDeltaMovement();
        if (v.horizontalDistanceSqr()<.16) {
            bishop.setDeltaMovement(v.multiply(.22,1,.22).add(out.scale(DODGE_IMPULSE)));
            bishop.hasImpulse=true;
        }
        return true;
    }

    private boolean walk(Vec3 direction,double speed) {
        Vec3 end=bishop.position().add(direction);
        var nav=bishop.getNavigation();
        var path=nav.createPath(end.x,end.y,end.z,0);
        if (path==null || !path.canReach() || path.getNodeCount()<2 || path.getNodeCount()>8) return false;
        for (int i=1;i<path.getNodeCount();i++) {
            Vec3 point=path.getEntityPosAtNode(bishop,i);
            if (Math.abs(point.y-bishop.getY())>1.1 || !bishop.level().getWorldBorder().isWithinBounds(
                    bishop.getBoundingBox().move(point.subtract(bishop.position())))) return false;
        }
        if (!KingEscapeGoal.safePath(bishop,path)) return false;
        reached(bishop,path);
        return nav.moveTo(path,speed);
    }

    /** Move away from the track of a crossing missile, even when its shooter
     * is not the current target. Ignore friendly shots and arrows in the ground. */
    private Vec3 incoming() {
        var box=bishop.getBoundingBox();
        Vec3 best=null;
        double soonest=9;
        for (var shot:bishop.level().getEntitiesOfClass(Projectile.class,box.inflate(10,5,10))) {
            var owner=shot.getOwner();
            Vec3 v=shot.getDeltaMovement();
            if (owner==bishop || v.horizontalDistanceSqr()<.02 || owner!=null &&
                    (owner.getUUID().equals(bishop.getOwnerId()) || bishop.isAlliedTo(owner)
                    || owner instanceof LivingEntity living && MobUtil.areAllies(bishop,living))) continue;
            var hit=box.inflate(.4+shot.getBbWidth()*.5).clip(shot.position(),shot.position().add(v.scale(soonest)));
            if (hit.isEmpty() || !bishop.clearRay(shot.position(),hit.get())) continue;
            soonest=shot.position().distanceTo(hit.get())/v.length();
            Vec3 normal=new Vec3(v.z,0,-v.x).normalize();
            double offset=bishop.position().subtract(shot.position()).dot(normal);
            best=normal.scale(Math.abs(offset)<.01 ? side : Math.signum(offset));
        }
        return best;
    }
}
