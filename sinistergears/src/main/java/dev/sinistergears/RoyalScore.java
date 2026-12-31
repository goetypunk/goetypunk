package dev.sinistergears;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.sound.PlaySoundEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Client-only score. One listener follows one arena, even where boss bars overlap. */
@Mod.EventBusSubscriber(modid = SinisterGears.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class RoyalScore {
    private static final int BEFORE_TURN = -1, TURN = 3;
    private static ClientLevel scene;
    private static int kingId = -1;
    private static int scanDelay, retryDelay;
    private static volatile boolean intermission;
    private static volatile Loop score;

    private RoyalScore() {}

    @SubscribeEvent public static void onTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        if (scene != mc.level) reset(mc);
        if (mc.level == null || mc.player == null || !mc.player.isAlive() || mc.player.isRemoved()
                || mc.getConnection() == null || mc.options.getSoundSourceVolume(SoundSource.MASTER) <= 0
                || mc.options.getSoundSourceVolume(SoundSource.MUSIC) <= 0) {
            if (scene != null) reset(mc);
            return;
        }
        if (mc.isPaused()) return;
        scene = mc.level;
        int desired = phase(mc.player, mc.screen instanceof ClockScreen board ? board.host() : null);
        // Never crossfade at a cut, including a skip straight into the second game.
        // Leaving the court also ends the short cinematic cue immediately.
        intermission = desired == BEFORE_TURN;
        if (intermission || (score != null && desired != score.phase && (desired > 0 || score.phase == TURN))) {
            if (score != null) stopLoop(mc);
            retryDelay = 0;
            if (intermission) return;
        }
        if (retryDelay > 0) --retryDelay;
        if (score != null) {
            // Let the same loop recover if we stepped back into earshot while fading.
            score.releasing = desired != score.phase;
            if (score.isStopped()) {
                score = null;
                retryDelay = 0;
            } else if (mc.getSoundManager().isActive(score)) {
                return;
            } else {
                // A resource reload or a lost sound device can remove a channel
                // without ticking the instance again. Do not retry every frame.
                score.finish();
                score = null;
            }
        }
        if (desired == 0 || retryDelay > 0) return;
        mc.getMusicManager().stopPlaying();
        score = new Loop(desired);
        retryDelay = 60;
        mc.getSoundManager().play(score);
    }

    private static boolean present(Horologist boss) {
        return boss.level() == scene && boss.guise() == 4 && boss.isAlive() && !boss.isRemoved()
                && !boss.sleeping() && (boss.round() == 1 || boss.round() == 2);
    }

    private static int cue(Horologist boss) {
        if (!boss.playing()) return boss.round();
        if (boss.round() == 1) return 0;
        Procession route = boss.route();
        if (route == null) return 2;
        // RegentRig starts its change animation on this tick. entrance() clamps
        // the six lead-in ticks to zero, so compare the unclamped clock here.
        return boss.level().getGameTime() < route.start() ? BEFORE_TURN : TURN;
    }

    private static int phase(Player listener, Horologist board) {
        if (board != null && present(board) && listener.distanceToSqr(board.center()) <= 44 * 44) {
            kingId = board.getId();
            scanDelay = 0;
            return cue(board);
        }
        // Use the board centre in a tomb. The king may be fighting on the far edge.
        // A small margin avoids restarting the track at the arena boundary.
        if (kingId != -1 && scene.getEntity(kingId) instanceof Horologist boss
                && present(boss) && listener.distanceToSqr(boss.center()) <= 44 * 44) {
            return cue(boss);
        }
        kingId = -1;
        if (scanDelay > 0) {
            --scanDelay;
            return 0;
        }
        scanDelay = 9;
        Horologist nearest = null;
        double best = Horologist.RADIUS_SQ;
        for (var entity : scene.entitiesForRendering()) {
            if (!(entity instanceof Horologist boss) || !present(boss) || cue(boss) == 0) continue;
            double distance = listener.distanceToSqr(boss.center());
            if (distance <= best) {
                best = distance;
                nearest = boss;
            }
        }
        if (nearest == null) return 0;
        kingId = nearest.getId();
        scanDelay = 0;
        return cue(nearest);
    }

    @SubscribeEvent public static void onSound(PlaySoundEvent event) {
        // MusicManager may schedule a new vanilla song during a long fight.
        // Calling stopPlaying each tick would keep growing its next-song delay.
        SoundInstance sound = event.getSound();
        if ((score != null || intermission) && sound != null && sound.getSource() == SoundSource.MUSIC
                && sound.getLocation().getNamespace().equals("minecraft")) event.setSound(null);
    }

    @SubscribeEvent public static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset(Minecraft.getInstance());
    }

    private static void stopLoop(Minecraft mc) {
        score.finish();
        mc.getSoundManager().stop(score);
        score = null;
    }

    private static void reset(Minecraft mc) {
        if (score != null) stopLoop(mc);
        intermission = false;
        scene = null;
        kingId = -1;
        scanDelay = retryDelay = 0;
    }

    private static final class Loop extends AbstractTickableSoundInstance {
        final int phase;
        boolean releasing;

        Loop(int phase) {
            super((phase == TURN ? RoyalSounds.TURN : phase == 2 ? RoyalSounds.MADNESS : RoyalSounds.REIGN).get(),
                    SoundSource.MUSIC, SoundInstance.createUnseededRandom());
            this.phase = phase;
            relative = true;
            attenuation = SoundInstance.Attenuation.NONE;
            looping = true;
            delay = 0;
            volume = phase == 1 ? .01f : .80f;
        }

        @Override public void tick() {
            if (!releasing) volume = Math.min(.8f, volume + .04f);
            else if (volume > .08f) volume -= .08f;
            else finish();
        }

        void finish() {
            volume = 0;
            stop();
        }
    }
}
