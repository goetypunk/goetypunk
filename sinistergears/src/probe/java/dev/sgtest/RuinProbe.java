package dev.sgtest;

import dev.sinistergears.SinisterGears;
import dev.sinistergears.CourtServant;
import dev.sinistergears.RuinSentry;
import dev.sinistergears.WorksDecor;
import net.minecraft.client.*;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.core.*;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.*;
import net.minecraft.util.Mth;
import net.minecraft.world.level.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.*;
import java.util.*;

/** A new Overworld, no /place or template writes. The camera reads the
 * generated piece's rotation and waits for both world and renderer. */
final class RuinProbe {
    record Plan(String id,int guards){}
    record Shot(String label,Vec3 eye,Vec3 focus,int fov){}
    private record Site(int number,BlockPos ground,Direction front,List<Vec3> silhouette,int width,int height,int depth,
                        BlockPos barrel,Map<BlockPos,String> decor){}
    private final Plan[] plans={new Plan("broken_pump",2),new Plan("boiler_yard",4),new Plan("loom_tower",6)};
    private int index=Mth.clamp(Integer.getInteger("sg.ruinsIndex",0),0,3),age;
    private final boolean refit=Boolean.getBoolean("sg.refit");
    private final boolean noAlbum=Boolean.getBoolean("sg.noRuinsAlbum")||index==3&&!refit;
    private final boolean entireRoute=index==0;
    private final BlockPos hall=new BlockPos(1992,-31,827);
    private static final long HALL_SEED=396182003L;
    private final List<Float> hp=new ArrayList<>();
    private final Map<String,Integer> decorCounts=new TreeMap<>();
    private Structure structure;
    private BlockPos mark;
    private RuinLoadout loot;
    private volatile Site location;
    private volatile int done=-1;
    RuinProbe(){
        if(refit&&System.getProperty("sg.testSeed","").isBlank())
            System.setProperty("sg.testSeed",Long.toString(HALL_SEED));
    }
    private static void log(String s){System.out.println("SG HALL RUIN "+s);}
    static void check(boolean ok,String s){
        if(!ok)throw new AssertionError(s);
        log("PASS "+s);
    }
    boolean step(ServerLevel world,ServerPlayer player,int tick){
        if(tick<32)return false;
        if(tick==32){
            check(world.dimension()==Level.OVERWORLD,"Overworld seed "+world.getSeed());
            if(index==plans.length&&!refit){
                RuinLoadout.blueprints(world,player);
                return true;
            }
            for(var key:List.of(GameRules.RULE_DAYLIGHT,GameRules.RULE_WEATHER_CYCLE))
                world.getGameRules().getRule(key).set(false,world.getServer());
            world.setWeatherParameters(120000,0,false,false);
            world.setDayTime(6000);
        }
        if(++age>2400)throw new AssertionError("ruin time-out "+index+" mark="+mark+" ack="+done);
        if(index==plans.length&&refit){
            if(noAlbum)return true;
            if(mark==null){
                if(world.getSeed()!=HALL_SEED)throw new AssertionError("hall photos require the recorded seed "+HALL_SEED);
                mark=hall;
                player.setGameMode(GameType.CREATIVE);
                player.teleportTo(world,hall.getX(),hall.getY()+1,hall.getZ()+24,180,4);
                player.getAbilities().flying=true;player.onUpdateAbilities();
                player.setDeltaMovement(Vec3.ZERO);
                age=0;
            }
            if(age>=64&&location==null)
                location=new Site(index,hall,Direction.SOUTH,List.of(),72,50,80,null,Map.of());
            return done==index;
        }
        if(mark==null){
            locate(world,player,plans[index].id());
            age=0;
            return false;
        }
        if(location==null){
            // Entity loading lags the initial teleport packet. Wait for the
            // whole 3x3 workshop, not just the column under the player.
            if(age<48)return false;
            for(int x=-16;x<=16;x+=16)for(int z=-16;z<=16;z+=16)
                if(!world.isPositionEntityTicking(mark.offset(x,0,z)))return false;
            Site here=inspect(world,player,plans[index]);
            if(refit)hp.addAll(RuinLoadout.sampleHealth(world,here.ground(),plans[index].guards()));
            else loot=new RuinLoadout(world,player,here.ground(),plans[index].guards(),index==0);
            location=here;
            if(noAlbum)done=index;
            age=0;
            return false;
        }
        if(done!=index)return false;
        if(!refit&&!loot.finish())return false;
        location=null;
        if(++index==plans.length){
            if(refit){
                var stats=hp.stream().mapToDouble(Float::doubleValue).summaryStatistics();
                long distinct=hp.stream().distinct().count();
                check(distinct>1,"generated guard HP "+stats+" distinct="+distinct);
                if(entireRoute)for(var type:List.of(WorksDecor.PLATE,WorksDecor.PATINA,WorksDecor.VENT,WorksDecor.WARNING,
                        WorksDecor.EMBER,WorksDecor.VIGIL,WorksDecor.DUCT,WorksDecor.COLUMN,WorksDecor.GAUGE,WorksDecor.WHEEL))
                    if(!decorCounts.containsKey(type.getId().toString()))
                        throw new AssertionError("missing decoration across all sites "+type.getId());
                log("REFIT placed decorations "+decorCounts);
                mark=null;
                age=0;
                return noAlbum;
            }else RuinLoadout.blueprints(world,player);
            return true;
        }
        mark=null;
        age=0;
        return false;
    }

