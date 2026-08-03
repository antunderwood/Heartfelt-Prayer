---
name: Heartfelt
description: A private, offline-first prayer book. Twilight indigo, warm linen, candle gold.
colors:
  ink: "#232946"
  ink-soft: "#4a5072"
  linen: "#f6f4ee"
  linen-deep: "#edeae0"
  paper: "#fbfaf7"
  gold: "#c08a2e"
  gold-soft: "#c08a2e55"
  gold-text: "#8a6014"
  field-border: "#8b8798"
  rule: "color-mix(in srgb, #8a6014 50%, transparent)"
  danger: "#a64b3c"
  affirm: "#3e6b4f"
  tag-clay: "#a64b3c"
  tag-gold: "#b8862d"
  tag-olive: "#6b7a3a"
  tag-pine: "#3e6b4f"
  tag-teal: "#33707a"
  tag-slate: "#4a6285"
  tag-violet: "#5f4b8b"
  tag-plum: "#7a3e66"
  tag-rose: "#a34a5f"
  tag-stone: "#6e675c"
typography:
  wordmark:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.5rem"
    fontWeight: 620
    lineHeight: 1.2
  display:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.75rem"
    fontWeight: 500
    lineHeight: 1.2
  headline:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.6rem"
    fontWeight: 560
    lineHeight: 1.2
  title:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.15rem"
    fontWeight: 550
    lineHeight: 1.2
  reading:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.15rem"
    fontWeight: 380
    lineHeight: 1.7
  citation:
    fontFamily: "Fraunces Variable, Georgia, serif"
    fontSize: "1.05rem"
    fontWeight: 550
    lineHeight: 1.75
  body:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "1rem"
    fontWeight: 400
    lineHeight: 1.55
  secondary:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "0.95rem"
    fontWeight: 400
    lineHeight: 1.55
  control:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "0.9rem"
    fontWeight: 550
    lineHeight: 1.55
  label:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "0.85rem"
    fontWeight: 550
    lineHeight: 1.55
  chip:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "0.75rem"
    fontWeight: 550
    lineHeight: 1.4
  rubric:
    fontFamily: "system-ui, -apple-system, Segoe UI, sans-serif"
    fontSize: "0.72rem"
    fontWeight: 600
    lineHeight: 1.4
    letterSpacing: "0.14em"
rounded:
  sm: "6px"
  lg: "10px"
  pill: "999px"
  circle: "50%"
spacing:
  xs: "0.25rem"
  sm: "0.5rem"
  md: "0.75rem"
  lg: "1rem"
  xl: "1.5rem"
  "2xl": "2rem"
  3xl: "3rem"
components:
  button-primary:
    backgroundColor: "{colors.ink}"
    textColor: "{colors.linen}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: "0.45rem 0.9rem"
  button-primary-dark-theme:
    backgroundColor: "{colors.gold}"
    # the DARK theme's linen (#1b2035), not {colors.linen}: that token is the light page
    # ground, and gold under it measures 2.14:1. The dark counterparts live in the sidecar.
    textColor: "#1b2035"
  button-quiet:
    backgroundColor: "transparent"
    textColor: "{colors.ink-soft}"
    typography: "{typography.label}"
    rounded: "{rounded.sm}"
    padding: "0.45rem 0.9rem"
  button-gold:
    backgroundColor: "color-mix(in srgb, #c08a2e 18%, transparent)"
    textColor: "{colors.ink}"
    borderColor: "{colors.gold-text}"
    rounded: "{rounded.sm}"
    padding: "0.45rem 0.9rem"
  button-danger:
    backgroundColor: "transparent"
    textColor: "{colors.danger}"
    rounded: "{rounded.sm}"
    padding: "0.45rem 0.9rem"
  button-icon:
    backgroundColor: "transparent"
    textColor: "{colors.ink-soft}"
    rounded: "{rounded.sm}"
    padding: "0.25rem 0.5rem"
    size: "2.75rem"
  card:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sm}"
    padding: "1rem 1.15rem"
  list-row:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    borderColor: "{colors.linen-deep}"
    padding: "0.75rem 0.15rem"
  input:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    typography: "{typography.body}"
    rounded: "{rounded.sm}"
    padding: "0.55rem 0.7rem"
    width: "100%"
  chip:
    backgroundColor: "color-mix(in srgb, currentColor 10%, transparent)"
    rounded: "{rounded.pill}"
    padding: "0.1rem 0.55rem"
  chip-toggle:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    borderColor: "{colors.field-border}"
    rounded: "{rounded.pill}"
    padding: "0.1rem 0.6rem"
  chip-toggle-selected:
    backgroundColor: "color-mix(in srgb, currentColor 10%, transparent)"
    borderColor: "currentColor"
    borderWidth: "2px"
  chip-set:
    backgroundColor: "transparent"
    textColor: "{colors.ink}"
    borderColor: "{colors.field-border}"
    typography: "{typography.label}"
    rounded: "{rounded.pill}"
    padding: "0.25rem 0.7rem"
  chip-set-active:
    backgroundColor: "color-mix(in srgb, #c08a2e 12%, transparent)"
    borderColor: "{colors.gold-text}"
  pray-card:
    backgroundColor: "#232946"
    textColor: "#f6f4ee"
    typography: "{typography.display}"
    rounded: "{rounded.lg}"
    padding: "2.25rem 1.75rem"
  answered-panel:
    backgroundColor: "#232946"
    textColor: "#f6f4ee"
    typography: "{typography.display}"
    rounded: "{rounded.lg}"
    padding: "2.25rem 1.75rem"
  dialog-confirm:
    backgroundColor: "{colors.paper}"
    textColor: "{colors.ink}"
    rounded: "{rounded.sm}"
    padding: "1.25rem 1.35rem"
  row-disclosure:
    backgroundColor: "transparent"
    textColor: "{colors.ink-soft}"
    rounded: "{rounded.sm}"
    size: "2.75rem"
