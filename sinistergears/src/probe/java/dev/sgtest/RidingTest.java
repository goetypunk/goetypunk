package dev.sgtest;

import dev.sinistergears.*;
import net.minecraft.client.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.client.event.MovementInputUpdateEvent;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.*;

import static dev.sinistergears.CourtPiece.*;

final class RidingTest {
    static final int CROWN=1650, END=CROWN+580;
    private static final UUID GUEST = UUID.fromString("12345000-0000-0000-0000-000000000033");
    private ServerLevel world;
    private ServerPlayer player;
    private BlockPos stage;
    private Vec3 returnPos;
    private final List<CourtServant> guards = new ArrayList<>();
    private CourtServant knight;
    private Mob target;
    private Vec3 start;
    private double height, length, mountedHeight, distance, mountedLanding = -1;
    private boolean slam,sweep,blocked,missed,seat,hit,oldShield,acquired;
    private volatile int frame=-1, watch=-1, localInputs, columnStart=-1;
    private boolean crossed;
    private ChariotTest rams;
    private final Set<String> captured=new HashSet<>();
    private CameraType previous;
    private volatile int tripod = -1;
    private Entity observer;
    private static void check(boolean ok,String message) { if (!ok) throw new AssertionError(message); }
    private static void log(String s) { System.out.println("SG RIDE "+s); }

