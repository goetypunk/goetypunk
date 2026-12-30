package dev.sinistergears;

import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.*;
import net.minecraftforge.registries.RegistryObject;

/** Static fittings. No shafts, ticking entities, energy or lighting updates. */
public final class WorksDecor {
    private static BlockBehaviour.Properties metal(){
        return BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(2.4f,5).sound(SoundType.COPPER);
    }
    private static RegistryObject<Block> tile(String id,int light){
        return SinisterGears.BLOCKS.register(id,()->new Block(metal().lightLevel(s->light)));
    }
    public static final RegistryObject<Block> PLATE=tile("riveted_plate",0);
    public static final RegistryObject<Block> PATINA=tile("verdigris_plate",0);
    public static final RegistryObject<Block> VENT=tile("soot_vent",0);
    public static final RegistryObject<Block> WARNING=tile("warning_plate",0);
    public static final RegistryObject<Block> EMBER=tile("ember_lamp",15);
    public static final RegistryObject<Block> VIGIL=tile("vigil_lamp",15);
    public static final RegistryObject<Block> DUCT=SinisterGears.BLOCKS.register("flanged_pipe",()->new RotatedPillarBlock(metal()));
    public static final RegistryObject<Block> COLUMN=SinisterGears.BLOCKS.register("fluted_column",()->new RotatedPillarBlock(metal()));
    public static final RegistryObject<Block> GAUGE=SinisterGears.BLOCKS.register("pressure_dial",Faceplate::new);
    public static final RegistryObject<Block> WHEEL=SinisterGears.BLOCKS.register("gear_relief",Faceplate::new);
    static void register(){}
    private static final class Faceplate extends HorizontalDirectionalBlock {
        Faceplate(){super(metal());registerDefaultState(defaultBlockState().setValue(FACING,Direction.NORTH));}
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block,BlockState> builder){
            builder.add(FACING);
        }
        @Override public BlockState getStateForPlacement(BlockPlaceContext context){
            return defaultBlockState().setValue(FACING,context.getHorizontalDirection().getOpposite());
        }
        @Override public BlockState rotate(BlockState state,Rotation rotation){
            return state.setValue(FACING,rotation.rotate(state.getValue(FACING)));
        }
        @Override public BlockState mirror(BlockState state,Mirror mirror){
            return rotate(state,mirror.getRotation(state.getValue(FACING)));
        }
    }
}
