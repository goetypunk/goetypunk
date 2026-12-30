package dev.sinistergears;

import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import java.util.*;

/**
 * A battle, unlike a chess presentation, may straddle unloaded chunks.
 * A missing record revokes all of its soldiers, including those loaded much later.
 * No forced chunks, no player capabilities and no change to the permanent CourtRoll.
 */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class ArenaBook extends SavedData {
    private final ServerLevel world;
    private static final class Entry {
        final UUID player;
        final Vec3 home;
        int absent;
        Entry(UUID player,Vec3 home){this.player=player;this.home=home;}
    }
    private final Map<UUID,Entry> games=new HashMap<>();
    private ArenaBook(ServerLevel world){this.world=world;}
    public static ArenaBook get(ServerLevel world){
        return world.getDataStorage().computeIfAbsent(t->new ArenaBook(world).load(t),
                ()->new ArenaBook(world),"sinistergears_arenas");
    }
    boolean live(UUID id){return games.containsKey(id);}
    boolean busy(UUID player){return games.values().stream().anyMatch(g->g.player.equals(player));}
    void open(UUID id,UUID player,Vec3 home){
        games.put(id,new Entry(player,home));
        setDirty();
    }
    boolean protectedAtBoard(ServerPlayer player){
        for(var pair:games.entrySet()){
            var g=pair.getValue();
            if(g.player.equals(player.getUUID()) && player.distanceToSqr(g.home)<=Horologist.RADIUS_SQ
                    && world.getEntity(pair.getKey()) instanceof Horologist h && h.isAlive() && h.playing()) return true;
        }
        return false;
    }
    void close(UUID id){
        if(games.remove(id)==null) return;
        setDirty();
        // Queue before dying: death callbacks can add drops or remove passengers.
        List<CourtServant> retired=new ArrayList<>();
        List<CourtBolt> bolts=new ArrayList<>();
        for(var e:world.getAllEntities()){
            if(e instanceof CourtServant c && c.inBattle(id)) retired.add(c);
            if(e instanceof CourtBolt bolt && bolt.getOwner() instanceof CourtServant c && c.inBattle(id)) bolts.add(bolt);
        }
        for(var bolt:bolts) bolt.discard();
        for(var unit:retired) unit.retire();
    }
    private void cancel(UUID id){
        if(world.getEntity(id) instanceof Horologist h) h.resetChallenge();
        close(id);
    }
    void forfeit(UUID player){
        for(var id:List.copyOf(games.keySet())){
            Entry item=games.get(id);
            if(item!=null && item.player.equals(player)) cancel(id);
        }
    }
    private void check(){
        if(games.isEmpty()) return;
        for(var id:List.copyOf(games.keySet())){
            var item=games.get(id);
            if(item==null) continue;
            var player=world.getServer().getPlayerList().getPlayer(item.player);
            if(player!=null && (player.level()!=world || !player.isAlive() || player.isSpectator())){
                cancel(id);
                continue;
            }
            boolean away=player==null || player.distanceToSqr(item.home)>Horologist.RADIUS_SQ;
            boolean found=world.getEntity(id) instanceof Horologist;
            if(!away && found) item.absent=0;
            else if(++item.absent>=(player==null?120:away?12:30)) cancel(id);
            else if(away && player!=null && item.absent>=2)
                player.displayClientMessage(Gambit.line("return",12-item.absent),true);
        }
    }
    @SubscribeEvent public static void tick(TickEvent.LevelTickEvent event){
        if(event.phase==TickEvent.Phase.END && event.level instanceof ServerLevel level && level.getGameTime()%20==0)
            get(level).check();
    }
    private ArenaBook load(CompoundTag nbt){
        for(Tag elem:nbt.getList("Arenas",Tag.TAG_COMPOUND)){
            CompoundTag t=(CompoundTag)elem;
            games.put(t.getUUID("Id"),new Entry(t.getUUID("Player"),new Vec3(t.getDouble("X"),t.getDouble("Y"),t.getDouble("Z"))));
        }
        return this;
    }
    @Override public CompoundTag save(CompoundTag tag){
        ListTag list=new ListTag();
        games.forEach((id,item)->{
            CompoundTag t=new CompoundTag();
            t.putUUID("Id",id); t.putUUID("Player",item.player);
            t.putDouble("X",item.home.x); t.putDouble("Y",item.home.y); t.putDouble("Z",item.home.z);
            list.add(t);
        });
        tag.put("Arenas",list);
        return tag;
    }
}
