package dev.sinistergears;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraftforge.event.entity.EntityAttributeCreationEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.*;

@Mod(SinisterGears.ID)
public final class SinisterGears {
    public static final String ID = "sinistergears";
    public static ResourceLocation id(String path) { return new ResourceLocation(ID, path); }

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<EmptyCrown> CROWN = BLOCKS.register("empty_crown",
            () -> new EmptyCrown(metal().strength(4,1200).noOcclusion().noLootTable().lightLevel(s -> 11)));
    public static final RegistryObject<BlockEntityType<EmptyCrown.Memory>> CROWN_BE = TILES.register("empty_crown",
            () -> BlockEntityType.Builder.of(EmptyCrown.Memory::new, CROWN.get()).build(null));

    public static final RegistryObject<Block> CASING = BLOCKS.register("hexed_casing", () -> new Block(metal()));
    public static final RegistryObject<Block> IVORY = BLOCKS.register("ivory_seal", () -> new Block(metal().lightLevel(s -> 13)));
    public static final RegistryObject<Block> JET = BLOCKS.register("jet_seal", () -> new Block(metal().lightLevel(s -> 12)));
    public static final RegistryObject<LatheBlock> LATHE = BLOCKS.register("soul_lathe", () -> new LatheBlock(machine(9)));
    public static final RegistryObject<ReliquaryBlock> RELIQUARY = BLOCKS.register("reliquary", () -> new ReliquaryBlock(machine(12)));
    public static final RegistryObject<SoulEngineBlock> ENGINE = BLOCKS.register("soul_engine", () -> new SoulEngineBlock(machine(11)));
    public static final RegistryObject<TinHeartBlock> HEART = BLOCKS.register("tin_heart",
            () -> new TinHeartBlock(metal().noOcclusion().lightLevel(s -> 9)));
    public static final RegistryObject<HauntedDeployer> HAND = BLOCKS.register("soulbound_deployer",
            () -> new HauntedDeployer(metal().noOcclusion()));
    public static final RegistryObject<BlockEntityType<TinHeartBlock.Heart>> HEART_BE = TILES.register("tin_heart",
            () -> BlockEntityType.Builder.of(TinHeartBlock.Heart::new, HEART.get()).build(null));
    public static final RegistryObject<BlockEntityType<HauntedDeployer.Machine>> HAND_BE = TILES.register("soulbound_deployer",
            () -> BlockEntityType.Builder.of(HauntedDeployer.Machine::new, HAND.get()).build(null));
    public static final RegistryObject<EntityType<CourtBolt>> BOLT = ENTITIES.register("vesper_bolt", () ->
            EntityType.Builder.<CourtBolt>of(CourtBolt::new,MobCategory.MISC).sized(.32f,.32f)
                    .clientTrackingRange(6).updateInterval(1).build(id("vesper_bolt").toString()));
    public static final RegistryObject<BlockEntityType<LatheEntity>> LATHE_BE = TILES.register("soul_lathe",
            () -> BlockEntityType.Builder.of(LatheEntity::new, LATHE.get()).build(null));
    public static final RegistryObject<BlockEntityType<ReliquaryEntity>> RELIQUARY_BE = TILES.register("reliquary",
            () -> BlockEntityType.Builder.of(ReliquaryEntity::new, RELIQUARY.get()).build(null));
    public static final RegistryObject<BlockEntityType<SoulEngineEntity>> ENGINE_BE = TILES.register("soul_engine",
            () -> BlockEntityType.Builder.of(SoulEngineEntity::new, ENGINE.get()).build(null));
    public static final RegistryObject<EntityType<CorvidEntity>> CORVID = ENTITIES.register("brass_corvid",
            () -> EntityType.Builder.of(CorvidEntity::new, MobCategory.CREATURE).sized(.68f, .82f)
                    .clientTrackingRange(8).updateInterval(2).build(id("brass_corvid").toString()));

    public static final RegistryObject<Item> BOOK = ITEMS.register("shift_ledger", () -> new Item(new Item.Properties().stacksTo(1)) {
        @Override public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
            if (world.isClientSide) ClientEvents.openLedger();
            return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), world.isClientSide);
        }
    });
    public static final RegistryObject<Item> SHEET = item("mourning_sheet", Rarity.COMMON);
    public static final RegistryObject<Item> FUEL = item("wraith_briquette", Rarity.COMMON);
    public static final RegistryObject<Item> BLANK = item("hollow_cog", Rarity.COMMON);
    public static final RegistryObject<Item> COG = item("soul_cog", Rarity.UNCOMMON);
    public static final RegistryObject<Item> CORE = item("incomplete_core", Rarity.COMMON);
    public static final RegistryObject<Item> HEART_BLANK = item("incomplete_heart", Rarity.COMMON);
    public static final RegistryObject<Item> WAND_BLANK = ITEMS.register("incomplete_wand",
            () -> new Item(new Item.Properties().stacksTo(1)));
    public static final RegistryObject<Item> PART = item("incomplete_escapement", Rarity.COMMON);
    public static final RegistryObject<Item> ESCAPEMENT = item("dusk_escapement", Rarity.RARE);

    private static RegistryObject<Item> item(String name, Rarity rarity) {
        return ITEMS.register(name, () -> new Item(new Item.Properties().rarity(rarity)));
    }
    private static BlockBehaviour.Properties metal() {
        return BlockBehaviour.Properties.copy(Blocks.IRON_BLOCK).strength(3.5f, 6f).sound(SoundType.COPPER);
    }
    private static BlockBehaviour.Properties machine(int light) {
        return metal().noOcclusion().lightLevel(s -> s.getValue(BlockStateProperties.LIT) ? light : 0);
    }

    public SinisterGears() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        WorksDecor.register();
        for (var block : BLOCKS.getEntries()) if(!block.getId().equals(CROWN.getId()))
            ITEMS.register(block.getId().getPath(), () -> new BlockItem(block.get(), new Item.Properties()));
        GearTypes.init();
        FocusItems.register();
        ServantEgg.register();
        CourtBlueprint.register();
        RuinSentry.install();
        Gambit.register();
        CrownBolt.init();
        RoyalOrder.init();
        RoyalGuard.init();
        RoyalSounds.SOUNDS.register(bus);
        BuriedCourt.register(bus);
        DerelictWorks.register(bus);
        TABS.register("workshop", () -> CreativeModeTab.builder().title(Component.translatable("tab.sinistergears"))
                .icon(() -> new ItemStack(COG.get())).displayItems((params, output) -> {
                    for (var entry : ITEMS.getEntries()) if (entry != PART && entry != CORE && entry != HEART_BLANK && entry != WAND_BLANK) output.accept(entry.get());
                }).build());
        BLOCKS.register(bus);
        ITEMS.register(bus);
        TILES.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        bus.addListener(this::attributes);
        bus.addListener(ServantEgg::tab);
        bus.addListener(HauntedDeployer::setup);
        bus.addListener(SoulEngineEntity::setup);
    }
    private void attributes(EntityAttributeCreationEvent e) {
        e.put(CORVID.get(), CorvidEntity.attributes().build());
        CourtPiece.registerAttributes(e);
        Gambit.attributes(e);
    }
}

