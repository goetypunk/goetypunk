package dev.sgtest;

import dev.sinistergears.SinisterGears;
import dev.sinistergears.SunkenCourt;
import dev.sinistergears.Horologist;
import dev.sinistergears.RuinSentry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderSet;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.Queue;

/**
 * Test-only route to an actual generated court. Never calls a template,
 * /place or the hall building command, and never modifies a block.
 */
final class NaturalCourtProbe {
    private final BlockPos located,anchor;
    private final Queue<ChunkPos> pending=new ArrayDeque<>();

    NaturalCourtProbe(ServerLevel world,ServerPlayer player){
        check(world.dimension().equals(Level.OVERWORLD),"new Overworld, seed "+world.getSeed());
        var id=SinisterGears.id("sunken_court");
        var registry=world.registryAccess().registryOrThrow(Registries.STRUCTURE);
        var key=ResourceKey.create(Registries.STRUCTURE,id);
        var entry=registry.getHolderOrThrow(key);
        // Execute the user-facing search. Its command result is horizontal
        // distance, so recover the coordinates from the same worldgen API.
        var source=player.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        int distance=world.getServer().getCommands().performPrefixedCommand(source,"locate structure "+id);
        var match=world.getChunkSource().getGenerator()
                .findNearestMapStructure(world,HolderSet.direct(entry),player.blockPosition(),16,false);
        if(match==null)throw new AssertionError("no natural "+id+" within sixteen placement regions");
        located=match.getFirst();
        double dx=located.getX()-player.getBlockX(),dz=located.getZ()-player.getBlockZ();
        check(Math.abs(distance-Math.hypot(dx,dz))<=1.5,
                "/locate structure "+id+" distance="+distance+" at "+located.toShortString());
        check(entry.is(net.minecraft.tags.TagKey.create(Registries.STRUCTURE,SinisterGears.id("explorer_maps/sunken_court"))),
                "natural chamber is included in the explorer map tag");
        anchor=located.offset(0,0,-51);
        for(int x=(anchor.getX()-54)>>4;x<=(anchor.getX()+53)>>4;x++)
            for(int z=(anchor.getZ()-42)>>4;z<=(anchor.getZ()+51)>>4;z++)
                pending.add(new ChunkPos(x,z));
    }

    BlockPos target(){return located;}

    void travel(ServerLevel world,ServerPlayer player){
        player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        player.teleportTo(world,anchor.getX(),240,anchor.getZ(),180,18);
        player.getAbilities().flying=true;player.onUpdateAbilities();
        player.setDeltaMovement(Vec3.ZERO);
    }

    /** Let player tickets load the area. Request stragglers on separate ticks. */
    boolean loaded(ServerLevel world){
        while(!pending.isEmpty()){
            var pair=pending.remove();
            if(!world.getChunkSource().hasChunk(pair.x,pair.z)){
                world.getChunk(pair.x,pair.z);
                return false;
            }
        }
        // Blocks can arrive a few ticks before worldgen entities.
        for(int x=(anchor.getX()-50)>>4;x<=(anchor.getX()+49)>>4;x++)
            for(int z=(anchor.getZ()-26)>>4;z<=(anchor.getZ()+26)>>4;z++)
                if(!world.areEntitiesLoaded(ChunkPos.asLong(x,z)))return false;
        return true;
    }