---

# Design System: Heartfelt

Token keys and section headings follow the DESIGN.md spec, which uses US spelling
("Colors"). The prose is British English.

## Overview

**Creative North Star: "The Quiet Devotional"**

Heartfelt is a place to pray, not an app to use. Every visual decision defers to that:
restraint over expression, calm density over efficiency, and nothing on screen competing
with the words a person came to read or say. The interface is warm and papery rather than
neutral and technical, but it never performs its warmth. The nearest analogue is a printed
book of hours: a linen page, a small gold rubric to tell you where you are, and one thing
at a time.

The system runs on two grounds. Everyday surfaces are **warm linen** (`{colors.linen}`)
with raised **paper** leaves for cards, read in twilight indigo ink. The praying surface
inverts this: the pray card is a twilight indigo panel with linen text, which is the only
place in the app where the ground goes dark in the light theme. That inversion is the
system's single dramatic gesture, and it is spent entirely on the moment of prayer.

Colour is used sparingly and structurally. **Candle gold** is scarce by design: it marks
thresholds and orientation, never surfaces. The one categorical palette, for user tags, is
ten muted earth tones (clay, olive, pine, teal, slate, violet, plum, rose, stone, gold). They are
close in character but not in lightness, so a chip never paints the stored colour directly. Both light and dark themes are
first-class, resolved before first paint so the app never flashes the wrong ground.

**Key Characteristics:**

- Single 40rem column, centred, on a warm linen ground
- Fraunces (variable serif) for anything read or prayed; system UI for all chrome
- Candle gold restricted to rubrics, hairlines, orientation, and focus
- Flat at rest; cast shadow reserved for focus and interaction
- Small radii (6px), hairline borders, no hover theatrics
- Muted ten-colour earth palette for user tags, resolved through the theme ink so every tag is legible
- Light and dark are equal states, not a default plus an afterthought

## Colors

A warm, low-chroma palette: papery neutrals, one twilight ink, one scarce gold, and a set of
muted earth tones for categorisation. Nothing in the system is fully saturated and nothing is
pure white or pure black.

The frontmatter carries the light theme as canonical. Dark counterparts for every themed token
live in `.impeccable/design.json` under `extensions.colorMeta[*].dark`, and are applied by an
attribute selector on `:root` so a manual override beats the system preference in either
direction.

### Primary

- **Twilight Indigo** (`{colors.ink}`): the ink the app is written in, and the primary action
  fill in the light theme. Also the ground of the pray card, so it reads as the app's identity
  colour even though it spends most of its time as text. It is **not** the PWA theme colour:
  the per-scheme `theme-color` meta tags in `app.html` carry the page ground (linen, and
  `#1b2035` in dark) so the in-page browser chrome matches the page rather than the pray card.
  **Known open finding:** the Web App Manifest spec has no per-scheme `theme_color`, so
  `static/manifest.webmanifest` states one static value (linen). An installed PWA's OS-level
  chrome (task switcher, splash) reads that static value and stays linen even on a dark
  system, while the in-page chrome correctly follows the meta tags. Accepted for now; would
  need a server-generated manifest to close.
- **Twilight Indigo Soft** (`{colors.ink-soft}`): secondary text, field labels, inactive
  navigation, prayer bodies in list context, and every icon button at rest. The workhorse for
  anything present but not being read right now.

### Secondary

- **Candle Gold** (`{colors.gold}`): the decorative half of the gold pair. Hairlines, the tint on
  gold-filled buttons and active chips, the answered-note blockquote's 2px rule, and the primary
  action fill in the dark theme. Never a large surface, and never text.
- **Deep Candle Gold** (`{colors.gold-text}`): the same gold taken dark enough to be read.
  Everything gold that is *text, a state marker, or a boundary that has to be perceivable* uses
  this: rubric labels, answered dates, verse numbers, the passage drop cap, the active navigation
  underline, the active set-chip border, the **gold button's border**, the focus ring, the
  `.hairline` and header rules (through `{colors.rule}`), the music progress value, the volume
  slider's `accent-color`, and the verse-context expand label. `{colors.gold}` measures 2.76:1 on
  linen, so it fails as text and as a focus indicator; this measures 5.07:1 on linen and 5.35:1 on
  paper. In the dark theme both tokens resolve to the brighter gold, which already clears 4.5:1 on
  both dark grounds.
- **Candle Gold Soft** (`{colors.gold-soft}`, gold at 33% alpha): the pray card's internal rule,
  where it sits on twilight ground with a fill to lean on. It is **not** used as a control border
  on linen: on paper it measures 1.38:1, the same 1.36:1 absence that disqualified it as a
  hairline, which is why the gold button's edge is `{colors.gold-text}` instead.
- **Rule** (`{colors.rule}`, deep gold at 50% alpha): structural rules that separate regions, the
  header rule, `.hairline`, and the divider above Prayer sets. Built from `{colors.gold-text}`
  rather than `{colors.gold}` because gold over linen tops out near 2:1 even at full opacity, so a
  gold-soft hairline measured **1.36:1** and was, in practice, absent. This measures 2.05:1: a
  divider is decorative and is not held to the 3:1 a control boundary needs, but it does have to
  be visible.

### Tertiary

