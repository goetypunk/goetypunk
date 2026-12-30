package dev.sinistergears;

import com.simibubi.create.api.stress.BlockStressValues;
import com.simibubi.create.content.kinetics.base.GeneratingKineticBlockEntity;
import com.simibubi.create.content.kinetics.base.IRotate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;

import java.util.List;

/** Both gears consume the same number of shaft revolutions per SE. */
public final class SoulEngineEntity extends GeneratingKineticBlockEntity {
    public static final int LOW_RPM=32, HIGH_RPM=64, SU_PER_RPM=64, UNITS_PER_SOUL=100;
    private static final String HINT="hint.sinistergears.engine.";
    private boolean boosted;
    private int generated,credit;
    private String status="disconnected";

    public SoulEngineEntity(BlockPos pos,BlockState state) {
        super(SinisterGears.ENGINE_BE.get(),pos,state);
    }

    static void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            var block=SinisterGears.ENGINE.get();
            BlockStressValues.CAPACITIES.register(block,() -> SU_PER_RPM);
            BlockStressValues.RPM.register(block,new BlockStressValues.GeneratedRpm(HIGH_RPM,true));
        });
    }

    private int selected() { return boosted ? HIGH_RPM : LOW_RPM; }
    @Override public float getGeneratedSpeed() { return generated; }

    @Override public void initialize() {
        super.initialize();
        if (!level.isClientSide && generated!=0 && !hasSource()) updateGeneratedRotation();
    }

    private String intake(ServerLevel world,int use) {
        if (world.hasNeighborSignal(worldPosition)) return "paused";
        var top=worldPosition.above();
        var driven=world.getBlockState(top);
        if (!(driven.getBlock() instanceof IRotate output) ||
                !output.hasShaftTowards(world,top,driven,Direction.DOWN)) return "disconnected";
        // Never start against an already counter-rotating drive.
        if (hasSource() && getTheoreticalSpeed()<0) return "reverse";
        if (credit>=use) return "running";
        boolean found=false;
        for (Direction side:Direction.Plane.HORIZONTAL) {
            BlockPos neighbor=worldPosition.relative(side);
            if (!world.hasChunkAt(neighbor) || !(world.getBlockEntity(neighbor) instanceof ReliquaryEntity tank)) continue;
            found=true;
            if (tank.souls()<1) continue;
            // Reserve exactly one SE before the first powered tick. A stopped shaft
            // holds this paid credit, even when unloaded or shifted to another gear.
            tank.change(-1);
            credit+=UNITS_PER_SOUL;
            setChanged();
            return "running";
        }
        return found ? "empty" : "missing";
    }

    @Override public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel world) || isRemoved()) return;
        int use=selected()/LOW_RPM;
        String next=intake(world,use);
        int target=next.equals("running") ? selected() : 0;
        if (generated!=target) {
            generated=target;
            updateGeneratedRotation();
            if (isRemoved()) return;
        }
        boolean lit=generated!=0 && getSpeed()!=0;
        if (lit) {
            credit-=use;
            setChanged();
        } else if (generated!=0) {
            // Keep the advertised capacity so Create can recover when a load is
            // disconnected. A stalled engine consumes no more of its stored charge.
            next="overloaded";
        }
        var state=getBlockState();
        if (state.getValue(BlockStateProperties.LIT)!=lit)
            world.setBlock(worldPosition,state.setValue(BlockStateProperties.LIT,lit),3);
        if (!status.equals(next)) {
            status=next;
            notifyUpdate();
        }
    }

    private Component setting() {
        int rpm=selected();
        return Component.translatable(HINT+(boosted ? "high" : "low"),rpm,rpm*SU_PER_RPM);
    }

    InteractionResult shift(Player player) {
        boosted=!boosted;
        level.playSound(null,worldPosition,SoundEvents.IRON_TRAPDOOR_CLOSE,SoundSource.BLOCKS,.38f,boosted?1.38f:.78f);
        player.displayClientMessage(setting().copy().withStyle(ChatFormatting.AQUA),true);
        notifyUpdate();
        return InteractionResult.CONSUME;
    }

    @Override public boolean addToGoggleTooltip(List<Component> lines,boolean sneak) {
        super.addToGoggleTooltip(lines,sneak);
        lines.add(setting().copy().withStyle(ChatFormatting.AQUA));
        // Read synchronized tank amounts only while someone is inspecting the
        // engine. A shared box can also be supplying other machines.
        int reserve=0, boxes=0;
        if (level!=null) for (Direction side:Direction.Plane.HORIZONTAL) {
            BlockPos neighbor=worldPosition.relative(side);
            if (level.hasChunkAt(neighbor) && level.getBlockEntity(neighbor) instanceof ReliquaryEntity tank) {
                reserve+=tank.souls();
                boxes++;
            }
        }
        if (boxes>0) lines.add(Component.translatable(HINT+"reserve",boxes,reserve).withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(HINT+status).withStyle(
                status.equals("running") ? ChatFormatting.GRAY : ChatFormatting.GOLD));
        return true;
    }

    @Override protected void write(CompoundTag tag,boolean clientPacket) {
        super.write(tag,clientPacket);
        tag.putBoolean("Boosted",boosted);
        tag.putInt("SoulCredit",credit);
        tag.putInt("EngineRPM",generated);
        if (clientPacket) tag.putString("EngineStatus",status);
    }
    @Override protected void read(CompoundTag tag,boolean clientPacket) {
        boosted=tag.getBoolean("Boosted");
        credit=Mth.clamp(tag.getInt("SoulCredit"),0,UNITS_PER_SOUL+1);
        int rpm=tag.getInt("EngineRPM");
        generated=(rpm==LOW_RPM || rpm==HIGH_RPM) ? rpm : 0;
        if (clientPacket && tag.contains("EngineStatus")) status=tag.getString("EngineStatus");
        super.read(tag,clientPacket);
    }
}
