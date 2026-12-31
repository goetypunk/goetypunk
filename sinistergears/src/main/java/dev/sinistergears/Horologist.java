package dev.sinistergears;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.syncher.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.*;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.registries.RegistryObject;
import com.Polarice3.Goety.common.effects.GoetyEffects;
import com.Polarice3.Goety.api.entities.IOwned;
import java.util.*;
import java.util.concurrent.*;
import com.mojang.logging.LogUtils;

/** The Last Horologist. One persistent encounter, two independent games, one shared army. */
public final class Horologist extends Monster {
    public static final double STEP=1.3, RADIUS_SQ=40*40;
    private static final EntityDataAccessor<CompoundTag> TABLE=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> REVIVALS=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> TRAIN=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<CompoundTag> STRIKE=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> GUISE=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<BlockPos> ORIGIN=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Integer> HALL=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Optional<UUID>> BAR_KEY=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean> ASLEEP=SynchedEntityData.defineId(Horologist.class,EntityDataSerializers.BOOLEAN);
    private final ServerBossEvent bar=new ServerBossEvent(getDisplayName(),BossEvent.BossBarColor.YELLOW,BossEvent.BossBarOverlay.NOTCHED_10);
    private UUID challenger;
    private Vec3 home;
    private ClockMatch game;
    private int round, wait, sequence;
    private int previousRoyal, approach;
    private Procession route;
    private Vec3 reserved;
    Procession route(){return route;}
    public float ceremonialYaw(float partial){
        if(route!=null)return route.heading(procession(partial),center());
        return Procession.yaw(getPosition(partial),center());
    }
    Vec3 ceremonialPosition(float partial){
        return route==null?getPosition(partial):route.at(procession(partial));
    }
    public float entrance(float partial){
        if(route==null || !playing())return Float.POSITIVE_INFINITY;
        return Math.max(0,level().getGameTime()-route.start()+partial);
    }
    public float procession(float partial){return entrance(partial)-Procession.opening(round());}
    public float muster(float partial){return route==null?Float.POSITIVE_INFINITY:procession(partial)-route.duration();}
    private boolean loading, finished, rebuild, entombed, rekindled;
    private long matchSeed;
    private int rateLimit;
    private long nextInjury;
    private final Set<UUID> contributors=new HashSet<>();
    private final Set<UUID> skipVotes=new HashSet<>();
    private int electorate;

    private final TableMan[] actors=new TableMan[64];
    private final List<Integer> recruits=new ArrayList<>();
    private CompletableFuture<Integer> thinking;
    private static final ThreadPoolExecutor BRAIN=new ThreadPoolExecutor(0,1,25,TimeUnit.SECONDS,
            new ArrayBlockingQueue<>(64),task->{
                Thread t=new Thread(task,"Sinister Gears Chess");
                t.setDaemon(true);
                return t;
            });
    private Verdict attack;
    private ClockMatch.Frame rendered;
    private CompoundTag lastDisplay;
    private Verdict shown;
    private CompoundTag lastAttack;

