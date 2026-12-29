import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.tasks.Jar

/**
 * The schema lives in the metroproto submodule. Without it, protoc has no input,
 * generation is silently empty, and compilation later fails on the unresolved
 * com.metrolist.music.listentogether.proto.Listentogether import instead.
 */
abstract class VerifyMetroprotoSchemaTask : DefaultTask() {
    @get:InputDirectory
    @get:Optional
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val schemaDirectory: DirectoryProperty

    @TaskAction
    fun verify() {
        val directory = schemaDirectory.get().asFile
        val hasProto = directory.walkTopDown().any { it.isFile && it.extension == "proto" }
        require(hasProto) {
            "metroproto submodule is empty (no .proto files under ${directory.path}); " +
                "run `git submodule update --init metroproto` before building, and include " +
                "metroproto/ contents in any source archive used for a build."
        }
    }
}

plugins {
    `java-library`
    alias(libs.plugins.protobuf)
}

val isWindowsArm64 = System.getProperty("os.name").startsWith("Windows") && System.getProperty("os.arch") == "aarch64"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

dependencies {
    api(libs.protobuf.javalite)
}

sourceSets {
    named("main") {
        proto {
            srcDir(rootProject.file("metroproto"))
        }
    }
}

protobuf {
    protoc {
        // protoc has no Windows ARM64 build; Windows runs the x64 one under emulation.
        val classifier = if (isWindowsArm64) ":windows-x86_64@exe" else ""
        artifact = "com.google.protobuf:protoc:${libs.versions.protobufJava.get()}$classifier"
    }
    generateProtoTasks {
        all().configureEach {
            builtins {
                named("java") { option("lite") }
            }
        }
    }
}

val verifyMetroprotoSchema =
    tasks.register<VerifyMetroprotoSchemaTask>("verifyMetroprotoSchema") {
        schemaDirectory.set(rootProject.layout.projectDirectory.dir("metroproto"))
    }

tasks.named("generateProto") {
    dependsOn(verifyMetroprotoSchema)
}

tasks.named<Jar>("jar") {
    exclude("**/*.proto")
}
