---
name: Luminous Obsidian
colors:
  surface: '#11131a'
  surface-dim: '#11131a'
  surface-bright: '#373941'
  surface-container-lowest: '#0b0e15'
  surface-container-low: '#191b22'
  surface-container: '#1d1f26'
  surface-container-high: '#272a31'
  surface-container-highest: '#32353c'
  on-surface: '#e1e2ec'
  on-surface-variant: '#c0c6d6'
  inverse-surface: '#e1e2ec'
  inverse-on-surface: '#2e3038'
  outline: '#8b91a0'
  outline-variant: '#414754'
  surface-tint: '#aac7ff'
  primary: '#aac7ff'
  on-primary: '#003064'
  primary-container: '#3e90ff'
  on-primary-container: '#002957'
  inverse-primary: '#005db8'
  secondary: '#c2c1ff'
  on-secondary: '#1800a7'
  secondary-container: '#3630bf'
  on-secondary-container: '#b1b1ff'
  tertiary: '#47e266'
  on-tertiary: '#003910'
  tertiary-container: '#00a73e'
  on-tertiary-container: '#00320d'
  error: '#ffb4ab'
  on-error: '#690005'
  error-container: '#93000a'
  on-error-container: '#ffdad6'
  primary-fixed: '#d6e3ff'
  primary-fixed-dim: '#aac7ff'
  on-primary-fixed: '#001b3e'
  on-primary-fixed-variant: '#00468d'
  secondary-fixed: '#e2dfff'
  secondary-fixed-dim: '#c2c1ff'
  on-secondary-fixed: '#0c006b'
  on-secondary-fixed-variant: '#332dbc'
  tertiary-fixed: '#6cff82'
  tertiary-fixed-dim: '#47e266'
  on-tertiary-fixed: '#002106'
  on-tertiary-fixed-variant: '#00531a'
  background: '#11131a'
  on-background: '#e1e2ec'
  surface-variant: '#32353c'
typography:
  display-hero:
    fontFamily: Plus Jakarta Sans
    fontSize: 56px
    fontWeight: '700'
    lineHeight: 64px
    letterSpacing: -0.03em
  display-hero-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 36px
    fontWeight: '700'
    lineHeight: 44px
    letterSpacing: -0.025em
  headline-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 40px
    fontWeight: '600'
    lineHeight: 48px
    letterSpacing: -0.02em
  headline-lg-mobile:
    fontFamily: Plus Jakarta Sans
    fontSize: 28px
    fontWeight: '600'
    lineHeight: 36px
    letterSpacing: -0.015em
  headline-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 24px
    fontWeight: '600'
    lineHeight: 32px
    letterSpacing: -0.015em
  headline-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 20px
    fontWeight: '600'
    lineHeight: 28px
    letterSpacing: -0.01em
  body-lg:
    fontFamily: Plus Jakarta Sans
    fontSize: 17px
    fontWeight: '400'
    lineHeight: 24px
    letterSpacing: -0.005em
  body-md:
    fontFamily: Plus Jakarta Sans
    fontSize: 15px
    fontWeight: '400'
    lineHeight: 22px
    letterSpacing: 0em
  body-sm:
    fontFamily: Plus Jakarta Sans
    fontSize: 13px
    fontWeight: '400'
    lineHeight: 18px
    letterSpacing: 0.005em
  label-data:
    fontFamily: JetBrains Mono
    fontSize: 14px
    fontWeight: '500'
    lineHeight: 20px
    letterSpacing: -0.01em
  label-badge:
    fontFamily: JetBrains Mono
    fontSize: 11px
    fontWeight: '600'
    lineHeight: 14px
    letterSpacing: 0.04em
  label-caps:
    fontFamily: Plus Jakarta Sans
    fontSize: 11px
    fontWeight: '600'
    lineHeight: 16px
    letterSpacing: 0.06em
rounded:
  sm: 0.25rem
  DEFAULT: 0.5rem
  md: 0.75rem
  lg: 1rem
  xl: 1.5rem
  full: 9999px
