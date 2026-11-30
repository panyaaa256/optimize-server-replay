plugins {
	id("dev.kikugie.stonecutter")
}

// The newest version in settings.gradle.kts.
stonecutter active "26.3"

// Renames between versions, so that code needs no `//? if` blocks for them:
// https://stonecutter.kikugie.dev/wiki/v2/reference/syntax/replacements
stonecutter parameters {
	replacements {
		// ClientboundSetEntityMotionPacket became a record.
		string(current.parsed >= "26.1") {
			replace("motion.getId()", "motion.id()")
		}
		// ChunkPos became a record.
		string(current.parsed >= "26.1") {
			replace(".toLong()", ".pack()")
		}
		// Arcade: ReplayChunkRecorders#create takes the position of the recorder.
		string(current.parsed >= "26.1") {
			replace("RecorderSettings;Ljava/lang/String;)", "RecorderSettings;Lnet/minecraft/world/phys/Vec3;Ljava/lang/String;)")
		}
		// The entity types moved to their own class.
		string(current.parsed >= "26.2") {
			replace("EntityType.", "EntityTypes.")
		}
		// PlayerAdvancements keeps its triggers itself. PlayerList#remove calls this in both.
		string(current.parsed >= "26.2") {
			replace("kept.stopListening()", "kept.clearTriggers()")
		}
		// Arcade and Server Replay: Kotlin names internal members after the full module name.
		string(current.parsed >= "26.2") {
			replace("remove\$arcade_replay", "remove\$net_casualchampionships_arcade_replay")
		}
		// Server Replay: recovering a recording was renamed, and also covers Flashback.
		string(current.parsed >= "26.2") {
			replace("method = \"recover\"", "method = \"tryRecoverReplay\"")
		}
		// ClientboundRemoveEntitiesPacket and ClientboundLevelChunkWithLightPacket became records.
		string(current.parsed >= "26.3") {
			replace(".getEntityIds()", ".entityIds()")
			replace("chunk.getX(), chunk.getZ()", "chunk.x(), chunk.z()")
		}
	}
}
