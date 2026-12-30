package dev.sgtest;
import dev.sinistergears.*;
import net.minecraft.client.*;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.core.*;
import net.minecraft.server.level.*;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.GameType;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import java.util.*;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.kinetics.deployer.DeployerApplicationRecipe;
import com.simibubi.create.content.processing.sequenced.SequencedAssemblyRecipe;
import com.Polarice3.Goety.api.items.magic.ITotem;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.*;

@Mod("sgtest")
public class Probe {
    public Probe(){ if(Boolean.getBoolean("sg.integrationTest")) MinecraftForge.EVENT_BUS.register(this); }
    int tutorial;
    int elapsed,pageClock;
    volatile int ticks;
    private volatile boolean albumDone;
    boolean boot, created;
    private final boolean reload=Boolean.getBoolean("sg.restoreTest");
    private final EngineTest engine=Boolean.getBoolean("sg.engineOnly")?new EngineTest():null;
    private final FieldTest field=Boolean.getBoolean("sg.field")?new FieldTest():null;
    private final FoundryTest hall=Boolean.getBoolean("sg.vault")?new FoundryTest():null;
    private final SepulchreTest crypt=Boolean.getBoolean("sg.crypt")?new SepulchreTest():null;
    private final WagerTest wager=Boolean.getBoolean("sg.wager")?new WagerTest():null;
    private final GaitTest gait=Boolean.getBoolean("sg.gait")?new GaitTest():null;
    private final boolean rideOnly=Boolean.getBoolean("sg.rideOnly");
    private final RidingTest riding=new RidingTest();
    @SubscribeEvent public void rideInput(net.minecraftforge.client.event.MovementInputUpdateEvent event) {
        if (gait!=null) gait.input(event,ticks);
        else riding.input(event);
    }
    @SubscribeEvent public void gaitFrame(TickEvent.RenderTickEvent event) {
        if (hall!=null) hall.camera(Minecraft.getInstance(),event.phase==TickEvent.Phase.START);
        if (wager!=null) wager.camera(Minecraft.getInstance(),event.phase==TickEvent.Phase.START);
        if (gait!=null && !stop) gait.frame(event,ticks);
    }
    @SubscribeEvent public void gaitMesh(net.minecraftforge.client.event.RenderLivingEvent.Post<?,?> event) {
        if (gait!=null && !stop) gait.mesh(event,ticks);
    }
    volatile boolean stop;
    volatile boolean capture;
    String last="";
    private static class Chapter extends net.createmod.ponder.foundation.ui.PonderUI{
        Chapter(String id,int index){super(List.of(net.createmod.ponder.foundation.PonderIndex.getSceneAccess().compile(SinisterGears.id(id)).get(index)));}
    }
    private record Spread(ResourceLocation entry,int page) {}
    private final List<Spread> spreads=new ArrayList<>();
    private final ResourceLocation ledger=new ResourceLocation("sinistergears","shift_ledger");