The tag palette (`{colors.tag-clay}` through `{colors.tag-stone}`): ten muted earth tones offered
as swatches when a user names a tag. They are close in character but **not** matched for
lightness: measured against paper they span 3.10:1 to 7.43:1, so the raw values cannot be used as
text on either ground. A chip therefore never paints the stored hex directly. It resolves through
`color-mix(in srgb, var(--tag) var(--tag-weight), var(--ink))`, pulling every tag toward the
current theme's ink, and derives its border and fill from that mix by alpha so all ten behave
identically. `--tag-weight` is per-theme (50% light, 40% dark) because **the pair that must be
measured is the label against this chip's own 10% fill, not against the bare card**: at a flat 50%
that put plum at 4.15:1 and violet at 4.24:1 in dark. At 50/40 the worst of the ten is 4.81:1 in
dark and 5.31:1 in light. Tags read as categories, never as priorities.

A tag chip's fill and border sit at 26% and 70% of `--tag-ink` (raised from 10%/45% in the design
review — turn 1d, "richer wash"): the ten hues read distinctly from a glance instead of nearly
identically, without touching the `--tag-weight` mix or its audited contrast figures.

The pray card's twilight ground is theme-invariant (always dark, regardless of the app's own
light/dark setting), so its tag chips mix toward `--twilight-linen` instead of `--ink`, at a fixed
40% (`--tag-weight`'s own dark-theme value, since this card is always light text on dark ground,
the same direction dark theme mixes in), same 26%/70% fill and border wash otherwise. The worst of
the ten still clears 3.9:1 for the label against its own fill and 4:1 for the border against the
card, matching the real contrast the site's other dark-ground chips already ship at.

Two semantic colours are drawn from the same family, which is why they never look bolted on:
**Clay** (`{colors.danger}`) for destructive actions and errors, and **Pine**
(`{colors.affirm}`) for the saved-successfully message in Settings.

### Neutral

- **Warm Linen** (`{colors.linen}`): the page ground, and the text colour on dark fills.
  Mirrored as an inline `html` background in `app.html` so a slow load or a service-worker
  cache swap never flashes white.
- **Linen Deep** (`{colors.linen-deep}`): sunken and inert areas. Section dividers inside a card,
  the offline notice, the music progress track, and the open state of a row disclosure. Not
  borders: it measures 1.09:1 against linen, which is why fields and quiet buttons moved off it.
- **Paper** (`{colors.paper}`): raised leaves. Card and input backgrounds, one step lighter
  than the linen ground rather than one step darker.
- **Field Border** (`{colors.field-border}`): the edge of anything you can type in or press that
  is not filled: inputs, textareas, selects, **quiet buttons**, outline chips, the colour
  disclosure.
  Linen Deep was doing this job at 1.15:1 over paper, which left a text field with no perceivable
  boundary at all; this measures 3.34:1, the floor for a control boundary.

### Named Rules

**The Rubric Rule.** Gold is scarce and structural. Sanctioned uses are exactly: rubric labels
and answered dates, hairlines and the header rule, the active navigation underline, verse numbers
and passage drop caps, the answered-note blockquote rule, focus rings, the border and tint of a
gold button, the active set chip, the music progress value and the volume slider's accent, the
verse-context expand label, the primary action in the dark theme, and the act of committing an
answer on the pray card. Any other use of gold needs a reason. This list is exhaustive on
purpose: if a new gold use is not on it, either it is wrong or the list is, and the list gets
edited in the same commit.

**The Two Golds Rule.** `{colors.gold}` draws; `{colors.gold-text}` is read. If a gold thing is
text, an icon, a focus ring, or the only marker of a state, it takes `{colors.gold-text}`. If it
is a hairline, a rule, a border beside a fill, or a tint, it takes `{colors.gold}`. Never set
`color:` to `{colors.gold}`.

**The Two Grounds Rule.** Linen is where you organise; twilight is where you pray. Do not
introduce a third ground, and do not use the twilight panel for anything that is not the act of
prayer itself.

**The No Pure Values Rule.** Never `#fff` or `#000` as a surface, a text colour, or a border. The
lightest surface is paper and the darkest ink is twilight indigo. The one sanctioned exception is
the dark theme's ambient shadow, which uses black at 13% and 15% alpha (`#00000033`, `#00000026`):
a shadow is absence of light rather than a colour, and tinting it indigo on an already-indigo
ground makes it disappear. The rule was written absolutely and the shadow predated it, which made
this document wrong rather than the code.

## Typography

**Display Font:** Fraunces Variable (with Georgia, serif)
**Body Font:** system-ui (with -apple-system, Segoe UI, sans-serif)

**Character:** Fraunces is a soft, high-contrast variable serif with an old-style warmth that
suits devotional text without tipping into calligraphy. Pairing it against the plain system sans
does the system's heaviest lifting: the serif carries everything a person reads or prays, and the
sans disappears into being controls. Because Fraunces is variable, weights are used at unusual
values (380 for prayer bodies, 550 and 560 for titles, 620 for the wordmark) rather than snapping
to 400/700.

### Hierarchy

- **Wordmark** (`{typography.wordmark}`, italic): "Heartfelt" in the header, and nowhere else. The
  only italic in the chrome, and the only place the display face is used decoratively. The auth
  screens used to put this class on their `<h1>`, where it set no size at all and so resolved to
  the UA default 2em: the brand became the largest type in the app, on the four screens with the
  least to say. They now name the brand in a rubric, as the locked screen and Settings do.
- **Display** (`{typography.display}`): the prayer title on the pray card. Set on twilight ground
  at a lighter weight than page headlines, because it is being read slowly rather than scanned.
- **Headline** (`{typography.headline}`): page titles ("Prayers", "Answered", "Sign in", "Locked",
  "How would you like to pray?"). One per screen, directly under a rubric, at 1.6rem on every
  surface including the pray picker and the locked screen, which each carried a 1.5rem of their own
  until it was measured.
- **Title** (`{typography.title}`): prayer names in lists, reading citations, and settings block
  headings. The verse-of-the-day citation sits here too.