    public Horologist(EntityType<? extends Horologist> type,Level world){
        super(type,world);
        refreshDimensions();
        if(!world.isClientSide)entityData.set(BAR_KEY,Optional.of(bar.getId()));
        xpReward=240;
        setPersistenceRequired();
        setMaxUpStep(1.05f);
    }
    @Override protected void registerGoals(){}
    @Override protected void defineSynchedData(){
        super.defineSynchedData();
        entityData.define(TABLE,new CompoundTag());
        entityData.define(TRAIN,0);
        entityData.define(REVIVALS,0);
        entityData.define(STRIKE,new CompoundTag());
        entityData.define(GUISE,4);
        entityData.define(HALL,-1);
        entityData.define(ASLEEP,false);
        entityData.define(BAR_KEY,Optional.empty());
        entityData.define(ORIGIN,BlockPos.ZERO);
    }
    // A trial clock chooses one persistent opponent, even if a different clock
    // is later held. Phase, challenge owner and chess state stay orthogonal.
    public int guise(){return entityData.get(GUISE);}
    void guise(int value){
        int next=Mth.clamp(value,0,4);
        entityData.set(GUISE,next);
        if(next>0 && !hasCustomName())setCustomName(Gambit.line("host"+next));
        bar.setName(getDisplayName());
    }
    Component gameTitle(int number){
        return Gambit.line(guise()==0?"bar"+number:"bar"+guise()+"_"+number);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key){
        super.onSyncedDataUpdated(key);
        if(GUISE.equals(key)) refreshDimensions();
        if(BAR_KEY.equals(key) && level().isClientSide)
            entityData.get(BAR_KEY).ifPresent(id->CrownBar.track(id,this));
        if(TABLE.equals(key) && level().isClientSide){
            var t=entityData.get(TABLE);
            route=t.contains("Route")?Procession.load(t.getCompound("Route"),0):null;
        }
    }
    @Override public EntityDimensions getDimensions(Pose p){
        if(entityData==null || !entityData.hasItem(GUISE)) return super.getDimensions(p);
        return switch(guise()){
            case 1->EntityDimensions.scalable(2.64f,3.98f);
            case 2->EntityDimensions.scalable(1.73f,4.81f);
            case 3->EntityDimensions.scalable(3.21f,5.57f);
            case 4->EntityDimensions.scalable(3.86f,7.53f);
            default->super.getDimensions(p);
        };
    }
    public boolean venting(){
        var v=verdict();
        return guise()==1 && v!=null && v.venting(level().getGameTime());
    }
    // A castling destination is a point locked at the start of the warning.
    // It may be blocked by then. Never push the boss into the player or a wall.
    private void castle(ServerLevel world,Vec3 anchor){
        Vec3 dest=stand(world,this,anchor);
        if(dest==null || Math.abs(dest.y-anchor.y)>1.05 ||
                dest.distanceToSqr(home)>32*32 || !world.getWorldBorder().isWithinBounds(getDimensions(getPose()).makeBoundingBox(dest))) return;
        var bounds=getDimensions(getPose()).makeBoundingBox(dest);
        if(!world.getEntitiesOfClass(LivingEntity.class,bounds,e->e!=this && e.isAlive() && !e.isSpectator()).isEmpty()) return;
        if(!hasLineOfSight(player())) return;
        if(world.clip(new net.minecraft.world.level.ClipContext(getEyePosition(),dest.add(0,1.25,0),
                net.minecraft.world.level.ClipContext.Block.COLLIDER,net.minecraft.world.level.ClipContext.Fluid.NONE,this))
                .getType()!=net.minecraft.world.phys.HitResult.Type.MISS) return;
        world.sendParticles(ParticleTypes.LARGE_SMOKE,getX(),getY()+1.55,getZ(),60,.95,1.25,.95,.08);
        teleportTo(dest.x,dest.y,dest.z);
        setDeltaMovement(Vec3.ZERO);
        playSound(SoundEvents.ANVIL_LAND,1.5f,.69f);
        world.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY()+.8,getZ(),72,1.35,.8,1.35,.13);
    }
    @Override public boolean canChangeDimensions(){return false;}
    @Override public boolean removeWhenFarAway(double d){return false;}
    @Override public boolean isPushable(){return false;}
    @Override public boolean canBeAffected(MobEffectInstance effect){
        return !sleeping() && !playing() && effect.getEffect()!=MobEffects.POISON && effect.getEffect()!=MobEffects.MOVEMENT_SLOWDOWN
                && effect.getEffect()!=MobEffects.LEVITATION && super.canBeAffected(effect);
    }
    @Override public void startSeenByPlayer(ServerPlayer p){super.startSeenByPlayer(p);bar.addPlayer(p);}
    @Override public void stopSeenByPlayer(ServerPlayer p){super.stopSeenByPlayer(p);bar.removePlayer(p);}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<128*128;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(grand()?76:playing()?17:32);}
    @Override protected SoundEvent getHurtSound(DamageSource s){return SoundEvents.IRON_GOLEM_HURT;}
    @Override protected SoundEvent getDeathSound(){return SoundEvents.BELL_RESONATE;}
    @Override public boolean isAlliedTo(Entity entity){
        if(entity instanceof CourtServant c && c.inBattle(getUUID())) return c.livery()<0;
        return super.isAlliedTo(entity);
    }
    public boolean playing(){return level().isClientSide?!entityData.get(TABLE).isEmpty():game!=null;}
    public int round(){return entityData.get(TRAIN);}
    public int revivals(){return entityData.get(REVIVALS);}
    public int chessRating(){
        int base=round()==2?1500:700;
        return Math.min(3200,base+100*Math.min(25,revivals()));
    }
    public UUID playerId(){
        if(!level().isClientSide) return challenger;
        var t=entityData.get(TABLE);
        return t.hasUUID("Player")?t.getUUID("Player"):null;
    }
    private ServerPlayer player(){
        return challenger!=null && level().getPlayerByUUID(challenger) instanceof ServerPlayer p?p:null;
    }
    boolean contesting(){
        var p=player();
        return p!=null && p.isAlive() && !p.isSpectator() && p.distanceToSqr(home)<=RADIUS_SQ;
    }
    // A spectator can follow the board but never holds up a vote. Nobody
    // becomes a contestant merely by opening a view of somebody else's game.
    public boolean mayView(Player p){
        if(p==null || !playing() || !isAlive() || p.level()!=level() || !p.isAlive()
                || p.isRemoved() || p instanceof FakePlayer)return false;
        if(p.getUUID().equals(playerId()))return p.distanceToSqr(center())<=RADIUS_SQ;
        if(guise()!=4)return false;
        if(!grand())return p.distanceToSqr(center())<=RADIUS_SQ;
        return inHall(p);
    }
    boolean inHall(Player p){
        if(!grand())return false;
        SunkenCourt room=court();
        double y=p.getY()-room.origin().y;
        return Math.abs(room.file(p.position()))<SunkenCourt.SIZE.getX()/2.0
                && Math.abs(room.rank(p.position()))<SunkenCourt.SIZE.getZ()/2.0
                && y>=-6 && y<SunkenCourt.SIZE.getY()-6;
    }
    public boolean voting(){return playing() && route!=null;}
    int voteCount(){return entityData.get(TABLE).getInt("Votes");}
    int voters(){return entityData.get(TABLE).getInt("Voters");}
    private void pollEntrance(ServerLevel world,ServerPlayer voter){
        if(route==null)return;
        Set<UUID> present=new HashSet<>();
        for(ServerPlayer p:world.players())
            if(!p.isSpectator() && mayView(p))present.add(p.getUUID());
        boolean changed=skipVotes.retainAll(present);
        if(voter!=null && present.contains(voter.getUUID()))changed|=skipVotes.add(voter.getUUID());
        // A missing duelist suspends play; a departing witness must not veto
        // the others, and a new entrant gets a vote even halfway through.
        if(present.contains(challenger) && skipVotes.containsAll(present)){
            finishEntrance();
        }else if(changed || present.size()!=electorate){
            electorate=present.size();
            sync();
        }
    }
    private void syncHall(){entityData.set(ORIGIN,BlockPos.containing(home));}
    public Vec3 center(){
        if(grand() && level().isClientSide)return Vec3.atLowerCornerOf(entityData.get(ORIGIN));
        if(!level().isClientSide) return home==null?position():home;
        var t=entityData.get(TABLE);
        return t.isEmpty()?position():new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"));
    }
    public boolean sleeping(){return entityData.get(ASLEEP);}
    void slumber(SunkenCourt room){
        guise(4);
        hall(room.south());
        home=room.origin();
        syncHall();
        entombed=true;
        entityData.set(ASLEEP,true);
        bar.setVisible(false);
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
    }
    @Override protected boolean shouldDespawnInPeaceful(){return !sleeping() && super.shouldDespawnInPeaceful();}
    @Override public boolean canBeSeenAsEnemy(){return !sleeping() && super.canBeSeenAsEnemy();}
    @Override public boolean isAttackable(){return !sleeping() && super.isAttackable();}
    public boolean grand(){ return entityData.get(HALL)>=0; }
    void hall(Direction south){entityData.set(HALL,south==null?-1:south.get2DDataValue());}
    Direction south(){return grand()?Direction.from2DDataValue(entityData.get(HALL)):Direction.SOUTH;}
    public SunkenCourt court(){
        if(!grand())return null;
        return new SunkenCourt(center(),south());
    }
    public Vec3 centerOf(int square){
        if(grand())return court().square(square);
        return center().add((Chess.file(square)-3.5)*STEP,.19,(3.5-Chess.rank(square))*STEP);
    }
    public ClockMatch.Frame frame(){
        var t=entityData.get(TABLE);
        if(t!=lastDisplay){lastDisplay=t; rendered=t.isEmpty()?null:new ClockMatch.Frame(t);}
        return rendered;
    }
    public Verdict verdict(){
        if(!level().isClientSide) return attack;
        var t=entityData.get(STRIKE);
        if(t!=lastAttack){lastAttack=t; shown=t.isEmpty()?null:Verdict.load(t);}
        return shown;
    }

    /** Choose dry ground without digging a room or replacing even a single block. */
    private static Vec3 stand(Level world,Entity unit,Vec3 at){
        for(int dy:new int[]{0,1,-1,2,-2,3,-3,4,-4}){
            var foot=BlockPos.containing(at.x,Math.floor(at.y)+dy,at.z);
            if(!world.hasChunkAt(foot) || !world.getWorldBorder().isWithinBounds(foot)
                    || !world.getBlockState(foot.below()).isFaceSturdy(world,foot.below(),Direction.UP)) continue;
            Vec3 center=new Vec3(at.x,foot.getY(),at.z);
            var bb=unit.getDimensions(unit.getPose()).makeBoundingBox(center);
            if(world.noCollision(unit,bb) && !world.containsAnyLiquid(bb)) return center;
        }
        return null;
    }
    // Preflight the entire walk. Never excavate, step out over a void, or
    // reserve a spot inside the bulkhead of a hand-built playing field.
    boolean passage(Vec3 a,Vec3 b){
        if(Math.abs(a.y-b.y)>.05)return false;
        int n=Math.max(1,(int)Math.ceil(a.distanceTo(b)*1.6));
        for(int i=1;i<=n;i++){
            Vec3 v=a.lerp(b,i/(double)n);
            var ground=BlockPos.containing(v.add(0,-.05,0));
            if(!level().hasChunkAt(ground) || !level().getBlockState(ground).isFaceSturdy(level(),ground,Direction.UP))return false;
            var bounds=getDimensions(getPose()).makeBoundingBox(v);
            if(!level().getWorldBorder().isWithinBounds(bounds) || !level().noCollision(this,bounds)
                    || level().containsAnyLiquid(bounds))return false;
        }
        return true;
    }
    private boolean clearSeat(Vec3 dest,Player p,boolean walking){
        return dest!=null && (p==null || p.distanceToSqr(dest)>=4) &&
            (!walking || (dest.distanceToSqr(position())>=6.25 && passage(position(),dest)));
    }
    private Vec3 chooseSeat(Vec3 at,Player player,boolean walking){
        if(grand()){
            var room=new SunkenCourt(at,south());
            for(double file:new double[]{0,4,-4,8,-8,12,-12,16,-16,20,-20}){
                var spot=stand(level(),this,room.world(file,0,-22.65));
                if(spot!=null && Math.abs(spot.y-at.y)<.05 && clearSeat(spot,player,walking))return spot;
            }
            if(walking)for(double file:new double[]{-22.6,22.6}){
                var side=stand(level(),this,room.world(file,0,0));
                if(clearSeat(side,player,true))return side;
            }
            return null;
        }
        double start=player==null?-Math.PI/2:Math.atan2(at.z-player.getZ(),at.x-player.getX());
        for(double r:new double[]{6.85,7.85,5.95,3.8}) for(int i=0;i<16;i++){
            double theta=start+(i%2==0?1:-1)*((i+1)/2)*Math.PI/8;
            var spot=stand(level(),this,at.add(Math.cos(theta)*r,0,Math.sin(theta)*r));
            if(clearSeat(spot,player,walking))return spot;
        }
        return null;
    }
    boolean seat(Vec3 at,Player player){
        reserved=chooseSeat(at,player,false);
        if(reserved==null)return false;
        Vec3 start=reserved;
        if(guise()==4){
            for(float side:new float[]{-1,1,0}){
                Vec3 lead=grand()?new SunkenCourt(at,south()).world(9*side,0,-12.5):
                        at.add(reserved.subtract(at).multiply(.53,0,.53).yRot(side*1.1f));
                var spot=stand(level(),this,lead);
                if(clearSeat(spot,player,false) && passage(spot,reserved)){start=spot;break;}
            }
        }
        moveTo(start.x,start.y,start.z,Procession.yaw(start,at),0);
        yHeadRot=yBodyRot=yBodyRotO=yRotO=yHeadRotO=getYRot();
        return true;
    }
    private void finishEntrance(){
        if(route==null)return;
        skipVotes.clear();
        electorate=0;
        var dest=route.seat();
        if(passage(position(),dest))setPos(dest);
        route=null;
        face(home);
        sync();
    }
    private void ceremony(ServerLevel world,long now){
        int t=(int)(now-route.start());
        int walk=t-Procession.opening(round);
        int call=walk-route.duration();
        if(walk<0){
            if(round==1 && t>=0)Ceremony.opening(this,world,t);
            face(home);
        }else if(call<0){
            Vec3 next=route.at(walk);
            if(!next.equals(position()) && !passage(position(),next)){
                // A player can close the path mid-scene. Stop on the last
                // clear slab and conduct the remaining ceremony from there.
                route=new Procession(now-Procession.opening(round),position(),position(),0);
                sync();
                face(home);
                Ceremony.muster(this,world,0);
                return;
            }
            setPos(next);
            float facing=route.heading(walk,home);
            setYRot(facing);
            yHeadRot=yBodyRot=facing;
            int beat=Mth.floor(route.stride(walk)*2);
            if(beat!=Mth.floor(route.stride(walk-1)*2))Ceremony.footfall(this,world,beat);
        }else{
            face(home);
            if(call<MusterTiming.DURATION)Ceremony.muster(this,world,call);
            else finishEntrance();
        }
    }
    private void face(Vec3 point){
        float yaw=(float)(Mth.atan2(getX()-point.x,point.z-getZ())*Mth.RAD_TO_DEG);
        setYRot(yaw);
        yHeadRot=yBodyRot=yaw;
    }
    void rekindle(ServerPlayer player,Vec3 center,int previous){
        // Only reached once both the spawn and the socket removal succeeded.
        entityData.set(REVIVALS,previous==Integer.MAX_VALUE?previous:previous+1);
        rekindled=true;
        challenge(player,center);
    }
    public void challenge(ServerPlayer player,Vec3 center){
        if(round!=0 || !isAlive()) return;
        home=center;
        if(grand()) syncHall();
        entityData.set(ASLEEP,false);
        bar.setVisible(true);
        challenger=player.getUUID();
        if(entombed && grand())CourtMilestones.discover(player);
        ArenaBook.get((ServerLevel)level()).open(getUUID(),challenger,home);
        startGame(1);
        var visit=player.getServer().getAdvancements().getAdvancement(SinisterGears.id("workshop/duel_clock"));
        if(visit!=null)player.getAdvancements().award(visit,"get");
    }
    private void startGame(int number){
        skipVotes.clear();
        electorate=0;
        round=number;
        entityData.set(TRAIN,number);
        if(guise()==4){
            Vec3 dest=number==1 && reserved!=null?reserved:chooseSeat(home,player(),true);
            route=Procession.begin(level().getGameTime(),position(),dest==null?position():dest,number==2);
            reserved=null;
        }else if(number==2 && player()!=null)seat(home,player());
        setTarget(null);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        face(home);
        setNoGravity(true);
        cast(null);
        stopSearch();
        game=new ClockMatch(level().getGameTime());
        matchSeed=random.nextLong();
        rateLimit=0;
        sync();
        makeTable();
        bar.setName(gameTitle(number));
        bar.setColor(number==1?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.PURPLE);
        playSound(SoundEvents.BELL_BLOCK,2,number==1?.92f:.63f);
    }
    private void sync(){
        var tag=game.view(level().getGameTime());
        tag.putUUID("Player",challenger);
        if(route!=null){
            tag.put("Route",route.pack(0));
            tag.putInt("Votes",skipVotes.size());
            tag.putInt("Voters",electorate);
        }
        tag.putDouble("X",home.x); tag.putDouble("Y",home.y); tag.putDouble("Z",home.z);
        entityData.set(TABLE,tag);
    }
    private void makeTable(){
        Chess p=game.board;
        for(int i=0;i<64;i++){
            int v=p.at(i);
            TableMan old=actors[i];
            if(old!=null && (old.isRemoved() || old.kind*old.color()!=v)){
                old.discard();
                actors[i]=null;
            }
            if(v==0) continue;
            if(actors[i]==null){
                TableMan man=Gambit.TOKENS.get(Math.abs(v)-1).get().create(level());
                if(man==null) continue;
                man.place(this,i,Integer.signum(v));
                if(level().addFreshEntity(man)) actors[i]=man;
            }else actors[i].place(this,i,Integer.signum(v));
        }
    }
    private void transfer(int from,int to){
        if(actors[to]!=null) actors[to].discard();
        actors[to]=actors[from]; actors[from]=null;
    }
    private void removeTable(){
        for(TableMan actor:actors) if(actor!=null) actor.discard();
        Arrays.fill(actors,null);
    }
    @Override protected InteractionResult mobInteract(Player actor,InteractionHand hand){
        if(mayView(actor)){
            if(level().isClientSide) ClockClient.reopen(this);
            return InteractionResult.sidedSuccess(level().isClientSide);
        }
        return super.mobInteract(actor,hand);
    }
    public void decide(ServerPlayer player,int stage,int ply,int move){
        if(game==null || finished || !contesting() || stage!=round || game.result!=Chess.PLAY
                || !mayView(player) || player.isSpectator())return;
        if(route!=null){
            if(move==Gambit.Decision.SKIP && ply==game.board.ply && !skipVotes.contains(player.getUUID()))
                pollEntrance((ServerLevel)level(),player);
            return;
        }
        if(player!=player() || move==Gambit.Decision.SKIP)return;
        if(move==Gambit.Decision.OVERTURN){
            settle(Chess.FLIP);
            return;
        }
        if(!game.ready() || game.board.turn!=1 || game.board.ply!=ply || rateLimit>0) return;
        rateLimit=2;
        beginMove(move);
    }
    private void beginMove(int chosen){
        if(route!=null || !game.begin(chosen,level().getGameTime())) return;
        sync();
        int from=Chess.from(chosen);
        chessSound(from,RoyalSounds.MOVE,.74f,piecePitch(game.board.at(from)));
    }
    private static float piecePitch(int piece){
        return switch(Math.abs(piece)){
            case Chess.PAWN -> 1.18f;
            case Chess.KNIGHT -> 1.07f;
            case Chess.ROOK -> .73f;
            case Chess.KING,Chess.QUEEN -> .88f;
            default -> 1f;
        };
    }
    private void chessSound(int square,RegistryObject<SoundEvent> cue,float gain,float pitch){
        if(isSilent() || !(level() instanceof ServerLevel world)) return;
        Vec3 pos=centerOf(square);
        // A listener can be on the opposite edge of the giant board. Keep the
        // sound at the actual square, but send only to players inside this arena.
        var packet=new ClientboundSoundPacket(cue.getHolder().orElseThrow(),SoundSource.BLOCKS,
                pos.x,pos.y+.4,pos.z,gain,pitch,world.random.nextLong());
        for(var listener:world.players()){
            if(listener.distanceToSqr(home)<=RADIUS_SQ) listener.connection.send(packet);
        }
    }
    private void stopSearch(){
        if(thinking!=null) thinking.cancel(false);
        thinking=null;
    }
    private void plan(){
        Chess p=game.board;
        if(thinking==null){
            int rating=chessRating();
            long seed=matchSeed+5491L*p.ply;
            var history=Map.copyOf(game.repeats);
            try{
                thinking=CompletableFuture.supplyAsync(()->ClockworkPlayer.choose(p,rating,seed,history),BRAIN);
            }catch(RejectedExecutionException ex){return;}
        }
        if(!thinking.isDone() || game.age(level().getGameTime())<(round==1?13:18)) return;
        int choice=0;
        try{choice=thinking.join();}
        catch(CompletionException ex){LogUtils.getLogger().warn("Chess search failed, using a legal reply",ex);}
        thinking=null;
        if(!p.legal().contains(choice)) choice=p.legal().get(0);
        beginMove(choice);
    }
    private void tickTable(ServerLevel world){
        long now=world.getGameTime();
        setDeltaMovement(Vec3.ZERO);
        if(rateLimit>0) rateLimit--;
        if(route!=null){
            pollEntrance(world,null);
            if(route!=null)ceremony(world,now);
            return;
        }
        face(home);
        if(game.result!=0){
            if(game.age(now)>=ClockMatch.VERDICT) settle(game.result);
            return;
        }
        if(game.move!=0){
            int m=game.move;
            Chess before=game.board;
            int piece=Math.abs(before.at(Chess.from(m)));
            if(game.windingUp(now)) chessSound(game.target(),RoyalSounds.STRIKE,.92f,piecePitch(piece));
            if(game.strike(now)){
                sync();
                Vec3 pos=centerOf(game.target());
                world.sendParticles(ParticleTypes.ELECTRIC_SPARK,pos.x,pos.y+.4,pos.z,16,.22,.21,.22,.08);
                chessSound(game.target(),RoyalSounds.SHATTER,1f,piecePitch(before.at(game.target())));
            }
            boolean ram=piece==Chess.ROOK && game.target()>=0;
            if(game.advance(now)){
                transfer(Chess.from(m),Chess.to(m));
                if(before.castles(m)) transfer(Chess.rookFrom(m),Chess.rookTo(m));
                sync();
                makeTable();
                // A ramming rook already arrived on impact. Castling lands as one chord.
                if(!ram) chessSound(Chess.to(m),RoyalSounds.LAND,.86f,piecePitch(piece));
                if(before.castles(m)) chessSound(Chess.rookTo(m),RoyalSounds.LAND,.66f,piecePitch(Chess.ROOK));
                if(game.result!=0) playSound(SoundEvents.BELL_RESONATE,1.28f,.67f);
                else if(game.board.checked()) playSound(SoundEvents.NOTE_BLOCK_CHIME.value(),1.28f,1.13f);
            }
        }else if(game.board.turn<0) plan();
    }
    private void settle(int outcome){
        ServerPlayer owner=player();
        if(owner==null || game==null) return;
        stopSearch();
        if(outcome==Chess.WHITE_MATE || outcome==Chess.BLACK_MATE){
            recruits.add(outcome==Chess.WHITE_MATE?Chess.KING:-Chess.KING);
        }
        for(int reward:game.spoils(level().getGameTime()))recruits.add(reward);
        game=null;
        route=null;
        removeTable();
        entityData.set(TABLE,new CompoundTag());
        bar.setName(getDisplayName());
        bar.setColor(round==1?BossEvent.BossBarColor.YELLOW:BossEvent.BossBarColor.RED);
        setNoGravity(false);
        face(owner.position());
        if(outcome==Chess.FLIP){
            int penalty=round==2?1:0;
            owner.addEffect(new MobEffectInstance(GoetyEffects.SOUL_HUNGER.get(),600,penalty),this);
            owner.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,1200,penalty),this);
            if(round==2){
                owner.addEffect(new MobEffectInstance(MobEffects.WEAKNESS,1200,1),this);
                owner.displayClientMessage(Gambit.line("afraid").withStyle(net.minecraft.ChatFormatting.RED),true);
            }
            playSound(SoundEvents.ANVIL_LAND,1.4f,.58f);
        }else playSound(SoundEvents.BELL_RESONATE,1.65f,outcome==Chess.WHITE_MATE?1.32f:.7f);
        wait=outcome==Chess.WHITE_MATE?120:outcome==Chess.BLACK_MATE?15:outcome==Chess.FLIP?30:60;
        sequence=0;
        previousRoyal=approach=0;
        deploy((ServerLevel)level());
    }
    private void deploy(ServerLevel world){
        ServerPlayer player=player();
        if(player==null) return;
        int light=0,dark=0;
        for(var it=recruits.iterator();it.hasNext();){
            int v=it.next();
            CourtPiece role=Gambit.COURT[Math.abs(v)-1];
            CourtServant man=role.type.get().create(world);
            if(man==null) continue;
            int rank=v>0?light++:dark++;
            Vec3 spot=null;
            for(int i=0;i<60;i++){
                double a=(rank+i)%9*Math.PI/9+Math.PI/18;
                double r=4.4+3.1*((rank+i)/9%3);
                Vec3 attempt=grand()?court().world(Math.cos(a)*r,0,Math.sin(a)*r*(v>0?1:-1)):
                        home.add(Math.cos(a)*r,0,Math.sin(a)*r*(v>0?1:-1));
                spot=stand(world,man,attempt);
                if(spot!=null && world.getEntitiesOfClass(LivingEntity.class,
                        man.getDimensions(man.getPose()).makeBoundingBox(spot),LivingEntity::isAlive).isEmpty()) break;
                spot=null;
            }
            // In a narrow arena prefer two friendly models briefly touching over
            // losing a prize. Never clear blocks, suffocate a unit or spawn in liquid.
            if(spot==null){
                Vec3 around=v>0?player.position():position();
                for(int i=0;i<36 && spot==null;i++){
                    double a=i*2.399963;
                    double radius=(i%9)*.94;
                    spot=stand(world,man,around.add(Math.sin(a)*radius,0,Math.cos(a)*radius));
                }
            }
            if(spot==null) continue; // saved, retried if the ground is obstructed
            man.moveTo(spot.x,spot.y,spot.z,v>0?180:0,0);
            man.muster(this,v>0?player:this);
            man.finalizeSpawn(world,world.getCurrentDifficultyAt(man.blockPosition()),MobSpawnType.MOB_SUMMONED,null,null);
            man.setFollowing();
            if(world.addFreshEntity(man)){
                it.remove();
                man.setTarget(foeFor(man));
                world.sendParticles(v>0?ParticleTypes.END_ROD:ParticleTypes.CRIMSON_SPORE,
                        spot.x,spot.y+.75,spot.z,18,.38,.84,.38,.06);
            }
        }
    }

    private boolean dark(Entity other){
        return other==this || other instanceof CourtServant c && !c.crowned() && c.inBattle(getUUID()) && c.livery()<0;
    }
    private boolean light(Entity other){
        if(other instanceof CourtServant c && c.crowned())return false;
        return other.getUUID().equals(challenger)
                || other instanceof IOwned servant && challenger!=null && challenger.equals(servant.getOwnerId())
                || other instanceof OwnableEntity pet && challenger!=null && challenger.equals(pet.getOwnerUUID());
    }
    boolean opposed(CourtServant unit,LivingEntity target){
        return !playing() && isAlive() && target.isAlive() && !target.isSpectator()
                && (unit.livery()>0?dark(target):light(target));
    }
    LivingEntity foeFor(CourtServant unit){
        if(game!=null || finished || unit.piece()==CourtPiece.KING) return null;
        LivingEntity best=unit.livery()>0?this:player();
        double distance=best==null?Double.MAX_VALUE:unit.distanceToSqr(best);
        for(var e:level().getEntitiesOfClass(LivingEntity.class,unit.getBoundingBox().inflate(28),
                other->opposed(unit,other))){
            double d=unit.distanceToSqr(e);
            if(d<distance){distance=d; best=e;}
        }
        return best;
    }
    @Override public boolean hurt(DamageSource source,float amount){
        if(source.is(DamageTypes.GENERIC_KILL)){abandon();return true;}
        if(game!=null || round==0 || finished || !contesting() || dark(source.getEntity())) return false;
        if(guise()!=4 || level().isClientSide)return super.hurt(source,venting()?amount*1.5f:amount);
        // Match the Apostle: only an actual hit from an entity starts the
        // cooldown. Stronger hits cannot leak vanilla differential damage.
        long now=level().getGameTime();
        if(now<nextInjury)return false;
        float before=getHealth();
        boolean accepted=super.hurt(source,amount);
        if(accepted && getHealth()<before && source.getEntity()!=null){
            recordAttacker(source);
            int ticks=com.Polarice3.Goety.config.MobsConfig.BossInvulnerabilityTime.get();
            int gap=ticks/2+ticks%2;
            nextInjury=now+gap;
            // Vanilla rejects equal hits while invulnerableTime > 10.
            invulnerableTime=Math.min(invulnerableTime,10+gap);
        }
        return accepted;
    }
    // The pack doubles base HP on join. The vanilla ranged attribute saturates
    // at 1024, although its raw base and the synced health field are still intact.
    // Apply vanilla's modifier order locally without changing any other mob.
    @Override public double getAttributeValue(Attribute key){
        double ordinary=super.getAttributeValue(key);
        if(key!=Attributes.MAX_HEALTH || ordinary<1024 || guise()!=4)return ordinary;
        AttributeInstance hp=getAttribute(key);
        if(hp==null || hp.getBaseValue()<=1024)return ordinary;
        double base=hp.getBaseValue();
        for(var m:hp.getModifiers(AttributeModifier.Operation.ADDITION))base+=m.getAmount();
        double total=base;
        for(var m:hp.getModifiers(AttributeModifier.Operation.MULTIPLY_BASE))total+=base*m.getAmount();
        for(var m:hp.getModifiers(AttributeModifier.Operation.MULTIPLY_TOTAL))total*=1+m.getAmount();
        return Double.isFinite(total)?Math.max(ordinary,total):ordinary;
    }
    @Override public void setHealth(float value){
        // Clamp the post-armour result, not the incoming amount. Even a fatal blow
        // or a mod changing health directly must pass through the second dial.
        if(!loading && !finished && level() instanceof ServerLevel && home!=null && sleeping() && value<getHealth())return;
        if(!loading && !finished && round>0 && level() instanceof ServerLevel){
            if(guise()==4 && value<getHealth()-20f)value=getHealth()-20f;
            if(game!=null && value<getHealth()) return;
            if(round==1 && game==null && value<=getMaxHealth()*.5f){
                super.setHealth(getMaxHealth()*.5f);
                startGame(2);
                return;
            }
        }
        super.setHealth(value);
    }

    private void cast(Verdict next){
        attack=next;
        entityData.set(STRIKE,next==null?new CompoundTag():next.save());
    }
    private void duel(ServerLevel world,ServerPlayer player){
        long now=world.getGameTime();
        if(!recruits.isEmpty() && tickCount%20==0) deploy(world);
        if(attack!=null){
            getNavigation().stop();
            Verdict current=attack;
            int age=current.age(now);
            if(current.form==2 && current.late && age==current.hit && !current.traced){
                // Record the second position before applying the first hit's impulse.
                current=current.thread(player.position());
                cast(current);
            }
            if(current.stepping()){
                Verdict next=current.advance(this,age);
                if(next!=current)cast(current=next);
                setYRot(current.yaw);
                yHeadRot=yBodyRot=current.yaw;
            }else if(current.form==1 && current.kind==Verdict.BELL && age>current.hit)face(player.position());
            else face(current.aim);
            current.tick(this,world);
            if(attack!=current || finished || !isAlive()) return;
            if(current.form==1){
                if(current.kind==Verdict.BELL && age==current.hit && player.isAlive()) castle(world,current.aim);
                if(age==current.lastHit()+4) {
                    bar.setName(Gambit.line("hot"));
                    playSound(SoundEvents.FIRE_EXTINGUISH,1.25f,.63f);
                }
                if(age==current.lastHit()+44) bar.setName(getDisplayName());
                if(current.venting(now) && age%3==0)
                    world.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,getX(),getY()+3.27,getZ(),3,.52,.06,.52,.016);
            }
            if(age>=current.duration()){
                cast(null);
                wait=switch(guise()){
                    case 1->14;
                    case 2->round==1?16:11;
                    case 3->round==1?25:17;
                    case 4->round==1?24:9;
                    default->round==1?22:14;
                };
            }
            return;
        }
        LivingEntity target=player;
        double nearest=distanceToSqr(player);
        for(var unit:world.getEntitiesOfClass(LivingEntity.class,getBoundingBox().inflate(8),
                e->e.isAlive() && light(e) && !e.isSpectator())){
            double d=distanceToSqr(unit);
            if(d<nearest && sequence%3!=1){target=unit; nearest=d;}
        }
        setTarget(target);
        face(target.position());
        if(wait>0){
            wait--;
            if(nearest>10 && wait<32 && (tickCount%5==0 || getNavigation().isDone()))
                getNavigation().moveTo(target,guise()==4?(round==2?1.55:1.14):(round==2?1.18:1.04));
            else if(nearest<=10) getNavigation().stop();
            return;
        }
        // Walk between phrases. Once committed, every hit uses the original
        // anchor. Never rotate a follow-up through an already safe square.
        if(guise()==4 && nearest>36 && (previousRoyal==Verdict.LANES || previousRoyal==Verdict.BELL || sequence==0)
                && approach<(round==2?38:29)){
            if(approach++%7==0)getNavigation().moveTo(target,round==2?1.6:1.21);
            return;
        }
        approach=0;
        getNavigation().stop();
        int which;
        if(guise()==4){
            // A measured procession in the first reign. Break the cadence after
            // inversion, but never immediately repeat the same attack.
            if(nearest>42){
                // Alternate a dodgeable projectile fan with the board and light beams.
                // Only bolts can reach a player perched above the horizontal strikes.
                if(Math.abs(player.getY()-getY())>2.65 && previousRoyal!=Verdict.VOLLEY)
                    which=Verdict.VOLLEY;
                else which=switch(previousRoyal){
                    case Verdict.LANES -> Verdict.VOLLEY;
                    case Verdict.VOLLEY -> Verdict.BELL;
                    case Verdict.BELL -> Verdict.LANES;
                    default -> round==1?Verdict.LANES:Verdict.VOLLEY;
                };
            }else if(round==1){
                int[] ritual={1,2,5,3,4,6};
                which=ritual[Math.floorMod(sequence,ritual.length)];
                if(which==previousRoyal)which=1;
            }else{
                int[] fury={1,5,3,2,1,4,6,5,3,1,2,6};
                which=fury[Math.floorMod(sequence,fury.length)];
                if(which==previousRoyal)which=which==5?1:5;
            }
            previousRoyal=which;
        }else if(guise()!=0){
            which=switch(sequence%4){
                case 0->nearest<26?Verdict.SCYTHE:Verdict.FORK;
                case 1->Verdict.LANES;
                case 2->Verdict.FORK;
                default->Verdict.BELL;
            };
        }else if(sequence%4==3) which=Verdict.BELL;
        else if(nearest<23 && sequence%2==0) which=Verdict.SCYTHE;
        else which=sequence%2==0?Verdict.FORK:Verdict.LANES;
        if(guise()==4?which==Verdict.LANES || which==Verdict.BELL || which==Verdict.VOLLEY:which!=Verdict.SCYTHE)target=player;
        face(target.position());
        sequence++;
        var strike=new Verdict(which,round==2,now,position(),target.position(),getYRot(),guise());
        if(guise()>=3 && which==Verdict.BELL && grand())strike=strike.board(court());
        if(strike.form==4)strike=strike.planAdvance(this);
        cast(strike);
        if(strike.form==4){
            // Both reigns telegraph attacks through the arena and mechanical sounds alone.
            if(which==Verdict.VOLLEY || which==Verdict.LANES)
                playSound(RoyalSounds.WIND.get(),2.45f,which==Verdict.VOLLEY?.84f:1.35f);
            else playSound(which==Verdict.BELL?SoundEvents.BELL_RESONATE:SoundEvents.IRON_GOLEM_REPAIR,1.56f,round==2?.61f:.87f);
            return;
        }
        if(strike.form==3)playSound(which==Verdict.BELL?SoundEvents.BEACON_POWER_SELECT:SoundEvents.SCULK_CLICKING,1.72f,round==2?.69f:.86f);
        else playSound(which==Verdict.BELL?SoundEvents.BELL_BLOCK:SoundEvents.IRON_GOLEM_REPAIR,1.6f,round==2?.85f:.63f);
    }
    boolean builtTomb(){return entombed && grand();}
    void approachThrone(ServerPlayer guest){
        if(!sleeping() || round!=0 || !isAlive() || !guest.isAlive() || guest.isSpectator()
                || guest instanceof FakePlayer || guest.level()!=level() || distanceToSqr(guest)>144
                || Math.abs(guest.getY()-home.y)>=5 || !hasLineOfSight(guest)
                || ArenaBook.get(guest.serverLevel()).busy(guest.getUUID()))return;
        reserved=chooseSeat(home,guest,true);
        challenge(guest,home);
    }
    @Override public void tick(){
        super.tick();
        if(!(level() instanceof ServerLevel world) || !isAlive() || finished) return;
        bar.setProgress(Mth.clamp(getHealth()/getMaxHealth(),0,1));
        if(round==0){
            if(sleeping()){
                setDeltaMovement(Vec3.ZERO);
                return;
            }
            // /summon waits for an actual challenger.
            ServerPlayer p=world.players().stream().filter(e->e.isAlive() && !e.isSpectator() && !(e instanceof FakePlayer)
                    && distanceToSqr(e)<256 && !ArenaBook.get(world).busy(e.getUUID()))
                    .min(Comparator.comparingDouble(e->distanceToSqr(e))).orElse(null);
            if(p!=null) challenge(p,position().add(0,0,6.85));
            return;
        }
        if(!ArenaBook.get(world).live(getUUID())){resetChallenge();return;}
        if(rebuild){
            if(game!=null){sync();makeTable();}
            rebuild=false;
        }else if(game!=null && tickCount%20==0){
            // A non-saving board entity can leave tracking before the boss does.
            for(int i=0;i<64;i++){
                if(game.board.at(i)!=0 && (actors[i]==null || actors[i].isRemoved())){
                    makeTable();
                    break;
                }
            }
        }
        if(!contesting()){getNavigation().stop();return;}
        if(game!=null) tickTable(world);
        else if(round==1 && getHealth()<=getMaxHealth()*.5f) startGame(2);
        else if(!isNoAi()) duel(world,player());
    }
    private void finish(){
        if(finished) return;
        finished=true;
        stopSearch();
        removeTable();
        recruits.clear();
        bar.removeAllPlayers();
        if(level() instanceof ServerLevel world) ArenaBook.get(world).close(getUUID());
    }
    void resetChallenge(){
        if(!finished && level() instanceof ServerLevel w){
            if(entombed && grand()){
                var room=court();
                var rest=stand(w,this,room.world(0,0,-12.5));
                if(rest==null)rest=stand(w,this,position());
                if(rest!=null){
                    var king=Gambit.BOSS.get().create(w);
                    if(king!=null){
                        king.slumber(room);
                        king.moveTo(rest.x,rest.y,rest.z,Procession.yaw(rest,home),0);
                        king.yHeadRot=king.yBodyRot=king.getYRot();
                        if(w.addFreshEntity(king)){abandon();return;}
                    }
                }
            }
            if(entombed || rekindled)EmptyCrown.leave(w,this);
        }
        abandon();
    }
    void abandon(){
        finish();
        discard();
    }
    private void recordAttacker(DamageSource source){
        var entity=source.getEntity();
        if(entity instanceof ServerPlayer p && !(p instanceof FakePlayer))contributors.add(p.getUUID());
        else if(entity instanceof IOwned servant && servant.getOwnerId()!=null)contributors.add(servant.getOwnerId());
        else if(entity instanceof OwnableEntity pet && pet.getOwnerUUID()!=null)contributors.add(pet.getOwnerUUID());
    }
    @Override public void die(DamageSource source){
        super.die(source);
        if(isDeadOrDying() && !level().isClientSide){
            cast(null);
            if(!finished && guise()==4 && round>0 && level() instanceof ServerLevel world){
                // die() runs inside the final hurt(), before that call returns.
                recordAttacker(source);
                contributors.add(challenger);
                for(UUID id:contributors){
                    if(id!=null && world.getPlayerByUUID(id) instanceof ServerPlayer p && p.isAlive()
                            && !p.isSpectator() && !(p instanceof FakePlayer)
                            && (p.getUUID().equals(challenger) || p.distanceToSqr(home)<=RADIUS_SQ || inHall(p)))
                        CourtMilestones.defeat(p);
                }
                EmptyCrown.leave(world,this);
            }
            finish();
        }
    }
    @Override protected void tickDeath(){
        if(guise()==4){
            // Keep vanilla loot, XP and the final removal event. Delay only the
            // disposal of the body. The army was already dismissed in die().
            if(deathTime<77){
                deathTime++;
                if(level() instanceof ServerLevel world)Ceremony.fall(this,world,deathTime);
            }else if(level().isClientSide)deathTime=78;
            else {deathTime=19;super.tickDeath();}
            return;
        }
        if(level() instanceof ServerLevel w && deathTime%4==0){
            w.sendParticles(ParticleTypes.ELECTRIC_SPARK,getX(),getY(.64),getZ(),36,.93,.9,.93,.15);
            w.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,getX(),getY(.5),getZ(),15,.75,.9,.75,.09);
            playSound(SoundEvents.CHAIN_BREAK,1.4f,1.35f-.04f*deathTime);
        }
        super.tickDeath();
    }
    @Override public void onRemovedFromWorld(){
        if(level() instanceof ServerLevel){
            if(getRemovalReason()!=null && getRemovalReason().shouldDestroy()) finish();
            else {
                // Chunk unloading iterates the section's live entity list. Never
                // discard a neighbour from inside that iteration. Table actors
                // are noSave, and any still ticking will see a missing master.
                stopSearch();
                if(getRemovalReason()!=null) Arrays.fill(actors,null);
            }
        }
        super.onRemovedFromWorld();
    }
    @Override public void addAdditionalSaveData(CompoundTag t){
        super.addAdditionalSaveData(t);
        t.putInt("ClockCourt",guise());
        t.putBoolean("CrownVitalityV2",true);
        t.putInt("LastRoyal",previousRoyal);
        if(entombed)t.putBoolean("Entombed",true);
        if(rekindled)t.putBoolean("Rekindled",true);
        t.putInt("CrownRevivals",revivals());
        if(route!=null)t.put("Procession",route.pack(level().getGameTime()));
        if(grand())t.putInt("HallSide",entityData.get(HALL));
        if(sleeping()){
            t.putBoolean("Slumber",true);
            t.putLong("RestingHall",BlockPos.containing(home).asLong());
        }
        if(challenger==null) return;
        t.putUUID("Duelist",challenger);
        var allies=new net.minecraft.nbt.ListTag();
        for(UUID id:contributors)allies.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        if(!allies.isEmpty())t.put("CourtContributors",allies);
        t.putInt("Round",round);
        t.putLong("ClockSeed",matchSeed);
        t.putDouble("BoardX",home.x);t.putDouble("BoardY",home.y);t.putDouble("BoardZ",home.z);
        t.putInt("Rest",wait);t.putInt("Cycle",sequence);
        t.putIntArray("Reserve",recruits);
        if(game!=null) t.put("Match",game.save(level().getGameTime()));
        if(attack!=null){
            t.put("Verdict",attack.save());
            t.putInt("Wind",attack.age(level().getGameTime()));
        }
    }
    @Override public void readAdditionalSaveData(CompoundTag t){
        skipVotes.clear();
        electorate=0;
        nextInjury=0;
        contributors.clear();
        for(var id:t.getList("CourtContributors",net.minecraft.nbt.Tag.TAG_INT_ARRAY))
            contributors.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        loading=true;
        try{super.readAdditionalSaveData(t);} finally{loading=false;}
        guise(t.contains("ClockCourt")?t.getInt("ClockCourt"):4);
        // Preserve the health fraction of an old sleeping king or ongoing duel.
        // Only migrate known defaults. A custom boss keeps its configured HP.
        if(guise()==4 && !t.getBoolean("CrownVitalityV2") && t.contains("Attributes")){
            var hp=getAttribute(Attributes.MAX_HEALTH);
            boolean buffed=getPersistentData().getBoolean("goetypunk_boss_buffed")
                    || t.getCompound("ForgeData").getBoolean("goetypunk_boss_buffed");
            if(hp!=null && hp.getBaseValue()==(buffed?800:400)){
                double ratio=getHealth()/Math.max(1f,getMaxHealth());
                hp.setBaseValue(buffed?1600:800);
                super.setHealth((float)(ratio*getMaxHealth()));
            }
        }
        previousRoyal=t.getInt("LastRoyal");
        entombed=t.getBoolean("Entombed");
        rekindled=t.getBoolean("Rekindled");
        entityData.set(REVIVALS,t.contains("CrownRevivals")
                ? Math.max(0,t.getInt("CrownRevivals")) : (rekindled?1:0));
        hall(t.contains("HallSide")?Direction.from2DDataValue(t.getInt("HallSide")):null);
        if(!t.hasUUID("Duelist")){
            if(grand() && t.getBoolean("Slumber"))slumber(new SunkenCourt(
                    Vec3.atLowerCornerOf(BlockPos.of(t.getLong("RestingHall"))),south()));
            return;
        }
        challenger=t.getUUID("Duelist");
        home=new Vec3(t.getDouble("BoardX"),t.getDouble("BoardY"),t.getDouble("BoardZ"));
        if(grand())syncHall();
        round=Mth.clamp(t.getInt("Round"),1,2);
        entityData.set(TRAIN,round);
        matchSeed=t.getLong("ClockSeed");
        wait=t.getInt("Rest");
        sequence=t.getInt("Cycle");
        recruits.clear();
        for(int v:t.getIntArray("Reserve")) if(v!=0 && v>=-Chess.KING && v<=Chess.KING) recruits.add(v);
        if(t.contains("Match")){
            game=ClockMatch.load(t.getCompound("Match"),level().getGameTime());
            if(t.contains("Procession"))route=Procession.load(t.getCompound("Procession"),level().getGameTime());
            sync();
            rebuild=true;
            bar.setName(gameTitle(round));
        }else if(t.contains("Verdict")){
            var v=t.getCompound("Verdict");
            v.putLong("At",level().getGameTime()-t.getInt("Wind"));
            cast(Verdict.load(v));
            if(venting())bar.setName(Gambit.line("hot"));
        }
        bar.setColor(round==1?BossEvent.BossBarColor.YELLOW:game!=null?BossEvent.BossBarColor.PURPLE:BossEvent.BossBarColor.RED);
    }
}
