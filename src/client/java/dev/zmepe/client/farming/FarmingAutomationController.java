package dev.zmepe.client.farming;

import java.util.Locale;
import dev.zmepe.client.mixin.AbstractSignEditScreenAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;

/** V5 farming helpers: Mousemat rotation, Sprayonator use, nearby pest vacuuming and loadouts. */
public final class FarmingAutomationController {
    private enum State { IDLE, MOUSEMAT_OPEN, MOUSEMAT_CLOSE, MOUSEMAT_SNAP, SPRAY_SELECT, SPRAY_USE, SPRAY_RESTORE, PEST_LOADOUT, PEST_VACUUM, PEST_KILL, PEST_RESTORE }
    private static final long CLICK_COOLDOWN_MS=3050, SPRAY_COOLDOWN_MS=5000;
    private static final double PEST_RANGE_SQ=12.5*12.5;
    private final FarmingLoadoutHandler loadouts=new FarmingLoadoutHandler();
    private State state=State.IDLE;
    private int ticks, retries, originalSlot=-1;
    private long lastClickAt, nextSprayAt;
    private float targetYaw,targetPitch,restoreYaw,restorePitch;
    private Entity pest;

    public void reset() {
        release(Minecraft.getInstance());
        restoreSlot(Minecraft.getInstance());
        loadouts.reset(); state=State.IDLE; ticks=retries=0; pest=null;
    }

    public boolean rotateTo(Minecraft mc, LocalPlayer player, float yaw, float pitch) {
        targetYaw=wrap(yaw); targetPitch=Math.max(-90,Math.min(90,pitch));
        if(!dev.zmepe.client.farming.FarmingServices.options().useMousemat){apply(player,targetYaw,targetPitch);return true;}
        if(at(player,targetYaw,targetPitch))return true;
        int slot=find(player,"Squeaky Mousemat");
        if(slot<0){msg(player,"§cUse Mousemat is enabled, but no Squeaky Mousemat is in your hotbar.");return false;}
        originalSlot=player.getInventory().getSelectedSlot(); player.getInventory().setSelectedSlot(slot);
        state=State.MOUSEMAT_OPEN;ticks=0;retries=0;release(mc);return true;
    }

    public boolean selectFarmingLoadout(Minecraft mc) {
        int slot = hasNearbyListedVisitor(mc) ? FarmingServices.options().visitorLoadoutSlot
                : FarmingLoadoutHandler.activeFarmingSlot(mc, FarmingServices.options().pestSpawnSwapCooldown);
        return loadouts.select(mc, slot);
    }