- **Reading** (`{typography.reading}`): prayer bodies on the pray card, scripture passages, the
  verse of the day and its surrounding context, and answered-prayer notes. Line height 1.7
  throughout and `white-space: pre-wrap` so a user's own line breaks survive. Scripture passages
  take a gold drop cap (2.6em, floated) and superscript verse numbers set in the sans.
- **Citation** (`{typography.citation}`): scripture citations, the verse-of-the-day citation, and
  the answered-note blockquote. Not the body of a lectionary passage: that is a reading, and it is
  set in Reading.
- **Body** (`{typography.body}`): all interface text.
- **Secondary** (`{typography.secondary}`): a prayer's body where it is being *scanned* rather than
  read or prayed, in soft ink. This is one role and two surfaces only: the truncated preview under
  a prayer row on `/prayers`, and the same preview on `/answered`. See The Words Get The Serif Rule
  for why this is a sanctioned exception rather than a contradiction of it.
- **Control** (`{typography.control}`): buttons, navigation, `.muted` lines, error text. The sans
  at 550 is what every operable thing in the app is set in.
- **Label** (`{typography.label}`): form labels, in soft ink, above their field. Also the small
  explanatory paragraph under a settings heading.
- **Chip** (`{typography.chip}`): tag chips and the tag toggles in a filter row or the editor.
  Three related tiers borrow other declared steps rather than adding their own: set chips take
  Label (0.85rem) because they are buttons carrying a name, the count chip beside a picker heading
  takes Control (0.9rem), and the pray card's outline chips take Rubric (0.72rem) so they stay
  quieter than the prayer. Four sizes, all of them already in the ramp.

Eleven steps is more than a display scale needs, and deliberately so: the app runs two scales at
once, a reading scale in Fraunces (1.75 / 1.6 / 1.15 / 1.05) and an interface scale in the system
sans (1 / 0.95 / 0.9 / 0.85 / 0.75 / 0.72). Adding a twelfth means one of these roles was missing,
not that the ramp needs another neighbour: 0.78, 0.8 and 1.1 were removed for exactly that reason.
- **Rubric** (`{typography.rubric}`, uppercase, gold): the small-caps section marker borrowed from
  liturgical books. Appears above headlines and above each group of choices. Its dark-ground twin
  on the pray card uses the same metrics in the brighter gold.

### Named Rules

**The Words Get The Serif Rule.** If a person reads it or prays it, it is Fraunces. If it is
chrome (buttons, labels, navigation, counts, rubrics), it is system UI. This is the single most
load-bearing typographic decision in the app; a new component that sets prayer content in the
sans is wrong, and a button that sets its label in the serif is equally wrong.

The boundary is *reading versus scanning*, and it needs stating because this rule and the
Secondary role appeared to contradict each other for as long as both existed. Wherever a prayer or
a passage is there to be read or prayed in full, it is Fraunces: the pray card, the answered panel,
the answered-note blockquote, the verse of the day, the lectionary passages. A truncated preview
under a row in a management list is not being read, it is being scanned to find the row, so it
takes Secondary in the sans. That is a boundary, not a loophole: if a surface shows a prayer's full
text, it is Fraunces regardless of which route reached it.

**The One Headline Rule.** One headline per screen, and it sits beneath a rubric rather than
above it. The rubric says where you are; the headline says what to do. On a screen with no larger
location to name (the auth screens, the locked screen, Settings) the rubric names the app and the
headline names the act: rubric "Heartfelt", headline "Sign in". The brand is never the headline.

## Layout

A single centred column, `max-width: 40rem`, padded `1rem 1rem 3rem`. There is no sidebar, no
multi-column grid, and no wide breakpoint that introduces one. Everything is designed
phone-first and simply becomes comfortably margined on a desktop.

The frame is: header (wordmark plus two icon buttons, then a wrapping text navigation row),
a gold-soft 1px rule, `1.5rem` of air, then `main`. An offline notice, when present, sits between
the rule and the content as a linen-deep well. The footer is a single centred "Lock" icon button
`3rem` below the content.

Auth and locked states abandon the frame for a `100dvh` grid with `place-items: center` and a
single centred card, so signing in and unlocking feel like a threshold rather than a page. The
widths are not uniform and are chosen per screen by content: `24rem` for unlock and sign-in,
`26rem` for recovery, `28rem` for the signup screen that has to show a twelve-word phrase.

Lists are CSS grid with `0.75rem` gaps, never flex-wrapped rows, the tag editor's rows included.
Action clusters are flex with
`0.5rem` gaps and `flex-wrap: wrap`, which is what keeps dense rows (prayer actions, set tools,
the music row) from ever overflowing a narrow viewport.

Spacing follows an observed rhythm rather than a formal scale: `0.25rem` for tight adjacency,
`0.5rem` between siblings, `0.75rem` between list items, `1rem` inside cards, `1.5rem` between
sections, `2rem` before a list heading, `3rem` for the footer gap. The `spacing` tokens in the
frontmatter name that rhythm; the code does not yet reference them as variables.

There is exactly one width breakpoint, `480px`, used in two places: to give the music volume
slider its own line, and to collapse the recovery-phrase columns. Prefer restructuring with wrap
and grid over adding a second breakpoint.

### Named Rules

**The Single Column Rule.** One column, 40rem, always. New surfaces do not get a wider frame or a
second column; if content does not fit, it is too much content.

## Elevation & Depth

The system is flat at rest. Surfaces separate by tone (linen ground, linen-deep wells, paper
leaves) and by hairline borders, not by shadow. Cast shadow is reserved for two things: the
surface you are currently acting on, and the object you are physically holding.

### Shadow Vocabulary