spacing:
  gutter: 1.5rem
  gutter-mobile: 1rem
  margin: 2.5rem
  margin-mobile: 1rem
  space-xs: 0.25rem
  space-sm: 0.5rem
  space-md: 1rem
  space-lg: 1.5rem
  space-xl: 2.5rem
---

## Brand & Style
The design system channels an uncompromising, ultra-high-end Apple OLED aesthetic. Tailored for next-generation asset swaps, fintech precision, and high-frequency digital interactions, the interface projects absolute confidence, speed, and mathematical clarity. 

The emotional tone balances absolute nocturnal stealth with energetic precision: the calming weight of infinite deep space punctuated by luminous, optical-grade laser optics. The visual identity relies on frosted translucent dark materials, hyper-crisp typography, specular specular highlights, and concentrated neon energy glows that mimic calibrated hardware displays.

## Colors
The palette is rooted in true OLED pitch-black (`#000000`) and midnight obsidian canvas tones (`#05070D`). Surfaces are built from translucent white overlays that produce distinct tiers of glassmorphic elevation rather than flat opaque fills.

- **Primary (`#0A84FF`)**: Electric Apple Blue for primary action states, interactive focus bounds, and core liquidity routes.
- **Secondary (`#5E5CE6`)**: Cyber Indigo for multi-step transitions, auxiliary swaps, and tertiary system highlights.
- **Tertiary (`#30D158`)**: High-luminance Emerald Mint indicating positive delta, successful execution, and confirmation states.
- **Surface Foundations**:
  - OLED Canvas Base: `#000000`
  - Deep Midnight Well: `#05070D`
  - Subtle Frosted Fill: `rgba(255, 255, 255, 0.04)`
  - Elevated Frosted Panel: `rgba(255, 255, 255, 0.07)`
  - Active/Hover Glass: `rgba(255, 255, 255, 0.11)`
  - Hairline Edge Rim: `rgba(255, 255, 255, 0.12)`
  - Specular Glare Rim: `rgba(255, 255, 255, 0.22)`
- **Content Hierarchy**:
  - Primary Text: `#F5F5F7`
  - Secondary Text: `#86868B`
  - Muted/Tertiary Text: `rgba(134, 134, 139, 0.65)`

## Typography
Plus Jakarta Sans provides high-clarity geometry with refined humanized terminals, echoing modern operating system typography. Numerical asset outputs, pricing tickers, hash values, and exchange rates utilize JetBrains Mono to guarantee tabular lining alignments and eliminate horizontal layout shift during live data updates.

For optical legibility over true dark backgrounds, heading levels leverage slight negative letter-tracking, preventing visual bleed. Uppercase micro-labels leverage extended positive tracking to balance visual weight against luminous glass containers.

## Layout & Spacing
The layout model employs a fluid 12-column grid system bounded by maximum canvas constraints (1280px for desktop workflows, 480px for focused transaction swap pods).

- **Desktop (1024px+)**: 12-column grid, 24px gutters, 40px outer margins. Modals and swap hubs rest centered with deliberate negative space to showcase deep OLED black levels.
- **Tablet (768px - 1023px)**: 8-column grid, 20px gutters, 24px margins. Content cards stack symmetrically.
- **Mobile (<768px)**: 4-column grid, 16px gutters, 16px margins. Interactive swap panels stretch edge-to-edge within safe areas, morphing into bottom sheets.

Layout rhythms follow a standard 4px/8px modular base. Elements maintain distinct vertical air, avoiding clutter to reinforce visual luxury.

## Elevation & Depth
Elevation is realized entirely through optical glass physics, gradient refraction, and localized neon luminescence rather than standard opaque dropshadows.

1. **Base Surface (Level 0)**: Unadorned `#000000` or `#05070D`, absorbing 100% of the light.
2. **Glass Shell (Level 1 - Panels & Pods)**: 
   - Background: `linear-gradient(180deg, rgba(255, 255, 255, 0.07) 0%, rgba(255, 255, 255, 0.03) 100%)`
   - Backdrop filter: `blur(40px) saturate(190%)`
   - Border: Hairline `1px solid rgba(255, 255, 255, 0.12)`
   - Specular Top Accent: Inner linear gradient highlight `inset 0 1px 0 0 rgba(255, 255, 255, 0.22)`
