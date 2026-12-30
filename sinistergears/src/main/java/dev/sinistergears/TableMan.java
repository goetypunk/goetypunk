package dev.sinistergears;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.syncher.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkHooks;

/** Non-living, independent tabletop actors. The position and time are authoritatively
 * held by their clock, so a client joining mid-capture can play the correct frame. */
public final class TableMan extends Entity {
    private static final EntityDataAccessor<Integer> OWNER=SynchedEntityData.defineId(TableMan.class,EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CELL=SynchedEntityData.defineId(TableMan.class,EntityDataSerializers.INT);
    public final int kind;
    TableMan(EntityType<? extends TableMan> type,Level world,int kind){
        super(type,world); this.kind=kind; noPhysics=true; setNoGravity(true);
    }
    @Override protected void defineSynchedData(){
        entityData.define(OWNER,-1); entityData.define(CELL,-1);
    }
    public int square(){return entityData.get(CELL)&63;}
    public int color(){return (entityData.get(CELL)&64)==0?1:-1;}
    public Horologist master(){
        return level().getEntity(entityData.get(OWNER)) instanceof Horologist h?h:null;
    }
    void place(Horologist game,int sq,int color){
        entityData.set(OWNER,game.getId()); entityData.set(CELL,sq+(color<0?64:0));
        setPos(game.centerOf(sq));
    }
    @Override public boolean isPickable(){return false;}
    @Override public boolean isAttackable(){return false;}
    @Override public boolean canChangeDimensions(){return false;}
    @Override public AABB getBoundingBoxForCulling(){return getBoundingBox().inflate(52);}
    @Override public boolean shouldRenderAtSqrDistance(double d){return d<14400;}
    @Override public void tick(){
        if(level().isClientSide) return;
        Horologist owner=master();
        if(owner==null || owner.isRemoved() || !owner.playing()) discard();
    }
    @Override protected void readAdditionalSaveData(CompoundTag t){}
    @Override protected void addAdditionalSaveData(CompoundTag t){}
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket(){
        return NetworkHooks.getEntitySpawningPacket(this);
    }
}
