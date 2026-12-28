package dev.sgtest;

import com.Polarice3.Goety.common.entities.ally.Summoned;
import com.Polarice3.Goety.common.items.ServantSpawnEggItem;
import dev.sinistergears.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.item.*;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.ForgeSpawnEggItem;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

final class EggTest {
    private static void check(boolean ok,String message) {
        if(!ok) throw new AssertionError("spawn eggs "+message);
    }

    private static Item egg(EntityType<?> type) {
        String id=ForgeRegistries.ENTITY_TYPES.getKey(type).getPath();
        Item result=ForgeRegistries.ITEMS.getValue(SinisterGears.id(id+"_spawn_egg"));
        check(result instanceof ServantSpawnEggItem && ForgeSpawnEggItem.fromEntityType(type)==result,id+" type");
        return result;
    }

    static void client(Minecraft mc) {
        CreativeModeTabs.tryRebuildTabContents(mc.level.enabledFeatures(),true,mc.level.registryAccess());
        var tabs=BuiltInRegistries.CREATIVE_MODE_TAB;
        var entries=new ArrayList<EntityType<?>>();
        for(var piece:CourtPiece.values())entries.add(piece.type.get());
        entries.add(SinisterGears.CORVID.get());
        for(var type:entries) {
            Item item=egg(type);
            for(var tab:List.of(tabs.get(SinisterGears.id("workshop")),tabs.get(CreativeModeTabs.SPAWN_EGGS))) {
                check(tab.getDisplayItems().stream().filter(stack->stack.is(item)).count()==1,tab.getDisplayName()+" "+item);
            }
            var model=mc.getItemRenderer().getItemModelShaper().getItemModel(new ItemStack(item));
            check(model!=mc.getModelManager().getMissingModel() && !model.getQuads(null,null,net.minecraft.util.RandomSource.create()).isEmpty(),"model "+item);
        }
        System.out.println("SG EGG TAB PASS 7 models in both creative tabs");
    }

    private static Summoned place(ServerLevel world,ServerPlayer player,BlockPos at,
                                  EntityType<?> type,boolean sneak,boolean success) {
        player.setShiftKeyDown(sneak);
        player.setPose(sneak?Pose.CROUCHING:Pose.STANDING);
        var hand=InteractionHand.MAIN_HAND;
        ItemStack stack=new ItemStack(egg(type));
        player.setItemInHand(hand,stack);
        var hit=new BlockHitResult(Vec3.atBottomCenterOf(at),Direction.UP,at.below(),false);
        var result=player.gameMode.useItemOn(player,world,stack,hand,hit);
        check(result.consumesAction()==success && stack.getCount()==1,"placement "+type+" "+sneak+" "+result);
        var list=world.getEntitiesOfClass(Summoned.class,new AABB(at).inflate(.2),unit->unit.getType()==type && unit.isAlive());
        check(list.size()==(success?1:0),"entities "+type+" "+list);
        if(!success)return null;
        var unit=list.get(0);
        check(!unit.isHostile() && unit.getTarget()==null,"hostile "+unit);
        check(Objects.equals(sneak?player.getUUID():null,unit.getOwnerId()),"owner "+unit);
        check(sneak?unit.getTrueOwner()==player:unit.getTrueOwner()==null,"master "+unit);
        if(unit instanceof CourtServant court) {
            check(court.getHealth()==court.piece().health,"health "+unit);
            if(court.piece()==CourtPiece.SOLDIER)check(court.shieldPoints()==3,"shield");
        }
        return unit;
    }

    static void run(ServerLevel world,ServerPlayer player,BlockPos at) {
        var roll=CourtRoll.get(world);
        var uuid=player.getUUID();
        var before=player.getMainHandItem();
        boolean shifted=player.isShiftKeyDown();
        Pose pose=player.getPose();
        try {
            for(CourtPiece piece:CourtPiece.values()) {
                var type=piece.type.get();
                int start=roll.count(uuid,piece);
                var neutral=place(world,player,at,type,false,true);
                check(roll.count(uuid,piece)==start,"neutral took a slot");
                var owned=place(world,player,at.east(4),type,true,true);
                check(roll.count(uuid,piece)==start+(piece.limit>0?1:0),"bound slot "+piece);
                if(piece.limit==2) {
                    var second=place(world,player,at.west(4),type,true,true);
                    place(world,player,at.west(8),type,true,false);
                    place(world,player,at.west(8),type,false,true).discard();
                    check(roll.count(uuid,piece)==2,"limit bypass");
                    second.discard();
                }
                owned.discard();
                neutral.discard();
                check(roll.count(uuid,piece)==start,"leaked slot "+piece);
            }
            for(boolean sneak:new boolean[]{false,true}) place(world,player,at,SinisterGears.CORVID.get(),sneak,true).discard();
            System.out.println("SG EGGS PASS Goety 7 neutral + 7 bound, both royal caps, free neutral at cap");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND,before);
            player.setShiftKeyDown(shifted);
            player.setPose(pose);
        }
    }
}
