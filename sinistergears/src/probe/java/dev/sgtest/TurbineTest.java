package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.IWand;
import com.Polarice3.Goety.common.items.ModItems;
import com.Polarice3.Goety.common.items.magic.DarkStaff;
import com.Polarice3.Goety.common.items.magic.MagicFocus;
import com.Polarice3.Goety.common.magic.Spell;
import com.Polarice3.Goety.utils.WandUtil;
import dev.sinistergears.CorvidEntity;
import dev.sinistergears.CourtPiece;
import dev.sinistergears.FocusItems;
import dev.sinistergears.GearTypes;
import dev.sinistergears.SinisterGears;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.List;

import static dev.sgtest.SepulchreTest.check;

/** Supplement the royal spell probes with live equipment, type and workshop checks. */
final class TurbineTest {
    private static List<Item> foci(){
        return List.of(FocusItems.REGENT_FOCUS.get(),FocusItems.CASTLE_FOCUS.get(),FocusItems.GUARD_FOCUS.get(),
                FocusItems.CORVID_FOCUS.get(),FocusItems.FLYWHEEL_FOCUS.get(),FocusItems.POLARITY_FOCUS.get());
    }

    static void types(ServerLevel w,ItemStack staff){
        var plain=new ItemStack(ModItems.DARK_WAND.get());
        var gear=GearTypes.SPELL;
        check(staff.getItem() instanceof DarkStaff actual && actual.getSpellType()==gear && actual.getSpellTypes().contains(gear)
                && "gear".equals(gear.getBaseName()),"Tesla Staff uses Goety's gear type");
        for(var focus:foci()){
            var spell=((MagicFocus)focus).getSpell();
            check(spell instanceof Spell s && s.getSpellType()==gear && s.rightStaff(staff) && !s.rightStaff(plain),
                    focus+" matches gear staff only");
        }
        var tag=TagKey.create(Registries.ENTITY_TYPE,new ResourceLocation("sinistergears","gear_servants"));
        for(var piece:CourtPiece.values()){
            var mob=piece.type.get().create(w);
            check(mob!=null && mob.getMobType()==GearTypes.MOB && mob.getType().is(tag),piece.id+" gear servant");
        }
        var bird=SinisterGears.CORVID.get().create(w);
        check(bird!=null && bird.getMobType()==GearTypes.MOB && bird.getType().is(tag)
                && !EntityType.COW.is(tag),"brass corvid is a gear servant, cows excluded");
    }

    static void tooltips(Player p){
        var held=p.getMainHandItem();
        var attrs=held.getAttributeModifiers(EquipmentSlot.MAINHAND);
        check(attrs.get(Attributes.ATTACK_DAMAGE).stream().anyMatch(a->Math.abs(a.getAmount()-3)<.001)
                && attrs.get(Attributes.ATTACK_SPEED).stream().anyMatch(a->Math.abs(a.getAmount()+2.4)<.001),
                "main hand equipment modifiers produce 4 damage, 1.6 attack speed");
        String school=net.minecraft.ChatFormatting.stripFormatting(GearTypes.SPELL.getName().getString());
        var lines=held.getTooltipLines(p,TooltipFlag.NORMAL).stream().map(Component::getString).toList();
        var focusName=new ItemStack(FocusItems.REGENT_FOCUS.get()).getHoverName().getString();
        check((school.contains("齿轮") || school.equalsIgnoreCase("gear"))
                && lines.stream().anyMatch(s->s.contains(school))
                && lines.stream().anyMatch(s->s.contains(focusName))
                && lines.stream().anyMatch(s->s.contains(Component.translatable("item.modifiers.mainhand").getString())),
                "localized staff school, selected focus and equipment tooltip "+lines);
        for(var focus:foci()){
            var stack=new ItemStack(focus);
            check(stack.getTooltipLines(p,TooltipFlag.NORMAL).stream().anyMatch(s->s.getString().contains(school)),
                    focus+" tooltip includes "+school);
        }
    }

