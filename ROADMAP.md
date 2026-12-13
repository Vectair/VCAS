# ROADMAP — VCAS implementation backlog

This is the project's **designated implementation list** — ideas and known
gaps worth exploring as the app develops, in one place. It did not exist
before 2026-09-17; before that, this material was scattered as inline
"not yet done" notes buried inside dated CLAUDE.md entries, with no single
place to see it all. Created specifically to fix that.

**How this differs from the other two docs**: CLAUDE.md is a dated
changelog — decisions, history, and *why* things are the way they are; it
records what happened. README.md is user/setup-facing documentation — what
the app does and how to configure it today. This file is the *future* —
things not yet built, in enough detail to pick up without re-deriving them.
When something here gets built, move it out (delete the entry, or leave a
one-line "done, see CLAUDE.md's <date> entry" pointer if it's likely to be
searched for by name later) rather than letting it rot in place as a stale
bullet — that's exactly the failure this file replaces.

Items are dated where they trace to a specific CLAUDE.md discussion, so the
fuller reasoning/context can be found there if needed.

---

## Infrastructure & process gaps — HIGHER PRIORITY than everything below (2026-09-18)

Surfaced by a direct "what's missing that isn't on the list yet" review,
not tied to any one feature. These are foundational/process gaps rather
than user-facing features — the project owner has explicitly marked this
whole section as higher priority than the feature ideas and polish items
further down, and work is starting here next.

### 1. The relay source code isn't in version control at all

`adsb-relay/relay.php` and `metar-relay/relay.php` (the CORS relays for
adsb.fi and aviationweather.gov — see CLAUDE.md's "ADS-B data source" and
"Visibility model calibration pass #1" entries) only ever exist as files
handed to the project owner directly via `SendUserFile`, never committed
to this repo. Every session that needs to touch them has to reconstruct
them from CLAUDE.md's own prose description rather than reading a real
file — and this already caused three real, sequential bugs in the same
relay on 2026-09-15 alone (a missing CORS-preflight handler, an opaque
`file_get_contents()` failure mode, and a flat-out wrong upstream URL).
**Fix**: commit the real, currently-deployed relay source into this repo
(e.g. a `relays/adsb-relay/relay.php` + `relays/metar-relay/relay.php`
structure), even though deployment itself stays manual (Bluehost has no
CI/CD hook today) — the goal is a diffable, readable source of truth,
not automated deployment. Needs the project owner to paste in (or upload)
the actual current live file for each relay as the starting point, since
no session has ever had direct access to what's actually deployed.

**Same gap, now a third instance (2026-09-27)**: the internal VCAS data
dashboard (`vectair.org/vcas-data/` — `index.php`/`stats.php`/
`.htaccess`, see CLAUDE.md's own dated entry) is Bluehost-side PHP
handed over via `SendUserFile`, same as the two relays and `log.php` —
not committed here either, for the same reason and with the same fix
available whenever this item is actually picked up.

### 2. No persisted, repeatable automated test suite — STARTED (2026-09-18)

Every verification in this project's entire history — hundreds of
Playwright/Node checks across dozens of features (camera-anchor math,
the rings/dots banded-scale check, label decluttering, the relay
CORS/rate-gate behaviour, colorblind-mode compliance, the manual
compass-calibration flow, etc.) — was built fresh in a session's own
scratchpad and discarded once it passed. There was no `tests/` directory
in this repo and no CI. At the app's current scale (dozens of features
that provably interact — RAW's plot scale, the camera evaluator, the
range-ring/dot coordinate system, the relay dispatch logic) there is
real, growing risk that a future change silently regresses something a
past session already found and fixed, with nothing to catch it.

