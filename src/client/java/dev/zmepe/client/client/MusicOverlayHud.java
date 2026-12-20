package dev.zmepe.client.client;

import com.froggylord.musicoverlay.config.ConfigManager;
import com.froggylord.musicoverlay.render.OverlayRenderer;
import dev.zmepe.client.module.ModuleCategory;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Music card and synced lyrics as a normal draggable/resizable Zmepe HUD element. */
final class MusicOverlayHud extends HudModule {
    MusicOverlayHud() {
        super("music_overlay", ModuleCategory.VISUALS, "Music Overlay",
                "Shows desktop music, album art, progress and synced lyrics.", 6, 92);
    }

    @Override
    int width(Font font) {
        return OverlayRenderer.hudWidth(font);
    }

    @Override
    int height(Font font) {
        return OverlayRenderer.hudHeight(font);
    }

    @Override
    void draw(GuiGraphicsExtractor g, Font font, int x, int y) {
        OverlayRenderer.renderHud(g, font, x, y);
    }

    @Override
    protected void onEnable() {
        ConfigManager.get().enabled = true;
        ConfigManager.save();
    }

    @Override
    protected void onDisable() {
        ConfigManager.get().enabled = false;
        ConfigManager.save();
    }
}
