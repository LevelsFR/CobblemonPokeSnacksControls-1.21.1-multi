plugins {
    id("dev.architectury.loom")
    id("architectury-plugin")
}

architectury {
    common("neoforge", "fabric")
}

loom {
    silentMojangMappingsLicense()
    createRemapConfigurations(sourceSets.test.get())
}

val osclFabric = "com.ourstory:os-cobblemon-library-fabric:${property("oscl_compile_version")}"

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    mappings(loom.officialMojangMappings())
    modImplementation("com.cobblemon:mod:${property("cobblemon_version")}") { isTransitive = false }
    modCompileOnly(osclFabric)
    compileOnly("net.fabricmc:sponge-mixin:0.17.3+mixin.0.8.7")
    compileOnly("net.fabricmc:fabric-loader:${property("fabric_loader_version")}")
    modCompileOnly("maven.modrinth:jade:${property("jade_version")}")
    modCompileOnly("me.shedaniel.cloth:cloth-config:${property("cloth_config_version")}")

    testImplementation("org.junit.jupiter:junit-jupiter-api:${property("junit_version")}")
    testRuntimeOnly("org.junit.jupiter:junit-jupiter-engine:${property("junit_version")}")
    "modTestRuntimeOnly"(osclFabric)
}

tasks.test {
    useJUnitPlatform()
}