3. **Elevated Floating (Level 2 - Modals, Popovers, Dropdowns)**:
   - Background: `rgba(18, 22, 33, 0.65)` with `backdrop-filter: blur(50px)`
   - Border: `1px solid rgba(255, 255, 255, 0.18)`
   - Shadow: `0 24px 48px -12px rgba(0, 0, 0, 0.85)`
4. **Neon Corona Glows (Interactive Accents)**:
   - Elements tied to primary swap actions emit a diffused back-glow: `0 0 32px -4px rgba(10, 132, 255, 0.45)`.
   - Tertiary confirmations emit an emerald field: `0 0 28px -4px rgba(48, 209, 88, 0.4)`.

## Shapes
Geometry is smooth and continuous, reflecting modern curved-hardware hardware surfaces. The system employs squircle-adjacent radii that soften dense financial layouts without appearing juvenile.

- Standard inputs, nested chips, and inner token selectors leverage `0.75rem` (12px) radii.
- Primary swap modules, cards, and modal dialogs use `1.5rem` (24px) corners.
- Pill badges and standalone icon switches leverage fully rounded geometry (`9999px`).
- Fine 1px stroke boundaries contour every exterior edge to ensure clear delineation against pure black background pixels.

## Components

### Buttons
- **Primary Action (Execute/Swap)**: Vibrant electric blue base (`#0A84FF`) with an interior glossy top reflection (`inset 0 1px 0 rgba(255, 255, 255, 0.35)`). Label set in crisp white with medium weight. Soft electric blue atmospheric blur underneath (`box-shadow: 0 4px 20px rgba(10, 132, 255, 0.4)`).
- **Secondary (Glass)**: Background `rgba(255, 255, 255, 0.06)`, hairline border `rgba(255, 255, 255, 0.12)`. On hover, background elevates to `rgba(255, 255, 255, 0.12)` with border blooming to `rgba(255, 255, 255, 0.25)`.
- **Tertiary/Ghost**: Transparent fill, text `#86868B`, transitioning to text `#F5F5F7` with subtle `rgba(255, 255, 255, 0.04)` fill on press.

### Cards & Swap Containers
- Layered frosted glass enclosures. Outer chassis uses `backdrop-filter: blur(40px)` with a 1px border `rgba(255, 255, 255, 0.12)`. 
- Nested asset input trays sit sunken within the card, styled in deeper tone `rgba(0, 0, 0, 0.45)` with an inset hairline border `rgba(255, 255, 255, 0.06)`.

### Input Fields
- Monospaced token input values scaled up to 32px (`JetBrains Mono`). 
- Transparent background within nested trays. Placeholder values rendered in muted `#86868B` at 40% opacity. 
- Active state introduces an electric blue inner border glow (`rgba(10, 132, 255, 0.5)`).

### Chips & Token Selectors
- Pill-shaped glass buttons featuring token iconography paired with ticker abbreviations.
- Base style: `rgba(255, 255, 255, 0.08)` surface with hairline boundary. Interactive hover scales border opacity to 30%.
- Dynamic status chips (slippage, gas speed) display micro typography (`JetBrains Mono`) with colored pulsing dot indicators.

### Checkboxes & Toggle Switches
- Switches use an iOS-inspired physical glass housing (`rgba(255, 255, 255, 0.15)`, 32px height by 52px width). 
- Active state transitions the track background to `#30D158` or `#0A84FF`.
- The toggle thumb is a solid white circular surface with a subtle directional drop shadow.

### Slippage & Route Visualizers
- Flow connections between routes utilize dynamic animated SVG gradients transitioning from cyber violet (`#5E5CE6`) to electric blue (`#0A84FF`).
- Node connectors feature neon halos showing liquidity distribution and pool efficiency.