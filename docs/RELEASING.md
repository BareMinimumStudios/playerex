# Building and releasing PlayerEx

Pick a Minecraft target. Each build produces both loader files from the same checkout.

| Target | Loaders | Build JDK | Game JDK |
| --- | --- | --- | --- |
| 1.20.1 | Fabric and Forge | 21 with a Java 17 toolchain | 17 |
| 1.21.1 (default) | Fabric and NeoForge | 21 | 21 |
| 26.3 | Fabric and NeoForge | 25 | 25 |

## Local build

Use Python 3.11 or later and the included Gradle wrapper. From Bash, run `bash scripts/build.sh -PminecraftTarget=1.20.1`. Replace the target with the version you want.

In PowerShell, run these commands from the repository root.

```powershell
$mc = "26.3"
.\gradlew.bat "-PminecraftTarget=$mc" check build
if ($LASTEXITCODE -eq 0) { python scripts/release.py --minecraft $mc --stage }
```

Find the verified JARs, release notes and checksums in `build/release/<minecraft>/`. The release script checks the loader metadata, nested Remnant JAR and changelog. When updating Remnant, update its public SHA-512 digests in `scripts/release.py` too.

The 1.21.1 sources are shared. For 1.20.1 and 26.3, Gradle runs `scripts/port.py` and applies the loader and version overrides in `src/<minecraft>/`. Edit those sources instead of the generated files under `build/`. Keep configuration caching and parallel project execution disabled for Cloche.

## GitHub Actions

**Build and verify** runs on branch pushes and pull requests. A manual run can check one version or all three. **Prepare or publish** calls that same build for the selected Minecraft version. Choose **prepare** to inspect the artifacts without uploading a release.

1. Update `mod_version` in `gradle.properties` and move the relevant changes from `[Unreleased]` into a dated `## [x.y.z] - YYYY-MM-DD` section in `CHANGELOG.md`. Use [Keep a Changelog](https://keepachangelog.com/en/1.1.0/) headings.
2. Test the matching client and server on each loader, including a reconnect, character sheet, level cap, equipment, tooltips and relevant optional integrations.
3. Select the intended commit and Minecraft version. Choose **github**, **modrinth**, **curseforge** or **all**. GitHub always receives the pair of JARs. The loader selector filters storefront uploads only.
4. Alternatively, push a matching tag such as `v5.2.0+1.20.1` to publish both loaders for that Minecraft version to all three destinations. A plain `v5.2.0` tag remains a 1.21.1 release. Use just one trigger per release.

Storefront names follow `5.2.0+1.20.1-forge` and `5.2.0+26.3-fabric`. Publishing queues are separate per Minecraft version. On a partial failure, retry only the failed storefront and loader at the same commit. Repeating a successful upload can create duplicates.

Set the Actions secrets `MODRINTH_TOKEN` for project `4UKlJSdk` and `CURSEFORGE_TOKEN` for project `958325`. The GitHub release job uses the built-in token with write access to releases. Build jobs need read access only.

Keep the [shared storefront description](MODRINTH_CURSEFORGE.md) aligned with the README. The storefront images load from the GitHub `1.21.1` branch.