- **Ambient** (`box-shadow: 0 1px 3px #23294614, 0 4px 16px #2329460d`): the only resting shadow
  in the app, applied to cards. Two layers, both in twilight indigo at very low alpha, so the
  shadow reads as warm rather than grey. Deepens to `0 1px 3px #00000033, 0 4px 16px #00000026`
  in the dark theme, which is the one exception The No Pure Values Rule now names explicitly.
- **Focus** (`box-shadow: 0 8px 32px #23294640`): the pray card only. Lifts the praying surface
  clearly off the page.
- **In hand** (`box-shadow: 0 12px 28px #23294640`): a prayer row while it is being dragged to
  reorder. Removed the moment the drag ends.

### Named Rules

**The Lift-Is-Meaning Rule.** Depth is never decoration. If a surface casts a deeper shadow than
ambient, it must be because it is the focus of the screen or is under the user's finger. Hover
does not lift anything.

**Repeated rows do not get ambient shadow.** Ambient shadow marks a single distinct surface —
one verse-of-the-day card, one pray-cta, one form. A list of ten prayers is not ten surfaces; it
is one list, and ten stacked shadows read as texture, not focus. Prayer and answered-prayer rows
use `{components.list-row}` — flush, full-width, divided by a `{colors.linen-deep}` hairline,
the same shape the lectionary disclosure rows on Today already use. A row still earns `{shadow}`
the moment it is actually lifted: dragging to reorder.

## Shapes

Small, consistent, unfashionable radii. `{rounded.sm}` (6px) is the default for buttons, inputs,
cards, and wells, and it is deliberately tighter than the current convention. The pray card and the
answered panel are the single exception at `{rounded.lg}` (10px), which reads as slightly softer
because they are large and dark. Anything that names a thing rather than doing a thing is a pill:
tag chips, tag toggles, set chips, and the music progress bar use `{rounded.pill}`. Inputs are not
pills, inline ones included: a field that keeps the standard 6px is recognisably the same field
wherever it appears. Tag colour swatches are circles (`{rounded.circle}`) with a 2px transparent
border that turns twilight indigo when selected.

Borders are 1px and hairline in intent, with one 2px: a selected tag toggle, where the extra weight
is what keeps the state off colour alone. Structural rules are `{colors.rule}` (deep gold at 50%)
on linen and gold-soft inside the pray card. Functional borders (input edges, quiet buttons,
resting tag toggles and set chips) are `{colors.field-border}` at 3.34:1; linen-deep is kept for
sunken *fills* and for the disclosure separators in the readings list, never for the edge of
something operable. Focus is a 2px gold outline at 1px offset, never a glow and never a shadow, on
every focusable element including `<summary>`.

Nothing is clipped to a decorative shape, there are no diagonal or angled edges, and there is no
blur or transparency layering beyond the alpha mixes used for chip fills.

## Components

The character throughout is **quiet but tactile**: restrained at rest, with small honest feedback
when touched, and no ornament that exists to be noticed.

### Buttons

- **Shape:** gently rounded (`{rounded.sm}`), 1px transparent border so variants can add a border
  without shifting layout, `0.9rem` label in the sans at weight 550.
- **Primary:** twilight indigo fill with linen text (`{components.button-primary}`), padded
  `0.45rem 0.9rem`. In the dark theme it becomes a candle gold fill
  (`{components.button-primary-dark-theme}`), applied through `:where(:root[data-theme=...])` so
  variant classes keep winning at their own specificity.
- **Quiet:** transparent with soft ink text and a `{colors.field-border}` border
  (`{components.button-quiet}`). The default for anything secondary; there is no third tier.
- **Gold:** an 18% gold tint with a `{colors.gold-text}` border (`{components.button-gold}`). Used
  for the alternative path in a pair, such as "Shuffled" beside "In order". The border carries this
  variant: the 18% fill measures 1.19:1 against paper, so with a gold-soft edge at 1.38:1 the whole
  control was under the 3:1 a boundary needs and read as a floating label beside a real button.
- **Danger:** transparent with clay text and a clay border (`{components.button-danger}`). Never a
  filled red button.
- **Icon:** borderless, transparent, soft ink (`{components.button-icon}`), at the 44px minimum.
  Carries inline SVG at 13 to 16px, or a short text label: it is the app's standing style for a
  secondary verb (`Edit`, `Archive`, `Restore`, `Clear`, `Edit tags`, `Lock`, `Mark as answered`,
  `Remove from set`, `Delete`, `Archived (n)`, `Back to current`, `Not answered after all`), not a
  footer-only exception. Icons are always inline SVG with `currentColor`, never emoji glyphs,
  because Android renders those as coloured emoji and ignores the CSS colour. A plain typographic
  arrow inside a text label (the verse-context expand reads `Before ↑` / `After ↓`) is text, not an
  icon, and is allowed.
  **Known open finding:** because this variant has no border and no underline, a text-label `.icon`
  sits at the same size and colour as the `.muted` prose beside it, and on `/answered` the only
  action on a row reads as a caption. The rule "keep it out of places where it could be mistaken
  for static text" is not currently kept on the prayer rows or the answered rows. Either those
  verbs take a `{colors.field-border}` edge or they become quiet buttons; until then this document
  is describing an unresolved defect rather than a pattern to copy.
- **Disabled:** `opacity: 0.5` and a default cursor, everywhere, drag handles included. No colour
  change.
- **Hover / Focus:** no transform and no colour animation on hover. Focus-visible draws the 2px
  gold outline. Press feedback is limited to cursor changes (`grab` to `grabbing` on drag handles)
  and the 150ms `transform` transition on non-dragged rows during a reorder.

### Anchor Buttons

