package dev.sinistergears;

import com.mojang.serialization.Codec;
import java.util.Collections;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Terrain-independent, chunk-clipped excavation. All offsets are relative to
 * the crossing of the central files at player foot level, same as SunkenCourt.
 * The worldgen piece reuses the ordinary hall without modifying the command
 * template, even though its missing blocks must become air underground.
 */
public final class BuriedCourt extends Structure {
    private static final int WIDTH=SunkenCourt.SIZE.getX(), HALF=WIDTH/2, RADIUS=HALF+2;
    public static final ResourceKey<Structure> KEY=ResourceKey.create(Registries.STRUCTURE,SinisterGears.id(SunkenCourt.HALL));
    private static final Codec<BuriedCourt> CODEC=simpleCodec(BuriedCourt::new);
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,SinisterGears.ID);
    private static final DeferredRegister<StructurePieceType> PIECES=DeferredRegister.create(Registries.STRUCTURE_PIECE,SinisterGears.ID);
    private static final RegistryObject<StructureType<BuriedCourt>> TYPE=TYPES.register(SunkenCourt.HALL,()->()->CODEC);
    private static final RegistryObject<StructurePieceType> PIECE=PIECES.register(SunkenCourt.HALL,()->Hall::new);

    static void register(IEventBus bus){
        TYPES.register(bus);
        PIECES.register(bus);
    }

    private BuriedCourt(StructureSettings settings){super(settings);}
    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx){
        var level=ctx.heightAccessor();
        if(level instanceof WorldGenLevel region && region.getLevel().dimension()!=Level.OVERWORLD)return Optional.empty();
        // The placement's [8,0,14] locate offset marks a dry, illuminated
        // entrance. Its northernmost block is only five chunks from this start.
        int x=ctx.chunkPos().getMinBlockX()+8,gateZ=ctx.chunkPos().getMinBlockZ()+14;
        int z=gateZ-51;
        // Keep the biome sample at the same projected stratum as Goety's
        // Crypt. The hall's actual depth is independent of this sample.
        int sampleY=ctx.chunkGenerator().getBaseHeight(x,gateZ,Heightmap.Types.WORLD_SURFACE_WG,level,ctx.randomState())-34;
        if(sampleY>47 || level.isOutsideBuildHeight(sampleY))return Optional.empty();
        // Avoid making a full set of terrain probes in a rejected biome.
        if(!ctx.validBiome().test(ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(x),QuartPos.fromBlock(sampleY),
                QuartPos.fromBlock(gateZ),ctx.randomState().sampler())))return Optional.empty();
        // Y = -21 intersects the approach wall at every permitted depth.
        int low=Math.max(-37,level.getMinBuildHeight()+14);
        int high=Math.min(-23,level.getMaxBuildHeight()-56);
        if(high<low)return Optional.empty();
        // Ocean floor ignores surface water. Sample all four corners, the
        // perimeter and the interior without requesting any neighbour chunks.
        for(int dx:new int[]{-RADIUS,-38,-19,0,19,37,RADIUS-1}){
            for(int dz:new int[]{-42,-21,0,21,41}){
                int floor=ctx.chunkGenerator().getBaseHeight(x+dx,z+dz,Heightmap.Types.OCEAN_FLOOR_WG,level,ctx.randomState());
                high=Math.min(high,floor-56);
                if(high<low)return Optional.empty();
            }
        }
        int gateFloor=ctx.chunkGenerator().getBaseHeight(x,z+51,Heightmap.Types.OCEAN_FLOOR_WG,level,ctx.randomState());
        high=Math.min(high,gateFloor-27);
        if(high<low)return Optional.empty();
        int y=low+ctx.random().nextInt(high-low+1);
        var sheet=ctx.structureTemplateManager().get(KEY.location());
        if(sheet.isEmpty() || !sheet.get().getSize().equals(SunkenCourt.SIZE))return Optional.empty();
        int floorLimit=level.getMinBuildHeight()+6;
        return Optional.of(new GenerationStub(new BlockPos(x,sampleY,gateZ),
                builder->builder.addPiece(new Hall(x,y,z,floorLimit))));
    }

    // Reading every sparse entry per chunk would transform several
    // million positions. Compile a column-major dry plan once per template.
    // Structure manager reloads create a new key, allowing the old plan to GC.
    private static final Map<StructureTemplate,Plan> PLANS=Collections.synchronizedMap(new WeakHashMap<>());
    private static final class Plan {
        private final BlockState[] states=new BlockState[WIDTH*80*50];
        private final int[] roof=new int[WIDTH*80];

        Plan(StructureTemplate sheet){
            var nbt=sheet.save(new CompoundTag());
            var palette=nbt.getList("palette",Tag.TAG_COMPOUND);
            BlockState[] types=new BlockState[palette.size()];
            for(int i=0;i<types.length;i++)types[i]=NbtUtils.readBlockState(BuiltInRegistries.BLOCK.asLookup(),palette.getCompound(i));
            var blocks=nbt.getList("blocks",Tag.TAG_COMPOUND);
            for(int i=0;i<blocks.size();i++){
                var cell=blocks.getCompound(i);
                var p=cell.getList("pos",Tag.TAG_INT);
                int column=p.getInt(2)*WIDTH+p.getInt(0),h=p.getInt(1);
                states[column*50+h]=types[cell.getInt("state")];
                roof[column]=Math.max(roof[column],h);
            }
        }

        BlockState state(int x,int y,int z,int radius){
            if(z>=40 && z<=51 && x>=-7 && x<=6 && y>=2 && y<=16)return gate(x,y,z);
            if(z>41)return null;
            if(x>=2-radius && x<radius-2 && z>=-40 && z<=39 && y>=-6 && y<=43){
                int column=(z+40)*WIDTH+(x+HALF),h=y+6;
                if(h<=roof[column]){
                    BlockState state=states[column*50+h];
                    return state!=null?state:Blocks.AIR.defaultBlockState();
                }
            }
            // Two solid courses all around, including under the service void
            // and above the curved roof. No liquid may touch the inner skin.
            if(y==-7 || y==44 || x==1-radius || x==radius-2 || z==-41 || z==40)
                return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
            // Lush cave vegetation from a neighbouring chunk may still run
            // after this pass. Natural deepslate lets those features cut a
            // clay pool into the shell. Masonry is outside their replaceable tag.
            return Blocks.POLISHED_DEEPSLATE.defaultBlockState();
        }

        private BlockState gate(int x,int y,int z){
            int d=x>=0?x:-1-x;
            // Bronze lintel, cyan keyhole, twin lamps visible from a cave.
            // Two breakable full-block courses seal the approach at z=50/51.
            if(z>=50){
                if(d==0 && y>=5 && y<=7)return Blocks.CYAN_STAINED_GLASS.defaultBlockState();
                if(d+Math.abs(y-10)==3 || d==4 && y>=4 && y<=9)return Blocks.WAXED_CUT_COPPER.defaultBlockState();
                if(d==0 && y==10 || d==5 && (y==6 || y==10))return Blocks.SEA_LANTERN.defaultBlockState();
                if(d==0)return (y%3==0?Blocks.SEA_LANTERN:Blocks.WAXED_OXIDIZED_CUT_COPPER).defaultBlockState();
                return Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
            }
            if(y==4 && d<5)return (d>=3?Blocks.WAXED_CUT_COPPER:Blocks.RED_NETHER_BRICKS).defaultBlockState();
            if(d<5 && y>=5 && y<14-d)return Blocks.AIR.defaultBlockState();
            if(d==5 && y==7 && (z==43 || z==48))return Blocks.SEA_LANTERN.defaultBlockState();
            if((d==5 || y==14-d) && z%4==0)return Blocks.WAXED_CUT_COPPER.defaultBlockState();
            return Blocks.DEEPSLATE_TILES.defaultBlockState();
        }
    }

    private static final class Hall extends StructurePiece {
        private static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        Hall(int x,int y,int z,int floorLimit){
            super(PIECE.get(),0,new BoundingBox(x-RADIUS,floorLimit,z-42,x+RADIUS-1,y+45,z+51));
        }
        Hall(StructurePieceSerializationContext ctx,CompoundTag tag){super(PIECE.get(),tag);}
        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext ctx,CompoundTag tag){
            // The bounding box alone contains the origin and support cutoff.
        }

        @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
                                          RandomSource random,BoundingBox bounds,ChunkPos chunk,BlockPos pivot){
            if(level.getLevel().dimension()!=Level.OVERWORLD)return;
            var sheet=level.getLevel().getStructureManager().get(KEY.location());
            if(sheet.isEmpty() || !sheet.get().getSize().equals(SunkenCourt.SIZE))return;
            Plan plan=PLANS.computeIfAbsent(sheet.get(),Plan::new);
            var bb=getBoundingBox();
            // Partially generated 1.8 halls keep their original centre and
            // shell. They must not acquire an inaccessible boss or side loot.
            int radius=bb.getXSpan()/2;
            int cx=bb.minX()+radius,cy=bb.maxY()-45,cz=bb.minZ()+42;
            int x0=Math.max(bounds.minX(),bb.minX()),x1=Math.min(bounds.maxX(),bb.maxX());
            int z0=Math.max(bounds.minZ(),bb.minZ()),z1=Math.min(bounds.maxZ(),bb.maxZ());
            int y0=Math.max(bounds.minY(),bb.minY()),y1=Math.min(bounds.maxY(),bb.maxY());
            var pos=new BlockPos.MutableBlockPos();
            for(int wx=x0;wx<=x1;wx++)for(int wz=z0;wz<=z1;wz++){
                int x=wx-cx,z=wz-cz;
                if(z>41 && (x< -7 || x>6))continue;
                int base=z>41?2:-8,cap=z>41?16:45;
                for(int wy=Math.max(cy+base,y0);wy<=Math.min(cy+cap,y1);wy++){
                    BlockState state=plan.state(x,wy-cy,z,radius);
                    pos.set(wx,wy,wz);
                    BlockState old=level.getBlockState(pos);
                    if(old==state || old.is(Blocks.BEDROCK))continue;
                    level.setBlock(pos,state,FLAGS);
                    // Delay connections across a chunk edge until both sides
                    // exist, without reaching into unfinished neighbour chunks.
                    if(state.is(Blocks.IRON_BARS) || state.is(Blocks.POLISHED_BLACKSTONE_BRICK_WALL)
                            || state.is(Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS))
                        level.getChunk(pos).markPosForPostprocessing(pos);
                }
                // Root the slab and entrance in the cave floor. No surface
                // fill, falling sand, lava or world-bottom bedrock replacement.
                for(int wy=Math.min(cy+base-1,y1);wy>=y0;wy--){
                    pos.set(wx,wy,wz);
                    BlockState old=level.getBlockState(pos);
                    if(old.is(Blocks.BEDROCK) || old.isSolidRender(level,pos))break;
                    level.setBlock(pos,Blocks.DEEPSLATE.defaultBlockState(),FLAGS);
                }
            }
            if(radius==RADIUS)
                new SunkenCourt(new Vec3(cx,cy,cz),Direction.SOUTH).inter(level,bounds);
        }
    }
}
