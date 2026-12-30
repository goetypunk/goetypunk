package dev.sinistergears;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.CustomizeGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.lang.ref.WeakReference;
import java.util.UUID;
import java.util.WeakHashMap;

/** The synced ServerBossEvent id belongs to just this encounter. Names,
 * language, custom name tags and other mods' boss bars are independent. */
@Mod.EventBusSubscriber(modid=SinisterGears.ID,value=Dist.CLIENT)
public final class CrownBar {
    private static final ResourceLocation FRAME=SinisterGears.id("textures/gui/gambit/crown_bar.png");
    private static final WeakHashMap<UUID,CrownBar> BARS=new WeakHashMap<>();
    private static final int[] IVORY={0xff236378,0xffbbffff,0xff72e6ec,0xff43c6d6,0xff2091ae,0xff196181,0xff133550};
    private static final int[] BLOOD={0xff893130,0xffffbf72,0xffff7850,0xffed4431,0xffbc242c,0xff8b1c28,0xff4a1521};
    private final WeakReference<Horologist> source;
    private float old=-1,ghost;
    private double last,hit;
    private CrownBar(Horologist entity){source=new WeakReference<>(entity);}
    static void track(UUID id,Horologist entity){BARS.put(id,new CrownBar(entity));}

    @SubscribeEvent public static void overlay(CustomizeGuiOverlayEvent.BossEventProgress event){
        var hud=BARS.get(event.getBossEvent().getId());
        if(hud==null)return;
        Horologist king=hud.source.get();
        var mc=Minecraft.getInstance();
        if(king==null || king.isRemoved() || king.level()!=mc.level || king.guise()!=4)return;
        event.setCanceled(true);
        if(king.sleeping() || mc.screen instanceof ClockScreen){
            event.setIncrement(0);
            return;
        }
        int width=event.getWindow().getGuiScaledWidth();
        float scale=Math.min(1f,(width-8)/256f);
        event.setIncrement(Mth.ceil(34*scale));
        GuiGraphics g=event.getGuiGraphics();
        g.pose().pushPose();
        g.pose().translate(Math.round((width-256*scale)*.5),Math.max(1,event.getY()-10),0);
        g.pose().scale(scale,scale,1);
        hud.draw(g,mc,king,king.tickCount+event.getPartialTick());
        g.pose().popPose();
    }

    private void draw(GuiGraphics g,Minecraft mc,Horologist king,double now){
        boolean late=king.round()==2;
        float max=Math.max(1,king.getMaxHealth()),hp=Mth.clamp(king.getHealth(),0,max),ratio=hp/max;
        if(old<0 || now<last)ghost=ratio;
        else if(ratio<old){
            hit=now;
            ghost=Math.max(ghost,old);
        }else if(now>hit+4)ghost=Math.max(ratio,ghost-(float)(now-last)*.012f);
        old=ratio;
        last=now;
        g.blit(FRAME,0,0,0,late?32:0,256,32,256,64);
        int edge=28+Mth.ceil(200*ratio),after=28+Mth.ceil(200*ghost);
        if(after>edge)g.fill(edge,16,after,23,late?0xffde9462:0xffe6c690);
        int[] stops=late?BLOOD:IVORY;
        if(edge>28){
            for(int i=0;i<7;i++)g.fill(28,16+i,edge,17+i,stops[i]);
            for(int x=38;x<edge;x+=10)g.fill(x,19,x+1,23,0x5520141b);
            g.fill(edge-1,16,edge,23,0xffffedb3);
        }
        g.fill(127,16,129,23,0xff472729);
        g.fill(128,16,129,23,0xffffcf73);
        String digits=Mth.ceil(hp)+" / "+Mth.ceil(max);
        int space=mc.font.width(digits);
        String name=king.getName().getString()+" · "+Gambit.line(late?"reign2":"reign1").getString();
        int room=156-space;
        if(mc.font.width(name)>room)name=mc.font.plainSubstrByWidth(name,room-6)+"…";
        g.drawString(mc.font,name,48,4,late?0xffffba85:0xffffe8b6,true);
        g.drawString(mc.font,digits,208-space,4,late?0xffff9370:0xffa7fafa,true);
    }
}
