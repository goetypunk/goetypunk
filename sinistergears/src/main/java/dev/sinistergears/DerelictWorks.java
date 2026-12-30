package dev.sinistergears;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/**
 * Three surface ruins compete for one position per spread cell. Their local
 * floors are sparse: gaps in a factory yard keep the site's natural ground.
 */
public final class DerelictWorks extends Structure {
    private static final String ID="derelict_works";
    private static final Codec<DerelictWorks> CODEC=RecordCodecBuilder.create(instance->instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.fieldOf("template").forGetter((DerelictWorks s)->s.template),
            Codec.intRange(0,8).fieldOf("max_relief").forGetter((DerelictWorks s)->s.relief)
    ).apply(instance,DerelictWorks::new));
    private static final DeferredRegister<StructureType<?>> TYPES=DeferredRegister.create(Registries.STRUCTURE_TYPE,SinisterGears.ID);
    private static final DeferredRegister<StructurePieceType> PIECES=DeferredRegister.create(Registries.STRUCTURE_PIECE,SinisterGears.ID);
    private static final RegistryObject<StructureType<DerelictWorks>> TYPE=TYPES.register(ID,()->()->CODEC);
    private static final RegistryObject<StructurePieceType> PIECE=PIECES.register(ID,()->Ruin::new);

    static void register(IEventBus bus){
        TYPES.register(bus);
        PIECES.register(bus);
    }

    private final ResourceLocation template;
    private final int relief;

    private DerelictWorks(StructureSettings settings,ResourceLocation id,int maxRelief){
        super(settings);
        template=id;
        relief=maxRelief;
    }

    @Override public StructureType<?> type(){return TYPE.get();}

    @Override protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx){
        var level=ctx.heightAccessor();
        if(level instanceof WorldGenLevel region && region.getLevel().dimension()!=Level.OVERWORLD)return Optional.empty();
        var manager=ctx.structureTemplateManager();
        var sheet=manager.get(template).orElse(null);
        if(sheet==null)return Optional.empty();
        var turn=Rotation.getRandom(ctx.random());
        var size=sheet.getSize(turn);
        int rx=size.getX()/2,rz=size.getZ()/2;
        if(rx<1 || rz<1 || rx>32 || rz>32 || size.getY()<2)return Optional.empty();
        int x=ctx.chunkPos().getMinBlockX()+8,z=ctx.chunkPos().getMinBlockZ()+8;
        var generator=ctx.chunkGenerator();
        var randomState=ctx.randomState();
        int[] heights=new int[25];
        int min=Integer.MAX_VALUE,max=Integer.MIN_VALUE,index=0;
        // Test the centre first. All four edges, corners and intervening
        // samples follow the rotated footprint, not its unrotated dimensions.
        for(int dx:new int[]{0,-rx,rx,-rx/2,rx/2})for(int dz:new int[]{0,-rz,rz,-rz/2,rz/2}){
            int px=x+dx,pz=z+dz;
            int y=generator.getFirstOccupiedHeight(px,pz,Heightmap.Types.WORLD_SURFACE_WG,level,randomState);
            if(y<generator.getSeaLevel() || y<level.getMinBuildHeight()+12 || y+size.getY()>=level.getMaxBuildHeight())
                return Optional.empty();
            var biome=ctx.biomeSource().getNoiseBiome(QuartPos.fromBlock(px),QuartPos.fromBlock(y+1),
                    QuartPos.fromBlock(pz),randomState.sampler());
            if(biome.is(BiomeTags.IS_OCEAN) || biome.is(BiomeTags.IS_RIVER) || biome.is(Biomes.DEEP_DARK)
                    || biome.is(Biomes.LUSH_CAVES) || biome.is(Biomes.DRIPSTONE_CAVES))return Optional.empty();
            // The first solid and first non-air heights must agree even at
            // elevated water levels. No dependence on adjacent chunk loads.
            if(generator.getFirstOccupiedHeight(px,pz,Heightmap.Types.OCEAN_FLOOR_WG,level,randomState)!=y)
                return Optional.empty();
            heights[index++]=y;
            min=Math.min(min,y);
            max=Math.max(max,y);
            if(max-min>relief)return Optional.empty();
        }
        Arrays.sort(heights);
        int floor=heights[heights.length/2];
        var centre=new BlockPos(x,floor,z);
        var pivot=new BlockPos(sheet.getSize().getX()/2,0,sheet.getSize().getZ()/2);
        var origin=centre.subtract(pivot.rotate(turn));
        return Optional.of(new GenerationStub(centre.above(),builder->
                builder.addPiece(new Ruin(manager,template,turn,origin))));
    }

    private record Layout(List<BlockPos> tiles,List<BlockPos> guards){}
    private static final Map<StructureTemplate,Layout> LAYOUTS=Collections.synchronizedMap(new WeakHashMap<>());

    // Only the occupied parts of the sparse y=0 layer get masonry underneath.
    // A reloaded datapack supplies new templates and therefore new footprints.
    private static Layout layout(StructureTemplate sheet){
        var nbt=sheet.save(new CompoundTag());
        var palette=nbt.getList("palette",Tag.TAG_COMPOUND);
        var cells=nbt.getList("blocks",Tag.TAG_COMPOUND);
        List<BlockPos> tiles=new ArrayList<>(),guards=new ArrayList<>();
        for(int i=0;i<cells.size();i++){
            var cell=cells.getCompound(i);
            var p=cell.getList("pos",Tag.TAG_INT);
            String name=palette.getCompound(cell.getInt("state")).getString("Name");
            if(name.equals("minecraft:structure_block")){
                if(cell.getCompound("nbt").getString("metadata").equals("sentry")){
                    var feet=new BlockPos(p.getInt(0),p.getInt(1),p.getInt(2));
                    if(!guards.contains(feet))guards.add(feet);
                }
                continue;
            }
            if(p.getInt(1)!=0)continue;
            if(name.equals("minecraft:air") || name.endsWith("_air") || name.equals("minecraft:structure_void"))continue;
            tiles.add(new BlockPos(p.getInt(0),0,p.getInt(2)));
        }
        return new Layout(List.copyOf(tiles),List.copyOf(guards));
    }

    private static final class Ruin extends TemplateStructurePiece {
        private static final int FLAGS=Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;
        private static StructurePlaceSettings settings(Rotation rot){
            return new StructurePlaceSettings().setRotation(rot).setKeepLiquids(false)
                    .setIgnoreEntities(true).setKnownShape(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_BLOCK);
        }

        Ruin(StructureTemplateManager manager,ResourceLocation id,Rotation rot,BlockPos origin){
            super(PIECE.get(),0,manager,id,id.toString(),settings(rot),origin);
        }
        Ruin(StructurePieceSerializationContext context,CompoundTag tag){
            super(PIECE.get(),tag,context.structureTemplateManager(),
                    ignored->settings(Rotation.valueOf(tag.getString("Turn"))));
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context,CompoundTag tag){
            super.addAdditionalSaveData(context,tag);
            tag.putString("Turn",getRotation().name());
        }
        @Override protected void handleDataMarker(String marker,BlockPos pos,ServerLevelAccessor level,RandomSource random,BoundingBox bounds){
            if(marker.equals("sentry") && bounds.isInside(pos) && level instanceof WorldGenLevel world){
                world.setBlock(pos,Blocks.AIR.defaultBlockState(),FLAGS);
                RuinSentry.place(world,pos);
            }
        }

        private void clearSite(WorldGenLevel level,BoundingBox bounds){
            // SURFACE_STRUCTURES precedes vanilla vegetation. Clip any earlier
            // trees or plants from other features, including the rest of a
            // trunk crossing the roof. Nothing below the floor is flattened.
            var bb=getBoundingBox();
            int x0=Math.max(bounds.minX(),bb.minX()),x1=Math.min(bounds.maxX(),bb.maxX());
            int z0=Math.max(bounds.minZ(),bb.minZ()),z1=Math.min(bounds.maxZ(),bb.maxZ());
            var pos=new BlockPos.MutableBlockPos();
            for(int x=x0;x<=x1;x++)for(int z=z0;z<=z1;z++){
                for(int y=bb.minY()+1;y<=bounds.maxY();y++){
                    pos.set(x,y,z);
                    var state=level.getBlockState(pos);
                    if(y>bb.maxY() && !state.is(BlockTags.LOGS) && !state.is(BlockTags.LEAVES))break;
                    if(!state.isAir() && !state.is(Blocks.BEDROCK) && !state.hasBlockEntity())
                        level.setBlock(pos,Blocks.AIR.defaultBlockState(),FLAGS);
                }
            }
        }

        @Override public void postProcess(WorldGenLevel level,StructureManager structures,ChunkGenerator generator,
                                          RandomSource random,BoundingBox bounds,ChunkPos chunk,BlockPos pivot){
            if(level.getLevel().dimension()!=Level.OVERWORLD)return;
            int base=templatePosition.getY();
            Layout plan=LAYOUTS.computeIfAbsent(template,DerelictWorks::layout);
            clearSite(level,bounds);
            for(var local:plan.tiles){
                BlockPos tile=templatePosition.offset(local.rotate(getRotation()));
                if(!bounds.isInside(tile))continue;
                // Follow the downhill side to solid ground, with the first
                // underground brick bonded into the hillside as a footing.
                for(int d=1;d<=base-Math.max(bounds.minY(),level.getMinBuildHeight()+6);d++){
                    var pos=tile.below(d);
                    var old=level.getBlockState(pos);
                    if(old.is(Blocks.BEDROCK) || old.hasBlockEntity())break;
                    boolean solid=old.isSolidRender(level,pos);
                    if(d>1 && solid)break;
                    int weather=Math.floorMod(tile.getX()*17+tile.getZ()*7+d*19,11);
                    var material=weather<2?Blocks.CRACKED_DEEPSLATE_BRICKS:
                            weather<5?Blocks.COBBLED_DEEPSLATE:Blocks.DEEPSLATE_BRICKS;
                    level.setBlock(pos,material.defaultBlockState(),FLAGS);
                    if(solid)break;
                }
            }
            // Native placement rotates directional states and copies the
            // template's LootTable NBT, assigning its per-world LootTableSeed.
            // Never mutate the shared placement bounds on parallel callbacks.
            var clipped=placeSettings.copy().setBoundingBox(bounds);
            if(!template.placeInWorld(level,templatePosition,templatePosition,clipped,random,FLAGS))return;
            // A marker belongs to exactly one chunk. Its fully transformed
            // feet position uses the same rotation and origin as its floor.
            for(var local:plan.guards){
                var feet=templatePosition.offset(local.rotate(getRotation()));
                handleDataMarker("sentry",feet,level,random,bounds);
            }
        }
    }
}
