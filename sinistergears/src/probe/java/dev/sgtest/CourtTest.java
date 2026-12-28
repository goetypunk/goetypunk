package dev.sgtest;

import dev.sinistergears.*;
import com.Polarice3.Goety.utils.SEHelper;
import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.config.MainConfig;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalAxisKineticBlock;
import com.simibubi.create.content.kinetics.deployer.*;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import net.minecraft.core.*;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

import static dev.sinistergears.CourtPiece.*;

final class CourtTest {
    private BlockPos stage,machine,plain,altar;
    private UUID owner;
    private ServerLevel world;
    private ServerPlayer player;
    private final UUID guest=UUID.fromString("12345000-0000-0000-0000-000000000022");
    private CourtServant monarch,ally,other,hench,far,tooFar,foe,unit;
    private Mob dummy;
    private ItemStack account;
    private int starting,expected;
    private final List<CourtServant> display=new ArrayList<>();
    private boolean flag;
    private int charges;
    private double origin;
    private String attacks="";
    private final int[] station={0,0}, completed={0,0};
    private boolean runningLines;

    private void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private ItemStack item(String id){return new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(new ResourceLocation(id))));}
    private ItemStack core(){return item("goety:animation_core");}
    private void log(String s){System.out.println("SG COURT "+s);}
    private IItemHandler port(BlockPos pos){return world.getBlockEntity(pos).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);}
    private ItemStack use(BlockPos pos,ItemStack held){
        player.setItemInHand(InteractionHand.MAIN_HAND,held);
        boolean previous=player.getAbilities().instabuild;
        player.getAbilities().instabuild=false;
        try {
            world.getBlockState(pos).use(world,player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
        } finally {player.getAbilities().instabuild=previous;}
        return player.getMainHandItem();
    }
    private void build(CourtPiece role,BlockPos pos,Direction face) {
        for(var c:CourtFormation.of(role).cells) {
            var state=c.material().defaultBlockState();
            if(state.is(SinisterGears.HEART.get()))state=state.setValue(TinHeartBlock.FACE,face);
            world.setBlockAndUpdate(c.at(pos,face),state);
        }
    }
    private void clear(CourtPiece role,BlockPos pos,Direction face){
        for(var c:CourtFormation.of(role).cells)world.removeBlock(c.at(pos,face),false);
    }
    private List<CourtServant> nearby(BlockPos pos,int r){
        return world.getEntitiesOfClass(CourtServant.class,new AABB(pos).inflate(r));
    }
    private CourtServant spawn(CourtPiece piece,UUID master,BlockPos at){
        var e=Objects.requireNonNull(piece.type.get().create(world));
        e.setOwnerId(master);
        if(owner.equals(master))e.setTrueOwner(player);
        e.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        e.setPersistenceRequired();
        e.setNoAi(true);
        e.setNoGravity(true);
        if(!world.addFreshEntity(e))throw new AssertionError("spawn rejected "+piece);
        return e;
    }
    private void platform(){
        for(int z=-12;z<=12;z++)for(int x=-17;x<=17;x++) {
            Block block=(Math.abs(x)==16||Math.abs(z)==11||z==-5)?Blocks.POLISHED_BLACKSTONE_BRICKS:
                    (x%5==0||z%5==0?Blocks.POLISHED_ANDESITE:Blocks.DEEPSLATE_TILES);
            world.setBlockAndUpdate(stage.offset(x,-1,z),block.defaultBlockState());
        }
        for(int x=-13;x<=13;x++) {
            for(int y=0;y<8;y++){
                boolean rib=(x+15)%5==0;
                Block b=rib?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.DEEPSLATE_BRICKS;
                if(!rib && (y==6|| y==1)) b=Blocks.CHISELED_DEEPSLATE;
                world.setBlockAndUpdate(stage.offset(x,y,-9),b.defaultBlockState());
                if(rib)world.setBlockAndUpdate(stage.offset(x,y,-8),(y==1||y==6?Blocks.CUT_COPPER:Blocks.POLISHED_BLACKSTONE).defaultBlockState());
            }
            if(x%5==0)world.setBlockAndUpdate(stage.offset(x,2,-7),Blocks.SOUL_LANTERN.defaultBlockState());
        }
    }
    private void rotations(CourtPiece piece){
        var p=stage.above(5);
        for (Direction face:Direction.Plane.HORIZONTAL){
            build(piece,p,face);
            if(face==Direction.WEST){
                for(var cell:CourtFormation.of(piece).cells)if(cell.material()==Blocks.CUT_COPPER) {
                    var q=cell.at(p,face);
                    for(Block variant:List.of(Blocks.CUT_COPPER,Blocks.WAXED_CUT_COPPER,
                            Blocks.EXPOSED_CUT_COPPER,Blocks.WEATHERED_CUT_COPPER,Blocks.OXIDIZED_CUT_COPPER,
                            Blocks.WAXED_EXPOSED_CUT_COPPER,Blocks.WAXED_WEATHERED_CUT_COPPER,Blocks.WAXED_OXIDIZED_CUT_COPPER)){
                        world.setBlockAndUpdate(q,variant.defaultBlockState());
                        check(CourtFormation.of(piece).test(world,p,face).complete(),"copper weathering "+piece+" "+variant);
                    }
                    for(Block invalid:List.of(Blocks.COPPER_BLOCK,Blocks.CUT_COPPER_SLAB,Blocks.CUT_COPPER_STAIRS)){
                        world.setBlockAndUpdate(q,invalid.defaultBlockState());
                        check(!CourtFormation.of(piece).test(world,p,face).complete(),"wrong copper allowed "+invalid);
                    }
                    world.setBlockAndUpdate(q,Blocks.EXPOSED_CUT_COPPER.defaultBlockState());
                    log("COPPER PASS "+piece+" all 8 finishes, rejected raw block, slab, stair");
                    break;
                }
            }
            var f=CourtFormation.find(world,p,face.getClockWise(),null);
            check(f.complete()&&f.plan().piece==piece,"recognition "+piece+"/"+face);
            if(piece==SOLDIER){
                world.removeBlock(p.above(),false);
                check(!use(p,core()).isEmpty()&&world.getBlockState(p).is(SinisterGears.HEART.get()),"missing material consumed");
                build(piece,p,face);
                var at=p.above();
                world.setBlockAndUpdate(at,Blocks.COBBLESTONE.defaultBlockState());
                check(!use(p,core()).isEmpty()&&world.getBlockState(at).is(Blocks.COBBLESTONE),"wrong material consumed");
                build(piece,p,face);
                var blocker=cow(p.below(),30);
                check(!use(p,core()).isEmpty()&&CourtFormation.of(piece).test(world,p,face).complete(),"blocked landing consumed");
                blocker.discard();
            }
            check(!use(p,new ItemStack(SinisterGears.BOOK.get())).isEmpty()&&world.getBlockState(p).is(SinisterGears.HEART.get()),"inspection consumed");
            var held=use(p,core());
            var made=nearby(p,6);
            check(held.isEmpty()&&made.size()==1,"awaken "+piece+"/"+face+" held "+held+" spawned "+made);
            var servant=made.get(0);
            check(servant.piece()==piece && owner.equals(servant.getOwnerId()),"wrong owner or role");
            check(servant.getMaxHealth()==piece.health&&servant.getArmorValue()==piece.armor,"wrong stats "+piece);
            for(var c:CourtFormation.of(piece).cells)check(world.isEmptyBlock(c.at(p,face)),"residual block "+piece);
            servant.discard();
            check(CourtRoll.get(world).count(owner,piece)==0,"failed to release "+piece);
        }
        log("ROTATIONS PASS "+piece+" 4 directions");
    }
    private void cap(CourtPiece piece){
        var p=stage.above(5);
        var roll=CourtRoll.get(world);
        List<CourtServant> rows=new ArrayList<>();
        int count=piece.limit==0?10:piece.limit;
        for(int i=0;i<count;i++)rows.add(spawn(piece,owner,stage.offset(-14+i*2,0,-6)));
        check(CourtRoll.get(world.getServer().getLevel(net.minecraft.world.level.Level.NETHER))==roll,"dimension ledger");
        check(roll.accepts(guest,piece,null),"another player blocked");
        build(piece,p,Direction.SOUTH);
        if (piece.limit!=0) {
            check(!roll.accepts(owner,piece,null)&&roll.count(owner,piece)==count,"seat count "+piece);
            check(!use(p,core()).isEmpty()&&CourtFormation.of(piece).test(world,p,Direction.SOUTH).complete(),"consumed on cap "+piece);
            var restored=CourtRoll.load(roll.save(new CompoundTag()));
            check(!restored.accepts(owner,piece,null)&&restored.accepts(owner,piece,rows.get(0).getUUID()),"ledger save "+piece);
            var guestUnit=spawn(piece,guest,stage.offset(12,0,6));
            int prior=guestUnit.getOwnerClientId();
            guestUnit.setTrueOwner(player);
            check(guest.equals(guestUnit.getOwnerId())&&prior==guestUnit.getOwnerClientId(),"transfer ignored limit "+piece);
            guestUnit.discard();
            rows.remove(0).discard();
        }
        check(use(p,core()).isEmpty(),"seat was not reusable "+piece);
        for(var row:rows)row.discard();
        for(var e:nearby(p,5))e.discard();
        check(roll.count(owner,piece)==0,"ledger leak "+piece);
        log("CAP PASS "+piece+" limit "+piece.limit+" reload and per-master accounting");
    }

    private void hands(){
        machine=stage.offset(6,1,7);
        plain=stage.offset(-6,1,7);
        for(BlockPos p:List.of(machine,plain)){
            Block b=p.equals(machine)?SinisterGears.HAND.get():AllBlocks.DEPLOYER.get();
            BlockPos mot=p.west();
            var state=b.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.NORTH)
                    .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE,true);
            world.setBlockAndUpdate(p,state);
            b.setPlacedBy(world,p,state,player,new ItemStack(b));
            world.setBlockAndUpdate(mot,AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.EAST));
            ((CreativeMotorBlockEntity)world.getBlockEntity(mot)).generatedSpeed.setValue(128);
            build(SOLDIER,p.north(2),Direction.SOUTH);
        }
    }
    private void feed(){
        var soul=(HauntedDeployer.Machine)world.getBlockEntity(machine);
        var ordinary=(DeployerBlockEntity)world.getBlockEntity(plain);
        check(owner.equals(soul.boundOwner())&&owner.equals(soul.saveWithoutMetadata().getUUID("Owner")),"binding NBT");
        check(Math.abs(soul.getSpeed())==128,"rotation failed "+soul.getSpeed());
        check(HauntedDeployer.ownerOf(ordinary.getPlayer())==null,"ordinary deployer stole binding");
        check(owner.equals(HauntedDeployer.ownerOf(soul.getPlayer())),"proxy lost owner");
        check(port(machine).insertItem(0,core(),false).isEmpty()&&port(plain).insertItem(0,core(),false).isEmpty(),"deployer input");
        log("PROXY PASS speed "+soul.getSpeed()+" UUID "+soul.boundOwner());
    }
    private void checkHands(){
        var soul=(HauntedDeployer.Machine)world.getBlockEntity(machine);
        log("HAND after spin "+soul.saveWithoutMetadata());
        check(world.getBlockState(plain.north(2)).is(SinisterGears.HEART.get())&&!port(plain).getStackInSlot(0).isEmpty(),"ordinary deployer summoned");
        check(world.isEmptyBlock(machine.north(2))&&port(machine).getStackInSlot(0).isEmpty(),"failed to consume via deployer");
        var made=nearby(machine,36).stream().filter(e->e.piece()==SOLDIER&&owner.equals(e.getOwnerId())&&e!=ally&&e!=far&&e!=tooFar).toList();
        check(made.size()==1,"deployer servant "+made);
        made.get(0).discard();
        log("PROXY AWAKEN PASS activation with actual creative motor, stock deployer unchanged");
    }
    private Mob cow(BlockPos pos,float hp) {
        Mob mob=Objects.requireNonNull(EntityType.COW.create(world));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(hp);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        world.addFreshEntity(mob);
        return mob;
    }
    private void startPunch(){
        var hand=(HauntedDeployer.Machine)world.getBlockEntity(machine);
        account=item("goety:totem_of_souls");
        player.setItemInHand(InteractionHand.OFF_HAND,account);
        starting=ITotem.currentSouls(account);
        dummy=cow(machine.north(2).below(),.1f);
        expected=SEHelper.getSoulGiven(dummy)*Math.max(1,MainConfig.SoulTakenMultiplier.get());
        hand.changeMode();
        check(port(machine).insertItem(0,new ItemStack(Items.DIAMOND_SWORD),false).isEmpty(),"sword rejected");
        log("PUNCH BEGIN "+starting+" expected "+expected);
    }
    private void checkPunch(){
        int end=ITotem.currentSouls(account);
        log("PUNCH DEAD "+!dummy.isAlive()+" souls "+starting+" -> "+end);
        check(!dummy.isAlive(),"deployer did not punch target");
        check(expected>0&&end-starting==expected,"incorrect SE actual "+(end-starting)+" expected "+expected);
        log("PUNCH PASS "+end+" SE");
    }
    private void clearHands(){
        for(BlockPos p:List.of(machine,plain)){
            clear(SOLDIER,p.north(2),Direction.SOUTH);
            world.removeBlock(p.west(),false);
            world.removeBlock(p,false);
        }
        player.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
    }

    private List<MobEffectInstance> boosts(LivingEntity e) {
        return e.getActiveEffects().stream().filter(i->i.getEffect()==MobEffects.DAMAGE_BOOST||i.getEffect()==MobEffects.REGENERATION
                ||i.getEffect()==MobEffects.DAMAGE_RESISTANCE).toList();
    }
    private void startKing(){
        monarch=spawn(KING,owner,stage);
        ally=spawn(SOLDIER,owner,stage.west(3));
        hench=spawn(CHARIOT,owner,stage.east(4));
        foe=spawn(SOLDIER,guest,stage.east(7));
        check(!monarch.doHurtTarget(foe),"king has an attack");
        monarch.setTarget(foe);
        check(monarch.getTarget()==null,"king can acquire targets");
        for (int d:List.of(200,201)) {
            var bp=stage.east(d);
            world.setChunkForced(bp.getX()>>4,bp.getZ()>>4,true);
            world.getChunkAt(bp);
        }
    }
    private void checkKing(){
        var shared=boosts(ally);
        log("DECREE clock "+monarch.saveWithoutId(new CompoundTag()).getInt("DecreeClock")+" on "+monarch.tickCount+" effects "+shared+" border "+boosts(far)+" beyond "+boosts(tooFar));
        check(shared.size()==1&&shared.get(0).getAmplifier()==(shared.get(0).getEffect()==MobEffects.DAMAGE_RESISTANCE?1:2)
                &&shared.get(0).getDuration()>=299&&shared.get(0).getDuration()<=300,"decree level or duration");
        var key=shared.get(0).getEffect();
        check(hench.hasEffect(key)&&other.hasEffect(key)&&far.hasEffect(key),"missing shared blessing");
        check(boosts(monarch).isEmpty()&&boosts(foe).isEmpty()&&boosts(tooFar).isEmpty(),"edict radius or owner");
        log("KING PASS 200 ticks, 200 blocks included, 201 excluded, 300 ticks, same roll for all");
        Set<MobEffect> rolled=new HashSet<>();
        for(int i=0;i<60&&rolled.size()!=3;i++){
            ally.removeAllEffects();
            var save=monarch.saveWithoutId(new CompoundTag());
            save.putInt("DecreeClock",199);
            monarch.load(save);
            monarch.tick();
            var effects=boosts(ally);
            check(effects.size()==1,"edict did not roll exactly once");
            var fx=effects.get(0);
            check(fx.getDuration()==300&&fx.getAmplifier()==(fx.getEffect()==MobEffects.DAMAGE_RESISTANCE?1:2),"edict "+fx);
            if(rolled.add(fx.getEffect()))log("DECREE VARIANT PASS "+fx);
        }
        check(rolled.size()==3,"all three blessings");
    }
    private void upkeep(CourtPiece role){
        CourtServant model=spawn(role,owner,player.blockPosition().east(2));
        float max=model.getMaxHealth();
        boolean original=player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild=false;
            check(model.getType().is(com.Polarice3.Goety.init.ModTags.EntityTypes.NO_HEAL_SERVANTS),"missing no_heal tag");
            var correct=item(role.repairMaterial().toString());
            correct.setCount(5);
            player.setItemInHand(InteractionHand.MAIN_HAND,correct);
            model.interact(player,InteractionHand.MAIN_HAND);
            check(correct.getCount()==5&&model.damageStage()==0,"ingot spent on full health");
            model.setHealth(max*2f/3f);
            check(model.damageStage()==1,"cracked threshold");
            model.setHealth(max/3f);
            check(model.damageStage()==2,"fractured threshold");
            var wrong=item(role==BISHOP?"goety:cursed_ingot":"minecraft:gold_ingot");
            player.setItemInHand(InteractionHand.MAIN_HAND,wrong);
            model.interact(player,InteractionHand.MAIN_HAND);
            check(wrong.getCount()==1&&model.getHealth()==max/3f,"wrong ingot healed "+role);
            model.healServant();
            var healing=new com.Polarice3.Goety.common.magic.spells.SoulHealSpell();
            healing.SpellResult(world,player,ItemStack.EMPTY,healing.defaultStats());
            check(model.getHealth()==max/3f,"soul spell healed "+role);
            model.addEffect(new MobEffectInstance(MobEffects.REGENERATION,36,2));
            for(int j=0;j<15;j++)model.tick();
            check(model.getHealth()>max/3f,"regeneration blocked");
            model.removeAllEffects();
            model.setHealth(max/3f);
            player.setItemInHand(InteractionHand.MAIN_HAND,correct);
            model.interact(player,InteractionHand.MAIN_HAND);
            check(correct.getCount()==4&&model.damageStage()==1&&Math.abs(model.getHealth()-(max/3f+max/4f))<.01,"first repair");
            model.interact(player,InteractionHand.MAIN_HAND);
            check(correct.getCount()==3&&model.damageStage()==0,"second repair");
            model.interact(player,InteractionHand.MAIN_HAND);
            check(correct.getCount()==2&&model.getHealth()==max,"last repair");
            log("REPAIR PASS "+role+" "+role.repairMaterial()+" +"+max/4f+" HP, stage 0/1/2/1/0, no soul heal, regeneration III OK");
        } finally {
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.getAbilities().instabuild=original;
            model.discard();
        }
    }
    private void clearKing(){
        for(var e:new CourtServant[]{monarch,ally,other,hench,far,tooFar,foe})if(e!=null)e.discard();
        for(int d:List.of(200,201)) {
            var bp=stage.east(d);
            world.setChunkForced(bp.getX()>>4,bp.getZ()>>4,false);
        }
    }

    // Two physical lines. The probe only transports stacks through Forge item handlers.
    // Each processing step belongs to a powered deployer/press and Create's real depot behaviour.
    private BlockPos depot(int row,int column) {
        return stage.offset(-10+column*6,0,row==0?-3:3);
    }
    private String material(int row,int column) {
        return (row==0?new String[]{"sinistergears:soul_cog","minecraft:redstone","sinistergears:mourning_sheet"}:
                new String[]{"goety:animation_core","sinistergears:soul_cog","create:brass_sheet"})[column];
    }
    private void stations() {
        for(int row=0;row<2;row++)for(int col=0;col<4;col++){
            BlockPos tray=depot(row,col),upper=tray.above(2);
            world.setBlockAndUpdate(tray,AllBlocks.DEPOT.getDefaultState());
            if(col==3){
                world.setBlockAndUpdate(upper,AllBlocks.MECHANICAL_PRESS.getDefaultState()
                        .setValue(BlockStateProperties.HORIZONTAL_FACING,Direction.EAST));
            }else{
                var hand=(col==1?AllBlocks.DEPLOYER.get():SinisterGears.HAND.get());
                var state=hand.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.DOWN)
                        .setValue(DirectionalAxisKineticBlock.AXIS_ALONG_FIRST_COORDINATE,true);
                world.setBlockAndUpdate(upper,state);
                hand.setPlacedBy(world,upper,state,player,new ItemStack(hand));
            }
            world.setBlockAndUpdate(upper.west(),AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.EAST));
            ((CreativeMotorBlockEntity)world.getBlockEntity(upper.west())).generatedSpeed.setValue(192);
        }
        world.setBlockAndUpdate(depot(0,0).above(3),Blocks.REDSTONE_BLOCK.defaultBlockState());
    }
    private void putAt(BlockPos p,ItemStack s) {
        var left=port(p).insertItem(0,s,false);
        check(left.isEmpty(),"station input rejected "+left+" at "+p);
    }
    private void startRun(int row){
        for(int k=0;k<3;k++){
            if(row==1&&k==0&&completed[row]>0)continue;
            putAt(depot(row,k).above(2),item(material(row,k)));
        }
        putAt(depot(row,0),item(row==0?"create:precision_mechanism":"goety:empty_focus"));
        station[row]=0;
    }
    private void collect(int row){
        int col=station[row];
        if(col>3)return;
        var tray=depot(row,col);
        IItemHandler output=port(tray);
        for(int n=0;n<output.getSlots();n++){
            var test=output.extractItem(n,1,true);
            if(test.isEmpty()) continue;
            var expected=item(col==3?(row==0?"sinistergears:tin_heart":"goety:animation_core"):
                    (row==0?"sinistergears:incomplete_heart":"sinistergears:incomplete_core"));
            if(!test.is(expected.getItem()))continue;
            if(col<3&&col>0) {
                var serial=test.getTagElement("SequencedAssembly");
                if(serial==null||serial.getInt("Step")!=col+1)continue;
            }
            var made=output.extractItem(n,1,false);
            check(made.is(expected.getItem()),"wrong assembly output "+made);
            if(col<3) {
                var held=port(tray.above(2)).getStackInSlot(0);
                if(row==1&&col==0)check(held.is(core().getItem())&&held.getCount()==1,"lost mother core");
                else check(held.isEmpty(),"free ingredient "+held);
                putAt(depot(row,col+1),made);
            }
            station[row]++;
            log("FACTORY "+row+" step "+(col+1)+" "+made+" "+made.getTag());
            if(col==3&&++completed[row]<2)startRun(row);
            return;
        }
    }
    private void lines(int t){
        if(t==265)stations();
        if(t==278){
            for(int r=0;r<2;r++)for(int c=0;c<4;c++){
                var be=(com.simibubi.create.content.kinetics.base.KineticBlockEntity)world.getBlockEntity(depot(r,c).above(2));
                check(Math.abs(be.getSpeed())==192,"factory stalled at "+r+"/"+c+" "+be.getBlockState());
            }
            check(world.getBlockEntity(depot(0,0).above(2)).saveWithoutMetadata().getBoolean("Powered"),"redstone did not lock hand");
            startRun(0);
        }
        if(t==305){
            check(port(depot(0,0).above(2)).getStackInSlot(0).is(item(material(0,0)).getItem()),"redstone lock ineffective");
            world.removeBlock(depot(0,0).above(3),false);
            startRun(1);runningLines=true;
        }
        if(t>=305&&t<507&&runningLines){
            try {collect(0);collect(1);}
            catch(Throwable error){runningLines=false;throw error;}
        }
        if(t==507){
            for(int r=0;r<2;r++)if(station[r]<4) {
                var now=depot(r,station[r]);
                log("STALLED "+r+" "+station[r]+" "+world.getBlockEntity(now).saveWithoutMetadata()+" / "+
                        world.getBlockEntity(now.above(2)).saveWithoutMetadata());
            }
            check(completed[0]==2&&completed[1]==2,"batch test "+Arrays.toString(completed));
            log("FACTORY PASS two hearts, two cores, mother core retained, standard and bound hands, redstone lock");
        }
        if(t==510)for(int r=0;r<2;r++)for(int c=0;c<4;c++){
            BlockPos p=depot(r,c);
            for(var at:List.of(p.above(2).west(),p.above(2),p.above(3),p))world.removeBlock(at,false);
        }
    }


    private void beginDuel(CourtPiece who,int range){
        if(unit!=null)unit.discard();
        if(dummy!=null)dummy.discard();
        unit=spawn(who,owner,stage.north(3));
        unit.setNoGravity(false);
        unit.setNoAi(false);
        unit.setFollowing();
        dummy=cow(stage.north(3).south(range),200);
        unit.setTarget(dummy);
        unit.setPriorityTarget(dummy);
        flag=false;
        charges=0;
        origin=unit.getZ();
        attacks="";
    }
    private void duel(int wanted,int step) {
        if(unit==null||dummy==null||flag)return;
        unit.setTarget(dummy);
        if(unit.action()==CourtServant.CHARGE)charges++;
        if(!attacks.endsWith(" "+unit.action()))attacks+=" "+unit.action();
        if(dummy.getHealth()<200){
            flag=true;
            float hit=200-dummy.getHealth();
            log("HIT "+unit.piece()+" step "+step+" damage "+hit+" actions "+attacks+" travel "+(unit.getZ()-origin));
            check(Math.abs(wanted-hit)<.02,"wrong damage "+hit+" instead of "+wanted);
            if(unit.piece()==CHARIOT)check(charges>0&&unit.getZ()-origin>2,"ram without travel");
            if(wanted==40)check(unit.action()==CourtServant.CUT&&unit.getZ()-origin>1,"queen failed to move into melee");
            if(wanted==13||wanted==20&&unit.piece()==QUEEN)check(unit.action()==CourtServant.CAST,"projectile not used");
            unit.discard();dummy.discard();
        }else if(step==63)throw new AssertionError("no attack "+unit.piece()+" target "+unit.getTarget()+" commanded "+unit.isCommanded()
                +" actions "+attacks+" clock "+unit.tickCount+" distance "+unit.distanceTo(dummy));
    }

    private void camera(BlockPos at,double dz,double height,float pitch){
        player.teleportTo(world,at.getX()+.5,at.getY()+height,at.getZ()+.5+dz,180,pitch);
        player.setYHeadRot(180);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
    }
    private void pose(CourtServant e,float angle){
        e.setYRot(angle);e.setYHeadRot(angle);e.setYBodyRot(angle);
        e.yRotO=angle;e.yHeadRotO=angle;e.yBodyRotO=angle;
    }
    private void lineup(){
        for(var e:nearby(stage,30))e.discard();
        for(var e:world.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,new AABB(stage).inflate(20)))e.discard();
        for(int x=-24;x<=24;x++){
            int d=Math.abs(Math.floorMod(x+4,8)-4);
            int peak=10-d;
            for(int y=0;y<16;y++){
                Block detail=Blocks.DEEPSLATE_TILES;
                if(d==4)detail=y==1||y==9?Blocks.CHISELED_POLISHED_BLACKSTONE:Blocks.POLISHED_BASALT;
                else if(y>=2&&y<=peak){
                    detail=d==3||y==peak?Blocks.POLISHED_BLACKSTONE:Blocks.NETHER_BRICKS;
                    if(d==0&&y>=3&&y<=8)detail=Blocks.RED_NETHER_BRICKS;
                    if(y==5&&d<2||d==0&&y==6)detail=Blocks.GILDED_BLACKSTONE;
                }
                world.setBlockAndUpdate(stage.offset(x,y,-9),detail.defaultBlockState());
                var at=stage.offset(x,y,-8);
                if(d==4||y==peak+1){
                    world.setBlockAndUpdate(at,(y==1||y==8?Blocks.CUT_COPPER:Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
                }else if(d==3&&y>0&&y<8)world.setBlockAndUpdate(at,Blocks.CHISELED_DEEPSLATE.defaultBlockState());
                else world.removeBlock(at,false);
                var front=stage.offset(x,y,-7);
                if(y==2&&d==4)world.setBlockAndUpdate(front,Blocks.SOUL_LANTERN.defaultBlockState());
                else if(y==1&&d==4)world.setBlockAndUpdate(front,Blocks.CUT_COPPER.defaultBlockState());
                else if(y==0&&d==4)world.setBlockAndUpdate(front,Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
                else world.removeBlock(front,false);
            }
        }
        for(int z=-5;z<=9;z++)for(int x=-12;x<=12;x++){
            Block surface=Math.abs(x)<=9?Blocks.POLISHED_BLACKSTONE_BRICKS:Blocks.POLISHED_BASALT;
            if(Math.abs(x)==9||z==-4||z==2)surface=Blocks.DEEPSLATE_TILES;
            if((x==9||x==-9)&&(z==2||z==-4))surface=Blocks.SHROOMLIGHT;
            world.setBlockAndUpdate(stage.offset(x,-1,z),surface.defaultBlockState());
        }
        for(int i=0;i<6;i++) {
            var k=List.of(SOLDIER,KNIGHT,BISHOP,QUEEN,KING,CHARIOT).get(i);
            var e=spawn(k,owner,stage.offset(-7+i*3,0,-1));
            pose(e,i==1?21:i==5?57:0);
            display.add(e);
        }
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        camera(stage,7.85,.42,1);
    }
    private void focus(int i,double dz){
        var e=display.get(i);
        camera(e.blockPosition(),dz,.43f,4);
    }
    public boolean step(ServerLevel level,ServerPlayer master,BlockPos workshop,int t) {
        if (t==31) {
            world=level;player=master;owner=master.getUUID();stage=workshop.east(26);
            platform();
        }
        if(t>=35&&t<=40)rotations(CourtPiece.values()[t-35]);
        if(t>=42&&t<=47)cap(CourtPiece.values()[t-42]);
        if(t==50)for(var e:nearby(stage,16))e.discard();
        if(t==52)startKing();
        if(t==70){
            other=spawn(KING,owner,stage.south(3));
            far=spawn(SOLDIER,owner,stage.east(200));
            tooFar=spawn(SOLDIER,owner,stage.east(201));
        }
        if(t==80)hands();
        if(t==88)feed();
        if(t==150)checkHands();
        if(t==155)startPunch();
        if(t==220)checkPunch();
        if(t==225)clearHands();
        if(t==251)check(boosts(ally).isEmpty(),"decree before 200 ticks");
        if(t==252)checkKing();
        if(t==253)clearKing();
        if(t>=271&&t<=276)upkeep(CourtPiece.values()[t-271]);
        if(t>=265&&t<=510)lines(t);
        if(t==530) {
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            camera(stage,9,1,7);
            world.setDayTime(6000);
        }
        if(t>=545&&t<965){
            int index=(t-545)/70,step=(t-545)%70;
            if(step==0)beginDuel(List.of(SOLDIER,KNIGHT,BISHOP,CHARIOT,QUEEN,QUEEN).get(index),new int[]{2,3,8,9,9,5}[index]);
            duel(new int[]{9,20,13,28,20,40}[index],step);
            if(step==65){unit.discard();dummy.discard();}
            if(index==3&&step==17||index==4&&step==6)return true;
        }
        if(t==968)lineup();
        if(t==997)focus(3,3.8);
        if(t==1023)focus(4,3);
        if(t==1050)focus(1,3.9);
        if(t==1076)focus(2,3.4);
        if(t==1102)focus(5,4.35);
        if(t==1127)focus(0,2.7);
        if(t==1150){
            for(var e:display)e.discard();
            altar=stage.above(-CourtFormation.of(QUEEN).baseY);
            world.setBlockAndUpdate(altar,SinisterGears.HEART.get().defaultBlockState().setValue(TinHeartBlock.GUIDE,QUEEN.ordinal()+1));
            camera(stage,9.3,2.85f,2);
        }
        if(t==1180){
            world.setBlockAndUpdate(altar,SinisterGears.HEART.get().defaultBlockState());
            world.setBlockAndUpdate(altar.east(2),SinisterGears.HAND.get().defaultBlockState().setValue(BlockStateProperties.FACING,Direction.SOUTH));
            SinisterGears.HAND.get().setPlacedBy(world,altar.east(2),world.getBlockState(altar.east(2)),player,new ItemStack(SinisterGears.HAND.get()));
            camera(altar.east(),2.65,-.48,12);
        }
        if(t==1222){
            world.removeBlock(altar,false);
            world.removeBlock(altar.east(2),false);
            for(int k=0;k<3;k++){
                var e=spawn(KNIGHT,owner,stage.offset((k-1)*3,0,-1));
                e.setHealth(e.getMaxHealth()*(3-k)/3f);
                pose(e,18);
            }
            camera(stage,3.8,.62,6);
        }
        if(t==1250)log("ALL SCENES RAN");
        return Set.of(990,1016,1044,1069,1096,1121,1143,1174,1196,1203,1210,1244).contains(t);
    }
}

