# Orbix Brand Identity System

> **Everything you follow, in calm orbit.**

![Orbix Brand Identity System](orbix-brand-kit.png)

## 1. Brand Strategy

- **Name**: Orbix (*Orb* — a calm personal lens & world · *ix* — signal, feed, index)
- **Category**: Editorial Android RSS reader built with Material 3 Expressive
- **Promise**: Quiet, chronological, private, ad-free reading — your feeds revolve around you, not an algorithm.
- **Personality**: Calm · Editorial · Luminous · Precise · Independent

## 2. The Mark — *Aperture Orbit*

Three pure geometric primitives on a `108 × 108` Android adaptive grid (centered at `(54, 54)`):

| Element | Geometry | Meaning |
| --- | --- | --- |
| **Outer Orbit Ring (`O`)** | `r = 24.5`, stroke `8.0`, rounded caps, `258°` sweep (`6°` → `-96°`) | Monogram **O** + a calm continuous orbit wrapping what you read |
| **Inner Signal Wave** | `r = 14.1`, stroke `6.2`, rounded caps, `82°` sweep (`-86°` → `-4°`) | A quiet reimagining of the RSS wave inside the `102°` top-right aperture |
| **Core Pulse Orb** | `r = 6.4`, solid fill (`#C6DC7E` dark / `#5F7C16` light) | The reader at center + live article pulse |

### Clear Space & Sizing
- Keep minimum clear space of `0.5 × mark radius` around the outer ring edge.
- Minimum digital sizes: `16px` monochrome mark, `24dp` notification glyph, `48dp` launcher icon.
- Fits comfortably inside Android's `66dp` circular adaptive icon safe zone (outer visual diameter `57dp`).

## 3. Color Palette

Aligned directly with `app/src/main/java/me/ash/reader/ui/theme/OrbixColors.kt`:

### Dark Theme (Primary)
| Role | Token | Hex |
| --- | --- | --- |
| Canvas Background | `FeedCanvas` | `#0D1213` |
| Deepest Canvas | `BlackCanvas` | `#080C0D` |
| Card Surface | `CardSurface` | `#171E20` |
| Drawer Surface | `DrawerSurface` | `#111719` |
| Divider | `CardDivider` | `#283438` |
| Primary Glow | Icon Highlight | `#1E5861` |
| Primary Accent | `CyanAccent` / `primary` | `#72D6DF` |
| Secondary Accent | `LimeIndicator` / `secondary` | `#C6DC7E` |
| Headline Text | `TextHeadline` | `#E3ECEE` |
| Meta Text | `TextMeta` | `#96A6AB` |

### Light Theme
| Role | Hex |
| --- | --- |
| Background | `#F3F7F8` |
| Primary Teal Ink | `#006972` |
| Secondary Olive Pulse | `#5F7C16` |
| On Surface | `#161D1F` |

## 4. Typography

- **Wordmark & Headlines**: `Roboto Slab` (SemiBold 600, tight tracking `-0.3` to `-0.8`) — loaded from `app/src/main/res/font/roboto_slab_regular.ttf`
- **UI, Body & Metadata**: `Google Sans Flex` (Regular 400 / Medium 500 / SemiBold 600) — loaded from `app/src/main/res/font/google_sans_flex.ttf`

## 5. Brand Assets

| File | Purpose |
| --- | --- |
| `branding/orbix-icon.svg` | Full-bleed square app icon (`512×512`) |
| `branding/orbix-icon-rounded.svg` | Rounded squircle app icon (`512×512`, transparent corners) |
| `branding/orbix-icon-circle.svg` | Circular app icon (`512×512`) |
| `branding/orbix-icon-512.png` | Rasterized rounded squircle preview (`512×512`) |
| `branding/orbix-mark.svg` | Pure transparent mark for dark surfaces |
| `branding/orbix-mark-light.svg` | Pure transparent mark for light surfaces |
| `branding/orbix-mark-mono.svg` | Single-color `currentColor` mark |
| `branding/orbix-wordmark-dark.svg` | Horizontal lockup for dark backgrounds |
| `branding/orbix-wordmark-light.svg` | Horizontal lockup for light backgrounds |
| `branding/orbix-brand-kit.png` | 3×3 Brand Identity System overview board |

### Android Integration
- Adaptive launcher: `app/src/main/res/drawable/ic_launcher_{background,foreground,monochrome}.xml`
- Adaptive icon descriptors: `app/src/main/res/mipmap-anydpi-v26/ic_launcher{,_round}.xml`
- Legacy launcher mipmaps: `app/src/main/res/mipmap-{mdpi,hdpi,xhdpi,xxhdpi,xxxhdpi}/ic_launcher{,_round}.png`
- Splash icon: `app/src/main/res/drawable/ic_launcher_splash_screen.xml`
- Tintable About mark: `app/src/main/res/drawable/ic_launcher_pure.xml`
- Full-color in-app mark: `app/src/main/res/drawable/ic_orbix_mark.xml`
- Notification icons: `app/src/main/res/drawable-anydpi/ic_notification.xml` & `drawable-{mdpi,hdpi,xhdpi,xxhdpi}/ic_notification.png`
- Store icon: `fastlane/metadata/android/en-US/images/icon.png`

## 6. Do & Don't

- **Do** keep the top-right aperture angled at `-45°` (1:30 direction).
- **Do** preserve rounded stroke caps across all sizes.
- **Do** use the monochrome variant for themed Android 13+ icons and notification glyphs.
- **Don't** rotate, mirror, skew, or add extra rings/stars around the mark.
- **Don't** swap the sage-lime core pulse for harsh neon colors or drop shadows inside the mark.
