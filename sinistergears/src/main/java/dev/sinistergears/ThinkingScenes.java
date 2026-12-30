package dev.sinistergears;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.registration.PonderPlugin;
import net.createmod.ponder.api.registration.PonderSceneRegistrationHelper;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.PonderIndex;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = SinisterGears.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class ThinkingScenes implements PonderPlugin {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent event) {
        PonderIndex.addPlugin(new ThinkingScenes());
    }

    @Override public String getModId() { return SinisterGears.ID; }

    @Override public void registerScenes(PonderSceneRegistrationHelper<ResourceLocation> scenes) {
        scenes.addStoryBoard(SinisterGears.id("soul_lathe"), "soul_lathe", ThinkingScenes::lathe);
        scenes.addStoryBoard(SinisterGears.id("reliquary"), "reliquary", ThinkingScenes::reliquary);
        scenes.addStoryBoard(SinisterGears.id("soul_engine"), "soul_engine", ThinkingScenes::engine);
        for (var piece : CourtPiece.values()) {
            scenes.addStoryBoard(SinisterGears.id("tin_heart"),piece.id,(s,u) -> court(s,u,piece));
        }
        scenes.addStoryBoard(SinisterGears.id("soulbound_deployer"), "soulbound_deployer", ThinkingScenes::hand);
    }

    private static void reveal(CreateSceneBuilder s,CourtPiece piece,BlockPos feet) {
        s.world().createEntity(world -> {
            var unit = piece.type.get().create(world);
            unit.moveTo(feet.getX()+.5,feet.getY(),feet.getZ()+.5,152,0);
            unit.setYBodyRot(152);
            unit.setYHeadRot(152);
            unit.yBodyRotO = unit.yHeadRotO = unit.yRotO = 152;
            unit.setNoGravity(true);
            unit.setNoAi(true);
            return unit;
        });
        s.effects().emitParticles(Vec3.atCenterOf(feet),s.effects().simpleParticleEmitter(
                ParticleTypes.SOUL_FIRE_FLAME,new Vec3(0,.15,0)),.86f,32);
    }

    private static void court(SceneBuilder builder,SceneBuildingUtil u,CourtPiece piece) {
        var s = new CreateSceneBuilder(builder);
        var plan = CourtFormation.of(piece);
        var heart = new BlockPos(4,1-plan.baseY,3);
        var feet = new BlockPos(4,1,3+plan.back);
        int height = plan.cells.stream().mapToInt(c -> c.y()+heart.getY()).max().orElseThrow();
        s.title(piece.id,"The Tin Heart · "+piece.id.replace('_',' '));
        s.configureBasePlate(0,0,9);
        s.scaleSceneView(height>=9?.5f:height>=7?.55f:.63f);
        s.showBasePlate();
        s.idle(8);
        s.world().showSection(u.select().position(heart),Direction.DOWN);
        s.overlay().showOutlineWithText(u.select().position(heart),64)
                .text("Sneak-use the heart empty-handed to choose a plan. Use again to rotate.")
                .pointAt(u.vector().centerOf(heart)).attachKeyFrame();
        s.idle(70);
        for (int y=1;y<=height;y++) {
            for (var cell:plan.cells) {
                var at=cell.at(heart,Direction.NORTH);
                if (y!=at.getY()||at.equals(heart)) continue;
                s.world().showSection(u.select().position(at),Direction.DOWN);
            }
            s.idle(10);
        }
        s.overlay().showText(65).text("Use the ledger on the heart to check for missing materials.")
                .pointAt(u.vector().centerOf(heart)).attachKeyFrame();
        s.idle(72);
        var core = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(TinHeartBlock.CORE));
        s.overlay().showControls(u.vector().blockSurface(heart,Direction.NORTH),Pointing.DOWN,38).rightClick().withItem(core);
        s.overlay().showText(58).text("Stand clear and use an Animation Core. The entire formation is consumed.")
                .pointAt(u.vector().centerOf(heart)).colored(PonderPalette.INPUT).attachKeyFrame();
        s.idle(60);
        s.effects().indicateSuccess(heart);
        s.world().hideSection(u.select().fromTo(0,1,0,8,height,8),Direction.UP);
        s.idle(12);
        reveal(s,piece,feet);
        s.overlay().showText(76).text("The new servant obeys Goety commands.")
                .pointAt(u.vector().topOf(feet)).colored(PonderPalette.OUTPUT).attachKeyFrame();
        s.idle(82);
        s.markAsFinished();
    }

    private static void hand(SceneBuilder builder,SceneBuildingUtil u) {
        var s = new CreateSceneBuilder(builder);
        var heart = new BlockPos(3,2,4);
        var hand = heart.north(2);
        var structure = u.select().fromTo(2,1,4,4,3,4);
        var tools = u.select().fromTo(hand,hand.east());
        s.title("soulbound_deployer","The master's hand");
        s.configureBasePlate(0,0,7);
        s.scaleSceneView(.73f);
        s.showBasePlate();
        s.idle(8);
        s.world().showSection(structure,Direction.DOWN);
        s.idle(14);
        s.world().showSection(tools,Direction.DOWN);
        s.world().setKineticSpeed(tools,64);
        s.overlay().showOutlineWithText(u.select().position(hand),65)
                .text("Place it yourself to bind the machine. Leave a one-block gap to the heart.")
                .pointAt(u.vector().centerOf(hand)).attachKeyFrame();
        s.idle(72);
        var core = new ItemStack(net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(TinHeartBlock.CORE));
        s.overlay().showControls(u.vector().topOf(hand),Pointing.DOWN,45).rightClick().withItem(core);
        s.overlay().showText(66).text("Supply rotation and an Animation Core in Use mode.")
                .pointAt(u.vector().centerOf(heart)).attachKeyFrame();
        s.idle(52);
        s.world().moveDeployer(hand,1,12);
        s.idle(14);
        s.effects().indicateSuccess(heart);
        s.world().hideSection(structure,Direction.UP);
        s.world().moveDeployer(hand,-1,12);
        s.idle(14);
        reveal(s,CourtPiece.SOLDIER,heart.below());
        s.overlay().showText(64).text("The servant belongs to the master, sharing the same limits.")
                .pointAt(u.vector().centerOf(heart)).colored(PonderPalette.OUTPUT).attachKeyFrame();
        s.idle(70);
        s.overlay().showControls(u.vector().topOf(hand),Pointing.DOWN,45).rightClick().withItem(com.simibubi.create.AllItems.WRENCH.asStack());
        s.overlay().showText(68).text("Wrench the palm to punch. Kills collect soul energy for the master.")
                .pointAt(u.vector().centerOf(hand)).attachKeyFrame();
        s.idle(74);
        s.markAsFinished();
    }

    private static void engine(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        BlockPos motor = new BlockPos(2, 1, 2);
        BlockPos tank = motor.east();
        BlockPos brake = motor.west();
        var drive = u.select().fromTo(motor, motor.above(2));
        s.title("soul_engine", "Powering a workshop with souls");
        s.configureBasePlate(0, 0, 5);
        s.scaleSceneView(1.17f);
        s.showBasePlate();
        s.idle(8);
        s.world().showSection(u.select().position(motor), Direction.DOWN);
        s.idle(10);
        s.world().showSection(u.select().position(tank), Direction.WEST);
        s.idle(12);
        s.overlay().showControls(u.vector().topOf(tank), Pointing.DOWN, 38).rightClick()
                .withItem(new ItemStack(SinisterGears.FUEL.get()));
        s.overlay().showOutlineWithText(u.select().position(tank), 74)
                .text("Place a Reliquary beside the engine. One Wraith Briquette supplies 12 SE.")
                .pointAt(u.vector().centerOf(tank)).attachKeyFrame();
        s.idle(16);
        s.world().cycleBlockProperty(tank, BlockStateProperties.LIT);
        s.effects().indicateSuccess(tank);
        s.idle(64);
        s.world().showSection(u.select().position(motor.above()), Direction.DOWN);
        s.idle(8);
        s.world().showSection(u.select().position(motor.above(2)), Direction.DOWN);
        s.world().cycleBlockProperty(motor, BlockStateProperties.LIT);
        s.world().setKineticSpeed(drive, 32);
        s.effects().rotationSpeedIndicator(motor.above(2));
        s.overlay().showText(84).text("Fit a vertical shaft on top. Low gear supplies 2,048 SU at 32 RPM for 5 seconds per SE.")
                .pointAt(u.vector().centerOf(motor.above())).colored(PonderPalette.OUTPUT).attachKeyFrame();
        s.idle(92);
        s.overlay().showControls(u.vector().blockSurface(motor, Direction.NORTH), Pointing.DOWN, 34).rightClick();
        s.idle(12);
        s.world().setKineticSpeed(drive, 64);
        s.effects().rotationSpeedIndicator(motor.above(2));
        s.effects().emitParticles(u.vector().centerOf(motor).add(0, .1, -.46),
                s.effects().simpleParticleEmitter(ParticleTypes.SOUL_FIRE_FLAME, new Vec3(0, .046, 0)), .38f, 35);
        s.overlay().showText(88).text("Right-click empty-handed to shift. High gear supplies 4,096 SU at 64 RPM for 2.5 seconds per SE.")
                .pointAt(u.vector().centerOf(motor)).colored(PonderPalette.OUTPUT).attachKeyFrame();
        s.idle(96);
        s.world().showSection(u.select().position(brake), Direction.DOWN);
        s.idle(14);
        s.world().cycleBlockProperty(brake, BlockStateProperties.POWERED);
        s.effects().indicateRedstone(brake);
        s.world().setKineticSpeed(drive, 0);
        s.world().cycleBlockProperty(motor, BlockStateProperties.LIT);
        s.overlay().showText(74).text("Apply redstone to stop the engine. It keeps its remaining charge until the next shift.")
                .pointAt(u.vector().centerOf(brake)).attachKeyFrame();
        s.idle(82);
        s.markAsFinished();
    }

    private static void lathe(SceneBuilder builder, SceneBuildingUtil u) {
        CreateSceneBuilder s = new CreateSceneBuilder(builder);
        BlockPos machine = new BlockPos(2, 3, 2);
        BlockPos reserve = machine.east();
        BlockPos shaft = machine.below();
        s.title("soul_lathe", "Waking a Soulbound Cog");
        s.configureBasePlate(0, 0, 5);
        s.scaleSceneView(0.87f);
        s.showBasePlate();
        s.idle(8);
        s.world().showSection(u.select().position(shaft.below()), Direction.DOWN);
        s.idle(6);
        s.world().showSection(u.select().position(shaft), Direction.DOWN);
        s.world().setKineticSpeed(u.select().fromTo(shaft.below(), shaft), 32);
        s.idle(10);
        s.effects().rotationSpeedIndicator(shaft);
        s.world().showSection(u.select().position(machine), Direction.DOWN);
        s.world().setKineticSpeed(u.select().position(machine), 32);
        s.overlay().showOutlineWithText(u.select().position(shaft), 64)
                .text("Drive the lathe from below at 16 RPM or faster. Either direction works.")
                .pointAt(u.vector().centerOf(shaft)).attachKeyFrame();
        s.idle(72);
        s.world().showSection(u.select().fromTo(reserve.below(2), reserve.below()), Direction.DOWN);
        s.idle(6);
        s.world().showSection(u.select().position(reserve), Direction.WEST);
        s.overlay().showOutlineWithText(u.select().position(reserve), 60)
                .text("A charged Reliquary must touch a horizontal face of the lathe.")
                .pointAt(u.vector().centerOf(reserve)).attachKeyFrame();
        s.idle(68);
        s.overlay().showControls(u.vector().topOf(machine), Pointing.DOWN, 36)
                .rightClick().withItem(new ItemStack(SinisterGears.BLANK.get()));
        s.overlay().showText(62).text("Feed in a Hollow Cog. The lathe will draw 12 SE when it finishes.")
                .pointAt(u.vector().centerOf(machine)).colored(PonderPalette.INPUT).attachKeyFrame();
        s.idle(14);
        s.world().cycleBlockProperty(machine, BlockStateProperties.LIT);
        s.world().setKineticSpeed(u.select().fromTo(shaft.below(), machine), 64);
        s.effects().emitParticles(u.vector().topOf(machine), s.effects().simpleParticleEmitter(
                ParticleTypes.SOUL_FIRE_FLAME, new Vec3(0, 0.08, 0)), 0.45f, 44);
        s.idle(56);
        s.world().cycleBlockProperty(machine, BlockStateProperties.LIT);
        s.effects().indicateSuccess(machine);
        s.world().createItemEntity(u.vector().topOf(machine).add(0, 0.12, 0), Vec3.ZERO,
                new ItemStack(SinisterGears.COG.get()));
        s.overlay().showText(60).text("Right-click with an empty hand to collect the Soulbound Cog.")
                .pointAt(u.vector().topOf(machine)).colored(PonderPalette.OUTPUT);
        s.idle(68);
        s.overlay().showControls(u.vector().blockSurface(machine, Direction.WEST), Pointing.LEFT, 42)
                .rightClick().withItem(new ItemStack(SinisterGears.ESCAPEMENT.get()));
        s.overlay().showText(70).text("Fit a Dusk Escapement to unlock grim recipes and save 1 SE for every 3 spent.")
                .pointAt(u.vector().centerOf(machine)).attachKeyFrame();
        s.idle(74);
        s.markAsFinished();
    }

    private static void reliquary(SceneBuilder s, SceneBuildingUtil u) {
        BlockPos box = new BlockPos(2, 1, 2);
        BlockPos meter = box.west();
        s.title("reliquary", "Keeping a reserve of souls");
        s.configureBasePlate(0, 0, 5);
        s.showBasePlate();
        s.idle(8);
        s.world().showSection(u.select().position(box), Direction.DOWN);
        s.idle(14);
        s.overlay().showControls(u.vector().topOf(box), Pointing.DOWN, 42)
                .rightClick().withItem(new ItemStack(SinisterGears.FUEL.get()));
        s.overlay().showText(66).text("A Wraith Briquette yields 12 SE. The Reliquary also accepts Soul Absorber fuels.")
                .pointAt(u.vector().centerOf(box)).attachKeyFrame();
        s.idle(22);
        s.world().cycleBlockProperty(box, BlockStateProperties.LIT);
        s.effects().emitParticles(u.vector().topOf(box), s.effects().simpleParticleEmitter(
                ParticleTypes.SOUL, new Vec3(0, 0.08, 0)), 0.4f, 24);
        s.idle(52);
        s.world().showSection(u.select().position(box.above()), Direction.DOWN);
        s.idle(8);
        s.world().showSection(u.select().position(box.above(2)), Direction.DOWN);
        s.overlay().showOutlineWithText(u.select().position(box.above()), 60)
                .text("Use a hopper to keep the fuel coming. A full Reliquary holds 1,000 SE.")
                .pointAt(u.vector().centerOf(box.above())).colored(PonderPalette.INPUT).attachKeyFrame();
        s.idle(70);
        s.world().showSection(u.select().position(meter), Direction.DOWN);
        s.idle(6);
        s.world().showSection(u.select().position(meter.west()), Direction.DOWN);
        s.idle(8);
        s.world().cycleBlockProperty(meter, BlockStateProperties.POWERED);
        s.world().cycleBlockProperty(meter.west(), BlockStateProperties.LIT);
        s.effects().indicateRedstone(meter);
        s.overlay().showOutlineWithText(u.select().position(meter), 60)
                .text("A comparator reads stored SE. If the lamp goes dark, the reserve is empty.")
                .pointAt(u.vector().centerOf(meter)).colored(PonderPalette.RED).attachKeyFrame();
        s.idle(68);
        s.overlay().showText(70).text("Use a charged totem to deposit souls, or an empty one to withdraw them.")
                .pointAt(u.vector().centerOf(box)).attachKeyFrame();
        s.idle(26);
        s.world().cycleBlockProperty(box, BlockStateProperties.LIT);
        s.world().cycleBlockProperty(meter, BlockStateProperties.POWERED);
        s.world().cycleBlockProperty(meter.west(), BlockStateProperties.LIT);
        s.idle(48);
        s.markAsFinished();
    }
}
