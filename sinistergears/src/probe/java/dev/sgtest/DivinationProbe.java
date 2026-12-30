package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.common.blocks.entities.CursedCageBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.DarkAltarBlockEntity;
import com.Polarice3.Goety.common.blocks.entities.PedestalBlockEntity;
import com.Polarice3.Goety.common.crafting.RitualRecipe;
import com.Polarice3.Goety.common.ritual.LocateRitual;
import dev.sinistergears.SinisterGears;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.Objects;

/**
 * An isolated altar above the unmodified spawn area. The engine is allowed
 * to search asynchronously, consume its natural duration and issue a real
 * map. No map tag, saved data or target position is supplied to the altar.
 */
final class DivinationProbe {
    private final BlockPos altarPos,target;
    private final DarkAltarBlockEntity altar;
    private final CursedCageBlockEntity cage;
    private final RitualRecipe recipe;
    private final int souls;
    private int age;
    DivinationProbe(ServerLevel world,ServerPlayer player,BlockPos target){
        this.target=target;
        var id=SinisterGears.id("locate/sunken_court");
        recipe=(RitualRecipe)world.getRecipeManager().byKey(id).orElseThrow();
        check(recipe.getRitual() instanceof LocateRitual&&"divination".equals(recipe.getCraftType())&&
                recipe.getActivationItem().test(new ItemStack(Items.MAP))&&
                recipe.getStructureTag()!=null&&recipe.getStructureTag().location().equals(SinisterGears.id("explorer_maps/sunken_court"))&&
                "filled_map.sinistergears.sunken_court".equals(recipe.getStructureName()),
                "Goety locate recipe "+id+" tag "+recipe.getStructureTag());
        altarPos=new BlockPos(player.getBlockX(),276,player.getBlockZ());
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)
            world.setBlockAndUpdate(altarPos.offset(x,-1,z),Blocks.DEEPSLATE_TILES.defaultBlockState());
        world.setBlockAndUpdate(altarPos.below(),goety("cursed_cage").defaultBlockState());
        cage=(CursedCageBlockEntity)world.getBlockEntity(altarPos.below());
        var charge=new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety","totem_of_souls"))));
        ITotem.setSoulsAmount(charge,4000);
        cage.setItem(charge);
        souls=cage.getSouls();
        world.setBlockAndUpdate(altarPos,goety("dark_altar").defaultBlockState());
        altar=(DarkAltarBlockEntity)world.getBlockEntity(altarPos);
        world.setBlockAndUpdate(altarPos.north(3),goety("crystal_ball").defaultBlockState());
        world.setBlockAndUpdate(altarPos.east(3),Blocks.SKELETON_SKULL.defaultBlockState());
        var flame=Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.LIT,true);
        for(int dx:new int[]{-3,3})for(int dz:new int[]{-3,-2,-1,1,2,3})
            world.setBlockAndUpdate(altarPos.offset(dx,0,dz),flame);
        for(int dz:new int[]{-3,3})for(int dx:new int[]{-1,1})
            world.setBlockAndUpdate(altarPos.offset(dx,0,dz),flame);
        int n=0;
        for(var ingredient:recipe.getIngredients()){
            var base=altarPos.offset(new int[]{-2,0,2,2,-2,-2,0,2}[n],0,new int[]{-2,-2,-2,0,0,2,2,2}[n]);
            world.setBlockAndUpdate(base,goety("pedestal").defaultBlockState());
            var pedestal=(PedestalBlockEntity)world.getBlockEntity(base);
            var held=ingredient.getItems()[0].copyWithCount(1);
            if(!pedestal.itemStackHandler.orElseThrow(IllegalStateException::new).insertItem(0,held,false).isEmpty())
                throw new AssertionError("pedestal refused "+held);
            n++;
        }
        check(n==5&&souls>=10,"prepared 5 offerings and charged Goety cage");
        player.teleportTo(world,altarPos.getX()+.5,altarPos.getY(),altarPos.getZ()+2.5,180,22);
        player.setGameMode(GameType.SURVIVAL);
        player.fallDistance=0;player.setDeltaMovement(Vec3.ZERO);
    }
    boolean step(ServerLevel world,ServerPlayer player){
        age++;
        if(age==12){
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.MAP));
            boolean accepted=altar.activate(world,altarPos,player,InteractionHand.MAIN_HAND,Direction.UP);
            check(accepted&&altar.getCurrentRitualRecipe()==recipe,"natural Goety altar activated with blank map");
        }
        if(age<=12)return false;
        var map=altar.itemStackHandler.orElseThrow(IllegalStateException::new).getStackInSlot(0);
        if(!map.is(Items.FILLED_MAP)){
            if(age>605||age>26&&altar.getCurrentRitualRecipe()==null)
                throw new AssertionError("divination stopped at "+age+" result="+map+" timer="+altar.currentTime+
                        " searchFailed="+altar.structureSearchFailed+" found="+altar.findStructurePos);
            return false;
        }
        var tags=map.getOrCreateTag().getList("Decorations",Tag.TAG_COMPOUND);
        var pin=tags.getCompound(0);
        double x=pin.getDouble("x"),z=pin.getDouble("z");
        int spent=souls-cage.getSouls();
        check(tags.size()==1&&MapItem.getSavedData(map,world)!=null&&map.hasCustomHoverName()&&
              Math.abs(x-target.getX())<.6&&Math.abs(z-target.getZ())<.6,
              "native Goety explorer map X="+x+" Z="+z+" vs /locate "+target.toShortString());
        check(spent==recipe.getSoulCost()*recipe.getDuration(),"divination consumed "+spent+" SE, tick "+age);
        return true;
    }
    private static Block goety(String id){
        return Objects.requireNonNull(ForgeRegistries.BLOCKS.getValue(new ResourceLocation("goety",id)));
    }
    private static void check(boolean ok,String msg){
        if(!ok)throw new AssertionError(msg);
        System.out.println("SG HALL PASS "+msg);
    }
}
