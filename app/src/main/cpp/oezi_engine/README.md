# Oezi engine

OeziPlay's own build of the part that takes the frames of a game and puts them on the screen. It is based on
GameNative's Vulkan renderer (`../winlator`, GPL-3.0) and can be switched on and off in the app; the classic
engine stays untouched beside it.

What is different:

- Without a picture (another app in front) the drawing thread sleeps. The classic one can keep a processor core busy.
- Going to the background and back is one locked step, and never waits for a display that takes no more frames.
- Buffers of an old resolution are given back instead of being kept until the window closes.
- The drawing thread has a display priority and tells Android how much work a frame is (performance hints).
- Draws in the game's own size and lets the display enlarge the picture. A 1280x720 game on a 3120x1440 display takes
  about a quarter of the pixels, of the memory traffic and of the memory for finished pictures. With an effect, FSR or
  the filter without smoothing it draws in the display's size, because those work on the display's pixels.
- Built with -O3 and link-time optimisation for ARMv8.2.

When it is chosen, every game is drawn by it, also those that are set to Gamescope (see `OeziEngine.draws`). HDR and
Gamescope's filters are not available then.

What it is not: Wine, FEX/Box64, DXVK and the graphics driver do most of the work of a game and are separate parts.

Build: the workflow `oeziplay-engine.yml` builds `liboezi_engine.so` from this folder; the result is committed to
`app/src/legacy/jniLibs/arm64-v8a`.