    private static boolean hasNearbyListedVisitor(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.getConnection() == null) return false;
        java.util.List<String> visitors = new java.util.ArrayList<>();
        boolean reading = false;
        for (var info : mc.getConnection().getOnlinePlayers()) {
            String line = (info.getTabListDisplayName() == null ? info.getProfile().name()
                    : info.getTabListDisplayName().getString()).replaceAll("§[0-9A-FK-ORa-fk-or]", "").trim();
            if (line.contains("Visitors:")) { reading = true; continue; }
            if (!reading) continue;
            if (line.isEmpty() || line.contains("Next Visitor")) break;
            visitors.add(line.replaceFirst("\\s*NEW!$", "").trim());
        }
        if (visitors.isEmpty()) return false;
        for (Entity entity : mc.level.getEntitiesOfClass(ArmorStand.class,
                mc.player.getBoundingBox().inflate(7.0), Entity::isAlive)) {
            if (entity.getCustomName() == null) continue;
            String name = entity.getCustomName().getString().replaceAll("§[0-9A-FK-ORa-fk-or]", "").trim();
            if (visitors.stream().anyMatch(visitor -> name.equalsIgnoreCase(visitor)
                    || name.toLowerCase(Locale.ROOT).contains(visitor.toLowerCase(Locale.ROOT)))) return true;
        }
        return false;
    }

    public boolean trySprayonator(Minecraft mc,LocalPlayer player) {
        if(!FarmingServices.options().useSprayonator || state!=State.IDLE || System.currentTimeMillis()<nextSprayAt || !noSpray(mc))return false;
        int slot=find(player,"Sprayonator"); if(slot<0)return false;
        originalSlot=player.getInventory().getSelectedSlot(); player.getInventory().setSelectedSlot(slot);
        state=State.SPRAY_SELECT;ticks=3;release(mc);return true;
    }

    public boolean tick(Minecraft mc,LocalPlayer player) {
        if(state==State.IDLE) {
            if(mc.gui.screen()!=null){release(mc);return false;}
            if(FarmingServices.options().killNearbyPests) {
                Entity target=nearestPest(mc,player);
                if(target!=null){pest=target;restoreYaw=player.getYRot();restorePitch=player.getXRot();originalSlot=player.getInventory().getSelectedSlot();state=State.PEST_LOADOUT;release(mc);return true;}
            }
            return false;
        }
        if(state==State.MOUSEMAT_OPEN) {
            release(mc);
            if(mc.gui.screen() instanceof AbstractSignEditScreen screen) {
                String[] lines=((AbstractSignEditScreenAccessor)screen).zmepe$getMessages();
                if(lines!=null && lines.length>=4){lines[0]=String.format(Locale.ROOT,"%.2f",targetYaw);lines[3]=String.format(Locale.ROOT,"%.2f",targetPitch);mc.gui.setScreen(null);state=State.MOUSEMAT_CLOSE;ticks=2;}
                return true;
            }
            if(ticks==0){mc.options.keyUse.setDown(true);ticks=1;}
            else {mc.options.keyUse.setDown(false);ticks=0;if(++retries>40){msg(player,"§cMousemat sign editor did not open.");finishMousemat(mc,player);}}
            return true;
        }
        if(state==State.MOUSEMAT_CLOSE) {
            mc.options.keyUse.setDown(false);releaseMovement(mc);
            if(mc.gui.screen()!=null)return true;
            if(ticks-->0)return true;
            state=State.MOUSEMAT_SNAP;return true;
        }
        if(state==State.MOUSEMAT_SNAP) {
            release(mc);
            if(at(player,targetYaw,targetPitch)){finishMousemat(mc,player);return false;}
            long wait=lastClickAt+CLICK_COOLDOWN_MS-System.currentTimeMillis();
            if(wait>0 && retries>0){ticks=Math.max(1,(int)Math.ceil(wait/50.0));retries=0;return true;}
            if(ticks-->0)return true;
            mc.options.keyAttack.setDown(true);lastClickAt=System.currentTimeMillis();ticks=1;
            if(++retries>12){msg(player,"§cMousemat did not apply the requested rotation.");finishMousemat(mc,player);}
            return true;
        }
        if(state==State.SPRAY_SELECT) {
            release(mc);if(ticks-->0)return true;
            mc.options.keyUse.setDown(true);state=State.SPRAY_USE;ticks=1;return true;
        }
        if(state==State.SPRAY_USE) {
            mc.options.keyUse.setDown(false);if(ticks-->0)return true;
            state=State.SPRAY_RESTORE;ticks=2;return true;
        }
        if(state==State.SPRAY_RESTORE) {
            release(mc);if(ticks-->0)return true;
            restoreSlot(mc);nextSprayAt=System.currentTimeMillis()+SPRAY_COOLDOWN_MS;state=State.IDLE;return false;
        }
        if(state==State.PEST_LOADOUT) {
            release(mc);if(!loadouts.select(mc,FarmingServices.options().pestKillingLoadoutSlot))return true;
            state=State.PEST_VACUUM;
        }
        if(state==State.PEST_VACUUM) {
            int vacuum=find(player,"Vacuum");
            if(vacuum<0){msg(player,"§cNearby pest detected, but no Vacuum is in your hotbar.");state=State.PEST_RESTORE;return true;}
            player.getInventory().setSelectedSlot(vacuum);ticks=2;state=State.PEST_KILL;return true;
        }
        if(state==State.PEST_KILL) {
            releaseMovement(mc);
            if(ticks-->0)return true;
            if(pest==null || !pest.isAlive() || distance(player,pest)>PEST_RANGE_SQ){mc.options.keyUse.setDown(false);state=State.PEST_RESTORE;return true;}
            aim(player,pest);mc.options.keyUse.setDown(true);return true;
        }
        if(state==State.PEST_RESTORE) {
            release(mc);
            if(!loadouts.select(mc,FarmingServices.options().farmingLoadoutSlot))return true;
            restoreSlot(mc);pest=null;state=State.IDLE;
            if(FarmingServices.options().useMousemat)rotateTo(mc,player,restoreYaw,restorePitch);else apply(player,restoreYaw,restorePitch);
            return state!=State.IDLE;
        }
        return true;
    }

    private void finishMousemat(Minecraft mc,LocalPlayer player){state=State.IDLE;restoreSlot(mc);apply(player,targetYaw,targetPitch);ticks=retries=0;}
    private static boolean noSpray(Minecraft mc){
        if(mc.getConnection()==null)return false;
        for(var info:mc.getConnection().getOnlinePlayers()){
            String line=(info.getTabListDisplayName()==null?info.getProfile().name():info.getTabListDisplayName().getString()).replaceAll("§[0-9A-FK-ORa-fk-or]","");
            if(line.matches(".*\\bSpray:\\s*None\\b.*"))return true;
        }return false;
    }
    private static Entity nearestPest(Minecraft mc,LocalPlayer player){
        Entity best=null;double min=PEST_RANGE_SQ;
        for(Entity e:mc.level.getEntitiesOfClass(Entity.class,player.getBoundingBox().inflate(12.5),Entity::isAlive)){
            String n=e.getName().getString();if(!n.contains("Silverfish")&&!n.contains("Bat"))continue;
            double d=distance(player,e);if(d<=min){min=d;best=e;}
        }return best;
    }
    private static int find(LocalPlayer p,String name){for(int i=0;i<9;i++){ItemStack s=p.getInventory().getItem(i);if(!s.isEmpty()&&s.getHoverName().getString().contains(name))return i;}return -1;}
    private void restoreSlot(Minecraft mc){if(mc.player!=null&&originalSlot>=0&&originalSlot<9)mc.player.getInventory().setSelectedSlot(originalSlot);originalSlot=-1;}
    private static double distance(LocalPlayer p,Entity e){double x=e.getX()-p.getX(),y=e.getY()-p.getY(),z=e.getZ()-p.getZ();return x*x+y*y+z*z;}
    private static void aim(LocalPlayer p,Entity e){double x=e.getX()-p.getX(),y=e.getEyeY()-p.getEyeY(),z=e.getZ()-p.getZ(),h=Math.sqrt(x*x+z*z);float yaw=(float)(Math.toDegrees(Math.atan2(z,x))-90),pitch=(float)-Math.toDegrees(Math.atan2(y,h));apply(p,yaw,pitch);}
    private static void apply(LocalPlayer p,float yaw,float pitch){p.setYRot(yaw);p.setYHeadRot(yaw);p.setYBodyRot(yaw);p.setXRot(pitch);}
    private static boolean at(LocalPlayer p,float yaw,float pitch){return Math.abs(wrap(p.getYRot()-yaw))<0.01f&&Math.abs(p.getXRot()-pitch)<0.01f;}
    private static float wrap(float y){y%=360;if(y>=180)y-=360;if(y< -180)y+=360;return y;}
    private static void release(Minecraft mc){mc.options.keyUse.setDown(false);releaseMovement(mc);}
    private static void releaseMovement(Minecraft mc){mc.options.keyAttack.setDown(false);mc.options.keyLeft.setDown(false);mc.options.keyRight.setDown(false);mc.options.keyUp.setDown(false);mc.options.keyDown.setDown(false);}
    private static void msg(LocalPlayer p,String s){p.sendSystemMessage(net.minecraft.network.chat.Component.literal("§b[zmepe] §f"+s));}
}