    private void checkLedger(Minecraft mc) throws Exception {
        var api=vazkii.patchouli.api.PatchouliAPI.get();
        var index=vazkii.patchouli.common.book.BookRegistry.INSTANCE.books;
        var title=index.get(ledger);
        check(title!=null,"missing Patchouli ledger");
        var book=title.getContents();
        boolean pack=Boolean.getBoolean("sg.packTest");
        var old=index.get(new ResourceLocation("goety","black_book"));
        check(old!=null && old.getContents().entries.keySet().stream().noneMatch(n->n.getPath().startsWith("clockwork_court/")),
            "stale court chapters in the Black Book");
        check(title.getBookItem().is(SinisterGears.BOOK.get()),"wrong custom book item");
        check(book.categories.size()==6 && book.entries.size()==28+(pack?1:0),"compiled chapters "+book.categories.size()+" entries "+book.entries.size());
        for(var id:book.entries.keySet().stream().sorted(Comparator.comparing(ResourceLocation::toString)).toList()) {
            var pages=book.entries.get(id).getPages();
            check(!pages.isEmpty() && pages.size()%2==0,"missing page in "+id);
            if(id.getPath().equals("foundry/machines") || id.getPath().equals("assembly/hand")) {
                var type=pages.get(0).getClass().getName();
                System.out.println("SG LEDGER RECIPE "+id+" "+type);
                check(type.toLowerCase(Locale.ROOT).contains(pack?"template":"crafting"),"wrong guide for "+id+" "+type);
            }
            for(int page=0;page<pages.size();page+=2)spreads.add(new Spread(id,page));
        }
        check(spreads.size()==69+(pack?1:0),"compiled spreads "+spreads.size());
        System.out.println("SG LEDGER PASS "+book.categories.size()+" categories "+book.entries.size()+" entries "+spreads.size()*2+" pages");
    }
    private void bookPage(Minecraft mc,int time) {
        int pos=time/13, frame=time%13;
        if(pos>=spreads.size())return;
        var view=spreads.get(pos);
        if(frame==0)vazkii.patchouli.api.PatchouliAPI.get().openBookEntry(ledger,view.entry(),view.page());
        if(frame==9) {
            check(mc.screen instanceof vazkii.patchouli.client.book.gui.GuiBookEntry page && page.getEntry().getId().equals(view.entry()),
                    "wrong ledger page "+mc.screen+" "+view);
            System.out.println("SG LEDGER OPEN PASS "+pos+" "+view.entry()+" page "+view.page());
            Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->System.out.println("SG ledger_page "+pos+" "+msg));
        }
        if(frame==11)mc.setScreen(null);
    }
    @SubscribeEvent public void client(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase!=TickEvent.Phase.END)return;
        Minecraft mc = Minecraft.getInstance();
        if(stop) { mc.stop(); return; }
        if(mc.getOverlay()!=null)return;
        String name=mc.screen==null?"None":mc.screen.getClass().getSimpleName();
        if(!last.equals(name)) {System.out.println("SG screen "+name); last=name;elapsed=0;}
        elapsed++;
        if(mc.screen instanceof TitleScreen && !boot && elapsed>12) {
            boot=true;
            if(reload){
                created=true;
                mc.createWorldOpenFlows().loadLevel(mc.screen,engine==null?"CourtRestore":"EngineRestore");
            }else CreateWorldScreen.openFresh(mc,mc.screen);
        }
        if(mc.screen instanceof CreateWorldScreen scr && !created && elapsed>12) {
            created=true;
            // Some pack seeds put the high-altitude test deck inside a flying fortress.
            // Use known clear air for reproducible paired language runs.
            String seed=System.getProperty("sg.testSeed",Boolean.getBoolean("sg.packTest")?"-6496810539460368406":"");
            if(!seed.isBlank())scr.getUiState().setSeed(seed);
            var method=scr.getClass().getDeclaredMethod("m_100972_");
            method.setAccessible(true);
            method.invoke(scr);
        }
        if(crypt!=null){crypt.client(mc);return;}
        if(hall!=null){
            if(mc.level!=null && mc.player!=null && ticks>=30){
                try{hall.client(mc,ticks);}
                catch(Throwable e){e.printStackTrace();errors.add("client "+e);System.out.println("SG HALL FAILED "+errors);stop=true;}
            }
            return;
        }
        if(wager!=null) {
            if(mc.level!=null && mc.player!=null && ticks>=30){
                try{wager.client(mc,ticks);}
                catch(Throwable e){e.printStackTrace();errors.add("client "+e);System.out.println("SG WAGER FAILED "+errors);stop=true;}
            }
            return;
        }
        if(gait!=null) {
            if(mc.level!=null && mc.player!=null && ticks>=30) gait.client(mc,ticks);
            return;
        }
        if(field!=null) {
            if(mc.level!=null && mc.player!=null && ticks>=30) {
                try { field.client(mc,ticks); }
                catch(Throwable e) { e.printStackTrace();errors.add("client "+e);stop=true; }
            }
            return;
        }
        if(engine!=null) {
            if(mc.level!=null && mc.player!=null && ticks>=30 && !reload) {
                try { engine.client(mc,ticks); }
                catch(Throwable e) { e.printStackTrace();errors.add("client "+e);stop=true; }
            }
            return;
        }
        if (!rideOnly && mc.level!=null && mc.player!=null && ticks>=325) {
            tutorial++;
            try {
                if(tutorial==1){
                    checkLedger(mc);
                    EggTest.client(mc);
                    for(String id:List.of("soul_lathe","reliquary","soul_engine","tin_heart","soulbound_deployer")) {
                        var scenes=net.createmod.ponder.foundation.PonderIndex.getSceneAccess().compile(SinisterGears.id(id));
                        check(scenes.size()==(id.equals("tin_heart")?6:1),"missing scenes "+id);
                        for(var scene:scenes) {
                            scene.begin();
                            for(int i=0;i<500&&!scene.isFinished();i++)scene.tick();
                            check(scene.isFinished(),"scene not finished");
                            System.out.println("SG PONDER PASS "+id+" "+scene.getTitle());
                        }
                    }
                }
                if(tutorial==4 || tutorial==47) {
                    var screen=net.createmod.ponder.foundation.ui.PonderUI.of(SinisterGears.id(tutorial==4?"soul_lathe":"reliquary"));
                    mc.setScreen(screen);
                    screen.seekToTime(tutorial==4?202:232);
                }
                if(tutorial==91)SinisterGears.BOOK.get().use(mc.level,mc.player,InteractionHand.MAIN_HAND);
                if(tutorial==100) {
                    check(ledger.equals(vazkii.patchouli.api.PatchouliAPI.get().getOpenBookGui()),"wrong ledger GUI "+mc.screen);
                    System.out.println("SG LEDGER ITEM PASS "+mc.screen.getClass().getSimpleName());
                }
                if(tutorial==112||tutorial==156||tutorial==196) {
                    var view=tutorial==196?new Chapter("soulbound_deployer",0):new Chapter("tin_heart",tutorial==112?5:3);
                    mc.setScreen(view);
                    view.seekToTime(tutorial==112?149:tutorial==156?264:135);
                }
                if(tutorial==125||tutorial==172||tutorial==213)Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->System.out.println("SG scene "+msg));
                if(tutorial==148||tutorial==188||tutorial==230)mc.setScreen(null);
                if(tutorial==26 || tutorial==72 || tutorial==100) Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->System.out.println("SG tutorial "+msg));
                if(tutorial==40 || tutorial==85 || tutorial==106)mc.setScreen(null);
                if(!reload && ticks>=1350+RidingTest.END+5 && !albumDone) {
                    bookPage(mc,pageClock++);
                    albumDone=pageClock>=spreads.size()*13;
                }
            } catch(Throwable e) { errors.add("client "+e); e.printStackTrace(); mc.setScreen(null); }
        }
        if(mc.level!=null && mc.player!=null && mc.screen==null) {
            mc.options.hideGui=true;
            riding.client(mc);
            if(capture) {
                capture=false;
                Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg -> System.out.println("SG shot "+msg));
            }
        }
    }
    private final List<String> errors=Collections.synchronizedList(new ArrayList<>());
    private final CourtTest court=new CourtTest();
    private final RitualTest packAltars=new RitualTest();
    private final CannonTest cannons=new CannonTest();
    private final DuplexTest duplex=new DuplexTest();
    private ItemStack assembly(ServerLevel level,ItemStack stack,String... sequence){
        for (String step:sequence) {
            if (step.equals("press")) {
                var recipe=SequencedAssemblyRecipe.getRecipe(level,stack,AllRecipeTypes.PRESSING.getType(),PressingRecipe.class).orElseThrow();
                stack=recipe.rollResults().get(0);
            } else {
                var recipe=SequencedAssemblyRecipe.getRecipe(level,stack,AllRecipeTypes.DEPLOYING.getType(),DeployerApplicationRecipe.class).orElseThrow();
                check(recipe.getRequiredHeldItem().test(new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation(step)))),"wrong deployer input");
                check(recipe.shouldKeepHeldItem()==step.equals("goety:animation_core"),"wrong deployer consumption");
                stack=recipe.rollResults().get(0);
            }
        }
        return stack;
    }
    private void click(ServerLevel level,ServerPlayer player,BlockPos pos,ItemStack stack){
        player.setItemInHand(InteractionHand.MAIN_HAND,stack);
        level.getBlockState(pos).use(level,player,InteractionHand.MAIN_HAND,new BlockHitResult(Vec3.atCenterOf(pos),Direction.UP,pos,false));
    }
    BlockPos base, lathe, bin;
    void check(boolean ok, String message){ if(!ok)throw new AssertionError(message); }
    IItemHandler port(ServerLevel world,BlockPos pos){return world.getBlockEntity(pos).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP).orElseThrow(IllegalStateException::new);}
    @SubscribeEvent public void server(TickEvent.ServerTickEvent event){
        if (event.phase!=TickEvent.Phase.END || !created || stop)return;
        ServerLevel world=event.getServer().overworld();
        if (world.players().isEmpty()) return;
        ServerPlayer player=world.players().get(0);
        try {
            ticks++;
            if(crypt!=null){
                try{
                    if(crypt.step(world,player,ticks)){System.out.println("SG CRYPT END");stop=true;}
                }catch(Throwable failure){failure.printStackTrace();System.out.println("SG CRYPT FAILED "+failure);stop=true;}
                return;
            }
            if(Boolean.getBoolean("sg.pin")){
                try {
                    if(ticks==18){
                        var recipes=world.getRecipeManager().getRecipeIds().filter(i -> i.getNamespace().equals("sinistergears")).toList();
                        check(recipes.size()==21 && recipes.contains(SinisterGears.id("ivory_seal")) &&
                                recipes.contains(SinisterGears.id("jet_seal")),"new recipes "+recipes.size());
                        System.out.println("SG PIN PASS recipes "+recipes.size());
                    }
                    if(ticks>=20 && riding.checkAim(world,player,ticks-20)){System.out.println("SG PIN END "+errors);stop=true;}
                }catch(Throwable failed){failed.printStackTrace();System.out.println("SG PIN FAILED "+failed);stop=true;}
                return;
            }
            if(hall!=null){
                try{
                    if(hall.step(world,player,ticks)){System.out.println("SG HALL END "+errors);stop=true;}
                }catch(Throwable ex){
                    errors.add(ticks+":"+ex);
                    ex.printStackTrace();
                    System.out.println("SG HALL FAILED "+errors);stop=true;
                }
                return;
            }
            if(wager!=null){
                try{
                    if(wager.step(world,player,ticks)){System.out.println("SG WAGER END "+errors);stop=true;}
                }catch(Throwable ex){
                    errors.add(ticks+":"+ex);
                    ex.printStackTrace();
                    System.out.println("SG WAGER FAILED "+errors);
                    stop=true;
                }
                return;
            }
            if (gait!=null) {
                try {
                    if(gait.step(world,player,ticks)) {
                        System.out.println("SG GAIT END "+errors);
                        stop=true;
                    }
                } catch(Throwable ex) {
                    errors.add(ticks+":"+ex);
                    ex.printStackTrace();
                    System.out.println("SG GAIT FAILED "+errors);
                    stop=true;
                }
                return;
            }
            if (field!=null) {
                try {
                    if(field.step(world,player,ticks)) {
                        System.out.println("SG FIELD END "+errors);
                        stop=true;
                    }
                } catch(Throwable ex) {
                    errors.add(ticks+":"+ex);
                    ex.printStackTrace();
                    System.out.println("SG FIELD FAILED "+errors);
                    stop=true;
                }
                return;
            }
            if(engine!=null) {
                try {
                    if(engine.step(world,player,ticks,reload)) {
                        System.out.println("SG ENGINE END "+errors);
                        stop=true;
                    }
                } catch(Throwable ex) {
                    errors.add(ticks+":"+ex);
                    ex.printStackTrace();
                    System.out.println("SG ENGINE FAILED "+errors);
                    stop=true;
                }
                return;
            }
            int rideTime=ticks-(rideOnly?20:1350);
            if (rideTime>0 && rideOnly && Boolean.getBoolean("sg.crownOnly")) rideTime+=RidingTest.CROWN-1;
            else if (rideTime>0 && Boolean.getBoolean("sg.royalOnly")) rideTime+=569;
            if (rideTime>=0 && rideTime<=RidingTest.END) riding.step(world,player,rideTime);
            if (!rideOnly && !reload && rideTime==RidingTest.END+1) cannons.checkpoint(world,player);
            if (rideTime>=RidingTest.END+5) {
                if (!rideOnly && !reload && !albumDone) {
                    if (rideTime<RidingTest.END+1850) return;
                    errors.add("client ledger timed out");
                }
                System.out.println("SG TEST END "+errors);
                stop=true;
                return;
            }
            if (rideOnly || rideTime>=0) return;
            if(reload){
                if(ticks==52)cannons.restore(world,player);
                if(ticks==62)cannons.feedRestored(world);
                if(ticks==130)cannons.checkRestored(world,player);
                if(ticks==155){
                    System.out.println("SG RESTORE END "+errors);
                    stop=true;
                }
                return;
            }
            if(ticks==15) {
                player.setGameMode(GameType.CREATIVE);
                base=player.blockPosition().atY(242);
                for(int x=-6;x<=6;x++)for(int z=-8;z<=5;z++)
                    world.setBlockAndUpdate(base.offset(x,-1,z), (x==-6||x==6||z==-8||z==5?Blocks.POLISHED_DEEPSLATE:Blocks.DARK_OAK_PLANKS).defaultBlockState());
                world.setDayTime(1700);
                player.teleportTo(world,base.getX()+.5,base.getY(),base.getZ()+.5,180,9);
                player.setYHeadRot(180);
                lathe=base.north(4);
                bin=lathe.west(3);
                System.out.println("SG AT "+base);
                var recipes=world.getRecipeManager().getRecipeIds().filter(i -> i.getNamespace().equals("sinistergears")).toList();
                System.out.println("SG recipes "+recipes.size()+" "+recipes);
                check(recipes.size()==21 && recipes.contains(SinisterGears.id("ivory_seal")) &&
                        recipes.contains(SinisterGears.id("jet_seal")),"recipe count "+recipes.size());
                if(Boolean.getBoolean("sg.packTest")) {
                    for(String machine:List.of("soul_lathe","reliquary","soulbound_deployer")){
                        var result=world.getRecipeManager().byKey(SinisterGears.id(machine)).orElseThrow();
                        check(result instanceof com.Polarice3.Goety.common.crafting.RitualRecipe,"not a ritual "+machine+" "+result);
                        var ritual=(com.Polarice3.Goety.common.crafting.RitualRecipe)result;
                        check(ritual.getCraftType().equals(machine.equals("soulbound_deployer")?"animation":"forge"),"wrong ritual "+machine);
                        check(result.getResultItem(world.registryAccess()).is(ForgeRegistries.ITEMS.getValue(SinisterGears.id(machine))),"ritual output");
                        System.out.println("SG PACK RITUAL PASS "+machine+" "+ritual.getCraftType()+" "+ritual.getSoulCost()+" SE/s");
                    }
                    check(world.getRecipeManager().byKey(new ResourceLocation("goetypunk_servants:haunted_crank")).isPresent(),"missing crank");
                }
            }
            if(ticks==18) {
                FocusTest.check(world,player,base.east(2));
            }
            if(ticks==20){
                var esc=assembly(world,new ItemStack(SinisterGears.COG.get()),"create:electron_tube","create:brass_sheet","press","create:electron_tube","create:brass_sheet","press");
                check(esc.is(SinisterGears.ESCAPEMENT.get()),"escapement assembly");
                var core=assembly(world,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety:empty_focus"))),"goety:animation_core","sinistergears:soul_cog","create:brass_sheet","press");
                check(ForgeRegistries.ITEMS.getKey(core.getItem()).toString().equals("goety:animation_core"),"core assembly");
                var heart=assembly(world,new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("create:precision_mechanism"))),
                        "sinistergears:soul_cog","minecraft:redstone","sinistergears:mourning_sheet","press");
                check(heart.is(SinisterGears.HEART.get().asItem()),"heart assembly");
                System.out.println("SG ASSEMBLY PASS "+esc+" "+core);
            }
            if(ticks==25) {
                BlockPos motor=lathe.below();
                var block=ForgeRegistries.BLOCKS.getValue(new ResourceLocation("create:creative_motor"));
                world.setBlockAndUpdate(motor,block.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.UP));
                ((CreativeMotorBlockEntity)world.getBlockEntity(motor)).generatedSpeed.setValue(64);
                world.setBlockAndUpdate(lathe,((Block)SinisterGears.LATHE.get()).defaultBlockState());
                world.setBlockAndUpdate(lathe.east(),((Block)SinisterGears.RELIQUARY.get()).defaultBlockState());
                world.setBlockAndUpdate(lathe.east(2),SinisterGears.CASING.get().defaultBlockState());
                for(BlockPos p:List.of(lathe.east(2).above(),lathe.west(5),lathe.north(3).east(4)))world.setBlockAndUpdate(p,Blocks.SOUL_LANTERN.defaultBlockState());
                var l=port(world, lathe);
                var r=port(world, lathe.east());
                check(!l.insertItem(0,new ItemStack(Items.DIRT),true).isEmpty(),"wrong item allowed");
                check(r.insertItem(0,new ItemStack(SinisterGears.FUEL.get(),5),false).isEmpty(),"soul fuel rejected");
                check(l.insertItem(0,new ItemStack(Items.IRON_INGOT,2),false).isEmpty(),"iron rejected");
                check(l.extractItem(0,1,true).isEmpty(),"input extraction");
            }
            if(ticks==30) CorvidTest.begin(world,player,bin);
            if(ticks==65||ticks==135||ticks==205||ticks==245||ticks==320){
                var be=(LatheEntity)world.getBlockEntity(lathe);
                System.out.println("SG RUN at "+ticks+" speed "+be.getSpeed()+" "+world.getBlockEntity(lathe).saveWithoutMetadata()+" source "+world.getBlockEntity(lathe.east()).saveWithoutMetadata());
                capture=true;
            }
            if(ticks==170){
                var l=port(world,lathe);
                var out=l.extractItem(1,64,false);
                check(out.getCount()==2 && ForgeRegistries.ITEMS.getKey(out.getItem()).toString().equals("goety:cursed_ingot"),"no ingots: "+out);
                check(l.insertItem(0,new ItemStack(SinisterGears.BLANK.get(),2),false).isEmpty(),"cog rejected");
                world.setBlockAndUpdate(lathe.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
            }
            if(ticks==210) CorvidTest.check(world,player,bin);
            if(ticks==218) {
                world.removeBlock(lathe.west(),false);
                check(port(world,lathe).getStackInSlot(0).getCount()==2 && !world.getBlockState(lathe).getValue(BlockStateProperties.LIT),"redstone pause");
            }
            if(ticks==380) {
                var out=port(world,lathe).extractItem(1,64,false);
                check(out.getCount()==2 && out.is(SinisterGears.COG.get()),"expected soul cog x2: "+out);
                int souls=((ReliquaryEntity)world.getBlockEntity(lathe.east())).souls();
                check(souls==24,"wrong SE "+souls);
                System.out.println("SG MACHINE PASS");
            }
            if(ticks==385) {
                var totem=new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety:totem_of_souls")));
                click(world,player,lathe.east(),totem);
                check(ITotem.currentSouls(totem)==24,"withdraw stored souls: "+totem.getTag());
                click(world,player,lathe.east(),totem);
                check(ITotem.currentSouls(totem)==0,"deposit souls");
                var l=port(world,lathe);
                check(!l.insertItem(0,new ItemStack(Items.OBSIDIAN),true).isEmpty(),"grim without upgrade");
                click(world,player,lathe,new ItemStack(SinisterGears.ESCAPEMENT.get()));
                check(l.insertItem(0,new ItemStack(Items.OBSIDIAN),false).isEmpty(),"grim after upgrade");
                System.out.println("SG TOTEM PASS");
            }
            if(ticks==416) {
                var l=port(world,lathe);
                var out=l.getStackInSlot(1);
                check(ForgeRegistries.ITEMS.getKey(out.getItem()).toString().equals("goety:crypt_stone"),"grim output "+out);
                check(l.insertItem(0,new ItemStack(Items.AMETHYST_SHARD),false).isEmpty(),"amethyst rejected");
            }
            if(ticks==462) {
                var l=port(world,lathe);
                check(l.getStackInSlot(0).is(Items.AMETHYST_SHARD),"output back pressure");
                check(((ReliquaryEntity)world.getBlockEntity(lathe.east())).souls()==22,"loss due to back pressure");
                l.extractItem(1,64,false);
            }
            if(ticks==505){
                check(((ReliquaryEntity)world.getBlockEntity(lathe.east())).souls()==18,"discount");
                check(ForgeRegistries.ITEMS.getKey(port(world,lathe).getStackInSlot(1).getItem()).toString().equals("goety:empty_focus"),"blank focus");
                System.out.println("SG UPGRADE AND BACKPRESSURE PASS");
            }
            if(ticks>=31 && court.step(world,player,base,ticks)) capture=true;
            if(Boolean.getBoolean("sg.packTest"))packAltars.tick(world,player,base,ticks);
            if(ticks>31)cannons.tick(world,base,ticks);
            if(ticks>31 && duplex.tick(world,player,base,ticks))capture=true;
        } catch(Throwable ex){errors.add(ticks+":"+ex);ex.printStackTrace();}
    }
}


