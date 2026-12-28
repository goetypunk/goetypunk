package dev.sinistergears;

import com.Polarice3.Goety.common.entities.ally.Summoned;
import com.Polarice3.Goety.common.items.ServantSpawnEggItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.*;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Delegate spawning, the crouch gesture, ownership and finalization to Goety. */
public final class ServantEgg extends ServantSpawnEggItem {
    private static final List<RegistryObject<ServantEgg>> EGGS = new ArrayList<>();
    private final CourtPiece piece;

    private ServantEgg(RegistryObject<? extends EntityType<? extends Summoned>> servant,CourtPiece piece) {
        super(servant,0xffffff,0xffffff,new Properties());
        this.piece=piece;
    }
    static void register() {
        for (CourtPiece piece: CourtPiece.values()) {
            EGGS.add(SinisterGears.ITEMS.register(piece.id+"_spawn_egg",()->new ServantEgg(piece.type,piece)));
        }
        EGGS.add(SinisterGears.ITEMS.register("brass_corvid_spawn_egg",()->new ServantEgg(SinisterGears.CORVID,null)));
    }
    static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey()==CreativeModeTabs.SPAWN_EGGS) for (var item: EGGS) event.accept(item.get());
    }
    @Override public void appendHoverText(ItemStack stack,Level level,List<Component> lines,TooltipFlag flags) {
        super.appendHoverText(stack,level,lines,flags);
        if (piece!=null && piece.limit>0) lines.add(Component.translatable("egg.sinistergears.limit",piece.limit)
                .withStyle(ChatFormatting.GRAY));
    }

    // Goety attaches the owner after spawning. Reject a full roster first so
    // sneaking at the limit cannot leave an unintended neutral unit behind.
    private boolean full(Level level,Player player) {
        if (piece==null || piece.limit==0 || player==null || !player.isCrouching()
                || !(level instanceof ServerLevel world)
                || CourtRoll.get(world).accepts(player.getUUID(),piece,null)) return false;
        player.displayClientMessage(Component.translatable("court.sinistergears.limit",piece.title(),piece.limit),true);
        return true;
    }

    @Override public InteractionResult useOn(UseOnContext ctx) {
        if (!ctx.getLevel().getBlockState(ctx.getClickedPos()).is(Blocks.SPAWNER)
                && full(ctx.getLevel(),ctx.getPlayer())) return InteractionResult.FAIL;
        return super.useOn(ctx);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level,Player player,InteractionHand hand) {
        if (full(level,player)) return InteractionResultHolder.fail(player.getItemInHand(hand));
        return super.use(level,player,hand);
    }
}
