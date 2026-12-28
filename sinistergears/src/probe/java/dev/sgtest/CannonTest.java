package dev.sgtest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import dev.sinistergears.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** A barrel full of real ingredients, gunpowder and an uploaded .nbt per Schematicannon. */
final class CannonTest {
    private final BlockPos[] floor=new BlockPos[6];
    private final SchematicannonBlockEntity[] guns=new SchematicannonBlockEntity[6];
    private final BarrelBlockEntity[] materials=new BarrelBlockEntity[6];
    private BlockPos restoredHeart,proxy;
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private void arm(ServerLevel world,BlockPos origin,int n) {
        CourtPiece kind=CourtPiece.values()[n];
        BlockPos at=origin.offset(-3+n%3*13,-16,-15-n/3*15);
        floor[n]=at;
        for(int x=-1;x<=7;x++)for(int z=-1;z<=3;z++)
            world.setBlockAndUpdate(at.offset(x,-1,z),Blocks.SMOOTH_STONE.defaultBlockState());
        BlockPos cannon=at.offset(3,0,6);
        world.setBlockAndUpdate(cannon.east(),Blocks.BARREL.defaultBlockState());
        var box=(BarrelBlockEntity)world.getBlockEntity(cannon.east());
        materials[n]=box;
        var count=new LinkedHashMap<Block,Integer>();
        for(var c:CourtFormation.of(kind).cells)count.merge(c.material(),1,Integer::sum);
        int slot=0;
        for(var entry:count.entrySet())box.setItem(slot++,new ItemStack(entry.getKey(),entry.getValue()));
        world.setBlockAndUpdate(cannon,AllBlocks.SCHEMATICANNON.getDefaultState());
        var gun=(SchematicannonBlockEntity)world.getBlockEntity(cannon);
        guns[n]=gun;
        String file="sg_0"+(n+1)+"_"+kind.id+".nbt";
        var print=SchematicItem.create(world,file,"sg_probe");
        var tag=print.getOrCreateTag();
        tag.putBoolean("Deployed",true);
        tag.put("Anchor",NbtUtils.writeBlockPos(at));
        gun.findInventories();
        gun.inventory.setStackInSlot(0,print);
        gun.inventory.setStackInSlot(4,new ItemStack(Items.GUNPOWDER,4));
        gun.state=SchematicannonBlockEntity.State.RUNNING;
        gun.setChanged();
        System.out.println("SG PRINT START "+kind+" "+tag);
    }
    private void validate(ServerLevel world,int n){
        var kind=CourtPiece.values()[n];
        var gun=guns[n];
        BlockPos heart=null;
        for(BlockPos b:BlockPos.betweenClosed(floor[n],floor[n].offset(6,8,2))){
            if(world.getBlockState(b).is(SinisterGears.HEART.get())){
                check(heart==null,"multiple hearts "+kind);
                heart=b.immutable();
            }
        }
        check(heart!=null,"missing heart "+kind+" "+gun.statusMsg+" "+gun.state);
        check(world.getBlockState(heart).getValue(TinHeartBlock.FACE)==Direction.SOUTH,"heart facing "+kind);
        var fit=CourtFormation.of(kind).test(world,heart,Direction.SOUTH);
        if(!fit.complete())throw new AssertionError("bad print "+kind+" "+fit+" gun "+gun.statusMsg+
                " actual "+world.getBlockState(fit.missing().at(heart,Direction.SOUTH)));
        check(materials[n].isEmpty(),"wrong bill of materials "+kind+" "+materials[n].saveWithoutMetadata());
        System.out.println("SG PRINT PASS "+kind+" "+fit.matched()+" blocks, exact barrel inventory, "+gun.statusMsg);
    }
    void tick(ServerLevel world,BlockPos origin,int t) {
        if(t>=75&&t<=80)arm(world,origin,t-75);
        if(t==105)for(var gun:guns){
            if(gun==null)continue;
            System.out.println("SG PRINT LOAD "+gun.statusMsg+" "+gun.blocksToPlace+" "+gun.state+" "+gun.attachedInventories.size());
            if(gun.state==SchematicannonBlockEntity.State.PAUSED)gun.state=SchematicannonBlockEntity.State.RUNNING;
        }
        if(t>=1190&&t<1196)validate(world,t-1190);
    }
    // The retreat demonstration rolls a real 200-block decree. It can restore health
    // to the distant display knights between the gallery shots and the final save.
    // Establish a known checkpoint only after that exercise has completed.
    void checkpoint(ServerLevel world,ServerPlayer player) {
        var stage=player.blockPosition().atY(242).north(4);
        var knights=world.getEntitiesOfClass(CourtServant.class,new AABB(stage).inflate(9),
                e->e.piece()==CourtPiece.KNIGHT&&player.getUUID().equals(e.getOwnerId()));
        check(knights.size()==3,"display knights before save "+knights.size());
        knights.sort(Comparator.comparingDouble(CourtServant::getX));
        System.out.println("SG BEFORE CHECKPOINT "+knights.stream().map(CourtServant::getHealth).toList());
        for(int i=0;i<knights.size();i++) {
            var model=knights.get(i);
            model.removeAllEffects();
            model.setHealth(model.getMaxHealth()*(3-i)/3f);
            check(model.damageStage()==i,"checkpoint stage "+i);
        }
        System.out.println("SG CHECKPOINT PASS "+knights.stream().map(CourtServant::getHealth).toList());
    }
    /** In a copy of the just-finished probe world, check the ledger, health and six printed frames. */
    void restore(ServerLevel world,ServerPlayer player){
        var stage=player.blockPosition().atY(242).north(4);
        var origin=stage.west(26);
        var owner=player.getUUID();
        var knights=world.getEntitiesOfClass(CourtServant.class,new AABB(stage).inflate(9),
                e->e.piece()==CourtPiece.KNIGHT&&owner.equals(e.getOwnerId()));
        var damages=knights.stream().map(CourtServant::damageStage).sorted().toList();
        check(damages.equals(List.of(0,1,2)),"reloaded health "+damages);
        knights.sort(Comparator.comparingDouble(CourtServant::getX));
        for(int i=0;i<knights.size();i++) {
            var e=knights.get(i);
            check(Math.abs(e.getHealth()-e.getMaxHealth()*(3-i)/3f)<.001f,"reloaded knight HP "+i);
        }
        check(CourtRoll.get(world).count(owner,CourtPiece.KNIGHT)==3,"reloaded seats");
        System.out.println("SG RESTORE KNIGHTS PASS owner, stages "+damages+", seats 3");
        if(Boolean.getBoolean("sg.guardRestore")){
            var soldiers=world.getEntitiesOfClass(CourtServant.class,new AABB(stage).inflate(9),
                    e->e.piece()==CourtPiece.SOLDIER&&owner.equals(e.getOwnerId()));
            check(soldiers.size()==1 && soldiers.get(0).shieldPoints()==1,"shield changed after restart");
            System.out.println("SG RESTORE SHIELD PASS one block left");
        }
        for(var kind:CourtPiece.values()){
            int n=kind.ordinal();
            var at=origin.offset(-3+n%3*13,-16,-15-n/3*15);
            BlockPos heart=null;
            for(var p:BlockPos.betweenClosed(at,at.offset(6,8,2)))if(world.getBlockState(p).is(SinisterGears.HEART.get()))heart=p.immutable();
            check(heart!=null,"missing saved heart "+kind+" at "+at);
            var fit=CourtFormation.of(kind).test(world,heart,Direction.SOUTH);
            check(fit.complete(),"saved frame "+kind+" "+fit);
            System.out.println("SG RESTORE FRAME PASS "+kind+" "+fit.matched());
            if(kind==CourtPiece.CHARIOT){
                restoredHeart=heart;
                System.out.println("SG RESTORE CHARIOT REAR "+world.getBlockState(at.offset(1,2,0)));
            }
        }
        proxy=restoredHeart.south(2);
        var hand=SinisterGears.HAND.get();
        var state=hand.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.NORTH)
                .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE,true);
        world.setBlockAndUpdate(proxy,state);
        hand.setPlacedBy(world,proxy,state,player,new ItemStack(hand));
        world.setBlockAndUpdate(proxy.west(),AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.EAST));
        ((CreativeMotorBlockEntity)world.getBlockEntity(proxy.west())).generatedSpeed.setValue(128);
    }
    void feedRestored(ServerLevel world) {
        check(proxy!=null,"missing restart proxy");
        var be=(HauntedDeployer.Machine)world.getBlockEntity(proxy);
        var h=be.getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);
        var core=new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety","animation_core"))));
        check(h.insertItem(0,core,false).isEmpty(),"restart proxy input");
    }
    void checkRestored(ServerLevel world,ServerPlayer player){
        var seats=CourtRoll.get(world).count(player.getUUID(),CourtPiece.CHARIOT);
        check(seats==1&&restoredHeart!=null&&world.isEmptyBlock(restoredHeart),"failed restored proxy "+seats);
        System.out.println("SG RESTORE AWAKEN PASS chariot owned and registered");
    }
}