An `<a>` that acts as a primary action is styled as a button rather than a link: same fill, same
radius, same 44px minimum. There are two, and they differ on purpose. On a linen page (`Pray now`
on Today) it takes `padding: 0.5rem 1rem` and the body size, because it is a destination and it is
the loudest thing in its card. Inside the pray card (`Add a prayer` on the empty state) it takes the
control metrics, `0.45rem 0.9rem` at 0.9rem, because it sits in a row with real buttons and must not
outweigh them. Both carry `.quiet` and `.gold` the same way a real button does. Do not use either
where a `<button>` belongs; the distinction is navigation versus action.

### Chips

**Filled means selected. An outline chip is a control at rest; a filled chip is either a label or a
control that is on.** That single sentence is the whole system, and getting it backwards is what
made a filter row at rest look entirely switched on.

- **Tag chip** (`{components.chip}`): a `<span>` pill that inherits its colour from a `--tag`
  custom property, with a 70% border and 26% fill mixed from it. 0.75rem, weight 550. Purely
  informational, and the only filled chip that is not a state. On the pray card's twilight ground
  the same wash applies, mixed toward `--twilight-linen` at a fixed 40% instead of the per-theme
  `--ink` mix, so a prayer's tags keep their identity there too.
- **Tag toggle** (`{components.chip-toggle}`): the same pill as a `<button>`, used in the filter row
  and in the editor's tag picker. At rest it is transparent with a `{colors.field-border}` edge and
  ink text: an outline chip, which is also what distinguishes it from the informational chips on the
  rows below. Selected (`{components.chip-toggle-selected}`), the tag's own mix returns as a 10%
  fill with a 2px edge in the same mix, so the state is carried by fill presence and border weight
  rather than by hue: as a hue-only change it measured 1.50:1 on the label and 1.48:1 on the border.
  `aria-pressed` carries the same state, and the horizontal padding drops 1px when selected so the
  chip does not jump wider.
- **Set chip** (`{components.chip-set}`): transparent pill at Label size with a
  `{colors.field-border}` edge, becoming a `{colors.gold-text}` edge plus 12% gold fill when active
  (`{components.chip-set-active}`). Sets are a single-choice filter, so gold marks the active one.

### Cards / Containers

- **Corner Style:** gently rounded (`{rounded.sm}`).
- **Background:** paper on the linen ground; one step lighter, never darker.
- **Shadow Strategy:** the ambient shadow from Elevation, and nothing more at rest.
- **Border:** none. The tonal step plus the ambient shadow is the whole separation.
- **Internal Padding:** `1rem 1.15rem`, rising to `1.5rem` for auth panels.
- **Use a card for one thing, not many.** A card is for a single distinct surface: the verse of
  the day, the pray-cta, a form, an empty state. It is not the unit for a repeated row in a
  list — see List Rows.
- **Outline variant** (`.card.outline`): the ambient shadow dropped for a `{colors.field-border}`
  edge, same weight as an input or a quiet button. For a single-form card sitting on a screen with
  nothing yet in focus — the pray picker's "All prayers" card — where the shadow reads as more
  visual weight than the moment needs. Not a replacement for the ambient shadow generally; a card
  earns the shadow by default.

### List Rows

A repeated row (a prayer, an answered prayer) is not a card: no paper fill, no radius, no
shadow at rest. Rows sit flush and full-width on the linen ground, separated by a
`{colors.linen-deep}` 1px top hairline (`{components.list-row}`), the same shape as the
lectionary disclosure rows on Today. This reads as one continuous page rather than a stack of
notes, and it is what the Lift-Is-Meaning rule actually asks for: the row that is being dragged
to reorder lifts to the ambient shadow and a paper fill for that one moment, and nothing else in
the list does.

**Choice rows.** The pray picker's "By set" and "By tag" groups are a repeated set of small forms
(a name, a count, two buttons), not plain text rows, so a bare list-row is too little — but a
stack of shadowed `.card.choice` per set/tag is the same over-elevation `{components.list-row}`
exists to fix. `.choice-row` is the hybrid: `{components.list-row}`'s flush hairline shape, with
the name/count and the action buttons on one wrapping flex row. The picker's single "All prayers"
entry stays a card (it is one thing, not many) but takes the `.card.outline` variant so the whole
screen reads as one register — no shadow until something is actually lifted.

### Confirmation Dialog

The system had no dialog, which is precisely why three `confirm()` calls got in and rendered
"localhost says" over the most irreversible actions in the app. A destructive confirmation is one
of the few things that genuinely earns protected focus, so it is a native `<dialog>` opened with
`showModal()`: focus trapping and Escape come free and are not reimplemented.

- **Surface:** a paper card, `{rounded.sm}`, the ambient shadow, `1.25rem 1.35rem` padding,
  `min(24rem, calc(100vw - 2rem))` wide.
- **Backdrop:** twilight indigo at 60% (`#23294699`), so the page recedes without going black.
- **Structure:** a title-size heading that asks the question naming the thing (`Delete “Morning
  prayers” for good?`), one muted line of consequence (`Archiving keeps it instead. This cannot
  be undone.`), then the actions.
- **Actions:** a quiet Cancel, then the destructive verb as an outlined clay button. Never a
  filled red button, and never "OK": the confirm button says what it will do.
- **Cancel comes first in the DOM, and that is load-bearing.** `showModal()` focuses the first
  focusable child, so with the destructive button first, opening the guard and pressing Enter
  destroyed the thing it was guarding.
- **It lives in `$lib/ConfirmDialog.svelte`, not in a route.** While it sat inside `/prayers`,
  `Sign out` (which clears the local keys) had no confirmation at all while deleting one archived
  prayer had one. Anything irreversible uses this component.

### Row Disclosure

A list row's actions live behind one 44x44 control rather than sitting permanently in the row.
A native `<details>`/`<summary>` again: the marker is removed, the summary is the target, and the
open state takes a linen-deep fill so it reads as pressed.