    SunkenCourt verify(ServerLevel world){
        int x=anchor.getX(),z=anchor.getZ();
        BlockPos heart=null;
        for(int y=-38;y<=-22;y++){
            var mid=new BlockPos(x,y-1,z+22);
            if(world.getBlockState(mid).is(SinisterGears.HEART.get())&&
                    world.getBlockState(mid.west()).is(SinisterGears.HEART.get())){
                if(heart!=null)throw new AssertionError("multiple floors at "+mid);
                heart=mid;
            }
        }
        if(heart==null)throw new AssertionError("missing natural heart pair under "+located);
        var base=heart.offset(0,1,-22);
        var hall=new SunkenCourt(Vec3.atLowerCornerOf(base),Direction.SOUTH);
        check(hall.equals(SunkenCourt.find(world,heart))&&hall.ready(world),
                "natural arena ready at "+heart.toShortString()+" floor "+base.toShortString());
        check(world.getBlockEntity(heart)!=null&&world.getBlockEntity(heart.west())!=null,
                "two worldgen Tin Heart block entities");
        var cursor=new BlockPos.MutableBlockPos();
        int ivory=0,jet=0,dry=0,shell=0;
        for(int i=0;i<64;i++){
            var mid=BlockPos.containing(hall.square(i)).below();
            if(world.getBlockState(mid).is(SinisterGears.IVORY.get()))ivory++;
            if(world.getBlockState(mid).is(SinisterGears.JET.get()))jet++;
        }
        check(ivory==32&&jet==32,"32 ivory and 32 jet studs on natural board");
        for(int i=-54;i<=53;i++)for(int j=-42;j<=51;j++)for(int k=-8;k<=45;k++){
            boolean hallBox=j<=41;
            boolean gate=i>=-7&&i<=6&&j>=40&&k>=2&&k<=16;
            if(!hallBox&&!gate)continue;
            cursor.set(base.getX()+i,base.getY()+k,base.getZ()+j);
            var state=world.getBlockState(cursor);
            if(!state.getFluidState().isEmpty())throw new AssertionError("fluid "+state+" at "+cursor);
            dry++;
            boolean corridor=i>=-5&&i<=4&&k>=5&&k<=13;
            if(i==-54||i==53||k==-8||k==45||j==-42||j==51||j==41&&!corridor){
                if(!state.isCollisionShapeFullBlock(world,cursor))
                    throw new AssertionError("incomplete buried shell "+state+" at "+cursor+" local "+i+"/"+k+"/"+j);
                shell++;
            }
            if(i>=-20&&i<20&&j>=-20&&j<20&&k>=0&&k<9&&!state.isAir())
                throw new AssertionError("blocked royal headroom "+cursor+" "+state);
        }
        check(shell>36000&&dry>490000,"dry volume "+dry+" solid enclosure "+shell+" and clear 40x40x9 board");
        for(int i:new int[]{-49,48})for(int j:new int[]{-22,0,22}){
            var pos=base.offset(i,0,j);
            String table="sinistergears:chests/"+(j<0?"crown_vault":j==0?"silent_chapel":"watch_ossuary");
            check(world.getBlockEntity(pos) instanceof ChestBlockEntity box && world.isEmptyBlock(pos.above())
                    && box.saveWithoutMetadata().getString("LootTable").equals(table),
                    "unopened "+table+" at "+pos.toShortString());
        }
        var space=new AABB(base.offset(-52,-1,-40),base.offset(52,30,40));
        var kings=world.getEntitiesOfClass(Horologist.class,space);
        check(kings.size()==1 && kings.get(0).sleeping() && hall.equals(kings.get(0).court())
                && kings.get(0).distanceToSqr(hall.world(0,0,-12.5))<.01,"one sleeping counterking bound to the natural floor");
        var guards=world.getEntitiesOfClass(RuinSentry.class,space);
        check(guards.size()>=6 && guards.size()<=10 && guards.stream().allMatch(g->
                g.getHealth()*3>=g.getMaxHealth()-.001 && g.getHealth()*3<=2*g.getMaxHealth()+.001),
                guards.size()+" damaged sentries in the crypts and portals");
        var keyhole=base.offset(0,6,51);
        check(keyhole.getX()==located.getX()&&keyhole.getZ()==located.getZ()&&
              world.getBlockState(keyhole).is(net.minecraft.world.level.block.Blocks.CYAN_STAINED_GLASS),
              "entrance glass under map marker "+keyhole.toShortString());
        return hall;
    }
    private static void check(boolean ok,String what){
        if(!ok)throw new AssertionError(what);
        System.out.println("SG HALL PASS "+what);
    }
}
