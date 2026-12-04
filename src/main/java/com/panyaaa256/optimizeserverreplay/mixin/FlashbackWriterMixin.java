package com.panyaaa256.optimizeserverreplay.mixin;

import com.panyaaa256.optimizeserverreplay.RecordingFilterHolder;
import com.panyaaa256.optimizeserverreplay.config.FilterConfig;
import com.panyaaa256.optimizeserverreplay.save.ChunkedWriterHolder;
import com.panyaaa256.optimizeserverreplay.save.FlashbackWriterHolder;
import com.panyaaa256.optimizeserverreplay.save.ReplayZip;
import com.panyaaa256.optimizeserverreplay.save.StreamingZip;
import net.casual.arcade.replay.io.writer.flashback.FlashbackChunkedWriter;
import net.casual.arcade.replay.io.writer.flashback.FlashbackWriter;
import net.casual.arcade.replay.recorder.ReplayRecorder;
import net.casual.arcade.replay.util.FileUtils;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.nio.file.Path;
import java.util.zip.Deflater;

@Mixin(value = FlashbackWriter.class, remap = false)
public abstract class FlashbackWriterMixin implements FlashbackWriterHolder {
	@Shadow
	@Final
	private FlashbackChunkedWriter writer;

	@Shadow
	public abstract ReplayRecorder getRecorder();

	// A new replay chunk starts with a snapshot of the world, which the batched block
	// updates have to come before, and which adds every entity again.
	@Inject(method = "startNewReplayChunk", at = @At("HEAD"))
	private void osr$onStartNewReplayChunk(CallbackInfo ci) {
		((RecordingFilterHolder) this.getRecorder()).osr$onNewReplayChunk();
	}

	// The local function that saves the recording in close(), which runs on the writer thread.
	@Redirect(
		method = "close_VtjQ1oo$lambda$0$write",
		at = @At(value = "INVOKE", target = "Lnet/casual/arcade/replay/util/FileUtils;zip(Ljava/nio/file/Path;Ljava/nio/file/Path;)V")
	)
	private static void osr$onZip(FileUtils utils, Path source, Path output, FlashbackWriter writer) throws IOException {
		StreamingZip zip = ((FlashbackWriterHolder) (Object) writer).osr$streamingZip();
		if (zip != null) {
			zip.finish(output);
			return;
		}

		FilterConfig config = ((RecordingFilterHolder) writer.getRecorder()).osr$config();
		// Nothing differs from how Arcade saves, so leave it to Arcade.
		if (config == null || (!config.optimizeSaving() && config.zipCompressionLevel() == Deflater.BEST_SPEED)) {
			utils.zip(source, output);
			return;
		}
		ReplayZip.zip(source, output, config.zipCompressionLevel(), config.optimizeSaving());
	}

	@Override
	public void osr$skipChunkCacheSync() {
		this.osr$writer().osr$skipChunkCacheSync();
	}

	@Override
	public void osr$zipWhileRecording(int level) {
		this.osr$writer().osr$zipWhileRecording(level);
	}

	@Override
	public @Nullable StreamingZip osr$streamingZip() {
		return this.osr$writer().osr$streamingZip();
	}

	@Override
	public void osr$keepChunkCacheOpen() {
		this.osr$writer().osr$keepChunkCacheOpen();
	}

	@Override
	public void osr$streamReplayChunks() {
		this.osr$writer().osr$streamReplayChunks();
	}

	@Override
	public void osr$releaseAfterFailedSave() {
		this.osr$writer().osr$releaseAfterFailedSave();
	}

	@Override
	public void osr$setReplayName(String name) {
		this.osr$writer().osr$setReplayName(name);
	}

	@Unique
	private ChunkedWriterHolder osr$writer() {
		return (ChunkedWriterHolder) (Object) this.writer;
	}
}
