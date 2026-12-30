package dev.sgtest;

import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import dev.sinistergears.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.registries.ForgeRegistries;
import java.util.ArrayList;

/** Standalone integration suite. Run with -Dsg.integrationTest=true -Dsg.engineOnly=true.
 * Repeat with -Dsg.restoreTest=true and a copy of the test world named EngineRestore.
 * The probe is only present in the separate QA jar. */
final class EngineTest {
    private static final String CHECKPOINT="SGEngine";
    private BlockPos stage, low, high, lathe, control, empty, twin, inverse, heavy;
    private int slowTicks,fastTicks,hold,stored,bookTime,lastFrame;
    private volatile boolean albumDone;

    private static void require(boolean value,String what) {
        if (!value) throw new AssertionError(what);
    }
    private static void pass(String what) { System.out.println("SG ENGINE PASS "+what); }
    private static SoulEngineEntity engine(ServerLevel w,BlockPos at) {
        if (w.getBlockEntity(at) instanceof SoulEngineEntity e) return e;
        throw new AssertionError("engine missing at "+at+" got "+w.getBlockState(at));
    }
    private static int se(ServerLevel w,BlockPos at) {
        return ((ReliquaryEntity)w.getBlockEntity(at)).souls();
    }
    private static int credit(ServerLevel w,BlockPos at) {
        return engine(w,at).saveWithoutMetadata().getInt("SoulCredit");
    }
    private static int total(ServerLevel w,BlockPos at) {
        return se(w,at.east())*100+credit(w,at);
    }
    private static IItemHandler port(ServerLevel w,BlockPos at) {
        return w.getBlockEntity(at).getCapability(ForgeCapabilities.ITEM_HANDLER,Direction.UP)
                .orElseThrow(IllegalStateException::new);
    }
    private static void tank(ServerLevel w,BlockPos at,int amount) {
        w.setBlockAndUpdate(at,SinisterGears.RELIQUARY.get().defaultBlockState());
        var box=w.getBlockEntity(at);
        var data=box.saveWithoutMetadata();
        data.putInt("Souls",amount);
        box.load(data);
        box.setChanged();
    }
    private static BlockState shaft(Direction.Axis axis) {
        return AllBlocks.SHAFT.getDefaultState().setValue(BlockStateProperties.AXIS,axis);
    }
    private static void rig(ServerLevel w,BlockPos at,int amount) {
        w.setBlockAndUpdate(at,SinisterGears.ENGINE.get().defaultBlockState());
        tank(w,at.east(),amount);
        w.setBlockAndUpdate(at.above(),shaft(Direction.Axis.Y));
    }
    private static void click(ServerLevel w,ServerPlayer player,BlockPos at) {
        player.setItemInHand(InteractionHand.MAIN_HAND,ItemStack.EMPTY);
        require(w.getBlockState(at).use(w,player,InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(at),Direction.SOUTH,at,false)).consumesAction(),"empty hand shift");
    }
    private static void expectStatus(ServerLevel w,BlockPos at,String status) {
        var lines=new ArrayList<Component>();
        engine(w,at).addToGoggleTooltip(lines,false);
        require(lines.stream().anyMatch(x -> x.getContents() instanceof TranslatableContents t &&
                t.getKey().equals("hint.sinistergears.engine."+status)),status+" goggles "+lines);
    }
    private static void power(ServerLevel w,BlockPos at,int rpm) {
        var e=engine(w,at);
        require(e.getGeneratedSpeed()==rpm && e.getSpeed()==rpm,"rpm expected "+rpm+" "+e.saveWithoutMetadata());
        require(e.getBlockState().getValue(BlockStateProperties.LIT)==(rpm!=0),"flame at "+at);
        if (rpm==0) return;
        var shaft=(KineticBlockEntity)w.getBlockEntity(at.above());
        require(shaft.getSpeed()==rpm,"shaft "+shaft.getSpeed()+" expected "+rpm);
        require(e.hasNetwork()&&shaft.hasNetwork()&&shaft.getOrCreateNetwork()==e.getOrCreateNetwork(),"network split");
        var network=e.getOrCreateNetwork();
        require(network.calculateCapacity()==rpm*64f,"network capacity "+network.calculateCapacity());
        require(network.getActualCapacityOf(e)==rpm*64f,"contribution "+network.getActualCapacityOf(e));
    }
    private static void craft(ServerLevel w,ServerPlayer player) {
        var grid=new TransientCraftingContainer(new CraftingMenu(0,player.getInventory()),3,3);
        grid.setItem(1,new ItemStack(AllBlocks.SHAFT.get()));
        grid.setItem(3,new ItemStack(SinisterGears.COG.get()));
        grid.setItem(4,new ItemStack(Items.SOUL_LANTERN));
        grid.setItem(5,new ItemStack(SinisterGears.COG.get()));
        grid.setItem(6,new ItemStack(SinisterGears.SHEET.get()));
        grid.setItem(7,new ItemStack(SinisterGears.CASING.get()));
        grid.setItem(8,new ItemStack(SinisterGears.SHEET.get()));
        var recipe=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).orElseThrow();
        require(recipe.getId().equals(SinisterGears.id("soul_engine")) &&
            recipe.assemble(grid,w.registryAccess()).is(SinisterGears.ENGINE.get().asItem()),"crafting result");
        grid.setItem(4,ItemStack.EMPTY);
        require(!recipe.matches(grid,w),"lantern required");
        pass("crafting grid and ingredients");
    }
    private static void gallery(ServerLevel w,ServerPlayer player,BlockPos c) {
        w.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false,w.getServer());
        w.setDayTime(2100);
        for(int x=-6;x<=9;x++)for(int z=-11;z<=5;z++) {
            var tile=z==-2 || z==2 ? Blocks.POLISHED_BLACKSTONE : (x+z)%2==0?Blocks.POLISHED_DEEPSLATE:Blocks.DEEPSLATE_TILES;
            w.setBlockAndUpdate(c.offset(x,-1,z),tile.defaultBlockState());
        }
        for(int x=-5;x<=9;x++)for(int y=0;y<6;y++) {
            boolean column=x==-2||x==3||x==-5||x==6||x==9;
            var trim=y==0||y==4;
            var block = column ? (trim?Blocks.WAXED_CUT_COPPER:Blocks.POLISHED_BASALT)
                    : (y==0?Blocks.POLISHED_BLACKSTONE:y==4?Blocks.WAXED_CUT_COPPER:Blocks.DEEPSLATE_TILES);
            w.setBlockAndUpdate(c.offset(x,y,-3),block.defaultBlockState());
            if (column) w.setBlockAndUpdate(c.offset(x,y,-2),trim ?
                    AllBlocks.BRASS_BLOCK.getDefaultState():Blocks.POLISHED_BASALT.defaultBlockState());
        }
        for(int x:new int[]{-1,2}) {
            w.setBlockAndUpdate(c.offset(x,0,-2),SinisterGears.CASING.get().defaultBlockState());
            w.setBlockAndUpdate(c.offset(x,1,-2),Blocks.SOUL_LANTERN.defaultBlockState());
        }
        for(int x:new int[]{-3,4}) {
            w.setBlockAndUpdate(c.offset(x,0,1),SinisterGears.CASING.get().defaultBlockState());
            w.setBlockAndUpdate(c.offset(x,1,1),Blocks.LANTERN.defaultBlockState());
        }
        for(int z=-2; z<5; z++)for(int y=0; y<5; y++)
            w.setBlockAndUpdate(c.offset(6,y,z), (z%3==0?Blocks.POLISHED_BASALT:Blocks.DEEPSLATE_TILES).defaultBlockState());
        for(int x:new int[]{-1,2}) {
            w.setBlockAndUpdate(c.offset(x,3,-2),Blocks.CHAIN.defaultBlockState());
            w.setBlockAndUpdate(c.offset(x,4,-2),Blocks.WAXED_CUT_COPPER.defaultBlockState());
            w.setBlockAndUpdate(c.offset(x,2,-2),Blocks.LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING,true));
        }
        rig(w,c,48);
        w.setBlockAndUpdate(c.above(2),AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
        w.setBlockAndUpdate(c.west(),Blocks.LEVER.defaultBlockState().setValue(BlockStateProperties.ATTACH_FACE,
                net.minecraft.world.level.block.state.properties.AttachFace.FLOOR));
        player.teleportTo(w,c.getX()-.78,c.getY(),c.getZ()+3.54,-150.5f,4.8f);
        player.setYHeadRot(-150.5f);
    }
    private void prepare(ServerLevel w,ServerPlayer player) {
        player.setGameMode(GameType.CREATIVE);
        stage=player.blockPosition().atY(242);
        gallery(w,player,stage);
        craft(w,player);
        low=stage.offset(-5,0,-6);
        high=stage.offset(-2,0,-6);
        lathe=stage.offset(1,0,-6);
        control=stage.offset(5,0,-6);
        empty=stage.offset(-5,0,-10);
        twin=stage.offset(-1,0,-10);
        inverse=stage.offset(4,0,-10);
        for (var at:new BlockPos[]{low,high}) {
            rig(w,at,0);
            require(port(w,at.east()).insertItem(0,new ItemStack(SinisterGears.FUEL.get()),false).isEmpty(),"briquette rejected");
        }
        click(w,player,high);
        w.setBlockAndUpdate(lathe,SinisterGears.ENGINE.get().defaultBlockState());
        w.setBlockAndUpdate(lathe.above(),SinisterGears.LATHE.get().defaultBlockState());
        tank(w,lathe.east(),12);
        tank(w,lathe.east().above(),12);
        require(port(w,lathe.above()).insertItem(0,new ItemStack(Items.IRON_INGOT),false).isEmpty(),"iron rejected");
        rig(w,control,12);
        w.setBlockAndUpdate(control.above(),shaft(Direction.Axis.X));
        w.setBlockAndUpdate(empty,SinisterGears.ENGINE.get().defaultBlockState());
        w.setBlockAndUpdate(empty.above(),shaft(Direction.Axis.Y));
        tank(w,empty.below(),4);
        rig(w,twin,1);
        w.setBlockAndUpdate(twin.east(2),SinisterGears.ENGINE.get().defaultBlockState());
        w.setBlockAndUpdate(twin.east(2).above(),shaft(Direction.Axis.Y));
        w.setBlockAndUpdate(inverse,SinisterGears.ENGINE.get().defaultBlockState());
        tank(w,inverse.east(),0);
        w.setBlockAndUpdate(inverse.above(),AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(BlockStateProperties.FACING,Direction.DOWN));
        ((com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity)w.getBlockEntity(inverse.above())).generatedSpeed.setValue(16);
    }
    private void save(ServerLevel w,ServerPlayer player) {
        var tag=player.getPersistentData();
        tag.putLong(CHECKPOINT,control.asLong());
        tag.putInt(CHECKPOINT+"Credit",credit(w,control));
        tag.putInt(CHECKPOINT+"Souls",se(w,control.east()));
        tag.putLong(CHECKPOINT+"Live",stage.asLong());
        tag.putInt(CHECKPOINT+"LiveTotal",total(w,stage));
        tag.putLong(CHECKPOINT+"Time",w.getGameTime());
        player.getServer().saveEverything(false,true,false);
        pass("save checkpoint low="+slowTicks+" high="+fastTicks+" credit="+credit(w,control)+" SE="+se(w,control.east()));
    }

    // A real 17-cog, 17-lathe stress rig. Alternate cog directions, and join
    // the second engine four cogs away so both sources turn the same way.
    private void stressRig(ServerLevel w,int t) {
        if(t==370) {
            heavy=stage.offset(-7,0,-14);
            w.setBlockAndUpdate(heavy,SinisterGears.ENGINE.get().defaultBlockState());
            tank(w,heavy.south(),24);
            for(int i=0;i<17;i++) {
                var axis=heavy.east(i).above();
                w.setBlockAndUpdate(axis,AllBlocks.COGWHEEL.getDefaultState().setValue(BlockStateProperties.AXIS,Direction.Axis.Y));
                if(i<16) w.setBlockAndUpdate(axis.above(),SinisterGears.LATHE.get().defaultBlockState());
            }
        }
        var e=engine(w,heavy);
        var second=heavy.east(4);
        var last=heavy.east(16).above(2);
        if(t==395) {
            power(w,heavy,32);
            require(e.getOrCreateNetwork().calculateStress()==2048,"16 lathes "+e.getOrCreateNetwork().calculateStress());
            w.setBlockAndUpdate(last,SinisterGears.LATHE.get().defaultBlockState());
        }
        if(t==405) {
            require(e.isOverStressed()&&e.getSpeed()==0,"17th lathe did not stall the drive");
            hold=credit(w,heavy);
        }
        if(t==435) {
            require(e.isOverStressed() && credit(w,heavy)==hold,"physical overload consumed charge");
            pass("16 working lathe loads at 2048 SU, lathe 17 stalled the line without consuming charge");
            w.setBlockAndUpdate(second,SinisterGears.ENGINE.get().defaultBlockState());
            tank(w,second.south(),24);
        }
        if(t==470) {
            var net=e.getOrCreateNetwork();
            var aux=engine(w,second);
            require(e.getSpeed()==32 && aux.getSpeed()==32 && net.calculateCapacity()==4096 && net.calculateStress()==2176,
                "two sources "+e.getSpeed()+"/"+aux.getSpeed()+" cap="+net.calculateCapacity()+" load="+net.calculateStress());
            pass("two engines on one shaft network contributed 4096 SU at 32 RPM and recovered all 17 lathes");
            w.setBlockAndUpdate(second.north(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        if(t==488) {
            require(e.isOverStressed() && engine(w,second).getGeneratedSpeed()==0,"braked generator left capacity");
            w.removeBlock(last,false);
        }
        if(t==510) {
            power(w,heavy,32);
            expectStatus(w,second,"paused");
            pass("braking the helper subtracted its capacity, removing one lathe restored the line");
        }
    }

    private boolean restore(ServerLevel w,ServerPlayer player,int t) {
        if (t==30) {
            var tag=player.getPersistentData();
            require(tag.contains(CHECKPOINT),"no test checkpoint");
            control=BlockPos.of(tag.getLong(CHECKPOINT));
            stage=BlockPos.of(tag.getLong(CHECKPOINT+"Live"));
            power(w,control,0);
            expectStatus(w,control,"paused");
            require(credit(w,control)==tag.getInt(CHECKPOINT+"Credit") && se(w,control.east())==tag.getInt(CHECKPOINT+"Souls"),
                "paid reserve changed across restart "+engine(w,control).saveWithoutMetadata());
            require(engine(w,control).saveWithoutMetadata().getBoolean("Boosted"),"lost selected gear");
            power(w,stage,32);
            int consumed=tag.getInt(CHECKPOINT+"LiveTotal")-total(w,stage);
            long elapsed=w.getGameTime()-tag.getLong(CHECKPOINT+"Time");
            require(consumed>0 && consumed<=elapsed+1,"active motor withdrew twice "+consumed+" in "+elapsed+" ticks");
            pass("relaunch both loaded, live engine spent "+consumed+" units in "+elapsed+" ticks");
            stored=total(w,control);
            w.removeBlock(control.west(),false);
        }
        if (t==65) {
            power(w,control,64);
            require(stored-total(w,control)==70,"unexpected debit after restart "+(stored-total(w,control)));
            pass("resumed at 64 RPM 4096 SU for 35 ticks, no lost charge");
            return true;
        }
        return false;
    }

    boolean step(ServerLevel w,ServerPlayer player,int t,boolean reload) {
        if (reload) return restore(w,player,t);
        if(t==15) prepare(w,player);
        if(t<=15) return false;
        if(engine(w,low).getGeneratedSpeed()!=0) slowTicks++;
        if(engine(w,high).getGeneratedSpeed()!=0) fastTicks++;
        if(t==26) {
            power(w,control,0);
            expectStatus(w,control,"disconnected");
            require(total(w,control)==1200 && se(w,control.east())==12,"horizontal shaft took SE");
            power(w,empty,0);
            expectStatus(w,empty,"missing");
            require(se(w,empty.below())==4,"took fuel through bottom");
            tank(w,empty.west(),0);
            w.removeBlock(control.above(),false);
            w.setBlockAndUpdate(control.above(),shaft(Direction.Axis.Y));
            tank(w,inverse.east(),10);
            pass("vertical intake and sideways shaft refused");
        }
        if(t==36) {
            power(w,control,32);
            expectStatus(w,control,"running");
            expectStatus(w,empty,"empty");
            require(total(w,control)==1190,"initial 10 ticks "+total(w,control));
            power(w,lathe,32);
            float stress=engine(w,lathe).getOrCreateNetwork().calculateStress();
            require(stress==128,"load should be 128 SU, got "+stress);
            pass("32 RPM 2048 SU, lathe draws 128 SU");
            stored=total(w,control);
            w.setBlockAndUpdate(control.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        if(t==50) {
            power(w,control,0);
            expectStatus(w,control,"paused");
            require(total(w,control)==stored,"redstone leaked fuel");
            w.removeBlock(control.west(),false);
            click(w,player,control);
            pass("redstone brake preserved "+credit(w,control)+" units");
            var motor=engine(w,inverse);
            require(motor.getGeneratedSpeed()==0 && motor.getTheoreticalSpeed()<0 && se(w,inverse.east())==10,"reverse drive "+motor.saveWithoutMetadata());
            expectStatus(w,inverse,"reverse");
            pass("reverse input, engine intact and no SE drawn");
        }
        if(t==60) {
            power(w,control,64);
            require(stored-total(w,control)==20,"high gear drain "+(stored-total(w,control)));
            stored=total(w,control);
            w.removeBlock(control.above(),false);
            pass("empty-hand upshift to 64 RPM 4096 SU");
        }
        if(t==79) {
            power(w,control,0);
            expectStatus(w,control,"disconnected");
            require(stored==total(w,control),"disconnected leak");
            w.setBlockAndUpdate(control.above(),shaft(Direction.Axis.Y));
            pass("disconnected shaft, charge unchanged");
        }
        if(t==90) {
            power(w,control,64);
            power(w,low,32);power(w,high,64);
            require(se(w,low.east())==11 && se(w,high.east())==11,"briquette conversion");
            var net=engine(w,control).getOrCreateNetwork();
            net.updateStressFor((KineticBlockEntity)w.getBlockEntity(control.above()),96);
            net.updateStress();
            require(engine(w,control).isOverStressed(),"failed to apply load");
            hold=total(w,control);
        }
        if(t==113) {
            require(credit(w,twin)+credit(w,twin.east(2))==2 && se(w,twin.east())==0,"double draw from single box");
            require((engine(w,twin).getGeneratedSpeed()!=0) != (engine(w,twin.east(2)).getGeneratedSpeed()!=0),"last SE split");
        }
        if(t==120) {
            power(w,twin,0);power(w,twin.east(2),0);
            pass("two engines sharing 1 SE, only one ignited for exactly 100 ticks");
            expectStatus(w,control,"overloaded");
            require(engine(w,control).isOverStressed() && engine(w,control).getSpeed()==0 && total(w,control)==hold,
                    "overload drained charge "+hold+" to "+total(w,control));
            var net=engine(w,control).getOrCreateNetwork();
            net.updateStressFor((KineticBlockEntity)w.getBlockEntity(control.above()),0);
            net.updateStress();
        }
        if(t==134) {
            power(w,control,64);
            require(hold-total(w,control)==28,"restart after overload "+(hold-total(w,control)));
            var out=port(w,lathe.above()).getStackInSlot(1);
            require(out.is(ForgeRegistries.ITEMS.getValue(new ResourceLocation("goety:cursed_ingot"))) && out.getCount()==1,"lathe result "+out);
            require(se(w,lathe.east().above())==6 && total(w,lathe)==1081,"lathe tank "+se(w,lathe.east().above())+" power tank "+total(w,lathe));
            pass("overload recovered, twin reservoirs made a cursed ingot for 6 SE plus 119 motor ticks");
            w.setBlockAndUpdate(control.west(),Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        if(t==180) {
            power(w,control,0);
            require(credit(w,control)>0,"no reserve to save");
            tank(w,empty.north(),1);
            tank(w,empty.south(),2);
        }
        if(t==230) {
            power(w,empty,32);
            require(se(w,empty.north())+se(w,empty.south())==2,"multiple tanks were debited");
            click(w,player,empty);
            var readout=new ArrayList<Component>();
            engine(w,empty).addToGoggleTooltip(readout,false);
            require(readout.stream().anyMatch(x -> x.getContents() instanceof TranslatableContents key &&
                key.getKey().equals("hint.sinistergears.engine.reserve") && java.util.Arrays.equals(key.getArgs(),new Object[]{3,2})),
                "goggle count and fuel "+readout);
            pass("goggles detected three horizontal tanks with 2 SE left");
            w.setBlockAndUpdate(stage.offset(-1,0,2),Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState());
            player.teleportTo(w,stage.getX()-.40,stage.getY()+.5,stage.getZ()+2.62,-147.5f,29.8f);
            player.setYHeadRot(-147.5f);
        }
        if(t==280) {
            power(w,empty,64);
            require(se(w,empty.north())+se(w,empty.south())==1 && credit(w,empty)==50,"unexpected shift loss");
            pass("alternate horizontal fuel sources, low/high sharing paid reserve");
        }
        if(t==360) {
            power(w,empty,0);
            require(se(w,empty.north())+se(w,empty.south())==0 && credit(w,empty)==0,"wrong depletion");
        }
        if(t>=370 && t<=510) stressRig(w,t);
        if(t==690) {
            power(w,high,0);power(w,low,32);
            require(fastTicks==600 && total(w,high)==0,"high duration "+fastTicks);
            pass("1 briquette = 12 SE = 600 ticks at 64 RPM");
        }
        if(t==730) {
            player.teleportTo(w,stage.getX()-.90,stage.getY(),stage.getZ()+3.99,-152.4f,3.8f);
            player.setYHeadRot(-152.4f);
            w.removeBlock(stage.offset(-1,0,2),false);
        }
        if(t==830) {
            w.removeBlock(stage.above(2),false);
            w.removeBlock(stage.above(),false);
            w.setBlockAndUpdate(stage.above(),SinisterGears.LATHE.get().defaultBlockState());
            tank(w,stage.east().above(),96);
            require(port(w,stage.above()).insertItem(0,new ItemStack(Items.IRON_INGOT,10),false).isEmpty(),"film iron");
            player.teleportTo(w,stage.getX()-.54,stage.getY(),stage.getZ()+3.32,-154f,10.4f);
            player.setYHeadRot(-154f);
        }
        if(t==980) {
            power(w,stage,32);
            require(port(w,stage.above()).getStackInSlot(1).getCount()>=2,"shaft to lathe hot-swap");
            pass("live swap from a shaft to a direct-mounted Lathe");
        }
        if(t==1295) {
            power(w,low,0);
            require(slowTicks==1200 && total(w,low)==0,"low duration "+slowTicks);
            pass("1 briquette = 12 SE = 1200 ticks at 32 RPM");
        }
        if(t>=1310 && albumDone) {
            save(w,player);
            return true;
        }
        require(t<1850,"client screenshots timed out");
        return false;
    }

    private void shot(Minecraft mc,String id) {
        Screenshot.grab(mc.gameDirectory,mc.getMainRenderTarget(),msg->System.out.println("SG engine_frame "+id+" "+msg));
    }
    void client(Minecraft mc,int t) {
        if(albumDone)return;
        mc.options.hideGui=true;
        if(t<140 && mc.options.fov().get()!=55) mc.options.fov().set(55);
        if(t>=755 && t<=815 && t!=lastFrame) {
            lastFrame=t;
            shot(mc,"drive_"+(t-755));
        }
        if(t>=268 && t<=324 && t!=lastFrame) {
            lastFrame=t;
            shot(mc,"detail_"+(t-268));
        }
        if(t>=876 && t<=940 && t!=lastFrame) {
            lastFrame=t;
            shot(mc,"lathe_"+(t-876));
        }
        if(t<405) return;
        int n=bookTime++;
        if(n<144) {
            int page=n/36, step=n%36;
            if(step==0) {
                var demo=net.createmod.ponder.foundation.ui.PonderUI.of(SinisterGears.id("soul_engine"));
                mc.setScreen(demo);
                demo.seekToTime(new int[]{40,131,232,330}[page]);
            }
            if(step==15)shot(mc,"ponder_"+page);
            if(step==32)mc.setScreen(null);
        }
        if(n>=148 && n<247) {
            int page=(n-148)/33,step=(n-148)%33;
            if(step==0) vazkii.patchouli.api.PatchouliAPI.get().openBookEntry(
                    SinisterGears.id("shift_ledger"),SinisterGears.id("foundry/engine"),2*page);
            if(step==21) {
                require(mc.screen instanceof vazkii.patchouli.client.book.gui.GuiBookEntry p &&
                        p.getEntry().getId().equals(SinisterGears.id("foundry/engine")),"engine manual");
                shot(mc,"guide_"+page);
            }
            if(step==30)mc.setScreen(null);
        }
        if(n>=249 && t>=965) { albumDone=true;pass("client captured engine, four Ponder steps and six guide pages"); }
    }
}
