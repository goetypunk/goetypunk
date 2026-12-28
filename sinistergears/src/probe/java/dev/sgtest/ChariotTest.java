package dev.sgtest;

import dev.sinistergears.CourtPiece;
import dev.sinistergears.CourtServant;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;

import java.util.*;

/** Observe real health, velocity and apex after contact, including diagonal passes. */
final class ChariotTest {
    private static final UUID VISITOR = UUID.fromString("12345000-0000-0000-0000-000000000057");
    private static final UUID FTB = UUID.fromString("12345000-0000-0000-0000-000000000058");
    private static final UUID PAC = UUID.fromString("12345000-0000-0000-0000-000000000059");
    private final ServerLevel level;
    private final ServerPlayer owner;
    private final Vec3 origin;
    private final List<Mob> actors = new ArrayList<>();
    private final Map<Mob,Vec3> first = new LinkedHashMap<>();
    private final Map<Mob,Double> peak = new HashMap<>();
    private Vec3 forward, side;
    private Mob left, mid, right, mark, villager, pet, ally, stranger, teamPet, partyPet;
    private CourtServant ram;
    private int success;
    private Object ftbTeam, pacManager, party;
    private boolean newParty;
    private PlayerTeam squad;
    private boolean newTeam;

    ChariotTest(ServerLevel level,ServerPlayer owner,BlockPos stage) {
        this.level=level;
        this.owner=owner;
        origin=Vec3.atBottomCenterOf(stage);
    }
    private void check(boolean ok,String message) { if(!ok) throw new AssertionError(message); }
    private void log(String message) { System.out.println("SG RIDE "+message); }
    boolean passed() { return success==4; }

