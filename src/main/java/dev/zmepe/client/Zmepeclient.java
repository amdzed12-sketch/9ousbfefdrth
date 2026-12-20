package dev.zmepe.client;

import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Shared constants. This class is not an entrypoint. */
public final class Zmepeclient {
	public static final String MOD_ID = "zmepeclient";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private Zmepeclient() {
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath(MOD_ID, path);
	}
}
