package dev.sgtest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.schematics.SchematicItem;
import com.simibubi.create.content.schematics.cannon.SchematicannonBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.Container;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

/** One printed two-line factory. Apart from attaching a motor and filling the supply barrels,
 * there is no interaction with the machinery while the batch is produced. */
final class DuplexTest {
    private static final String[] SOUTH={"create:precision_mechanism","sinistergears:soul_cog","minecraft:redstone","sinistergears:mourning_sheet","sinistergears:tin_heart"};
    private static final String[] NORTH={"goety:empty_focus","goety:animation_core","sinistergears:soul_cog","create:brass_sheet","goety:animation_core"};
    private static final int RUNS=6;
    private static final int[] ROWS={0,2};
    private ServerLevel world;
    private BlockPos origin,base;
    private SchematicannonBlockEntity gun;
    private BarrelBlockEntity stores;
    private Vec3 previous;
    private int startTime=-1;
    private float oldYaw,oldPitch;
    private BlockPos at(int x,int y,int z){return origin.offset(x,y,z);}
    private ItemStack stack(String name,int qty){
        return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(name)),name),qty);
    }
    private BarrelBlockEntity barrel(int x,int y,int z){return (BarrelBlockEntity)world.getBlockEntity(at(x,y,z));}
    private KineticBlockEntity shaft(int x,int y,int z){return (KineticBlockEntity)world.getBlockEntity(at(x,y,z));}
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private void arm(){
        for(int x=-7;x<15;x++)for(int z=-8;z<=11;z++){
            var floor=x==-1||x==7||z==-1||z==3?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.DEEPSLATE_TILES;
            world.setBlockAndUpdate(at(x,-1,z),floor.defaultBlockState());
        }
        var cannon=at(2,0,-6);
        world.setBlockAndUpdate(cannon.east(),Blocks.BARREL.defaultBlockState());
        stores=(BarrelBlockEntity)world.getBlockEntity(cannon.east());
        ItemStack[] parts={stack("create:shaft",4),stack("create:belt_connector",2),stack("create:cogwheel",7),
                stack("create:deployer",6),stack("create:mechanical_press",2),stack("create:andesite_funnel",2),
                new ItemStack(Items.BARREL,10),new ItemStack(Items.HOPPER,8),AllBlocks.BRASS_BLOCK.asStack(2),
                new ItemStack(Items.LANTERN),new ItemStack(Items.SOUL_LANTERN)};
        for(int i=0;i<parts.length;i++)stores.setItem(i,parts[i]);
        world.setBlockAndUpdate(cannon,AllBlocks.SCHEMATICANNON.getDefaultState());
        gun=(SchematicannonBlockEntity)world.getBlockEntity(cannon);
        var print=SchematicItem.create(world,"sg_07_duplex_foundry.nbt","sg_probe");
        var data=print.getOrCreateTag();
        data.putBoolean("Deployed",true);
        data.put("Anchor",NbtUtils.writeBlockPos(origin));
        gun.findInventories();
        gun.inventory.setStackInSlot(0,print);
        gun.inventory.setStackInSlot(4,new ItemStack(Items.GUNPOWDER,4));
        gun.state=SchematicannonBlockEntity.State.RUNNING;
        gun.setChanged();
        System.out.println("SG DUPLEX ARMED "+data);
    }
    private void describe(int t){
        if(gun==null)return;
        System.out.println("SG DUPLEX PRINT "+t+" "+gun.statusMsg+" "+gun.blocksPlaced+"/"+gun.blocksToPlace+" "+gun.state);
        if(t==520)System.out.println("SG DUPLEX LEFT "+stores.saveWithoutMetadata());
        for(int z:ROWS){
            StringBuilder sb=new StringBuilder("SG DUPLEX ROW "+z+" ");
            for(int y=0;y<5;y++)for(int x=0;x<=6;x++){
                var p=at(x,y,z);
                var state=world.getBlockState(p);
                if(state.isAir())continue;
                sb.append(x).append('/').append(y).append(':').append(ForgeRegistries.BLOCKS.getKey(state.getBlock()).getPath());
                if(world.getBlockEntity(p) instanceof KineticBlockEntity k)sb.append('@').append(k.getSpeed());
                if(world.getBlockEntity(p) instanceof BarrelBlockEntity b)sb.append('[').append(b.getItem(0)).append(']');
                sb.append(' ');
            }
            System.out.println(sb);
            if(t==520||t==1110)for(int x=0;x<6;x++){
                int y=x==0?0:x==5?1:2;
                var be=world.getBlockEntity(at(x,y,z));
                if(be!=null)System.out.println("SG DUPLEX BE "+x+" "+world.getBlockState(at(x,y,z))+" "+be.saveWithoutMetadata());
            }
        }
    }
    private void turnOn(){
        check(stores.isEmpty(),"duplex material mismatch "+stores.saveWithoutMetadata());
        int placed=0;
        for(var p:BlockPos.betweenClosed(origin,at(6,4,2)))if(!world.isEmptyBlock(p))placed++;
        check(placed==51,"duplex block count "+placed+" "+gun.statusMsg);
        for(int z:ROWS)for(int x=0;x<6;x++)
            check(shaft(x,0,z) instanceof BeltBlockEntity b&&b.beltLength==6,"bad belt "+x+" "+z);
        var pos=origin.north();
        world.setBlockAndUpdate(pos,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.SOUTH));
        ((CreativeMotorBlockEntity)world.getBlockEntity(pos)).generatedSpeed.setValue(-96);
        System.out.println("SG DUPLEX BUILD PASS 51 blocks with exact inventory of 45 parts");
    }
    private void fill(int runs){
        for(int z:ROWS){
            var bill=z==2?SOUTH:NORTH;
            var inlet=(BeltBlockEntity)shaft(0,0,z);
            // The cannon can connect shafts in either order. The physical travel must be east.
            check(inlet.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING).getStepX()
                    *inlet.getDirectionAwareBeltMovementSpeed()>0,"belt reversed "+inlet.getSpeed());
            for(int x=1;x<5;x++)check(Math.abs(shaft(x,2,z).getSpeed())==96,"no rotation "+x+" "+z);
            for(int x=1;x<=3;x++)barrel(x,4,z).setItem(0,stack(bill[x],z==0&&x==1?1:runs));
            barrel(0,2,z).setItem(0,stack(bill[0],runs));
        }
    }
    private void checkResults(){
        for(int z:ROWS){
            var bill=z==2?SOUTH:NORTH;
            var out=barrel(6,1,z);
            check(out.countItem(stack(bill[4],1).getItem())==RUNS,"duplex wrong output "+z+" "+out.saveWithoutMetadata());
            for(int index=0;index<out.getContainerSize();index++){
                var result=out.getItem(index);
                check(result.isEmpty()||result.is(stack(bill[4],1).getItem()),"unexpected product "+result);
            }
            check(barrel(0,2,z).isEmpty(),"inlet not emptied");
            check(((Container)world.getBlockEntity(at(0,1,z))).isEmpty(),"inlet hopper not empty");
            for(int x=1;x<=3;x++){
                check(barrel(x,4,z).isEmpty(),"supply not emptied");
                check(((Container)world.getBlockEntity(at(x,3,z))).isEmpty(),"supply hopper not empty "+x+" "+z);
                // In the full pack an empty stack can serialize as Count=1, id=minecraft:air.
                // Verify the live hand, including the actual item type, on both installations.
                var hand=((DeployerBlockEntity)shaft(x,2,z)).getPlayer().getMainHandItem();
                if(z==0&&x==1)check(hand.is(stack("goety:animation_core",1).getItem())&&hand.getCount()==1,"master missing "+hand);
                else check(hand.isEmpty(),"unused material "+x+" "+z+" "+hand);
            }
        }
        System.out.println("SG DUPLEX OUTPUT PASS "+RUNS+" hearts, "+RUNS+" cores, one retained master, one 96 RPM input and no scripted transfers");
    }
    // Test scenery sits outside the printed workshop. The schematic itself is only the 7 x 3 footprint.
    private void gallery(){
        for(int side=0;side<3;side++)for(int u=-8;u<16;u++)for(int y=0;y<13;y++){
            int d=Math.abs(Math.floorMod(u,6)-3);
            int h=8-d;
            boolean rib=d==3||y==h||y==10;
            Block finish=rib?Blocks.DEEPSLATE_BRICKS:y<1||y>h?Blocks.POLISHED_BLACKSTONE_BRICKS:
                    d<=1&&y>=2&&y<=6?Blocks.RED_NETHER_BRICKS:Blocks.POLISHED_BLACKSTONE;
            if(d==3&&(y==1||y==8))finish=Blocks.CUT_COPPER;
            if(d==0&&(y==3||y==4||y==5)||d==1&&y==4)finish=Blocks.SHROOMLIGHT;
            var pos=side==0?at(u,y,-4):side==1?at(-6,y,u):at(12,y,u);
            var in=side==0?Direction.SOUTH:side==1?Direction.EAST:Direction.WEST;
            world.setBlockAndUpdate(pos,finish.defaultBlockState());
            if(rib)world.setBlockAndUpdate(pos.relative(in),finish.defaultBlockState());
            if(y==0&&d<=1)world.setBlockAndUpdate(pos.relative(in),Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            if(y>0&&y<7&&d<=1)world.setBlockAndUpdate(pos.relative(in),Blocks.IRON_BARS.defaultBlockState());
        }
    }
    private void camera(ServerPlayer p,double dx,double dy,double dz,float yaw,float pitch){
        p.teleportTo(world,origin.getX()+dx,origin.getY()+dy,origin.getZ()+dz,yaw,pitch);
        p.setYHeadRot(yaw);
        p.getAbilities().flying=true;
        p.onUpdateAbilities();
    }
    boolean tick(ServerLevel w,ServerPlayer p,BlockPos start,int t){
        if(t==63){world=w;base=start;origin=base.offset(4,-18,18);arm();}
        if(t==101&&gun!=null&&gun.state==SchematicannonBlockEntity.State.PAUSED)gun.state=SchematicannonBlockEntity.State.RUNNING;
        if(t==200||t==350||t==520||t==640||t==800||t==1110)describe(t);
        if(t>120&&startTime==-1&&gun!=null&&"finished".equals(gun.statusMsg)&&gun.flyingBlocks.isEmpty())startTime=t+6;
        if(t==startTime)turnOn();
        if(startTime>0&&t==startTime+18)fill(RUNS);
        if(t==810)check(startTime>0,"unfinished duplex print");
        if(t==1198)checkResults();
        if(t==1205)gallery();
        if(t==1255){
            previous=p.position();oldYaw=p.getYRot();oldPitch=p.getXRot();
            camera(p,7.65,4.05,6.85,142,26);
        }
        if(t==1285)camera(p,3.5,1.5,7.65,180,6);
        if(t==1311)camera(p,-2.85,3.55,5.75,-124,22);
        if(t==1332&&previous!=null){
            p.teleportTo(world,previous.x,previous.y,previous.z,oldYaw,oldPitch);
            p.setYHeadRot(oldYaw);
        }
        return t==1279||t==1303||t==1327;
    }
}
