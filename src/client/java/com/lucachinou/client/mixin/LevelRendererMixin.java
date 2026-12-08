package com.lucachinou.client.mixin;

import com.lucachinou.client.render.FirstPersonShadow;
import com.lucachinou.client.render.ShadowRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.SubmitNodeStorage;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Shadow;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.chunk.ChunkSectionsToRender;
import net.minecraft.client.renderer.feature.FeatureRenderDispatcher;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LevelRenderer.class)
public abstract class LevelRendererMixin {
	@Shadow
	@Final
	private GameRenderer gameRenderer;

	@Shadow
	@Final
	private it.unimi.dsi.fastutil.objects.ObjectArrayList<net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection> visibleSections;

	@Shadow
	private net.minecraft.client.renderer.ViewArea viewArea;

	@Shadow
	public abstract ChunkSectionsToRender prepareChunkRenders(org.joml.Matrix4fc modelView, boolean sortTranslucent);

	@Inject(method = "submitFeatures", at = @At("HEAD"))
	private void vibrantsVisuals$submitFirstPersonShadow(
		final LevelRenderState levelRenderState, final SubmitNodeCollector submitNodeCollector, final boolean renderOutline, final CallbackInfo ci
	) {
		if (submitNodeCollector instanceof SubmitNodeStorage storage) {
			FirstPersonShadow.submit(levelRenderState, storage, this.gameRenderer.useImprovedTransparency());
		}
	}

	/** The chunk draws are ready at this point, so the shadow map is drawn from them before the main pass. */
	@Inject(method = "addMainPass", at = @At("HEAD"))
	private void vibrantsVisuals$renderShadowMap(
		final FrameGraphBuilder frame,
		final FeatureRenderDispatcher.PreparedFrame featureFrame,
		final GpuBufferSlice terrainFog,
		final ChunkSectionsToRender chunkSectionsToRender,
		final boolean consistentDepthRequired,
		final CallbackInfo ci
	) {
		ChunkSectionsToRender shadowSections = this.vibrantsVisuals$pendingShadowSections != null ? this.vibrantsVisuals$pendingShadowSections : chunkSectionsToRender;
		this.vibrantsVisuals$pendingShadowSections = null;
		ShadowRenderer.render(shadowSections, featureFrame, terrainFog);
		// Normals are only read by the shadow and point light code, the other effects don't need this extra terrain pass
		if (com.lucachinou.client.VibrantsVisualsOptions.SHADOWS.get() || com.lucachinou.client.VibrantsVisualsOptions.HELD_LIGHT.get()
			|| com.lucachinou.client.VibrantsVisualsOptions.DYNAMIC_LIGHT.get() || com.lucachinou.client.VibrantsVisualsOptions.COLORED_LIGHT.get()) {
			com.lucachinou.client.render.NormalRenderer.render(chunkSectionsToRender, terrainFog);
		} else {
			// Otherwise the shader kept reading normals left over from an earlier frame
			com.lucachinou.client.render.NormalRenderer.deactivate();
		}
	}

	@org.spongepowered.asm.mixin.Unique
	private ChunkSectionsToRender vibrantsVisuals$pendingShadowSections;
	@org.spongepowered.asm.mixin.Unique
	private boolean vibrantsVisuals$preparingShadow;

	/**
	 * The camera's culled sections miss buildings behind or beside the player, whose shadows then vanished when turning the
	 * head. Before vanilla prepares its draws, the visible sections plus every compiled section within the shadow radius are
	 * prepared too. Running first, with a superset, keeps the shared index buffer from being resized under vanilla's draws.
	 */
	@Inject(method = {"prepareChunkRenders", "prepareChunkRendersIndirect"}, at = @At("HEAD"))
	private void vibrantsVisuals$prepareShadowSections(final org.joml.Matrix4fc modelView, final boolean sortTranslucent,
		final org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<ChunkSectionsToRender> cir) {
		if (this.vibrantsVisuals$preparingShadow || !com.lucachinou.client.VibrantsVisualsOptions.SHADOWS.get() || this.viewArea == null) {
			return;
		}
		net.minecraft.world.phys.Vec3 camera = this.gameRenderer.gameRenderState().levelRenderState.cameraRenderState.pos;
		double reach = ShadowRenderer.RADIUS + 16.0;
		java.util.List<net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection> saved = new java.util.ArrayList<>(this.visibleSections);
		java.util.Set<net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection> seen =
			java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
		seen.addAll(saved);
		for (net.minecraft.client.renderer.chunk.SectionRenderDispatcher.RenderSection section : this.viewArea.getSections()) {
			net.minecraft.core.BlockPos origin = section.getRenderOrigin();
			double dx = origin.getX() + 8.0 - camera.x, dz = origin.getZ() + 8.0 - camera.z;
			if (dx * dx + dz * dz <= reach * reach && section.getSectionMesh().hasRenderableLayers() && seen.add(section)) {
				this.visibleSections.add(section);
			}
		}
		this.vibrantsVisuals$preparingShadow = true;
		try {
			this.vibrantsVisuals$pendingShadowSections = this.prepareChunkRenders(modelView, false);
		} catch (RuntimeException e) {
			this.vibrantsVisuals$pendingShadowSections = null;
		} finally {
			this.vibrantsVisuals$preparingShadow = false;
			this.visibleSections.clear();
			this.visibleSections.addAll(saved);
		}
	}
}
