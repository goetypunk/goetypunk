package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.common.items.ModItems;
import com.Polarice3.Goety.utils.FocusReservation;
import com.Polarice3.Goety.utils.SEHelper;
import dev.sinistergears.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.Random;
import static dev.sgtest.SepulchreTest.check;

/** In-game regression check. Load actual Forge loot tables and use fixed, dispersed roll seeds. */
final class FactoryLootTest {
    private static final int ROLLS=4096;
    private static void sample(ServerLevel world,ServerPlayer player,String site,String guaranteed){
        boolean sentry=guaranteed==null;
        var source=new ResourceLocation("sinistergears",(sentry?"entities/":"chests/")+site);
        var loot=world.getServer().getLootData().getLootTable(source);
        var options=new LootParams.Builder(world).withParameter(LootContextParams.ORIGIN,player.position());
        if(sentry){
            var soldier=RuinSentry.TYPE.get().create(world);
            options.withParameter(LootContextParams.THIS_ENTITY,soldier)
                    .withParameter(LootContextParams.DAMAGE_SOURCE,world.damageSources().playerAttack(player));
        }
        var context=options.create(sentry?LootContextParamSets.ENTITY:LootContextParamSets.CHEST);
        var ordinary=ForgeRegistries.ITEMS.getValue(sentry?new ResourceLocation("goety","cursed_ingot"):
                new ResourceLocation("sinistergears",guaranteed+"_blueprint"));
        var extra=CourtBlueprint.of(CourtPiece.SOLDIER);
        int total=0;
        var seeds=new Random(25643281L+site.hashCode());
        for(int i=0;i<ROLLS;i++){
            int normal=0,plans=0;
            for(var stack:loot.getRandomItems(context,seeds.nextLong())){
                if(stack.is(ordinary))normal+=stack.getCount();
                if(stack.is(extra))plans+=stack.getCount();
            }
            if(sentry?(normal<1 || normal>3 || plans!=0):(normal!=1 || plans>1))
                throw new AssertionError(site+" roll "+i+" ordinary="+normal+" soldier="+plans);
            total+=plans;
        }
        check(sentry?total==0:total>ROLLS*.07 && total<ROLLS*.13,
                site+" soldier blueprints "+total+"/"+ROLLS+(sentry?", 1-3 cursed ingots each":", always one "+guaranteed+" blueprint"));
    }
    static boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(tick==85){
            w.setBlockAndUpdate(new BlockPos(0,230,0),Blocks.POLISHED_BLACKSTONE.defaultBlockState());
            p.setGameMode(GameType.SURVIVAL);
            p.teleportTo(w,.5,231,.5,0,-80);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance=0;
            p.getInventory().selected=0;
            var totem=new ItemStack(ModItems.TOTEM_OF_SOULS.get());
            ITotem.setSoulsAmount(totem,160);
            p.setItemInHand(InteractionHand.OFF_HAND,totem);
            p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(ModItems.DARK_WAND.get()));
            p.getInventory().setItem(2,new ItemStack(FocusItems.REGENT_FOCUS.get()));
            FocusReservation.toggle(p,FocusReservation.Source.INVENTORY,2);
            p.inventoryMenu.broadcastChanges();
        }
        if(tick==106){
            check(p.onGround() && p.getXRot()<-60 && !p.isShiftKeyDown() && SEHelper.getSoulAmountInt(p)==160,
                    "standing survival caster looking at open sky");
            p.gameMode.useItem(p,w,p.getMainHandItem(),InteractionHand.MAIN_HAND);
        }
        if(tick>=106 && tick<=134){
            if(SEHelper.getSoulAmountInt(p)!=160 || SEHelper.isOnCooldown(p,p.getInventory().getItem(2))
                    || !w.getEntitiesOfClass(RoyalOrder.class,p.getBoundingBox().inflate(32)).isEmpty())
                throw new AssertionError("wand charged or cast at sky on tick "+tick);
        }
        if(tick==134)check(true,"empty aim through survival wand consumed no souls and gave no cooldown or order");
        if(tick==135)sample(w,p,"ruin_sentry",null);
        if(tick==138)sample(w,p,"broken_pump","ominous_knight");
        if(tick==141)sample(w,p,"boiler_yard","profane_bishop");
        if(tick==144)sample(w,p,"loom_tower","soul_chariot");
        return tick>=145;
    }
}
