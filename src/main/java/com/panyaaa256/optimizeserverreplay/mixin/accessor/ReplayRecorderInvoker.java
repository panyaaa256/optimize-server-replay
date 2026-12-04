package com.panyaaa256.optimizeserverreplay.mixin.accessor;

import net.casual.arcade.replay.io.writer.ReplayWriter;
import net.casual.arcade.replay.recorder.ReplayRecorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(value = ReplayRecorder.class, remap = false)
public interface ReplayRecorderInvoker {
	@Invoker("getWriter")
	ReplayWriter osr$getWriter();
}
