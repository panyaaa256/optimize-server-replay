plugins {
	id("dev.kikugie.loom-back-compat")
}

val modId = sc.properties["mod.id"]
val modVersion = sc.properties["mod.version"]

version = "$modVersion+${sc.current.version}"
group = sc.properties["mod.group"]
base.archivesName = modId

val requiredJava: JavaVersion = when {
	sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
	else -> JavaVersion.VERSION_21
}

repositories {
	exclusiveContent {
		forRepository { maven("https://maven.supersanta.me/snapshots") { name = "Arcade" } }
		filter { includeGroup("net.casualchampionships") }
	}
}

loom {
	mods {
		register(modId) {
			sourceSet(sourceSets.main.get())
		}
	}

	runConfigs.all {
		runDirectory = rootProject.file("run")
	}
}

dependencies {
	minecraft("com.mojang:minecraft:${sc.current.version}")
	loomx.applyMojangMappings()
	modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")

	// The replay library that Server Replay bundles. We only mix into it, so it is needed
	// at compile time only: at runtime the copy inside the Server Replay jar is used.
	modCompileOnly("net.casualchampionships:arcade-replay:${sc.properties["deps.arcade"]}") {
		isTransitive = false
	}
	compileOnly("org.jetbrains.kotlin:kotlin-stdlib:${sc.properties["deps.kotlin"]}")
	// Server Replay depends on it, so it is there at runtime.
	modCompileOnly("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")

	testImplementation(platform("org.junit:junit-bom:${sc.properties["deps.junit"]}"))
	testImplementation("org.junit.jupiter:junit-jupiter")
	testRuntimeOnly("org.junit.platform:junit-platform-launcher")
	testImplementation("net.fabricmc:fabric-loader-junit:${sc.properties["deps.fabric_loader"]}")
}

java {
	withSourcesJar()
	sourceCompatibility = requiredJava
	targetCompatibility = requiredJava
	toolchain {
		languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
	}
}

tasks {
	test {
		useJUnitPlatform()
		val testRunDir = layout.buildDirectory.dir("test-run").get().asFile
		workingDir = testRunDir
		doFirst { testRunDir.mkdirs() }
	}

	processResources {
		val props = mapOf(
			"version" to project.version.toString(),
			"minecraft" to sc.properties["mod.mc_compat"],
			"java" to requiredJava.majorVersion,
			"loader" to sc.properties["deps.fabric_loader"],
			"server_replay" to sc.properties["mod.server_replay"],
		)
		inputs.properties(props)
		filesMatching(listOf("fabric.mod.json", "*.mixins.json")) { expand(props) }
	}

	jar {
		val projectName = project.base.archivesName.get()
		inputs.property("projectName", projectName)
		from(rootProject.file("LICENSE")) {
			rename { "${it}_$projectName" }
		}
	}

	register<Copy>("buildAndCollect") {
		group = "build"
		description = "Builds mod jars and copies them to build/libs/{mod version}/"
		inputs.property("version", modVersion)
		from(loomx.modJar.flatMap { it.archiveFile }, loomx.modSourcesJar.flatMap { it.archiveFile })
		into(rootProject.layout.buildDirectory.dir("libs/$modVersion"))
	}
}