    private void locate(ServerLevel w,ServerPlayer p,String path){
        p.setGameMode(GameType.CREATIVE);
        var id=SinisterGears.id(path);
        var holder=w.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .getHolderOrThrow(ResourceKey.create(Registries.STRUCTURE,id));
        structure=holder.value();
        var source=p.createCommandSourceStack().withPermission(2).withSuppressedOutput();
        int distance=w.getServer().getCommands().performPrefixedCommand(source,"locate structure "+id);
        var pair=w.getChunkSource().getGenerator()
                .findNearestMapStructure(w,HolderSet.direct(holder),p.blockPosition(),100,false);
        if(pair==null)throw new AssertionError("no natural "+id);
        mark=pair.getFirst();
        check(Math.abs(distance-Math.hypot(mark.getX()-p.getBlockX(),mark.getZ()-p.getBlockZ()))<=1.5,
                "/locate structure "+id+" -> "+mark.toShortString()+" distance="+distance);
        p.teleportTo(w,mark.getX()+.5,150,mark.getZ()+.5,180,60);
        p.getAbilities().flying=true;p.onUpdateAbilities();
        p.setDeltaMovement(Vec3.ZERO);p.fallDistance=0;
    }

    private Site inspect(ServerLevel w,ServerPlayer p,Plan plan){
        var id=SinisterGears.id(plan.id());
        var start=w.getChunkAt(mark).getStartForStructure(structure);
        if(start==null||!start.isValid())throw new AssertionError("missing structure start under "+mark);
        var piece=start.getPieces().get(0);
        var rotation=piece.getRotation();
        var ground=new BlockPos(mark.getX(),piece.getBoundingBox().minY(),mark.getZ());
        var template=w.getStructureManager().get(id).orElseThrow();
        var size=template.getSize();
        var model=template.save(new CompoundTag());
        var palette=model.getList("palette",Tag.TAG_COMPOUND);
        var blocks=model.getList("blocks",Tag.TAG_COMPOUND);
        int matched=0,total=0,markers=0,highest=0;
        var shape=new ArrayList<Vec3>();
        var decor=new HashMap<BlockPos,String>();
        var tally=new TreeMap<String,Integer>();
        BarrelBlockEntity barrel=null;
        for(int i=0;i<blocks.size();i++){
            var entry=blocks.getCompound(i);
            String name=palette.getCompound(entry.getInt("state")).getString("Name");
            if(name.equals("minecraft:air")||name.equals("minecraft:structure_void"))continue;
            var at=entry.getList("pos",Tag.TAG_INT);
            int y=at.getInt(1);
            var offset=new BlockPos(at.getInt(0)-size.getX()/2,y,at.getInt(2)-size.getZ()/2);
            var pos=ground.offset(offset.rotate(rotation));
            var state=w.getBlockState(pos);
            if(name.equals("minecraft:structure_block")){
                if(state.is(Blocks.STRUCTURE_BLOCK))throw new AssertionError("uncleared marker at "+pos);
                if(entry.getCompound("nbt").getString("metadata").equals("sentry"))markers++;
                continue;
            }
            if(name.equals("minecraft:barrel")){
                if(barrel!=null)throw new AssertionError("multiple loot barrels");
                barrel=(BarrelBlockEntity)w.getBlockEntity(pos);
            }
            if(refit&&name.startsWith("sinistergears:")){
                var actual=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
                if(!actual.equals(name))throw new AssertionError("ruin block at "+pos+" is "+actual+", expected "+name);
                decor.put(pos,name);
                tally.merge(name,1,Integer::sum);
                decorCounts.merge(name,1,Integer::sum);
            }
            if(y==0)continue;
            total++;
            if(net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(name)){
                matched++;
                highest=Math.max(highest,y);
                shape.add(Vec3.atCenterOf(pos));
            }
        }
        check(markers==plan.guards(),"sentry markers consumed "+markers+" / "+plan.id());
        int[] land=new int[16];int i=0;
        var box=piece.getBoundingBox();
        for(int x:new int[]{box.minX()-2,box.maxX()+2})for(int z:new int[]{-6,-2,2,6})
            land[i++]=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,x,ground.getZ()+z)-1;
        for(int z:new int[]{box.minZ()-2,box.maxZ()+2})for(int x:new int[]{-6,-2,2,6})
            land[i++]=w.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,ground.getX()+x,z)-1;
        Arrays.sort(land);
        check(total>20&&matched>=total*.88&&ground.getY()+highest-land[7]>=size.getY()*.55,
                plan.id()+" ground="+ground.toShortString()+" rotation="+rotation+" terrain="+land[7]+
                " top="+(ground.getY()+highest)+" above-floor blocks="+matched+"/"+total);
        var here=new Site(index,ground,rotation.rotate(Direction.SOUTH),shape,size.getX(),highest+1,size.getZ(),
                barrel==null?null:barrel.getBlockPos(),decor);
        if(refit){
            check(!tally.isEmpty(),plan.id()+" placed "+decor.size()+" decorations "+tally);
            return here;
        }
        if(barrel==null)throw new AssertionError("missing loot barrel "+id);
        var table=barrel.saveWithoutMetadata().getString("LootTable");
        check(table.equals("sinistergears:chests/"+plan.id()),"untouched barrel "+barrel.getBlockPos().toShortString()+" "+table);
        barrel.unpackLootTable(p);
        var drops=new ArrayList<String>();
        for(int n=0;n<barrel.getContainerSize();n++){
            var stack=barrel.getItem(n);
            if(!stack.isEmpty())drops.add(stack.getCount()+"x"+net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(stack.getItem()));
        }
        check(!drops.isEmpty(),"actual barrel roll "+plan.id()+" "+drops);
        return here;
    }

    private Site active;
    private Shot shot;
    private int angle,wait,steady,renderFrames,previousChunks=-1;
    private int oldDistance,oldFov;
    private CloudStatus oldClouds;
    private boolean oldGui,ready;
    private String previous="";
    private static final double[] AZIMUTH={0,-24,30,-15,21,48,-34,39,148};

    boolean ready(){return ready;}
    Shot lens(Minecraft mc,Map<String,Integer> captured){
        if(noAlbum)return null;
        var site=location;
        if(oldClouds==null){
            oldClouds=mc.options.cloudStatus().get();
            oldDistance=mc.options.renderDistance().get();
            oldFov=mc.options.fov().get();
            oldGui=mc.options.hideGui;
            if(oldDistance<7){
                mc.options.renderDistance().set(7);
                mc.options.broadcastOptions();
            }
            mc.options.cloudStatus().set(CloudStatus.OFF);
            mc.options.hideGui=true;
        }
        if(mc.screen!=null||site==null||done==site.number())return null;
        if(site!=active){
            active=site;angle=0;
            shot=null;
        }
        if(shot!=null&&captured.containsKey(shot.label())){
            log("exposed "+shot.label()+" from "+shot.eye()+" to "+shot.focus()+" fov="+shot.fov()+
                    " rendered="+renderFrames+" ticks="+wait+" "+previous);
            shot=null;
            int count=site.number()==plans.length?4:AZIMUTH.length+(refit?(site.barrel()==null?1:2):0);
            if(++angle==count){
                if(site.number()==(refit?plans.length:plans.length-1)){
                    mc.options.fov().set(oldFov);
                    mc.options.cloudStatus().set(oldClouds);
                    mc.options.renderDistance().set(oldDistance);
                    mc.options.broadcastOptions();
                    mc.options.hideGui=oldGui;
                }
                done=site.number();
                return null;
            }
        }
        if(shot==null){
            var origin=site.ground();
            boolean gallery=site.number()==plans.length;
            if(Math.abs(mc.player.getX()-origin.getX())>2||Math.abs(mc.player.getZ()-origin.getZ()-(gallery?24:0))>2)return null;
            int radius=gallery?3:Mth.clamp(mc.options.getEffectiveRenderDistance()-1,3,5);
            for(int x=-radius;x<=radius;x++)for(int z=-radius;z<=radius;z++)
                if(x*x+z*z<=radius*radius&&!mc.level.hasChunkAt(origin.offset(x*16,0,z*16)))return null;
            if(refit&&angle==0&&!gallery)verifyModels(mc,site);
            shot=gallery?galleryFrame(angle):angle<AZIMUTH.length?frame(mc,site,angle):closeup(mc,site,angle==AZIMUTH.length);
            if(shot==null)return null;
            ready=false;
            wait=steady=renderFrames=0;
            previousChunks=-1;
        }
        ++wait;
        if(wait==110)log("waiting for renderer "+shot.label()+" "+previous);
        if(wait>340)throw new AssertionError("unrendered terrain "+shot.label()+" "+previous);
        return shot;
    }

    /** Count actual rendered frames separately: a lag spike can advance
     * multiple client ticks while no frame has yet been presented. */
    void rendered(Minecraft mc){
        if(shot==null||mc.level==null||mc.screen!=null)return;
        var renderer=mc.levelRenderer;
        ++renderFrames;
        int n=renderer.countRenderedChunks();
        boolean center=renderer.isChunkCompiled(BlockPos.containing(shot.focus()));
        boolean settled=renderer.hasRenderedAllChunks();
        if((center||settled&&wait>=37)&&n>(angle<AZIMUTH.length?8:0)&&Math.abs(n-previousChunks)<=2)steady++;else steady=0;
        previousChunks=n;
        previous=renderer.getChunkStatistics()+" center="+center+" queueEmpty="+settled;
        ready=wait>=(angle==0?44:15)&&renderFrames>=6&&steady>=4&&(settled||steady>=16&&wait>=50);
    }

    private Shot galleryFrame(int n){
        double[][] poses={{17,20,25,-4,6,-6,77},{.5,3.8,28.5,0,6,-10,72},
                {1.8,7.25,48.5,-.4,6.6,12,71},{18,7.4,10.8,31,9.3,4,62}};
        String[] labels={"hall_high","hall_low","hall_corridor","hall_wall"};
        var a=poses[n];
        var center=Vec3.atLowerCornerOf(hall);
        return new Shot(labels[n],center.add(a[0],a[1],a[2]),center.add(a[3],a[4],a[5]),(int)a[6]);
    }

    private void verifyModels(Minecraft mc,Site site){
        var seen=new HashSet<net.minecraft.world.level.block.state.BlockState>();
        var missing=MissingTextureAtlasSprite.getLocation();
        for(var pair:site.decor().entrySet()){
            var state=mc.level.getBlockState(pair.getKey());
            if(!net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString().equals(pair.getValue()))
                throw new AssertionError("client decoration mismatch "+state+" at "+pair.getKey());
            if(!seen.add(state))continue;
            var model=mc.getBlockRenderer().getBlockModel(state);
            if(model==mc.getModelManager().getMissingModel()||missing.equals(model.getParticleIcon().contents().name()))
                throw new AssertionError("missing model or particle texture for "+state);
            for(var side:Direction.values())
                for(var quad:model.getQuads(state,side,net.minecraft.util.RandomSource.create(20)))
                    if(missing.equals(quad.getSprite().contents().name()))throw new AssertionError("missing "+side+" texture "+state);
        }
        check(!seen.isEmpty(),"client decoration models and textures "+plans[site.number()].id()+" states="+seen.size());
    }

    private record Choice(Shot shot,double score){}
    private Shot closeup(Minecraft mc,Site site,boolean soldier){
        String label=plans[site.number()].id()+(soldier?"_guard":"_barrel");
        Choice best=null;
        if(soldier){
            for(var guard:mc.level.getEntitiesOfClass(CourtServant.class,new AABB(site.ground()).inflate(52,56,52),RuinSentry::isGuard)){
                var radial=Vec3.directionFromRotation(0,guard.yBodyRot);
                var focus=guard.position().add(0,1.10,0);
                var framed=select(mc,focus,radial,label,null);
                if(framed!=null&&(best==null||framed.score()<best.score()))best=framed;
            }
        }else{
            var block=site.barrel();
            var direction=mc.level.getBlockState(block).getValue(BarrelBlock.FACING);
            if(direction.getAxis().isVertical())direction=site.front();
            best=select(mc,Vec3.atCenterOf(block),Vec3.atLowerCornerOf(direction.getNormal()),label,block);
        }
        return best==null?null:best.shot();
    }

    /** Choose a clear three-quarter view on the actual site. Check both
     * shoulders and head/feet so a railing cannot hide most of the guard. */
    private Choice select(Minecraft mc,Vec3 target,Vec3 radial,String label,BlockPos barrel){
        boolean soldier=barrel==null;
        Choice best=null;
        for(double dist:soldier?new double[]{3.5,2.85,4.25}:new double[]{2.65,1.9,3.45})
            for(double u:soldier?new double[]{.05,.64,-.34,1.2}:new double[]{1.14,.55,1.8})
                for(int turn:new int[]{21,-21,0,43,-43,68,-68,90,-90,118,-118,151,-151,180}){
                    var ray=radial.yRot(turn*Mth.DEG_TO_RAD);
                    var eye=target.add(ray.scale(dist)).add(0,u,0);
                    if(!mc.level.isEmptyBlock(BlockPos.containing(eye)))continue;
                    double score=Math.abs(Math.abs(turn)-21)*.16+Math.abs(u-(soldier?.05:1.14))*3
                            +Math.abs(dist-(soldier?3.5:2.65))*4;
                    if(best!=null&&best.score()<=score)continue;
                    var side=ray.yRot(1.5707964f);
                    for(double dx:new double[]{0,-1,1})for(double dz:new double[]{0,-1,1}){
                        var aim=target.add(side.scale(dx*(soldier?.56:.4))).add(0,dz*(soldier?.93:.4),0);
                        var hit=mc.level.clip(new ClipContext(eye,aim,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,mc.player));
                        if(hit.getType()==HitResult.Type.BLOCK&&!hit.getBlockPos().equals(barrel))
                            score+=dx==0?100:24;
                    }
                    if(best==null||score<best.score()){
                        int fov=soldier?(dist<3?53:dist>4?39:45):48;
                        best=new Choice(new Shot(label,eye,target,fov),score);
                    }
                }
        return best;
    }

    private Shot frame(Minecraft mc,Site s,int index){
        String label=plans[s.number()].id()+"_"+new String[]{"low","detail","high"}[index/3]+index%3;
        Vec3 center=Vec3.atBottomCenterOf(s.ground());
        double h=s.height(),w=s.width(),d=s.depth();
        boolean detail=index/3==1,high=index/3==2;
        double reach=Math.max(h,w);
        double height=high?h+reach*(index==7?.72:.35):detail?new double[]{3.5,h*.35,h*.48}[index%3]:2.6+index*.8;
        double angle=Math.toRadians(AZIMUTH[index]);
        double distance=d*.5+reach*(detail?.42:high?.88:1.04);
        Vec3 eye=null;
        int best=Integer.MAX_VALUE;
        // Test the natural sight line, adapting to slopes and trees without
        // digging sight lines through the landscape.
        for(int rise=0;rise<=10;rise+=2)for(int turn:new int[]{0,6,-6,12,-12}){
            double a=angle+Math.toRadians(turn);
            Vec3 radial=Vec3.atLowerCornerOf(s.front().getNormal()).yRot((float)a);
            var candidate=center.add(radial.scale(distance)).add(0,height+rise,0);
            if(!mc.level.isEmptyBlock(BlockPos.containing(candidate)))continue;
            int score=rise*4+Math.abs(turn);
            for(double offset:new double[]{-.29,0,.29})for(double y:new double[]{.23,.56,.82}){
                var end=center.add(radial.scale(d*.32)).add(0,h*y,0).add(radial.yRot(1.5707964f).scale(w*offset));
                var hit=mc.level.clip(new ClipContext(candidate,end,ClipContext.Block.COLLIDER,ClipContext.Fluid.ANY,mc.player));
                if(hit.getType()==HitResult.Type.BLOCK&&hit.getLocation().subtract(center).horizontalDistance()>Math.hypot(w,d)*.51)
                    score+=50;
            }
            if(score<best){best=score;eye=candidate;}
            if(best==0)break;
        }
        if(eye==null)eye=center.add(Vec3.atLowerCornerOf(s.front().getNormal()).scale(distance)).add(0,height+14,0);
        if(detail){
            return new Shot(label,eye,center.add(0,Math.max(3.2,h*(index==5?.50:.34)),0),index==5?51:57);
        }
        // Fit the real non-air silhouette instead of an oversized box.
        // Include a strip of ground and headroom on all three skylines.
        var radial=eye.subtract(center).multiply(1,0,1).normalize();
        var side=radial.yRot(1.5707964f);
        double low=10,upper=-10;
        for(var point:s.silhouette()){
            var offset=point.subtract(eye);
            double forward=-offset.dot(radial);
            low=Math.min(low,Math.atan2(offset.y-1.6,forward));
            upper=Math.max(upper,Math.atan2(offset.y+.85,forward));
        }
        double pitch=(upper+low)*.5;
        double tan=Math.tan((upper-low)*.5);
        var win=mc.getWindow();
        double aspect=win.getWidth()/(double)Math.max(1,win.getHeight());
        for(var point:s.silhouette()){
            var offset=point.subtract(eye);
            double z=-offset.dot(radial)*Math.cos(pitch)+offset.y*Math.sin(pitch);
            if(z>.01)tan=Math.max(tan,(Math.abs(offset.dot(side))+.85)/(aspect*z));
        }
        int fov=Mth.clamp((int)Math.ceil(Math.toDegrees(2*Math.atan(tan*(high?1.26:1.17)))),34,78);
        return new Shot(label,eye,new Vec3(center.x,eye.y+Math.tan(pitch)*distance,center.z),fov);
    }
}
