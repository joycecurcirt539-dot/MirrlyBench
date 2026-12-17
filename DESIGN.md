# MirrlyBench Design Contract (Android Native)

## Direction
Human Telemetry (`minimal-ui-architecture`).
Clean, organic Light & AMOLED dual-theme native benchmark app with `Mirrly TG Proxy` scroll fading edges (`BlendMode.DstIn`), staggered entrances, border light-sweep, clear Winner/Loser verdicts, and actionable plain-Russian/English coaching tips.

## Color Tokens
- **Light (Default)**:
  - `BgCanvas`: `#F3F6FA`
  - `Surface`: `#FFFFFF` (soft elevation shadow `4dp`)
  - `SurfaceElevated`: `#E9EFF6`
  - `CardBorder`: `#E2E8F0`
  - `TextPrimary`: `#0F172A`, `TextSecondary`: `#475569`, `TextMuted`: `#8A96A8`
  - `AccentEmerald`: `#059669`, `SlotACobalt`: `#2563EB`, `SlotBAmber`: `#D97706`
- **AMOLED**:
  - `BgCanvas`: `#000000`
  - `Surface`: `#0B0E14`, `SurfaceElevated`: `#131924`
  - `CardBorder`: `#1CFFFFFF`
  - `TextPrimary`: `#F1F5F9`, `TextSecondary`: `#94A3B8`, `TextMuted`: `#64748B`
  - `AccentMint`: `#14E8B2`, `SlotACobalt`: `#3B82F6`, `SlotBAmber`: `#F59E0B`

## Motion, Scroll Behavior & Rhythm
- **Edge-to-Edge & Adaptive System Bars**: `enableEdgeToEdge()` with automatic dark/light status & navigation bar icons matching Light/AMOLED mode.
- **Scroll-Aware Telemetry & Fading Edges**: Top telemetry pills smoothly collapse on downward scroll (`ObserveScrollDirection`), and vertical/horizontal scroll containers dissolve content smoothly via `Offscreen` + `BlendMode.DstIn` above headers and behind the floating `24dp` capsule bottom bar.
- **Hero & Coaching Cards**: Animated radial score dial (`AnimatedScoreDial`) for single runs, Winner/Loser verdict card with `lightSweep` shimmer for duels, 2×2 KPI summary grid, and prioritized 23-rule coaching card (`BenchAdviceEngine`).
- **Typography & Controls**: Sentence-case plain human copy without emojis, tabular monospace figures (`tnum`) on metrics, `18dp` cards, `CircleShape` pills, spring sliding tabs, press-scale `0.97f`, and `VibrationEffect.Composition` ticks/clicks.
