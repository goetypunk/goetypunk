package dev.sinistergears;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** Registration and the one client request. The server never accepts a board or a result. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class Gambit {
    public static final String ID="last_horologist";
    public static final RegistryObject<EntityType<Horologist>> BOSS=SinisterGears.ENTITIES.register(ID,()->
            EntityType.Builder.of(Horologist::new,MobCategory.MONSTER).sized(1.95f,4.34f)
                    .fireImmune().clientTrackingRange(12).updateInterval(1).build(SinisterGears.id(ID).toString()));
    public static final RegistryObject<Item> CLOCK=SinisterGears.ITEMS.register("duel_clock",ClockItem::new);
    public static final RegistryObject<Item> WATCH=SinisterGears.ITEMS.register("borrowed_second",BorrowedSecond::new);
    // Keep the old registry id so existing signets become usable ingredients.
    public static final RegistryObject<Item> SIGNET=SinisterGears.ITEMS.register("regent_signet",
            ()->new Item(new Item.Properties().rarity(Rarity.EPIC).fireResistant()));
    static final List<RegistryObject<EntityType<TableMan>>> TOKENS=new ArrayList<>();
    static final String[] NAMES={"pawn","knight","bishop","rook","queen","king"};
    static final CourtPiece[] COURT={CourtPiece.SOLDIER,CourtPiece.KNIGHT,CourtPiece.BISHOP,
            CourtPiece.CHARIOT,CourtPiece.QUEEN,CourtPiece.KING};
    static final SimpleChannel NET=NetworkRegistry.newSimpleChannel(SinisterGears.id("wager"),()->"sepulchre1","sepulchre1"::equals,"sepulchre1"::equals);
    static {
        for(int i=1;i<=6;i++){
            int role=i;
            String name="chess_"+NAMES[i-1];
            TOKENS.add(SinisterGears.ENTITIES.register(name,()->
                    EntityType.Builder.<TableMan>of((type,w)->new TableMan(type,w,role),MobCategory.MISC)
                            .sized(.65f,1f).fireImmune().noSave().noSummon()
                            .clientTrackingRange(12).updateInterval(20).build(SinisterGears.id(name).toString())));
        }
    }
    static void register(){
        NET.messageBuilder(Decision.class,0,NetworkDirection.PLAY_TO_SERVER)
                .encoder(Decision::write).decoder(Decision::new)
                .consumerMainThread((msg,ctx)->{
                    ServerPlayer player=ctx.get().getSender();
                    if(player!=null && player.serverLevel().getEntity(msg.id) instanceof Horologist boss)
                        boss.decide(player,msg.round,msg.ply,msg.move);
                    ctx.get().setPacketHandled(true);
                }).add();
    }
    public record Decision(UUID id,int round,int ply,int move){
        public static final int OVERTURN=-1, SKIP=-2;
        Decision(FriendlyByteBuf buf){this(buf.readUUID(),buf.readInt(),buf.readInt(),buf.readInt());}
        void write(FriendlyByteBuf buf){
            buf.writeUUID(id); buf.writeInt(round); buf.writeInt(ply); buf.writeInt(move);
        }
        public void send(){NET.sendToServer(this);}
    }
    static void attributes(EntityAttributeCreationEvent e){
        e.put(BOSS.get(),Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH,800).add(Attributes.ARMOR,15).add(Attributes.ARMOR_TOUGHNESS,6)
                .add(Attributes.ATTACK_DAMAGE,16).add(Attributes.KNOCKBACK_RESISTANCE,.96)
                .add(Attributes.MOVEMENT_SPEED,.255).add(Attributes.FOLLOW_RANGE,48).build());
    }
    static net.minecraft.network.chat.MutableComponent line(String key,Object... values){
        return Component.translatable("gambit.sinistergears."+key,values);
    }
    private static final class ClockItem extends Item {
        ClockItem(){super(new Properties().stacksTo(16).rarity(Rarity.RARE));}
        // A fresh clock always starts the Counterking. Old trial marks are ignored.
        @Override public InteractionResult useOn(UseOnContext ctx){
            var level=ctx.getLevel();
            var actor=ctx.getPlayer();
            if(actor==null || actor instanceof FakePlayer || actor.isSpectator()) return InteractionResult.PASS;
            if(actor.isShiftKeyDown())return InteractionResult.PASS;
            if(!(level instanceof ServerLevel world)) return InteractionResult.SUCCESS;
            if(world.getDifficulty()==Difficulty.PEACEFUL) return reject(actor,"peace");
            var point=ctx.getClickedPos().relative(ctx.getClickedFace());
            Vec3 home=Vec3.atBottomCenterOf(point);
            if(!(world.getBlockState(point.below()).is(SinisterGears.HEART.get()) ||
                    world.getBlockState(point.below()).isFaceSturdy(world,point.below(),net.minecraft.core.Direction.UP))
                    || actor.distanceToSqr(home)>100 || !world.getWorldBorder().isWithinBounds(point))
                return reject(actor,"floor");
            if(!world.getEntitiesOfClass(Horologist.class,new AABB(point).inflate(88),LivingEntity::isAlive).isEmpty()
                    || ArenaBook.get(world).busy(actor.getUUID())) return reject(actor,"busy");
            var floor=SunkenCourt.find(world,ctx.getClickedPos());
            if(floor==null && world.getBlockState(ctx.getClickedPos()).is(SinisterGears.HEART.get()))
                return reject(actor,"chipped");
            if(floor!=null){
                if(!floor.ready(world) || floor.origin().distanceToSqr(actor.position())>36*36) return reject(actor,"chipped");
                home=floor.origin();
                if(!world.getEntitiesOfClass(Horologist.class,new AABB(home,home).inflate(88),LivingEntity::isAlive).isEmpty())
                    return reject(actor,"busy");
            }
            Horologist boss=BOSS.get().create(world);
            if(boss==null) return InteractionResult.FAIL;
            boss.guise(4);
            if(floor!=null) boss.hall(floor.south());
            if(!boss.seat(home,actor)) return reject(actor,"space");
            boss.finalizeSpawn(world,world.getCurrentDifficultyAt(point),MobSpawnType.MOB_SUMMONED,null,null);
            if(!world.addFreshEntity(boss)) return InteractionResult.FAIL;
            boss.challenge((ServerPlayer)actor,home);
            if(!actor.getAbilities().instabuild) ctx.getItemInHand().shrink(1);
            return InteractionResult.CONSUME;
        }
        private InteractionResult reject(Player p,String reason){
            p.displayClientMessage(line(reason),true);
            return InteractionResult.FAIL;
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void target(net.minecraftforge.event.entity.living.LivingChangeTargetEvent event){
        var target=event.getNewTarget();
        if(target instanceof CourtServant c && c.crowned() || target instanceof Horologist h && h.sleeping())
            event.setNewTarget(null);
    }
    // Take the first qualifying approach in server tick order. A later player
    // can no longer steal white by walking closer between two boss scans.
    @SubscribeEvent public static void approach(net.minecraftforge.event.TickEvent.PlayerTickEvent event){
        if(event.phase!=net.minecraftforge.event.TickEvent.Phase.END || !(event.player instanceof ServerPlayer p)
                || p instanceof FakePlayer || p.isSpectator() || !p.isAlive())return;
        if(p.tickCount%10==0)CourtMilestones.visit(p);
        if(p.serverLevel().getDifficulty()==Difficulty.PEACEFUL)return;
        for(var h:p.serverLevel().getEntitiesOfClass(Horologist.class,p.getBoundingBox().inflate(12),Horologist::sleeping))
            h.approachThrone(p);
    }
    @SubscribeEvent public static void truce(LivingAttackEvent event){
        if(event.getEntity().level() instanceof ServerLevel world){
            if(event.getEntity() instanceof ServerPlayer player && !event.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)
                    && ArenaBook.get(world).protectedAtBoard(player)) event.setCanceled(true);
            else if(event.getSource().getEntity() instanceof ServerPlayer player && ArenaBook.get(world).protectedAtBoard(player))
                event.setCanceled(true);
        }
    }
    @SubscribeEvent(priority=net.minecraftforge.eventbus.api.EventPriority.LOWEST)
    public static void fallen(LivingDeathEvent event){
        if(event.getEntity() instanceof ServerPlayer player) ArenaBook.get(player.serverLevel()).forfeit(player.getUUID());
    }
    @SubscribeEvent public static void left(PlayerEvent.PlayerChangedDimensionEvent event){
        if(event.getEntity() instanceof ServerPlayer player){
            var old=player.serverLevel().getServer().getLevel(event.getFrom());
            if(old!=null) ArenaBook.get(old).forfeit(player.getUUID());
        }
    }
}
