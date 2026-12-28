package dev.sinistergears;

import com.Polarice3.Goety.utils.MobUtil;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.EnumSet;

/** The king never acquires an attack target. His fear is independent of the decree clock. */
final class KingRetreatGoal extends Goal {
    private static final double NOTICE=8, SAFE=12;
    private static final int[] ANGLES={0,32,-32,58,-58,78,-78};
    private final CourtServant king;
    private LivingEntity danger;
    private Path escape;
    private int retry, nextScan;

    KingRetreatGoal(CourtServant king) {
        this.king=king;
        setFlags(EnumSet.of(Flag.MOVE,Flag.LOOK));
    }
    private boolean threat(LivingEntity other) {
        if (other==king || !other.isAlive() || other.isSpectator() || other.level()!=king.level()
                || other.getUUID().equals(king.getOwnerId()) || king.isAlliedTo(other) || MobUtil.areAllies(king,other)
                || other instanceof OwnableEntity pet && king.getOwnerId()!=null && king.getOwnerId().equals(pet.getOwnerUUID()))
            return false;
        return other==king.getLastHurtByMob() || other instanceof Enemy
                || other instanceof Mob m && m.getTarget()!=null &&
                    (m.getTarget()==king || m.getTarget().getUUID().equals(king.getOwnerId()))
                || MobUtil.isOwnedTargetable(king,other);
    }
    private LivingEntity nearest() {
        return king.level().getEntitiesOfClass(LivingEntity.class,king.getBoundingBox().inflate(NOTICE,4,NOTICE),
                e -> king.distanceToSqr(e)<=NOTICE*NOTICE && threat(e) && king.hasLineOfSight(e)).stream()
                .min(Comparator.comparingDouble(king::distanceToSqr)).orElse(null);
    }
    private Path choose() {
        Vec3 away=king.position().subtract(danger.position()).multiply(1,0,1);
        return route(king,away,Math.min(10,SAFE+1-away.length()));
    }
    static Path route(CourtServant king,Vec3 away,double far) {
        if (away.lengthSqr()<.001) away=Vec3.directionFromRotation(0,king.getYRot());
        away=away.normalize();
        // Prefer a straight path, then flank around a wall. Do not select unloaded
        // terrain or an unreachable point above a drop just because it is far away.
        Path backup=null;
        double best=1;
        for (double range : new double[]{far,Math.min(far,4)}) for (int angle : ANGLES) {
            Vec3 offset=away.yRot((float)Math.toRadians(angle)).scale(range);
            Vec3 end=king.position().add(offset);
            if (!king.level().hasChunkAt(BlockPos.containing(end))) continue;
            Path path=king.getNavigation().createPath(end.x,end.y,end.z,0);
            if (path==null || path.getEndNode()==null || path.getNodeCount()<2) continue;
            Vec3 delta=path.getEntityPosAtNode(king,path.getNodeCount()-1).subtract(king.position());
            if (Math.abs(delta.y)>2.1 || delta.dot(away)<=.4 || !KingEscapeGoal.safePath(king,path)) continue;
            if (path.canReach()) return path;
            if (delta.dot(away)>best) {
                backup=path;
                best=delta.dot(away);
            }
        }
        return backup;
    }
    @Override public boolean canUse() {
        if (king.isPassenger() || king.pacified() || king.tickCount<nextScan) return false;
        nextScan=king.tickCount+5;
        danger=nearest();
        return danger!=null && (escape=choose())!=null;
    }
    @Override public boolean canContinueToUse() {
        return !king.isPassenger() && !king.pacified() && danger!=null && threat(danger)
                && king.distanceToSqr(danger)<SAFE*SAFE && !king.getNavigation().isDone();
    }
    @Override public void start() {
        retry=king.tickCount+10;
        king.getNavigation().moveTo(escape,1.34);
    }
    @Override public void tick() {
        if (king.tickCount<retry) return;
        retry=king.tickCount+10;
        LivingEntity nearer=nearest();
        if (nearer!=null) danger=nearer;
        Path next=choose();
        if (next!=null) king.getNavigation().moveTo(next,1.34);
    }
    @Override public void stop() {
        king.getNavigation().stop();
        escape=null;
        danger=null;
    }
}
