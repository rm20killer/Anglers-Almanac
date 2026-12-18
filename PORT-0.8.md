# Unofficial port to Hytale 0.8

This branch (`hytale-0.8`) is a **modified version** of Angler's Almanac 1.2.2 by RM20 and CapnSloth, made by
**OzL Prod on 2026-12-10** so that the mod runs on Hytale 0.8.0 until the official update. It is offered to the author
as pull request [rm20killer/Anglers-Almanac#35](https://github.com/rm20killer/Anglers-Almanac/pull/35). Prefer the
official release as soon as it is out. No support is given for this port.

Like the original, it is free software under the **GNU General Public License v3** (see `LICENSE`).

## Changes from 1.2.2

- `HStats`: `HytaleServer.SCHEDULED_EXECUTOR` was removed; `HytaleServer.get().getTaskScheduler()` instead.
- The `WorldMapTracker` moved from `Player` to `PlayerRef` (`CatchUtils.FirstRoll`, `HabitatCommand`,
  `SimulateFishingCommand`).
- `UpdateSoundEvents` no longer takes the max index.
- `OggVorbisInfo` no longer gives the duration: `AudioPlayerComponent` reads it from the file (granule position of the
  last Ogg page divided by the sample rate).
- Built against Hytale `0.8.0`, manifest `ServerVersion` `>=0.8.0 <0.9.0`.

## Building

`./gradlew :core:shadowJar -Phytale_home=<a path that does not exist>`: when a Hytale install is found, the build adds
its `HytaleServer.jar` at runtime and the shadow jar would pack the whole server.
