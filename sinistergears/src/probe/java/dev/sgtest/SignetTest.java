package dev.sgtest;

import com.Polarice3.Goety.api.items.magic.ITotem;
import com.Polarice3.Goety.api.items.magic.IWand;
import com.Polarice3.Goety.common.events.spell.ChangeSoulEnergyEvent;
import com.Polarice3.Goety.common.items.ModItems;
import com.Polarice3.Goety.common.items.magic.MagicFocus;
import com.Polarice3.Goety.utils.FocusReservation;
import com.Polarice3.Goety.utils.SEHelper;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import dev.sinistergears.FocusItems;
import dev.sinistergears.Gambit;
import dev.sinistergears.RoyalOrder;
import dev.sinistergears.RoyalGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;

import static dev.sgtest.SepulchreTest.check;

/** The standing order uses a real client and survival wand. The crouch
 * geometry and the two other focus completions run separately on the server.
 * With sg.crypt and sg.signet, pass sg.wand=true to run all three on the Tesla Staff.
 * sg.turbine=true skips previously verified recipes and includes all six gear foci.
 * sg.wandLine=true runs just the machine upgrade. sg.keepWand=true adds a named enchanted input
 * with a physically socketed focus during that isolated line test. */
final class SignetTest {
    private static final boolean GEARED=Boolean.getBoolean("sg.wand");
    private static final boolean TURBINE=GEARED && Boolean.getBoolean("sg.turbine");
    private static final boolean LINE_ONLY=GEARED && Boolean.getBoolean("sg.wandLine");
    private static final boolean KEEP_WAND=Boolean.getBoolean("sg.keepWand");
    private static final BlockPos DEPLOYER_POS=new BlockPos(4,233,6);
    private static final boolean STUDY=GEARED && !TURBINE && Boolean.getBoolean("sg.wandPhoto");
    private static final String WAND_NAME=GEARED?"Tesla Staff":"dark wand";
    private static final InteractionHand HAND=InteractionHand.MAIN_HAND;
    private static final Vec3 ORIGIN=new Vec3(.5,231,.5);
    private static final Vec3 VANTAGE=ORIGIN.add(0,0,10);
    private static final AABB ROOM=new AABB(ORIGIN,ORIGIN).inflate(52);
    private static final int BANK=160, COST=40, DURATION=20, COOLDOWN=500;
    private final List<Integer> losses=new ArrayList<>();
    private final List<Integer> expectedCharges=new ArrayList<>(List.of(COST));
    private volatile Throwable failure;
    private volatile boolean equipped,started,cast,saved;
    private int frames,useTicks;
    private long impactStart;
    private Mob center,target,diagonal,attacker;
    private dev.sinistergears.CourtServant unit;
    private volatile int mode;
    private int mcTicks;
    private long mark;
    private RoyalOrder order;

    private static Item item(String id){
        var result=ForgeRegistries.ITEMS.getValue(new ResourceLocation(id));
        if(result==null)throw new AssertionError("unregistered ingredient "+id);
        return result;
    }

    private static Item wandItem(){
        return GEARED?FocusItems.ESCAPEMENT_WAND.get():ModItems.DARK_WAND.get();
    }

    private static void placeDeployer(ServerLevel w,ServerPlayer p){
        var block=AllBlocks.DEPLOYER.get();
        var state=block.defaultBlockState().setValue(BlockStateProperties.FACING,Direction.DOWN);
        check(w.isEmptyBlock(DEPLOYER_POS) && w.setBlockAndUpdate(DEPLOYER_POS,state),"placed Create deployer");
        block.setPlacedBy(w,DEPLOYER_POS,state,p,new ItemStack(block));
    }

    // Let Create select the recipe and run its actual belt activation, including held-item
    // consumption. Only the transport between operations is supplied by the test.
    private static ItemStack deploy(DeployerBlockEntity machine,ItemStack input,Item part,Item wrong,int step){
        var hand=machine.getPlayer();
        hand.setItemInHand(HAND,new ItemStack(wrong));
        check(machine.getRecipe(input.copy())==null,"wand step "+step+" rejects "+wrong);
        hand.setItemInHand(HAND,new ItemStack(part));
        var recipe=machine.getRecipe(input);
        if(recipe==null)throw new AssertionError("wand step "+step+" missing recipe for "+input+" + "+part);
        var carried=new TransportedItemStack(input);
        var outputs=new ArrayList<TransportedItemStack>();
        var handler=new TransportedItemStackHandlerBehaviour(machine,(distance,process)->
                outputs.addAll(process.apply(carried).getOutputs()));
        BeltDeployerCallbacks.activate(carried,handler,machine,recipe);
        check(hand.getMainHandItem().isEmpty() && outputs.size()==1 && outputs.get(0).stack.getCount()==1,
                "wand step "+step+" consumed "+part+" and yielded one "+(outputs.isEmpty()?"nothing":outputs.get(0).stack));
        // A conveyor may unload between stations. Preserve only data that survives a save.
        return ItemStack.of(outputs.get(0).stack.save(new CompoundTag()));
    }

