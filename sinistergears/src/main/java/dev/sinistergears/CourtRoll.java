package dev.sinistergears;

import java.util.*;
import net.minecraft.nbt.*;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * One ledger for all dimensions. Entries belong to entities, not chunks.
 * Death/discard release a seat. Unload and dimension travel never do.
 */
public final class CourtRoll extends SavedData {
    private record Entry(UUID owner, CourtPiece kind) {}
    private final Map<UUID, Entry> byEntity = new HashMap<>();
    private final Map<Entry, Integer> counts = new HashMap<>();
    private final Map<UUID, Integer> deferredSouls = new HashMap<>();

    private final Map<UUID,EnumSet<CourtPiece>> designs=new HashMap<>();
    public boolean knows(UUID owner,CourtPiece kind){
        var entries=designs.get(owner);
        return entries!=null && entries.contains(kind);
    }
    boolean learn(UUID owner,CourtPiece kind){
        if(!designs.computeIfAbsent(owner,k->EnumSet.noneOf(CourtPiece.class)).add(kind))return false;
        setDirty();
        return true;
    }
    public static CourtRoll get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(
                CourtRoll::load, CourtRoll::new, "sinistergears_court");
    }
    public int count(UUID owner, CourtPiece kind) { return counts.getOrDefault(new Entry(owner, kind), 0); }
    public boolean accepts(UUID owner, CourtPiece kind, UUID entity) {
        if (kind.limit == 0 || owner == null) return true;
        Entry key = new Entry(owner, kind);
        return (entity != null && key.equals(byEntity.get(entity))) || counts.getOrDefault(key, 0) < kind.limit;
    }
    void bind(UUID id, UUID owner, CourtPiece kind) {
        if (kind.limit == 0) return;
        Entry next = owner == null ? null : new Entry(owner, kind);
        if (Objects.equals(byEntity.get(id), next)) return;
        release(id);
        if (next != null) {
            byEntity.put(id, next);
            counts.merge(next, 1, Integer::sum);
            setDirty();
        }
    }
    void release(UUID id) {
        Entry old = byEntity.remove(id);
        if (old != null) {
            counts.computeIfPresent(old, (k, n) -> n <= 1 ? null : n - 1);
            setDirty();
        }
    }
    void defer(UUID owner, int value) {
        if (value <= 0) return;
        deferredSouls.merge(owner, value, (a,b) -> (int)Math.min((long)a + b, Integer.MAX_VALUE));
        setDirty();
    }
    int collect(UUID owner) {
        Integer amount = deferredSouls.remove(owner);
        if (amount == null) return 0;
        setDirty();
        return amount;
    }
    public static CourtRoll load(CompoundTag root) {
        var result = new CourtRoll();
        for (Tag t : root.getList("Vassals", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag)t;
            if (!entry.hasUUID("ID") || !entry.hasUUID("Owner")) continue;
            for (var piece : CourtPiece.values()) if (piece.id.equals(entry.getString("Kind")))
                result.bind(entry.getUUID("ID"), entry.getUUID("Owner"), piece);
        }
        for (Tag t : root.getList("Souls", Tag.TAG_COMPOUND)) {
            CompoundTag entry = (CompoundTag)t;
            if (entry.hasUUID("Owner")) result.defer(entry.getUUID("Owner"), entry.getInt("Amount"));
        }
        for(Tag t:root.getList("Designs",Tag.TAG_COMPOUND)){
            var row=(CompoundTag)t;
            if(row.hasUUID("Owner"))for(var kind:CourtPiece.values())
                if(row.getBoolean(kind.id))result.learn(row.getUUID("Owner"),kind);
        }
        result.setDirty(false);
        return result;
    }
    @Override public CompoundTag save(CompoundTag root) {
        ListTag rows = new ListTag();
        byEntity.forEach((id, key) -> {
            CompoundTag row = new CompoundTag();
            row.putUUID("ID", id);
            row.putUUID("Owner", key.owner());
            row.putString("Kind", key.kind().id);
            rows.add(row);
        });
        root.put("Vassals", rows);
        ListTag souls = new ListTag();
        deferredSouls.forEach((owner, value) -> {
            var row = new CompoundTag();
            row.putUUID("Owner", owner);
            row.putInt("Amount", value);
            souls.add(row);
        });
        root.put("Souls", souls);
        ListTag sheets=new ListTag();
        designs.forEach((owner,kinds)->{
            var row=new CompoundTag();
            row.putUUID("Owner",owner);
            for(var kind:kinds)row.putBoolean(kind.id,true);
            sheets.add(row);
        });
        root.put("Designs",sheets);
        return root;
    }
}
