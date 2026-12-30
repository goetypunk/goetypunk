package dev.sinistergears;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.RegistryObject;
import java.util.*;

/** Learning belongs to a person in this world, never to the last player to
 * touch a heart. Offline deployers use the same persistent register. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID)
public final class CourtBlueprint extends Item {
    private static final Map<CourtPiece, RegistryObject<Item>> PLANS=new EnumMap<>(CourtPiece.class);
    private final CourtPiece role;
    private CourtBlueprint(CourtPiece role){
        super(new Properties().stacksTo(16).rarity(role==CourtPiece.KING || role==CourtPiece.QUEEN?
                Rarity.RARE:Rarity.UNCOMMON));
        this.role=role;
    }
    static void register(){
        for(var kind:CourtPiece.values())PLANS.put(kind,SinisterGears.ITEMS.register(kind.id+"_blueprint",
                ()->new CourtBlueprint(kind)));
    }
    public static Item of(CourtPiece kind){return PLANS.get(kind).get();}
    public static boolean knows(Player p,CourtPiece kind){
        UUID owner=HauntedDeployer.ownerOf(p);
        return owner!=null && p.level() instanceof ServerLevel world && CourtRoll.get(world).knows(owner,kind);
    }
    static boolean permitted(Player actor,CourtPiece kind){
        return !(actor instanceof FakePlayer) && actor.isCreative() || knows(actor,kind);
    }
    private static void reveal(ServerPlayer p,CourtPiece kind){
        var page=p.serverLevel().getServer().getAdvancements().getAdvancement(
                SinisterGears.id("blueprints/"+kind.id));
        if(page!=null)p.getAdvancements().award(page,"read");
    }
    @SubscribeEvent public static void onJoin(PlayerEvent.PlayerLoggedInEvent e){
        if(e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer))
            for(var k:CourtPiece.values())if(knows(p,k))reveal(p,k);
    }
    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand){
        ItemStack held=player.getItemInHand(hand);
        if(player.isSpectator() || player instanceof FakePlayer)return InteractionResultHolder.pass(held);
        if(player instanceof ServerPlayer p){
            boolean fresh=CourtRoll.get(p.serverLevel()).learn(p.getUUID(),role);
            reveal(p,role);
            if(fresh){
                if(!p.getAbilities().instabuild)held.shrink(1);
                level.playSound(null,p.blockPosition(),SoundEvents.BOOK_PAGE_TURN,SoundSource.PLAYERS,1,.84f);
                p.playNotifySound(SoundEvents.EXPERIENCE_ORB_PICKUP,SoundSource.PLAYERS,.6f,1.3f);
            }
            p.displayClientMessage(Component.translatable(fresh?"court.sinistergears.learned":
                    "court.sinistergears.known",role.title()).withStyle(fresh?ChatFormatting.GOLD:ChatFormatting.GRAY),true);
        }
        return InteractionResultHolder.sidedSuccess(held,level.isClientSide);
    }
    @Override public void appendHoverText(ItemStack s,Level level,List<Component> lines,TooltipFlag flag){
        lines.add(Component.translatable("court.sinistergears.read",role.title()).withStyle(ChatFormatting.AQUA));
        lines.add(Component.translatable("court.sinistergears.find."+role.id).withStyle(ChatFormatting.GRAY));
    }
}