    private static void cast(ServerLevel w,ServerPlayer p,Item focus,boolean enhanced){
        var wand=new ItemStack(enhanced?FocusItems.ESCAPEMENT_WAND.get():ModItems.DARK_WAND.get());
        check(IWand.getItemHandler(wand).insertItem(0,new ItemStack(focus),false).isEmpty(),
                (enhanced?"Tesla Staff":"dark wand")+" socketed "+focus);
        p.setItemInHand(InteractionHand.MAIN_HAND,wand);
        var spell=((IWand)wand.getItem()).getSpell(wand);
        if(spell!=((MagicFocus)focus).getSpell())throw new AssertionError("incorrect socket "+focus);
        spell.SpellResult(w,p,wand,WandUtil.getStats(p,spell));
    }

    private static float flywheel(ServerLevel w,ServerPlayer p,boolean enhanced){
        var mob=EntityType.CREEPER.create(w);
        mob.moveTo(p.position().add(2,0,0));
        mob.setNoAi(true);
        if(!w.addFreshEntity(mob))throw new AssertionError("flywheel target");
        try{
            float hp=mob.getHealth();
            cast(w,p,FocusItems.FLYWHEEL_FOCUS.get(),enhanced);
            return hp-mob.getHealth();
        }finally{mob.discard();}
    }

    private static void polarity(ServerLevel w,ServerPlayer p,boolean enhanced){
        var drops=List.of(8,9,10,11).stream().map(distance->{
            var drop=new ItemEntity(w,p.getX()+distance,p.getY(),p.getZ(),new ItemStack(Items.COPPER_INGOT));
            drop.setDeltaMovement(Vec3.ZERO);
            drop.setNoPickUpDelay();
            if(!w.addFreshEntity(drop))throw new AssertionError("polarity target");
            return drop;
        }).toList();
        try{
            cast(w,p,FocusItems.POLARITY_FOCUS.get(),enhanced);
            var moved=drops.stream().map(drop->drop.getDeltaMovement().x<0).toList();
            check(moved.equals(List.of(true,enhanced,enhanced,false)),
                    (enhanced?"Tesla Staff":"dark wand")+" polarity at 8, 9, 10 and 11 blocks "+moved);
        }finally{drops.forEach(ItemEntity::discard);}
    }

    private static void corvid(ServerLevel w,ServerPlayer p){
        var barrel=p.blockPosition().south(10).above();
        check(w.isEmptyBlock(barrel) && w.setBlockAndUpdate(barrel,Blocks.BARREL.defaultBlockState()),
                "barrel ten blocks from player");
        try{
            var focus=FocusItems.CORVID_FOCUS.get();
            cast(w,p,focus,false);
            var area=p.getBoundingBox().inflate(16);
            var birds=w.getEntitiesOfClass(CorvidEntity.class,area);
            check(birds.size()==1 && birds.get(0).gatherRadius()==8 && !barrel.equals(birds.get(0).getBoundPos()),
                    "dark wand corvid gathers within 8 and cannot bind the barrel");
            var bird=birds.get(0);
            cast(w,p,focus,true);
            check(w.getEntitiesOfClass(CorvidEntity.class,area).size()==1 && bird.gatherRadius()==12
                    && barrel.equals(bird.getBoundPos()),"Tesla Staff binds the same corvid at 10 and raises radius to 12");
            cast(w,p,focus,false);
            check(bird.gatherRadius()==8,"ordinary recast removes the corvid bonus");
            bird.discard();
        }finally{w.removeBlock(barrel,false);}
    }

    static void workshop(ServerLevel w,ServerPlayer p){
        var held=p.getMainHandItem();
        p.setYRot(0);
        p.setYHeadRot(0);
        p.setXRot(0);
        p.setShiftKeyDown(false);
        try{
            float ordinary=flywheel(w,p,false),boosted=flywheel(w,p,true);
            check(ordinary>0 && Math.abs(boosted-ordinary-2*WandUtil.damageMultiply())<.01,
                    "flywheel hit with dark wand "+ordinary+", Tesla Staff "+boosted);
            corvid(w,p);
            polarity(w,p,false);
            polarity(w,p,true);
        }finally{p.setItemInHand(InteractionHand.MAIN_HAND,held);}
    }
}
