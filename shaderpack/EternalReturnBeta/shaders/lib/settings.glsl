// Settings shown on Iris's shader pack settings screen (names in lang/en_us.lang).

// Debug view (not on the settings screen): 1 shows what each pixel is, 2 skips the composite effects.
#define DEBUG_VIEW 0 // [0 1 2]

// Beta lighting: Nostalgic Tweaks' old brightness table for block and sky light.
#define BETA_LIGHTING

// Outlines.
#define OUTLINES
//#define OUTLINE_FOLIAGE
#define OUTLINE_STRENGTH 0.55 // [0.15 0.25 0.35 0.45 0.55 0.65 0.75 0.85 1.0]
#define OUTLINE_WIDTH 1.0 // [1.0 1.5 2.0 3.0]
#define OUTLINE_MIN_SIZE 12.0 // [6.0 8.0 12.0 16.0 24.0]

// Wavy foliage.
#define WAVY_FOLIAGE
#define WAVE_STRENGTH 1.0 // [0.25 0.5 0.75 1.0 1.25 1.5 2.0]
#define WAVE_SPEED 1.0 // [0.5 0.75 1.0 1.5 2.0]

// Water reflections.
#define WATER_REFLECTIONS
#define REFLECTION_STRENGTH 0.8 // [0.2 0.4 0.6 0.8 1.0]
#define SSR_STEPS 24 // [12 16 24 32 48]

// Clouds drawn by the pack (the game's own clouds don't show with this Iris and Sodium).
#define PACK_CLOUDS
#define CLOUD_HEIGHT 128.0 // [108.0 128.0 160.0 192.0]

// Sun shadows.
#define SHADOWS
#define SHADOW_STRENGTH 0.35 // [0.1 0.2 0.25 0.3 0.35 0.4 0.5 0.6 0.75]
//#define LEAF_SHADOWS
#define SHADOW_SOFTNESS 1.5 // [0.0 0.5 1.0 1.5 2.0 3.0]

// Iris only offers a switch for a define that an #ifdef reads in the same file.
#if defined BETA_LIGHTING || defined OUTLINES || defined OUTLINE_FOLIAGE || defined WAVY_FOLIAGE || defined WATER_REFLECTIONS || defined PACK_CLOUDS
#endif
#ifdef SHADOWS
#endif
#ifdef LEAF_SHADOWS
#endif

const int shadowMapResolution = 2048; // [1024 2048 3072 4096]
const float shadowDistance = 96.0; // [48.0 64.0 96.0 128.0 160.0]
const float sunPathRotation = 0.0; // [-30.0 -20.0 -10.0 0.0 10.0 20.0 30.0]
const bool shadowHardwareFiltering = true;
const float shadowDistanceRenderMul = 1.0;

// Block ids from block.properties.
#define ID_LEAVES 10001
#define ID_PLANT 10002
#define ID_PLANT_UPPER 10003
#define ID_HANGING 10004
#define ID_WATER 10010

// Materials written to colortex2's alpha for the composite pass.
#define MAT_NONE 0.0
#define MAT_HAND 0.1
#define MAT_OTHER 0.25
#define MAT_FOLIAGE 0.5
#define MAT_SOLID 0.75
#define MAT_WATER 1.0