    private static ItemStack craftWand(ServerLevel w,ServerPlayer p){
        if(!GEARED || TURBINE)return new ItemStack(wandItem());
        var grid=new TransientCraftingContainer(new CraftingMenu(0,p.getInventory()),3,3);
        for(int slot:new int[]{0,2})grid.setItem(slot,new ItemStack(item("create:brass_sheet")));
        grid.setItem(1,new ItemStack(item("sinistergears:dusk_escapement")));
        for(int slot:new int[]{3,5})grid.setItem(slot,new ItemStack(item("sinistergears:soul_cog")));
        grid.setItem(4,new ItemStack(item("create:precision_mechanism")));
        grid.setItem(7,new ItemStack(item("goety:dark_ingot")));
        check(w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).isEmpty(),
                "retired seven-part crafting-table recipe no longer matches");
        var machine=(DeployerBlockEntity)w.getBlockEntity(DEPLOYER_POS);
        check(machine!=null && machine.getPlayer()!=null,"deployer initialized in server world");
        try{
            var cog=item("sinistergears:soul_cog");
            var sheet=item("create:brass_sheet");
            var parts=List.of(item("create:precision_mechanism"),cog,cog,sheet,sheet,item("sinistergears:dusk_escapement"));
            var original=new ItemStack(ModItems.DARK_WAND.get());
            var socketed=new ItemStack(FocusItems.REGENT_FOCUS.get());
            if(KEEP_WAND){
                original.setHoverName(Component.literal("钟楼里的风"));
                original.enchant(Enchantments.UNBREAKING,2);
                if(LINE_ONLY){
                    socketed.setHoverName(Component.literal("第六拍"));
                    check(IWand.getItemHandler(original).insertItem(0,socketed.copy(),false).isEmpty()
                            && ItemStack.matches(IWand.getFocus(original),socketed),
                            "dark wand has a named Royal Order focus in its own Goety slot");
                }
            }
            ItemStack result=original.copy();
            for(int i=0;i<parts.size();i++){
                result=deploy(machine,result,parts.get(i),parts.get((i+2)%parts.size()),i+1);
                var sequence=result.getTagElement("SequencedAssembly");
                if(i+1<parts.size()){
                    check(result.is(item("sinistergears:incomplete_wand")) && sequence!=null
                            && sequence.getInt("Step")==i+1,"incomplete wand saved at step "+(i+1));
                }else{
                    check(result.is(wandItem()) && result.getItem() instanceof IWand && sequence==null,
                            "one six-step pass yields the finished Goety wand with no assembly tag");
                }
            }
            if(KEEP_WAND){
                check(result.hasCustomHoverName() && result.getHoverName().equals(original.getHoverName()),
                        "deployer upgrade retains the original wand name");
                check(result.isEnchanted() && result.getEnchantmentTags().equals(original.getEnchantmentTags()),
                        "deployer upgrade retains the original wand enchantments");
                if(LINE_ONLY){
                    check(ItemStack.matches(IWand.getItemHandler(result).getStackInSlot(0),socketed)
                            && ItemStack.matches(IWand.getFocus(result),socketed)
                            && ((IWand)result.getItem()).getSpell(result)==((MagicFocus)socketed.getItem()).getSpell(),
                            "upgraded wand preserves the named socketed focus and resolves its spell");
                }
            }
            return result;
        }finally{
            w.removeBlock(DEPLOYER_POS,false);
        }
    }

    private static ItemStack craft(ServerLevel w,ServerPlayer p,String id,String first,String second,
                                   int cost,int duration,int cooldown){
        var focus=item("sinistergears:"+id);
        var grid=new TransientCraftingContainer(new CraftingMenu(0,p.getInventory()),3,3);
        grid.setItem(0,new ItemStack(item(first)));
        grid.setItem(2,p.getMainHandItem().copy());
        grid.setItem(6,new ItemStack(item("goety:empty_focus")));
        grid.setItem(8,new ItemStack(item(second)));
        var recipe=w.getRecipeManager().getRecipeFor(RecipeType.CRAFTING,grid,w).orElseThrow();
        var result=recipe.assemble(grid,w.registryAccess());
        check(recipe instanceof ShapelessRecipe && recipe.getIngredients().size()==4 && result.getCount()==1
                && result.is(focus),"four-item shapeless crafting yields one "+id);
        grid.setItem(2,ItemStack.EMPTY);
        check(!recipe.matches(grid,w),"recipe requires the mark");
        check(focus instanceof MagicFocus && result.is(TagKey.create(Registries.ITEM,new ResourceLocation("goety","focuses"))),
                "crafted Goety MagicFocus with goety:focuses tag");
        var spell=((MagicFocus)focus).getSpell();
        check(spell.defaultSoulCost()==cost && spell.defaultCastDuration()==duration
                && spell.defaultSpellCooldown()==cooldown,id+" defaults "+cost+" SE, "+duration+" tick cast, "+cooldown+" tick cooldown");
        return result;
    }

    private static Mob witness(ServerLevel w,int x,int z){
        var mob=EntityType.CREEPER.create(w);
        mob.moveTo(ORIGIN.add(x,0,z));
        mob.setNoAi(true);
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(100);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        mob.setHealth(100);
        check(w.addFreshEntity(mob),"staged "+(x==0?"center":z==0?"rank":"diagonal")+" witness on plain stone");
        return mob;
    }

    private void equip(ServerLevel w,ServerPlayer p){
        var mark=Gambit.SIGNET.get();
        p.setItemInHand(HAND,new ItemStack(mark));
        if(!TURBINE){
            check(mark==item("sinistergears:regent_signet") && !(mark instanceof MagicFocus),
                    "existing mark id retained as an ingredient");
            check(!p.gameMode.useItem(p,w,p.getMainHandItem(),HAND).consumesAction() && !p.isUsingItem()
                    && !p.getCooldowns().isOnCooldown(mark) && w.getEntitiesOfClass(RoyalOrder.class,ROOM).isEmpty(),
                    "using the mark alone does nothing");
        }
        var crystal=TURBINE?new ItemStack(FocusItems.REGENT_FOCUS.get()):
                craft(w,p,"regent_focus","create:precision_mechanism","sinistergears:soul_cog",COST,DURATION,COOLDOWN);
        var castle=TURBINE?new ItemStack(FocusItems.CASTLE_FOCUS.get()):
                craft(w,p,"castle_focus","create:brass_hand","minecraft:blaze_rod",16,10,160);
        var guard=TURBINE?new ItemStack(FocusItems.GUARD_FOCUS.get()):
                craft(w,p,"guard_focus","create:brass_sheet","sinistergears:tin_heart",30,15,600);
        var wand=craftWand(w,p);
        var totem=new ItemStack(ModItems.TOTEM_OF_SOULS.get());
        ITotem.setSoulsAmount(totem,BANK);
        p.setItemInHand(InteractionHand.OFF_HAND,totem);
        p.setItemInHand(HAND,wand);
        p.getInventory().setItem(1,new ItemStack(Gambit.SIGNET.get()));
        p.getInventory().setItem(2,crystal);
        p.getInventory().setItem(3,castle);
        p.getInventory().setItem(4,guard);
        if(TURBINE){
            p.getInventory().setItem(5,new ItemStack(FocusItems.CORVID_FOCUS.get()));
            p.getInventory().setItem(6,new ItemStack(FocusItems.FLYWHEEL_FOCUS.get()));
            p.getInventory().setItem(7,new ItemStack(FocusItems.POLARITY_FOCUS.get()));
            TurbineTest.types(w,wand);
        }
        FocusReservation.toggle(p,FocusReservation.Source.INVENTORY,2);
        check(IWand.resolveFocus(wand,p).is(crystal.getItem())
                && ((IWand)wand.getItem()).getSpell(wand)==((MagicFocus)crystal.getItem()).getSpell(),
                WAND_NAME+" resolves the selected focus from the hotbar");
        check(SEHelper.getSoulAmountInt(p)==BANK,"offhand soul totem supplies "+BANK+" SE");
        p.inventoryMenu.broadcastChanges();
        center=witness(w,0,0);
        target=witness(w,3,0);
        diagonal=witness(w,3,3);
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,ChangeSoulEnergyEvent.Loss.class,e->{
            if(e.getEntity()==p)losses.add(e.getSoulChange());
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingEntityUseItemEvent.Start.class,e->{
            if(e.getEntity()==p && e.getItem().is(wandItem()) && !cast){
                useTicks=0;
                System.out.println("SG SIGNET server wand charge "+e.getDuration());
            }
        });
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST,false,LivingEntityUseItemEvent.Tick.class,e->{
            if(e.getEntity()==p && e.getItem().is(wandItem()) && !cast)useTicks++;
        });
        equipped=true;
    }

    private volatile String orderPhoto;
    private boolean chargePhoto;
    private void photo(Minecraft mc,String file){
        Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),
                message->System.out.println("SG CRYPT PHOTO "+file));
    }

    void client(Minecraft mc){
        if(!equipped || failure!=null || mc.level==null || mc.player==null || mc.gameMode==null)return;
        try{
            if(orderPhoto!=null){
                String file=orderPhoto;
                orderPhoto=null;
                photo(mc,file);
            }
            if(mode!=0){
                mc.options.keyShift.setDown(false);
                mc.options.keyUse.setDown(false);
                if(mode==6) {
                    if(++mcTicks==1) {
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                        mc.player.setXRot(-9);
                        mc.options.hideGui=true;
                    }
                    if(mcTicks==21)photo(mc,"wand-guard-front.png");
                    if(mcTicks==24){mc.player.setYRot(230);mc.player.setYHeadRot(230);}
                    if(mcTicks==30)photo(mc,"wand-guard-angle.png");
                    if(mcTicks==34){
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                        mc.player.setXRot(10);
                    }
                    if(mcTicks==49)photo(mc,"wand-guard.png");
                }
                if(mode==4){
                    if(++mcTicks==3){
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
                        mc.player.setXRot(12);
                    }else if(mcTicks==16){
                        photo(mc,GEARED?"wand-guard.png":"royal-guard.png");
                    }else if(GEARED && mcTicks==18){
                        mc.options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_FRONT);
                        mc.player.setXRot(-12);
                    }else if(GEARED && mcTicks==24){
                        photo(mc,"wand-guard-front.png");
                    }
                }
                return;
            }
            if(started){
                if(!cast){
                    mc.player.setYRot(180);
                    mc.player.setYHeadRot(180);
                    mc.player.setXRot(2);
                    if(GEARED && !chargePhoto && mc.player.isUsingItem() && mc.player.getTicksUsingItem()>=12){
                        chargePhoto=true;
                        photo(mc,"wand-charge.png");
                    }
                }
                mc.options.keyUse.setDown(!cast);
                return;
            }
            var p=mc.player;
            if(!p.getMainHandItem().is(wandItem()) || !p.getInventory().getItem(1).is(Gambit.SIGNET.get())
                    || !p.getInventory().getItem(2).is(FocusItems.REGENT_FOCUS.get()) || SEHelper.getSoulAmountInt(p)!=BANK
                    || !p.getInventory().getItem(3).is(item("sinistergears:castle_focus"))
                    || !p.getInventory().getItem(4).is(item("sinistergears:guard_focus"))
                    || !IWand.resolveFocus(p.getMainHandItem(),p).is(FocusItems.REGENT_FOCUS.get()))return;
            if(frames==0){
                if(mc.screen!=null)return;
                mc.options.hideGui=false;
                for(int slot=GEARED?0:1;slot<=(TURBINE?7:4);slot++){
                    var stack=p.getInventory().getItem(slot);
                    var lines=stack.getTooltipLines(p,TooltipFlag.NORMAL).stream().map(line->line.getString()).toList();
                    System.out.println("SG SIGNET TOOLTIP "+stack.getDescriptionId()+" "+lines);
                    check(!lines.isEmpty() && lines.stream().noneMatch(s->s.contains(".sinistergears.")),
                            "localized "+stack.getDescriptionId());
                }
                if(TURBINE){
                    TurbineTest.tooltips(p);
                    // Hover the slots within this screen without moving the system cursor.
                    mc.setScreen(new InventoryScreen(p){
                        @Override public void render(net.minecraft.client.gui.GuiGraphics graphics,int x,int y,float partial){
                            super.render(graphics,leftPos+(frames<14?15:51),topPos+150,partial);
                        }
                    });
                }else mc.setScreen(new InventoryScreen(p));
            }
            if(++frames==10 && mc.screen instanceof InventoryScreen){
                String file=TURBINE?"tesla-tooltip.png":GEARED?"wand-inventory.png":"edict-inventory.png";
                Screenshot.grab(mc.gameDirectory,file,mc.getMainRenderTarget(),message->{
                    saved=new java.io.File(mc.gameDirectory,"screenshots/"+file).isFile();
                    System.out.println(saved?"SG CRYPT PHOTO "+file:"SG SIGNET screenshot failed "+message.getString());
                });
            }
            if(TURBINE && frames==19 && mc.screen instanceof InventoryScreen)photo(mc,"gear-focus.png");
            if(frames==(TURBINE?23:14) && mc.screen instanceof InventoryScreen)mc.screen.onClose();
            if(frames>=(TURBINE?29:20) && mc.screen==null && p.onGround() && !p.isShiftKeyDown()){
                p.setYRot(180);
                p.setYHeadRot(180);
                p.setXRot(2);
                started=true;
                mc.options.keyUse.setDown(true);
                // The client may return PASS before the server starts charging.
                mc.gameMode.useItem(p,HAND);
            }
        }catch(Throwable problem){
            mc.options.keyUse.setDown(false);
            failure=problem;
        }
    }

    private static void cooldown(ServerPlayer p,Item focus,int length){
        var entries=new ListTag();
        SEHelper.getFocusCoolDown(p).save(entries);
        boolean found=false;
        for(int i=0;i<entries.size();i++){
            var entry=entries.getCompound(i);
            if(entry.getInt("Item")==Item.getId(focus) && entry.getInt("TotalTime")==length
                    && entry.getInt("Time")>=length-1)found=true;
        }
        check(found && SEHelper.isOnCooldown(p,new ItemStack(focus)),
                "Goety cooldown for "+focus+" is "+length+" ticks "+entries);
    }

    boolean step(ServerLevel w,ServerPlayer p,int tick){
        if(failure!=null)throw new AssertionError("client: "+failure,failure);
        if(tick>(GEARED?900:560))throw new AssertionError("focus timeout mode="+mode+" equipped="+equipped+" started="+started+
                " useTicks="+useTicks+" SE="+SEHelper.getSoulAmountInt(p)+" losses="+losses);
        if(tick==85){
            w.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false,w.getServer());
            w.setDayTime(30000);
            w.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false,w.getServer());
            p.setGameMode(GameType.SURVIVAL);
            for(var pos:BlockPos.betweenClosed(-49,230,-13,13,230,14))
                w.setBlock(pos,Blocks.POLISHED_BLACKSTONE.defaultBlockState(),2);
            p.teleportTo(w,VANTAGE.x,VANTAGE.y,VANTAGE.z,180,2);
            p.setDeltaMovement(Vec3.ZERO);
            p.fallDistance=0;
            p.getInventory().selected=0;
            if(GEARED && !TURBINE)placeDeployer(w,p);
        }
        if(TURBINE && Boolean.getBoolean("sg.turbineWorkshop")){
            if(tick<105 || !p.onGround())return false;
            p.teleportTo(w,ORIGIN.x,ORIGIN.y,ORIGIN.z,0,0);
            p.setDeltaMovement(Vec3.ZERO);
            TurbineTest.workshop(w,p);
            return true;
        }
        if(LINE_ONLY){
            if(tick<100)return false;
            craftWand(w,p);
            return true;
        }
        if(!equipped){
            if(tick>=105 && p.onGround())equip(w,p);
            return false;
        }
        var orders=w.getEntitiesOfClass(RoyalOrder.class,ROOM);
        if(!cast){
            if(orders.isEmpty())return false;
            order=orders.get(0);
            cast=true;
            impactStart=w.getGameTime();
            check(orders.size()==1 && order.position().distanceToSqr(center.position())<.001
                    && p.distanceToSqr(VANTAGE)<.01 && p.onGround() && !p.isShiftKeyDown() && useTicks==DURATION,
                    "standing cast on a creature 10 blocks away after "+useTicks+" server use ticks, order "+order.position());
            cooldown(p,FocusItems.REGENT_FOCUS.get(),COOLDOWN);
            check(losses.equals(List.of(COST)) && SEHelper.getSoulAmountInt(p)==BANK-COST,"one 40 SE debit "+losses);
            p.teleportTo(w,VANTAGE.x,VANTAGE.y,VANTAGE.z,180,0);
            return false;
        }
        long age=w.getGameTime()-impactStart;
        if(age==17)orderPhoto=GEARED?"wand-rook.png":"edict-rook.png";
        if(age==39)orderPhoto=GEARED?"wand-bishop.png":"edict-bishop.png";
        if(STUDY){
            if(age==52){
                mode=6;
                center.discard(); target.discard(); diagonal.discard();
                p.setItemInHand(InteractionHand.OFF_HAND,ItemStack.EMPTY);
                var spell=((MagicFocus)FocusItems.GUARD_FOCUS.get()).getSpell();
                spell.SpellResult(w,p,p.getMainHandItem(),com.Polarice3.Goety.utils.WandUtil.getStats(p,spell));
            }
            return age>125;
        }
        if(age==5){
            p.gameMode.useItem(p,w,p.getMainHandItem(),HAND);
            check(!p.isUsingItem() && orders.size()==1 && losses.size()==1,
                    WAND_NAME+" refuses immediate recast during focus cooldown");
        }
        if(age==6){
            // Shift the actual victim off the aim ray but keep it inside
            // the central 3x3 cell, which must receive BOTH impacts.
            center.moveTo(ORIGIN.add(-1.25,0,-1.25));
        }
        if(age<=50)waves(w,age,"aimed");
        if(age<50)return false;
        if(age==50){
            check(SEHelper.getSoulAmountInt(p)==BANK-COST && losses.equals(List.of(COST))
                    && SEHelper.isOnCooldown(p,new ItemStack(FocusItems.REGENT_FOCUS.get())),
                    "both waves share one debit and one cooldown");
            if(!saved)System.out.println("SG SIGNET optional inventory screenshot unavailable");
            mode=1;
            aimChecks(w,p);
            p.teleportTo(w,ORIGIN.x,ORIGIN.y,ORIGIN.z,0,-65);
        }
        if(age==56)self(w,p);
        long since=age-56;
        if(since>=0 && since<=50)waves(w,since,"crouched");
        if(since<50)return false;
        if(!GEARED && !Boolean.getBoolean("sg.alt"))return true;
        return alternate(w,p,since-50);
    }

    private static void look(ServerPlayer p,float yaw,float pitch){
        p.setYRot(yaw);
        p.setYHeadRot(yaw);
        p.setYBodyRot(yaw);
        p.setXRot(pitch);
    }

    private void waves(ServerLevel w,long age,String modeName){
        if(age!=23 && age!=24 && age!=43 && age!=44 && age!=50)return;
        var active=w.getEntitiesOfClass(RoyalOrder.class,ROOM);
        boolean fixed=age==50 ? active.isEmpty() : active.size()==1 && active.get(0)==order
                && order.position().distanceToSqr(ORIGIN)<.001 && center.position().distanceToSqr(ORIGIN)>1;
        int rook=age>=24?(GEARED?30:24):0,bishop=age>=44?(GEARED?25:20):0;
        check(fixed && center.getHealth()==100-bishop-rook && diagonal.getHealth()==100-bishop
                && target.getHealth()==100-rook,modeName+" order +"+age+" center/diagonal/rank hp "
                +center.getHealth()+"/"+diagonal.getHealth()+"/"+target.getHealth()+" markers "+active.size());
    }

    // Repeatable ray checks without consuming extra soul energy or resetting
    // the cooldown established through the real client/server cast.
    private void probeRay(ServerLevel w,ServerPlayer p,Vec3 expected,String label){
        var wand=p.getMainHandItem();
        var spell=((MagicFocus)FocusItems.REGENT_FOCUS.get()).getSpell();
        boolean valid=spell.conditionsMet(w,p);
        spell.SpellResult(w,p,wand,com.Polarice3.Goety.utils.WandUtil.getStats(p,spell));
        var markers=w.getEntitiesOfClass(RoyalOrder.class,ROOM);
        boolean correct=expected==null?markers.isEmpty():markers.size()==1
                && markers.get(0).position().distanceToSqr(expected)<.001;
        check(valid==(expected!=null) && correct,label+" valid="+valid+" origin="
                +(markers.isEmpty()?"none":markers.get(0).position()));
        for(var marker:markers)marker.discard();
    }

    private void aimChecks(ServerLevel w,ServerPlayer p){
        check(p.distanceToSqr(VANTAGE)<.01,"ray probe at the same firing position");
        look(p,180,-65);
        probeRay(w,p,null,"open sky refuses an ordinary cast");
        look(p,90,0);
        center.moveTo(VANTAGE.add(-46,0,0));
        probeRay(w,p,null,"46-block creature beyond royal order reach");
        center.moveTo(VANTAGE.add(-45,0,0));
        probeRay(w,p,center.position(),"creature at exactly 45 blocks");
        center.moveTo(ORIGIN);
        var far=BlockPos.containing(VANTAGE.add(-45,0,0));
        look(p,90,(float)Math.toDegrees(Math.atan2(p.getEyeHeight(),44.85)));
        probeRay(w,p,Vec3.atBottomCenterOf(far),"floor block centered 45 across");
        look(p,90,1.8f);
        w.setBlock(far.west(),Blocks.IRON_BLOCK.defaultBlockState(),2);
        probeRay(w,p,null,"block 46 across is outside royal order reach");
        w.setBlock(far.west(),Blocks.AIR.defaultBlockState(),2);
        // Off-center top hit on a raised block must snap to its upper face.
        var block=BlockPos.containing(VANTAGE.add(6,0,0));
        w.setBlock(block,Blocks.IRON_BLOCK.defaultBlockState(),2);
        look(p,-90,5.7f);
        probeRay(w,p,Vec3.atBottomCenterOf(block.above()),"upper surface centered on raised block");
        w.setBlock(block,Blocks.SMOOTH_STONE_SLAB.defaultBlockState(),2);
        look(p,-90,10.2f);
        probeRay(w,p,Vec3.atCenterOf(block),"half slab uses its actual surface height");
        w.setBlock(block,Blocks.AIR.defaultBlockState(),2);
        // A horizontal ray hits the side of this column before the creeper.
        var wall=BlockPos.containing(ORIGIN.add(0,1,5));
        w.setBlock(wall.below(),Blocks.IRON_BLOCK.defaultBlockState(),2);
        w.setBlock(wall,Blocks.IRON_BLOCK.defaultBlockState(),2);
        look(p,180,0);
        probeRay(w,p,Vec3.atBottomCenterOf(wall.above()),"occluder top wins over creature behind it");
        w.setBlock(wall,Blocks.AIR.defaultBlockState(),2);
        w.setBlock(wall.below(),Blocks.AIR.defaultBlockState(),2);
        center.moveTo(ORIGIN.add(-1.25,0,-1.25));
    }

    private void self(ServerLevel w,ServerPlayer p){
        var wand=p.getMainHandItem();
        var spell=((MagicFocus)FocusItems.REGENT_FOCUS.get()).getSpell();
        for(var witness:List.of(center,target,diagonal)){
            witness.setHealth(100);
            witness.invulnerableTime=0;
        }
        look(p,0,-65);
        p.setShiftKeyDown(true);
        p.setPose(net.minecraft.world.entity.Pose.CROUCHING);
        try{
            check(SEHelper.isOnCooldown(p,IWand.resolveFocus(wand,p)) && ((IWand)wand.getItem()).cannotCast(p,wand),
                    "crouching shares the standing regent cooldown");
            check(spell.conditionsMet(w,p) && p.pick(45,1,false).getType()==net.minecraft.world.phys.HitResult.Type.MISS,
                    "crouched cast accepts open sky");
            spell.SpellResult(w,p,wand,com.Polarice3.Goety.utils.WandUtil.getStats(p,spell));
        }finally{
            p.setShiftKeyDown(false);
            p.setPose(net.minecraft.world.entity.Pose.STANDING);
        }
        var active=w.getEntitiesOfClass(RoyalOrder.class,ROOM);
        check(active.size()==1 && active.get(0).position().distanceToSqr(p.position())<.001,
                "crouching locks the order at the caster's feet");
        order=active.get(0);
        p.teleportTo(w,VANTAGE.x,VANTAGE.y,VANTAGE.z,180,0);
    }

    private void select(ServerPlayer p,int slot){
        FocusReservation.toggle(p,FocusReservation.Source.INVENTORY,slot);
        p.inventoryMenu.broadcastChanges();
    }

    // The full use cycle above covers the wand's client/server charge. For
    // these two cases complete the wand after selecting each actual focus.
    private void complete(ServerLevel w,ServerPlayer p,Item focus,int cost,int ticks,int cd){
        var wand=p.getMainHandItem();
        var magic=(IWand)wand.getItem();
        int before=SEHelper.getSoulAmountInt(p);
        check(IWand.resolveFocus(wand,p).is(focus) && magic.getSpell(wand)==((MagicFocus)focus).getSpell()
                && !p.isShiftKeyDown() && !magic.cannotCast(p,wand) && wand.getUseDuration()==ticks,
                focus+" ready on the same wand with independent cooldown");
        // The airborne outdoor test platform changes Goety's wind and geomancy prices.
        int quote=magic.SoulUse(p,wand);
        check(quote>0 && magic.getSpell(wand).defaultSoulCost()==cost,
                focus+" base price "+cost+" SE, Goety price here "+quote);
        expectedCharges.add(quote);
        wand.finishUsingItem(w,p);
        int charged=before-SEHelper.getSoulAmountInt(p);
        check(charged==quote && losses.equals(expectedCharges),
                focus+" debited "+charged+" SE against quote "+quote+" (events "+losses+")");
        cooldown(p,focus,cd);
    }

    private boolean alternate(ServerLevel w,ServerPlayer p,long age){
        if(age==0){
            center.discard();
            target.discard();
            diagonal.discard();
            unit=dev.sinistergears.CourtPiece.SOLDIER.type.get().create(w);
            unit.setTrueOwner(p);
            unit.setNoAi(true);
            unit.moveTo(ORIGIN);
            unit.setOnGround(true);
            check(w.addFreshEntity(unit),"staged an owned soldier");
            select(p,3);
        }
        if(age==12){
            if(TURBINE){
                var spell=((MagicFocus)FocusItems.CASTLE_FOCUS.get()).getSpell();
                look(p,90,0);
                unit.moveTo(VANTAGE.add(-25,0,0));
                unit.setOnGround(true);
                check(!spell.conditionsMet(w,p),"exchange still refuses a soldier 25 blocks away");
                unit.moveTo(VANTAGE.add(-24,0,0));
                unit.setOnGround(true);
                check(spell.conditionsMet(w,p),"exchange accepts an owned soldier at 24 blocks");
                unit.moveTo(ORIGIN);
                unit.setOnGround(true);
            }
            look(p,180,0);
            complete(w,p,FocusItems.CASTLE_FOCUS.get(),16,10,160);
            check(p.distanceToSqr(ORIGIN)<.1 && unit.distanceToSqr(ORIGIN.add(0,0,10))<.1,
                    "castle focus exchanged soldier and standing owner");
            var resistance=net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE;
            int duration=GEARED?100:60;
            check(unit.hasEffect(resistance) && unit.getEffect(resistance).getAmplifier()==2
                    && unit.getEffect(resistance).getDuration()==duration && p.hasEffect(resistance)
                    && p.getEffect(resistance).getAmplifier()==2 && p.getEffect(resistance).getDuration()==duration,
                    "both endpoints gained Resistance III for "+duration+" ticks");
            var speed=net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
            if(GEARED){
                check(unit.hasEffect(speed) && unit.getEffect(speed).getAmplifier()==1
                        && unit.getEffect(speed).getDuration()==100 && p.hasEffect(speed)
                        && p.getEffect(speed).getAmplifier()==1 && p.getEffect(speed).getDuration()==100,
                        "Tesla Staff gives both endpoints Speed II for 100 ticks");
                p.removeEffect(speed);
            }else check(!p.hasEffect(speed) && !unit.hasEffect(speed),"ordinary exchange gives no Speed bonus");
            p.removeEffect(resistance);
            unit.discard();
            p.teleportTo(w,ORIGIN.x,ORIGIN.y,ORIGIN.z,0,-24);
            select(p,4);
        }
        if(age==24){
            look(p,0,-24);
            complete(w,p,FocusItems.GUARD_FOCUS.get(),30,15,600);
            check(w.getEntitiesOfClass(RoyalGuard.class,ROOM).size()==1,"guard focus produced a guard marker");
            int total=expectedCharges.stream().mapToInt(Integer::intValue).sum();
            check(SEHelper.getSoulAmountInt(p)==BANK-total && losses.equals(expectedCharges),
                    "one charge per focus, "+total+" SE total");
            check(w.getEntitiesOfClass(RoyalOrder.class,ROOM).isEmpty(),"neither alternate focus cast a damaging order");
            attacker=EntityType.HUSK.create(w);
            attacker.moveTo(ORIGIN.add(-5,0,0));
            attacker.setNoAi(true);
            check(w.addFreshEntity(attacker),"staged daylight-safe melee attacker");
            mark=age;
            mode=4;
        }
        if(mode!=4)return false;
        int elapsed=(int)(age-mark);
        int charges=GEARED?4:3;
        if(elapsed>=28 && elapsed<=28+charges*22 && (elapsed-28)%22==0){
            int hit=(elapsed-28)/22;
            float before=p.getHealth();
            check(attacker.isAlive() && p.isAlive() && before>2,"live guard challenge "+(hit+1));
            var source=hit==1?w.damageSources().arrow(
                    new net.minecraft.world.entity.projectile.Arrow(w,attacker),attacker):w.damageSources().mobAttack(attacker);
            p.hurt(source,2);
            check(hit<charges?p.getHealth()==before:p.getHealth()<before,
                    "royal guard hit "+(hit+1)+" health "+before+" to "+p.getHealth());
        }
        if(!GEARED)return elapsed>95;
        if(TURBINE && elapsed==118){
            attacker.discard();
            check(w.getEntitiesOfClass(RoyalGuard.class,ROOM).isEmpty(),"four charges spent, no marker left");
            // A guard-breaking hit displaces the player. Restore an exact block
            // center and a clear sight line before the range boundary checks.
            p.teleportTo(w,ORIGIN.x,ORIGIN.y,ORIGIN.z,0,0);
            p.setDeltaMovement(Vec3.ZERO);
            TurbineTest.workshop(w,p);
            return true;
        }
        // Isolate lifetime from charge depletion in a second spell-only check.
        if(elapsed==120){
            check(w.getEntitiesOfClass(RoyalGuard.class,ROOM).isEmpty(),"four charges spent, no marker left");
            var spell=((MagicFocus)FocusItems.GUARD_FOCUS.get()).getSpell();
            spell.SpellResult(w,p,p.getMainHandItem(),com.Polarice3.Goety.utils.WandUtil.getStats(p,spell));
        }
        if(elapsed==439 || elapsed==440){
            int active=w.getEntitiesOfClass(RoyalGuard.class,ROOM).size();
            check(active==(elapsed==439?1:0),"Tesla guard lifetime +"+(elapsed-120)+" markers "+active);
        }
        return elapsed>=440;
    }
}
