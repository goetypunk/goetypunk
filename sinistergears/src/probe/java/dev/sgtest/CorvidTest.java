package dev.sgtest;

import dev.sinistergears.CorvidEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class CorvidTest {
    private static CorvidEntity bird(ServerLevel level, ServerPlayer player) {
        return level.getEntitiesOfClass(CorvidEntity.class, player.getBoundingBox().inflate(32),
                b -> player.getUUID().equals(b.getOwnerId())).stream().findFirst().orElseThrow();
    }

    public static void begin(ServerLevel level, ServerPlayer player, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.BARREL.defaultBlockState());
        float yaw = player.getYHeadRot(), pitch = player.getXRot();
        Vec3 d = Vec3.atCenterOf(pos).subtract(player.getEyePosition());
        try {
            player.setYHeadRot((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            player.setXRot((float) Math.toDegrees(Math.atan2(-d.y, d.horizontalDistance())));
            if (!CorvidEntity.summon(level, player)) throw new AssertionError("Corvid summon failed");
        } finally {
            player.setYHeadRot(yaw);
            player.setXRot(pitch);
        }
        CorvidEntity bird = bird(level, player);
        if (!pos.equals(bird.getBoundPos())) throw new AssertionError("Expected station " + pos + " got " + bird.getBoundPos() + " eye distance " + d.length());
        CompoundTag nbt = new CompoundTag();
        ((Mob) bird).addAdditionalSaveData(nbt);
        bird.setFollowing();
        ((Mob) bird).readAdditionalSaveData(nbt);
        if (!pos.equals(bird.getBoundPos())) throw new AssertionError("Lost station after saving");
        ItemEntity item = new ItemEntity(level, pos.getX() + 4.5, pos.getY() + 1.25, pos.getZ() + 0.5,
                new ItemStack(Items.AMETHYST_SHARD, 9), 0, 0, 0);
        item.setNoGravity(true);
        item.setNoPickUpDelay();
        level.addFreshEntity(item);
        System.out.println("SG CORVID START " + ((Mob) bird).position() + " -> " + item.position() + " -> " + pos);
    }

    public static void check(ServerLevel level, ServerPlayer player, BlockPos pos) {
        CorvidEntity bird = bird(level, player);
        Container bin = (Container) level.getBlockEntity(pos);
        int total = bin.countItem(Items.AMETHYST_SHARD);
        Mob mob = bird;
        System.out.println("SG CORVID RESULT " + total + " pos=" + mob.position() + " cargo=" + bird.cargo()
                + " guard=" + bird.getBoundPos() + " target=" + mob.getTarget() + " path=" + mob.getNavigation().getPath());
        if (total != 9 || !bird.cargo().isEmpty()) throw new AssertionError("Corvid didn't deliver 9 shards");
    }
}