    void input(MovementInputUpdateEvent event) {
        if (frame<234 || frame>=385 || !(event.getEntity().getVehicle() instanceof KnightServant)) return;
        var input=event.getInput();
        // The steering regression assumes a rider looking straight south.
        // Set the simulated rider's input, leaving the mount's actual yaw free.
        event.getEntity().setYRot(0);
        event.getEntity().setXRot(0);
        input.leftImpulse=0;
        int t=++localInputs;
        input.jumping=t>=35 && t<46;
        input.forwardImpulse=t>=46 && t<70 ? 1f : t>=85 && t<=95 ? -1f : 0f;
        input.shiftKeyDown=t>=112;
    }
    private void photo(Minecraft mc,String id) {
        if (captured.add(id)) Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),
                msg->System.out.println("SG rider_frame "+id+" "+msg));
    }
    void client(Minecraft mc) {
        int f=frame;
        if (f<0 || mc.level==null || mc.player==null || mc.screen!=null) return;
        if (f>=CROWN) {
            crownFrame(mc,f-CROWN);
            return;
        }
        int r=f-570;
        if (r>=65 && r<=209 && mc.level.getEntity(watch) instanceof QueenServant queen) {
            float age=queen.actionAge(0);
            if (queen.action()==CourtServant.IMPRISON) {
                if (age>=6 && age<10) photo(mc,"unlatch");
                if (age>=36 && age<48) photo(mc,"clasp");
            }
            if (queen.action()==CourtServant.CUT) {
                if (age>=5 && age<8) photo(mc,"windup");
                if (age>=9 && age<12) photo(mc,"cleave");
            }
        }
        if (r>=634 && r<=638) photo(mc,"runthrough");
        if (columnStart>=0 && r>=columnStart && r<=columnStart+42) {
            int now=r-columnStart;
            if (Boolean.getBoolean("sg.chargeSequence")) photo(mc,"ram_"+now);
            if (now>=6 && now<=8) photo(mc,"bracing");
            if (now>=15 && now<=17) photo(mc,"column");
            if (now>=28 && now<=31) photo(mc,"overrun");
        }
        if (r>=900 && r<960 && Boolean.getBoolean("sg.chargeSequence")) photo(mc,"fling_"+(r-900));
        if (r>=421 && r<431) photo(mc,"masks");
        if (r>=447 && r<458) photo(mc,"robes");
        if (r>=463 && r<486 && mc.level.getEntity(watch) instanceof CourtServant bishop
                && bishop.action()==CourtServant.CAST) {
            float age=bishop.actionAge(0);
            if (age>=8 && age<12) photo(mc,"missal");
        }
        if (r>=514 && r<526) photo(mc,"worn");
        if (r>=534 && r<=537) photo(mc,"shatter");
        if (r>=540 && r<=543) photo(mc,"salvage");
        if (f>=20 && f<29) photo(mc,"shields");
        if (f>=55 && f<115 && mc.level.getEntity(watch) instanceof KnightServant unit) {
            float age=unit.actionAge(0);
            if (unit.action()==CourtServant.LEAP) {
                if(age>=12 && age<15) photo(mc,"raised");
                if(age>=17 && age<19) photo(mc,"fall");
                if(age>=23 && age<26) photo(mc,"landed");
            }
            if (unit.action()==CourtServant.CUT) {
                if(age>=3 && age<5) photo(mc,"draw");
                if(age>=6 && age<8) photo(mc,"sweep");
                if(age>=8 && age<11) photo(mc,"follow");
            }
        }
        if (f>=230 && f<380 && mc.player.getVehicle() instanceof KnightServant unit) {
            if (previous==null) previous=mc.options.getCameraType();
            int t=localInputs;
            boolean side=t>=16 && t<33 && mc.level.getEntity(tripod)!=null;
            var camera=t<33 ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK;
            if (mc.options.getCameraType()!=camera) mc.options.setCameraType(camera);
            Entity view=side ? mc.level.getEntity(tripod) : mc.player;
            if (mc.getCameraEntity()!=view) mc.setCameraEntity(view);
            if (t>=8 && t<15) photo(mc,"first_person");
            if (t>=23 && t<30 && side) photo(mc,"rider_side");
            if (t>=54 && t<62) photo(mc,"rider_jump");
            if (t>=95 && t<108) photo(mc,"rider_back");
        } else if (previous!=null) {
            mc.options.setCameraType(previous);
            mc.setCameraEntity(mc.player);
            previous=null;
        }
    }

    private void camera(double x,double y,double z,float yaw,float pitch) {
        player.teleportTo(world,stage.getX()+x+.5,stage.getY()+y,stage.getZ()+z+.5,yaw,pitch);
        player.setYHeadRot(yaw);
        player.getAbilities().flying=true;
        player.onUpdateAbilities();
    }
    private void buildArena() {
        for(int x=-17;x<=17;x++)for(int z=-10;z<=22;z++) {
            var block = Math.abs(x)%5==0 || z%5==0 ? Blocks.POLISHED_BASALT : Blocks.POLISHED_BLACKSTONE_BRICKS;
            if ((z==-2||z==2) && Math.abs(x)<=5) block=x%5==0 ? Blocks.SHROOMLIGHT : Blocks.CUT_COPPER;
            world.setBlockAndUpdate(stage.offset(x,-1,z),block.defaultBlockState());
        }
        for(int x=-22;x<=22;x++)for(int y=0;y<15;y++) {
            int k=Math.abs(Math.floorMod(x+4,8)-4);
            var b= y<=11-k && k<4 ? Blocks.NETHER_BRICKS : Blocks.DEEPSLATE_TILES;
            if (k==4 || y==11-k) b=Blocks.POLISHED_BASALT;
            if (k==0 && y>=2 && y<=9) b=y==5?Blocks.GILDED_BLACKSTONE:Blocks.RED_NETHER_BRICKS;
            if (k==4 && (y==2 || y==8)) b=Blocks.CHISELED_POLISHED_BLACKSTONE;
            world.setBlockAndUpdate(stage.offset(x,y,-6),b.defaultBlockState());
            if (k==4 || y==12-k) world.setBlockAndUpdate(stage.offset(x,y,-5),
                    (y==2||y==8?Blocks.CUT_COPPER:Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
            if (k==4 && y==3) {
                world.setBlockAndUpdate(stage.offset(x,y,-4),Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
                world.setBlockAndUpdate(stage.offset(x,y+1,-4),Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
        for (int z=-5;z<=22;z++)for(int y=0;y<14;y++) {
            int k=Math.abs(Math.floorMod(z+1,8)-4);
            world.setBlockAndUpdate(stage.offset(-15,y,z),(k==4 || y==11-k?Blocks.POLISHED_BASALT:
                    k<3 && y<11-k?Blocks.NETHER_BRICKS:Blocks.POLISHED_BLACKSTONE_BRICKS).defaultBlockState());
            if (k==4 && y%6==2) world.setBlockAndUpdate(stage.offset(-14,y,z),Blocks.SHROOMLIGHT.defaultBlockState());
        }
        // Keep the entire stroke lit even in a newly generated chunk before its skylight update.
        for(int x=-13;x<=13;x+=4)for(int z=-3;z<=21;z+=4)for(int y=1;y<=11;y+=4)
            world.setBlockAndUpdate(stage.offset(x,y,z),Blocks.LIGHT.defaultBlockState());
    }

    private CourtServant spawn(CourtPiece who,BlockPos at,boolean freeze,UUID owner) {
        var e=Objects.requireNonNull(who.type.get().create(world));
        if (player.getUUID().equals(owner)) e.setTrueOwner(player);
        else e.setOwnerId(owner);
        e.setPersistenceRequired();
        e.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,0,0);
        e.setYBodyRot(0);
        e.setYHeadRot(0);
        e.setFollowing();
        e.setNoAi(freeze);
        check(world.addFreshEntity(e),"spawn "+who);
        return e;
    }
    private Mob dummy(BlockPos at,boolean hostile) {
        Mob mob=Objects.requireNonNull((hostile ? EntityType.HUSK : EntityType.COW).create(world));
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(200);
        mob.setNoAi(true);
        mob.setPersistenceRequired();
        mob.moveTo(at.getX()+.5,at.getY(),at.getZ()+.5,180,0);
        check(world.addFreshEntity(mob),"dummy spawn");
        return mob;
    }
    private void shields() {
        var owner=player.getUUID();
        for (int i=0;i<=3;i++) {
            var unit=spawn(SOLDIER,stage.east(-3+2*i),true,owner);
            guards.add(unit);
            check(unit.shieldPoints()==3,"new shield");
            for (int h=0;h<i;h++) unit.hurt(world.damageSources().generic(),4+20*h);
            check(unit.getHealth()==44 && unit.shieldPoints()==3-i,"guard "+i+" HP "+unit.getHealth()+" left "+unit.shieldPoints());
            CompoundTag tag=unit.saveWithoutId(new CompoundTag());
            var clone=Objects.requireNonNull(SOLDIER.type.get().create(world));
            clone.load(tag);
            check(clone.shieldPoints()==3-i,"saved guard "+i);
            tag.remove("ShieldPoints");
            clone.load(tag);
            oldShield=clone.shieldPoints()==3;
            check(oldShield,"legacy shield default");
        }
        var ram=spawn(CHARIOT,stage.north(3).west(8),true,owner);
        var king=spawn(KING,stage.north(3).east(8),true,owner);
        var wall=ram.blockPosition().east(1);
        world.setBlockAndUpdate(wall,Blocks.OBSIDIAN.defaultBlockState());
        check(Math.abs(ram.getBbWidth()-2.56)<.01 && Math.abs(ram.getBbHeight()-2.46)<.01,"ram volume");
        check(king.getBbWidth()==1.625f && king.getBbHeight()==3.125f && king.getBbHeight()<QUEEN.height,"king envelope");
        check(!world.noCollision(ram,ram.getBoundingBox()),"new wheel collision missing");
        world.removeBlock(wall,false);
        check(world.noCollision(ram,ram.getBoundingBox()),"unexpected ram collision");
        log("VOLUME PASS ram "+ram.getBbWidth()+"x"+ram.getBbHeight()+" king "+king.getBbHeight()+" queen "+QUEEN.height);
        ram.discard();
        king.discard();
    }
    private void repair() {
        var e=guards.get(3);
        check(e.hurt(world.damageSources().generic(),12) && e.getHealth()<44 && e.shieldPoints()==0,"hit four");
        float hp=e.getHealth();
        var original=player.getAbilities().instabuild;
        try {
            player.getAbilities().instabuild=false;
            var stack=new ItemStack(Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(SOLDIER.repairMaterial())),6);
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            e.setOwnerId(GUEST);
            e.interact(player,InteractionHand.MAIN_HAND);
            check(e.shieldPoints()==0 && stack.getCount()==6,"guest restored shield");
            e.setTrueOwner(player);
            player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.GOLD_INGOT));
            e.interact(player,InteractionHand.MAIN_HAND);
            check(e.shieldPoints()==0 && e.getHealth()==hp,"wrong metal");
            player.setItemInHand(InteractionHand.MAIN_HAND,stack);
            e.interact(player,InteractionHand.MAIN_HAND);
            check(e.getHealth()==Math.min(44,hp+11)&&e.shieldPoints()==1 && stack.getCount()==5,"paired repair");
            e.setHealth(44);
            for (int i=2;i<=3;i++) {
                e.interact(player,InteractionHand.MAIN_HAND);
                check(e.shieldPoints()==i && stack.getCount()==6-i,"shield repair at full HP "+i);
            }
            e.interact(player,InteractionHand.MAIN_HAND);
            check(stack.getCount()==3 && e.shieldPoints()==3,"overrepair");
            var aggressor=dummy(stage.west(8),false);
            e.hurt(world.damageSources().mobAttack(aggressor),18);
            e.hurt(world.damageSources().mobProjectile(aggressor,aggressor),9);
            check(e.shieldPoints()==1 && e.getHealth()==44,"melee and ranged defense");
            aggressor.discard();
            log("SHIELD PASS 3 blocks, fourth hit "+(44-hp)+" HP, 3 ingots, save/load, old default, projectile, guest and full repair");
        } finally {
            player.getAbilities().instabuild=original;
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            guards.forEach(Entity::discard);
        }
    }

    private void beginDuel() {
        knight=spawn(KNIGHT,stage.east(5),false,player.getUUID());
        check(knight instanceof KnightServant && knight instanceof PlayerRideableJumping,"knight factory");
        start=knight.position();
        watch=knight.getId();
        target=dummy(stage.west(7),true);
        target.setPos(target.getX()-.875,target.getY(),target.getZ());
        knight.setPriorityTarget(target);
        knight.setTarget(target);
    }
    private void clearDuel() {
        if (knight!=null) knight.discard();
        if (target!=null) target.discard();
        knight=null;
        target=null;
        watch=-1;
    }
    private void track(int t) {
        knight.setTarget(target);
        Vec3 delta=knight.position().subtract(start);
        height=Math.max(height,delta.y);
        float damage=200-target.getHealth();
        if (!slam && damage>0) {
            slam=true;
            length=delta.horizontalDistance();
            log("OPENING tick "+t+" delta "+delta+" height "+height+" damage "+damage);
            check(Math.abs(height-5)<.001 && Math.abs(length-10)<.001 && Math.abs(delta.y)<.001,"wrong arc "+height+"/"+length);
            check(knight.action()==CourtServant.LEAP && damage==25 && knight.getHealth()==100,"opening damage");
            log("LEAP PASS height 5, length 10, damage 25, landing HP 100");
        }
        if (!sweep && damage>25) {
            sweep=true;
            check(knight.action()==CourtServant.CUT && damage==45,"wrong follow-up "+damage);
            check(knight.getAttributeValue(Attributes.ATTACK_DAMAGE)==20,"leaked impact boost");
            log("SLASH PASS follow-up 20, no second leap");
        }
    }
    private void mount() {
        var at=stage.south(4);
        var foreign=spawn(KNIGHT,at.west(2),false,GUEST);
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        foreign.interact(player,InteractionHand.MAIN_HAND);
        check(!player.isPassenger()&&!player.startRiding(foreign),"guest mounted");
        foreign.discard();
        knight=spawn(KNIGHT,at,false,player.getUUID());
        start=knight.position();
        observer=Objects.requireNonNull(EntityType.ARMOR_STAND.create(world));
        observer.setNoGravity(true);
        observer.setInvisible(true);
        observer.moveTo(start.x+3.65,start.y+.45,start.z+2.6,125f,6f);
        ((LivingEntity)observer).setYHeadRot(125f);
        world.addFreshEntity(observer);
        tripod=observer.getId();
        camera(.3,0,6,0,3);
        player.setGameMode(GameType.SURVIVAL);
        player.getAbilities().flying=false;
        player.onUpdateAbilities();
        player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(SinisterGears.BOOK.get()));
        knight.interact(player,InteractionHand.MAIN_HAND);
        check(!player.isPassenger(),"inspection caused mounting");
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        check(player.interactOn(knight,InteractionHand.MAIN_HAND).consumesAction() && knight.getControllingPassenger()==player
                && player.getVehicle()==knight && player.getControlledVehicle()==knight,"no owner control");
        seat=true;
        log("MOUNT PASS owner, no saddle, book and foreign checks, mounted "+player.position().subtract(start));
    }
    private void controls(int t) {
        if (!seat || knight==null) return;
        if(t==241) {
            target=dummy(stage.south(5).west(2),true);
        }
        if (target!=null && target.getHealth()<200) {
            float damage=200-target.getHealth();
            target.discard();
            target=null;
            check(knight.getControllingPassenger()==player && knight.action()==CourtServant.CUT && damage==20,"mounted damage "+damage);
            hit=true;
            check(Math.abs(((KnightServant)knight).mountedAim())>.9 && Math.abs(knight.getYRot())<1,
                    "rider steering yaw "+knight.getYRot()+" aim "+((KnightServant)knight).mountedAim());
            log("GUARD PASS mounted sword dealt "+damage+" HP without chasing or steering");
        }
        Vec3 v=knight.position().subtract(start);
        mountedHeight=Math.max(mountedHeight,v.y);
        distance=Math.max(distance,v.horizontalDistance());
        if(mountedLanding<0 && mountedHeight>2 && Math.abs(v.y)<.001) {
            mountedLanding=v.horizontalDistance();
            log("MOUNT LAND height "+mountedHeight+" blocks "+mountedLanding+" local "+localInputs);
        }
        if (t%20==0) log("INPUT tick "+t+" local "+localInputs+" delta "+v+" seat "+player.isPassenger()+" facing "+knight.getYRot());
        if (t==267) check(hit && distance<.1,"stationary rider lost control, distance "+distance);
        if (t==378) {
            check(localInputs>=112 && Math.abs(mountedHeight-5)<.1 && Math.abs(mountedLanding-10)<.12,
                    "jump/input failure "+mountedHeight+" / "+mountedLanding+" inputs "+localInputs);
            check(!knight.isVehicle() && !player.isPassenger(),"dismount failure");
            check(knight.getHealth()==100 && player.getHealth()==20,"mount or rider took damage");
            log("CONTROL PASS jump "+mountedHeight+", horizontal "+distance+", release and dismount");
        }
    }

    private final List<LivingEntity> cast=new ArrayList<>();
    private CourtServant leader,friend;
    private Mob primary,other,outside,passive,rear;
    private Vec3 fixed;
    private int captureTime=-1,pulses;
    private boolean restored,hurled,ran;
    private void resetCast() {
        for(var e:new ArrayList<>(cast)) if(!e.isRemoved())e.discard();
        cast.clear();
        leader=friend=null;
        primary=other=outside=passive=rear=null;
        watch=-1;
    }
    private CourtServant lead(CourtPiece role,BlockPos pos) {
        leader=spawn(role,pos,false,player.getUUID());
        leader.setOnGround(true);
        fixed=leader.position();
        cast.add(leader);
        watch=leader.getId();
        return leader;
    }
    private Mob mark(double dx,double dz,boolean hostile) {
        Mob mob=dummy(stage,hostile);
        mob.setPos(stage.getX()+.5+dx,stage.getY(),stage.getZ()+.5+dz);
        cast.add(mob);
        return mob;
    }
    private void direct() {
        leader.setTarget(primary);
        leader.setPriorityTarget(primary);
    }
    private void royal(int t) {
        if(t==0) {
            camera(0,.35,7,180,4);
            lead(KNIGHT,stage.east(5));
            primary=mark(0,0,true);
            other=mark(0,-2,true);
            outside=mark(0,2.7,true);
            passive=mark(-1.65,0,false);
            rear=mark(-1,1.8,true);
            for (int dy=0;dy<=2;dy++)world.setBlockAndUpdate(stage.south().above(dy),Blocks.IRON_BLOCK.defaultBlockState());
            friend=spawn(SOLDIER,stage.east(1).north(),true,player.getUUID());
            cast.add(friend);
            direct();
        }
        if (t==28) {
            Vec3 delta=leader.position().subtract(fixed);
            log("FIVE pos "+delta+" HP "+primary.getHealth()+"/"+other.getHealth()+"/"+outside.getHealth()+"/"+passive.getHealth()+"/"+rear.getHealth());
            for(int dy=0;dy<=2;dy++)world.removeBlock(stage.south().above(dy),false);
            check(primary.getHealth()==175 && other.getHealth()==175 && outside.getHealth()==200
                    && rear.getHealth()==200 && passive.getHealth()==200 && friend.shieldPoints()==3,"wrong dive victims");
            check(Math.abs(delta.horizontalDistance()-2.125)<.01,"dynamic arc at 5 "+delta);
            log("FIVE PASS 5 blocks, 2.125 travel, 2.875 blade, two hits of 25, wall, allies and bystanders safe");
        }
        if (t==30) {
            resetCast();
            lead(KNIGHT,stage.east(5));
            primary=mark(.1,0,true);
            direct();
        }
        if (t>=31 && t<62 && leader.action()==CourtServant.LEAP) hurled=true;
        if(t==62) {
            check(!hurled && primary.getHealth()<=180,"unexpected leap at 4.9");
            log("MIN PASS closed on foot at 4.9");
        }
        if(t==65) {
            resetCast();
            camera(3,.45,4.7,148,1);
            lead(QUEEN,stage);
            primary=mark(0,1.48,true);
            direct();
        }
        if (t>=66 && t<=183 && leader instanceof QueenServant queen) {
            if (queen.holding()) {
                if (captureTime<0) {
                    captureTime=t;
                    log("SEAL start "+t);
                    check(primary.getVehicle()==queen && !primary.canUpdate() && queen.action()==CourtServant.IMPRISON,"seal attachment");
                }
                check(fixed.distanceTo(queen.position())<.005 && !primary.canUpdate(),"queen or captive escaped");
                int age=t-captureTime;
                if(age>14)check(primary.distanceToSqr(queen)<2.6,"captive outside chest");
                if(age==16) {
                    primary.setDeltaMovement(1,1,1);
                    queen.setDeltaMovement(1,1,1);
                }
                if(age>16)check(primary.getDeltaMovement().lengthSqr()<.001 && queen.getDeltaMovement().lengthSqr()<.001,
                        "motion during seal");
            }
            if (captureTime>=0 && t<=captureTime+100) {
                int elapsed=t-captureTime;
                if(elapsed>0 && elapsed%20==0) {
                    pulses++;
                    log("PULSE "+elapsed+" HP "+primary.getHealth()+" sealed "+queen.holding());
                }
                check(primary.getHealth()==200-(elapsed/20)*10,"pressure "+elapsed+" HP "+primary.getHealth());
                if (elapsed==100) {
                    check(!primary.isPassenger() && primary.canUpdate() && !queen.holding() && pulses==5,"not released at 100");
                    log("SEAL PASS exact 100 ticks, five pulses of 10, both locked, passenger released");
                }
            }
        }
        if(t==184)check(captureTime>0 && pulses==5,"seal never started");
        if(t==185) {
            resetCast();
            camera(-4.2,2.4,4.2,-129,26);
            lead(QUEEN,stage);
            primary=mark(0,1.96,true);
            direct();
        }
        // The sword has picked a direction. Add the rest of the crowd before contact.
        // A nearer husk behind the Queen must not become the initial AI target of this test.
        if (t==189) {
            check(leader.action()==CourtServant.CUT,"no opening sweep");
            other=mark(2,1.3,true);
            outside=mark(0,3.8,true);
            rear=mark(0,-2.2,true);
            passive=mark(-2,1,false);
            friend=spawn(SOLDIER,stage.south(2).west(),true,player.getUUID());
            cast.add(friend);
            direct();
        }
        if (t==208) {
            log("ARC victims "+primary.getHealth()+"/"+other.getHealth()+"/"+rear.getHealth()+"/"+outside.getHealth()+"/"+passive.getHealth());
            check(primary.getHealth()==160 && other.getHealth()==160 && rear.getHealth()==200 && outside.getHealth()==200
                    && passive.getHealth()==200 && friend.shieldPoints()==3,"sweep geometry");
            log("ARC PASS 40 to each exposed foe in front, no rear, distant, civilian or friendly hits");
        }
        if (t==210) {
            resetCast();
            lead(QUEEN,stage);
            for(EntityType<?> type:List.of(EntityType.WITHER,EntityType.ENDER_DRAGON,EntityType.WARDEN,EntityType.ELDER_GUARDIAN,
                    Objects.requireNonNull(ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("goety:apostle"))))) {
                check(QueenServant.immune((LivingEntity)type.create(world)),"boss tag "+type);
            }
            primary=Objects.requireNonNull(EntityType.WARDEN.create(world));
            primary.setNoAi(true);
            primary.setPersistenceRequired();
            primary.setPos(leader.position().add(0,0,1.45));
            cast.add(primary);
            world.addFreshEntity(primary);
            direct();
        }
        if(t==232) {
            check(primary!=null && !primary.isPassenger() && primary.getHealth()<primary.getMaxHealth()
                    && leader.action()==CourtServant.CUT,"captured boss or failed to sweep");
            log("BOSS PASS dragon, wither, elder guardian, warden, Goety apostle, Warden took normal melee");
        }
        if(t==235) {
            resetCast();
            lead(QUEEN,stage);
            primary=mark(0,1.4,true);
            direct();
        }
        if(t==249) {
            check(primary.isPassenger() && !primary.canUpdate(),"no interrupt target");
            leader.discard();
            check(!primary.isPassenger() && primary.canUpdate(),"discard left target frozen");
            log("INTERRUPT PASS no leftover mount or update lock");
        }
        if(t==255) {
            resetCast();
            lead(QUEEN,stage);
            primary=mark(0,1.4,true);
            direct();
        }
        if(t==281) {
            var nbt=new CompoundTag();
            check(leader.save(nbt) && nbt.contains("Passengers") && nbt.getInt("SealTime")>0,"queen save lost seal");
            resetCast();
            var fresh=(QueenServant)EntityType.loadEntityRecursive(nbt,world,java.util.function.Function.identity());
            check(fresh!=null && fresh.getFirstPassenger() instanceof Mob,"no passenger restored");
            leader=fresh;primary=(Mob)fresh.getFirstPassenger();
            cast.add(leader);cast.add(primary);
            world.addFreshEntityWithPassengers(leader);
            log("RELOAD left "+nbt.getInt("SealTime")+" at "+primary.getHealth()+" HP");
        }
        if(t==294) {
            restored=leader instanceof QueenServant queen && queen.holding() && !primary.canUpdate();
            check(restored,"lost loaded seal");
        }
        if(t==365) {
            check(restored && primary.canUpdate() && !primary.isPassenger() && primary.getHealth()==150,"save/load total "+primary.getHealth());
            log("RELOAD PASS five pulses across entity reload");
        }
        if(t==368) {
            resetCast();
            camera(0,.3,7,180,4);
            lead(KING,stage);
            friend=spawn(SOLDIER,stage.north(3),true,player.getUUID());
            cast.add(friend);
            var nbt=leader.saveWithoutId(new CompoundTag());
            nbt.putInt("DecreeClock",190);
            leader.load(nbt);
            primary=mark(4,0,true);
        }
        if(t==401) {
            Vec3 delta=leader.position().subtract(fixed);
            log("RETREAT pos "+delta+" dist "+leader.distanceTo(primary)+" blessings "+friend.getActiveEffects().size());
            check(delta.x<-4 && Math.abs(delta.z)<3 && leader.getTarget()==null && primary.getHealth()==200
                    && !friend.getActiveEffects().isEmpty(),"king failed to retreat and bless");
            log("RETREAT PASS fled opposite the husk, no attack, decree active");
        }
        if(t==405) {
            resetCast();
            camera(0,1.36,2.8,180,4);
            for (int i=0;i<2;i++) {
                var royal=spawn(i==0?QUEEN:KING,stage.east(i*2-1),true,player.getUUID());
                royal.setHealth(royal.getMaxHealth()*.29f);
                cast.add(royal);
            }
        }
        if (t==432) {
            resetCast();
            camera(0,.15,3.86,180,4);
            for (int i=0;i<3;i++) {
                var cleric=spawn(BISHOP,stage.east(2*i-2),true,player.getUUID());
                cleric.setHealth(cleric.getMaxHealth()*(.96f-i*.34f));
                cast.add(cleric);
            }
        }
        if (t==458) {
            resetCast();
            camera(1.68,.22,3.8,156,3);
            lead(BISHOP,stage);
            primary=mark(0,10,true);
            direct();
        }
        if (t==486) {
            check(primary.getHealth()==187,"bishop cast did not deal 13 HP "+primary.getHealth());
            log("MISSAL PASS cast hit for 13");
            resetCast();
            camera(.4,1.72,10.45,178,11);
            int i=0;
            for (var k:CourtPiece.values()) {
                var unit=spawn(k,stage.east(4*(i%3-1)).south(4*(i/3)),true,player.getUUID());
                unit.setHealth(unit.getMaxHealth()*.28f);
                cast.add(unit);
                i++;
            }
        }
        if (t==527) for(var actor:cast)actor.kill();
        if (t==536) check(cast.size()==6 && cast.stream().allMatch(e->e.deathTime>=7 && e.deathTime<=11),"death clock");
        if (t==550) {
            check(cast.stream().allMatch(Entity::isRemoved),"death did not clear");
            log("SALVAGE PASS six death clocks and removal");
            resetCast();
            camera(0,1.6,7.1,180,12);
            lead(KING,stage);
            passive=mark(-2,0,false);
            friend=spawn(SOLDIER,stage.east(2),true,player.getUUID());
            cast.add(friend);
        }
        if (t==563) {
            check(leader.position().distanceTo(fixed)<.25,"king afraid of a friend");
            for (int dy=0;dy<4;dy++)for(int dz=-1;dz<=1;dz++)
                world.setBlockAndUpdate(stage.offset(-3,dy,dz),Blocks.IRON_BLOCK.defaultBlockState());
            passive.discard();
            friend.discard();
            primary=mark(3.21,0,true);
        }
        if(t==613) {
            Vec3 delta=leader.position().subtract(fixed);
            check(delta.horizontalDistance()>3 && leader.distanceTo(primary)>5 && primary.getHealth()==200,
                    "retreat blocked "+delta);
            log("FLANK PASS ignored friendly units, escaped around a wall "+delta);
            resetCast();
        }
        if(t==616) {
            resetCast();
            camera(6.7,2.1,10.2,132,17);
            lead(CHARIOT,stage);
            primary=mark(0,8,true);
            primary.setHealth(18);
            direct();
        }
        if (t>616 && t<653 && leader!=null && leader.action()==CourtServant.CHARGE && other==null) {
            other=mark(0,3.8,true);
            rear=mark(-.39,9.25,true);
            passive=mark(-.85,5.1,false);
            outside=mark(3.,6.1,true);
            friend=spawn(SOLDIER,stage.south(6).east(),true,player.getUUID());
            cast.add(friend);
        }
        if (t>616 && t<652 && leader!=null && leader.action()==CourtServant.IMPACT && !ran) {
            Vec3 delta=leader.position().subtract(fixed);
            log("RUNTHROUGH "+delta+" HP "+other.getHealth()+"/"+primary.getHealth()+"/"+rear.getHealth());
            check(other.getHealth()==172 && primary.isDeadOrDying() && rear.getHealth()==172,"charge lost an enemy");
            check(Math.abs(delta.z-12)<.19 && Math.abs(delta.x)<.45 && passive.getHealth()==172 &&
                    outside.getHealth()==200 && friend.shieldPoints()==3,"charge route or faction error");
            log("RUNTHROUGH PASS 28 per non-ally including livestock, first mark killed, 4-block overrun, ally safe");
            ran=true;
        }
        if (t==652) {
            check(ran,"no full run-through");
            resetCast();
            lead(CHARIOT,stage);
            primary=mark(0,6,true);
            direct();
        }
        if(t>652 && t<679 && leader!=null && leader.action()==CourtServant.CHARGE && other==null) {
            for(int x=-3;x<=3;x++)for(int y=0;y<4;y++)world.setBlockAndUpdate(stage.offset(x,y,4),Blocks.IRON_BLOCK.defaultBlockState());
            other=mark(0,5,true);
        }
        if(t==678) {
            Vec3 delta=leader.position().subtract(fixed);
            check(other!=null && other.getHealth()==200 && primary.getHealth()==200 && delta.z>1 && delta.z<2.5,"wall "+delta);
            log("WALL PASS ram stopped on solid blocks "+delta);
            resetCast();
            for(int x=-3;x<=3;x++)for(int y=0;y<4;y++)world.setBlockAndUpdate(stage.offset(x,y,4),Blocks.AIR.defaultBlockState());
            lead(CHARIOT,stage);
            primary=mark(0,5,true);
            direct();
        }
        if(t>678 && t<708 && leader!=null && leader.action()==CourtServant.CHARGE && other==null) {
            for(int x=-3;x<=3;x++)for(int z=3;z<=4;z++)world.setBlockAndUpdate(stage.offset(x,-1,z),Blocks.AIR.defaultBlockState());
            other=mark(0,6,true);
        }
        if(t==708) {
            Vec3 delta=leader.position().subtract(fixed);
            check(other!=null && other.getHealth()==200 && primary.getHealth()==200 && delta.z>1 && delta.z<3 && Math.abs(delta.y)<.2,"cliff "+delta);
            log("EDGE PASS ram stopped at drop "+delta);
            resetCast();
            prepareChargeLane();
            camera(8.05,2.72,5.32,92,22);
        }
        if(t==725) {
            // A real Goety target selection. No direct(), AI order, forced target or shove.
            lead(CHARIOT,stage);
            primary=mark(0,8,true);
        }
        if (t>725 && t<858 && leader!=null) {
            if (columnStart<0 && leader.action()==CourtServant.BRACE) {
                check(leader.getTarget()==primary,"chariot initial acquisition");
                columnStart=t;
                Vec3 toward=primary.position().subtract(leader.position()).multiply(1,0,1).normalize();
                other=mark(-4.1*toward.x,8-4.1*toward.z,true);
                rear=mark(1.46*toward.x,8+1.46*toward.z,true);
                passive=mark(-2.2*toward.x,8-2.2*toward.z,false);
                outside=mark(-4.6,6,true);
            }
            if (!crossed && columnStart>=0 && leader.action()==CourtServant.IMPACT) {
                Vec3 delta=leader.position().subtract(fixed);
                log("COLUMN endpoint "+delta+" HP "+other.getHealth()+"/"+primary.getHealth()+"/"+rear.getHealth());
                crossed=true;
                check(other.getHealth()==172 && primary.getHealth()==172 && rear.getHealth()==172
                        && passive.getHealth()==172 && outside.getHealth()==200,"automatic charge contacts");
                Vec3 beyond=delta.subtract(0,0,8);
                check(Math.abs(beyond.horizontalDistance()-4)<.18 && beyond.dot(Vec3.directionFromRotation(0,leader.getYRot()))>3.8,"automatic overrun "+beyond);
                log("COLUMN PASS acquired a husk, three hostiles and a cow hit once, passed the live target by 4 blocks");
            }
            if (crossed && t-columnStart>=34) resetCast();
        }
        if(t==858) {
            check(crossed,"chariot did not acquire or finish");
            resetCast();
            rams=new ChariotTest(world,player,stage);
            camera(10.24,3.35,13.69,143.2f,20);
        }
        if(t>=860 && t<1070 && rams!=null) rams.tick(t-860);
        if(t==1070) {
            check(rams!=null && rams.passed(),"missing impact tests");
            player.teleportTo(world,returnPos.x,returnPos.y,returnPos.z,180,4);
        }
    }

    private void prepareChargeLane() {
        // Clear the retreat wall and repair the drop. Bright ticks on the copper strips
        // span 0 through 12 blocks along a flat lane with the observer on its east.
        for(int dy=0;dy<4;dy++)for(int z=-1;z<=1;z++)
            world.setBlockAndUpdate(stage.offset(-3,dy,z),Blocks.AIR.defaultBlockState());
        for(int x=-6;x<=6;x++)for(int z=-4;z<=16;z++) {
            var floor=Math.abs(x)==2 ? (z>=0 && z<=12 && z%2==0?Blocks.SHROOMLIGHT:Blocks.CUT_COPPER)
                    : Math.abs(x)<2?Blocks.POLISHED_BASALT:Blocks.POLISHED_BLACKSTONE;
            world.setBlockAndUpdate(stage.offset(x,-1,z),floor.defaultBlockState());
        }
        for(int z=-6;z<=20;z++)for(int h=0;h<12;h++) {
            int a=Math.abs(Math.floorMod(z-1,4)-2);
            var b=a==2?Blocks.POLISHED_BASALT:h<=6-a?Blocks.NETHER_BRICKS:Blocks.DEEPSLATE_TILES;
            if(a==2 && (h==1 || h==5)) b=Blocks.CUT_COPPER;
            if(a==0 && (h==1 || h==3 || h==5)) b=Blocks.RED_NETHER_BRICKS;
            world.setBlockAndUpdate(stage.offset(-7,h,z),b.defaultBlockState());
            if(a==2 && h==2) {
                world.setBlockAndUpdate(stage.offset(-6,h,z),Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState());
                world.setBlockAndUpdate(stage.offset(-6,h+1,z),Blocks.SOUL_LANTERN.defaultBlockState());
            }
        }
    }

    private volatile int maskKing=-1,maskQueen=-1,maskFrames,gripFrames;
    private boolean contacted,dodged,suffocated,scorched,doused;
    private void crownFrame(Minecraft mc,int t) {
        if (t<68 && mc.level.getEntity(maskKing) instanceof CourtServant k
                && mc.level.getEntity(maskQueen) instanceof CourtServant q) {
            if (k.isUnmasked()==q.isUnmasked() && k.damageStage()==q.damageStage()) {
                int state=(k.isUnmasked()?1:0)+(k.damageStage()==2?2:0);
                maskFrames|=1<<state;
                if (t>=8) photo(mc,"royal_mask_"+state);
            }
        }
        if (t>=70 && t<102 && mc.level.getEntity(watch) instanceof QueenServant q && q.action()==CourtServant.CUT) {
            int age=(int)q.actionAge(0);
            if (age>=0 && age<=QueenServant.CUT_LENGTH && (Boolean.getBoolean("sg.crownSequence")
                    || age==8 || age==13 || age==17)) photo(mc,"royal_slash_"+age);
        }
        if (t>=102 && t<112) photo(mc,"queen_high");
        if (t>=125 && t<133) photo(mc,"queen_low");
        if (t>=147 && t<154) photo(mc,"queen_parapet");
        if (t>=284 && t<290) photo(mc,"king_exit");
        if (t>=332 && t<338) photo(mc,"king_heat");
        if (t>=383 && t<390) photo(mc,"king_pool");
        if (t>=428 && t<437) photo(mc,"king_gate");
        if (t>=470 && mc.level.getEntity(watch) instanceof QueenServant q) {
            float g=q.swordGuard(0);
            if (t<500 && g>0 && g<QueenServant.GUARD_TICKS) {
                gripFrames|=1;
                if (g>=3 && g<=5) photo(mc,"royal_turn");
            }
            if (t>=486 && t<500 && !q.isAggressive() && g==QueenServant.GUARD_TICKS) {
                gripFrames|=2;
                photo(mc,"royal_march");
            }
            if (t>=500 && t<532 && q.action()==CourtServant.CUT) {
                float age=q.actionAge(0);
                if (g<QueenServant.GUARD_TICKS) gripFrames|=32;
                if (age>=0 && age<8) gripFrames|=4;
                if (age>=16 && age<28) gripFrames|=8;
                if (Boolean.getBoolean("sg.crownSequence")) photo(mc,"royal_ready_"+(int)age);
            }
            if (t>=560 && g==0) {
                gripFrames|=16;
                photo(mc,"royal_rest");
            }
        }
    }
    private void toggle(CourtServant e,boolean bare) {
        float hp=e.getHealth();
        check(e.interact(player,InteractionHand.MAIN_HAND).consumesAction() && e.isUnmasked()==bare
                && e.getHealth()==hp && player.getMainHandItem().isEmpty(),"mask toggle "+e.piece()+" "+bare);
    }
    private void box(int lowX,int highX,int lowY,int highY,int lowZ,int highZ,net.minecraft.world.level.block.Block block) {
        for (var p:BlockPos.betweenClosed(stage.offset(lowX,lowY,lowZ),stage.offset(highX,highY,highZ)))
            world.setBlockAndUpdate(p,block.defaultBlockState());
    }
    private void aimAt(double z,int y) {
        primary=mark(0,z,true);
        primary.setPos(fixed.x,fixed.y+y,fixed.z+z);
        primary.setOnGround(true);
        direct();
    }
    private void bolt(String label) {
        log(label+" hp="+primary.getHealth()+" action="+leader.action()+" delta="+leader.position().subtract(fixed));
        check(primary.getHealth()==180 && leader.action()==CourtServant.CAST && !primary.isPassenger(),label+" expected one bolt");
        log(label+" PASS 20 magic, no melee or prison");
        resetCast();
    }
    private void crown(int t) {
        if (t==0) {
            resetCast();
            stage=stage.south(8);
            box(-11,11,0,6,-10,11,Blocks.AIR);
            box(-11,11,-1,-1,-10,11,Blocks.POLISHED_BLACKSTONE_BRICKS);
            box(-11,11,-1,-1,-2,-2,Blocks.CUT_COPPER);
            box(-11,11,-1,-1,2,2,Blocks.CUT_COPPER);
            for (int x=-10;x<=10;x+=4) box(x,x,-1,-1,-2,-2,Blocks.SHROOMLIGHT);
            camera(0,1.23,3.15,180,5);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            player.setShiftKeyDown(false);
            for (var role:List.of(QUEEN,KING)) {
                var royal=spawn(role,role==QUEEN?stage.west():stage.east(),true,player.getUUID());
                check(!royal.isUnmasked(),"mask default");
                if (role==QUEEN) maskQueen=royal.getId(); else maskKing=royal.getId();
                cast.add(royal);
                royal.interact(player,InteractionHand.OFF_HAND);
                check(!royal.isUnmasked(),"off hand toggle");
                royal.setOwnerId(GUEST);
                royal.interact(player,InteractionHand.MAIN_HAND);
                check(!royal.isUnmasked(),"guest mask toggle");
                royal.setTrueOwner(player);
            }
        }
        if (t==18 || t==36 || t==52) for (var unit:cast) {
            CourtServant e=(CourtServant)unit;
            if (t==36) e.setHealth(e.getMaxHealth()*.27f);
            toggle(e,t!=36);
            if (t==36) check(e.damageStage()==2,"mask became repaired");
        }
        if (t==68) {
            for (var unit:cast) {
                var e=(CourtServant)unit;
                var saved=e.saveWithoutId(new CompoundTag());
                var restored=Objects.requireNonNull(e.piece().type.get().create(world));
                restored.load(saved);
                check(restored.isUnmasked() && restored.damageStage()==2,"lost mask on NBT reload");
                var metal=Objects.requireNonNull(ForgeRegistries.ITEMS.getValue(e.piece().repairMaterial()));
                player.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(metal));
                e.interact(player,InteractionHand.MAIN_HAND);
                check(e.isUnmasked() && e.damageStage()==1,"repair replaced removed mask");
                player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
                toggle(e,false);
                saved.remove("MaskRemoved");
                restored.load(saved);
                check(!restored.isUnmasked(),"legacy mask import");
                e.setOwnerId(null);
                toggle(e,true);
                toggle(e,false);
            }
            log("MASK PASS both royals, owner and neutral, no guest or off hand, damage, repair, NBT, legacy. Client bits "+maskFrames);
            resetCast();
        }
        if (t==70) {
            camera(5.4,1.4,4.4,119,10);
            lead(QUEEN,stage);
            aimAt(2.62,0);
        }
        if (t>=71 && t<100 && !contacted && primary.getHealth()<200) {
            int age=(int)leader.actionAge(0);
            check(primary.getHealth()==160 && leader.action()==CourtServant.CUT && age==QueenServant.CONTACT,"sword timing "+age);
            contacted=true;
            log("EDGE PASS damage 40 at tick "+age);
        }
        if (t==100) {
            check(contacted,"no melee contact");
            resetCast();
            camera(5.25,1.52,4.3,119,7);
            box(-1,1,0,1,2,3,Blocks.CUT_COPPER);
            lead(QUEEN,stage);
            aimAt(2,2);
        }
        if (t==122) {
            bolt("HIGH");
            box(-1,1,0,1,2,3,Blocks.AIR);
            box(-1,1,0,1,-1,1,Blocks.CUT_COPPER);
            lead(QUEEN,stage.above(2));
            aimAt(2.75,-2);
        }
        if (t==144) {
            bolt("LOW");
            box(-1,1,0,1,-1,1,Blocks.AIR);
            camera(5.1,.64,4.2,119,6);
            box(-3,3,0,0,2,2,Blocks.CUT_COPPER);
            lead(QUEEN,stage);
            aimAt(2.9,0);
        }
        if (t==164) {
            bolt("PARAPET");
            box(-9,9,0,5,2,2,Blocks.COPPER_BLOCK);
            lead(QUEEN,stage);
            aimAt(3.2,0);
        }
        if (t==184) {
            check(leader.action()!=CourtServant.CAST && primary.getHealth()==200,"fired through full wall");
            log("COVER PASS solid wall blocked all shots");
            resetCast();
            box(-9,9,0,5,2,2,Blocks.AIR);
            lead(QUEEN,stage);
            aimAt(2.5,0);
        }
        if (t>=185 && t<202 && !dodged && leader.action()==CourtServant.CUT && leader.actionAge(0)>=6) {
            primary.setPos(fixed.x,fixed.y,fixed.z-2.5);
            dodged=true;
        }
        if (t==209) check(dodged && primary.getHealth()==200,"dodge was hit or countered too early");
        if (t==227) {
            bolt("MISSED");
            box(-9,9,0,0,2,2,Blocks.OAK_FENCE);
            lead(QUEEN,stage);
            aimAt(5.5,0);
        }
        if (t==243) check(primary.getHealth()==200 && leader.action()!=CourtServant.CAST,"skipped approach");
        if (t==274) {
            bolt("BLOCKED");
            box(-9,9,0,0,2,2,Blocks.AIR);
        }
        if (t==276) {
            camera(5.5,.9,5.1,130,6);
            lead(KING,stage);
            world.setBlockAndUpdate(stage.above(2),Blocks.IRON_BLOCK.defaultBlockState());
        }
        if (t>=276 && t<317) suffocated|=leader.getHealth()<60;
        if (t==317) {
            log("SUFFOCATION HP "+leader.getHealth()+" delta "+leader.position().subtract(fixed));
            check(suffocated && !leader.isInWall() && leader.position().distanceTo(fixed)>1.4
                    && world.getBlockState(stage.above(2)).is(Blocks.IRON_BLOCK),"stayed in suffocating block");
            log("SUFFOCATION PASS left the solid without breaking it");
            resetCast();
            world.removeBlock(stage.above(2),false);
        }
        if (t==320) {
            camera(6,.9,6.1,122,10);
            lead(KING,stage);
            var nbt=leader.saveWithoutId(new CompoundTag());
            nbt.putInt("DecreeClock",190);
            leader.load(nbt);
            friend=spawn(SOLDIER,stage.east(4),true,player.getUUID());
            cast.add(friend);
            world.setBlockAndUpdate(stage.below(),Blocks.NETHERRACK.defaultBlockState());
            world.setBlockAndUpdate(stage,Blocks.FIRE.defaultBlockState());
        }
        if (t>=320 && t<362) scorched|=leader.getHealth()<60;
        if (t==362) {
            log("FIRE HP "+leader.getHealth()+" delta "+leader.position().subtract(fixed));
            check(scorched && leader.position().distanceTo(fixed)>3 && leader.getTarget()==null && !friend.getActiveEffects().isEmpty(),
                    "failed to flee fire and bless");
            log("FIRE PASS no enemy, left live flame, still issued decree");
            resetCast();
            world.removeBlock(stage,false);
            world.setBlockAndUpdate(stage.below(),Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
        }
        if (t==365) {
            camera(2.5,2.4,7,180,22);
            box(3,6,-2,-2,-2,2,Blocks.CUT_COPPER);
            box(3,6,-1,-1,-2,2,Blocks.WATER);
            lead(KING,stage);
            leader.setSecondsOnFire(8);
        }
        if (t>=366 && t<411) doused|=leader.isInWater() && !leader.isOnFire();
        if (t==411) {
            log("WATER HP "+leader.getHealth()+" delta "+leader.position().subtract(fixed)+" fire "+leader.isOnFire()+" wet "+leader.isInWater());
            check(doused && !leader.isOnFire() && leader.position().distanceTo(fixed)>2,"did not use reachable shallow water");
            log("WATER PASS entered shallow pool to extinguish");
            resetCast();
            box(3,6,-1,-1,-2,2,Blocks.POLISHED_BLACKSTONE_BRICKS);
        }
        if (t==413) {
            camera(.5,.8,10.5,180,5);
            box(-1,-1,0,3,-2,9,Blocks.CUT_COPPER);
            box(2,2,0,3,-2,9,Blocks.CUT_COPPER);
            lead(KING,stage);
            leader.setPos(leader.position().add(.5,0,0));
            fixed=leader.position();
            var b=leader.getBoundingBox();
            check(leader.getBbWidth()==1.625f && leader.getBbHeight()==3.125f && world.noCollision(leader,b)
                    && !world.noCollision(leader,b.move(.20,0,0)) && !world.noCollision(leader,b.move(-.20,0,0)),"armour clearance");
            box(0,1,3,3,0,0,Blocks.CUT_COPPER);
            check(!world.noCollision(leader,b),"crown clearance");
            box(0,1,3,3,0,0,Blocks.AIR);
            primary=mark(.5,-9.6,true);
            var arrow=new net.minecraft.world.entity.projectile.Arrow(world,primary);
            arrow.setPos(fixed);
            check(leader.hurt(world.damageSources().arrow(arrow,primary),5),"projectile refused");
            arrow.discard();
        }
        if (t==459) {
            Vec3 delta=leader.position().subtract(fixed);
            log("PASSAGE HP "+leader.getHealth()+" delta "+delta);
            check(delta.z>4 && Math.abs(delta.x)<.21 && leader.getTarget()==null && primary.getHealth()==200,"passage or shot direction");
            log("PASSAGE PASS 1.625 x 3.125, ran away from shooter through two-wide gate");
            resetCast();
            box(-1,2,0,3,-2,9,Blocks.AIR);
        }
        if (t==470) {
            check(maskFrames==15,"missing royal mask sync "+maskFrames);
            camera(4.5,1.13,4.5,130,9);
            lead(QUEEN,stage.north(4));
            leader.setNoAi(true);
            leader.setYRot(0);
            leader.yHeadRot=leader.yBodyRot=0;
        }
        // Walk without a target, then acquire one without a pause. The client
        // must not run a second grip change before the cut.
        if (t>470 && t<=500) leader.setPos(fixed.add(0,0,(t-470)*4./30));
        if (t==500) {
            leader.setNoAi(false);
            fixed=leader.position();
            aimAt(2.62,0);
        }
        if (t==531) {
            check(primary.getHealth()==160,"advance into forehand strike");
            primary.discard();
            leader.setTarget(null);
            leader.setPriorityTarget(null);
            leader.setAggressive(false);
            leader.setNoAi(true);
        }
        if (t==575) {
            check(gripFrames==31,"movement/ready/attack/rest transitions "+gripFrames);
            log("GRIP PASS walk, no repeated grip change, forehand cut, recovery and rest");
            resetCast();
            log("ROYAL PASS masks, sword contact, shots, escape and dimensions");
            player.teleportTo(world,returnPos.x,returnPos.y,returnPos.z,180,4);
        }
    }

    boolean checkAim(ServerLevel level,ServerPlayer master,int t) {
        if(t==0){
            world=level;player=master;
            player.setGameMode(GameType.CREATIVE);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            stage=player.blockPosition().atY(242).south(45);
            buildArena();
            camera(.3,0,6,0,3);
        }
        if(t<18)return false;
        frame=234+t-18;
        if(t==18)mount();
        controls(frame);
        if(hit){
            System.out.println("SG PIN PASS seat yaw "+knight.getYRot()+" shoulder "+((KnightServant)knight).mountedAim());
            return true;
        }
        check(t<51,"no mounted cut");
        return false;
    }
    void step(ServerLevel level,ServerPlayer master,int t) {
        frame=t;
        if (t==0) {
            world=level;
            player=master;
            returnPos=player.position();
            player.setGameMode(GameType.CREATIVE);
            player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
            world.setDayTime(6000);
            world.setWeatherParameters(7200,0,false,false);
            stage=player.blockPosition().atY(242).south(45);
            buildArena();
            EggTest.run(world,player,stage.south(9));
            camera(0,.15,5.6,180,7);
        }
        if(t==5) shields();
        if(t==30) repair();
        if(t==35) camera(-.75,2.52,8.35,180,3);
        if(t==55) beginDuel();
        if(t>=55 && t<112 && knight!=null && target!=null) track(t);
        if(t==112) {
            clearDuel();
            check(slam && sweep,"no two-hit combo");
        }
        if(t==118) {
            for(int x=-7;x<=8;x++) world.setBlockAndUpdate(stage.offset(x,4,0),Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            beginDuel();
        }
        if(t>=118 && t<=159 && knight!=null && target!=null) {
            knight.setTarget(target);
            if(knight.action()==CourtServant.LEAP)blocked=true;
        }
        if(t==160) {
            float damage=200-target.getHealth();
            clearDuel();
            for(int x=-7;x<=8;x++) world.removeBlock(stage.offset(x,4,0),false);
            check(!blocked && damage>=20,"low ceiling "+blocked+" damage "+damage);
            log("CEILING PASS closed on foot under four-block ceiling");
        }
        if(t==168) beginDuel();
        if(t>=168 && t<199 && knight!=null && target!=null) {
            knight.setTarget(target);
            if(!missed && knight.action()==CourtServant.LEAP && knight.actionAge(0)>=7) {
                missed=true;
                target.teleportTo(target.getX(),target.getY(),target.getZ()+7);
            }
        }
        if(t==199) {
            boolean ok=missed && target.getHealth()==200;
            clearDuel();
            check(ok,"strike followed evading target");
            log("DODGE PASS moving out of the landing zone avoided damage");
        }
        if(t==234) mount();
        if(t>=234 && t<=378)controls(t);
        if(t==380) {
            if(player.isPassenger())player.stopRiding();
            if(observer!=null)observer.discard();
            clearDuel();
            player.setGameMode(GameType.CREATIVE);
            camera(4,1,5,180,4);
        }
        if(t==390) {
            knight=spawn(KNIGHT,stage.east(4),false,player.getUUID());
            target=dummy(stage.west(8),true);
        }
        if(t>=390 && t<495 && target!=null && target.getHealth()<200) {
            check(knight.action()==CourtServant.LEAP && target.getHealth()==175,"natural opener "+target.getHealth());
            check(knight.saveWithoutId(new CompoundTag()).getBoolean("SpentOpening"),"opener not persisted");
            target.discard();
            target=null;
            acquired=true;
            log("ACQUIRE PASS found a husk and landed the 25 HP strike without forced targeting at "+t);
        }
        if(t==545) {
            check(acquired,"no natural aggro");
            check(!knight.saveWithoutId(new CompoundTag()).getBoolean("SpentOpening"),"opener did not reset");
            log("RESET PASS disengagement armed a fresh opening");
            clearDuel();
            player.teleportTo(world,returnPos.x,returnPos.y,returnPos.z,180,4);
            player.getAbilities().flying=true;
            player.onUpdateAbilities();
        }
        if(t==550) {
            BlockPos at=BlockPos.containing(returnPos).atY(242).north(1).east(5);
            world.setBlockAndUpdate(at.below(),Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState());
            var guard=spawn(SOLDIER,at,true,player.getUUID());
            guard.hurt(world.damageSources().generic(),4);
            guard.hurt(world.damageSources().generic(),4);
            check(guard.shieldPoints()==1,"shield before save");
            log("SAVE PASS guard with one block left");
        }
        if(t>=570 && t<CROWN) royal(t-570);
        if(t>=CROWN && t<END) crown(t-CROWN);
        if(t==END)log("END");
    }
}