    private <T extends Mob> T body(EntityType<T> type,double along,double across,double resistance) {
        T mob=Objects.requireNonNull(type.create(level));
        var pos=origin.add(forward.scale(along)).add(side.scale(across));
        mob.moveTo(pos.x,pos.y,pos.z,180,0);
        // NoAI would also disable travel and gravity. Keep physical motion but no input.
        mob.removeAllGoals(g -> true);
        mob.targetSelector.removeAllGoals(g -> true);
        mob.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0);
        mob.setPersistenceRequired();
        mob.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        mob.getAttribute(Attributes.ARMOR).setBaseValue(0);
        mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(resistance);
        mob.setHealth(200);
        check(level.addFreshEntity(mob),"contact actor");
        actors.add(mob);
        return mob;
    }
    private Mob wolf(UUID keeper,double dist,double across) {
        var wolf=body(EntityType.WOLF,dist,across,0);
        wolf.setTame(true);
        wolf.setOwnerUUID(keeper);
        wolf.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        wolf.setHealth(200);
        return wolf;
    }
    private void aim(Vec3 unit) {
        forward=unit;
        side=new Vec3(forward.z,0,-forward.x);
        first.clear();peak.clear();
    }
    private void charge() {
        ram=Objects.requireNonNull(CourtPiece.CHARIOT.type.get().create(level));
        ram.setTrueOwner(owner);
        ram.setFollowing();
        // The separate COLUMN test uses natural targeting. This fixture needs one
        // consistent far mark for comparing the three contacts in the same pass.
        ram.targetSelector.removeAllGoals(g -> true);
        ram.moveTo(origin.x,origin.y,origin.z,(float)Math.toDegrees(Math.atan2(-forward.x,forward.z)),0);
        ram.setOnGround(true);
        check(level.addFreshEntity(ram),"ram spawn");
        ram.setTarget(mark);
        ram.setPriorityTarget(mark);
    }
    private void observe() {
        if (ram!=null && !ram.isRemoved() && ram.actionAge(0)==0 &&
                (ram.action()==CourtServant.CHARGE || ram.action()==CourtServant.IMPACT))
            log("LANE "+ram.action()+" target "+(ram.getTarget()==mark)+" "+ram.position().subtract(origin));
        for(var mob:actors) {
            if(mob.getHealth()<200) first.putIfAbsent(mob,mob.getDeltaMovement());
            peak.merge(mob,mob.getY()-origin.y,Math::max);
        }
    }
    private void clear() {
        if(ram!=null)ram.discard();
        for(var mob:actors)mob.discard();
        actors.clear();
    }
    private void motion(boolean diagonal) {
        aim(diagonal?new Vec3(.6,0,.8):new Vec3(0,0,1));
        if(diagonal) {
            left=body(EntityType.HUSK,5.6,-1.12,0);
            mid=body(EntityType.HUSK,5.6,0,0);
            right=body(EntityType.HUSK,5.6,1.12,0);
            mark=body(EntityType.HUSK,10,0,1);
        } else {
            left=body(EntityType.HUSK,3.6,0,0);
            mid=body(EntityType.HUSK,6.8,0,.5);
            right=mark=body(EntityType.HUSK,10,0,1);
        }
        charge();
    }
    private void velocities(boolean diagonal) {
        var a=first.get(left);var b=first.get(mid);var c=first.get(right);
        log("MEASURE "+(diagonal?"diagonal":"resistance")+" velocity "+a+", "+b+", "+c+
                " apex "+peak.get(left)+", "+peak.get(mid)+", "+peak.get(right));
        log("MEASURE HP "+actors.stream().map(Mob::getHealth).toList()+" cart "+ram.position().subtract(origin));
        check(a!=null && b!=null && c!=null,"missing impact vector");
        for(var mob:actors)check(mob.getHealth()==172,"per-pass base damage "+mob.getHealth());
        if(diagonal) {
            check(a.dot(side)<-.36 && c.dot(side)>.36 && Math.abs(b.dot(side))<.08,"signed fender angles");
            check(a.dot(forward)>.2 && b.dot(forward)>.65 && c.dot(forward)>.2,"forward momentum");
            check(a.y>.22 && c.y>.22 && b.y>Math.max(a.y,c.y)+.08,"edge impacts lower");
            check(Math.abs(a.y-c.y)<.06 && Math.abs(a.dot(side)+c.dot(side))<.08,"asymmetry");
            check(peak.get(mid)>peak.get(left) && peak.get(mid)>peak.get(right),"edge apex");
            log("FENDERS PASS diagonal 3:4 lane, left and right deflect outward, centre flies higher");
        } else {
            check(a.y>.55 && b.y>.26 && c.y<=.01,"vertical launch");
            check(Math.abs(b.y*2-a.y)<.06 && Math.abs(b.z*2-a.z)<.06 && Math.abs(c.z)<.05,"impulse resistance");
            check(peak.get(left)>peak.get(mid) && peak.get(mid)>.25 && peak.get(right)<.05,"resistant apex");
            log("LIFT PASS 0/50/100% resistance, full/half/no impulse, 28 damage each");
        }
        success++;
    }
    private void setupParties() throws ReflectiveOperationException {
        var api=Class.forName("dev.ftb.mods.ftbteams.api.FTBTeamsAPI").getMethod("api");
        Object ftb=api.getReturnType().getMethod("getManager").invoke(api.invoke(null));
        var method=Class.forName("dev.ftb.mods.ftbteams.api.TeamManager").getMethod("getTeamForPlayerID",UUID.class);
        ftbTeam=((Optional<?>)method.invoke(ftb,owner.getUUID())).orElseThrow();
        Class<?> rank=Class.forName("dev.ftb.mods.ftbteams.api.TeamRank");
        ftbTeam.getClass().getMethod("addMember",UUID.class,rank).invoke(ftbTeam,FTB,rank.getField("ALLY").get(null));
        var pac=Class.forName("xaero.pac.common.server.api.OpenPACServerAPI");
        pacManager=pac.getMethod("getPartyManager").invoke(pac.getMethod("get",MinecraftServer.class).invoke(null,level.getServer()));
        var pm=Class.forName("xaero.pac.common.server.parties.party.api.IPartyManagerAPI");
        party=pm.getMethod("getPartyByMember",UUID.class).invoke(pacManager,owner.getUUID());
        newParty=party==null;
        if(newParty)party=pm.getMethod("createPartyForOwner",net.minecraft.world.entity.player.Player.class).invoke(pacManager,owner);
        var type=Class.forName("xaero.pac.common.server.parties.party.api.IServerPartyAPI");
        var member=Class.forName("xaero.pac.common.parties.party.member.PartyMemberRank");
        type.getMethod("addMember",UUID.class,member,String.class).invoke(party,PAC,member.getField("MEMBER").get(null),"SGProbeAlly");
        check(pm.getMethod("getPartyByMember",UUID.class).invoke(pacManager,PAC)!=null,"PAC membership");
    }
    private void clearParties() throws ReflectiveOperationException {
        if(ftbTeam!=null)ftbTeam.getClass().getMethod("removeMember",UUID.class).invoke(ftbTeam,FTB);
        if(party!=null) {
            Class.forName("xaero.pac.common.server.parties.party.api.IServerPartyAPI")
                    .getMethod("removeMember",UUID.class).invoke(party,PAC);
            if(newParty)Class.forName("xaero.pac.common.server.parties.party.api.IPartyManagerAPI")
                    .getMethod("removePartyByOwner",UUID.class).invoke(pacManager,owner.getUUID());
        }
    }
    private void factions() throws ReflectiveOperationException {
        aim(new Vec3(0,0,1));
        var board=level.getScoreboard();
        squad=board.getPlayersTeam(owner.getScoreboardName());
        newTeam=squad==null;
        if(newTeam) {
            squad=board.addPlayerTeam("sgtest_lane");
            board.addPlayerToTeam(owner.getScoreboardName(),squad);
        }
        ally=body(EntityType.COW,2.7,-.72,0);
        board.addPlayerToTeam(ally.getScoreboardName(),squad);
        pet=wolf(owner.getUUID(),4.3,.65);
        villager=body(EntityType.VILLAGER,5.5,-.35,0);
        stranger=wolf(VISITOR,7.05,.72);
        if(Boolean.getBoolean("sg.packTest")) {
            setupParties();
            teamPet=wolf(FTB,8.85,-.6);
            partyPet=wolf(PAC,10.4,.74);
        }
        mark=body(EntityType.HUSK,12,0,1);
        charge();
    }
    private void protectedMembers() throws ReflectiveOperationException {
        try {
            log("FACTION HP "+actors.stream().map(Mob::getHealth).toList());
            check(pet.getHealth()==200 && ally.getHealth()==200 && peak.get(pet)<.05 && peak.get(ally)<.05,"ally launch");
            check(villager.getHealth()==172 && peak.get(villager)>.5,"villager missed");
            check(stranger.getHealth()<200 && peak.get(stranger)>.5,"foreign wolf immune");
            if(Boolean.getBoolean("sg.packTest")) {
                check(teamPet.getHealth()==200 && partyPet.getHealth()==200 &&
                        peak.get(teamPet)<.05 && peak.get(partyPet)<.05,"optional team hit");
                log("PARTIES PASS FTB ally and OpenPAC party member pets protected");
            }
            log("FACTION PASS allied cow and pet safe, villager and unrelated wolf struck and launched");
            success++;
        } finally {
            level.getScoreboard().removePlayerFromTeam(ally.getScoreboardName(),squad);
            if(newTeam)level.getScoreboard().removePlayerTeam(squad);
            clearParties();
        }
    }
    private void blocked() {
        aim(new Vec3(0,0,1));
        mid=body(EntityType.COW,4,0,0);
        mid.setInvulnerable(true);
        mark=body(EntityType.HUSK,9,0,1);
        charge();
    }
    void tick(int t) {
        try {
            if(t==0)motion(false);
            if(t==45)motion(true);
            if(t==101)factions();
            if(t==153)blocked();
            observe();
            if(t==40 || t==88) {
                try { velocities(t==88); } finally { clear(); }
            }
            if(t==145) {
                try { protectedMembers(); } finally { clear(); }
            }
            if(t==190) {
                try {
                    check(mid.getHealth()==200 && peak.get(mid)<.05 && mark.getHealth()==172,"failed damage should not launch");
                    log("DENIED PASS invulnerable bystander received neither damage nor launch");
                    success++;
                } finally { clear(); }
            }
        } catch(ReflectiveOperationException e) {
            throw new AssertionError("party test "+e,e);
        }
    }
}