**A real, committed `tests/` folder now exists** — see `tests/README.md`
for how to run it (`node tests/run.js`, no npm/framework dependency,
matching this repo's own "no bundler, no package.json" convention) and
CLAUDE.md's own dated entries for the full writeup. Covers seven
pure-logic modules now: `geo.js` (50 checks), `visibility.js` (31
checks), `relevance.js` (27 checks), `aircraftExtrapolation.js` (27
checks), `indicators.js` (37 checks), `contrail.js` (24 checks),
`trafficRules.js` (53 checks) — 249 checks total, all verified against
the real, unmodified source (one genuine borderline test-premise bug was
caught and fixed by actually running the suite before committing it, not
assumed correct — the same discipline every one-off verification in this
project's history has already relied on, applied here to code that now
stays in the repo afterward).

**Still not covered, real remaining work, not implied to be done**:
`upperAirProvider.js`/`metarProvider.js` (network-fetch modules — need a
mocked `fetch`), the relay PHP files (blocked on #1 above — no committed
source to test against yet), any DOM/UI wiring (would need a headless-
browser harness, a materially bigger lift than these plain-Node checks),
and no CI runner wiring these into GitHub Actions yet (currently a
manual `node tests/run.js`, a real improvement over zero but not yet
automatic on every push/PR).

### 3. API keys ship in plaintext in the public `config.js` bundle, with no monitoring

`CONFIG.ORS_API_KEY`, `MAPTILER_KEY`, and `TOMTOM_API_KEY` (unlike
`ADSB_RELAY_KEY`/`METAR_RELAY_KEY`, which only exist server-side behind
a relay) all ship directly in the deployed app's own JS, readable by
anyone via browser devtools. Nothing confirms whether MapTiler's or
TomTom's dashboards actually have domain/referrer restriction enabled —
ORS and TomTom in particular have never had the same scrutiny the
adsb.fi/METAR keys got specifically because those two *had* to be moved
server-side (no CORS header). If any of these three leaked and got
scraped, there is no usage ledger or alert the way the two relays now
have via their own `?stats=1` endpoint (see the 2026-09-11 "Relay request
ledger" work) — quota exhaustion or abuse would only be noticed once the
app itself started failing for real users. **Fix**: confirm each
provider's dashboard has origin/referrer restriction actually turned on,
and consider whether ORS/TomTom should eventually get the same
relay-with-ledger treatment adsb.fi/METAR already have, at least for
visibility even if not strictly required for CORS.

### 4. Accessibility beyond colour has never been addressed

The 2026-09-14 colorblind-mode compliance audit covers colour, but
nothing in this app's history has ever touched screen-reader support,
ARIA labelling/roles, or keyboard navigation for Settings, popups, the
Traffic Rules rule builder, or the compass-calibration flow. Not urgent
at the current "a handful of known testers" scale, but a real gap before
any wider release — the same category of thing the Pre-V1 checklist
already tracks for other concerns (adsb.fi attribution, script-load
fragility), just never added for this one.

### 5. No deploy health-check

`.github/workflows/deploy-pages.yml` builds and pushes on every commit
to `main`; nothing afterward confirms the live site actually works. The
2026-09-01 service-worker staleness saga is the concrete example of the
cost: a real regression sat silently live for days because a broken
deploy and a working one look identical from the Actions log alone —
the only signal was a project owner's own manual report. **Fix**: even a
minimal post-deploy smoke check (a scripted fetch of the live URL
confirming the page loads and a key script/asset resolves, or a manual
checklist run after each deploy) would close a real, already-demonstrated
gap.

---

### Admin pages and relays are still not in the repo (2026-10-10)

The admin dashboard (`vcas-data/index.php`, `stats.php`, and now `live.php`
plus the patched Live Pipeline tab) and every relay (`adsb-relay`,
`metar-relay`, `userep-relay`, `live-relay`, `vcas-log/log.php`) exist only on
Bluehost and as one-off hand-off zips, so a future session cannot read or
diff them. Worth committing them under an `admin/`/`relays/` folder with
every secret moved to a git-ignored config file (admin `stats.php` has the
ADS-B/METAR relay keys in plain text; `index.php` holds the password hash;
`log.php` holds a GitHub token). Also: the Live Pipeline snapshot push has no
per-user opt-out and ships real positions — fine for the closed test, must be
removed or made opt-in before any wider release.

## New feature ideas

### Briefing page (2026-09-17)

Proposed as a screen accessible only when stationary or in pedestrian/
cycling mode — the same distraction-gating precedent already applied
elsewhere in this app (the 5mph interaction gates on the LOG button, the
RAW popup's log/suppress buttons, the Hybrid manual-tilt override, 3D
View itself). Two genuinely different halves, worth treating as separate
scoping efforts rather than one screen built in one pass:

- **Static half** — what each part of the app is and how to read the
  symbology. Largely already covered by the existing first-launch
  onboarding screen's own legend (`_renderOnboardingLegend()` in
  `app.js`, which already pulls real icons/colours straight from
  `Visibility.getCategories()` so it can't drift from what's actually
  rendered — see CLAUDE.md's "First-launch onboarding screen" entry).
  The real gap onboarding doesn't cover: it's shown once per install
  and then gone. This half of the briefing page is arguably just "make
  that same reusable content permanently reachable again," not new
  content to author — reuse `UI.displayColor()`/`AircraftSymbol.svg()`/
  `Visibility.getCategories()` exactly as onboarding already does,
  rather than a second hand-copied legend.

- **Dynamic half — the real new work.** A preflight-briefing-style
  synthesis of current/predicted conditions and how they affect
  sightability *by direction and altitude*, e.g. "low-level visibility
  poor due to haze (affects close-in traffic); upper-atmosphere
  conditions favour contrail persistence." Real infrastructure this
  could draw on already exists and needs no new integration:
  `MetarProvider` (surface conditions), `UpperAirProvider` (Open-Meteo
  cloud bands + the pressure-level profile the new Schmidt-Appleman
  contrail check already fetches), `LocalObstruction` (building/
  vegetation density), and `Visibility`/`Relevance`'s own scoring
  internals. Two things genuinely go beyond what the app has today,
  each a real, separately-scoped sub-decision:
  - **Airport/airway/navaid/waypoint proximity.** No aeronautical
    reference data exists anywhere in this app currently (only live
    ADS-B positions and route geometry) — would need sourcing a real
    dataset (e.g. OurAirports' free CSV exports, OpenAIP, or a
    similar open aeronautical database) and almost certainly a new
    CORS relay if the source doesn't send permissive headers, same
    pattern as every other external data source this app has had to
    work around (adsb.fi, aviationweather.gov). Worth checking CORS
    headers on whatever source is picked *before* building against it
    — this project has been burned by assuming a data source's shape/
    headers without verifying directly more than once (see CLAUDE.md's
    ADS-B relay debugging saga, 2026-09-15).
  - **Known schedule data** ("how good is spotting going to be in
    various directions or altitudes" informed by expected traffic) —
    flagged by the idea itself as speculative/"potentially." This is
    a materially larger integration than everything else in this list
    (a real flight-schedule data source, likely paid/rate-limited,
    with its own accuracy caveats) — worth treating as optional/
    deferred within this feature rather than a blocker to shipping the
    rest of it.
  - **Route-aware version**: if a nav route is active, the same
    dynamic content extended along the route — likely traffic hotspots
    en route, destination conditions. A natural follow-up once the
    non-route version works, not a prerequisite for it.

**2026-09-23 update**: the standalone "current conditions" building
block this idea's dynamic half would need is now built and shipped —
see CLAUDE.md's "Weather screen" entry. `MetarProvider` now caches every
cloud layer (not just occlusion-relevant ones), the raw present-weather
string, and the raw METAR text; `src/logic/metarWx.js` decodes all of it
into plain-English labels (cloud cover/height, present-weather phrases,
formatted visibility). A real, standalone top-bar screen, NOT the
direction/altitude-aware sightability synthesis this idea describes —
that harder half (proximity-weighted, by-bearing analysis of how
conditions affect spotting in different directions) is still entirely
unbuilt — but any future work on that synthesis should reuse
`MetarWx`'s decoding rather than re-deriving present-weather/cloud-label
text from scratch a second time.

### Simplified/grouped aircraft type display (2026-09-21)

Direct tester feedback, relayed by the project owner, who agrees: showing
the raw ICAO type designator (`B738`, `B39M`, `B3XM`, `B736`, ... — all
real-world "737" sightings) is more precision than a casual spotter
wants or can parse. Framed as a toggle, not a replacement — testers who
DO want the exact designator (the current default) keep it; a "Simplify"
setting swaps every on-screen type readout for a coarser family/model
label instead ("737" rather than "B39M").

**Status: a real, working first version shipped 2026-09-21** —
`src/logic/simplifiedType.js` (pure lookup, `SimplifiedType.get(icaoType)`,
with a curated starter table covering common mainline/regional/turboprop
families) + `src/simplifiedTypeMode.js` (persisted toggle, mirrors
`ColorblindMode`'s exact shape) + a Settings → Display & Accessibility
row. Wired into every place a type is rendered: RAW/Hybrid indicator
labels, the RAW aircraft-list panel, both popups (RAW and AIR/Hybrid),
and AIR's own map markers. See CLAUDE.md's own dated entry for the full
implementation writeup, the verification, and the reasoning behind the
grouping scheme actually shipped.

**Grouping granularity — CONFIRMED 2026-09-22, not just a guess anymore.**
Direct project-owner confirmation of the rule of thumb: "align the
variants with their root" — Boeing 737/747/757/767/787 collapsing fully
to the headline model number, and Airbus A318/319/320/321 staying four
distinct buckets, are both correct as shipped (the "root" just means
something different per family — the bare model name for Boeing, the
specific series number for Airbus — see `simplifiedType.js`'s own header
comment for the full reasoning). Not an open question anymore.

**Coverage — partly closed 2026-09-22 for the Boeing families
specifically, via a real structural fix, not just more entries.** The
original v1 table enumerated every KNOWN 737/747/757/767/777/787 variant
code by hand — meaning "regardless of what comes after the -" wasn't
actually true yet; a genuinely new variant code ICAO hadn't assigned at
shipping time simply wouldn't have matched. Reworked into a two-tier
lookup: a small set of regex patterns for exactly the families where the
whole point is "collapse regardless of suffix" (Boeing 737/747/757/767/
777/787 — a new variant of any of these now collapses correctly the
moment it starts appearing in real ADS-B data, no table edit needed) plus
an exact table for everything else (Airbus/regional/turboprop, where
"root" means keeping specific numbers apart, so pattern-matching doesn't
help). **Still genuinely partial, not exhaustive** — the exact-table half
(Airbus/regional/turboprop) is still a hand-enumerated closed set, and
GA/helicopter/military types remain entirely uncovered by design (see
`simplifiedType.js`'s own header for why). Anything not matched by either
tier safely falls back to the raw designator unchanged — never worse
than today. The ground-truth observation log already records
`aircraft.type` on every logged sighting, a natural, already-existing
signal for what's showing up unmapped and worth adding to the exact
table — worth checking periodically, no new instrumentation needed.
- **"This is where Vectair as a whole starts to come in"** — the project
  owner's own framing: a shared type→group reference (a new column in
  whatever aircraft-type database Vectair maintains more broadly) is the
  real, durable home for this mapping, not a hand-maintained JS table
  living only in VCAS. The shipped module is deliberately isolated behind
  one pure function specifically so that swap is clean later — every call
  site asks `SimplifiedType.get(type)`, none of them know or care whether
  the answer comes from a static table or a fetched/DB-backed one. Not
  attempted this session — no access to that external database, and it's
  explicitly the project owner's own separate infrastructure, not
  something to build blind from here.
- **Traffic Rules' `typeQuery` condition still matches against the raw
  ICAO type only**, unchanged — a rule for "737" today has to spell out
  every real code via the existing comma-separated OR syntax
  (`B736,B737,B738,B739,B37M,B38M,B39M,B3XM`). Once a real grouping table
  exists, matching a rule's query against the simplified group too (so
  "737" alone matches the whole family) would be a genuinely nice,
  low-effort follow-up — not built this session, kept separate from the
  display-only change actually asked for.
- No native Android Auto port equivalent — same standing gap as every
  other PWA-only feature already tracked above.

### Passive "spotting" collection / gamification (2026-09-21)

Raised in the same conversation as the simplified-type work above, and
explicitly framed by the project owner as a rough idea to capture, not a
scoped feature: something that gamifies identification for a user who's
out doing exercise (walking/cycling, not driving) — collecting/logging
aircraft they pass near somewhat passively, rather than every sighting
needing a deliberate LOG-panel tap. The project owner's own first
instinct was that this might actually belong in a separate app rather
than VCAS itself — a real, open question, not dismissed here, and worth
weighing seriously before any of this gets built: VCAS's own established
identity is two co-equal pillars, navigation and identification (see
CLAUDE.md's "What VCAS is, and isn't"), and a collection/achievement
layer is a different KIND of feature — an engagement mechanic, not a
functional utility — closer in spirit to the "is this actually VCAS, or
a Vectair-family sibling app" question that's already come up for the
Android Auto native-app direction and for where the simplified-type
mapping's own reference data should eventually live. Worth deciding
deliberately, not by default, whether this is a VCAS setting/mode or a
genuinely separate Vectair product built on the same aircraft-tracking
core.

**If it does end up living in VCAS, real design questions worth working
through before building anything:**
- **"Passively spotted" isn't the same thing as "confirmed sighting,"
  and conflating them would be a real mistake.** ADS-B presence nearby
  only means an aircraft was in range — nothing about whether the person
  actually looked up and saw it, which is exactly the distinction the
  existing ground-truth LOG panel's whole design protects (a real,
  deliberate self-report, used to calibrate `Visibility.estimate()`
  against reality). A passive "collection" stream should almost
  certainly be a SEPARATE data path from the observation log, not merged
  into it — diluting the log's own honest self-reported data with
  "was merely nearby" entries would quietly damage the one thing it's
  for. A defensible middle ground: only credit a "collection" entry when
  `Visibility.estimate()` itself already says "Likely" or "Certainly
  visible" for that sighting (real infrastructure already in place,
  reused rather than duplicated) — closer to "was realistically
  spottable" than "was definitely seen," but at least not "was
  detected 40nm away in cloud."
- **No persisted, user-facing identity to hang a "collection" off of.**
  `InstallId` (`src/dev/installId.js`) exists, but is explicitly a
  private, internal-analytics-only per-device identifier — never shown
  to the user, never meant to be. A real collection a person can see,
  be proud of, and watch grow needs actual user-facing persisted state
  (which types/families they've "collected," by the new `SimplifiedType`
  groups this conversation's own simplify-types feature just added — a
  natural, already-built taxonomy to collect against rather than raw
  ICAO codes). A `localStorage`-only version is buildable with zero new
  infrastructure but doesn't survive a reinstall or sync across devices
  — a real, current limitation worth naming rather than discovering
  after committing to a design that assumes otherwise.
- **True passive collection (app closed/backgrounded) needs background
  execution VCAS doesn't have.** The PWA is screen-on-only today (a Wake
  Lock, not a background service) — this is the exact same "Phase 4:
  foreground Service" gap already flagged as not-yet-started for the
  native Android Auto port. A lighter, no-new-infrastructure MVP is
  real though: only count a "spot" while the app is actually open and
  the user is moving on foot/bike (the same speed-band AIR mode and 3D
  View already key off) — genuinely buildable now, just a narrower
  version of "passive" than "collects things while your phone's in your
  pocket and the app isn't running."
- **Mechanic itself is undecided** — a checklist/album (collected vs.
  not, by family), rarity tiers (a 737 is common, an A380 is rare),
  streaks, or something else entirely. Not worked through at all yet;
  flagged as the most fun part to get right and the easiest to
  over-scope if it's picked up.

### User-submitted meteorological data — DONE, see CLAUDE.md's 2026-09-23 "USEREP" entry

Built as USEREP (a real, direct instruction gave it that name — "a
Userep instead of a Pirep"). Both real design forks this entry originally
left open were resolved with direct answers, NOT the way this entry's own
speculation guessed: shared with nearby users in real time (a genuinely
new location-queryable relay, not the existing observation log's
append-only shape), and — the real surprise — allowed to RAISE
`Visibility.estimate()`'s confidence, not just cap it downward the way
this entry assumed "the same discipline should apply here." Abuse/spam
was addressed narrowly (input validation, a 500-report store cap, the
same shared-secret deterrent every other relay already relies on), not
with the corroboration-threshold mechanism this entry speculated about —
flagged in CLAUDE.md's own entry as a real, deferred gap if usage ever
exceeds "a handful of known testers." Still pending: the project owner
deploying the handed-off relay and filling in `USEREP_RELAY_URL`.

### Passive "probably not seen" inference from unlogged aircraft — PARKED (2026-09-17)

**Status: parked, not scoped.** Recorded so it isn't lost, not because
it's ready to build — the project owner's own framing: "it needs further
thought regarding its usefulness" before this goes any further. Don't
treat the notes below as a design to implement; they're the reasoning
that needs revisiting first, not a plan.

The origin: the user's own stated logging behaviour is that they log
*sightings* far more than misses, because sightings are rarer — meaning
the existing ground-truth dataset has a structural bias no calibration
pass has accounted for (every "visibility model calibration" entry in
CLAUDE.md has worked from explicitly-logged observations only). The raw
idea: aircraft that appear/track in the app but are never tapped could
be treated as a weak, implicit "probably not seen" signal for later
correlation review — but whether that idea actually holds up is the open
question, not a detail of how to build it. The real open question is
usefulness, specifically: "not interacted with" conflates "genuinely
wasn't visible" with "was visible but the user just didn't look at the
phone" — a confound the explicit log doesn't have — and it's not yet
clear the resulting signal would be worth the noise, the added volume
this app's own logging infrastructure would need to absorb, or the
schema complexity of keeping it clearly separate from real observations.
Revisit only once there's a clearer view on whether the signal is
actually worth extracting at all.

---

## Known gaps and polish items (pulled from CLAUDE.md's scattered history)

### Visibility model — pending real calibration data, not urgent code changes

- `CONTRAIL_ENGINE_EFFICIENCY` and the six fetched pressure levels
  (`visibility.js`) are reasonable starting guesses, uncalibrated
  against real `visible_contrail` ground-truth data (2026-09-17).
- `LOCAL_OBSTRUCTION_DENSE_THRESHOLD`/`MAX_ELEVATION_DEG` are similarly
  uncalibrated — need real density numbers across known reference
  locations (open airfield vs. suburb vs. city vs. woodland).
- A real airframe-underconfidence pattern was found in calibration pass
  review data (8/32 `visible_airframe` cases sitting exactly at the
  "Possibly visible" tier boundary despite confident real sightings) —
  flagged as a watch-item, not yet acted on; too thin a sample (n=8) to
  retune the 0.167° threshold from on its own.
- `not_visible_obstruction` real cases mostly fall *above*
  `LOCAL_OBSTRUCTION_MAX_ELEVATION_DEG` (only 3 of 9 logged cases were
  at/below the 12° gate) — the local-obstruction feature can only ever
  address about a third of real logged obstruction misses as currently
  scoped. Confirmed, not yet addressed.
- Local obstruction's "no true polygon clipping" v1 simplification
  (centroid-in-radius, not exact geometric intersection) has been
  confirmed to actually bite in real data (a real case with
  `vegetationFeatureCount: 6` but `vegetationDensity: 0`) — accepted
  trade-off, not a bug, but worth revisiting if it recurs often.
- No `visible_lights` observations have been logged yet — the outcome
  exists (added 2026-08-27) but is unexercised, so nothing can be
  learned from it yet.
- METAR relay, Open-Meteo (cloud-band + pressure-level), and TomTom
  Orbis parsing were all built against documented schemas, never
  against a live response — this sandbox can't reach any of those
  domains. Worth confirming real response shapes match once each has
  had real traffic.

### Native Android Auto port — behind the PWA in several places

This project's own established pattern is "synced in dedicated passes,
not every change" — the following PWA features have no native
equivalent yet, accumulated across many passes without a full sync:

- RAW range bands `[2,5,10,15,25,35,50]` (2026-12-13) and Passenger mode —
  native `Indicators.kt` still has the old 5-band array; no passenger mode.
- Traffic Rules (filter/highlight by type/category/altitude/military-
  civil) — no native settings screen, no `military`/`dbFlags` field in
  `NormaliseAircraft.kt`.
- 3D View / sky-compass mode entirely — no `DevicePitch`/
  `SkyCompassLogic` Kotlin ports, no 4th mode button.
- Hybrid manual camera-tilt override.
- Mode-button-order settings (`ModeButtonOrder`).
- TomTom routing provider / `ActiveRoutingProvider` dispatcher.
- Colorblind-safe swatches for Traffic Rules, and the status-pill
  colorblind fix.
- RAW mode's merged nav-status card, screen-space flight-plan line, and
  several of the later RAW-redesign rounds' chrome details (nav/route
  diamond icon colour, rows-backdrop, unbounded-list-to-bounded-list
  fix from 2026-09-16).
- Only 2 status pills natively (adsb.fi/MapTiler) vs. the PWA's 4
  (+ Open-Meteo, + whatever else has shipped since).
- Manual compass calibration (sight a tracked aircraft or tap a map
  landmark to find true North, 2026-09-18) — no native equivalent at
  all; the native port still only has whatever `CompassHeading.kt`
  parity existed before this.
- Ten real route-display/nav-card bug fixes from 2026-09-20/09-21
  (RAW's flight-plan line no longer vanishing when only the leading
  route point falls outside the FOV; the raw-vertex-count truncation fix
  so the line spans the whole route instead of squashing inside the
  first ring; the line no longer tracing the plot's outer edge for its
  entire beyond-selected-range remainder; the merged nav-status card's
  destination-address row now hidden in RAW so ETA sits flush on the
  turn-instruction row; the card itself reworked from a solid opaque
  panel that pushed the square/compass-tape down by its own height into
  a transparent, `pointer-events:none` overlay drawn directly onto the
  radar's own unused black space, so the square starts at the same Y
  whether or not a route is active, matching the design draft's own
  "integrated into the screen, not a floating expansion" layout; the
  follow-up that closed the overlay rework's own remaining gap — the
  compass tape's own ticks/digital-heading/lubber-line, derived from a
  separate `tapeRadius` the overlay rework never touched, now also
  retreat by the merged card's real height while a route is active, so
  the tape's own decorative geometry no longer visually collides with
  the now-transparent overlay text; a follow-up that pixel-measured the
  card's own TEXT against the reference mockup rather than just its
  position, bringing every RAW-scoped font-size and both cards' padding
  down to within a few percent of the mockup's own measured
  proportions; a further correction once that mockup-measured fix was
  STILL reported too large — every readout in the card now matches, to
  the exact pixel, the font-size the app already uses for its own
  passive "SPD ... MPH" tape readout (`src/ui.js`'s `renderCompassRing()`,
  13px), a single internally-verifiable target superseding the mockup-
  approximated one; and finally a cleanup pass, once the card's own
  sizing was confirmed correct, that REMOVED two controls rather than
  restyling them — the 💬 guidance-text-hide toggle (turn-by-turn text
  is now hardwired always-on whenever navigating, "unobtrusive by being
  compact," not by being hideable) and the standalone ✕ cancel-route
  button (cancelling a route is now done via the existing bottom-bar
  NAVIGATION button, which now branches on whether a route is active
  rather than always arming destination-pick mode) — plus deleted the
  compass tape's own digital 3-digit heading readout outright, since it
  was overlapping the merged card's text and the tape's own rotation
  against the fixed lubber line already conveys heading) —
  `RawPlotView.kt`'s own route-line rendering has none of the route-line
  fixes (no FOV-skip, no even-sampling decimation, no range-boundary
  cutoff), and there's no native merged nav-status card, destination-row,
  overlay-vs-floating-panel, tape-clearance, matched-to-the-passive-
  readout font-size, or NAV-button-cancels-route equivalent at all yet —
  its own compass tape (if any) still needs a check for whether it
  carries an equivalent digital-heading readout worth removing too, once
  a native sync pass actually happens.
- A follow-up mockup-matching pass (2026-09-21, later the same day): the
  status pills reordered to Open-Meteo/MapTiler/adsb.fi (was adsb.fi/
  MapTiler/Open-Meteo); the merged nav-status card's content matched
  literally against the reference design mockup — an "ETA " label added
  to the arrival clock, the "SPD " label dropped from the speed readout
  (now unit-first, "MPH {n}"), and the remaining-distance unit uppercased
  to "KM"/"M" (was lowercase, the one distance readout on the card that
  still wasn't); and the curved compass tape's tick-number labels now
  rotate to follow the arc's own tangent (mockup style) instead of
  staying flat/horizontal regardless of position. None of these four
  have a native equivalent either.
- The Weather screen (standalone read-only METAR display, 2026-09-23)
  and USEREP (user-submitted local weather reports feeding
  `Visibility.estimate()`, same day, see CLAUDE.md's own entry) — no
  native equivalent of either at all. USEREP's own scoring change
  (`Visibility.estimate()`'s new `userep` 7th parameter, the one
  adjustment allowed to RAISE a category) would also need porting to
  `Visibility.kt` for the native app's own scores to match the PWA's.
- Two real bug fixes from an actual-drive report (2026-09-23, later the
  same day): RAW's map gesture handlers now disable while RAW is active
  (`map.js`'s `_setGesturesEnabled`), since the exposed canvas could
  register an accidental touch as a real pan gesture and permanently
  freeze the camera while the ownship marker kept tracking the driver's
  real GPS position, walking off-screen; and `EosMap.clearAirMarkers()`
  — written, exported, and never actually called anywhere — is now
  wired into `_enterNavMode()`, so AIR-mode markers no longer linger,
  frozen, on the map after switching away from AIR (previously visible
  as a stale, ghost-looking "duplicate" of a live RAW indicator for the
  same aircraft). Worth checking whether the native port's own
  `VcasMapRenderer.kt`/mode-switch code has an equivalent gap for
  either bug class — not audited there this pass.
- Navigation-button artwork, v2 (2026-09-24): the real inline-SVG Off/On
  button faces (replacing the 2026-09-23 flattened PNGs) have no native
  equivalent — `PhoneAircraftIcons.kt`/`VcasPalette.kt` still draw the
  route/nav button's own icon procedurally, unrelated to either version
  of this PWA-only artwork.
- Mode-row chrome vs. the design mockup (2026-09-24, later the same day):
  the 8-item fix pass (nav-button scale/shape matching the 4 mode
  buttons, a shared black bezel border, the bracket's real per-button
  tick alignment via app.js's new `_updateModeBracket()`, matched
  tick/line stroke thickness with no overshoot, a recoloured 5th green
  stem to the SCREEN label, Screen/Navigation label parity, and white
  separator lines) has no native equivalent — the native bottom bar has
  no bracket/tick concept at all to bring in line with it.
- Passenger Mode (2026-10-03): a Settings toggle exempting a non-driving
  occupant from the LOG/popup 5mph speed gate, with a continuous-dwell
  auto-revert after a sustained stop (`src/passengerMode.js`) — no native
  equivalent at all; the native port's own LOG/popup gating (if any)
  would need the same `PassengerMode`-style exemption ported to Kotlin.

A real full native sync pass — not a single-feature port — is probably
worth scheduling once the PWA's own feature velocity slows down, rather
than continuing to accumulate gaps indefinitely.

### Android Auto native port — car-side phases not yet started

Per CLAUDE.md's own "Long-term destination" scoping note: phases 1-2
(bare CarAppService, MapLibre Native map, GPS-driven camera, ADS-B
polling) are done and confirmed building. Not started:
- Phase 3: routing + `NavigationTemplate`'s own turn-by-turn display.
- Phase 4: foreground `Service` + Android's background-location
  permission flow.
- Phase 5: settings companion screen, feature-parity pass — RAW's dense
  instrument-style look may need real redesign to fit Android Auto's
  own template constraints (distraction-review design question, still
  open).
- `TURN_APPROACH`'s `DECOUPLED_MANEUVER` bearing mode is computed by
  `NavigationCameraEvaluator.kt` but not yet consumed by
  `applyCameraResult()` on the car side.
- No destination pin/marker on the car-side route line.

### Routing / navigation

- Off-route detection threshold (`CONFIG.OFF_ROUTE_THRESHOLD_METERS`,
  50m) is a flat distance cutoff, not mode- or road-type-aware —
  untuned against real field data.
- TomTom's Orbis Routing API doesn't return turn-by-turn instruction
  text (`steps` stays empty) — the guidance card falls back to the
  camera's own geometric turn detection for TomTom-sourced routes. A
  real fix needs a live `instructionsType=text` response inspected
  first, not another schema guess.
- No real live end-to-end TomTom request has been confirmed from the
  deployed app (sandbox can't reach `api.tomtom.com`) — worth
  confirming on a real device now that `TOMTOM_API_KEY` is actually
  filled in (`config.js`, since ~2026-09-20). Same caveat applies to
  the TomTom geocoding fallback (`tomtomGeocoder.js`/
  `activeGeocoder.js`, 2026-09-19) — its request/response shape and
  CORS support were confirmed from TomTom's own official npm-published
  SDK source, not a live device response; worth a real on-device search
  once this is next tested.
- `CONFINE_RADIUS_KM` (200km, both `orsGeocoder.js` and
  `tomtomGeocoder.js`, 2026-09-21 — see CLAUDE.md) is a reasonable
  starting guess for a driving-nav app's day-trip range, not tuned
  against real usage. A destination beyond it now falls back to an
  unconfined retry (same day, see CLAUDE.md's "confined-first fallback"
  follow-up) rather than silently returning zero results, so the
  original "misses a genuinely distant destination" risk is closed —
  what's still untuned is the radius itself, and specifically whether
  200km draws the confined/unconfined line in the right place for real
  searches (too many same-named matches slipping through the fallback
  from just outside the radius, or the fallback triggering more often
  than intended for searches that should have stayed confined).
- `activeGeocoder.js`'s `MERGE_THRESHOLD` (3 — ORS results below this
  count trigger a supplementary TomTom query) is a plain count
  heuristic, not a relevance check — flagged during the 2026-09-21
  TomTom investigation as a possible secondary contributor to "search
  feels minimal," not yet changed or tuned. The confinement-radius fix
  may have already improved this in practice (ORS's own result count
  should better reflect genuine local coverage once it's no longer
  diluted by globally-scattered same-name matches), but that hasn't
  been separately verified.
- `ActiveRoutingProvider` (TomTom-vs-ORS routing) is still switched off
  by default, hidden behind a 7-tap DevMode unlock in Settings — this
  is deliberate (Orbis Routing is still "public preview," per its own
  docs), not a bug, but worth revisiting once real on-device traffic-
  aware ETAs have been confirmed working.
- METAR-based QNH correction for aircraft reporting only barometric
  altitude (no `alt_geom`) — `metarProvider.js`'s nearest-station fetch
  already does the hard part; this would mostly be parsing one more
  field (`altim`) off data already being fetched.

### Sensors / UI polish

- RAW mode's range selector — a tap-and-hold "fan out all 5 values"
  interaction was agreed as the right design (vs. a literal rotary
  knob) but never built; current tap-to-cycle behaviour stays
  "acceptable for now."
- A real, narrow (<360px) device could still overflow the bottom
  bar's mode-toggle row (a genuine floor found at 328px, affecting all
  three modes equally) — deprioritized since it's below this project's
  own 360px worst-case standard and no real device has hit it yet.
- 3D View's `beta - 90` device-pitch-to-elevation mapping is this
  project's own derivation, never confirmed against real hardware.
- A real architectural concern (not yet investigated): 3D View's own
  required near-vertical phone pose (`beta≈90°`) sits close to a
  documented Euler-angle near-singularity in the alpha/beta/gamma
  decomposition Android's `deviceorientationabsolute` path relies on —
  could be a bigger source of "jittery heading" in 3D View specifically
  than plain sensor noise, and none of the smoothing/dead-zone work
  shipped so far would fix it if so.
- `DevicePitch` doesn't reset on `close3DView()` — reopening briefly
  shows a stale pitch for ~150-300ms (self-heals, cosmetic).
- `#view3d-hint` ("Point your phone at the sky…") never hides once
  aircraft are actually in view — cosmetic.
- Android compass landscape-mount correction (`compassHeading.js`) is
  derived from documentation, never confirmed on a real device.
- Magnetic declination correction has never been implemented anywhere
  in this app (compass heading is magnetic, not true, north).

### Other

- Higher-accuracy contrail modelling via Google's purpose-built
  [Contrails API](https://developers.google.com/contrails) (needs a
  Google Cloud key) — worth revisiting as a possible supplement to the
  Schmidt-Appleman/Open-Meteo check now shipped, once real
  `visible_contrail` ground-truth data exists to compare either
  approach against.
- Terrain obstruction model / true line-of-sight — explicitly scoped
  and rejected as disproportionate infrastructure for now (no free
  global high-resolution elevation+building data, no GIS backend) when
  the local-obstruction feature was designed; worth revisiting only if
  that changes.
- Local SDR receiver adapter — a new `RoutingProvider`-style ADS-B
  adapter alongside `adsbExchangeClient.js`, for a self-hosted feed
  instead of/alongside adsb.fi.
- Voice callout: "Traffic, 2 o'clock, A320, 12 miles."
- iOS has no manifest-driven splash mechanism (`apple-touch-startup-
  image`) — the in-page `#launch-screen` overlay covers this today, but
  the gap was noted as still technically open.
- Derive the low-altitude suppression threshold from live GPS altitude
  instead of the fixed sea-level value Settings currently sets
  manually.

## Low-level weather blend: tuning and follow-ups (2026-10-11)

- The blend constants (3 stations, trust 15nm to 40nm, 2h staleness, assumed 1,500ft stratus base for Open-Meteo, 0.35/0.75 severity thresholds) are untuned guesses; revisit against `not_visible_weather` ground-truth logs now that `computed.metar` carries the station list.
- METAR cloud layers above 5,000ft AGL are now ignored (Open-Meteo owns that); check this doesn't cost accuracy for reported BKN 6-12,000ft.
- The Weather screen still shows only the single nearest METAR; could show the blend.
- Native Android port has none of this (still a single-station model).

## Present weather / wind follow-ups (2026-10-12)

- **Tune against real outcomes:** run `tools/backfill_weather.js` (needs mesonet.agron.iastate.edu + archive-api.open-meteo.com reachable) then `tools/replay_log.js <logs> backfill.json`; adjust presentWeather.js / lowLevelWeather.js constants from the `not_visible_weather` crosstab. Entries logged after this change carry `computed.weatherUsed` and need no backfill.
- Unverified live: aviationweather.gov `wdir`/`wspd`/`wxString` field shapes; IEM `asos.py` CSV columns used by the backfill script.
- Not built: TAF windows, Open-Meteo wind in the upwind weighting, native Android port of present weather/wind, showing present-weather effects on the Weather screen.

- **Weather tuning follow-ups (2026-10-12):** `visible_airframe` entries under showers/100% mid+high cover replay to "Very unlikely" (3 cases) — consider capping the upper-air/present-weather effect at "Possibly visible" instead of the worst tier. Open-Meteo cell cover % can't see gaps. Re-run `tools/backfill_weather.js` + `tools/replay_log.js` as the log grows (new entries carry `computed.weatherUsed`).

## Passenger mode follow-ups (2026-12-13)

- Live behaviour is the ORIGINAL passenger mode (CLAUDE.md 2026-10-03): LOG + popup log/Suppress only, 5-minute continuous-stop auto-off, not persisted. USEREP reports and Hybrid manual tilt are now also unlocked for passengers (2026-12-13); 3D View and compass calibration remain locked above 5mph (sensor limit: needs the compass kept live while moving).
- The 25/35nm range bands are untuned guesses; neither they nor passenger mode have been checked on a real device.
