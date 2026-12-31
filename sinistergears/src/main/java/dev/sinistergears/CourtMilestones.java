package dev.sinistergears;

import net.minecraft.advancements.Advancement;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

/** Discovery survives the boss's death. Never count the supports under the tomb. */
final class CourtMilestones {
    private static Advancement entry(ServerPlayer p,String id){
        return p.serverLevel().getServer().getAdvancements()
                .getAdvancement(SinisterGears.id("workshop/"+id));
    }
    static void discover(ServerPlayer p){
        var found=entry(p,"find_sunken_court");
        if(found!=null)p.getAdvancements().award(found,"get");
    }
    static void defeat(ServerPlayer p){
        var slain=entry(p,"defeat_counterking");
        if(slain!=null)p.getAdvancements().award(slain,"get");
    }
    static void visit(ServerPlayer p){
        var level=p.serverLevel();
        var found=entry(p,"find_sunken_court");
        if(found==null || p.getAdvancements().getOrStartProgress(found).isDone())return;
        if(level.dimension()==Level.OVERWORLD){
            var start=level.structureManager().getStructureWithPieceAt(p.blockPosition(),BuriedCourt.KEY);
            if(start.isValid()){
                var bounds=start.getBoundingBox();
                int x=p.getBlockX()-(bounds.minX()+bounds.getXSpan()/2);
                int y=p.getBlockY()-(bounds.maxY()-45);
                int z=p.getBlockZ()-(bounds.minZ()+42);
                if(x>=-52 && x<52 && z>=-40 && z<40 && y>=-6 && y<44){
                    p.getAdvancements().award(found,"get");
                    return;
                }
            }
        }
        // A complete hall placed by the built-in command has a resident but
        // no worldgen structure start. A standalone board has neither.
        for(var h:level.getEntitiesOfClass(Horologist.class,p.getBoundingBox().inflate(86),Horologist::builtTomb)){
            if(h.inHall(p)){
                p.getAdvancements().award(found,"get");
                return;
            }
        }
    }
    private CourtMilestones(){}
}
