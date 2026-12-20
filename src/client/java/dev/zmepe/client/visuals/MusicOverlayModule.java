package dev.zmepe.client.visuals;

import com.froggylord.musicoverlay.config.ConfigManager;

import dev.zmepe.client.module.ModuleCategory;
import dev.zmepe.client.module.ZmepeModule;

/** Controls the integrated music overlay without stopping its media-session bridge. */
public final class MusicOverlayModule extends ZmepeModule {
	public MusicOverlayModule() {
		super("music_overlay", ModuleCategory.VISUALS, "Music Overlay",
			"Shows the current desktop music, album art, progress and synced lyrics.");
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
