package goetypunk.irons;

import java.util.List;
import java.util.Set;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.mixin.extensibility.IRemapper;

/** The Forge 2.5.1 artifact also left three @Shadow members in official names.
 * Mixin resolves these separately from the injection point reference map. */
public final class ForgeNames implements IMixinConfigPlugin, IRemapper {
    @Override public void onLoad(String pkg) {
        MixinEnvironment.getDefaultEnvironment().getRemappers().add(this);
    }

    @Override public String mapFieldName(String owner, String name, String desc) {
        if ("net/minecraft/world/entity/Entity".equals(owner)
                && "remainingFireTicks".equals(name) && "I".equals(desc)) return "f_19831_";
        if ("net/minecraft/server/network/ServerGamePacketListenerImpl".equals(owner)
                && "player".equals(name) && "Lnet/minecraft/server/level/ServerPlayer;".equals(desc)) return "f_9743_";
        return name;
    }

    @Override public String mapMethodName(String owner, String name, String desc) {
        if ("net/minecraft/world/entity/Entity".equals(owner)
                && "getSharedFlag".equals(name) && "(I)Z".equals(desc)) return "m_20291_";
        return name;
    }

    @Override public String map(String name) { return name; }
    @Override public String unmap(String name) { return name; }
    @Override public String mapDesc(String desc) { return desc; }
    @Override public String unmapDesc(String desc) { return desc; }
    @Override public String getRefMapperConfig() { return null; }
    @Override public boolean shouldApplyMixin(String target, String mixin) { return true; }
    @Override public void acceptTargets(Set<String> mine, Set<String> others) {}
    @Override public List<String> getMixins() { return List.of(); }
    @Override public void preApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
    @Override public void postApply(String target, ClassNode node, String mixin, IMixinInfo info) {}
}
