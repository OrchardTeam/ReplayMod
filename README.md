# ReplayMod for Eaglercraft

An unofficial port of [ReplayMod](https://github.com/ReplayMod/ReplayMod) 2.1.0 (Minecraft 1.8.9) to Eaglercraft 1.8.8. Not made or supported by the ReplayMod team.

## Folders

- `src/main` ReplayMod, changed for Eaglercraft in December 2026
- `jGui` the [jGui](https://github.com/ReplayMod/jGui) library, changed the same way
- `ReplayStudio` the parts of [ReplayStudio](https://github.com/ReplayMod/ReplayStudio) that are needed, changed the same way
- `src/shim` small replacements for the Forge, LWJGL and Guava classes ReplayMod uses, and `ReplayHooks`, which the client calls
- `src/teavm` the video writer and the YouTube upload, which use `ffmpeg`
- `ffmpeg` FFmpeg for the browser, a submodule

Rendering needs a Chromium 137 or newer browser, and ODS doesn't work in WebGPU mode.

## YouTube upload

Uploading needs your own OAuth client ID from the Google Cloud console, of the type "Web application", with the YouTube Data API v3 enabled and the address the client is hosted on added as an authorized JavaScript origin. It doesn't work from the offline file.

## What's not in it

- The Replay Center and the `replaymod://` links. Its page on replaymod.com is gone.
- Downloading translations. Only English is included.
- The server side restrictions mod.
- Exporting video in the desktop and WASM builds.
- The fixes for other Forge mods and the OpenEye popup.

Trimming, resource packs, the YouTube upload, video export and replay file storage are rewritten for the browser.

## License

ReplayMod is GPL 3 (`LICENSE.md`), jGui is MIT, ReplayStudio is MIT and the bundled FFmpeg build is GPL 3. A client built with this has to be shared under the GPL.