- **Use it** whenever a row would otherwise carry more than two persistent controls. Five verbs
  per row, one of them Delete, is what this replaced.
- **At rest** the row is a title and its tags. Editing, archiving, answering and deleting are one
  tap away, not zero.

### Inputs / Fields

- **Style:** paper fill, 1px `{colors.field-border}` border, `{rounded.sm}`, `0.55rem 0.7rem`
  padding, full width, `font: inherit` so fields never drift from body type. Textareas resize
  vertically only, with a `5rem` minimum.
- **Focus:** 2px gold outline at 1px offset. The border itself does not change.
- **Error:** message text in clay at 0.9rem below the field, not a red border.
- **Inline variants** (tag name, new tag, add-to-set) change **only** `width`. They keep the
  standard type size, padding and 6px radius, which is what makes an inline field in a chip row
  still read as a field. There is no compact type step and no pill input.
  **Known open finding:** no error message in the app is bound to its field (`aria-invalid`,
  `aria-describedby`) or announced (`role="alert"`), so a rejected password or a failed save is
  silent to a screen reader. The copy is right and the plumbing is missing.

### Navigation

Five text links in a wrapping row under the wordmark, 0.9rem sans, no underline, soft ink at rest.
The current page turns full twilight ink with a 2px gold underline. Icon links in the header
(currently Help) turn gold when current instead. There is no hamburger, no bottom tab bar, and no
mobile-specific navigation; the row simply wraps.

### The Pray Card (signature)

The system's one dramatic surface. A twilight indigo panel with linen text, `22rem` minimum
height, `2.25rem 1.75rem` padding, `{rounded.lg}` corners, and the focus shadow. Structure from
top: a gold rubric giving the session name and position ("All prayers · 3 of 12"), the prayer
title in the display face, the prayer body in the reading face, optional outline chips, a
gold-soft rule, then the controls. Controls invert to linen fills on the dark ground, with a
gold fill reserved for "Mark as answered". A new prayer flies in from `x: 40` over 250ms, keyed on
prayer id (the key wraps only the prayer, never the controls, so advancing cannot destroy keyboard
focus). The card accepts a horizontal swipe as previous/next, guarded so a one-handed scroll that
drifts sideways cannot skip a prayer: at least 60px of travel, no more than 600ms, and horizontal
movement at least twice the vertical.

Note on theming: the pray card currently hard-codes its own `--twilight-*` token set so it stays
the same twilight in either theme. That is a description of the present implementation, not a
committed invariant; if it is ever made theme-aware, the local tokens are the place to do it.

