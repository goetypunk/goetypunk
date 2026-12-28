package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.common.blocks.entities.*;
import com.Polarice3.Goety.common.crafting.RitualRecipe;
import dev.sinistergears.SinisterGears;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Objects;

/** Assemble three Goety altar sites in a blank probe world. Do not fast-forward or invoke finish(). */
final class RitualTest {
    private static final String[] IDS={"soul_lathe","reliquary","soulbound_deployer"};
    private final BlockPos[] positions=new BlockPos[IDS.length];
    private final int[] balance=new int[IDS.length];
    private final RitualRecipe[] recipes=new RitualRecipe[IDS.length];
    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private Block block(String id){return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(new ResourceLocation("goety",id)));}
    private void place(ServerLevel world,BlockPos p,Block block){world.setBlockAndUpdate(p,block.defaultBlockState());}
    private CursedCageBlockEntity cage(ServerLevel world,int n){return (CursedCageBlockEntity)world.getBlockEntity(positions[n].below());}
    private DarkAltarBlockEntity altar(ServerLevel world,int n){return (DarkAltarBlockEntity)world.getBlockEntity(positions[n]);}
    private void site(ServerLevel world,BlockPos p,int id) {
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)place(world,p.offset(x,-1,z),Blocks.DEEPSLATE_TILES);
        if(id==2){
            for(int x=-2;x<=2;x++)for(int z=-1;z<=1;z++){
                place(world,p.offset(x,-3,z),Blocks.STONE);
                place(world,p.offset(x,-2,z),Blocks.RAIL);
            }
            for(int z=-2;z<=2;z++)for(int y=0;y<3;y++){
                place(world,p.offset(4,y,z),Blocks.DEEPSLATE_BRICKS);
                world.setBlockAndUpdate(p.offset(3,y,z),Blocks.LADDER.defaultBlockState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.WEST));
            }
            place(world,p.west(3),Blocks.CARVED_PUMPKIN);
        }else{
            place(world,p.east(3),Blocks.LAVA_CAULDRON);
            place(world,p.west(3),Blocks.ANVIL);
            place(world,p.north(3),Blocks.FURNACE);
            place(world,p.south(3),Blocks.FURNACE);
        }
        place(world,p.below(),block("cursed_cage"));
        var charge=new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety","totem_of_souls"))));
        ITotem.setSoulsAmount(charge,4000);
        cage(world,id).setItem(charge);
        balance[id]=cage(world,id).getSouls();
        place(world,p,block("dark_altar"));
        int k=0;
        var recipe=(RitualRecipe)world.getRecipeManager().byKey(SinisterGears.id(IDS[id])).orElseThrow();
        recipes[id]=recipe;
        for(var ingredient:recipe.getIngredients()){
            var pillar=p.offset(new int[]{-2,0,2,2,2,0,-2,-2}[k],0,new int[]{-2,-2,-2,0,2,2,2,0}[k]);
            place(world,pillar,block("pedestal"));
            var be=(PedestalBlockEntity)world.getBlockEntity(pillar);
            var held=ingredient.getItems()[0].copyWithCount(1);
            var spare=be.itemStackHandler.orElseThrow(IllegalStateException::new).insertItem(0,held,false);
            check(spare.isEmpty(),"pedestal rejected "+held+" "+pillar);
            k++;
        }
    }
    private void begin(ServerLevel world,ServerPlayer player,int n) {
        var before=player.getMainHandItem();
        var recipe=recipes[n];
        boolean mode=player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild=false;
            player.setItemInHand(InteractionHand.MAIN_HAND,recipe.getActivationItem().getItems()[0].copyWithCount(1));
            boolean matches=recipe.matches(world,positions[n],player,player.getMainHandItem());
            var altar=altar(world,n);
            boolean clicked=altar.activate(world,positions[n],player,InteractionHand.MAIN_HAND,Direction.UP);
            System.out.println("SG ALTAR START "+IDS[n]+" match "+matches+" accepted "+clicked
                    +" initial "+balance[n]+" SE, rate "+recipe.getSoulCost()+" per second, duration "+recipe.getDuration()+" seconds");
            check(matches&&clicked&&recipe==altar.getCurrentRitualRecipe(),"altar failed to start "+IDS[n]);
            check(player.getMainHandItem().isEmpty(),"activation item retained "+IDS[n]);
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND,before);
            player.getAbilities().instabuild=mode;
        }
    }
    private void finish(ServerLevel world,int n) {
        var altar=altar(world,n);
        var product=altar.itemStackHandler.orElseThrow(IllegalStateException::new).getStackInSlot(0);
        int payment=balance[n]-cage(world,n).getSouls();
        System.out.println("SG ALTAR RESULT "+IDS[n]+" "+product+" spent "+payment+" SE tick "+altar.currentTime);
        check(product.is(ForgeRegistries.ITEMS.getValue(SinisterGears.id(IDS[n])))&&product.getCount()==1,"missing product "+IDS[n]);
        check(payment==recipes[n].getSoulCost()*recipes[n].getDuration()&&payment==new int[]{480,240,1440}[n],
                "payment "+payment+" for "+IDS[n]);
        System.out.println("SG ALTAR PASS "+IDS[n]+" spent "+payment+" SE");
    }
    void tick(ServerLevel world,ServerPlayer player,BlockPos base,int t){
        if(t>=54&&t<=56) {
            int n=t-54;
            positions[n]=base.offset((n-1)*15,0,22);
            site(world,positions[n],n);
        }
        if(t>=64&&t<=66)begin(world,player,t-64);
        if(t>=317&&t<=319)finish(world,t-317);
    }
}
