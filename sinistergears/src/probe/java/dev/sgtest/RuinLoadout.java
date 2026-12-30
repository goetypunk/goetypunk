package dev.sgtest;

import dev.sinistergears.*;
import net.minecraft.core.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;
import static dev.sgtest.RuinProbe.check;

/** Test the generated entities before and after the photographer leaves.
 * The only constructed blocks are on an isolated bench after the last shot. */
final class RuinLoadout {
    private final ServerLevel world;
    private final ServerPlayer player;
    private final List<CourtServant> guards;
    private final AABB area;
    private final BlockPos pad;
    private final Item metal=goety("cursed_ingot");
    private final Item scroll=CourtBlueprint.of(CourtPiece.SOLDIER);
    private int age;
    private int trialAge;
    private float trialHealth;
    private boolean struck;
    private static Item goety(String name){
        return Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety",name)));
    }
    private static boolean startingHealth(CourtServant unit){
        float hp=unit.getHealth(),max=unit.getMaxHealth();
        return max==44&&hp>=max/3f-.00001f&&hp<=2f*max/3f+.00001f;
    }
    // Sample only the freshly generated occupants. No damage, movement,
    // command summons or access to the drop tables in the refit run.
    static List<Float> sampleHealth(ServerLevel world,BlockPos origin,int expected){
        var units=world.getEntitiesOfClass(CourtServant.class,new AABB(origin).inflate(52,56,52),RuinSentry::isGuard);
        var samples=new ArrayList<Float>();
        for(var unit:units){
            if(!startingHealth(unit))throw new AssertionError("guard outside 1/3..2/3 HP at "+
                    unit.blockPosition()+" "+unit.getHealth()+"/"+unit.getMaxHealth());
            samples.add(unit.getHealth());
        }
        check(samples.size()==expected,"natural guards HP /44 at "+origin.toShortString()+" "+samples+" expected "+expected);
        return samples;
    }
    RuinLoadout(ServerLevel world,ServerPlayer player,BlockPos origin,int expected,boolean melee){
        this.world=world;this.player=player;
        area=new AABB(origin).inflate(52,56,52);
        pad=melee?origin.above(38):null;
        guards=world.getEntitiesOfClass(CourtServant.class,area,RuinSentry::isGuard);
        check(guards.size()==expected,"natural guards "+guards.size()+" expected "+expected);
        for(var unit:guards)
            check(unit.piece()==CourtPiece.SOLDIER&&unit.getOwnerId()==null&&unit.isPersistenceRequired()&&unit.isHostile()&&
                    startingHealth(unit),"hostile persistent guard at "+unit.blockPosition().toShortString()+" HP "+unit.getHealth()+"/"+unit.getMaxHealth());
    }
    // Use one of the naturally generated guards, with no scripted target,
    // attack or damage. The temporary pad lies above the photographed site.
    private boolean duel(){
        var guard=guards.get(0);
        if(++trialAge==1){
            for(int x=-5;x<=5;x++)for(int z=-5;z<=5;z++)
                world.setBlockAndUpdate(pad.offset(x,-1,z),Blocks.IRON_BLOCK.defaultBlockState());
            guard.teleportTo(pad.getX()+.5,pad.getY(),pad.getZ()+.5);
            guard.getNavigation().stop();
            guard.setDeltaMovement(Vec3.ZERO);
            guard.setYRot(0);guard.yBodyRot=guard.yHeadRot=0;
            guard.fallDistance=0;
            player.teleportTo(world,pad.getX()+.5,pad.getY(),pad.getZ()+2.1,180,0);
            player.setGameMode(GameType.SURVIVAL);
            player.setDeltaMovement(Vec3.ZERO);player.fallDistance=0;
            trialHealth=player.getHealth();
            return false;
        }
        if(player.getHealth()>=trialHealth){
            if(trialAge>240)throw new AssertionError("guard did not hit player, target="+guard.getTarget()+
                    " difficulty="+world.getDifficulty()+" distance="+guard.distanceTo(player));
            return false;
        }
        check(player.getLastHurtByMob()==guard,"natural guard chose survival player and struck for "+
                (trialHealth-player.getHealth())+" HP after "+trialAge+" ticks");
        player.setGameMode(GameType.CREATIVE);
        player.teleportTo(world,pad.getX()+.5,pad.getY()+22,pad.getZ()+.5,180,60);
        player.getAbilities().flying=true;player.onUpdateAbilities();
        player.setDeltaMovement(Vec3.ZERO);
        struck=true;
        return true;
    }
    private int count(Item item){
        return world.getEntitiesOfClass(ItemEntity.class,area,it->it.getItem().is(item))
                .stream().mapToInt(it->it.getItem().getCount()).sum();
    }
    boolean finish(){
        if(pad!=null&&!struck&&!duel())return false;
        if(age++==0){
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            for(var guard:guards){
                int before=count(metal),pages=count(scroll);
                for(int n=0;n<6&&guard.isAlive();n++){
                    // Break any remaining shield through normal hit handling.
                    guard.invulnerableTime=0;
                    guard.hurt(world.damageSources().playerAttack(player),120);
                }
                check(guard.isDeadOrDying(),"player defeated guard "+guard.blockPosition().toShortString());
                int ingots=count(metal)-before,books=count(scroll)-pages;
                check(ingots>=1&&ingots<=3&&books>=0&&books<=1,"guard drops "+ingots+" cursed ingots, "+books+" soldier blueprints");
            }
        }
        return age>28;
    }

    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static void useCore(ServerLevel w,ServerPlayer p,BlockPos at){
        w.getBlockState(at).use(w,p,HAND,new BlockHitResult(Vec3.atCenterOf(at),Direction.SOUTH,at,false));
    }
    static void blueprints(ServerLevel w,ServerPlayer p){
        var heart=new BlockPos(p.getBlockX(),242,p.getBlockZ());
        var role=CourtPiece.SOLDIER;
        var formation=CourtFormation.of(role);
        for(int x=-4;x<=4;x++)for(int z=-4;z<=4;z++)
            w.setBlockAndUpdate(heart.offset(x,formation.baseY-1,z),Blocks.IRON_BLOCK.defaultBlockState());
        p.teleportTo(w,heart.getX()+.5,heart.getY()+formation.baseY,heart.getZ()+3.5,180,0);
        p.setGameMode(GameType.SURVIVAL);
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;p.setShiftKeyDown(false);
        for(var cell:formation.cells){
            var state=cell.material().defaultBlockState();
            if(state.is(SinisterGears.HEART.get()))state=state.setValue(TinHeartBlock.FACE,Direction.SOUTH);
            w.setBlockAndUpdate(cell.at(heart,Direction.SOUTH),state);
        }
        var catalyst=new ItemStack(goety("animation_core"));
        p.setItemInHand(HAND,catalyst);
        check(formation.test(w,heart,Direction.SOUTH).complete(),"unlearned test with complete soldier formation");
        useCore(w,p,heart);
        check(catalyst.getCount()==1&&w.getBlockState(heart).is(SinisterGears.HEART.get())&&
                formation.test(w,heart,Direction.SOUTH).complete()&&
                w.getEntitiesOfClass(CourtServant.class,new AABB(heart).inflate(6)).isEmpty(),
                "unlearned soldier blocked, structure and animation core retained");
        p.setItemInHand(HAND,ItemStack.EMPTY);
        for(var piece:CourtPiece.values()){
            if(CourtBlueprint.knows(p,piece))throw new AssertionError("already learned "+piece);
            var source=p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
            var item=CourtBlueprint.of(piece);
            w.getServer().getCommands().performPrefixedCommand(source,"give @s "+ForgeRegistries.ITEMS.getKey(item)+" 2");
            int slot=p.getInventory().findSlotMatchingItem(new ItemStack(item));
            if(slot<0)throw new AssertionError("failed /give for "+piece);
            var held=p.getInventory().removeItem(slot,2);
            p.setItemInHand(HAND,held);
            item.use(w,p,HAND);
            if(!CourtBlueprint.knows(p,piece)||held.getCount()!=1)throw new AssertionError("first read "+piece);
            item.use(w,p,HAND);
            check(held.getCount()==1&&CourtBlueprint.knows(p,piece),"survival blueprint learned once "+piece);
            if(piece==role){
                p.setItemInHand(HAND,catalyst);
                useCore(w,p,heart);
                var soldiers=w.getEntitiesOfClass(CourtServant.class,new AABB(heart).inflate(6),
                        unit->unit.piece()==role&&p.getUUID().equals(unit.getOwnerId()));
                check(catalyst.isEmpty()&&soldiers.size()==1&&!w.getBlockState(heart).is(SinisterGears.HEART.get()),
                        "same formation and core produced one owned soldier after learning");
            }
            p.setItemInHand(HAND,ItemStack.EMPTY);
        }
    }
}