The end-of-session state reuses the same panel, centred, with the title in italic ("You have
prayed through them all.") and no navigation controls. Leaving is the primary action there:
"Done" takes the linen fill and "Choose again" is quiet, because this app does not push a person
back into a picker.

Controls invert but do not compete. Moving between prayers is what happens on every card, so
Previous/Next leads and sits nearest the thumb; "Mark as answered" is rare and irreversible, so it
is a quiet outlined button below, and gold appears only on the button that actually commits the
answer.

### The Answered Panel (signature)

The same twilight panel, held after a prayer is marked answered, and the reason the pray card has
two moments rather than one. It exists because the app had a considered ending for a session (a
daily event) and none at all for an answer (which may follow years of asking): the old flow wrote
the record and slid to the next card, so the rarest event in the product got the same 250ms
response as pressing Next.

**It lives in `$lib/AnsweredPanel.svelte`, and both paths that produce an answer end here.** While
it sat inside `/pray`, marking a prayer answered from the list wrote the record and redirected into
a list, which is the path a person is more likely to be on when they remember. A ceremony that only
one route reaches is decoration on the route that happened to be designed first. Like the pray card
it names its own `--twilight-*` set so it holds one ground in either theme, and it keeps its own
focus ring for the same reason.

- **Structure:** the date as a gold rubric ("Answered · 3 August 2026"), the prayer's title in the
  display face and italic, the note just written in the reading face at soft linen, the gold rule,
  then a single "Continue".
- **Behaviour:** nothing advances on its own. No timer, no auto-dismiss. It carries `role="status"`
  so the moment is announced, and the music player is not rendered beneath it.

### Reading Disclosure

The lectionary readings on Today are native `details`/`summary` elements with the marker removed:
citation in the display face on the left, reading type as a small uppercase soft-ink label on the
right, separated by 1px linen-deep top borders. Opened, the passage sets in the reading face with a
gold drop cap and gold superscript verse numbers.

### Music Player

A centred row beneath the pray content: a quiet icon play/pause button with inline SVG, a compact
`select` for the track, and a range input with `accent-color: gold`. A 3px pill progress bar sits
under the row, linen-deep track with a gold value, appearing only once a duration is known. The
whole cluster is deliberately plainer than the pray card above it.

## Do's and Don'ts

### Do:

- **Do** set anything a person reads or prays in Fraunces, and anything they operate in system UI.
  This is The Words Get The Serif Rule and it is not negotiable.
- **Do** open a *page region* with a gold rubric (`.rubric`) above its heading, not a coloured bar
  or an icon. A heading inside a card (a settings block, a help section) stands on its own: rubrics
  mark where you are on the page, and one per card would make seven of them mean nothing.
  **Known open finding:** on `/prayers` and the pray picker those region rubrics are the *only*
  label a region has, and a `<p>` is not a heading, so a screen reader gets a flat run of prayer
  titles with no way to reach the Sets region at all. A rubric that is invisible to assistive tech
  is not doing the job this rule claims for it.
- **Do** reach for the existing classes before writing new CSS: `.card`, `.rubric`, `.hairline`,
  `.chip`, `.quiet`, `.gold`, `.icon`, `.muted`, `.error`. New surfaces should mostly be composition.
- **Do** use the twilight ground only for the act of prayer, and keep everything else on linen.
- **Do** style both themes in the same edit. Add the dark counterpart alongside every new colour,
  and use `:where(:root[data-theme='...'])` so variant classes keep their specificity.
- **Do** keep destructive actions as outlined clay buttons, and errors as clay text below the field.
  Two do not currently: `Delete` on a prayer row and on a tag row are borderless clay text
  (`.icon.danger-text`) inside a disclosure. That is the same open finding as the `.icon` verbs
  above, and the more serious half of it, because the borderless thing is the irreversible one.
- **Do** wrap dense action rows (`flex-wrap: wrap`, `0.5rem` gap) instead of adding a breakpoint.
- **Do** use inline SVG with `currentColor` for icons at 13 to 16px.
- **Do** keep new radii at 6px, or a pill for anything that names rather than does.
- **Do** respect `prefers-reduced-motion`, which the global reset already honours by killing all
  animation and transition.
- **Do** size a tapped control by its tier. **Buttons, icon buttons and anchors styled as
  buttons take a 44px minimum** (`min-height: 2.75rem`, and `min-width` too when the content is
  an icon), applied on the base `button` and `.icon` rules so a component cannot forget. Keep the
  visual mark as small as the design wants, an 18px colour disc or a 14px handle, and pad the hit
  area out around it. **Chips are the one deliberate exception**: they stay at 28px so a filter
  row reads as a row of labels, and they earn it under WCAG 2.5.8 by keeping at least 8px of
  spacing (`gap: 0.5rem`) between neighbours. Inline links inside a sentence are exempt, as 2.5.8
  allows. Nothing else gets an exception, and per-component overrides that shrink a target below
  its tier are drift, not design.
- **Do** carry a toggle's state in `aria-pressed`, a choice's in a real `<input type="radio">`, and
  announce anything that changes without a page move through a `role="status"` region. State that
  exists only as a class, an opacity or a border colour does not exist for half the people using it.
- **Do** reach for the native element first: `<details>` for a disclosure, `<dialog>` with
  `showModal()` for a confirmation, `<progress>` for progress. They bring keyboard behaviour,
  focus handling and Escape with them.
- **Do** let a write happen offline and queue it. The whole encrypted book is on the device; the
  only thing that genuinely needs the network is changing the password.
- **Do** distinguish "empty" from "not loaded yet" before rendering an empty state. `dataLoaded`
  exists for this: treating an unloaded store as an empty one is what turned the pray picker into
  a dead end that could not resolve.
- **Do** acknowledge a change the person cannot see. Every toggle, reorder and save writes to a
  `role="status"` region, because a list that quietly rearranges itself confirms nothing.

### Don't:

- **Don't** spend gold on a surface fill, a large area, or decoration. Check The Rubric Rule's list
  first.
- **Don't** use `#fff` or `#000`, and don't introduce a saturated accent. The palette is low-chroma
  on purpose.
- **Don't** add streaks, day counters, progress rings, confetti, badges, or any language that scores
  a person's praying. This is the sharpest rejection in the system.
- **Don't** build stat tiles, KPI rows, metric card grids, dense toolbars, or a sidebar. Heartfelt is
  not a dashboard, even on Settings.
- **Don't** add hero photography of hands, sunsets, or candles, script or handwriting fonts, sepia
  overlays, cross iconography, or a quote set over an image.
- **Don't** use gradient text, glassmorphism, backdrop blur, radii of 16px or more, emoji in section
  headings, or neon dark-mode accents.
- **Don't** lift a surface on hover, or animate colour on hover. Depth means focus or touch only.
- **Don't** give every row in a list its own card and shadow. That is decoration wearing the
  costume of a rule the system already has one of — see Repeated rows do not get ambient shadow.
- **Don't** exceed the 40rem single column, or add a wide breakpoint that introduces a second column.
- **Don't** give tag colours different lightness values to imply priority. They are categories.
- **Don't** set prayer or scripture text in the sans, and don't set button labels in the serif.
- **Don't** use `confirm()`, `alert()` or `prompt()`. The confirmation dialog above is the answer,
  and its copy names the thing being destroyed.
- **Don't** convey a state with opacity, and don't convey it with hue alone either. Dimming an
  interactive label drops it under 2:1; a fill that only changes colour between on and off measures
  around 1.5:1 between its two states. An unselected chip is an outline chip, not a faded one, and a
  selected one changes fill presence or border weight as well as colour.
- **Don't** put a bare `opacity: 0.5` on a disabled control without saying why it is disabled.
- **Don't** add a twelfth type step. The eleven cover both scales; if none fits, the role is
  missing, not the size.
- **Don't** write a rule into this document that the code does not keep. A standard that is
  trusted and wrong is worse than no standard: the 44px line sat here while the base button
  shipped 38.72px, and the quiet-button border was documented as fixed while it measured 1.09:1.
  If the code cannot follow a rule yet, say so here in the same breath. The **Known open finding**
  notes above are that promise being kept; they are not permission, and each one names its fix.
- **Don't** describe an implementation this document has not read. Its arithmetic held under audit
  (fourteen stated contrast figures, all fourteen correct) while a dozen of its sentences described
  code that did not exist: pill radii on inline inputs, `opacity: 0.45` filter chips its own Don't
  forbids, a headline size two surfaces did not use, twilight as the PWA theme colour. Prefer stating
  a rule and a measurement, which stay true, over describing a class, which drifts the moment
  someone edits it.
- **Don't** measure contrast against the wrong pair. A chip's label sits on the chip's own fill,
  not on the card behind it; a focus ring sits on whatever ground that component owns. Measure
  what a person actually looks at.
- **Don't** blame the connection in an error message. A lost connection queues the write, so a
  failure that reaches the person is a server refusal and needs different words.
