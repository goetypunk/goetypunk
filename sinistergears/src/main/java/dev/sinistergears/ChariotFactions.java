package dev.sinistergears;

import com.Polarice3.Goety.api.entities.IOwned;
import com.Polarice3.Goety.utils.MobUtil;
import com.mojang.logging.LogUtils;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;

import java.util.Optional;
import java.util.UUID;

/** A ram is aimed at an enemy, but its wheels hit anyone outside the master's faction. */
final class ChariotFactions {
    private ChariotFactions() {}

    static boolean sameParty(Player first,Player second) {
        return Parties.friendly(first.getServer(), first.getUUID(), second.getUUID());
    }

    static boolean canHit(CourtServant ram, LivingEntity victim) {
        if (ram == victim || !victim.isAlive() || victim.isSpectator() || !victim.isAttackable()
                || victim instanceof ArmorStand || victim.level() != ram.level()
                || ram.isPassengerOfSameVehicle(victim)) return false;
        UUID owner = ram.getOwnerId();
        LivingEntity master = ram.getTrueOwner();
        if (victim instanceof Player player && (player.isCreative() || player.getAbilities().invulnerable
                || master instanceof Player sender && (!player.getServer().isPvpAllowed()
                || !sender.canHarmPlayer(player)))) return false;
        if (friendly(ram, master, owner, victim)) return false;
        if (owner == null) return true;
        // A pet may be loaded while its owner is offline or in another dimension.
        UUID other = null;
        if (victim instanceof Player) other = victim.getUUID();
        if (victim instanceof OwnableEntity pet) {
            other = pet.getOwnerUUID();
            if (owner.equals(other)) return false;
            LivingEntity keeper = pet.getOwner();
            if (keeper != null && friendly(ram, master, owner, keeper)) return false;
        }
        if (victim instanceof IOwned servant) {
            if (owner.equals(servant.getOwnerId())) return false;
            var keeper = servant.getMasterOwner();
            if (keeper != null) {
                if (friendly(ram, master, owner, keeper)) return false;
                other = keeper.getUUID();
            } else if (servant.getOwnerId() != null) other = servant.getOwnerId();
        }
        return other == null || !Parties.friendly(ram.getServer(), owner, other);
    }

    private static boolean friendly(CourtServant ram, LivingEntity master, UUID owner, LivingEntity target) {
        return target == ram || target.getUUID().equals(owner)
                || ram.isAlliedTo(target) || MobUtil.areAllies(ram, target)
                || master != null && (master == target || master.isAlliedTo(target) || MobUtil.areAllies(master, target));
    }

    /** Resolve optional public APIs once. Look up live membership at contact time, never cache a party. */
    private static final class Parties {
        private static final Logger LOG = LogUtils.getLogger();
        private interface Check {
            boolean allied(MinecraftServer server, UUID a, UUID b) throws ReflectiveOperationException;
        }
        private static final Check NONE = (server, a, b) -> false;
        private static final Check FTB = ftb();
        private static final Check PAC = pac();
        private static boolean warned;

        static boolean friendly(MinecraftServer server, UUID a, UUID b) {
            if (a.equals(b)) return true;
            if (server == null) return false;
            return test(FTB, server, a, b) || test(PAC, server, a, b);
        }
        private static boolean test(Check check, MinecraftServer server, UUID a, UUID b) {
            try {
                return check.allied(server, a, b);
            } catch (ReflectiveOperationException | RuntimeException | LinkageError error) {
                if (!warned) LOG.warn("Could not check an optional party API for chariot impact", error);
                warned = true;
                return false;
            }
        }
        private static Check ftb() {
            try {
                var api = Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
                var loaded = api.getReturnType().getMethod("isManagerLoaded");
                var manager = api.getReturnType().getMethod("getManager");
                var same = manager.getReturnType().getMethod("arePlayersInSameTeam", UUID.class, UUID.class);
                var team = manager.getReturnType().getMethod("getTeamForPlayerID", UUID.class);
                var rank = Class.forName("dev.ftb.mods.ftbteams.api.Team").getMethod("getRankForPlayer", UUID.class);
                return (server, a, b) -> {
                    var instance = api.invoke(null);
                    if (!Boolean.TRUE.equals(loaded.invoke(instance))) return false;
                    var teams = manager.invoke(instance);
                    if (Boolean.TRUE.equals(same.invoke(teams, a, b))) return true;
                    Object group = ((Optional<?>)team.invoke(teams, a)).orElse(null);
                    if (group == null) return false;
                    // Being invited alone does not make a player an ally.
                    return rank.invoke(group, b) instanceof Enum<?> r && switch (r.name()) {
                        case "ALLY", "MEMBER", "OFFICER", "OWNER" -> true;
                        default -> false;
                    };
                };
            } catch (ClassNotFoundException absent) {
                return NONE;
            } catch (ReflectiveOperationException | LinkageError error) {
                LOG.warn("Unsupported FTB Teams API for chariot impact", error);
                return NONE;
            }
        }
        private static Check pac() {
            try {
                var api = Class.forName("xaero.pac.common.server.api.OpenPACServerAPI")
                        .getMethod("get", MinecraftServer.class);
                var manager = api.getReturnType().getMethod("getPartyManager");
                var party = manager.getReturnType().getMethod("getPartyByMember", UUID.class);
                var id = party.getReturnType().getMethod("getId");
                var ally = party.getReturnType().getMethod("isAlly", UUID.class);
                return (server, a, b) -> {
                    var instance = api.invoke(null, server);
                    if (instance == null) return false;
                    var parties = manager.invoke(instance);
                    if (parties == null) return false;
                    var from = party.invoke(parties, a);
                    var to = party.invoke(parties, b);
                    if (from == null || to == null) return false;
                    var idB = id.invoke(to);
                    return id.invoke(from).equals(idB) || Boolean.TRUE.equals(ally.invoke(from, idB));
                };
            } catch (ClassNotFoundException absent) {
                return NONE;
            } catch (ReflectiveOperationException | LinkageError error) {
                LOG.warn("Unsupported Open Parties and Claims API for chariot impact", error);
                return NONE;
            }
        }
    }
}
