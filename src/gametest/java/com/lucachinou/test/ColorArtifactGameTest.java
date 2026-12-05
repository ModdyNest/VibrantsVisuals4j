package com.lucachinou.test;

import com.lucachinou.client.VibrantsVisualsOptions;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;

/** Reproduces the colored patches: one effect at a time, from several camera angles. */
public class ColorArtifactGameTest implements FabricClientGameTest {
	private static final String[] EFFECTS = {"none", "toneMapping", "bloom", "shadows", "volumetricFog"};

	@Override
	public void runTest(final ClientGameTestContext context) {
		try (TestSingleplayerContext world = context.worldBuilder().create()) {
			world.getServer().runCommand("time set midnight");
			world.getServer().runCommand("gamerule advance_time false");
			world.getServer().runCommand("gamerule spawn_mobs false");
			world.getServer().runCommand("fill ~-12 ~-1 ~-12 ~12 ~-1 ~12 white_concrete");
			world.getServer().runCommand("fill ~-12 ~ ~-12 ~12 ~12 ~12 air");
			world.getServer().runCommand("fill ~-12 ~ ~8 ~12 ~8 ~8 purple_wool");
			world.getServer().runCommand("fill ~-4 ~2 ~7 ~4 ~6 ~7 white_concrete");
			world.getServer().runCommand("fill ~-12 ~ ~-6 ~-8 ~6 ~4 light_blue_concrete");
			world.getServer().runCommand("fill ~8 ~ ~-6 ~12 ~6 ~4 yellow_concrete");
			world.getServer().runCommand("setblock ~3 ~ ~3 lantern");
			world.getServer().runCommand("setblock ~-3 ~ ~3 soul_lantern");
			context.waitTicks(100);

			float[][] angles = {{0, 0}, {30, 10}, {-40, -15}, {170, 5}};
			for (String effect : EFFECTS) {
				context.runOnClient(client -> VibrantsVisualsOptions.enableOnly(effect));
				for (int a = 0; a < angles.length; a++) {
					float yaw = angles[a][0], pitch = angles[a][1];
					context.runOnClient(client -> client.player.snapTo(client.player.getX(), client.player.getY(), client.player.getZ(), yaw, pitch));
					context.waitTicks(5);
					context.takeScreenshot("vv_" + effect + "_a" + a);
				}
			}
		}
	}
}
