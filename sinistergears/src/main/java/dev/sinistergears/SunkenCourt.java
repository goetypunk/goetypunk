package dev.sinistergears;

import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** A physical playing surface. The two Tin Hearts mark the white edge.
 * Co-ordinates use the intersection of the centre files, not a block centre.
 * The hall and the portable 50x50 floor use exactly the same footprint.
 */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public record SunkenCourt(Vec3 origin, Direction south) {
    public static final int PITCH=5;
    public static final int SPAN=8*PITCH;
    public static final String HALL="sunken_court", FLOOR="foundry_board";
    public static final Vec3i SIZE=new Vec3i(104,50,80);
    public Vec3 world(double x,double y,double z){
        var east=south.getCounterClockWise();
        return origin.add(x*east.getStepX()+z*south.getStepX(),y,x*east.getStepZ()+z*south.getStepZ());
    }
    public Vec3 square(int sq){
        return world((Chess.file(sq)-3.5)*PITCH,.034,(3.5-Chess.rank(sq))*PITCH);
    }
    public BlockPos floor(double x,double z){return BlockPos.containing(world(x,-.5,z));}
    public double file(Vec3 p){ return p.subtract(origin).dot(Vec3.atLowerCornerOf(south.getCounterClockWise().getNormal())); }
    public double rank(Vec3 p){ return p.subtract(origin).dot(Vec3.atLowerCornerOf(south.getNormal())); }
    public boolean inside(Vec3 p){return Math.abs(file(p))<20 && Math.abs(rank(p))<20;}

    private static boolean is(ServerLevel w,BlockPos p,Block block){
        return w.hasChunkAt(p) && w.getBlockState(p).is(block);
    }
    private static boolean seal(ServerLevel w,BlockPos p){
        return is(w,p,SinisterGears.JET.get()) || is(w,p,SinisterGears.IVORY.get());
    }
    private static boolean heart(ServerLevel w,BlockPos p){ return is(w,p,SinisterGears.HEART.get()); }
    private boolean keys(ServerLevel w){
        return heart(w,floor(.5,22.5)) && heart(w,floor(-.5,22.5));
    }
    public boolean ready(ServerLevel w){
        if(!keys(w)) return false;
        // The middle studs identify the colour, the remaining panels may be
        // customised. Check all 1,600 landing blocks and the moving volume.
        for(int i=0;i<64;i++){
            var mid=BlockPos.containing(square(i)).below();
            if(!is(w,mid,((Chess.file(i)+Chess.rank(i))&1)==0?SinisterGears.JET.get():SinisterGears.IVORY.get()))return false;
            for(var p:BlockPos.betweenClosed(mid.offset(-2,0,-2),mid.offset(2,0,2))){
                if(!w.hasChunkAt(p) || !w.getWorldBorder().isWithinBounds(p) ||
                        !w.getBlockState(p).isFaceSturdy(w,p,Direction.UP))return false;
                for(int h=1;h<=5;h++) if(!w.isEmptyBlock(p.above(h)))return false;
            }
        }
        return true;
    }
    /** Locate by the adjacent heart pair or by any nearby floor stud. Wrong
     * handed or incomplete assemblies never consume a clock on a heart. */
    public static SunkenCourt find(ServerLevel w,BlockPos at){
        if(heart(w,at)){
            for(var side:Direction.Plane.HORIZONTAL) for(int s:new int[]{-1,1}){
                var east=side.getCounterClockWise();
                Vec3 o=Vec3.atBottomCenterOf(at.above()).relative(side,-22.5).relative(east,s*.5);
                var room=new SunkenCourt(o,side);
                if(room.keys(w) && seal(w,room.floor(2.5,17.5)))return room;
            }
            return null;
        }
        // Ignore missing neighbouring chunks. A very small render/simulation
        // distance must not request terrain generation just by using a clock.
        // A spare ornamental seal on the outer gallery must not hide a
        // working board. Try the nearest marker first and verify the adjoining
        // heart pair before checking possible file/rank combinations.
        var candidates=new java.util.ArrayList<BlockPos>();
        for(var pos:BlockPos.betweenClosed(at.offset(-10,0,-10),at.offset(10,0,10)))
            if(seal(w,pos)) candidates.add(pos.immutable());
        candidates.sort(java.util.Comparator.comparingDouble(p->p.distSqr(at)));
        for(var pos:candidates){
            var middle=Vec3.atBottomCenterOf(pos.above());
            for(var side:Direction.Plane.HORIZONTAL){
                var east=side.getCounterClockWise();
                for(int i=0;i<64;i++){
                    var o=middle.relative(side,(Chess.rank(i)-3.5)*PITCH).relative(east,(3.5-Chess.file(i))*PITCH);
                    if(Math.abs(o.x-at.getX()-.5)>26 || Math.abs(o.z-at.getZ()-.5)>26)continue;
                    var room=new SunkenCourt(o,side);
                    if(room.keys(w))return room;
                }
            }

        }
        return null;
    }

    /**
     * Only generated courts and the operator's complete hall have occupants
     * and grave goods. A player copying the schematic gets empty chests.
     * Each chunk reproduces the same whole-house layout, then handles only
     * its own positions. Never query an adjacent chunk or reroll on load.
     */
    void inter(WorldGenLevel level,BoundingBox bounds){
        Vec3 resting=world(0,0,-12.5);
        if(bounds.isInside(BlockPos.containing(resting))){
            var boss=Gambit.BOSS.get().create(level.getLevel());
            if(boss!=null){
                boss.slumber(this);
                boss.moveTo(resting.x,resting.y,resting.z,south.toYRot(),0);
                boss.yHeadRot=boss.yBodyRot=boss.getYRot();
                level.addFreshEntity(boss);
            }
        }
        var draw=RandomSource.create(level.getSeed() ^ BlockPos.containing(origin).asLong() ^ 0xDDE14B1215ABL);
        for(int side:new int[]{-1,1}){
            for(int z:new int[]{-22,0,22}){
                BlockPos chest=BlockPos.containing(world(side*48.5,0,z+.5));
                if(bounds.isInside(chest) && level.getBlockEntity(chest) instanceof RandomizableContainerBlockEntity box){
                    String table=z<0?"crown_vault":z==0?"silent_chapel":"watch_ossuary";
                    box.setLootTable(SinisterGears.id("chests/"+table),level.getRandom().nextLong());
                }
                BlockPos sentinel=BlockPos.containing(world(side*43.5,0,z+.5+(draw.nextBoolean()?2:-2)));
                if(bounds.isInside(sentinel))RuinSentry.place(level,sentinel);
            }
            for(int door:new int[]{-16,15}){
                BlockPos sentinel=BlockPos.containing(world(side*27.5,0,door+.5));
                if(draw.nextBoolean() && bounds.isInside(sentinel))RuinSentry.place(level,sentinel);
            }
        }
    }

    /** Operator convenience for test worlds. Blueprint placement is always
     * available without a command. No chunk is overwritten by ringing a clock. */
    @SubscribeEvent public static void register(RegisterCommandsEvent event){
        event.getDispatcher().register(Commands.literal("sgcourt").requires(p->p.hasPermission(2))
                .then(Commands.literal("build").executes(c->build(c.getSource().getPlayerOrException(),false)))
                .then(Commands.literal("board").executes(c->build(c.getSource().getPlayerOrException(),true))));
    }
    public static int build(ServerPlayer p,boolean floorOnly){
        var w=p.serverLevel();
        var key=SinisterGears.id(floorOnly?FLOOR:HALL);
        var sheet=w.getStructureManager().get(key).orElse(null);
        Vec3i size=floorOnly?new Vec3i(50,1,50):SIZE;
        if(sheet==null || !sheet.getSize().equals(size) || p.isPassenger() || p.isSpectator()){
            p.sendSystemMessage(Gambit.line("invalid_site"));return 0;
        }
        // Dimension and world border checks precede any access to a distant column.
        var start=p.blockPosition().offset(-size.getX()/2,3,-size.getZ()/2-23);
        var end=start.offset(size.getX()-1,floorOnly?6:size.getY()-1,size.getZ()-1);
        if(w.isOutsideBuildHeight(start) || w.isOutsideBuildHeight(end) ||
                !w.getWorldBorder().isWithinBounds(start) || !w.getWorldBorder().isWithinBounds(end)){
            p.sendSystemMessage(Gambit.line("limits"));return 0;
        }
        if(!w.getEntitiesOfClass(LivingEntity.class,new AABB(start,end.offset(1,1,1)),a->!a.isSpectator()).isEmpty()){
            p.sendSystemMessage(Gambit.line("occupied"));return 0;
        }
        for(var b:BlockPos.betweenClosed(start,end)){
            var state=w.getBlockState(b);
            if(!(state.is(Blocks.AIR) || state.is(Blocks.CAVE_AIR) || state.is(Blocks.VOID_AIR))
                    || w.getBlockEntity(b)!=null){
                p.sendSystemMessage(Gambit.line("obstruction",b.getX(),b.getY(),b.getZ()));return 0;
            }
        }
        var recipe=new StructurePlaceSettings().setIgnoreEntities(true);
        if(!sheet.placeInWorld(w,start,start,recipe,w.random,Block.UPDATE_CLIENTS)){
            p.sendSystemMessage(Gambit.line("invalid_site"));return 0;
        }
        // Structure placement may turn previously empty chunk sections into
        // opaque masonry and new sources in the same light-engine batch.
        var engine=w.getChunkSource().getLightEngine();
        for(int sx=start.getX()>>4;sx<=(end.getX()>>4);sx++)
            for(int sz=start.getZ()>>4;sz<=(end.getZ()>>4);sz++)
                engine.propagateLightSources(new net.minecraft.world.level.ChunkPos(sx,sz));
        var base=start.offset(size.getX()/2,floorOnly?1:6,size.getZ()/2);
        var hall=new SunkenCourt(Vec3.atLowerCornerOf(base),Direction.SOUTH);
        if(!hall.ready(w)){p.sendSystemMessage(Gambit.line("chipped"));return 0;}
        if(!floorOnly)hall.inter(w,BoundingBox.fromCorners(start,end));
        Vec3 point=hall.world(0,0,24);
        p.teleportTo(w,point.x,point.y,point.z,180,22);
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        p.sendSystemMessage(Gambit.line("raised",base.getX(),base.getY(),base.getZ()));
        return 1;
    }
}
