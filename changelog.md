# v4.0 provisional changelog (through 4.0.0-dev.516-brace-copy)

Updated: 2026-12-24. This is a development snapshot of implemented changes, not a final release announcement. Detailed development-build history follows the summary.


## 4.0.0-dev.516-brace-copy

- Lunar ship copy, paste and NBT export/import now preserve attached braces, including branch joints and material. Clones do not refund brace items. Older exports still load without braces. Server update only.

## 4.0.0-dev.515-air-border

- Air TDM now uses an 800 × 800 horizontal border around the existing map. Ships slide along the walls. Removed altitude disqualification and the out-of-bounds timer. Falling into the void still eliminates players. Server update only, no map regeneration required.

## 4.0.0-dev.514-shockwave

- Added pixel vapor, wing trails, a high-speed wind layer and a double pressure wave at 40 m/s. Large blast impacts and explosion packets also produce expanding rings. Client effects only, no world migration or server update required.

## 4.0.0-dev.513-side-hoist

- Added horizontal shell hoists with matching tray animation, reserve counts and arena supply. Existing lifts still feed upward. Both client and server must update.
- Face-connected racks now share ammunition in irregular groups of up to 64 blocks. Feed checks use live neighbors and ship weapons retry discovery after delayed block entity loading.

## 4.0.0-dev.512-hull-drag

- High-speed horizontal resistance now accounts for bow taper, stern wake, exposed steps and active exhaust. Halved the mass-dependent part of the speed penalty. Cached shape corrections act at the center of mass and do not add structural loads. Server-side tuning, no migration required.

## 4.0.0-dev.511-flight-speed

- Added horizontal drag above 20 m/s, increasing gradually for hulls between 1,000 and 9,000 mass units. Rocket burn reduces the extra drag by 85%. Large horizontal thrusters lose up to 8% of drive along travel at speed. These adjustments act at the center of mass without adding structural loads. Server-only tuning, no migration required.

## 4.0.0-dev.510-hull-support

- Broad hull sections supporting substantial mass on both sides receive up to 3.25x structural strength. Sections with at most 16 contacts or at most 500 mass units on either side retain baseline strength. Server-side tuning, no save conversion required.

## 4.0.0-dev.509-light-upload

- Lunar 0.20.54 isolates the ship lighting texture upload from inherited OpenGL unpack strides, offsets and pixel buffer bindings. Client rendering fix, no world or network format changes.

## 4.0.0-dev.508-void-ships

- Ships entirely below the dimension floor now wake within 64 blocks of their hull in 3D. Existing full and distant tracking and physics use a 96-block retention radius. Boarding and joint groups still keep ships active. Server-side change, no save conversion required.

## 4.0.0-dev.507-window-load

- Raised flight structural strength of vanilla glass and panes from 280 to 410. Only half of their wind pressure contributes to structural stress. Physical drag, mass and combat resistance are unchanged. No save conversion required.

## 4.0.0-dev.506-flight-glass

- Reduced vanilla glass mass to 0.45 per block and 0.045 per pane. Raised flight structural strength to 280. Wind projection now follows pane connections. Combat resistance is unchanged. Update both client and server. No save conversion required.

## 4.0.0-dev.505-large-hulls

- Raised direct Ship Assembler limits to 50,000 connected blocks and 64 blocks per axis. Lunar accepts the larger hulls for creation, editing and synchronization. Shipyard blueprint limits are unchanged. Update both server and client. Existing ships need no migration.

## 4.0.0-dev.504-thrust-racks

- Manual airship forward and reverse now request available propulsion. Cruise retains speed control.
- Shell stacks keep 64 rounds and occupy a caliber- and casing-dependent footprint. Each reserve or ready block adds one nine-slot row. Repack legacy stacks if they overlap. Update both client and server.

## 4.0.0-dev.503-ammo-hud

- The cockpit now shows ready ammunition / connected reserves, or a single stock count for direct feeds. Air TDM uses finite virtual ready racks and unlimited reserves. Active guns project a small circle along each bore at 150 blocks. Update both sides for the new HUD.

## 4.0.0-dev.502-ramp-snow

- Excluded sloped steel armor from the Ecliptic Seasons snow overlay so that it keeps its smooth profile in winter. Ordinary stairs, physical snow layers and collision shapes are unchanged. This data tag is supplied by the server or the single-player world host.

## 4.0.0-dev.501-ricochet

- Added one possible ricochet per cannon or turret shot on steel armor. Standard rounds start grazing above 45 degrees from the normal, piercing rounds above 55. Burst rounds never ricochet. A grazing hit retains 20% block wear (minimum one point). The reflected round retains half damage and half the unused range. Existing clients can display the tracer, sparks and sound.

## 4.0.0-dev.500-ammo-cookoff

- Cannon and turret destruction can ignite loaded magazines (20%), ready racks (60%) and hoists (40%). Local shell type, caliber and quantity control the blast. Steel armor reduces damage and stops propagation. Empty equipment and ordinary dismantling cannot ignite. Server-only update, compatible with dev.499 clients.

## 4.0.0-dev.499-cannon-profile

- Removed the protruding side feed port from magazine-fed and belt-fed cannon models in the designer, inventory and world. Client-only visual change. Feed rules and existing designs are unchanged.

## 4.0.0-dev.498-hoist-contrast

- Deepened the cast iron and copper contrast on both magazines and the shell hoist. Hoist shells now scale in diameter with caliber independently of case length. Shell colors, recipes and feed timing are unchanged. Client-side visual update for dev.497.

## 4.0.0-dev.497-shell-hoist

- Ship cannons chamber one round. Use an empty hand on an existing gun to recover surplus rounds. Replace adjacent chest feeds with magazines. Belt and magazine guns up to 40 mm can draw directly from a magazine. Larger guns need a hoist.
- Added linked magazines, hoist-fed ready magazines and parallel vertical hoists displaying the transported shell design. Newly issued starter ships use magazines. Ground turrets and unlimited air TDM supply retain their existing rules.
- Update both server and clients for the new blocks, menus and rendering.

## 4.0.0-dev.496-light-armor

- Reduce hull recoil below 150 mm, scaling from 25% at 20 mm to full recoil at 150 mm. Damage and sustained-fire modifiers are unchanged.
- Steel armor slabs and vertical slabs now weigh 0.5, ramps 0.6 and walls 0.4. Double slabs retain full mass. Armor durability is unchanged. Update the server for physics and the client for matching weight displays.

## 4.0.0-dev.495-cannon-scaling

- Scale cannon block damage by caliber, casing length and barrel length. Blend standard damage with the previous values, preserve the previous burst damage floor and limit piercing depth by caliber. Range, accuracy, armor durability and entity damage are unchanged. Server-only upgrade for dev.492 players.

## 4.0.0-dev.494-cannon-balance

- Server update for dev.492 clients. Extend cannon reach in loaded chunks and reduce dispersion for 100–200 block engagements. Improve block damage and distinguish piercing rounds from blast damage. Keep player damage and protected blocks unchanged.
- Negotiate legacy and fluid-aware terrain channels separately. Older clients retain their existing terrain renderer.

## 4.0.0-dev.493-distant-fluids

- Tint distant water by biome and depth, retain lava brightness after dark and animate distant liquids. Render hanging streams separately from island rock. Update both sides for the new samples.

## 4.0.0-dev.492-terrain-light

- Mask distant terrain under loaded chunks, enforce depth testing and use horizontal distance for the handoff. Match biome and texture colors, directional shading and world brightness. The server rebuilds the terrain color cache automatically.

## 4.0.0-dev.491-distant-tracers

- Show lightweight cannon tracers within 600 blocks of the flight path, including flybys. Keep muzzle velocity, caliber scaling and terrain occlusion. Update both sides for distant traces.

## 4.0.0-dev.490-distance-mesh

- Update both client and server. Lunar 0.20.53 streams display-only silhouettes up to 600 blocks without keeping distant physics awake. Existing sleeping ships acquire silhouettes on their next normal activation.
- Cache stepped hull meshes and show lightweight distant muzzle and impact flashes up to 600 blocks.
- Add island undersides and rock colors to distant terrain, cache region samples during mapping, and build meshes off the render thread with bounded uploads.

## 4.0.0-dev.489-terrain-lod

- Add a distant-terrain level of detail (B1-B4 milestone) that targets integrated GPUs. The server samples only already-generated chunks (loaded chunks through the normal API, unloaded ones by reading region files via ChunkMap.read + ChunkSerializer; nothing is ever generated) into 4-block cells holding top height, average map color and a water flag, and streams them to clients inside a configurable radius (default 1000 blocks) under a per-tick microsecond budget. Clients build impostor region meshes (128-block regions, one quad per cell within the fine range, 2x2-cell merged quads beyond, shaded side skirts at height steps, flat color for water) and draw them with a custom core shader that matches the vanilla fog. Regions fully inside the vanilla render distance are skipped; straddling regions render slightly sunk so vanilla terrain wins the depth test instead of z-fighting. Server config: terrain-lod.toml (world), client config: terrain-lod.toml (client). Known limits: samples are not cached to disk (resampled after restart), terrain edits do not invalidate existing samples, unexplored chunks have no impostor, and the visual result has not been verified in-game yet.

## 4.0.0-dev.488-hull-lod

- Add distance-based level of detail for Lunar hull rendering, aimed at integrated GPUs. Hulls render full detail within 96 blocks, drop sprite-animation tracking beyond that, draw as a single scaled block proxy (the hull's dominant block) out to 300 blocks, and are culled beyond. Hull shadow casting is limited to 96 blocks instead of every visible ship. All thresholds are client config values. A new server config value, shipRangeChunks, extends the range in which ships stay loaded and are sent to clients beyond the server view distance (0 follows the view distance; raising it increases server physics load), which the 300-block hull visibility requires. When the hull shader fails to compile, the near tier still falls back to per-block rendering, but the proxy and cull tiers still bound the cost.

## 4.0.0-dev.487-diagonal-build

- Include diagonal neighbors in builder’s wand previews and placement on the selected plane. The ship assembler now follows face, edge and corner contacts during scanning and validation. Leave an air gap from scaffolds and terrain in all directions. Shipyard blueprint rules are unchanged.

## 4.0.0-dev.486-armor-wall

- Add straight, centered steel armor walls. Stonecut one armor block into two paintable half-thickness walls. Both sides need the new block registration.
- Sustain steam launches with up to 15 ticks of fading forward thrust, capped at the initial deck-relative launch speed.

## 4.0.0-dev.485-hull-vbo

- Fix Lunar hull light sampling and keep static geometry across lighting changes. Restore texture and buffer bindings, report animated hull sprites to Sodium and accept bulk model vertices when its optional API is available. Client rendering only, no world migration.

## 4.0.0-dev.484-tacz-hull-impact

- Fix TaCZ bullets passing through Lunar hulls when TaCZ Tweaks is installed. Its raytracer cancels the bullet tick immediately after the block trace and runs its own impact handler inside the trace call, so the previous trace-return hook fired after the impact was already processed and its replaced result was discarded. The hull clip now also swaps the hit result at the head of EntityKineticBullet.onHitBlock, which both the vanilla bullet tick and the TaCZ Tweaks handler call, and guards against the tweak's double invocation of that method. Known limits with TaCZ Tweaks installed: a bullet that would hit nothing behind the hull still passes through (their handler skips onHitBlock on a miss), and their entity trace still runs on the full segment.

## 4.0.0-dev.483-long-catapult

- Extend steam catapults from 32 to 128 rails and preserve a full charge on reload. Automatic docking now identifies overlong, incomplete, reversed and unloaded runs instead of always suggesting a ground connector. Keep the capture point above the first rail.

## 4.0.0-dev.482-lamp-airflow

- Exclude aviation lights from drag, wind occlusion and wing clearance checks regardless of lamp mode or power. Keep their mass, collision and physical attachment. Update the server for physics and the client for aileron animation.

## 4.0.0-dev.481-lamp-lens

- Tint the aviation light lens and its sides to match the resolved lamp color. Beacon and strobe glass pulse in sync with their flares on terrain and moving hulls. Client-only change.

## 4.0.0-dev.480-overlay-lock

- Draw aviation lights, paint and reinforcement guides, stress highlights, wand and multiblock previews in the same render pass as Lunar hulls. Anchor brighter flares to the lens and keep terrain occlusion. Client-only changes from dev.479.

## 4.0.0-dev.479-tacz-hull-cover

- TaCZ bullets now stop on Lunar hulls. The bullet block trace additionally clips the segment against loaded hulls and the nearer hit wins, so ships work as cover the same way they already do for the mod's own cannons and turrets. Hits keep the backing block position for block-state lookups and events, and the world-space point for the bullet end, entity trace and hit effects. Aim assist also stops seeing through hull cover.
- Known limits: incendiary rounds place fire inside the backing plot, bullet-hole decals do not follow a moving hull, and hull glass stops bullets even when the TaCZ pass-through config would allow it.
- No world migration is needed; update both jars.

## 4.0.0-dev.478-launch-burst

- Double steam catapult launch speed at the same mass, rail length and steam charge. Add a one-second launch pulse with booster camera effects, up to triple-length aft exhaust and luminous trails. Update both sides for the full effect.

## 4.0.0-dev.477-armor-profiles

- Replace stepped steel armor ramp visuals with flat slopes and matching corner meshes. Show the placed shapes of ramps, stairs and both slab types in the inventory. Client assets only, with no changes to collision or saved blocks.

## 4.0.0-dev.476-wand-preview

- Preview builder’s wand extensions on terrain and moving hulls. White outlines mark ready blocks, red marks blocked or missing materials, and the crosshair shows the material count. Update both sides for previews.

## 4.0.0-dev.475-hull-tools

- Add wearable stress goggles for live airframe and brace loads, and a builder’s wand to extend connected faces on terrain or Lunar ships. Survival building consumes matching materials.
- Bundle Lunar 0.20.50 with shared ship placement clearance checks. Update both sides. No world conversion is needed.

## 4.0.0-dev.474-steam-catapult

- Add one-block-wide steam catapults for decks and fixed runways. Combine a rear inlet, 1–32 rails and a stop. Arm a downward mooring connector and hold Shift + forward to launch. Stroke, steam charge, hull mass and carrier motion affect launch velocity.
- Update both client and server. Existing worlds require no conversion.

## 4.0.0-dev.473-cannon-mass-scaling

- Scale ship cannon breech and barrel block masses from `CannonDesign` parameters (caliber, casing, reinforcement, action, profile, and barrel count) relative to a standard block mass of `1.0`.

## 4.0.0-dev.472-impact-feedback

- Resolve cannon and turret impacts before playing hit effects. Distinguish stopped hits, penetration, surface blasts and breaches. Scale debris and smoke with confirmed damage and follow moving hulls.
- Trace piercing shots along their local flight path, account for shaped armor volume and allow reduced surface splash from burst rounds. Selected ship machinery can take splash damage. Update both sides.

## 4.0.0-dev.471-lunar-vbo-light

- Cache static Lunar ship hull meshes in per-ship `VertexBuffer` objects (`StaticHullVbo`) to eliminate per-frame CPU vertex transformations when multiple ships are nearby.
- Add a camera-centered 3D lightmap volume (`ShipLightVolume`) and `lunar:ship_hull` core shader for smooth trilinear world-to-ship lighting interpolation.

## 4.0.0-dev.470-aviation-lights

- Add automatic aviation lights with directional landing lights, navigation colors, beacons and double strobes. Mount on the desired face, override with empty-hand sneak-use or switch all lights from the flight wheel. Update both sides.

## 4.0.0-dev.469-shell-impact-sounds

- Add CC0 medium and heavy shell impact one-shots built from clean full-bandwidth recordings, mixed with the existing material break sound so ground, metal and wooden hits stay distinct. Calibers below 250 use the medium sound; the light impact event was not adopted.
- Replace the cannon malfunction burst with a dedicated explosion, and add sabotage-charge and destroyed-core explosions with matching particles.
- No save migration is required. Update both server and player builds to hear the new sounds.


## 4.0.0-dev.468-hull-drag

- Account for slab, vertical armor, stair and ramp silhouettes in flight drag. Cache partially sheltered surfaces and account for ramp orientation and airflow through gaps. Server-side change, no world migration required.

## 4.0.0-dev.467-paint-wheel

- Scroll with the armor painter to choose 1×1 through 5×5. Preview the area and aim at a corner for even sizes. Existing rollers retain their size. Update both sides.

## 4.0.0-dev.466-armor-paint

- Add steel armor slabs, vertical slabs, stairs and corner-aware ramps. Use the reusable armor painter to apply 15 finishes in connected patches up to 5×5 without consuming supplies. Update both client and server.

## 4.0.0-dev.465-world-map

- Improve terrain shading, foliage colors and territory contrast. Add player faces, fleet silhouettes, grouping, smooth map navigation and target tracking. Update both sides for live markers. Refresh existing terrain with premap.

## 4.0.0-dev.464-combat-tag-fixes

- Fix combat tags failing to count down outside scheduled server hours on dedicated servers, and clear stale non-disconnected combat tags on planned disconnects and relogin.
- Show the combat-tag boss bar immediately upon tagging with the configured duration as its initial maximum, remove obsolete damage/kill handling on invulnerable custody logout proxies, and defer crash-recovery forced logout deaths until after login completion.


## 4.0.0-dev.463-clear-truce

- Operators can use `/islandwar cleartruce <player1> <player2>` to end the timed truce between two nations without cancelling treaties or settlement protection.

## 4.0.0-dev.462-air-results

- Show air TDM survivors and time below the flight compass. Add a launch countdown, spectator feedback and an eight-second result screen after two seconds of ceasefire.

## 4.0.0-dev.461-air-tdm

- Add command-driven airship team deathmatch in a dedicated 500 × 500 arena. Fly temporary copies of piloted ships with isolated inventories, unlimited cannon ammunition and propulsion, and finite rocket propellant. Install the server JAR and restart to load the arena dimension.
- Eliminate a pilot on cockpit destruction, lethal damage or a void fall. No respawns. Survivors decide the result at timeout.

## 4.0.0-dev.460-hull-recoil

- Keep the first ship-mounted shot at full recoil. Each follow-up reduces recoil by 10 percentage points down to 60% on shot five. Each cannon resets independently after more than 10 ticks idle beyond its reload. Server-only update for dev.459 clients.

## 4.0.0-dev.459-deck-gravity

- Lunar 0.20.49 keeps crew movement, jumping and gravity aligned with the deck during rolls. Restore world gravity and inherit hull velocity when walking off the edge. Update both client and server.

## 4.0.0-dev.458-shell-damage

- Scale cannon and turret block damage by caliber and case length. Standard shells break a compact area, piercing shells drill inward and burst shells spread farther. Check protections per block and route direct territory core hits through siege fortification rules. Server-only update compatible with dev.457 clients.

## 4.0.0-dev.457-fleet-radar

- Show neutral core-equipped ships in gray within 300 blocks of the cockpit. Hide neutral and hostile ship names. Identify active siege opponents independently of HUD viewers, including concurrent battles. Foot contacts remain limited to designated carriers. Update both sides for the new radar channel.

## 4.0.0-dev.456-brace-joints

- Attach a wooden or steel brace from a block to the shaft of a two-foot brace. Preview the collar and distribute support and weight across the mounts. Remove branches before dismantling the supporting beam. Existing crossings stay independent. Update both client and server.

## 4.0.0-dev.455-breakup

- Lunar 0.20.48 reports detached hulls. Add a rupture flash, speed-sensitive plasma along exposed leading faces, drifting smoke and embers. Update both sides for the effect.

## 4.0.0-dev.454-ship-walk

- Lunar 0.20.47 aligns passenger movement packets with the current hull pose and interpolates crew positions in ship coordinates. Tilt the standing collision shape, view and player model with the deck. Start sliding above 30 degrees and lose deck support near 52 degrees. Update both client and server.

## 4.0.0-dev.453-carrier-hud

- Limit fleet contacts outside the cockpit to designated carriers in the viewer’s active island battle, including Creative. Pilots retain the 300-block radar.
- Operators can use /islandwar carrier <island> <pilot> <true|false> to mark a piloted, core-equipped ship for the battle HUD only. Update both sides for carrier markers.

## 4.0.0-dev.452-siege-colors

- Keep island battle HUD colors steady when looking up or down. The day and night palettes still follow world time. Only the client needs updating.

## 4.0.0-dev.451-creative-blueprints

- Right-click a cannon or ammunition blueprint in Creative to receive one cannon or one production batch without consuming the blueprint. The shipyard design world is excluded. Check inventory space before granting multi-slot products.

## 4.0.0-dev.450-siege-hud

- Show a side-specific island battle objective, countdown, progress and capture outlines below the flight compass. Creative participants can watch without counting toward infantry captures.
- Show nearby fleet contacts on foot during combat and in creative mode. Identify the opposing nation during active battles independently of diplomatic status. Update both sides for the new HUD. Older clients retain the boss bar.

## 4.0.0-dev.449-war-playtest

- Let operators with Siege management rights claim and announce island wars outside opening hours, then use /islandwar skip. Normal opening counters, costs and settlement still apply.
- Add /moveeartheconomy treasurybypass <player> [true|false] for the current connection only. Exempt treasury deposits leave the shared daily allowance for payments and market purchases unchanged. Server update only.

## 4.0.0-dev.448-rocket-visibility

- Restore terrain faces beside octagonal boosters and fuel cases, reduce dark shading and fit selection outlines to the casing axis. Physical collision remains a full block. Players can update without replacing the dev.447 server.

## 4.0.0-dev.447-war-admin

- Combine the island war operator commands from 4.0.0-dev.446-war-admin with the booster models from 4.0.0-dev.446-solid-rocket-models. Update both server and player builds.

## 4.0.0-dev.446-war-admin

- Add operator commands to list island wars, skip waiting periods, cancel a war with a guarantee refund and grant national influence. Skipped battles use normal combat and settlement rules with a fresh 90-minute window.

## 4.0.0-dev.446-solid-rocket-models

- Replace the solid rocket booster, empty fuel case and charged fuel case block and item models with detailed octagonal OBJ models and new 32x32 textures. The nozzle glow, visible fuel cells and yellow charge bands use the existing block lighting.
- Keep the booster facing and fuel case axis rotations unchanged, so existing placed blocks use the new models without migration. Update both server and player builds.

## 4.0.0-dev.445-siege-beacons

- Show participating players a terrain-following capture circle and a thin, depth-tested sky beam at each active Siege flag. Update both server and client to see the markers.

## 4.0.0-dev.444-defense-flag-mip

- Pad the Defense Flag fabric textures to preserve the block texture atlas mip level.

## 4.0.0-dev.443-island-battle

- Add placeable Defense Flags to normal claimed islands. During an island Siege, infantry can capture or retake flags. Contested flags pause capture.
- Start the battle after preparation. Holding half the flags and controlling the island airspace unlocks core fortification damage, followed by five minutes of infantry occupation.
- Stop defending turrets assigned to captured flags. Retaking a flag briefly reactivates existing turrets without consuming ammunition or power.
- Show objectives and the frontline collapse timer in a boss bar and battle timing in the War tab. Carry held flags and fortification damage into an eligible second battle.
- Settle normal island victories with a territory transfer and guarantee return. On a successful defense, transfer the guarantee to the defenders and apply a truce.

## 4.0.0-dev.442-industry-balance

- Electric processing with a motor module now draws 3 FE per recipe steam unit instead of 2, while steam turbines remain at 16 FE per steam unit. Electric processing keeps a 1.33x efficiency advantage over steam instead of 2x.
- Resin extraction now converts 1 oak log into 3 raw resin per batch. Processing time and steam use are unchanged.
- Ammunition batches now scale continuously with shell size and prorate their material costs instead of stepping at fixed size thresholds. The default 73/340 design still produces 8 rounds from 16 shell and 8 charge materials; processing time and steam use are unchanged.
- No manual save migration is required. Update both server and player builds.

## 4.0.0-dev.441-war-map-action

- Show the War tab's map selection action only when the nation has no pending island Siege notice. Keep the target and preparation status visible on active notices.

## 4.0.0-dev.440-war-hub

- Show island Siege notices, preparation status and start controls directly in the S2 Hub War tab. Keep ongoing Sieges visible below. Open the map to select a target and return to War after filing the notice.
- Show the attack or defense role and the guarantee alongside each pending island Siege. Update both builds to use the new display.

## 4.0.0-dev.439-island-war-access

- Enable island Siege notices in sky worlds without a JVM option. A pending notice protects the selected core from legacy Siege starts while unrelated outposts continue to use the existing rules.
- Keep the 10-minute preparation and battle-ready handoff available through the map and S2 Hub. Update both builds.

## 4.0.0-dev.438-island-war-notices

- Add an opt-in island Siege preparation trial. Use the map to publish a claim and file a Siege notice, then use S2 Hub to declare the start after three server openings. The 10-minute preparation ends in a saved battle-ready state.
- Persist influence, claims, notices and TC guarantees together with treasury transactions. The trial pauses legacy hostile attacks against sky outposts. Battle execution will use the prepared state in a later build.
- Enable the trial on a copied world with the JVM option `-Dmoveearth.islandWarTrial=true`. Update both builds to use the new screens.

## 4.0.0-dev.437-war-island-targets

- Add server-side target resolution for normal-island sieges. Resolve the owner, active outpost core, island footprint and registered mining plants together. Reject partial or conflicting claims, unowned islands, capital islands and targets outside the world border.
- Use the same terrain columns for the claim atlas and world generation. The existing Siege start rules and saved-world format are unchanged.

## 4.0.0-dev.436-spawn-cleanup

- Remove the old capital/outpost swap, its cooldown and unused UI packets. Capital island transfers remain separate.
- Retire random spawn searches, spawn pools and /spawnpool. Keep nation onboarding, valid bed respawns and capital fallback. Old pool files are unused and can remain on disk.
- Remove five unused vehicle and raid policies and their tests. Update both builds. No manual save migration is required.

## 4.0.0-dev.435-hub-cleanup

- Remove the S2 Hub Stats tab, /stats command and dedicated profile payload. Vanilla statistics and existing saves are unchanged. Update both server and player builds.

## 4.0.0-dev.434-worldmap-zoom-burst

- World-map terrain tiles now load in bursts instead of one tile every four ticks. The client sends up to three requests every two ticks (two on integrated servers) with at most eight in flight, prioritising never-loaded tiles and then distance from the screen center, so a fresh zoom level fills several times faster than before.
- While the current zoom level is complete, dedicated-server clients spend idle bandwidth warming the neighbouring zoom levels (one tile per level per call, only while the texture cache has headroom and half the in-flight slots stay free), so wheel zooms frequently hit already-cached tiles. Integrated servers skip the warmup because their sampling runs on the main server thread.
- The server replaces the fixed three-tick cooldown on terrain requests with a per-player token bucket (capacity eight, refill two per tick) and lets a dedicated server hold up to eight in-flight tile requests per player instead of one, so bursts are answered instead of silently dropped. Clients offer below the refill rate, so requests are not dropped into the retry timeout.
- No world migration is needed; update both jars.

## 4.0.0-dev.433-sky-only

- Remove the continental terrain tile loader, river generation, regional ore filters, fixed warehouse placement and Python terrain pipeline. New worlds keep the amplified sky island preset.
- Use sky regions for manual warehouse registration and manually started mining events. Automatic events remain harvest festivals.
- Update both server and player builds. Worlds and data packs referencing the removed map_field density type require migration before loading.

## 4.0.0-dev.432-main-cleanup

- Register Mekanism handlers and balance settings only for relevant installations. Skip clean-water tracking without Mekanism. Existing configuration files and saved data are retained.
- Removed unused assembly, joint, region, track display and random-spawn helpers. Manual spawn mapping remains available.

## 4.0.0-dev.431-lunar-contracts

- Integrated replacement implementations for piston boundary checks, ship pose serialization and fluid rendering queries. The frame format and ship save keys are unchanged.

## 4.0.0-dev.430-lunar-hooks

- Removed the obsolete cross-dimension entity accessor and legacy slot lookup. Consolidated storage tick hooks and avoided redundant lookups during block updates, entity spawning and explosion synchronization. No save migration required.

## 4.0.0-dev.429-lunar-id

- Renamed the bundled Lunar mod and its network and resource namespaces from `moveearth_physics_probe` to `lunar`. Update server and clients together. Ship saves still use `lunar_ship`. The legacy test dimension is now `lunar:shipyard`. Its old directory is not migrated automatically.

## 4.0.0-dev.428-lunar-cleanup

- Removed obsolete Lunar demo ships, test circuits and unused block-change counting. Active ships use same-world storage. Existing ship saves and packet formats are unchanged.

## 4.0.0-dev.427-contact-stats

- Added profiling counters to the Lunar physics contact path, readable with -Dlunar.stats=true: full manifold searches per step, cached-patch refresh successes and failures (failure reasons split into lost contact, flipped normal, and depth drift), SAT contact tests, buried-face recovery loops, and bounding-sphere rejection candidates. The counters sit behind a static final switch that the JIT folds away when the property is off, so normal play is unchanged.
- The buried-face recovery loop in the SAT contact test no longer recomputes per-axis separations and overlaps. The first axis loop stores them in the shared axis workspace and the recovery loop reads them back. Verified bit-identical against the previous build on sliding, resting, spinning, and stepped-terrain scenarios; the measured gain is about one percent, within noise.
- No world migration is needed; update both jars.

## 4.0.0-dev.426-lunar-terms

- Corrected the track assembly prompt and track configuration descriptions for Lunar vehicles. Removed an unused movement warning.

## 4.0.0-dev.425-slim-braces

- Slimmed wooden and steel braces and reduced their mounting plates from 9 to 6 pixels. Existing braces and placement previews share the new appearance. Attachment points, mass and structural strength are unchanged.

## 4.0.0-dev.424-framedblocks-compat

- Optional FramedBlocks integration, active only when FramedBlocks is installed. Framed blocks on Lunar hulls now take their mass from the camo (inner) block instead of the flat modded default, and their drag projection area follows the collision shape silhouette instead of a full cell face, so slopes and panels no longer count as full cubes in air resistance.
- Camo edits invalidate the hull mass cache through a new backing content revision forwarded from block updates, so physics and air resistance reflect camo changes even though the block state itself does not change.
- The integration adds a mass override hook to the Lunar block mass API. Hulls without framed blocks are unaffected. FramedBlocks is a compile-only dependency and is never bundled; without it nothing changes.
- No world migration is needed; update both jars.

## 4.0.0-dev.423-lunarship-clipboard

- New admin command /lunarship (permission level 2) with subcommands copy, paste, export, import, list, and clear. copy captures the looked-at hull, including block entity data, into a per-player clipboard. paste places it as a new stationary ship centered on the looked-at block (or on given coordinates) after a terrain, entity, and hull clearance check. export and import move the clipboard to and from .nbt files in the world's lunar_exports folder.
- Pasted ships receive a fresh identity and backing slot. Block entity data is restored, with embedded backing addresses rebased the same way as fracture transfers. Entities riding a hull, such as minecarts, are not copied.
- No world migration is needed; update both jars.

## 4.0.0-dev.422-ship-glass-depth

- Fixed ships occasionally turning invisible when viewed through another ship's glass (for example tinted glass). Hulls are now drawn in two passes: the opaque parts of every ship first, then the translucent parts (glass and fluids) of every ship. Previously one ship's glass could write depth before another ship's hull was drawn, and the depth test then rejected that hull. The order no longer depends on ship load order or hash iteration order.
- No world migration is needed; update both jars.

## 4.0.0-dev.421-mooring-any-speed

- The approach speed limit for mooring is removed. Auto-dock now catches a hull at any speed, as long as the spin is under 0.5 rad/s and the ports are within 8 blocks and about 20 degrees of alignment.
- Locking still stops the hull instantly and can reposition it by up to 9 blocks, so the connector also works as an emergency brake. Approach with that in mind.
- The action-bar hint now asks only for less spin instead of less speed. No world migration is needed; update both jars.

## 4.0.0-dev.420-mooring-assist

- Mooring is easier to trigger. Connectors accept about 20 degrees of misalignment on every axis instead of 10, up to 0.5 rad/s of spin instead of 0.25, and ground ports up to 8 blocks away instead of 6. Approach speed is still limited to 6 blocks/s.
- Auto-dock now explains itself. While armed, the ship connector lamp and an action-bar hint show whether the port is out of range, the alignment is off, the ship is too fast, or the landing space is blocked, and a successful lock is announced.
- A blocked landing space now reports that the area must be cleared instead of asking for better alignment. Hints are informative rather than errors and repeat at most every two seconds.
- No world migration is needed. Update both the server and the player jar.

## 4.0.0-dev.419-progress-celebrations

- Job level ups and completed technology quests now raise a title with the job or quest name, a short particle burst around the player, and a second layered sound instead of a single action-bar line.
- Level ups and quest completions are written to the chat log as well, so the achievement stays readable after the action bar fades. The new lines are translated in Japanese and English.
- Rapid level ups fall back to the action bar so titles do not stack, and players who are riding, using an item, flying, or recently hit keep the quieter notice.
- This dev build also carries the ship physics rework. Resting ships use almost no CPU and sliding is cheaper, but hull handling can differ from dev.418. Please report odd sliding, stepping, or hull contact.
- No world migration is needed. Update both the server and the player jar for the new messages.

## 4.0.0-dev.418-starter-frame

- New starter ships use solid side supports and under-deck reinforcement to carry engine loads. Existing hulls are left untouched.
- Steam machines and coke ovens now check menu reach at their moving world positions, using the same range as turbines.

## 4.0.0-dev.417-starter-guns

- The starter ship carries two forward-facing 20 × 100 mm cannons with 32 standard tracer rounds in each feed chest.

## 4.0.0-dev.416-starter-ship

- New sky nations start with a registered steam cargo ship near their capital, with water, fuel and steam for the first trip.


## 4.0.0-dev.415-stone-rewards

- The first player in each nation to wash gravel, smelt bronze or fire bricks receives 2 tin dust, 4 bronze ingots or 4 firebricks respectively. Bonuses appear in the technology tree and do not repeat or apply retroactively.

## 4.0.0-dev.414-hull-interior

- Structural fatigue now spares blocks screened by the hull along all six local directions. Interior mass still loads the hull. Opening a sightline exposes the block again.

## 4.0.0-dev.413-brace-through

- Fixed brace placement between outward-facing surfaces. Shafts can pass through their mounting blocks as well as intervening blocks.

## 4.0.0-dev.412-boost-trails

- Braces can pass through intervening blocks. Endpoints still require valid faces, spans and access.
- Active thrusters and burning solid boosters leave short luminous trails during boost, scaled by particle settings.

## 4.0.0-dev.411-mooring-range

- Increased ground connector capture range from 3 to 6 blocks. Preserved approach speed, alignment and clearance checks.

## 4.0.0-dev.410-main-thrust

- Increased medium and large thruster lift and drive for steam and standard engines. Kept spool times, attitude targets, maximum steam draw and the fuel conversion rate unchanged.

## 4.0.0-dev.409-flight-speed

- Added speed-responsive flight camera motion, peripheral color separation, radial blur and streaks. Booster ignition briefly narrows then opens the view. Adjust Flight speed effects in client settings.

## 4.0.0-dev.408-jobs-exp-hud

- Replaced the Jobs boss bar on supported clients with a lower-center EXP counter, profession symbols and up to three recent actions. Repeated gains roll into the total.

## 4.0.0-dev.407-progression-fireworks

- Jobs levels and technology completions now use vanilla Minecraft notifications and sounds. SP milestones, maximum job levels and national age unlocks launch viewer-only vanilla rockets without server-side explosions.
- Nearby achievements share a five-tick celebration window. Age unlocks take priority and earned SP remains visible in Jobs chat.

## 4.0.0-dev.406-magnetic-docking

- Arm automatic docking from the flight wheel or a ship connector. Aligned ground ports snap into place within three blocks at up to six blocks per second. Switching off cancels capture or releases the ship.

## 4.0.0-dev.405-wing-inertia

- Fixed main wings generate 50% more lift up to 24 blocks/s and keep gaining lift up to 48 blocks/s. Stall warnings follow the new curve. Control surfaces and structural lift loads retain their previous calibration.
- Airships coast with 20% of the previous automatic forward braking and 30% lateral correction. Explicit reverse thrust remains available at full strength.

## 4.0.0-dev.404-flight-cannon

- Doubled the airship horizontal speed target to 26 blocks/s. Aircraft gain horizontal cruise thrust at the center of mass without extra engine torque.
- Doubled hull recoil and tripled muzzle flash, smoke, tracer and impact effect sizes. Damage and terrain destruction are unchanged.

## 4.0.0-dev.403-island-claims

- Claim a whole sky island by placing one outpost core. Secure every mining plant first. Held islands suspend standalone plant contests. Releasing an outpost removes the whole holding.
- Existing uncontested active claims expand on load. Conflicting claims remain intact and are reported in the server log. Back up the world before upgrading.
- New capitals generate terrain within 10×10 chunks and reserve 16×16. Existing capital footprints stay intact. The map previews island boundaries and per-island upkeep while districts retain chunk selection.

## 4.0.0-dev.355-vault-map

- Sky worlds now prepare neutral subspace vaults one site at a time before players arrive. Set prepareSkyVaults to false to keep on-visit generation.

## 4.0.0-dev.402-emi-tooltips

- EMI recipe hovers use the machine tooltip layout for processing times, steam, water, fabrication chances and operating conditions.

## 4.0.0-dev.401-brace-sharing

- Braces now share loads simultaneously across each hull section. Doubled timber capacity, tripled steel capacity and softened the compression penalty for long spans. Crossings also provide limited joint reinforcement even with poor leverage.

## 4.0.0-dev.400-wing-loads

- Reduced wing and aileron stress from their own lift and drag. Flight forces, payload mass, engine loads and joint strengths are unchanged.

## 4.0.0-dev.399-wing-spars

- Wing and aileron drag now follows panel orientation. Reinforced spanwise joints in both hull sections and cantilever supports.
- Restored the previous title menu controls and logo while retaining the new meteor effects.

## 4.0.0-dev.398-menu-light

- Added animated title menu outlines, a subtle logo sheen and pixel flares on the existing meteor shower. Reduced motion keeps the menu static and skips the click flash.

## 4.0.0-dev.397-wing-braces

- Calibrated wing and aileron structural loads to 20% without changing flight forces or control torque.
- Switching items cancels brace selection. Sneak-right-click either mount with a matching brace or maintenance wrench to detach it.

## 4.0.0-dev.396-assembly-viewer

- Reworked EMI assembly guides with a full-width model view, compact material counts, timed captions and a draggable playback timeline.

## 4.0.0-dev.395-compact-terminal

- Removed the wide base from machine power terminals. Updated wire anchors, selection bounds and the inventory model for the shorter insulator.

## 4.0.0-dev.394-machine-ports

- All eight steam complexes now accept steam through a rear brass inlet. The separator has a separate water inlet. EMI shows the connections. Reconnect existing pipes at these inlets.
- Machine terminals now support three overhead wires. Both wire previews and installed wires are thinner.

## 4.0.0-dev.393-assembly-facing

- Steam complexes now respect the primary machine facing. Assembly guides keep zoom stable when rotating and preserve manual camera angles during playback.

## 4.0.0-dev.392-assembly-guide

- Added searchable EMI assembly recipes and interactive 3D guides for industrial and shipbuilding equipment. Rotate, zoom, step through layers and inspect connections. Adjustable examples recalculate material counts in the guide.
- Split the eight steam complexes into separate processing categories. Recipes link back to their assembled equipment, including the ovens and ordnance machines. Guide entries are virtual and cannot be placed.

## 4.0.0-dev.391-shared-systems

- Unified ship render transforms and attachment checks for flight effects, braces, hoses and tractor beams. Kept interpolated poses separate from the pose used to draw the hull.
- Shared designer table interaction and packet registration, ordnance machine visibility and reinforcement brush geometry.
- Consolidated time window parsing and asynchronous analytics queries while preserving cache policies and per-query filters.

## 4.0.0-dev.390-common-core

- Shared request tracking across nation invitations and role management to ignore delayed replies after switching screens. Unified panel sizing and confirmation dialogs.
- Consolidated siege persistence, peace action checks, nation applications, player data access, Discord authorization, TaCZ restrictions and PvP loadout encoding. Existing save keys and packet layouts are unchanged.

## 4.0.0-dev.389-brace-lighting

- Timber and steel braces now use the Minecraft lightmap along the span and shade their faces as the ship rotates. Nearby light-emitting blocks on the same hull contribute approximate local lighting. Placement guides retain their green and red tint.

## 4.0.0-dev.388-braces

- Added timber and steel braces. Select two surfaces to reinforce a hull. Braces add mass at both anchors, resist loads along their axes and buckle more easily under compression at longer spans. Assembling a connected hull preserves its braces.

## 4.0.0-dev.387-machine-core

- Unified machine territory checks, linked input tracking, automated insertion tracking, production steps, thermal exchange and port cache updates. Existing machine inventories, save keys and menu data ordering are unchanged.

## 4.0.0-dev.386-mid-monument

- Added the floating black and green MID monument in place of the central island in newly generated sky terrain, with spawn on the east arm. Its solid blocks populate loaded chunks without replacing existing builds.

## 4.0.0-dev.385-flush-coke-oven

- Removed the protruding shutter from assembled coke ovens. The firebox glow and blast furnace shutters remain unchanged.

## 4.0.0-dev.384-retire-vault-chunks

- Retired national vault chunks, including legacy claim reservations and siege loot exemptions. Personal subspace storage and treasury balances are unchanged.

## 4.0.0-dev.383-flexible-assembly

- Steam complexes accept any arrangement around a primary machine in a top corner. Use the wrench on any member. Machine counts, empty inventories and build permissions are still checked.

## 4.0.0-dev.382-machine-links

- Fixed linked steam machine menus falling back to a single machine when hotbar slot six was occupied. Leftover byproducts can be collected directly from each linked row.
- Enabled power terminals on side walls, floors and ceilings. Electrical equipment accepts mounted terminals on any exposed face of the connection block.

## 4.0.0-dev.381-overhead-only

- Removed fixed power cables and their bundle lane. Use overhead terminals for stationary power and cable reels for mobile connections. Updated power port and reel recipes, and switched electric turrets to terminal input.

## 4.0.0-dev.380-overhead-lines

- Added machine terminals, three fixed-height poles and two-click overhead power lines using bare copper wire. The placement guide shows wire cost and the server span limit (24 blocks by default).

## 4.0.0-dev.379-founding-ui

- Founding a nation no longer opens the territory core screen automatically. Right-click the core to open it when needed.

## 4.0.0-dev.378-pixel-flight

- Added pixel-stepped exhaust, drifting white trails, amber muzzle smoke and shared eight-point flares with circular bloom for jets, structural sparks and cannon fire.

## 4.0.0-dev.377-field-resonance

- Replaced the rapid assembly clicks with a quieter resonant field and a continuous directional sweep. Reduced the opening clank and steam hiss while keeping the final latch at full volume.

## 4.0.0-dev.376-reconstruction-audio

- Steam complexes play distinct spatial sound sequences during formation and dismantling. The scan cue follows the server-side midpoint.

## 4.0.0-dev.375-reconstruction

- Steam complexes now rebuild inside an amber block grid. A stepped scan reveals the finished machine and reverses on wrench dismantling.

## 4.0.0-dev.374-assembly-motion

- Matching steam machines now share a casing seam, shaft collars and an upper brace while retaining independent processing.
- All eight steam complexes assemble and disassemble in two seconds with moving housings, workshop sounds and steam. Block damage still releases the structure immediately.

## 4.0.0-dev.373-workshop-audio

- Replaced the synthetic workshop sounds with 20 eight-second machine loops and four event sounds mixed from CC0 recordings. Nearby machines of the same type share a voice. Loops fade when production stops or the machine unloads.

## 4.0.0-dev.372-workshop-sharing

- Stabilizers support adjacent drives. Drive stages touching across their shafts generate additional heat. Check module tooltips for interference and shared support.
- Processors can share a motor through its side faces. Machines touching a radiator's sides split its cooling capacity with the host.
- Sneak and use a maintenance wrench on a steam machine to cycle its direct feed direction. The selected cell sends up to eight accepted items every ten ticks. Inventories and steam connections stay independent.

## 4.0.0-dev.371-steam-workshop

- Open up to three adjacent, equally oriented steam machines of the same type in one screen. Each lane retains its own inventory, module panel, heat and production state.
- Connect conveyors and steam pipes to the exterior of assembled machines. Ore separators accept water at exterior ports. Mount drives on the sides, motors at the rear and recovery or cooling units on top.
- Added optional Cold Sweat ambient temperature sampling and radiator exposure readouts. The fallback is 20 °C.
- Added ten workshop materials, five module crafting recipes, animated machinery, furnace shutters and localized working sounds. Update both client and server.

## 4.0.0-dev.370-machine-hover

- Unified machine hover details using vanilla tooltip frames, measured mouse button labels, color-coded readouts and fill meters. Client-only visual change.

## 4.0.0-dev.369-overclock

- Continuous production raises speed after 1, 3 and 7 working minutes on steam processors, individual crusher lanes, compound machines, ovens and ordnance lines. The maximum speed is 150%. Powered machines consume more steam or FE and active drive modules generate more heat.
- Hover the progress arrow for details. Left/right click to lower/raise the machine's cap. Idle decay begins after 30 seconds. Changing the recipe or weapon design drops a tier. Update both client and server.

## 4.0.0-dev.368-steam-complex

- Added eight wrench-assembled Steam Age machines, enclosed models and batch processing. Fine milling and ore separation provide secondary dust outputs. Keep the upper front-left machine accessible for steam, water and conveyors.
- Update both client and server for the new block states and steam menu slots.

## 4.0.0-dev.367-core-panel

- Replaced the radius wizard on chunk-claim worlds with a compact core status panel, enclosure diagnostics and a centered world map link. Removed the obsolete Hub preview and right-click command tip. Update both client and server.

## 4.0.0-dev.366-succession

- Moved royal succession to the member roster and removed manual capital swaps from the hub and network registration. Capital island transfers remain separate.

## 4.0.0-dev.365-claim-preview

- Use the original world map for claim selection and show server-calculated upkeep before and after expansion in the confirmation menu.

## 4.0.0-dev.364-hub-panels

- Rebuilt the territory and treasury pages around an interactive map, claim review, upkeep breakdown and recent ledger entries. Update both client and server for the expanded hub snapshot.

## 4.0.0-dev.363-sky-terrain

- Soften dry biome borders, taper facility clearings and vary ridge heights above the amplified sky islands. Existing chunks and the strategic island atlas are unchanged.

## 4.0.0-dev.362-bed-respawn

- Respect usable beds inside valid territory on death. Fall back to the capital island if the bed is absent, obstructed or outside territory.

## 4.0.0-dev.361-capital-respawn

- Resolve death respawns on the nation’s capital island before the player is recreated. Search the saved island footprint even if the core is missing and check the destination again after respawn.

## 4.0.0-dev.360-postwar

- Removed post-defeat recovery objectives, aid, rival designation and the separate recovery menu. The existing settlement truce now controls capital protection and prevents new offensive sieges while it lasts.
- Moved independent dispatch contracts and war history under War. Nations pay upkeep and dispatch escrow from their treasuries.
- Update both client and server together for the revised dispatch packets and notification categories.

## 4.0.0-dev.359-hub-sections

- Grouped the nation sidebar under Domestic affairs, Foreign affairs and Other. Home stays at the top, and compact layouts use dividers.

## 4.0.0-dev.358-hub-navigation

- Removed the duplicate technology tree button from the nation home page. The sidebar remains the entry point, leaving the full header width for the nation name.

## 4.0.0-dev.357-nation-hub

- Added a live territory map and direct links to members, role permissions and governance on the nation dashboard. The territory page opens the existing world map in claim mode and returns to the Hub on close.
- Members of democracies can submit new domestic laws for a vote. Constitutional changes, amendments, repeals and treaty proposals retain their existing permissions.

## 4.0.0-dev.356-workshop

- Reworked the steam cannon fabricator and ammunition press with cast iron housings, copper trim and brass fittings. Frame layouts and moving parts are unchanged.
- Added directional models and matching shapes for both design tables, with blueprints and distinct samples on the worktops.
- Added an independent vault layer with lock icons and coordinates for confirmed facilities. No locker contents are shared.

## 4.0.0-dev.354-steam-progress

- Removed the full recipe list shown when hovering over steam machine progress arrows. Recipes remain available in EMI.

## 4.0.0-dev.353-crusher-tabs

- Restored the module tab for linked and upgraded crushers. Select a row's gear to inspect that machine. Gauges show steam or power only.

## 4.0.0-dev.352-steam-palette

- Matched the steam machines, frame and five module sets to the high-pressure steam thruster's metal palette. Darker housings and softer copper shadows keep pipes and trim distinct.

## 4.0.0-dev.351-module-tab

- Added a collapsible module panel to steam machines and turbine generators. Gauge tooltips now show supply only.
- Turbine screens now include the player inventory and support shift-click transfers between inventory and hotbar. Update both client and server together.

## 4.0.0-dev.350-machine-modules

- Extended drive, stabilizer, radiator and heat recovery modules to steam processors, boilers and turbine generators. Electric motors only power processors. Shafts share speed with matching machines facing the same direction.
- Hover over the machine gauge for heat and module readings. Boosted boilers spend extra fuel and boosted turbines consume extra steam.

## 4.0.0-dev.349-steam-art

- Matched the boiler, washer, mixer, compressor, alloy smelter, solid fuel filler, turbine generator and machine frame to the Steam Age crusher. Placed blocks and inventory items share the new models. Operating machines show their active state.

## 4.0.0-dev.348-fixed-lanes

- Routed bundled utility lines on fixed tracks and extended sight glasses and insulation to elbows and junctions. Single pipes adapt to the bundle at their own ends.

## 4.0.0-dev.347-full-width-lines

- Kept bundled pipes and cables at their full three-pixel body width through bends and junctions. Only lanes that cross shift apart.

## 4.0.0-dev.346-cable-bends

- Removed oversized junction housings. Power cable stripes now follow corners and branches, and bundled lines pass through turns on separate tracks while keeping their existing face connections.

## 4.0.0-dev.345-crusher-mounts

- Removed the placement hint from the crusher screen. Adjacent crushers facing the same direction still share a menu.
- Added fitted collars to the installed modules and widened the joint between crushers. The housing unfolds from the seated end of its mount.

## 4.0.0-dev.344-jobs-navigation

- Removed the separate Shared tab from Jobs. The overview now compares personal and shared machine bonuses only for active jobs. The radial tree retains full sharing details for each skill.

## 4.0.0-dev.343-jobs-dashboard

- Added illustrated job cards, XP and available skill points, a career browser and a comparison of personal and shared machine bonuses.
- Kept the radial skill tree and discovery rules. Job shortcuts zoom to the selected branch, with a control to restore the full tree.
- Client UI update only. Job progression, income, permissions and packet formats are unchanged.

## 4.0.0-dev.342-cable-joints

- Added a dedicated power cable fitting for corners and branches. Straight cable runs retain their green stripe.
- Routed bundled utilities through separate sockets at turns and intersections. Single pipes exit junctions at the center of the face. Straight bundles taper only near the boundary.

## 4.0.0-dev.341-sta-art

- Rebuilt the steam crusher and all five module models with blue iron frames, copper trim and subtle baked ambient occlusion. The roller teeth, side wheel and module deployment remain animated.
- Updated the packed module items and adjusted module outlines to match the installed equipment.

## 4.0.0-dev.340-shafts

- Crushers accept two drive stages per side and a motor at the end of a shaft. Speed bonuses travel down aligned rows at 100%, 75% and 50%. Each crusher pays its own power cost.
- Steam drive speed caps at 3× and electric at 4× before skills. Each stage has its own stabilizers. Additional speed increases heat and energy costs.
- Adjacent crushers exchange heat across all six faces. Air gaps, cold biomes and high open-air sites improve cooling. Recovery units can use heat from adjacent machines.
- Added effective acceleration, stabilizer count and running heat balance to each crusher lane's tooltip.

## 4.0.0-dev.339-recovery

- Restored individual gauges and added failure chances below crusher outputs. Failed batches consume ingredients and leave existing output untouched.
- Added stabilizers and water-fed heat recovery for boosted crushers and operating steam turbines.

## 4.0.0-dev.338-crusher

- Prototyped animated steam crushers with linked controls for three independent machines. Creative test modules unfold from portable cases and add rear electric drive, side acceleration or top cooling.

## 4.0.0-dev.337-creative-studio

- Restricted the experimental gun design table, model export and custom handling to Creative mode while development is on hold.

## 4.0.0-dev.336-docking

- Draw unit outlines in vanilla black using the current render pose. Increased mooring capture to three blocks.
- Turrets can precharge before mounting a gun. Routing from the rear targets the matching supply socket.
- Centered steam pipe fittings on even-width accumulator backs.

## 4.0.0-dev.335-pipe-ends

- Aligned disconnected pipe and cable ends within bundles. Only compatible lines extend to a machine face.

## 4.0.0-dev.334-pipe-connections

- Bundles now draw each pipe independently, including on ships. Removed the shared plates and junction boxes. Routes check the channel and face of each machine port.
- Updated steam insulation and the inspection windows on water and chemical lines.

## 4.0.0-dev.333-utility-models

- Rebuilt the fluid and power ports and reels from their preview meshes. Added raised inspection windows, pipe flanges and stepped hose couplings.

## 4.0.0-dev.332-utilities

- Added water pipes, chemical fluid pipes and green power cables. All four utility lines can share a block and use the existing steam routing controls.
- Added manual hose and cable reels with rear connections, fluid and power ports, and a 24-block tether that follows moving ships. Use a wrench to change the port direction or switch a hose between steam and liquid.

## 4.0.0-dev.331-wrench

- Added a reusable maintenance wrench for removing individual multiblock parts. Hold it in the offhand while mining. The stone hammer is reserved for crushing again.

## 4.0.0-dev.330-units

- Mining a formed connector, tractor beam, medium or large thruster, empty steam accumulator or ground turret recovers the assembly. Hold a stone hammer in the offhand to remove individual physical parts. Turrets return a single base item.
- Added whole-machine outlines for these units, both furnaces and ordnance machines. Preview a 3×3 connector or beam when placing its final block. Furnaces and ordnance frames still dismantle individually.
- Damage to a turret shell disables firing until the base is recovered and redeployed. Explosions and structural damage do not trigger bulk recovery. Shared thruster casing stays with the adjacent engine.

## 4.0.0-dev.329-arrays

- Nine matching connectors or tractor beams facing the same way in a flat 3×3 square now form a single large device. Use any cell or the cockpit menu. Removing one block restores individual devices. Large connectors can dock with a single port at the center.

## 4.0.0-dev.328-assets

- Removed obsolete nozzle and chain gun meshes and their exclusive materials. Kept the particle texture for custom cannons and retained legacy plant and vault models.
- Losslessly compressed the main menu background.

## 4.0.0-dev.327-view

- Moved the focused display model halfway back toward its original position while keeping the same field of view and motion damping.

## 4.0.0-dev.326-motion

- Lowered long display models during the running animation, softened airborne and focused hand motion, and removed the attack cooldown dip. The focused pose now sits farther from the camera.
- Paired studio decorations now have separate position controls. Front details follow the top edge of the handguard. Existing designs start with zero front offsets.

## 4.0.0-dev.325-focus

- Hold Use in first person to center the display model with a slight zoom. The normal view returns on release. Use bypasses containers while holding the model, with an exception for editing at the Gun Design Table.

## 4.0.0-dev.324-pairs

- Updated six Voxel Studio decorations with paired low-poly artwork and 16px surface details. Halo now has a stepped silhouette. Existing presets keep their IDs and colors.

## 4.0.0-dev.323-trim

- Removed Rivet, Bastion and Prism after the first-person visibility review. Existing items and presets load as Foundry, Slate and Pulse respectively, retaining colors, transforms and visibility.

## 4.0.0-dev.322-crests

- Added nine cosmetic sight styles to Sights & trim, with three per era. Existing designs retain their original trim. EA styles can be previewed, saved and exported in Creative.

## 4.0.0-dev.321-carry

- Shifted long voxel props farther down and across the first-person view during sprints. Short props and third-person poses are unchanged.

## 4.0.0-dev.320-sprint

- Added stride-synced sprint poses for voxel props in both views. Short designs lift and long designs swing down across the body, with mirrored poses for left-handed players.

## 4.0.0-dev.319-view

- Reframed first-person voxel props so the supporting arm enters from the lower side and the held model stays clear of the centre of the screen.

## 4.0.0-dev.318-arms

- Replaced segmented voxel poses with straight first-person arms and the vanilla third-person player arms. Hand positions still follow each design.

## 4.0.0-dev.317-wrist

- Gave voxel props separate hand and forearm rendering with independent wrist rotation, fuller sleeves and a wider elbow stance.

## 4.0.0-dev.316-hands

- Slimmed the rendered forearms and moved the supporting hand below the held voxel model in both camera views.

## 4.0.0-dev.315-facing

- Aligned the held voxel model with the camera in first person and the player head in third person. Arm swing now moves the hands without twisting the model sideways.

## 4.0.0-dev.314-ik

- Added procedural player poses for main-hand voxel props. First-person and third-person views use the visible geometry to locate the hands, including when parts are hidden or resized.
- Support for classic and slim skins, either dominant hand, sleeve visibility and occupied offhands. Third-person chest armor keeps the standard straight arms.

## 4.0.0-dev.313-studio

- Added per-part projected contact percentages, four magazine orientations and patterned material finishes to the voxel studio.
- Body settings now include cosmetic action and mode labels. Through EEA, only bolt action with single shot can be exported. Other combinations are local drafts.
- Updated voxel studio networking to v4. Both sides need the new build. Earlier presets and props default to the lower orientation and bolt action.

## 4.0.0-dev.312-layout

- Added a visual layout score with per-part deductions on hover. The score does not block export.
- Extended the grip and magazine artwork to fill vertical gaps. Magazines stay centered on the body, and drum styling is now manual only.
- Reduced the classic handle artwork and set the default rail height to 88%.

## 4.0.0-dev.311-classic

- Rounded the classic voxel body's silver top detail with stepped shading and a narrower highlight.

## 4.0.0-dev.310-classic

- Lowered the classic voxel body's dark upper panel to expose the silver artwork. The small top accent now follows the raised front section.

## 4.0.0-dev.309-classic

- Aligned the classic voxel body's silver side detail with the barrel silhouette and removed the raised top strip.

## 4.0.0-dev.308-classic

- Updated the classic voxel body with a straight side silhouette, a rounded pixel-art knob and contrasting steel highlights in the studio, inventory and hand views.

## 4.0.0-dev.307-magazine

- Added cosmetic caliber × case length and round count inputs to the voxel studio. Auto changes the magazine silhouette with count, including a drum at 50. Box, drum, pan, plate and belt link are also selectable.
- Updated voxel studio networking to v3. Install matching client and server builds. Old props and presets default to 40 mm case length and 24 rounds.

## 4.0.0-dev.306-muzzle

- The voxel studio now offers three named muzzle styles inspired by the XVIII preview. Removing the part leaves the tip bare. Existing designs retain their tier, colors, adjustments and visibility.

## 4.0.0-dev.305-studio

- Removed era and view buttons from the voxel studio. Orbit keeps a constant zoom, and selecting a movable part always exposes its handles.
- Remove and restore optional parts from the sidebar. The barrel mesh follows the body, with independent sizing. The classic body has a separate visual layer for future animation.

## 4.0.0-dev.304-gizmo

- Select the visible part directly in the 3D studio. Drag the center square or the selected part in the most face-on plane, or use the X, Y and Z handles. Each drag is a single undo step.
- Right-drag to pan, right-click to reset, hold Shift for fine movement and press Escape to cancel a drag. G toggles Move.

## 4.0.0-dev.303-studio

- Rework the display model editor with a part sidebar, a rotatable preview, variant thumbnails and saved design thumbnails.
- Mix Steam and Early Electrical parts. Preview any finish and check the highest visible part tier against national progress at export. Creative players have access to all styles.
- Add 54 total shape choices, separate accent finishes, adjustable proportions and offsets, visibility and a cosmetic caliber label. Preserve dev.302 models and presets.

## 4.0.0-dev.302-voxel

- Add a creative-tab Gun Design Table with two starting styles, eight editable sections, twelve finishes, isolated previews and local preset storage.
- Export a non-firing display item and use it at the table to edit a copy. The editor and held item share their geometry.

## 4.0.0-dev.301-pacts

- Add treaties and federations for up to eight nations. Every signatory ratifies the same terms. Individual exits preserve applicable clauses for the remaining members. Nation profiles show the latest twelve unilateral exits.
- Allow both representatives to adjust recurring bilateral deliveries inside an agreed interval range. Preserve funded orders and require full ratification for other amendments.
- Add treasury-funded bounties with target selection, payout caps, expiry and refunds. Qualifying players in partner nations receive TC on confirmed kills.
- Notify mutual defense partners when a Siege starts. Representatives can volunteer from treaty details for entry to the affected territory while the Siege is active. Existing PvP protections remain in force.
- Update both client and server for the governance and nation profile network changes.

## 4.0.0-dev.300-treaty-trade

- Add trade terms to bilateral treaties. Pick a commodity, quantity, price, open-day interval, delivery responsibility and optional renewal. The importing treasury funds each cycle in advance.
- Deliver held goods at the agreed market station. Partial deliveries pay the exporter’s treasury. Treasury managers collect goods at that station through the national warehouse. Remaining deposits return to the buyer when the order expires.
- Support mutual repeal, negotiated withdrawal notice and minimum terms, and immediate withdrawal for a treasury fee. Only the selected agreement ends. Outstanding funded orders remain deliverable through their deadline.
- Update both client and server for governance v8 and market snapshots v2.

## 4.0.0-dev.299-treaty-districts

- Add district passage, shared construction, equipment and storage clauses. Right-click a single party to narrow personal actions to a role or member. District passage overrides a broader entry ban. Ties favor denial.
- Set national or local caps for ground turrets and vehicle cores. Suspend excess turrets and show removal estimates in the Hub. Preserve existing hulls and cargo. Legacy installations enter the register when first loaded.
- Update both client and server for governance channel v7.

## 4.0.0-dev.298-office-timing

- Adjust leadership durations per nation under Government → Durations. Monarchs set the succession delay directly. Democracies vote on presidential terms and the absence threshold for by-elections. A majority of all eligible voters is required.
- Apply approved changes to the incumbent, counting from the original inauguration and last presence. Open elections retain their deadlines. Each government retains its own settings through reforms and restarts.
- Default to seven open days in office and three days of absence. One open day is four open hours. Update both client and server for governance channel v6.

## 4.0.0-dev.297-map-overlays

- Keep mining plant resource icons behind the world map's layer panel, player list, toolbars and context menus, including while the drawers slide open.

## 4.0.0-dev.296-reform

- Compare monarchy and democracy at founding. The Government tab shows who leads, succession or term details, and the next available action. Member lists appear when choosing a person or voting.
- Propose a change in the Government tab. Royal approval or a referendum starts a 12-open-hour transition. Elect the first president during the final four hours, or nominate the future monarch before the referendum.
- Keep laws and treaties in force. Siege locks pause transitions and inaugural elections. Announce the start and completion server-wide and wait 28 open hours before another proposal.
- Update both sides for the new governance channel. Pending government changes from dev.295 expire and must be proposed again.

## 4.0.0-dev.295-governance

- Choose monarchy or democracy at founding. Existing nations retain their government. Change it through the domestic approval process.
- Open Leadership in the governance panel to name or revoke an heir, vote, or resign as president. Elections last four open hours. Presidents serve 28 open hours, including the final four hours of voting.
- Twelve open hours of absence trigger inheritance with a named heir or a presidential by-election. Siege locks delay handovers. Votes and terms persist through restarts.
- Update both client and server. Founding, nation snapshots and governance packets have new channel versions.

## 4.0.0-dev.294-sky-monsters

- Reduce natural monster spawning in sky island overworlds. Only 35% of valid placement attempts pass the initial check. Stop new spawns at three nearby monsters (16 blocks) or eight in the surrounding area (48 blocks). Configure these thresholds in `moveearth/sky-monsters.toml`.
- Leave existing mobs, animals, spawners, raids and other dimensions untouched.

## 4.0.0-dev.293-island-transfer

- Add an opt-in server API for sky capital transfers, including hull groups, moorings, riders, entities, block entity contents, claims and reinforcement. No automatic transfer triggers.

## 4.0.0-dev.292-capital-transit

- Retire disbanded sky capitals after two opening days (eight open hours). Reserve and clear only the recorded capital map footprint, including builds within it, in bounded batches.
- Add a shared departure and arrival effect with portal audio and private operator previews via `/capitaltransit preview [arrival]`.

## 4.0.0-dev.291-crude-fuel

- Steam fuel fillers now consume one empty case and one Minecraft gunpowder per crude solid fuel block. Existing cases, charged blocks and burn times are preserved. Incomplete coke batches reset without consuming their inputs.
- Add optional Steam Age goals for crafting the filler and completing the first refill. Update the EMI process and item instructions in both languages.

## 4.0.0-dev.290-fuel-filler

- Replace loose booster cartridges with reusable solid fuel blocks. The steam fuel filler processes one spent case and two coke in 20 seconds. Recover spent cases with a pickaxe. Yellow bands mark charged blocks.
- Add conveyor input, EMI recipes and bilingual tooltips. Existing cases remain usable. The mixer now accepts coke in the former cartridge recipe.

## 4.0.0-dev.289-atmosphere

- Sample air density at each aircraft's center of mass. Thinner air reduces hull drag, wing lift, control surface forces and their structural loads. Stall warnings use the same density. Engine thrust is unchanged.
- Display altitude band and relative air density below the cockpit altimeter. The cloud band is a height reference, independent of weather.

## 4.0.0-dev.288-block-wear

- Shared world collision resolution between ground and hull mounts. Block damage now accumulates for ten seconds and varies by design and ammunition. Burst impacts can affect four adjacent surface cells after a successful break, subject to separate protection checks.

## 4.0.0-dev.287-cannon-events

- Shared shot and impact events, ammunition compatibility and cooldown calculation between hull and ground mounts. Ground mounts now use the cannon shaders, sound bank and Lunar surface effects. Added visual kickback and timed impact sounds.

## 4.0.0-dev.286-turret-motion

- Added side conveyor inputs for both ground turret variants. Split the stationary foundation from the rotating housing and smoothed horizontal and vertical display motion.

## 4.0.0-dev.285-turret

- Added craftable ground turrets, removable equipment, rear steam and FE inputs, hostile nation and mob encounters, and advance warnings. Blueprint previews stay inert. The owner must be online in the same dimension.

## 4.0.0-dev.284-turret-display

- Added two creative-only ground turret displays with steam and electric shells, a placement preview and persistent blueprint visuals. Both are decorative.

## 4.0.0-dev.283-design-ui

- Updated both design editors with a larger interactive viewport, grouped controls, visible preset status and a dedicated materials bar. Added direct number entry, dropdowns and camera reset to the cannon editor.

## 4.0.0-dev.282-capital-claims

- Newly founded sky nations automatically claim the entire generated capital island within its mapped boundary. Empty sky, existing claims and outpost rules remain unchanged.

## 4.0.0-dev.281-conveyor-links

- Flat conveyor sides can now serve as routing endpoints. Connect existing lines, merge deliveries and split batches across accepting destinations in rotation.

## 4.0.0-dev.280-design-presets

- Added separate local preset libraries to both design tables. Save named drafts, reload designs and confirm replacements or deletions.
- Both editors now offer to save before exporting a blueprint or leaving with Escape. Cancel returns to the draft.

## 4.0.0-dev.279-context-wheel

- The cockpit wheel now divides the circle equally among available actions. Cargo capture and docking depend on nearby targets. A layout change clears the selection.
- Removed automatic leveling from the wheel. Individual pitch and roll settings remain available at the cockpit.
- Prevented the prisoner screen from opening when the same key toggles cockpit power.

## 4.0.0-dev.278-flight-wheel

- Hold G while piloting to select engine, cruise, cargo, mooring, flight mode or automatic leveling. Release in the center to cancel.
- Removed the standalone cargo and mooring key bindings. Both blocks still support direct interaction.

## 4.0.0-dev.277-handling

- Added cargo tractor beams with exclusive plant cargo pickup, payload mass and synchronized tether effects.
- Added persistent ship-to-ground moorings with alignment indicators and suspended physics while locked. Both devices support local and cockpit controls.

## 4.0.0-dev.276-flight-audio

- Added a spatial engine loop per nearby Lunar aircraft. Cockpit engine pitch and volume follow thrust and booster use, independent of camera zoom.
- Added wind noise based on airspeed and low-frequency airframe buffeting during high-angle flight and stalls. All three use the Blocks sound slider and existing flight packets.

## 4.0.0-dev.275-cockpit

- Shift-right-click a cockpit with empty hands to configure its flight mode, roll return, pitch leveling, pitch inversion, steering assistance and mouse sensitivity. Existing cockpits retain airship controls.
- Aircraft mode uses persistent throttle, forward engines and aerodynamic controls without hover assistance. Added banked turning, air braking, free look, airspeed, angle of attack and a stall warning. Update both client and server for the new flight protocol.

## 4.0.0-dev.274-wings

- Added modular steam and electric wings. Forward motion generates lift even without a pilot. Sneak to place vertical fins.
- Added animated trailing-edge ailerons. The cockpit distributes roll, pitch and yaw corrections by mounting position and accounts for aerodynamic loads when allocating thrust.

## 4.0.0-dev.273-sky-routes

- Added 160 small and medium islands in gaps of at least 300 blocks while preserving the central airspace, corridors and capital reservations.
- Added two copper, two tin, one iron and one coal site in each province. Existing resource sites remain in place. The 116-site layout retains the 384-block minimum separation and the three-site limit within a 512-block radius.

## 4.0.0-dev.272-plant-spacing

- Spread 86 sky mining sites across the same resource provinces. New layouts keep sites at least 384 blocks apart and allow at most three in any 512-block radius. Existing drills retain their locations, ownership and stock and suppress their replacement sites.

## 4.0.0-dev.271-sky-plants

- Sky worlds now prepare unvisited mining sites one at a time within the world border. Temporary terrain tickets expire automatically. Automatic sky placement uses normal chunk saving instead of forcing a full world flush per drill. Set prepareSkyPlants to false for loaded-only generation.

## 4.0.0-dev.270-plants

- Sky mining plants now check loaded 3×3 sites without requiring a nearby player. Partial chunk loads no longer start a one-minute cooldown. Animals outside the drill footprint no longer block automatic placement. Land use, claim and structure checks remain in place.

## 4.0.0-dev.269-wheel

- Hold the TaCZ reload key for 300 ms to see standard and AP ammunition, move the mouse left or right, then release to select the next grade. Tap to reload as usual. Changing grade requires an empty magazine and chamber.

## 4.0.0-dev.268-volume

- Steam and electric plumes use analytic view-ray intersections to keep their cores visible at oblique and end-on angles. Ground wash and rocket booster effects are preserved.

## 4.0.0-dev.267-thrust

- Steam and electric thrusters have wider, denser plumes and a more visible core at low power. Electric exhaust has a broader glow. Thrust, fuel use and rocket booster visuals are unchanged.

## 4.0.0-dev.266-recovery

- Flight control progressively prioritizes pitch and roll recovery over altitude hold when the hull departs from its commanded attitude. Heading-only turns and commanded bank are preserved.
- Recovery braking accounts for angular speed and thruster response. Following a major upset the controller acquires a new hover altitude as the descent stops.

## 4.0.0-dev.265-plume

- Electric and steam thrusters now emit cylindrical plumes that flare into a rounded, radially flowing wake on contact with the ground.

## 4.0.0-dev.264-downwash

- Reworked electric and steam thruster visuals. A steady, nozzle-sized core follows the interpolated hull pose, with fast-moving streaks and softer edges.
- Downward exhaust spreads at nearby surface contacts and lifts drifting dust, grit, snow or spray. The wake stays behind as the ship moves. Particle settings and distance limit the effect.
- All terrain probes and visual effects run on the client. Flight forces, fuel use and network payloads are unchanged.

## 4.0.0-dev.263-combat-engineer

- Engineers can now chip the directly hit reinforcement during their nation's active siege of a hostile core. Splash damage does not spread this perk. Existing protection rules and offline defense still apply.
- Replaced Quick Fix with Combat Engineer. Existing ranks carry over and increase reinforcement damage at the cost of greater maximum durability wear per kit. Kit recovery on this path returns to 400. Long Service remains available.
- Added a hit readout showing actual reinforcement HP lost and remaining HP.

## 4.0.0-dev.262-specialties

- Added two optional, mutually exclusive three-step paths to each Soldier role. The Jobs panel compares both the gain and the cost before spending SP. Rejoining restores the original path in order.
- Infantry trades equipment wear against reserve supply. Support specializes in one distance band outside dedicated PvP matches. Medics trade alert radius against refresh time or patient count. Engineers choose between kit recovery and maximum durability retention.
- Kept existing node IDs and saved roles intact. Added coverage for all eight paths, including level gates, opposing choices, rejoining and effect boundaries.

## 4.0.0-dev.261-soldier

- Enabled personal Soldier progression in Jobs. Active service in home territory during open hours earns XP. Four training nodes lead to a choice of Infantry, Support, Medic or Engineer at level 29.
- Added a loadout check before selection, inventory warnings and server-side use restrictions. Carrying and trading remain available. Leaving suspends the role, returning preserves its path, and resetting Soldier clears the choice.
- Added initial role perks for equipment retention, reserve supply, nearby rescue alerts and kit efficiency. Advanced specializations remain locked.

## 4.0.0-dev.260-administration

- Enabled 20 Bureaucrat skills. The stronger of the current leader's personal skill and the nation's adopted value applies independently to each branch. Existing citizens, territory and agreements survive changes of leadership.
- Population ranges from 5 to 20, sky islands including the capital from 2 to 10, outposts from 1 to 9 and treaties from 3 to 15. Only additions require free capacity. Hover over the member or territory card in the nation hub to check usage.
- Finance reduces upkeep by up to 15%. Industry increases the adoption rate of new production skill contributions by up to 20%. Active Bureaucrats earn up to 100 XP per minute in home territory during opening hours under normal Jobs eligibility rules.
- The nation dashboard now sends additional capacity data. Update both client and server.

## 4.0.0-dev.259-jobs-eight

- Added Soldier and Bureaucrat to the two-slot Jobs system. All eight jobs fit on the list. Existing job IDs, learned skills, XP and income records are unchanged.
- Reserved 40 skill nodes for the two new professions. Their entry nodes are visible in the tree. Enrollment and returning work, but skill purchases and gameplay XP sources for these professions are pending.
- Separated skill purchases from job reset codes and updated the skill synchronization channel. Update client and server together.

## 4.0.0-dev.258-fleet-hud

- Added cockpit contact brackets for the nearest 128 national, allied and hostile ships within 300 blocks. Friendly contacts show their registered names when available. Hostile names stay server-side.
- The server samples active and suspended Lunar hull centers five times per second without loading extra chunks. Markers beyond render distance show positions only.

## 4.0.0-dev.257-flight-hud

- The cockpit HUD now shows cached side silhouettes from installed designs, a numbered selection strip with a sliding highlight, and loaded and reserve counts. Identical designs share a slot. Press 1–9 to select a group or 0 to restore all groups. Y cycles when more than nine designs are installed.
- J toggles forward cruise without locking steering or altitude. Reverse, engine shutdown, leaving the seat, opening a screen or losing focus cancels cruise. Cruise and overflow cycling can be rebound.
- Update both client and server together for the revised flight telemetry and weapon group packets.

## 4.0.0-dev.256-thruster-models

- Replaced all six thruster visuals with static 3D models at eight texels per block. Steam units use copper pipework and amber cores, while electric units use light panels and cyan rings. Inventory items show the complete assembly.
- Medium and large thrusters form a single model when complete. Removing a required part restores individual block visuals. Exhaust now starts at the new nozzle rim. Flight tuning and assembly recipes are unchanged.

## 4.0.0-dev.255-map-layers

- Added completed node counts, percentages and progress bars for the selected age and the entire technology tree. Undiscovered nodes count toward the totals while their contents stay hidden.
- Hover over the upper-right tab below the map coordinates to toggle twelve map layers. Preferences persist locally. Editing temporarily restores essential layers without changing those preferences.

## 4.0.0-dev.254-hull-fatigue

- Raised base airframe strength by 50% to give ordinary builds more margin during short maneuvers.
- Structural fatigue now accumulates with overload severity. A fresh joint lasts 15 seconds at 110% load and at least half a second at extreme loads. Staying at or below capacity clears fatigue within three seconds at 20 TPS.
- Warning sparks become more frequent as structural load rises.

## 4.0.0-dev.253-flight-response

- Separated hover support from maneuvering power so lifting a heavy hull no longer gives it the acceleration of a light craft. Small, medium and large thrusters ramp over 3, 6 and 10 ticks respectively. Steam and conventional thrusters can share a hull.
- Slowed turns around axes with widely distributed mass. Nozzle placement still determines the torque available. The cockpit now waits for sustained control shortfalls before warning during spool-up.

## 4.0.0-dev.252-combat-assists

- Suppression assists now show an action bar message only. Removed the payout and its cooldown. Assist recognition also works in matches with rewards disabled.

## 4.0.0-dev.251-combat-assists

- Added optional Bullet Magnetism for small near misses against visible opposing players. The server checks the original aim once before TaCZ applies spread. Camera movement and suppression penalties are unchanged.
- Award one PvP point to the strongest eligible teammate assisting a confirmed elimination through suppression. Revives cancel pending credit. Repeat assists against the same player have a five-minute cooldown.

## 4.0.0-dev.250-suppression-hud

- Removed the suppression label and meter below the crosshair. The existing screen effects convey intensity without covering the view.

## 4.0.0-dev.249-suppression

- Added server-side suppression from nearby non-explosive TaCZ projectile passes. Friendly players and players covered by the peaceful territory shield are exempt. Suppression increases spread above 25% intensity and fades after contact stops.
- Added a pre-HUD tunnel effect with desaturation, chromatic aberration and subtle motion. The two visual intensity sliders do not change gameplay. The indicator clears on recovery, downing or death.

## 4.0.0-dev.248-standard-cost

- Halved material counts for the 23 standard TaCZ ammo recipes with AP counterparts, rounding each input up. Batch sizes, AP recipes and explosives are unchanged.

## 4.0.0-dev.247-lore

- Display the TaCZ ammo damage multiplier in a compact MoveEarth lore panel.
- Show the base weight of a single vanilla block in the same panel, using Lunar's mass calculation and stored block state properties.

## 4.0.0-dev.246-ammo-info

- Show the base damage multiplier for standard and AP ammo in item tooltips and the ammo workbench preview. Other workbench outputs retain their original pack information.

## 4.0.0-dev.245-ammo-bench

- Craft 23 AP variants directly at the TaCZ ammo workbench. Each uses the standard batch plus steel and copper plates. Search for AP in the workbench to distinguish the variants.
- Removed the AP upgrade kit from crafting and the creative tab. Existing kits still work.
- Redrew the field repair kit as a leather tool pouch with a wrench.

## 4.0.0-dev.244-field-kit

- Added per-item TaCZ wear, a repair kit with a before/after preview and gradual penalties below 30% condition.
- Added an AP upgrade kit and a red inventory stripe for AP stacks. Drag matching ammo onto an empty supported item to select its grade for the next reload.
- On respawn, retain half of matching physical ammo per grade and fill missing capacity with personal standard ammo. Shared reserves target three magazines per ammo ID. Confirmed PvP kills can restore up to one magazine.

## 4.0.0-dev.243-recovery

- Protect downed players from player-attributed follow-up damage in PlayerRevive and restore full current maximum health on rescue. Server config files remain unchanged.
- Exclude tagged personal equipment from normal drops and YIGD graves, then restore it to its original slots on respawn. Death costs 5% of maximum durability rounded up, leaving at least one point on working items.
- Keep transported materials and standard container contents in the death loot. The keepInventory game rule still takes precedence. Custom TaCZ durability and ammunition resupply are deferred.

## 4.0.0-dev.242-compat

- Align development builds with NeoForge 21.1.268 and TaCZ 1.2.0-hotfix2 for Minecraft 1.21.1.
- Fix picture-in-picture rendering for standard optics without a per-lens scope flag. Hybrid optics still use their own lens selection. The debug overlay now distinguishes selection, capture and composition.
- Add regression checks for lens selection and the TaCZ block trace used by Lunar.

## 4.0.0-dev.241-treaty-editor

- Rework the law and treaty editor with a clickable parts palette, clause list, contextual help and live sentence preview. Combined construction rules expand into separate placement and removal checks for review and submission.

## 4.0.0-dev.240-round-model

- Display the designed ammunition model in inventory cards, containers, the hotbar and hands. The designer and items share the same geometry and tracer colors.

## 4.0.0-dev.239-accumulator

- Rebuilt the steam accumulator around one craftable block. Fill a square from 1×1 to 4×4 and extend it up to 16 blocks deep. Incomplete and rectangular builds keep separate tanks.
- Added an octagonal pressure vessel with a central gauge and a rear steam connection. Even sizes accept pipes on the four central rear blocks. Each block stores 1,600 units independently.
- Update both sides. The old shell and port IDs have been retired. Existing three-part assemblies require rebuilding. Empty old storage before upgrading.

## 4.0.0-dev.238-jobs-only

- Removed the separate industry overview from the nation hub. Inspect national sharing in the Jobs skill tree.

## 4.0.0-dev.237-jobs-tree

- Integrated the personal skill tree as a Jobs tab with per-job SP and selection tracking. The nation hub now opens a read-only industry overview.

## 4.0.0-dev.236-tech-goals

- Show the final milestone of each unlocked technology age with a gold outline and a shortcut when it is off screen. Keep its recipe, prerequisites and incoming paths hidden until the milestone is ready.

## 4.0.0-dev.235-tree-discovery

- Reveal completed nodes and the next available step in both trees. Hidden paths stay out of tooltips, prerequisite lists and the industry overview.

## 4.0.0-dev.234-skill-sp

- Fit remaining skill points inside the central hexagon and use compact labels in narrow panels.

## 4.0.0-dev.233-jobs-skills

- Replaced the two simulated builds with server-owned Jobs progression, permanent passive choices, half-progress returns and per-job resets. Existing job IDs and income history are retained.
- National skills now use the strongest two contributions per effect, including offline citizens. Adoption and decay follow the opening clock. Machine batches snapshot their owner and manual input skills.
- Added skill effects to gathering, deliveries, farming, reinforcement and industrial processing. Reserved nodes are disabled until their underlying systems exist.

## 4.0.0-dev.232-skill-tree-ui

- Combined personal and shared effects in one skill tree. Restored the radial dial, job badges, focus markers and branch breakdown. The adoption bar previews the effect of elapsed opening hours on the two planned builds.

## 4.0.0-dev.231-skill-planner

- Added a client-side skill planner to Jobs and the nation hub. Explore 120 Stone and Steam Age nodes, compare two builds and preview national bonuses at full adoption. Planning does not change jobs, XP or production.


## 4.0.0-dev.230-technology-node-labels

- Removed the truncated captions below Technology Tree nodes. Full names remain available when hovering over or selecting a node.

## 4.0.0-dev.229-technology-node-background

- Technology Tree items and blocks sit directly on the continuous board grid inside their node outlines.

## 4.0.0-dev.228-technology-tree-flow

- Technology Tree milestones use round nodes and hexagonal age gates. Thicker connections show the direction of prerequisites with flowing chevrons, which stay still when reduced motion is enabled.

## 4.0.0-dev.227-technology-node-frames

- Technology Tree nodes have uniform outlines and smaller status badges, with status color concentrated in the badge icon.

## 4.0.0-dev.226-technology-node-status

- Technology Tree nodes show distinct badges for available, locked, and completed milestones. Tooltips and the details panel indicate missing prerequisites.

## 4.0.0-dev.225-technology-age-status

- Technology Tree ages show a check mark when unlocked and a padlock when locked. The expanded list also labels both states in text, independently of which age is selected.

## 4.0.0-dev.224-compact-technology-rail

- The Technology Tree age list uses a compact rail that expands on hover and can be pinned open. Age names have more padding, and expanding the list keeps the tree in place.

## 4.0.0-dev.223-technology-screen

- Moved the Technology Tree into its own screen. Ages appear in a scrollable sidebar, and the back button returns to the previous Nation page.

## 4.0.0-dev.222-technology-tree

- Added the Technology Tree to S2 Hub → Nation, with shared national milestones for Stone Age and Steam Age.
- Crafting the first steam boiler unlocks Steam Age. Generating electricity with a steam turbine unlocks the Early Electrical Age tab.
- Unlock announcements open the relevant age in the Technology Tree.

## 4.0.0-dev.221-slower-steelmaking

- The primitive blast furnace now takes five minutes to produce four steel ingots from twelve iron ingots and eight coke.

## 4.0.0-dev.220-industrial-production

- Primitive steelmaking now uses twelve iron ingots and eight coke to make four steel ingots. Steel armor and larger thrusters inherit the increased steel cost.
- Steelmaking, steel pressing, ordnance material processing, and cannon and ammunition fabrication take 20% longer. Ammo batches consume twice the shell blanks and charges, and cannons consume twice the reinforcing collars.

## 4.0.0-dev.219-steam-industry-balance

- Primitive steelmaking uses six iron ingots and four coke per batch of four steel ingots. Steel armor, ordnance frames, and larger thrusters increase demand for steel plate.
- Steam ammunition uses more materials per batch. Larger calibers and longer cases reduce batch yield, and piercing and burst rounds use additional materials.
- Cannon fabrication scales its bill of materials with caliber, barrel length, case length, breech action, and reinforcement. The design screens, machine stock display, and EMI use the same production costs.

## 4.0.0-dev.218-emi-recipe-tree

- EMI now fills missing default recipe tree branches from the registered MoveEarth recipes, including steel production and armor. Existing defaults and player selections keep priority.
- Added recipe tree entries for the initial cannon and ammunition designs using the fabrication machines’ actual material costs.

## 4.0.0-dev.217-steel-armor-recipes

- Four steel plates now craft two steel armor blocks. Apply yellow or green dye to a standard block to craft the desert or forest finish.

## 4.0.0-dev.216-machine-chunk-safety

- Steam accumulators preserve stored steam when part of the tank is unloaded. Cannon fabricators suspend production until they can verify the full length.
- Conveyors recover in-flight cargo when an endpoint is removed or a loaded belt breaks, even if the far end of the route is unloaded.

## 4.0.0-dev.215-steam-press

- Retextured both assembled steam fabrication machines. During ammunition production the press cycles every three seconds, with a moving pressure gauge, a work light and a puff of steam on release. The mechanism pauses when production stalls.

## 4.0.0-dev.214-machine-lighting

- Machine mechanisms and track wheels use directional lighting. Assembled steam vessels, fabrication bays and moving tooling sample light near their visible parts.

## 4.0.0-dev.213-accumulator-layout

- Steam accumulators recognize shell columns on either side of the controller and rows above or below it. The assembled vessel and centered gauge now cover the full cross-section.

## 4.0.0-dev.212-lunar-ccd

- Large hulls skip distant groups of blocks during continuous collision detection when only a narrow part of their path overlaps terrain. Broad ground contacts retain the direct cell scan.

## 4.0.0-dev.211-conveyor-fittings

- Conveyor ends show a hood at the pickup side and a tapered chute at the delivery side when they connect to a chest or machine face without a dedicated port. Existing lines gain fittings automatically, so the transfer direction is visible at both ends.

## 4.0.0-dev.210-conveyor-graph

- Conveyor lines cache their assembled paths and recheck affected lines when belt blocks or chunks change. Cargo waits for its arrival tick, and empty or blocked lines retry less frequently. Ownership and storage restrictions are checked before items move.

## 4.0.0-dev.209-ordnance-steam-socket

- The copper socket on an assembled ordnance machine's rear now connects to steam pipes. The original side connection is also visible on the assembled model.

## 4.0.0-dev.208-steam-conveyor

- Added timber-slat steam-age conveyors. Select an inventory's output face and then another inventory's input face to preview and place a directional line. Lines can turn and rise or descend, and cargo travels visibly between the endpoints.

## 4.0.0-dev.207-machine-interactions

- Large steam accumulators center their gauge on the front face. Interacting with the front panel displays the vessel's pressure.
- Assembled steam ordnance machines open their menu across the entire model. The workspace rejects block placement to prevent accidental disassembly, and any machine block can accept automation inputs for all required materials.

## 4.0.0-dev.206-large-steam-vessel

- Large steam accumulators scale up the original rounded vessel and support frame into one tank matching the assembled width and height. The gauge and pipe fitting stay at their physical connection blocks.

## 4.0.0-dev.205-ordnance-formed

- Steam ordnance machines replace their controller and frame visuals with the assembled model when the structure forms. Parts keep their full-block collision and return to their block visuals when the machine comes apart.

## 4.0.0-dev.204-ordnance-render

- Seated the assembled ordnance mechanisms against the solid floor and rear wall so the old casing does not float in front of the new blocks. The mechanisms use light from the workspace, and cannon models are centered on their cradle throughout manufacturing.

## 4.0.0-dev.203-ordnance-full-blocks

- Steam ordnance controllers and frames now fill their block spaces, so the required floor and rear wall are easier to see and build. The controllers have a marked steam socket, and the animated mechanisms sit above the solid floor.

## 4.0.0-dev.202-ordnance-frames

- Steam ordnance machines now assemble from the controller and ordinary ordnance frames. The cannon fabricator measures its length from the front row. Connect steam and material automation directly to the controller. Existing machines can keep their original ports and end blocks.

## 4.0.0-dev.201-ordnance-assembly

- Steam ordnance machines now show the coordinates and reason when their structure does not form, including missing parts, misoriented ports, and blocked clearance.

## 4.0.0-dev.200-armor-glints

- Steel armor now has two more pronounced diagonal bands with finer highlights across all three finishes. They make the metal sheen visible at normal building distance.

## 4.0.0-dev.199-armor-sheen

- Steel armor in all three finishes has subtle diagonal highlights that carry across joined panels. The item textures use a smaller version of the same brushed-steel finish.

## 4.0.0-dev.198-continuous-camo

- Desert and forest armor camouflage now spans four-by-four panels on each surface with no repeated pattern at every block. On Lunar hulls it follows the hull's own grid, so motion and rotation keep the paint in place.

## 4.0.0-dev.197-connected-armor

- Added steel armor in standard, desert, and forest finishes to the shipbuilding tab. Adjacent steel armor blocks join their exposed panels on terrain and Lunar hulls so armor reads as a continuous surface.

## 4.0.0-dev.196-flight-structure

- Reorganized flight control, cannon ballistics and audiovisual effects, and hull load calculations so each can be maintained separately. Flight behavior and network packet formats are unchanged.

## 4.0.0-dev.195-cannon-impacts

- Shell impacts on terrain and Lunar hulls throw stone or material fragments and expanding dust. Caliber sets the size of the flash, while the force of the shot also affects debris and dust.
- Solid surfaces keep a round impact mark with a chipped rim and dark center. Marks follow moving and rotating hulls and fade after 25 seconds.

## 4.0.0-dev.194-cannon-mix

- Retuned the lightest and mid-caliber cannon reports. The 20 mm report has a shorter, drier crack, while the 150 mm report emphasizes the recorded blast and fades sooner than the heavy cannon.

## 4.0.0-dev.193-caliber-audio

- Cannon reports now progress from 20 mm to 460 mm through blends of five reference sounds. Their aligned initial blast and gradually longer reflections replace the audible jumps between the old caliber classes. Each shot still uses one positional sound.

## 4.0.0-dev.192-siege-report

- Cannons of 400 mm and above have a stronger, distinct firing report. It combines a sharp close-range blast with recorded outdoor reflections to emphasize the scale of the largest guns.

## 4.0.0-dev.191-recorded-cannon

- Heavy cannon reports now use edited field recordings with their original reflections and a clear initial crack. The game keeps playback close to the recording speed so the report retains its impact and detail.

## 4.0.0-dev.190-cannon-report

- Heavy cannons have a sharper initial crack, a rougher low-end blast, and a more diffuse echo so the report sounds less like a drum hit.

## 4.0.0-dev.189-cannon-effects

- Steam pipes meet the rear steam inlet flush on both ordnance machines, making the attachment point visible and easier to target.
- Large cannons have a stronger muzzle flash, heavier rolling smoke, and a deeper, longer firing report. Tracer width follows caliber, while the visible trail length also follows cartridge and barrel length.

## 4.0.0-dev.188-cannon-hotbar

- Equipped cannons span their occupied slots in the HUD. Any number key within that span selects the same cannon, and scrolling treats the span as one item so covered slots do not switch to an empty hand.

## 4.0.0-dev.187-inventory-rarity

- Multi-slot items use vanilla inventory gray with an outline colored by item rarity. Hovering brightens the outline so the selected item remains identifiable without tinting its background.

## 4.0.0-dev.186-cannon-storage

- Completed cannons use two inventory rows and scale from two to nine columns with barrel length. An equipped cannon also reserves space in the row above the hotbar so it can still be placed from the hand.

## 4.0.0-dev.185-inventory-footprints

- Bulky items display their original sprites or cannon model across the occupied inventory cells. Hovering or clicking anywhere on that item uses the same stack, so its full footprint is visible and interactive.

## 4.0.0-dev.184-bulk-ordnance

- Steam ordnance machines use five dedicated intermediate parts to give their production and transport separate costs. The fabricator’s third inlet takes reinforcing collars. Design tables and controllers show the new material requirements.
- Cannon assemblies, ammunition stacks, and ordnance parts occupy multiple connected inventory cells. Player inventories and common storage show covered cells and require space for incoming stacks. Items stored before this update remain accessible.
- Existing raw materials in ordnance machines can be recovered from the controller before filling the new inputs.

## 4.0.0-dev.183-ordnance-ports

- Steam ordnance machines receive steam through a rear steam inlet and materials through separate rear input blocks. The ammunition press has two material inlets and the cannon fabricator has three, including one reserved inlet. Existing structures need these blocks in the designated bottom rear positions.
- The controller shows stock and blueprint requirements for each inlet so players can see shortages before starting a batch. Design tables also show the cost before export. The blueprint is the controller’s only manual input.

## 4.0.0-dev.182-machine-activity

- Added server-side machine attribution so integrations can identify who placed a controller and whose input started a production run. Machine events report starts, completions, failures, and cancellations, with separate sources for automated and unknown activity.

## 4.0.0-dev.181-steam-fabrication-risk

- Steam ammunition production takes three minutes per eight rounds. Steam cannon fabrication takes five minutes plus two minutes per barrel block, up to 45 minutes. A cannon fabrication attempt has a 50% chance to fail and consume the materials while keeping the blueprint. The machine displays the risk and reports failed attempts so players can plan their stocks and spares.

## 4.0.0-dev.180-steam-production-time

- Steam cannon fabrication takes two minutes plus 15 seconds per block of barrel length. The steam ammunition press takes 30 seconds per batch of eight. Slower production makes early manufacturing and ammunition stockpiling take more preparation.

## 4.0.0-dev.179-steam-ordnance

- Added a steam-powered ammunition press and a variable-length cannon fabricator. Both produce items from reusable blueprints. Each fabrication bay adds one block of supported barrel length.
- The fabricator renders the current design as it builds the receiver and prints the barrel one bay at a time. Ammunition keeps its design data when loaded and recovered.

## 4.0.0-dev.178-cannon-recoil

- Quadrupled the recoil impulse that ship cannons transfer to the hull at the breech.

## 4.0.0-dev.177-ammunition-designer

- Added a craftable ammunition design table with a rotatable preview, independent caliber and case length controls, and a choice of ammunition type and tracer color. The table exports these settings as an ammunition blueprint.

## 4.0.0-dev.176-cannon-blueprints

- The cannon design table exports blueprint items that preserve the full design. The temporary cannon and ammunition manufacturing options have been removed.

## 4.0.0-dev.175-booster-ignition

- Downward-facing boosters can ignite close to the ground. Solid rocket ignition also registers short Shift presses and briefly waits for fuel storage to become available.

## 4.0.0-dev.174-steam-turbine-gui

- Open a steam turbine to see its steam gauge, generation rate, and stored power.
- Steam accumulator vessels join across their width and height to form one casing. Controllers and pipe ends remain visible on the outside.

## 4.0.0-dev.173-lunar-unloading

- Lunar suspends distant ships and releases their backing chunk tickets. Approaching a ship loads its backing chunks and resumes its saved pose and motion. Ships connected by hinges suspend and resume together.
- Ship snapshots and movement updates are sent only to nearby clients. Stored ships remain reserved when unloaded.

## 4.0.0-dev.172-lunar-terrain-render

- Reuse collision snapshots across nearby ship positions on static terrain. Terrain edits and chunk loading invalidate the snapshots, and water and dynamic shapes continue to be sampled for the current bounds.
- Cull hidden faces between opaque ship blocks and cache the list of fluid cells per layout. This reduces vertex submission in the world and shadow passes.

## 4.0.0-dev.171-recoil-airframe

- Ship cannons apply a full recoil impulse at the breech. Recoil now changes hull velocity and angular velocity at the shot.
- Reduced airframe work by reusing section moments, using compact voxel lookups for wind shadowing, and avoiding ray traversal for axis-aligned airflow.

## 4.0.0-dev.170-first-steam-power

- Implemented the primitive blast furnace, steel pressing, and the components needed to build the first steam turbine. The furnace assembles from a hollow 3×3×3 shell.
- The steam turbine consumes steam from the existing pipe network, stores energy, and exposes an output-only energy capability on the machine body. Inspecting a turbine that has generated power awards the first steam power advancement.

## 4.0.0-dev.169-furnace-textures

- Added separate unassembled and formed textures for the planned 3×3×3 primitive blast furnace. The steam turbine generator now uses the same panel on the back and sides.

## 4.0.0-dev.168-eea-art-refinement

- Reworked the insulated copper wire and turbine rotor icons. The planned turbine generator uses a shared side panel and connects directly to steam piping.

## 4.0.0-dev.167-eea-textures

- Added 16×16 art for steel, resin, electrical and mechanical components, and all exterior faces of the planned primitive blast furnace and steam turbine generator. Both machines have an alternate running front.

## 4.0.0-dev.166-ingot-profile

- Refined the lower edge of the tin and bronze ingots to give their beveled sides a more consistent thickness.

## 4.0.0-dev.165-ingot-textures

- Redrew tin and bronze ingots to match the proportions and beveled shading of vanilla metal ingots. Tin keeps a cool silver finish, while bronze uses a muted warm finish distinct from copper and gold.

## 4.0.0-dev.164-thruster-lift

- Raised all steam and powered thruster outputs so small craft can lift on a practical number of engines and larger assemblies can carry heavier hulls. Multi-block thrusters distribute thrust across their reinforced mounting joints, and fuel use tracks the new output scale.

## 4.0.0-dev.163-cannon-airframe

- Ship cannons transmit structural loads as one assembly. Their internal barrel joints no longer trigger hull fractures, and drag uses the projected dimensions of each cannon segment instead of a full block face.

## 4.0.0-dev.162-placement-preview

- Holding a cannon, shipyard workbench, or medium or large thruster shows its dimensions, orientation, and occupied cells before placement, on terrain or a Lunar hull. Thrusters distinguish existing parts from missing parts and flag blocked exhaust outlets.

## 4.0.0-dev.161-thruster-and-cannon-effects

- Large thrusters check the full space in front of their projecting nozzle. Mixing thruster sizes works when each assembly and its outlet have sufficient clearance.
- Cannon charge, caliber, firing mechanism and muzzle affect the muzzle flash, smoke, tracer and report. Long-range shots retain their effects beyond 100 blocks.

## 4.0.0-dev.160-cannon-receiver-size

- Cannon receivers take at least two blocks on new placements. The receiver also scales with caliber, case length, and action. Existing installations keep their footprint until picked up and placed again.

## 4.0.0-dev.159-lunar-tick-wait

- Normal server ticks continue through slow Lunar collision jobs. A busy hull keeps its last committed pose until the worker finishes, and linked hulls commit the same physics step together. Partial terrain collision shapes also use faster lookups on dense grids.

## 4.0.0-dev.158-cannon-item-model

- Manufactured cannons use their design's 3D model in the inventory, in hand, and as dropped items.

## 4.0.0-dev.157-cannon-model-and-tick

- The cannon designer and installed cannons now share the Web preview's textured receiver, barrel profiles, muzzle brakes, and rifling geometry.
- Cannon shots check loaded terrain by chunk boundary. Ammunition totals are sampled at the cockpit display's update rate, reducing repeated inventory work during sustained fire.

## 4.0.0-dev.156-cannon-designer-clarity

- Fixed vanilla menu blur being drawn over the cannon designer and its 3D preview.

## 4.0.0-dev.155-cannon-design-table

- The Cannon Design Table opens the designer and produces finished cannons and matching ammunition directly. It replaces the legacy chain gun and generic ammunition recipes.

## 4.0.0-dev.154-cannon-designer

- Sneak-use a chain gun in the air to open the fixed cannon designer, configure the barrel and action in a rotating 3D view, and manufacture the cannon and matching ammunition with iron ingots.
- Designed cannons attach directly to the hull and transfer recoil at their mounting point. Range and dispersion are learned by firing in the world. Restrictive bore designs can suffer a rare internal burst.

## 4.0.0-dev.153-large-thruster-nozzle

- Complete large thrusters now display a recessed, projecting nozzle across the front of the assembly. The exhaust effect starts at the outer lip, and the nozzle returns to its compact appearance if the assembly is dismantled.

## 4.0.0-dev.152-thruster-multiblocks

- Small thrusters use one block. Medium thrusters use a controller and nozzle in a 1×1×2 assembly, and large thrusters require two 3×3 layers with 16 casing blocks. Both steam and fixed variants use the same structure. Existing medium and large controllers require the new parts before they can provide thrust.
- Exhaust effects and force originate at the nozzle. Incomplete assemblies, shared parts, and blocked outlets register as unavailable in the cockpit.

## 4.0.0-dev.151-lunar-runtime-perf

- Reused unchanged dry terrain captures and skipped redundant physics worker jobs for settled ships. Terrain edits and chunk changes invalidate the reuse.
- Reduced collision broad-phase allocations and reused dense water samples across physics substeps.

## 4.0.0-dev.150-lunar-contact-perf

- Reduced Lunar collision CPU time on terrain made of partial blocks by reusing projections for matching shapes and tightening rotating collision sweeps. Collision-free decorations contribute mass without triggering partial-shape collision checks.

## 4.0.0-dev.149-industry-mass

- Steam production machines and coke oven parts now add more Lunar hull mass, increasing the lift required for mobile factories. Existing item tooltips show the new weights.

## 4.0.0-dev.148-lunar-mass-contact

- Lunar now assigns ship mass to vanilla blocks by material and form, including collision-free decorations.
- Lunar hulls slide more smoothly across connected terrain, including slab seams, with reduced friction on ground supports.

## 4.0.0-dev.147-thruster-sizes

- Added small, medium, and large steam and fixed thrusters with size-specific thrust and consumption.
- Steam accumulators now support cross-sections up to 4×4 and up to 16 storage layers.
- Aligned upright player collision with ship yaw inside Lunar hulls, and kept terrain support stable when hulls touch the ground.

## 4.0.0-dev.146-steam-flight

- Added bare copper wire, tin solder, and a hand-assembled early circuit for Steam Age controls.
- Reworked the cockpit and ship assembler recipes around early circuits and steam-worked metal plates.
- Added a high-pressure steam thruster with a rear pipe intake and a local steam buffer. The cockpit allocates thrust to steam and fixed thrusters according to each engine's available power.

## 4.0.0-dev.145-industry-conduits

- Extracted conduit routing, previews, and protected batch placement for reuse by later industrial systems.
- Steam now uses the shared topology cache and directional ports. Boiler output, storage, and consumption are still handled by the steam machines.

## 4.0.0-dev.144-steam-pipe-routing

- Right-click two points with steam pipes to preview and lay a route with up to 32 positions. The guide shows the bends, connections, and number of new pipes needed.
- Sneak-right-click places one pipe. Route placement checks materials and placement permissions before committing the batch.

## 4.0.0-dev.143-steam-pipe-item

- Improved the steam pipe inventory model with a wider silhouette and open flanges that make the item easier to recognise.

## 4.0.0-dev.142-accumulator-frame

- Gave steam accumulator modules an open, block-sized frame around the central vessel, with collision matching the vessel and frame.

## 4.0.0-dev.141-steam-accumulator

- Added a Steam Age accumulator with a controller, a pipe end, and 1–16 vessel sections. Extra sections add steam capacity.
- Accumulators bank surplus boiler steam for spikes in demand. The controller has an analog gauge and displays the stored amount when used.

## 4.0.0-dev.140-item-tooltips

- Applied the shared technology, weight, and flavour layout to every MoveEarth item, including ore-processing materials, steam machinery, track parts, and admin tools.
- Moved item controls into the Shift section and kept changing values such as gas mask filter life visible by default.

## 4.0.0-dev.139-translucent-ui

- The S2 Hub, mining plants, and other in-world interfaces now dim the world around their panels so the surroundings stay visible. Content panels remain opaque for readability.

## 4.0.0-dev.138-plant-overview

- Redesigned the mining plant overview around the produced item, owner, stock, and production rate.
- The main button shows the available shipment size or the current occupation action. Transport instructions and defence settings have their own pages.

## 4.0.0-dev.137-ore-processing

- Added clean and dirty dust for gold, bauxite, lead, zinc, nickel, chromite, tungsten, and phosphate ore. All supported raw ores now yield two dirty dust in the steam crusher, and the steam washer converts each dirty dust into one clean dust.
- Iron, copper, and gold dust can now be refined into ingots in both furnaces and blast furnaces. EMI shows the new crushing, washing, and smelting routes.

## 4.0.0-dev.136-steam-balance

- Raised steam use to 4 units/tick for crushers, 2 for washers, 5 for mixers, and 7 for compressors and alloy smelters. A boiler supplies 10 units/tick, enough for two crushers and a washer at full load. EMI shows the updated steam costs.

## 4.0.0-dev.135-plant-resource-map

- Mining plant markers on the world map now show the item each plant produces. Hover over a marker to see the plant name and its resource.
- Refined the 16×16 sprites for iron, copper, tin, and bronze dust. Dirty dust has coarser grains and darker impurities to distinguish it from clean dust.

## 4.0.0-dev.134-emi-recipes

- Added the Steam Age boiler, crusher, washer, mixer, compressor, and alloy smelter. Connected steam machines through pipe networks and added pressure gauges to their screens.
- Moved MoveEarth recipe viewing and item-to-wiki shortcuts to EMI. Recipe trees include the stone-age washing pan and coke oven, steam production and processing, warehouse rewards, mining plant deliveries, and Nether gate and blaze rod processing.
- EMI previews for the coke oven and steam machines share the live machine panels, slot positions, and indicators. Ingredient and output slots stay interactive in recipe view and in the recipe tree.
- Added all five sky provinces to Region Info, with the current province first and planned mining plant counts by resource.
- New sky claims require island terrain. Territory upkeep is charged per distinct controlled island, and the world map outlines generated capital island footprints.

## 4.0.0-dev.133-stone-age-start

- Added a Flint Axe made from vanilla flint and a stick in the inventory crafting grid. Survival players need an axe to recover logs, and manual plank recipes now give two planks per log or stem.
- Added a reliable flint recipe from two gravel and guaranteed stick drops from dead bushes. New capital islands have a gravel patch, dead bushes, and a nearby oak to support the first crafting table.

## 4.0.0-dev.132-tooltip-layout

- Redesigned MoveEarth item lore inside the vanilla tooltip frame with two-column technology and weight stats, section dividers, and a Shift key badge for controls. Weight now displays as a number.

## 4.0.0-dev.131-item-lore

- Added technology levels, Lunar base weight, flavor text, and expandable controls to the vanilla tooltips for early industry items, flight equipment, and nation artifacts.
- Restored the vanilla background and scrollbar on the MoveEarth creative tab while keeping the illustrated category cards.

## 4.0.0-dev.130-welding-durability

- Doubled the Reinforcement Welder's durability from 512 to 1,024 so it lasts longer during large reinforcement jobs.

## 4.0.0-dev.129-creative-cards

- Grouped the MoveEarth creative inventory into five categories with illustrated full-row headings. Creative search still returns individual items and the shipyard still filters by its configured palette.
- Simplified the Stone Hammer sprite to a squared stone head on a longer wooden handle.

## 4.0.0-dev.128-stone-age

- Added a stone hammer for crushing stone into gravel and copper ingots or raw tin into dust. Washing gravel with a wooden pan yields tin, so nations can make their first bronze before leaving their capital island.
- Added bronze dust and a blast-furnace recipe for bronze ingots.
- Added a hollow 3×3×3 coke oven with separate casing, firebox and exhaust blocks. Its assembled exterior lights up as the oven converts coal and charcoal into coke. Lunar cockpits accept coke as fuel.
- Added a shallow pond, clay and sand, and guaranteed starter veins of iron, coal and copper to newly founded capital islands.

## 4.0.0-dev.127-sky-island-shapes

- Amplified islands now use relief-style shorelines and tapered undersides, with amplified peaks and cave generation farther inland.
- Stopped Trial Chambers, Ancient Cities, and other underground ruins from generating in amplified sky worlds. Mineshafts and the stronghold portal route remain available.
- Disabled both sea-level iceberg generators on amplified sky worlds so frozen-ocean climates no longer leave isolated ice islands in open air. Snow and natural freezing remain active.

## 4.0.0-dev.126-amplified-sky-default

- Adopted Amplified Sky Islands as the default terrain for new worlds. The earlier relief generator is still available as a named preset and saved worlds keep their selected generator.

## 4.0.0-dev.125-amplified-sky-preview

- Added an optional Amplified Sky Islands preset with vanilla terrain and biome noise, buildable shelves, caves inside thicker islands, local water and lava basins, and mineshafts anchored inside the rock.
- The existing sky preset remains the default.

## 4.0.0-dev.124-sky-relief-default

- Restored the dev.122 terrain profiles as the default for new sky worlds, including its biome distribution and rock passages. Worlds created in dev.123 retain their saved generator settings.

## 4.0.0-dev.123-sky-rock-masses

- New sky worlds build natural islands from tilted three-dimensional rock masses at a wider range of elevations. Profiles include elongated ridges, thick tablelands, pinnacles, and shelves stacked at different heights.
- The atlas continues to reserve air lanes and facility sites. Existing worlds retain their selected generator settings.

## 4.0.0-dev.122-sky-passages

- Some natural islands now have low passages and overhangs cut into the rock, producing open space beneath the upper surface while retaining facility pads and the atlas layout.

## 4.0.0-dev.121-sky-biomes

- Natural regions now transition between mixed forest, open meadows and rocky highlands. The rocky regions contain taller ridges, exposed stone and deep cuts in the terrain.
- The resource atlas and dedicated facility clearings remain in use.

## 4.0.0-dev.120-sky-crags

- Refined natural sky-island shorelines with smaller ridges, steeper faces and irregular overhangs.
- Added mixed forest to natural islands and starter trees to the outer slopes of newly founded capital islands. Founding terraces and facility clearings remain open.

## 4.0.0-dev.119-hull-edits

- Placement and mining on tilted ships tolerate small aim differences at block edges while still checking reach and obstructions.
- Unbacked hulls check the actual rotated placement volume so empty corners of its enclosing box do not block placement.

## 4.0.0-dev.118-booster-contact

- Solid booster casings connect by their position behind the nozzle. Loaded but currently unavailable boosters now report that they still have fuel.
- Stabilized player movement at grounded hull corners by retaining valid terrain movement and suppressing small competing hull corrections.

## 4.0.0-dev.117-sky-relief

- New sky worlds retain the atlas layout and landing zones while adding hills, exposed cliffs, and deeper tapered rock formations.
- New capitals gain irregular coastlines, ridges and gullies around a level founding terrace.

## 4.0.0-dev.116-amaranth-plates

- Fixed Lunar pressure plate startup compatibility with CraftBukkit-based servers while preserving ship-local entity detection.

## 4.0.0-dev.115-vault-supports

- Enlarged the curved vortex supports and arranged them on all four sides of the vault roof.

## 4.0.0-dev.114-vault-cradle

- Replaced the small rooftop mounts with curved supports that follow the lower edges of the vortex.

## 4.0.0-dev.113-vault-vortex

- Enlarged the subspace vortex so its dark center spans more than the tower body.

## 4.0.0-dev.112-vault-model

- Vaults now use the mining tower body with compact roof supports and a smaller red vortex. Existing vault structures update when loaded, retaining their storage.

## 4.0.0-dev.111-vault-ui

- Vaults now show total personal storage use, mark slots held at other facilities, and display the withdrawal-only state in the inventory screen.

## 4.0.0-dev.110-subspace-vault

- Added one unclaimable subspace vault island in each sky province, with 27 personal slots shared across the network. Each stack must be retrieved from the facility where it was deposited.
- Vaults switch to withdrawal-only during combat, shortly after a player kill, and during declared hostilities or a Siege.
- Added the subspace rig model and an animated black hole shader.

## 4.0.0-dev.109-drill-axis

- Aligned the cutter, tower, and legs around the center of the mining plant chunk.

## 4.0.0-dev.108-drill-mounts

- New drill rigs use thicker legs and reinforced mounting housings at the chassis.

## 4.0.0-dev.107-drill-hinges

- Aligned the leg hinge axes to each leg's bend and trimmed the arms to remove visible intersections.

## 4.0.0-dev.106-drill-controls

- Open the mining plant controls by interacting with the rig itself. Newly generated towers omit the separate terminal.
- Refined the leg hinges and extended the cutter to ground level.

## 4.0.0-dev.105-drill-panels

- Refined the mining tower with dark armor, service panels, and small emissive red indicators.

## 4.0.0-dev.104-drill-palette

- Updated the mining tower to use gray steel and red armor accents.

## 4.0.0-dev.103-drill-tower

- Replaced the horizontal mining rig design for new sites with a vertical armored tower. Collision follows the tower, outriggers, and cutting assembly.

## 4.0.0-dev.102-long-drill

- Lengthened the mining rig and slimmed its hull, legs, and drilling shaft. Newly generated rigs sit on natural terrain without a concrete apron.

## 4.0.0-dev.101-mining-drill

- Newly generated mining plants use a four-legged drilling rig with collision shapes derived from the model. The terminal and dispatch bay remain accessible under the rig.

## 4.0.0-dev.100-nation-spawn

- Found a nation directly at login or wait for membership approval to start at its capital. Death returns members to their current capital, including players with a bed or anchor.
- Allocate new capitals to the least populated mineral province first. Spacing and resource access rank sites within equally populated provinces.

## 4.0.0-dev.99-capital-placement

- New default worlds use the sky archipelago. The continental overworld override is retired.
- New capital locations favor spacing from other capitals, access to copper and tin plants, and comparable travel to the central platform.

## 4.0.0-dev.98-sky-islands

- Added the Sky Islands world preset, with a central landing platform, regional mining plant sites and 600 potential capital locations. Founding a nation creates a starter island with iron and coal and moves its founder there.
- Added ten industrial resource items for mining plant shipments. Existing vanilla items supply the other solid resources.

## 4.0.0-dev.97-unoccupied-hold

- Keep the flight controller active after the empty seat entity is removed. Creative flight retains its fuel exemption until another pilot takes over.

## 4.0.0-dev.96-flight-descent

- Default the flight descent control to Left Ctrl.

## 4.0.0-dev.95-flight-hold

- Scroll fully in for a cockpit view. Toggle the engines with I. A fueled craft with its engines running continues attitude and altitude control after dismount.

## 4.0.0-dev.94-cockpit-listener

- Keep positional audio at the seated pilot’s ears and use their facing direction while the external flight camera zooms or moves.

## 4.0.0-dev.93-chain-gun-audio

- Give the chain gun three positional firing sounds and play each shot at its rendered muzzle during flight.

## 4.0.0-dev.92-section-cache

- Cache section bounds to skip groups of connections that cannot reach the highest stress.

## 4.0.0-dev.91-airframe-loads

- Sample windward faces along the local airflow and account for shielding during angled flight.
- Evaluate directional bending at individual connections and retain balanced local loads when checking structural failure.

## 4.0.0-dev.90-exhaust-anchor

- Anchor thruster and booster plumes to the nozzle during camera turns and draw them in the same render stage as the hull.

## 4.0.0-dev.89-hull-drag

- Sample the windward hull profile and local velocity so stepped tapers reduce drag and rotation produces an opposing torque.

## 4.0.0-dev.88-internal-supports

- Model the flight loads carried by individual supports connecting hull sections and internal machinery. Sustained overload can fracture the mount.

## 4.0.0-dev.87-structural-fracture

- Split newly detached hull sections after structural failure in flight. Each section inherits the motion at its center of mass.

## 4.0.0-dev.86-tall-hulls

- Reserve 128 vertical cells for newly assembled ships, including 48 below the hull origin. Existing ships retain their original storage addresses.

## 4.0.0-dev.85-terrain-friction

- Apply terrain friction to grounded ships that can pitch and roll.

## 4.0.0-dev.84-ground-contact

- Make shallow-angle targeting at a grounded hull account for the angle of the terrain contact.

## 4.0.0-dev.83-fsr-viewport

- Fix incorrect world and entity outline scaling when FSR switches between reduced and native resolution targets.

## 4.0.0-dev.82-map-heading

- Show your position as a directional arrow on the world map and change the default map key to M. Existing key bindings are preserved.

## 4.0.0-dev.81-remove-tacz-turrets

- Remove the optional TACZ Turrets dependency and its Scrap Turret integration.

## 4.0.0-dev.80-chain-gun-vfx

- Give chain gun fire a brief muzzle bloom and a dark smoke plume that fades over three seconds.

## 4.0.0-dev.79-map-player-drawer

- Dock the visible-player list behind the right edge of the map. Hover over its grip to slide the list into view, and move away to tuck it back.

## 4.0.0-dev.78-map-player-list

- Hover over the player icon on the right edge of the world map to list visible players. Select a name to center the map on their current reported position.

## 4.0.0-dev.77-live-map-markers

- Show your own location on the world map, along with all players in the current dimension who have no blocks overhead.
- Show exposed vehicle cores belonging to your nation, including moving Lunar ships. Members with reinforcement management permission can set or clear the vehicle name from its core screen.

## 4.0.0-dev.76-chain-gun-effects

- Give chain gun fire a barrel-mounted shader flash and a tracer that ends at the impact, so pilots can read their line of fire.
- Let sustained, attributed chain gun fire break ordinary terrain and hull blocks through existing protection rules. Harder blocks take more hits, and cores retain their separate protection.

## 4.0.0-dev.75-chain-gun-volley

- Fire all loaded chain guns on the piloted hull together. The HUD totals loaded rounds and counts shared chest ammunition once.

## 4.0.0-dev.74-chain-gun

- Add the ship-mounted chain gun, direct and adjacent-chest ammunition feeds, automatic weapon selection, and a pilot HUD with weapon cycling and ammunition counts.

## 4.0.0-dev.73-flight-hud-minimal

- Replace flight panel backgrounds with open instruments and emphasized readings. Remove routine player vitals from the flight HUD and reduce the unarmed state to one line.

## 4.0.0-dev.72-flight-instruments

- Flank the flight reticle with speed and altitude tapes, put propulsion in the lower left, and move the frameless heading scale to the top edge. Reserve the lower right for the ship weapon selector.

## 4.0.0-dev.71-flight-hud

- Replace the vanilla hotbar and status bars while piloting with flight instruments, a heading scale, engine status, and a compact survival readout.

## 4.0.0-dev.70-flight-shaders

- Render structural sparks as glowing, tapered shader streaks with a flash at the point of fracture.
- Attach thruster and booster exhaust to the displayed hull pose and discard jets from removed or replaced engines.

## 4.0.0-dev.69-structure-sparks

- Make hull strain throw visible hot sparks. Overload builds up to a wider burst when the block fractures.

## 4.0.0-dev.68-airframe

- Apply air resistance to aircraft according to speed, travel direction and projected hull area.
- Show sparks and smoke at stressed joints in flight. Sustained overload breaks a hull block and scatters debris.

## 4.0.0-dev.67-booster-ignition

- Remove the cockpit chair and place the pilot standing behind the control console.
- Ignite solid rocket boosters with one press of left Shift. The burn continues after key release and dismount and uses the charge available at ignition.

## 4.0.0-dev.66-seat-sync

- Anchor the pilot to the same interpolated Lunar transform used to draw the cockpit. A stalled flight-input stream no longer drops the pilot from the seat.

## 4.0.0-dev.65-booster

- Give booster fuel cases distinct end connectors and a steel side panel. Cases placed in line inherit the fuel connection axis.

- Add solid rocket boosters and individually refillable fuel cases. Hold left Shift while piloting to fire and release to pause the burn. Boosters produce ten times the thrust of a standard thruster at the mounting point. Use U to leave the cockpit.
- Add warm rocket exhaust and a cockpit status display for active boosters, availability, and remaining burn time.

## 4.0.0-dev.64-soft-exhaust

- Give the thruster plume softer color and density transitions and fade its tip as the exhaust disperses.

## 4.0.0-dev.63-shaped-exhaust

- Shape thruster exhaust so it expands after leaving the nozzle and gradually tapers to a point.

## 4.0.0-dev.62-wide-exhaust

- Widen the thruster plume, including its bright core and softer outer glow, so the exhaust reads more clearly in flight.

## 4.0.0-dev.61-flight-vfx

- Replace the cockpit cube with a 3D console, joystick, throttle and seat. Match its collision and riding position to the new model.
- Render thruster exhaust with a dedicated animated shader. Plume length and glow follow the delivered thrust after fuel limits, and the effect follows the rendered ship as it turns.

## 4.0.0-dev.60-tacz-impact

- Restore TaCZ impact particles and sounds on Lunar hulls. Lunar reports where the impact occurred in the world and which backing block was struck, and particles now follow the ship surface normal.
- Test the full projectile segment against Lunar hulls before comparing hit distances with the terrain, so a nearby terrain hit does not prematurely shorten the hull ray.

## 4.0.0-dev.59-flight-camera

- Aim the cockpit in yaw and pitch with the mouse. The HUD uses a ring for the commanded direction and a crosshair for the hull's current heading. W/S follows the nose while Space and X still command vertical movement.
- Switch to a third-person view centered on the hull when seated, frame the full hull by default, and use the mouse wheel to zoom. Leaving the seat restores the previous camera mode.
- Redraw the cockpit and thruster textures. Place thruster outlets and track wheels using the player's view direction. Shipboard blocks that select from candidate facing directions now try directions in view order.

## 4.0.0-dev.58-ship-interaction

- Cache terrain tiles across map visits during the current connection so reopening the map can display previously loaded terrain immediately.
- Improve Lunar block targeting against terrain while the hull is grounded and keep player movement from getting caught on intersecting collision faces.
- Give flight descent its own binding, X by default, to keep Ctrl available for sprint. Space still ascends.
- Assemble a ship by placing the assembler against its hull and using it with an empty hand. It finds the face-connected structure automatically, so disconnect the hull from fixed supports before assembling.

## 4.0.0-dev.57-flight

- Add a Lunar flight cockpit and one-way thrusters. Move the mouse horizontally to set the heading, hold A/D to change the bank angle, use W/S for forward and reverse, and use jump/sprint for altitude. The cockpit holds the selected bank angle when A/D are released and keeps the pitch level. Hold the free-look key to look around without changing the heading.
- Align thrust with the placed nozzle and calculate torque around the ship's center of mass. The cockpit spends coal or charcoal according to thrust use. The flight HUD shows speed, altitude, thrust limitations and fuel in the diagnostics view.

## 4.0.0-dev.56-assembler

- Add the Ship Assembler for moving a hand-built structure into a Lunar hull. Sneak-use the item to select two opposite corners, then place the assembler inside the selection and use it with an empty hand. Assembly requires one registered vehicle core and preserves its ownership, track data and reinforcement.

## 4.0.0-dev.55-lunar

- Bundle Lunar with MoveEarth on both sides. Lunar now handles shipyard construction, vehicle ownership and reinforcement, mining cargo and raid airships. This build targets fresh worlds.
- Remove Create, Aeronautics, Create Big Cannons, Warnautics, Loconautics and their related integrations from the required stack. Remove their parts from the shipyard palette and replace warehouse decoration and required crafting materials with vanilla blocks and items.
- Mekanism and Mekanism Generators are optional. Their guarded integration can still be used when installed.
- Use redstone to drive track ends and power the Nether gate generator and blaze-rod refiner. The refiner uses adjacent lava for heat and still accepts item automation.
- Use a lead on owned mining cargo, then on a nearby vehicle core from your nation, to tow it. The cargo can still be seized by another nation and pays out after crossing into the receiving nation's territory.

## Installation and updates

- Update both server and client to use the complete feature set, which includes new shipyard/mining-plant blocks, the built-in map, and law/treaty screens and networking. The font adjustments alone require only a client update.
- Use the official TaCZ 1.2.0-hotfix for Minecraft 1.21.1 NeoForge. Remove the custom early-stencil initialization patch for first-person rendering with Veil following the upstream fix.
- Replace JourneyMap with MoveEarth's built-in map to give players a shared map interface and information set. Remove JourneyMap from both server and client.
- Replace Sentry Mechanical Arm integration with TACZ Turrets' Scrap Turret so fixed defences are available earlier in progression. Install the supported TACZ Turrets version and its dependencies on both sides.

## Shipyards, design and construction

- Add shipyards for designing vessels and building them with treasury TC. Frame pillars and a connecting ceiling define the construction volume; a two-block-wide workbench beside a pillar completes the facility. Show its bounds and explain invalid structures.
- Enter a dedicated design plot from the workbench and edit using the creative inventory and hotbar. Support saving, reopening and returning while keeping normal inventory and game-mode restoration separate from design state. Prevent design-item exports and Jobs earnings during design.
- Combine allowed-mod rules with individual block exclusions to make supported parts easier to use. Include approved vanilla, Create, CBC, CDG, Aeronautics and other parts; exclude storage, ammunition, creative-only items and progression rewards that require separate acquisition. Keep shipyard tabs out of ordinary creative mode.
- Make costs predictable with structural, functional and expensive-material grades priced at 0.1/1/5 TC, rounding up once after summation. Confirm the quote, charge the treasury and construct a Sable body bound to its vehicle core. Respect existing configurations that explicitly disable paid construction.
- Explain the requirement for exactly one vehicle core and a connected design, distinguishing missing cores, multiple cores and disconnected blocks. Fix vehicle-core placement in design mode and false obstruction checks against ships outside the construction volume. Report obstruction types and coordinates.
- Expand reopened design plots to the shipyard's current interior so enlarging a facility also benefits existing drafts. Restore placement/break sounds and break particles, and preserve Super Glue and Super Honey Glue regions through saving, reopening and construction.
- Persist transaction history and recovery designs to prevent duplicate payments or output. Keep interrupted or uncertain builds pending operator review rather than automatically regenerating or refunding them. Arbitrary block-entity settings and running-machine tests inside design plots remain unsupported.

## Mining plants and physical cargo

- Add fixed mining plants in unused resource regions and cargo containers carried by Sable bodies, making resource control and transport part of gameplay. Protect the plant itself and allow its owner to build defences in the surrounding one-chunk ring.
- Provide a dashboard for ownership, production stock, dispatch and capture. Give new plants a mining-site appearance with drilling towers, processing machinery, pipes and tanks, and display the plant and outer-ring bounds. Existing plants are not automatically rebuilt.
- Require physical delivery across the receiving nation's effective territory boundary before issuing resources. Non-allied nations can seize cargo in transit, and its former owner can recover it. Wait for an eligible recipient or inventory space instead of losing the reward.
- Reserve production stock at dispatch and cap container capacity and concurrent shipments to prevent production inflation. Adjust rewards using boundary distance without rewarding waiting or detours. Long-distance and multiple-container profitability still needs playtesting.
- Add defender-selected centre times, battle notice and capture cooldowns to reduce surprise attacks. Use the entire plant body as the capture area: other nations' members pause progress, and the initiator leaving the area cancels the attempt. Close the dashboard after a successful start and show remaining time and pause reasons on a boss bar.
- Make single-player testing easier with manual generation on low dry terrain and loading of required chunks. When targeting the player's own chunk, try a position 48 blocks ahead instead. Report rejection reasons with coordinates without overwriting existing equipment or players.

## Chunk claims and territory

- Add core-bound chunk claims and unclaiming to make boundaries easier to manage on the map. Require edge connectivity to the base; prevent removal of core/vault chunks and chunks whose removal would split the base.
- Reduce travel needed for expansion with map-based bulk claims: select up to 32 chunks per operation within eight chunks of the player on each horizontal axis. Validate connectivity and conflicts with foreign territory, reservations and protected facilities on the server.
- Make outpost placement easier: `/claim outpost` highlights the current chunk and displays instructions; right-click the ground to place the core or left-click to cancel.
- Add `/claimmigration preview` and `/claimmigration apply` so existing worlds can be inspected before migration. Abort on conflicts or disconnected results, and avoid duplicate claims on repeated application. Applying the migration to a production world remains a separate step.
- Prevent wilderness respawn bases by checking effective territory when placing beds and registering bed respawn points. Check both bed halves during placement. Also reject nation founding while dead or spectating, or from dedicated design/PvP worlds.

## Built-in world map and annotations

- Add a built-in world map on J for viewing and managing territory, bases and mining plants. Switch between movement, territory, district and paint tools; right-drag to select territory/district ranges and open their action menu.
- Render actual surface blocks and height so roads, buildings and water are visible while planning. Dedicated servers use saved-terrain premapping and incremental updates; single-player uses nearby loaded chunks.
- Make premapping easier: `/worldmap terrain premap` without arguments processes saved chunks inside the current dimension's world border. Mapping does not generate new chunks or force-load them.
- Add left-drag freehand drawing, straight lines, a stroke eraser, colours, line widths, undo/redo and automatic saving for transport routes and operational maps. Support pins/text and personal or national sharing; editing shared national annotations requires diplomacy-management permission.

## Domestic laws and international treaties

- Add submission, approval/voting, enactment, amendment and repeal proposals for laws, constitutions, government changes and treaties. Monarchies use royal ratification; democracies require a majority of the electorate fixed at submission. Deliberation lasts four cumulative opening hours.
- Freeze submitted content to prevent changes after approval, and require all parties to approve the same version before enactment. Amendments and repeals also need approval; existing terms remain effective during deliberation. Allow unilateral notice to end an individual treaty after a provisional four cumulative opening hours.
- Let players inspect enforceable terms with a Scratch-style Trigger → Condition → Action workspace. Drag separate event, condition and action blocks into typed sockets; right-click connected blocks to edit their parameters. Use panning, arrangement, deletion, undo/redo and a full review step before submission. Support pre-attack, pre-placement/replacement and pre-break events; acting nation, target nation, target type and location conditions; and denial or district railway-edit permissions. Free text is supplementary and is not automatically enforced.
- Connect non-aggression to attacks on players, territory and vehicles, new Sieges and turret player targeting. Railway districts can grant another nation manual placement/removal of vanilla and Create tracks across up to 1,024 map-selected chunks, optionally prohibiting the owner's own track edits. Container, door and vehicle-assembly permissions are not included.
- Make agreements easier to find with Domestic laws and International treaties tabs inside S2 Hub, status filters and compact list rows. Select an entry and open it with right-click, Details or Enter. Preserve drafts, filters and viewing positions per tab.
- This is a partial implementation of the law/treaty system. Switching to democracy is supported, but representative elections, terms of office and government selection during nation founding are not implemented.

## S2 Hub, typography and screen presentation

- Make destinations easier to discover with a dark sidebar, pictograms, selection indicators, attention counts and home information cards linking to details. Separate War from Recovery and rename the ambiguous notification entry to Discord & alerts.
- Clarify upkeep timing with today/tomorrow/date and JST time, plus opening-window context. Remove the repeated ruler name from home and give important actions such as kingship transfer confirmations that identify their target and consequences.
- Improve contrast against bright backgrounds with opaque panels/dialogs and clearer text, secondary text and borders. Fix background blur and duplicate backgrounds in custom screens.
- Improve Japanese text clarity and spacing with physical-pixel DotGothic16 rendering and solid edges instead of pale antialiased outlines. In dev.53, unify width measurement, truncation, wrapping and centring with the rendered face; adjust glyph size, baseline and shadow alignment as well.

## Combat balance, compatibility and administration

- Adjust standard TaCZ LMGs, sniper/marksman rifles and special-ammunition attachments to reduce ordinary/blaze-rod weapon disparities and distinguish heavy-weapon handling. Strengthen held/aiming/reloading movement penalties, especially for anti-materiel rifles. Adjust SCAR-H aiming time, movement and recoil while retaining damage, penetration and rate of fire. Exclude retired FMIC, CCRP and CIB packs from balancing.
- Let Scrap Turrets target hostile nationals in range regardless of Siege state for peacetime defence. Restrict them to fixed placement in their own territory, a 32-block range and supported single-shot, non-explosive guns. Recheck diplomacy and existing peacetime territory protection at impact.
- Halve warehouse captain/guard HP and guard damage to reduce warehouse assault difficulty.
- Prevent missing bullet impacts with TaCZ Tweaks and Sable by disabling TaCZ's native Sable integration at runtime when both are present and using TaCZ Tweaks' integration instead.
- Align scope PIP composition with TaCZ's rendering path and fix buffer initialization in the OpenGL 4.5 reinforcement renderer. Support old and new Immersive Paintings registration paths to prevent integration-Mixin startup failures.
- Add the operator command `/moveeartheconomy cleardebt` for repeat upkeep testing. Clear overdue state and schedule the next normal charge without changing treasury balances.

---

# Detailed development-build history

## 4.0.0-dev.54

- Make law and treaty construction easier to understand without restricting it to predefined treaty templates: replace clause cards with a Scratch-style workspace inside S2 Hub. Drag events, condition blocks and actions into matching sockets; edit parameters with right-click, pan the canvas, arrange scripts and use undo/redo. Show connection feedback and a textual preview, followed by a full review step before submission.
- Prevent incomplete or misleading rules from being submitted: require explicit conditions and an action, reject incompatible connections atomically and block submission while loose blocks remain. Existing clauses open as connected scripts and compile back to the same server terms. Continue using existing approval, district and enforcement checks; supported conditions are ANDed within each script. This editor does not add arbitrary nested OR/NOT operators or new enforcement capabilities.
- Update the client to use the new editor. Server packet formats and enforcement behaviour are unchanged; an existing dev.53 server supports the resulting clauses.

## 4.0.0-dev.53

- 独自UIでは文字の形と字間が合わず、英数字が間延びし、上下の余白も不自然でした。字幅、折り返し、省略、中央揃えの計算には、描画に使うフォントと同じ寸法を使うようにしました。文字の見える部分が既存の行内に収まるよう大きさと基準線を調整し、句読点や下に伸びる英字も同じ基準で配置します。この表示変更の反映にはクライアント側MODの更新が必要です。

## 4.0.0-dev.52

- S2 Hubなどの文字の輪郭が薄くぼやけて見えるため、独自UIフォントのグレースケール平滑化を外し、画面の実ピクセルで輪郭を描くようにしました。文字の影も実ピクセルに揃えます。文字幅・操作領域は維持し、この表示変更の反映にはクライアント側MODの更新が必要です。

## 4.0.0-dev.51

- 国内の取り決めと国家間の合意を探しやすくするため、「統治・法・条約」を「国内法」「国家間条約」の主タブに分けました。憲法・統治制度の変更は国内法側にまとめ、各タブに承認待ち・有効・履歴の状態フィルターを設けました。
- 多くの条約を見渡せるよう、国家間条約は条約名・相手国・状態の1行リストで表示します。左クリックで選択し、右クリックまたは詳細ボタンでその1件の内容を開けます。選択後のEnterでも詳細を開けます。
- タブの切り替えで作業を失わないよう、状態フィルター・ページ・閲覧位置・編集中の内容をタブごとに保持します。新規作成は国内法タブでは国内の取り決め、国家間条約タブでは条約を選択した状態で始まります。一覧の分類と件数はサーバー側でページ分割前に判定するため、別タブの項目が一覧に混ざりません。新しい一覧にはサーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.50

- 国家の操作場所を揃え、承認すべき内容を見つけやすくするため、「統治・法・条約」をS2 Hubの左メニューに組み込みました。承認待ち・有効な取り決め・履歴を分け、詳細では条項と国ごとの承認状況を表示します。投票・発効などは現在の状態で必要な操作だけを表示します。
- 法や条約の実行内容を画面で確認できるよう、「いつ → 条件 → 実行」を組み合わせるブロックエディターを追加しました。ブロックの追加・削除・ドラッグによる並べ替え、条件の選択、地図での適用区画選択をS2 Hub内から行えます。補足文は任意で、実行内容は条項ブロックから決まります。
- 初版のブロックは、攻撃前・ブロック設置／置換前・破壊前、行動する国・対象国・対象の種類・場所、操作拒否・区画内の線路編集許可に対応します。国内法・憲法は自国の行動に適用し、相手国の行動を含める場合は相手国の批准も必要な国家間条約として作ります。明示的な拒否は許可より優先します。線路の許可は手動の編集に限定し、砲撃の破壊許可にはなりません。
- 以前の不可侵・鉄道区画条約は同じ効果のブロックとして読み込みます。旧版の法律・憲法の本文記録は保持し、自動執行する場合は改定でブロックを追加します。投票期限は開放時間の累計4時間を維持します。新しい画面・条項の通信にはサーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.49

- 国内の取り決めと国家間の合意をゲーム内で確認できるよう、S2 Hubの外交に「統治・法・条約」を追加しました。法律・憲法・統治制度変更・不可侵条約・鉄道区画条約の提出、承認・投票、発効、改定、廃止案の提出を行えます。法律・憲法の自由記述は記録用で、本文に書いた禁止や税金は自動執行されません。
- 承認前に一方的な変更が通らないよう、既存国家は君主制から始め、君主制は国王の批准、民主制は提案時の国民の過半数で可決します。制度変更も変更前の手順で決め、条約は全当事国が同じ内容を承認します。投票期限は開放時間の累計4時間です。改定・廃止案の審議中は元の内容が有効です。代表者選挙・任期と、残りの条約は後続実装です。
- 批准した取り決めを実際の保護に反映するため、不可侵条約を国民・領土・車両への攻撃、新規Siegeとタレットの対人照準に接続しました。鉄道区画は地図から最大1,024チャンクを選び、相手国にバニラ・Createの線路の設置と撤去を許可できます。所有国の線路編集を禁止する指定も可能です。倉庫・ドア・車両組立などの権限は含みません。
- 条約から抜け出せない状態を防ぐため、相手国の承認なしで個別条約の終了を予告できます。暫定で開放時間の累計4時間後に終了し、それまでは条約が有効です。新しい操作画面にはサーバー・クライアント両方の更新が必要です。従来の基礎通信形式は維持しています。

## 4.0.0-dev.48

- 作戦図や輸送ルートを手軽に描けるよう、地図のペイントを左ドラッグの自由描画に変更しました。ペン・直線・消しゴム、色・線幅、元に戻す・やり直すを使えます。右ドラッグで地図を動かせます。
- 描くたびに保存画面を開く手間を減らすため、線はドラッグを離すと自動保存します。消しゴムは線単位で削除します。個人用と国内共有を選べ、国内共有の編集には外交管理権限が必要です。ピン・文字・既存注釈の編集もツール欄から使えます。サーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.47

- 専用ワールドに領土が作られる問題を防ぐため、死亡・観戦中や造船用・PvP用ワールドからの建国をサーバー側で拒否するようにしました。建国が失敗した場合は、設置地点の草花などを復元します。
- 拡大率や画面サイズによって地図が欠け続ける問題を防ぐため、表示する地形タイル数がキャッシュに収まるよう表示精度を調整します。地図表示の修正にはクライアント側の更新が必要です。

## 4.0.0-dev.46

- 倉庫攻略の難度を下げるため、警備隊長のHPを360から180、警備員のHPを72から36へ減らし、警備の与えるダメージを半分にしました。出現済みの警備も残りHPの割合を保って切り替わります。サーバー側の更新で反映されます。

## 4.0.0-dev.45

- 事前マッピングで半径を計算する手間を減らすため、引数なしの `/worldmap terrain premap` で現在のディメンションのワールドボーダー内にある保存済みチャンクを対象にしました。地図の操作にはdev.44のクライアントも使えます。

## 4.0.0-dev.44

- ワールドマップで道路・建物・植生・水辺を見分けられるよう、実際の表面ブロックと高さから色を描画します。ズーム時は1ブロックまで表示します。
- 稼働中の負荷を抑えるため、専用サーバーでは保存済み地形の事前マッピングと、読み込み・変更のあったチャンクの差分更新を使います。シングルプレイでは周囲の読み込み済みチャンクを表示します。地形表示にはサーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.43

- 採掘プラントの占領中に本体内で動けるよう、青枠の本体全体を占領範囲にしました。本体内に他国民が入ると進行が止まり、開始した人が本体から出ると中断します。
- 占領開始の成否と残り時間が分かるよう、開始が通ると操作画面を閉じ、残り時間と停止理由をボスバーに表示します。開始できなかった場合は画面に理由が表示されます。サーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.42

- 前哨基地コアの設置座標を調べる手間を減らすため、`/claim outpost` を実行すると現在地のチャンクに枠と設置案内が表示されるようにしました。枠内の地面を右クリックで確定し、左クリックでキャンセルできます。サーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.41

- TaCZ TweaksとSableを併用すると弾が着弾しなくなる問題を防ぐため、両方が入っている環境ではTaCZ本体のSable対応を実行時に無効にします。動く機体への対応にはTaCZ Tweaks側のSable設定を使います。サーバー・クライアント両方の更新で反映されます。

## 4.0.0-dev.40

- 領土や区域を選ぶたびにメニューを辿る手間を減らすため、MoveEarth内蔵のワールドマップを追加しました。初期キーはJです。左ドラッグで移動、ホイールで拡大・縮小、領土・区域モードでは右ドラッグの終点で操作メニューを開きます。メニュー外を左クリックすると選択を解除します。
- 地図で使える情報を全員で揃えるため、JourneyMapを禁止対象に戻しました。クライアントとサーバーの両方からJourneyMapを外し、MoveEarth-Addtionalを更新してください。MoveEarthに保存済みの領土・拠点・書き込みは内蔵地図に表示します。

## 4.0.0-dev.39

- 確認や入力の途中で画面がぼやけたり、背景が二重に描かれたりする問題を防ぐため、Discord・Wikiの外部リンク確認と地図の書き込み画面を共通の不透明な背景に揃えました。クライアント側MODの更新で反映されます。

## 4.0.0-dev.38

- 背景が明るい場面でもS2 Hubなどの文字と境界を見分けやすくするため、共通画面の背景とパネルを不透明にし、本文・補足・境界線の明度差を広げました。共通ボタンとタブの文字は影なしで表示します。クライアント側MODの更新で反映されます。

## 4.0.0-dev.37

- Immersive Paintings 0.8.0で登録処理が変わり、絵画アップロード制限の連携で起動に失敗する問題を修正しました。旧版・新版それぞれの登録処理で国家所属と日次上限を確認し、登録成功分だけを集計します。

## 4.0.0-dev.36

- 平時でも敵対関係にある国の接近を警戒できるよう、Scrap TurretはSiegeの有無を問わず射程内の敵対国民を標的にします。中立・同盟・無所属のプレイヤーは対象外です。着弾時も敵対関係を再確認し、既存の平時領土保護を適用します。

## 4.0.0-dev.35

- 序盤から拠点を守れるよう、Createの回転動力を使うSentry Mechanical ArmからTACZ TurretsのScrap Turretに切り替えました。鉄・銅・木材で作り、TaCZの銃と弾薬を補給して使います。
- タレットを拠点防衛に限るため、自国領での固定設置、射程32ブロック、対応銃は単発・非爆発のセミオートに制限します。プレイヤーを攻撃できるのは、防衛中のSiegeの攻撃側が同じ拠点領土に入った場合です。クライアントとサーバーのModpackを揃えてください。

## 4.0.0-dev.34

- 拠点を広げるたびに各チャンクへ移動する手間を減らすため、JourneyMapの全画面地図から近くのチャンクを一括Claimできるようにしました。現在地のチャンクからX・Zそれぞれ8チャンク以内、1回32チャンクまでです。他国領・保護施設との重複や、辺で自国拠点につながらない範囲は一括で拒否します。サーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.33

- 全員が同じ領土境界を確認できるよう、JourneyMapの全画面地図に国家の領土・首都・前哨基地・採掘プラントを表示します。地図からClaimと解除を行えます。変更するチャンクに立つ必要があり、権限や隣接の条件はチャットコマンドと共通です。JourneyMapのJキーと競合するため、捕虜・護送画面の初期キーはIに移しました。
- 外交区画の検討や輸送経路の共有に使えるよう、地図上でDistrictの候補を選び、ピン・文字・線・範囲を書き込めます。書き込みは個人用か国内共有を選べます。サーバー・クライアント両方の更新とJourneyMapの導入が必要です。

## 4.0.0-dev.32

- 設計段階で接着範囲も決められるよう、造船モードで超接着剤・超蜜着剤を使用できるようにしました。既存の範囲選択操作を使い、保存・再編集・建造した船にも接着範囲を引き継ぎます。区画外や他人の設計には接着できません。1設計の接着範囲は最大128件です。サーバー・クライアント両方の更新が必要です。

## 4.0.0-dev.31

- 造船所で車両コアが必要と気付きにくかったため、設計中と設計一覧に「車両コアは1個・全ブロック接続」の条件を表示するようにしました。未設置・複数設置・未接続を区別し、設計中に車両コアをホットバーへ選ぶボタンを追加しました。表示改善の反映にはクライアント側MODの更新が必要です。

## 4.0.0-dev.30

- TaCZの依存を公式1.21.1版1.2.0-hotfixへ更新しました。Veil併用時の一人称描画で起きる描画先の不一致に上流側の修正が入ったため、独自の早期ステンシル確保パッチを削除しました。使用するTaCZもhotfixへ更新してください。

## 4.0.0-dev.29

- シングルで採掘プラントを試しやすくするため、手動生成はスーパーフラットなど海面より低い乾いた地面にも対応しました。自動生成の地形条件は維持します。
- 自分の位置で生成コマンドを実行すると自分自身が障害物になるため、同じチャンクを指定した場合は向いている方向へ48ブロック離れた場所を対象にします。周囲の必要チャンクも手動生成時に読み込みます。
- 生成拒否の原因を地形・障害物・保護・既存プラント等に分け、座標付きで案内します。既存設備やプレイヤーを上書きする生成は行いません。

## 4.0.0-dev.28

- SR・LMG・マークスマン系が重火器として位置を決めて撃つ運用になるよう、保持中・照準中・リロード中の移動速度低下を強化しました。特に対物ライフルを重くし、M107にも専用の補正を設定します。
- SCAR-Hの取り回しが良すぎる点を抑えるため、構え時間を0.24秒から0.30秒へ変更し、移動速度低下と縦・横反動を強化しました。今回、SCAR-Hの威力・貫通率・連射速度は据え置きです。

## 4.0.0-dev.27

- 造船所の範囲外にある船まで障害物と判定される問題を修正しました。物理体の基準点から64ブロック以内という判定を、実際の船体のワールド境界箱と建造範囲の重なり判定へ変更しました。
- 建造できない原因を確認できるよう、ブロック・エンティティ・物理体・未読み込み・別の建造を区別し、障害物には座標を表示します。物理体の数制限は専用の警告で案内します。

## 4.0.0-dev.26

- 造船所の設計で車両コアを置くと、通常ワールド用の領土判定で撤去され、建造可能な設計を作れない問題を修正しました。設計中は未登録の部品として保持し、実際の車両登録は建造時に行います。

## 4.0.0-dev.25

- 低解像度で独自UIの日本語の線が欠けたり、画面の縮小で文字が小さくなりすぎる問題を改善するため、共通の画面フィットを使うUIに実ピクセルサイズでの文字描画とDotGothic16を導入しました。通常文字と影付き文字を対象とし、太字などの特殊な装飾や未対応文字は従来の描画へ戻します。クライアント側MODの更新が必要です。
- 文字描画用キャッシュの容量を制限し、画面を閉じた時とリソース再読み込み時に解放します。

## 4.0.0-dev.24

- UIの文字の輪郭が不均一になるのを抑えるため、共通の画面自動調整を整数GUI倍率へ変更。S2 Hub・採掘プラントの強調数値も実ピクセル単位で拡大します。クライアント更新が必要です。解像度によっては従来の小数倍率より表示が小さくなります。

## 4.0.0-dev.23

- 採掘施設と積み出し場所を見分けやすくするため、採掘プラントを掘削塔・処理機・配管・タンク・区画線のある外観へ変更。新規生成分に適用し、既存施設は自動改築しません。

# v4.0.0-dev.22 — 2026-11-15

## Clear mining-plant controls and in-world previews

- Separate Resources & transport from Capture & defence so stock, delivery instructions and war controls no longer compete in one text list. Put stock, shipment size and undelivered cargo into distinct cards; show the three steps from dispatch to automatic delivery and keep the theft risk visible.
- Give each ownership state one relevant primary action. Keep capture/declaration controls off the owner's production page and show unmet requirements beside the action instead of leaving players to infer why several buttons are grey. Display inactive/contested capture states separately, and show the currently selected defence centre time.
- Replace the second-click declaration shortcut with an opaque confirmation dialog naming the plant and owner, explaining the schedule and notifying the owner. Block background input while it is open; Escape cancels the confirmation first.
- Extend the existing state snapshot with membership, active-cargo capacity and declaration eligibility for accurate explanations. Retain fallback behaviour for dev.21 snapshots and server-side validation; no new registry or gameplay-rule changes in this UI revision. Update the player JAR for the redesigned screen; the matching server JAR supplies the extra display details.
- Capture the actual generated building in an isolated single-player flat test field, with exterior/ownership-block views and the protected core/outer-ring outlines. These are Minecraft screenshots of the initial generated structure, not concept art.

# v4.0.0-dev.21 — 2026-11-15

## Capturable mining plants and physical cargo

- Add fixed mining plants in unused loaded custom-terrain resource regions, combining occupation, defensive construction and physical Sable cargo transport. Protect the plant's own chunk and grant its owner the surrounding one-chunk ring; display boundaries and explain ownership changes before players build defences.
- Add a dark site dashboard for stock, dispatch, capture and declared battles. Defender-selected 20:00/21:00 JST centre times, notice and capture cooldowns reduce surprise attacks; keep these battles separate from ordinary territorial Sieges and preserve peace truces. Publish important events to in-game members and the existing Discord outbox.
- Allow non-allied nations to seize cargo by right-clicking its custody block, recover it the same way, and redeem it across their own effective territory boundary. Transfer custody without granting resources until physical delivery; wait for inventory space or an available recipient instead of dropping or losing rewards.
- Reserve real production stock, cap each container and concurrent shipments, scale dispatch size to reference travel time and settle against the actual boundary distance. Waiting, detours and extra operators never mint additional production. Initial single-container capacity limits exact distance normalization to roughly 678 blocks; longer-route/multiple-container balance needs gameplay calibration.
- Persist reservations and player inventory receipts to prevent repeat issuance/redemption after reload. Quarantine uncertain transactions, retain bounded terminal history, and add operator inspection/cancellation commands. Save the issuing dimension rather than all worlds on each dispatch.
- Both server and player JARs must be updated because the feature adds registered blocks/entities. No production world is modified by building these JARs. See `docs/mining-plants-v4.md` for defaults, limitations and recovery procedures.

# v4.0.0-dev.20 — 2026-11-15

## Separate war and recovery navigation

- Split the sidebar's War & recovery entry into War (sieges and prisoners) and Recovery (recovery and dispatch). Add a dedicated repair pictogram so rebuilding is discoverable without opening wartime controls.
- Keep existing server tab IDs, actions, permissions and nationless recovery access. Each section remembers its own page/scroll state; responsive geometry accommodates all eight sidebar entries.
- Client UI change; update the player JAR to use the separate menu entries.

# v4.0.0-dev.19 — 2026-11-15

## Clear upkeep dates and safer succession confirmation

- Replace the home identity line with the viewer's own role only: “You are the king” or “Your role: …”. Remove the repeated king name from home; the member list remains available for identifying other members and their roles.
- Show the upcoming upkeep date/time in JST (today, tomorrow or an explicit calendar date). Pin the relative snapshot to its receive time rather than moving the deadline every frame. A tooltip explains whether the scheduled time falls inside 19:00–23:00 and shows the remaining duration; outside-hour deadlines are identified without falsely deferring them to the next opening. Existing upkeep scheduling/charging rules are unchanged.
- Keep the orange home entry for succession, but give its final confirmation a red border/title and an explicit “Transfer kingship” button. State the successor's name and loss of the current king's permissions. Draw management confirmations in front of the page to avoid background text bleeding through.
- Client UI only; update the player JAR for these changes. Existing packet formats are unchanged. JST calendar times are projected from the server's relative duration using the client clock at receipt, so transport delay or an incorrect client clock can affect the estimate.

# v4.0.0-dev.18 — 2026-11-15

## Dark nation dashboard and pictogram navigation

- Replace the nation hub's horizontal category row with a persistent dark sidebar: Home, Territory & bases, Treasury & upkeep, People & roles, Diplomacy, War & recovery and Local region. Put frequent destinations one click away, retain subpages where needed, and preserve the existing network tab IDs, permissions and actions.
- Add matching code-drawn pictograms, a selected-row marker and attention counts for applications, upkeep, peace proposals and active sieges. Small viewports use an icon rail with text tooltips; normal layouts show labels alongside icons. Shared drawing/input geometry keeps clicks aligned across GUI scales.
- Split the home summary into treasury, upcoming upkeep, online population and territory metric cards. Each opens the relevant details, making ordinary tasks discoverable even when there are no urgent notifications. Retain the nationless joining/founding flow, owner actions, search and per-page scrolling; release hidden search focus when navigating away. Wrap confirmation details and size their panels to keep consequences readable, and block background top-tab navigation while a modal is open.
- Rename the ambiguous Alerts entry to Discord & alerts and the destination to Discord Linking & Notification Settings, reflecting its Discord setup/delivery controls and in-game notification preferences. Add pictograms to the Discord/settings header actions and the destination tabs.
- Keep the existing dark navy palette and extend the shared MoveEarthUi components without adding a nation-emblem concept. This is a client UI change: install the new player JAR to use it. The existing server protocol remains compatible; no new gameplay rules are introduced.

# v4.0.0-dev.17 — 2026-11-15

## Movement tradeoffs for standard TaCZ machine guns and precision rifles

- Assign separate held/aiming/reloading movement values to the 17 standard LMG/SR/DMR guns, retaining the native weight penalty. Differentiate RPK, belt-fed LMGs, minigun, ordinary/premium bolt-action rifles, anti-materiel rifles and DMRs. Keep M107's heavy handling distinct from lighter semiautomatic precision rifles. See the balance document for exact values and weight-stacking examples.
- Fix TaCZ 1.2.0 attachment movement aggregation clamping every negative bonus to zero, which otherwise lets an equipped movement attachment erase a gun's handling penalty. Preserve additive positive/negative bonuses and bound the extra movement penalty to -85%; native weight and other attributes remain separate. The compatibility fix applies to any gun using movement attachments.
- The native speed attribute update runs on the server, so multiplayer clients receive the resulting movement without requiring a client update for this change. Both release distributions include the patch for integrated-server use.

# v4.0.0-dev.16 — 2026-11-15

## Standard TaCZ balance only

- Remove CIB/CIBS gun balance rules because these packs are no longer used. Keep only standard TaCZ weapon and special-ammunition adjustments; previous entries record the earlier broader scopes.
- Remove CIB from the required-pack list as well. No third-party gun pack is now requested at startup, avoiding installation prompts for retired content.
- Both server and player JARs retain the same standard-pack rules. Single-player applies them through its integrated server; multiplayer continues to use the connected server's synchronized stats.

# v4.0.0-dev.15 — 2026-11-15

## Limit gun balancing and pack prompts to active packs

- Remove retired FMIC and CCRP/ClassicR weapon and attachment rules. Keep the standard TaCZ and CIB/CIBS balance rules, and remove FMIC/CCRP from the client's required-pack prompt so retired packs are no longer requested.
- Both distributions contain the balance loader and rules. The player JAR applies them on its integrated single-player server; multiplayer always uses the connected server's synchronized gun data, so updating only the client cannot change a remote server's balance.
- Update the balance table to describe only active packs. The dev.14 entry below records the previous broader scope.

# v4.0.0-dev.14 — 2026-11-15

## LMG, sniper and special-ammunition balance

- Reduce the gap between ordinary and blaze-rod guns using explicit rules for 97 loaded gun IDs (96 shared data files) across the standard, FMIC, CIB and CCRP packs. Separate machine guns, bolt-action/charged rifles and semiautomatic precision rifles; preserve native ammunition capacity, cadence, reloads and range while limiting excessive base damage, penetration and headshot bonuses. Scale the full distance curve and account for fire-mode deltas rather than changing only the advertised damage value.
- Make FMJ, HP, incendiary, HE, overpressure and HAP ammunition tradeoffs. Remove CCRP HAP's simultaneous damage/headshot/penetration multiplication, FMIC CA magazines' damage bonuses, HAC AP's fixed damage increase and ML563's fixed optic damage increase. Preserve zero penetration when disabled by server configuration and patch matching gun-exclusive overrides as well.
- Modify copied JSON before TaCZ parses it and builds its native network cache, so the server and client receive the same stats without rewriting third-party pack files or requiring a client update for this balance change. Keep ordinary AK/M4 base stats and existing arena loadout damage rules. See `docs/tacz_weapon_balance_v4.md` for exact limits, before/after tables and test limits; live armor/HP/other-mod TTK remains to be checked in play.

# v4.0.0-dev.13 — 2026-11-15

## Operator debug upkeep-debt reset

- Add `/moveeartheconomy cleardebt [nation name/tag/UUID]` for operators (permission level 2). With no argument, target the executing player's nation; console use requires an explicit nation. Names with spaces are accepted and nation suggestions are provided. Ambiguous name/tag matches require a UUID.
- Clear failed-payment/overdue state and its cached protection penalty, then schedule the next charge one normal upkeep cycle from now. This makes repeat upkeep tests possible without granting currency or waiting out a retry. Treasury balances, real payment history and progression rewards remain unchanged; the reset is recorded in the server audit log.
- Supply Japanese/English messages with server-provided fallback text so using this server-side command does not require a client update.

# v4.0.0-dev.12 — 2026-11-15

## TaCZ / Veil first-person framebuffer compatibility

- Holding a scope can make hands and held items disappear even without aiming or enabling PIP. TaCZ's first stencil initialization recreates the main colour/depth textures during the hand pass, after Veil has cached the old colour texture for its first-person framebuffer. The hand pass then writes into an obsolete colour target instead of the displayed scene.
- Prepare stencil storage at the beginning of frame rendering, before Veil caches that target, and rebind the recreated main framebuffer. The patch runs when Veil is present, independently of PIP settings, and leaves an already prepared target unchanged.
- Reproduced the stale colour-texture reference in an isolated real client with TaCZ 1.2.0 and Veil 4.1.4, then verified the patched scope path and subsequent hand frames retain the displayed colour target. See the matching upstream reports: https://github.com/MCModderAnchor/TACZ/issues/780 and https://github.com/FoundryMC/Veil/issues/67.

# v4.0.0-dev.11 — 2026-11-15

## Keep shipyard tabs out of ordinary creative mode

- The shipyard's mod-specific tabs are registered globally so they can retain native creative controls and searches. The screen previously filtered its pages only inside a design session, allowing the extra tabs to leak into ordinary creative mode. Exclude those tabs when building ordinary creative pages, while preserving the existing vanilla and other-mod tab order.
- Reset a previously selected shipyard tab to the ordinary default when returning from design mode. During design, keep the shipyard-only categories and the native search/hotbar/inventory controls.

# v4.0.0-dev.10 — 2026-11-15

## TaCZ deferred scope PIP composition

- Replace the old immediate eyepiece hook with TaCZ 1.2.0's captured-mask/final-scene composition path. The PIP image is drawn with the saved lens stencil bound, before TaCZ applies its lens effects and reticle, instead of assuming the currently bound hand-pass framebuffer is the main target.
- Tag captured lenses by selected optic and frame, preventing unrelated optics or stale masks from receiving the PIP image. The capture path also works when TaCZ's cosmetic lens effects are disabled, without enabling those effects globally.
- Stop permanently disabling PIP after one unavailable mask. Outside-lens FOV override requires a successful preceding composite, so unavailable captures return control to TaCZ's normal zoom and later valid frames can recover.
- Preserve framebuffer, viewport, shader, texture, depth, colour-write and stencil-enable state around the PIP blit using the shared GL state guard. Remove the cached-stencil check against an unrelated framebuffer. Defer MoveEarth scope shadows until after the new PIP/reticle composition so the image cannot erase them.
- Verified in an isolated real NeoForge client on software OpenGL: client Mixins apply, PIP captures with TaCZ cosmetic effects disabled, a saved mask composes correctly while entering from an unrelated framebuffer without stencil, outside pixels remain untouched, the native reticle stays visible, and framebuffer/stencil state is restored. Full production-modpack visual verification remains separate.

# v4.0.0-dev.9 — 2026-11-15

## Reinforcement rendering initialization and PIP diagnostics

- Fix the OpenGL 4.5 reinforcement renderer passing `GL_DYNAMIC_STORAGE_BIT` to `glMapNamedBufferRange`, where it is not a valid access flag. Use the required write/persistent/coherent access flags so a supported context can initialize the fast path instead of falling back after a null map.
- Distinguish a disabled stencil test at the TaCZ lens hook from a draw framebuffer without stencil storage in the PIP warning, including draw/main framebuffer IDs. Keep the existing normal-scope fallback; the reported PIP compatibility issue is not claimed fixed without a client reproduction.

# v4.0.0-dev.8 — 2026-11-15

## Official TaCZ 1.21.1 beta dependency

- Replace the unofficial TaCZ NeoForge port (`1.1.8-hotfix-r6`) with official TaCZ `1.2.0` beta for Minecraft 1.21.1 NeoForge. Pin Modrinth version ID `O2Pfsh6w` so the same-number Forge release is never selected. Require TaCZ 1.2.0 or newer in mod metadata; the server and clients must replace the old port separately.
- Adapt gunsmith crafting attribution to the updated method and award once per completed recipe before output splitting. Update scope lens callbacks and the MekaSuit arm-render context for the new buffer-aware rendering signatures.
- Add dependency-bytecode compatibility checks for crafting, scope fields/methods and arm-overload delegation to catch Mixin target changes that Java compilation alone cannot detect.
- Official 1.21.1 supports version overlays and a `/tacz convert universal` migration tool for older gun packs. Existing pack compatibility still needs in-game verification; dependency replacement does not automatically convert server/player packs.

# v4.0.0-dev.7 — 2026-11-04

## Paid shipyard construction and real vehicle operation

- Enable paid construction for new configurations after isolated Sable payment/generation/save/restart and interruption checks. Existing explicit `paidConstructionEnabled = false` remains respected; enable it in `config/moveearth/shipyard.toml` to use construction.
- Verified one quoted treasury payment and one owned/core-bound Sable body, including repeated confirmation and restart. A generated CDG/Create/MoveEarth tracked vehicle consumed fuel, moved and turned under real server physics; steering-wheel input and redstone engine control responded.
- Preserve recovery blueprints and incomplete status if the completion write fails. Persist the vehicle identity before assembly, retain generated-body identity for review, and keep notification failures outside the committed transaction.
- Prevent the 1,024-job history cap from permanently disabling construction: prune only oldest terminal receipts as needed, never pending/review/unknown records. Inconsistent completion flags remain blocking.
- Verified restart safety after forced process termination during partial placement and after an injected final-receipt failure following body serialization. Interrupted construction retains the payment and existing output for operator review; automatic refunds/replacements remain intentionally disabled to prevent duplication.

# v4.0.0-dev.6 — 2026-11-04

## Shipyard placement sounds and break particles

- The design editor intercepts normal client actions, so the native server broadcasts incorrectly assumed the actor had already played local placement/break effects. Relay the actor's actual native sound and block-break packets after a successful persistent edit.
- Restores material-specific placement sounds and block-break sound/particles without adding another broadcast to nearby players. Preserve native sound-event volume, pitch and cancellation, and avoid relaying duplicate break effects from paired door halves.
- Rolled-back or rejected edits do not replay actor feedback. Uses existing vanilla packets; dev.5 clients do not require an update for this server-side fix.

# v4.0.0-dev.5 — 2026-11-04

## Shipyard usable parts, mod tabs and expandable drafts

- Added all six MoveEarth track wheels at 1 TC each, including connected belt previews while design machinery remains stopped and builder attribution for generated tracks.
- Replaced the per-block allow-list with an allowed-mod list and a block deny-list with exclusion reasons. MoveEarth, Minecraft, Create, CBC, CDG, Aeronautics and Simulated each have a searchable design tab. Newly introduced parts in approved mods do not require price-table entries to be usable.
- Swivels, steering wheels, throttles, docking parts, Create bearings/pistons/circuits and other approved-mod parts are available. Storage, ammunition, creative-only parts, infrastructure and progression rewards remain excluded. Blaze burners (including their alternate block representation) and Nether wart cannot bypass warehouse/PvP acquisition through the shipyard.
- Native block-item placement records paired doors, large-machine secondary parts and huge CDG engine shaft replacements. Bounds/rule/count failures or save failures roll back the complete edit. Paid placement callbacks cannot write cells or states outside the saved design; unfinished builds keep machinery stopped.
- Existing drafts expand to the current shipyard interior when reopened, keeping their identity and blocks. Removed the old 32-block axis cap; the frame interior can provide up to 63×64×63 while the 4,096-block count cap remains. Smaller facilities do not crop saved drafts.
- Paid construction remains disabled by default pending interruption/Sable-save validation. Arbitrary block-entity settings and running-machine design tests remain outside this development build.

# v4.0.0-dev.4 — 2026-11-03

## Fixed shipyard prices and expanded parts

- Replaced the provisional base fee and flat block charge with fixed structural/function/expensive-material prices of 0.1/1/5 TC. Sum in integer tenths and round up once; Jobs caps are a balancing reference, not a runtime price input.
- Added an exact-ID graded palette for ordinary Minecraft construction, basic Create parts, completed CBC cannon components, CDG engines and basic Aeronautics parts. Dedicated storage, ammunition, raw ores and creative-only parts remain excluded.
- Design placement calculates normal directional block states. CBC cannon connections are rebuilt without importing ammunition or arbitrary block-entity data. Machines and scheduled/random changes are frozen in the design world.
- Quotes show grade counts in a tooltip. Paid construction remains disabled by default pending interrupted-job and Sable-save validation; designs still store block states, not custom machine settings.

# v4.0.0-dev.3 — 2026-11-03

## Creative ship design inventory

- Design sessions now use actual creative mode and the standard creative inventory, so parts can be dragged into the hotbar and selected with normal controls. The original inventory and game mode are restored on exit and reconnect.
- Added a shipyard parts tab and client inventory mixin to filter the design catalog, search results and saved-hotbar contents. The server independently rejects unsupported blocks, modified components/NBT, oversized stacks and invalid inventory slots.
- Placement follows the held hotbar/offhand item through the existing bounded design-edit path. Normal block picking is preserved, swap-hand controls work, and dropping design items deletes them without spawning transferable items.
- Per-design hotbar templates persist separately from the player's normal possessions. Missing recovery records do not return a creative player to the ordinary world.

# v4.0.0-dev.2 — 2026-11-03

## Two-block shipyard workbench

- Integrated the supplied workbench model and texture as a horizontal two-block desk. The original angles and UVs are preserved through NeoForge OBJ meshes, split per block so each half renders in its own chunk.
- Placement reserves both cells, checks space and the secondary cell’s existing territory protection, and consumes one item. Both halves share the same workbench identity and open the same design/build screen.
- Either half can connect to the shipyard pillars. Both cells must remain outside the build area and within the operator’s nation’s effective territory.
- Added model-based collision/selection shapes in all four directions. Breaking either half removes the pair and drops at most one desk; creative and unsuitable-tool breaks do not produce a desk.
- Linked removal cannot erase a reinforced half or another nation’s cell; an incomplete desk is not usable.
- Development worlds using dev.1’s single-block workbench should place it again with room for two cells. Paid construction remains disabled by default.

# v4.0.0-dev.1 — 2026-11-03

## Shipyard prototype

- Added frame and workbench blocks with temporary vanilla-texture models, so final assets can be supplied later without changing registry IDs.
- Added bounded pillar/ceiling recognition, interior dimensions, structure diagnostics and world-space bounds previews.
- Added workbench-based design entry, a separate editable plot, an explicit initial block palette, persistent drafts, re-editing and return with inventory/flight restoration. Design blocks are not issued as transferable items.
- Added server-validated TC quotations and a staged Sable construction path. Paid construction defaults to disabled until crash/save validation is complete; prices and recipes are not final.
- Design sessions reject ordinary gameplay/creative inventory packets, exclude Jobs earnings and keep separate durable recovery records to prevent inventory leaks or repeated restoration.
- Initial limitations and verification are documented in `docs/shipyard-implementation-status.md`. This is a development build requiring a matching client, not a production release.

# v3.8 — 2026-10-29

The base network protocol remains 3.7, so existing v3.7 clients can still connect. The new capital-relocation screen and the improved nation-management shortcuts require the v3.8 client. Capital management uses separately versioned optional channels; existing required payloads and hub snapshot formats are unchanged. The earlier server-only CBC, physics and void-recovery changes are listed separately below. The new YIGD pack addition requires installation on both sides; base-protocol compatibility alone does not install the new mod.

## Discord Notifications

- **In-game Delivery Failure Warnings**: Online citizens with notification-management permission are warned when a Discord delivery fails, the channel cannot be used, or pending alerts cannot send because the bot is disconnected. Retry warnings are limited to once per recipient/nation every five minutes; reaching the retry limit or expiring past retention triggers a separate loss warning. These operational warnings bypass notification opt-out and include Japanese/English fallback text for v3.7 clients. Failure reasons remain available in the delivery audit.

- **Release Review — Delivery Retention and Completion**: Outbox expiration now runs while the bot is disconnected or cannot authenticate, so expired alerts are removed and their terminal-loss notice is not deferred until reconnect. Delivery leases remain held until acknowledgement/retry mutation finishes on the server thread; releasing them on the JDA callback thread could let the next tick resend the same pending alert. Stale callbacks cannot release a replacement server's lease.

## Nation Management

- **King Transfer Is Easier to Find**: The owner's nation overview now has a named king-transfer button that opens a focused successor list and confirmation, rather than hiding the action among nation-name settings. The existing transfer service and v3.7 packet are reused: only the current owner can transfer to another citizen, transfers are refused during a siege or unsettled fall, and the former owner becomes a regular member. The old settings route remains compatible.

- **Move the Capital to an Existing Outpost**: The owner can open capital relocation from the same overview and select an existing outpost. A confirmation shows that the old capital becomes an outpost and both maximum core health values follow their new roles. Core IDs, physical positions, radii, territory boundaries and vault location are preserved. Both cores must be sealed, fully healed, past their damage delay and loaded as matching physical cores. Confirmation scans both walls again. Sieges, unsettled falls, recovery and settlement protection prevent relocation. An outpost in the vault chunk cannot become the capital until the vault is moved. After a successful move, the default wait is 24 hours of server-open time; this survives restarts and is set by `[s2Territory.core] capitalRelocationCooldownOpenMinutes` (1440). Old and new wall caches are cleared, the new capital is rechecked, and online citizens are told where the capital moved. No command is added. This screen requires the v3.8 client; v3.7 clients can continue normal play.

## Peace-Time Territory Ranged Protection

- **Citizens Can Work Without Answering Every Armed Scout**: In effective home territory, foreign ranged damage to citizens is blocked during peace. The resident's current position determines protection, not the shooter's position. Nationless and unidentified artificial ranged sources cannot bypass it. Residents can shoot foreign visitors on their land without losing protection: there is no retaliation window, first-shot exception or attack-history toggle. Same-nation/self damage, melee, mobs/natural hazards and the separate PvP arena retain their existing rules. Delayed shots use the recorded actor's current nationality, or a frozen dispatch combat side where applicable; nation-only weapons use their recorded nation.

- **Siege Areas Allow Both Sides to Fight**: Protection is disabled in any siege footprint covering the resident's location, including initial lock and live occupation/counteroffensive after a fall. Overlapping core areas are checked rather than only the nearest core. A siege on a different outpost does not remove protection everywhere else, and finalized fallen records do not keep an area permanently unprotected. This removes only the new peace shield; armor, captivity, arena and other existing damage restrictions still apply.

- **Block Before Combat Costs**: TaCZ's pre-hit event and the beginning of ServerPlayer damage processing prevent protected hits from spending armor durability, absorption or MekaSuit shield energy and from creating combat tags. Protected residents are removed from explosion target lists before both damage and knockback. CBC damage types that omit their owner, plus Mekanism laser/flamethrower damage, are classified as ranged; sources are resolved through the exact projectile/explosion context and attribution snapshots. A blocked shooter's explanation is limited to once every five seconds, with Japanese/English fallback text for older clients. The change is server-side and leaves the base 3.7 protocol intact.

## Attributable World Actions

- **Reject Unidentified Artificial Damage and Placement**: Artificial explosions, projectile impacts, machine breaking, entity placement and replacement now require an attributable player or nation. Natural growth, flowing fluids, ordinary fire spread and terrain generation are not blanket-disabled; mob-origin effects remain under their existing rules. Scoped causal origins cover entity/passenger ticks, block-entity ticks, scheduled actuators, player item use and explosion processing, and are restored even on exceptions. Unknown blast lists lose all terrain targets and nonliving objects; the provenance gate itself does not change living combat; the separate peace-time territory shield above governs ranged PvP. The common Level mutation gate also rejects unidentified changes inside these artificial execution scopes before block removal/drops. Known housekeeping changes to a machine's own block state remain allowed. Unscoped mod jobs and mods that write raw chunk storage outside these execution paths still need their own adapters; this does not claim to sandbox arbitrary mod code.

- **Exact CBC Sources, Including Ordinary Terrain**: CBC checks attribution before the unprotected-area fast path, and the nearest-munition fallback is removed. Duplicate impact suppression uses the actual projectile ID rather than an unrelated nearby hit. Projectile hooks use the actual active round, and explosions capture their actual caller at construction (including mortar-stone explosions whose direct source is null). Big-cannon/autocannon penetration, shrapnel and persistent partial-block damage, custom explosions, and derived fluid/fragment effects share the source gate. Unknown damage cannot accumulate cracking progress, break ordinary terrain, replace blocks, ignite blocks, or damage protected cores/reinforcement through these paths. Warnautics' dedicated blast/chip paths also refuse unverified sources; reflection errors no longer intentionally keep an unverified blast list. C4 uses its exact recorded placement at the explosion center, not a nearby weapon's identity.

- **No CBC Impact Terrain Conversion**: The explosion edit hooks for shell, impact and mortar-stone blasts are disabled, and CBC's transformation API returns the original state. This stops gravel and other impact-generated replacement terrain even for attributed shots and despite config/datapack transforms. Normal attributable projectile destruction and reinforcement/core damage remain subject to the existing combat rules. This avoids surrounding-block replacement bypassing the destruction checks.

- **Machine Ownership and Safe Actuation**: Newly player-placed block entities persist their responsible actor/nation; piston placement is stored separately because piston bases have no block entity. Source identity propagates to spawned projectiles and moving piston block entities. Otherwise the source machine's vehicle/territory nation can supply its identity. Legacy machines without recorded ownership outside attributable land may stop; placing them again records the responsible player. Unidentified piston/dispenser actions are refused before movement or item consumption. Removed piston records are discarded. These checks run on the server; existing clients can read the new behavior without a protocol change.

## Client Loading QoL

- **Earlier World Entry**: Joining, respawning and dimension transitions may finish their loading screen once the server's vanilla loading-start signal has arrived and actual full chunk packet data covers the player's footprint. The renderer no longer has to finish compiling that section first. This can reduce waiting on clients with a rendering backlog; surrounding terrain may briefly be invisible while rendering catches up. Chunk edges/corners require the two/four chunks beneath the player's body, so an unrelated received chunk cannot unlock the screen. Placeholder client chunks are not accepted. The server hand-off, vanilla timeout and disconnect handling remain unchanged. Server chunk generation, resource loading and physics payload cost are not accelerated.
- **Client Option**: “MoveEarth設定 → 演出 → ワールドの操作開始を早める” is enabled by default; disabling it restores vanilla readiness. This improvement requires the v3.8 player jar, while the base network protocol stays compatible with v3.7. Older clients keep their existing loading behavior.

## Siege Start Window

- **No Last-Hour New Sieges**: Dedicated servers accept new Sieges only during the opening window until one hour before closing (currently 19:00–22:00 JST, with the server closing at 23:00). The cutoff derives from the shared closing hour. This avoids forcing defenders into a new battle when the online population declines near closing. Damage/break gates and final registration enforce the same rule before consent prompts and Siege side effects; rejected attempts receive translated fallback text readable by v3.7 clients. The rule applies to nation and individual attackers, normal breaking, artillery/explosions, C4 and core sabotage. Unrelated unowned terrain and friendly construction are unaffected.
- **Existing Conflicts Continue**: An existing record for the same attacker identity and target core can continue from initial lock to rolling combat and refresh its timers after the cutoff. Other attackers, other cores, and a restarted expired/withdrawn Siege require a new record and wait for the next opening. Live fallen occupation and counteroffensive rules remain unchanged. No active Siege is deleted or automatically ended at 22:00. Integrated single-player servers keep their existing exemption from opening hours. Server-side only, without a protocol change.

- **Start-Window Review Fixes**: Reinforcement mining and CBC/Warnautics damage paths now honor the final registration refusal before applying damage or removing a reinforcement record, including when the wall-clock crosses 22:00 between the initial check and registration. A blast batch preserves refusal results for subsequent targets instead of replaying them as ignored attempts. Read-only core sabotage hints no longer emit the new closing-window chat warning merely from looking at a core. The real Minecraft SavedData and batch replay regression probe is reproducible with `tools/verification/siege-window.gradle`.

## Failed Siege: One Attempt per Opening Session

- **Reattack Waits Until the Next Opening**: A rolling Siege that times out without a fall, or an attacker withdrawing during rolling combat/occupation, prevents the same attacker nation or individual from attacking the same core until the next scheduled opening (currently 19:00 JST). This replaces the one-hour open-time countdown so repeated attempts do not consume an entire short evening of defense. Other attackers and cores remain independent. Initial-lock-only expiry/withdrawal retains its separate retry rule; successful falls retain existing settlement rules.
- **Calendar Deadline and Migration**: The next-opening Unix timestamp is persisted and checked directly, so restart/downtime cannot extend the wait and the lock clears exactly at opening without needing a timer tick. Combat withdrawals no longer also create a separate one-hour retry counter that could spill into the next session. Undated legacy failed-Siege countdowns are cleared once during migration rather than imposing a fresh session-long restriction whose start date cannot be established. The old `failedSiegeCooldownSeconds` setting is retained for config compatibility but no longer controls new failed-Siege restrictions.
- **Compatible Notices**: Refusal messages include the exact next opening with Japanese/English fallback text for v3.7 clients. The required v3.7 prompt/protection packet formats are unchanged. New clients use an optional `3.8-session-siege-v1` prompt to display the session rule; old clients receive the original prompt and a server-rendered explanation that its numeric estimate is no longer the authoritative rule. The restriction works on the server without requiring a client update. The old protection duration field remains a presentation estimate of time left in the current opening, separate from the authoritative calendar deadline.

## Unattributed Action Diagnostics

- **Rejection Logs, Daily Summary and Route Rankings**: Actual unidentified-source refusals now feed the existing authenticated analytics dashboard under “攻撃元不明の操作”, including Japan-calendar daily totals, rankings sorted by refusal count, and recent records with a dimension and representative location. The existing event log/export also exposes `provenance.rejected`. This helps identify broken attribution adapters and repeatedly stopped machines without guessing an attacker.
- **Bounded Collection**: Counts are merged per route/dimension for each wall-clock minute and flushed on graceful shutdown, with one server warning per bucket even if analytics is disabled. Each row's `value` is the refusal count; `COUNT(*)` is only the number of batches. A per-explosion latch prevents repeated event listeners from counting the same explosion again. Repeated machine/fragment attempts remain separate refusals, not estimates of attacks, people or affected blocks. At most 256 route/dimension keys plus an overflow bucket are held. Natural/mob actions and separate intentional bans (CBC terrain conversion and peace-time player shielding) are excluded. Analytics is best-effort through the existing queue: queue-wide drops are displayed; crashes can lose the current minute. See `docs/unattributed-action-analytics.md` for routes and operational limits.

## Death Recovery (YIGD)

- **Replace Corpse with YIGD**: The v3.8 pack adopts YIGD 2.0.13 NeoForge as an MIT-licensed, configurable grave-and-recovery base. Click recovery prioritizes the original equipment/inventory layout. Extra abilities, soulbound, keys, scrolls, remote recovery, teleporting, random enemies, extra death debuffs and random item loss are disabled by the rollout profile. Curios/backpack integration is enabled; final in-game verification is required before rollout. PlayerRevive still handles living downed players, while YIGD handles final death. Both clients and servers need YIGD and Cloth Config; MoveEarth's base protocol remains 3.7. The pack supplies matching v3.8 MoveEarth jars.

- **Graves Follow National Storage Protection**: The grave's death-time player and nation are persisted independently of later membership changes. Graves born outside their home territory (including nation-less deaths) are public immediately. A protected grave placed at a different location outside its home territory permanently becomes public, even if returned home. Initial binding and YIGD relocation hooks record placement; access checks, border changes and reloading the same position do not unlock it. Citizens, allies granted storage access at that location, and attackers with a matching siege-loot grant can recover protected graves; the deceased and operators retain recovery access. Physical range, actual grave ID, living player state and dimension are checked. The YIGD claim event is authoritative, so default timers, keys and lock flags cannot bypass territory rules. No carrying mechanic is added. Existing untracked YIGD graves fail closed to their owner/operators rather than guessing past ownership.

- **Safe Rollout Files**: `deploy/yigd` provides a minimal config, fixed upstream hashes, MIT notice and migration/checklist. The retained `tools/yigd/package_release.py` can generate integration fixtures, but this release supplies only the two custom MoveEarth jars; Modpack merging and third-party mod installation are handled separately. The selected official NeoForge jar incorrectly excludes Minecraft 1.21.1 in its dependency range; the packaged 2.0.13.1-moveearth variant changes only metadata to target `[1.21.1,1.21.2)` and adds the license/change notice. All original game classes and other resources are verified unchanged. There is no automatic conversion of existing Corpse contents: recover them before removing Corpse and Corpse Curios Compat. MoveEarth refuses to start with both Corpse and YIGD, avoiding simultaneous death handlers. No live server or existing world is changed by packaging.

---

# v3.7 — Server-side follow-up (before the v3.8 full release)

The following CBC, physics-density and void-recovery changes belong to the preceding server-only update, not the new v3.8 feature announcement. They require no client update.

## CBC Ammunition

- **Fire Shells from Cannons**: Placed CBC shells can no longer detonate in place, on land or on physics bodies. Wired-fuze redstone activation is disabled, including already installed fuzes, and trying to attach a wired fuze displays a translated warning with fallback text for older clients. The placed-shell timer check is also disabled, so blocking detonation does not leave a timer marking the block entity removed while its block remains. Physics-triggered detonation is blocked by the same entry point, in addition to the server's disabled CBC physics-impact setting. Cannon loading and firing still create ordinary projectile entities, and fired projectiles retain their normal impact/timed-fuze behavior.

- **No Ammunition Chain Explosions**: Explosion callbacks on CBC projectile, powder-charge and big-cartridge blocks no longer spawn secondary projectiles or primed propellant. Explosion damage can still destroy those blocks. This change blocks explosive chain reactions; it does not alter cannon firing failures or unrelated mods' explosives.

## Physics Bodies

- **Local Body Limit**: Simulated assemblers, Sable assembly commands and automatic fragmentation now check the number of loaded physics bodies nearby. The default is 64 bodies within a horizontal radius of 128 blocks, measured from proposed and affected existing world anchors; height does not separate the count. Assemblies that would exceed the limit are refused with an explanation before blocks move. Automatic splits are checked as a complete batch, so several fragments cannot each consume the same free slot. A blocked split keeps its blocks in the original body and retries once per second. Existing bodies can still move into the same area, and third-party mods that create bodies directly are not blocked by these assembly hooks. Settings are under `[bodyDensityLimit]` in `aeronautics.toml`.

- **Excess Debris Cleanup**: Existing overcrowded areas are checked every five seconds. Bodies with no physical vehicle core anywhere in their connected chain are warned for 60 seconds before removal, and only remain eligible while their local count exceeds the limit. A core-connected wheel or turret is kept; an old vehicle or nation tag on a detached fragment does not protect it. Active raid bodies and chains with players onboard or within two blocks of their world bounds are also kept. Protection is checked again immediately before removal. At most eight bodies are removed per sweep, and each removal frees a slot for the following checks, so cleanup stops when the count reaches the limit. A player who arrives later or reconnects receives a fresh warning and a full grace period before any affected body can be removed. Reloaded bodies also start a new grace period. Bodies are not forced to load for cleanup. Cleanup can be disabled, and its grace period and batch size adjusted, in the same config section.

## Void Recovery

- **Stop Repeated Recovery Loops**: The previous failsafe lifted every body that passed below the world floor, including uncrewed fragments with no core. Those fragments could fall again and be lifted every few seconds, repeatedly logging `Recovered ... connected Sable body/bodies`. Recovery now applies only to chains protected by a physical core, an active raid or a nearby/onboard player. Detached, uncrewed debris is left out of recovery; excess debris remains subject to the cleanup rules above.

- **Bounded Rescue Attempts**: A protected craft can be recovered at most once per 60 seconds, with a maximum of three attempts before automatic recovery is suspended. Failed teleport attempts also consume this budget. Attempts and suspension are saved on each body, so unloading or restarting does not reset the limit; unloaded time does not count toward the safe period. Staying safely above the build floor continuously for 30 seconds resets it. Suspension warns players tracking the craft and leaves the craft intact for staff recovery. Recovery and suspension logs include body IDs so repeated incidents can be traced. The cooldown, attempt limit and reset period are configurable under `[s2Territory.sableSafety]` in `s2-territory.toml`. A failed cleanup or recovery scan backs off for a minute instead of repeatedly failing on every check. These changes stop repeated rescue attempts; they do not establish or fix the underlying collision or terrain-loading cause.

---

# v3.7 — Release

**Client update required.** The network protocol is now 3.7, so every player needs the v3.7 client; earlier clients cannot join.

## Economy

- **Nation Tax**: A nation can now take a share of its citizens' Jobs income for its treasury. Fighting nations ran out of money while currency piled up in wallets: one nation spent 96% of what its citizens deposited on upkeep, and nearly all of it came from two players. The rate is set on the treasury screen by anyone with treasury rights, from 0% to 30%; every nation starts at 0%. Raising it is allowed once a day, and lowering it is allowed any time. Every change is announced to the whole nation, in game and on Discord. The tax comes out of the award itself, so a citizen keeps the rest and no currency is created. The hourly and daily Jobs limits still count the whole award. Jobs pay one currency at a time, so the fraction owed is carried per player and paid once it makes a whole currency. The treasury receives the tax every five minutes as a single "Nation Tax (Jobs)" entry, so its history is not one line per mined block. The Jobs bar shows the tax beside what the player kept. Citizens without the rights can see the rate on the same screen.

- **Player Detector Upkeep**: A detector now costs 2 TC per upkeep cycle of 24 hours. Before, it cost 5 TC every 2 hours, which is 60 TC a day: six times what a player can earn from events in a day. Both values are set beside the nation upkeep in `s2-territory.toml`: `detectorGoldCost` and the shared `cycleHours`. The screen shows the server's values, and the screen, the tooltip and the payment messages always agree. The detector screen follows the hub's layout, with owner, running state and name in cards, and a progress bar for the warm-up and the paid time left. A long name no longer runs under the close button, and the duplicate close button at the bottom is gone. A name being typed is no longer wiped when a payment refreshes the screen.

- **Portable Engine Recipe Restored**: Create: Simulated's own crafting recipe for the portable engine is back, and MoveEarth's Mechanical Crafter replacement is removed. The cap on its stress capacity is unchanged.

## Menu

- **New Title Logo**: The title screen, the startup screen and the loading screen show the new MoveEarth logo. Its size is now set in one place, so the next logo only needs the image and that one size changed.

## Airships

- **Balloons Survive a Hole**: One broken envelope block no longer brings a Create Aeronautics balloon down. Aeronautics rebuilt a holed balloon only from its burner at the very bottom, so any hole emptied every connected layer, and the lift was gone within about 20 seconds. A balloon is the air its envelope caps from above, and a hole lets out only the air at and below it. The air above a side hole now stays: a hole near the bottom costs a little lift, and a hole in the top still costs it all. The hot air a balloon can no longer hold now escapes over about 30 seconds instead of 9 (`balloonHoles.leakSeconds` in `aeronautics.toml`), which gives the crew time to land or patch it. Turning a burner down still takes Aeronautics' own 9 seconds. Patching the hole restores the whole balloon as before. A blast that tears out many envelope blocks is now handled in one rebuild instead of one per block. The client is changed as well, so the hot air drawn matches the lift.

## Territory

- **Abandoned Chests**: A chest a nation left outside every nation's land can now be looted. Such chests appear only when land is lost, through a fall, a shrunk capital or a disbanded nation. They used to stay locked for good with their contents, and for everyone once the nation was gone. The owner nation keeps the chest to itself for 4 open hours after the land goes, and is told how many storage blocks it has out there and where one is, in game and on Discord. After that anyone may open the chest and take what is inside. Nothing can be put in, and the chest itself cannot be broken. This covers chests and trapped chests only. Storage on vehicles keeps the vehicle's rules, and a Siege's 30-minute salvage window comes first as before. A chest back inside a nation's land starts the clock over if it is ever lost again.

- **Painting Uploads**: Immersive Paintings is supported. A nation's citizens can upload 3 images per open day (`[s2Territory.paintings] dailyUploads`). The count starts over at the open hour, and deleting a painting does not give an upload back. Players without a nation cannot upload, and operators are not counted. Paintings already uploaded can be hung any time. On a nation's land or vehicle, only that nation and its allies can change what a painting shows. Anyone could swap it for their own image before. Guns no longer break paintings. Neither a TaCZ bullet nor an explosive round's blast does, so a firefight leaves the walls as they were. A bullet still stops at the painting and a rocket still explodes. Other ways of breaking one are unchanged, as for vanilla paintings.

## Mercenaries

- **Dispatch Contracts Usable in Battle**: Hiring another nation's players to fight for you now works the way wars are actually fought. The system existed but was off and had never been used; in the last war a mercenary was hired by role-play instead. It is now on by default. A server that already has `recovery-dispatch.toml` keeps its own settings: set `[dispatch] enabled = true`, `moneyEnabled = true` and `maxOpenMinutes = 240` there.
  - **Flat fee**: A contract can pay a flat fee, alone or on top of the per-minute rate. It is held from the treasury when the contract is funded. It is paid to the provider once the battle has started and ends: the Siege ending, the time running out, or the employer calling it off. It is refunded if the battle never starts, the provider cancels, a hired player leaves the provider nation, or staff end it.
  - **Several players in one contract**: Several players can now be hired in one contract. Click a name in the create dialog to pick or drop them.
  - **Time to get ready**: A contract now has 8 open hours from creation to battle (`reservationOpenMinutes`). Before, it had only its own length, 30 minutes by default, so a contract agreed the day before was always gone.
  - **Fewer steps**: The employer no longer has to approve its own offer.
  - **The target is shown**: The target shows whose capital or outpost it is. The contract's own parties also see its coordinates; before, they saw only an 8-character id.
  - **Everyone is told their turn**: Each side is told in chat when it is their turn: a request has arrived, consent is needed, it is ready to fund. Hired players are told where the battle is when the contract starts. They are also warned that striking before the employer does counts as their own nation's war.
  - **Fixes**:
    - Reopening the screen made every action a silent no-op that still said it was accepted.
    - Ending one contract stripped every other mercenary in the same Siege of their side.
    - An alliance or truce made after funding no longer lets a contract start.
    - A shot still in flight when its contract ended no longer counts for the employer.
    - Contracts that stopped in review had no way out and kept both nations from disbanding. `/dispatchadmin list|retry <id>|close <id>` now lets staff settle them.
    - Every end reason now has a readable text.
## Fixes

- **Split Vehicles Stay Their Owner's**: When Sable split a vehicle apart, only the piece holding the core stayed the nation's. The pieces are cut out one at a time; once the core's piece had gone, every later piece, and the hull itself, belonged to no one. Their chests locked for everyone but operators, as on the airship that split mid-ocean. Every piece of a split now keeps the vehicle and its nation, whatever order Sable cuts them in. A piece without the core is still not protected, as before, but its storage stays usable by its own nation. Its own nation can also give it a new core in its shipyard; no other nation can. Storage moved into a vehicle, split off or set back down now keeps the nation it was placed for. A wreck's storage is also no longer lost to its owner when an enemy breaks the destroyed core.
- **Re-Coring a Fragment**: A new core on a split-off hull used to leave turrets and other joined pieces still carrying the old vehicle's id. Two live ids made the whole craft count as nobody's, so even the new core protected nothing. Those pieces now pass to the new core when they belong to the same nation.
- **Ships Tied Together**: Two vehicles joined by a rope, spring or docking connector both lost all protection while joined. Each now keeps its own.
- **Lost Vehicles**: A vehicle whose physical body Sable removed without breaking its blocks kept its record. This happens when a craft falls out of the world, fails physics recovery, fails to load, or is removed by command. The record went on being billed, and the next craft given the same plot treated one of its blocks as that vehicle's core. Such records are now dropped, and the owner is told the vehicle was lost (in game and on Discord) and to ask staff about its cargo.
- **Automatic Repair of Broken Vehicles**: Vehicles already broken by these faults are repaired as they load. Each piece of a craft gets its owner back. A record pointing at the wrong piece is pointed back at its core. A core block that lost its record gets it back, but only on the craft that shows it was that vehicle's. A ghost record on a reused plot is dropped. A piece that never carried an owner goes to the single nation whose storage is on it. Every five minutes, a craft whose core has been missing for three checks in a row loses its record, and expired salvage rights are cleared. For what this cannot tell, `/vehicleadmin info` shows who owns and protects the craft you look at, `heal` repairs it now, `relink <id>` binds it to a vehicle, and `remove <id>` drops a dead record.
- **Bomb Cover on Vehicles**: Whether a reinforced hull shielded a vehicle's core or armour from a blast was decided by chance. The blast was tested in world space against blocks Sable lists in the craft's own space. It is now tested in the craft's own space, against the craft's own walls. Warnautics bombs also wear a vehicle core down by distance, as they do a territory core, instead of at full strength anywhere in the blast. A bomb nobody answers for no longer damages vehicle cores, as CBC fire already did not. Such a bomb is one from a dispenser or a deployer, or one placed more than a week earlier. These bypassed truces and friendly-fire protection and left a wreck no salvage right was granted on.
- **Mercenaries and Truces**: A hired mercenary's shots now count for the nation that hired them. Before, a truce with that nation did not protect the other side's vehicles from them.
- **Vehicle Salvage**: The owner could cancel the attacker's 30-minute salvage by welding the wreck back after two quiet minutes. Repair of a destroyed core now waits until the salvage window ends. A player without a nation who destroyed a vehicle and then joined its owner or an ally can no longer salvage it. Owners now get a notice when a vehicle is destroyed (in game and on Discord); the hit notice is limited to one every few minutes, so the kill often said nothing.
- **Wreck Upkeep**: A destroyed vehicle is no longer billed. Its owner could neither dismantle it while damaged nor repair it while upkeep was suspended.
- **Smaller Vehicle Fixes**:
  - A copy of a core can no longer take a vehicle's record while the real core is merely out of range.
  - A stray core copy can no longer load a captive into the vehicle.
  - A captive in another dimension is no longer moved by a transport.
  - The newest pre-split cargo record is no longer pushed out by later routine records.

- **Rope Connectors and Bastions**: Rope connectors thrown by hand or shot from a launcher (Create Aeronautics: Throwable Rope Connector) now obey Bastion protection. The mod places the connector without the usual placement check, so one could be thrown into another nation's Bastion, or shot there by a launcher on redstone with no one aboard. A thrown or crewed shot is now held to what that player could place by hand. A shot with no one behind it follows the machine rule: it may not reach into another nation's active Bastion. Its nation is the one that owns the vehicle carrying the launcher, or else the one whose land the launcher stands on. A refused connector comes back as it does when it misses. Connectors on vehicles are not affected, so ships can still be roped in a fight. Server-side only; does nothing without the mod.
- **Siege Discord Alerts**: A Siege now reaches Discord when it starts. Since v3.6 a Siege opens when blocks in enemy territory are broken, and it starts in the five-minute preparation phase. That phase was sent only in game, so a Siege that never went past it sent nothing to Discord. Both nations now get a "Siege準備開始" alert naming the attacker, the defender and the preparation time; "Siege開始" still follows when the Siege moves on to full fighting. The preparation alert is urgent, as the start of a Siege now is: it pings the mention role and is never folded into a digest. The usual mention cooldown still applies, so a "Siege開始" right after it does not ping again. Server-side only.

## Operator Tools

- **Relief Pack (temporary)**: `/compensate <players>` books a fixed relief pack for each named player, online or not, as an event reward to pick up with `/event claim` within seven days. The pack holds a stack each of redstone, gold and copper blocks; 16 of each crop seed (wheat, beetroot, melon, pumpkin, carrot, potato, and Farmer's Delight cabbage, tomato, onion and rice); 128 osmium ingots; 32 electron tubes; and spawn eggs for three donkeys and two villagers. Granting twice gives two packs. Operators only, server-side only.
- **Vehicle Cargo Records**: What every registered vehicle carries is now recorded: the contents of every chest, barrel and other container on every body bound to it, and of Create's item vaults. A record is taken every ten minutes, just before a body splits apart, and when the server stops; an unchanged one is not stored again, and the newest twelve are kept per vehicle in `<world>/moveearth/vehicle_cargo`. When a craft is lost to a Sable fault, as an airship that split mid-ocean and lost its chests, staff no longer have to piece together what was aboard: `/vehicleadmin cargo list [nation]` lists the vehicles with a record, `show <id> [gen]` lists what a record held, and `give <id> [gen]` hands it to you packed in labelled shulker boxes to give back. Nothing is restored on its own, so giving it back stays a staff decision. Server-side only.

# v3.6 — Release

The network protocol moves to `3.6`: the player detector's screen and the PvP deploy screen are new, so v3.6 needs the updated modpack and v3.5 clients are refused at login.

## Interface

- **Nations in the Tab List**: Each name in the tab list now carries its nation's tag, coloured by its relation to you as the nameplates are: aqua for your nation, green for allies, grey for neutral and red for hostile. Players are grouped your nation first, then allies, neutral nations, hostile ones and players with no nation. It is added on your side after the server sends the list, so the TAB plugin's formatting and order are kept: its prefixes stay, and its order still applies within each group. It is off during a PvP match and can be turned off in the HUD settings.
- **Nation Profiles in Diplomacy**: Clicking a nation in the diplomacy page, or a row of the peace page, opens its profile: its leader, its size in citizens, chunks and outposts, its citizens by name, the nations it is allied and hostile with, and the sieges it is attacking or defending, along with its relation to yours and any protection it is under. Whether its citizens are online shows only for your own nation and your allies, so nobody can time a raid for when a rival is asleep. Pending alliance requests, roles, the treasury and the capital's location stay private.
- **PvP Deploy Screen**: Dying in a PvP match, or joining or starting one, now opens a deploy screen in the manner of a Battlefield spawn screen, after the usual killcam. The whole battle area shows as a hologram map, with grid squares, height contours and a scanning sweep. It marks your team's deploy points, your teammates and the way they face, the hill and who holds it, where you fell and where your killer stood. Click a point to deploy there; one with an enemy close by is marked dangerous and cannot be chosen, and if your point comes under threat before you go, you are sent to a safe one instead. Pick your loadout down the side and it applies the moment you deploy, not at the next death. Deploy with the button or Enter; after 15 seconds you are deployed anyway, so nobody hides in the screen. Enemy positions are never sent to it.
- **PvP Small Things**: Each gun keeps the fire mode you set, the hotbar slot in hand carries over, and the deploy point you chose stays chosen, from one life to the next; the kit used to come back on default fire modes every time. The hill's marker is drawn like a destination waypoint, scaled with distance so it reads from anywhere on the map, and fades out while you aim down sights. During a match, Plasmo Voice's icon and volume label are no longer drawn over enemies, where they showed through walls as a marker on them; teammates keep theirs. The PvP screens now fit any window: one too large for the GUI scale is shown at a smaller scale, like the other hub screens. While a PvP event is hosted, the hub's tab strip (N) has a PvP tab.
- **Classic PvP Killcam**: The killcam replay is gone. It moved the camera along the killer's last three seconds through the world as it is now, so the player who died was never in it, everyone else stood where they are now, the view could jump across the map at a respawn, and its overlay outlasted the respawn. In its place is the classic death camera: the view stays where you fell and turns smoothly to follow your killer as they move, closing in a little on a distant one, while they glow through walls. A card names the killer with their weapon, their health and the distance, and a bar runs down to the deploy screen. The server no longer records every player's movement every tick for it.

## Gameplay

- **Clearer Minecart Contraption Rules**: The rules for Create's minecart contraptions are cut down to what they guard against, and their gaps closed. Any citizen may now place a cart assembler on their own nation's land, and anyone on land no nation holds; it used to take territory-management rights, and players with no nation could not use carts at all. A cart takes only blocks on its own land or unheld land, and unloads only there. A cart broken on another nation's land used to build its whole cargo into that land, past every rule; its cargo now drops there as items instead, as if broken by hand. Bearings can no longer go on a cart: what they carry was assembled after every check. Drills and other work heads stop when any part of the contraption is on foreign land, not only its centre. Carts assembled before these rules had no owner and could never be unloaded; they now unload once at any assembler. The storage limit counts Create's item vaults too, not only chests and barrels. Refusals show on the action bar of the players nearby instead of filling chat.
- **No Striking from Behind a Truce**: A nation whose capital fell is shielded by its rebuilding truce, but could still strike out. Now the first strike it makes on another nation's player or vehicle, anywhere, ends its rebuilding truce and its rebuilding protection together, announced to the whole server. Striking back is not a first strike: hitting a nation within 30 seconds of being hit by it is defence, and so is any hit on someone standing on the nation's own land. Allies, the PvP minigame and players with no nation are left out. Waiving the rebuilding protection on the recovery screen, to open Sieges again, now ends the truce on the nation's own land as well; before, a nation could attack while its land stayed shielded.
- **Breaking Enemy Land Opens a Siege**: Breaking an unreinforced block on another nation's land now opens a Siege on the core that holds it, as hitting its reinforcement does. A skirmish that wrecked an outpost's open buildings used to be no war at all, so nothing it won could be claimed. Being only a block, it opens the first phase; the rolling phase still takes damage to reinforcement or the core. Grass, flowers, crops, snow and other blocks that break at a touch do not count. The break passes the same gates as an attack on reinforcement and is refused when one says no: war consent with a nation you are not hostile to, a peace truce, a capital rebuilding, a failed-Siege lockout, your former nation, or your own nation's rebuilding protection. Artillery and explosions on unreinforced blocks still open none.
- **PvP Battle Area**: A PvP map can now have a battle area. Leaving it shows a warning with a five-second countdown, then hurts every second until you return. Maps without an area set by an admin are not enforced.
- **Blaze Burner for PvP Points**: The PvP point exchange now offers a lit Blaze Burner for 150 points, a way to one that does not go through the Nether gate. Points still come only from PvP tasks.
- **Weapon Crate Removed**: The weapon crate is no longer offered for PvP points, and `/pvp crate` is gone. Its guns were too strong to hand out.
- **Nether Gate Shards Go to the Last Attacker**: A cleared gate's Nether shards no longer drop on the generator for whoever picks them up. The player who lands the final blow on the last enemy gets them straight into their inventory, at their feet if it is full, and everyone nearby is told who took them. That player must be of the gate's nation or an ally; if an outsider steals the last kill, the shards go to the nearest citizen by the generator instead. Only with nobody to give them to do they drop on the generator as before. Server-side only.
- **Player Detectors Belong to the Nation**: A detector placed by a nation member now belongs to the nation, not to the player who placed it. Its upkeep comes from the treasury, every citizen online hears its intrusion alerts, and allies count as visitors and are not reported. A player who leaves keeps nothing: the detector stays with the nation and stops warning them. Placing, removing, renaming and restarting one take Bastion access or treasury rights; any citizen can read its screen. The per-owner whitelist and base managers are gone, since citizenship now decides who is family. A player with no nation still owns theirs alone, and it passes to the nation they join. A disbanded nation's detectors stop and can be claimed again. Existing detectors, and those a player brings in on joining a nation, pass to the nation automatically, but run on only until their paid time ends: the treasury pays for them only once someone with the rights restarts them, so a new recruit cannot put costs on it. The player who placed one may still remove it.
- **Hidden Advancements**: A handful of new hidden advancements, light-hearted ones announced in chat when someone earns them. What earns them is left for players to find. Server-side only.
- **Reinforced Doors Lock**: A reinforced door, trapdoor or fence gate that opens by hand in a nation's land now opens only for players who may build there: members with Bastion access and allies given build permission. Territory closure already counted a reinforced door as wall even when open; now it holds like one. The lock goes with the reinforcement, so a broken or switched-off reinforcement, or one disabled by a siege, lets anyone through again. Redstone still opens it: a button left outside works for anyone. Server-side only.

## Operator Tools

- **PvP Map Areas and Deploy Points**: `/pvp admin map wand <id>` hands out an area wand: left-click a block for one corner of the map's battle area and right-click for the other, or use `setbounds1`/`setbounds2`. The area is an area on the map, at any height, so corners clicked on the ground do not leave the spawns above them outside it. Both set, the map's tactical map is scanned a few thousand columns a tick, from the top of the area down, so a roof above it is left out; `/pvp admin map scan <id>` scans again after the arena changes. `/pvp admin map namepoint <id> <name>` names the deploy point you stand on, as the deploy screen shows it. A change that would leave a deploy point or the hill outside the area is refused, and `map list` and `map info` say what is still missing or wrong instead of only "not set up". Maps made before this keep working: their area is derived from their spawns and hill, marked for checking, and scanned at their first match.

# v3.5 — Release

The network protocol moves to `3.5`: v3.5 needs the updated modpack, and v3.3 and v3.4 clients are refused at login. The hub and the recovery screen carry new data, so a mixed server and client could not read each other.

## Interface

- **The Wiki in the Game**: Many players never open the wiki, so it now opens in the game. It has a Wiki tab in the hub tab strip and a key (K by default). Pressing the key in the world opens the wiki, at the held item's page when one explains it. Pressing it over an item in an inventory, or in JEI's list, bookmarks or recipe screens, opens that item's page, and such items say so in their tooltip. The pages are the website's own, fetched from the wiki repository at build time, so the wiki stays the one place they are written. The sidebar keeps the site's order. Links between pages stay in the game, and anything else opens in the browser after the usual confirmation. Tables, notes, block quotes and lists are laid out to fit the screen. The site's voxel diagrams are drawn in the game, including the switch that hides the near wall, and so are its shot-count charts. Mermaid diagrams are bundled as images the site renders for this. Which items a page explains is set in the page's front matter (`items:`). Analytics counts each opening, with how it was opened (hub tab, key, held item or pointed-at item) and the item, and each page shown, as `wiki.opened` and `wiki.page_viewed` events, so its use can be measured. Needs the updated client.
- **Arriving from the Sky**: Joining the server, the view now opens high above where you stand, looking straight down. It drops in three cuts, each with a rush of air and a brief flash, and eases into your own eyes. It takes about four and a half seconds. With Distant Horizons the camera starts far higher, up to 600 blocks, so the distant land is in the shot, and the fog is pushed out while it plays so the ground below stays clear. Only the camera moves: you stand where you logged in, can act at once, and any key or click ends it. The server allows it only when you are not combat-tagged and stand in the wilderness, your own nation's land or an ally's. It is off with reduced motion, and has its own switch under Effects in the MoveEarth settings. Needs the updated client.
- **Recovery Screen Rebuilt**: The recovery and dispatch screen predated the hub tabs and had fallen behind the other screens. It was a fixed 760 by 430 layout, so at GUI scale 3 and above its lower buttons fell off the screen, and it closed to the game rather than back to the hub. It now fits the screen like the hub tabs: it moves to a smaller GUI scale when needed, keeps the hub tab strip, scrolls, and returns to the hub's war section when closed. The recovery tab is laid out in sections:
  - **Status:** the state in words, the support time left in hours and minutes of open time, who took the capital, the rival and a support bar.
  - **Recovery protection:** what it actually does, which is to stop your own nation starting sieges or offensive dispatch. It does not stop others attacking you, and the screen now says so. The settlement truce that does stop them is shown beside it, with its time left.
  - **Objectives:** each one with its share of support, how far along it is (the seal countdown, reinforcement health or block counts as the episode measures them) and how to meet it.
  - **Recovery fund:** the pool, the aid your nation has used and reserved, and a donation amount that now goes down as well as up.
  - **Dispatch contracts:** each one shows the parties, the side, the target, the participants, billing in open time, which approvals and consents are still missing, and why it ended. The buttons are worked out once for both the label and the action sent. A button labelled to end a contract could previously send a funding or subsidy request instead, and buttons for rows scrolled out of view still took clicks. Participants can withdraw consent, and only the employer's side is offered employer approval.
  - **War history:** each entry shows how long ago it happened and which objective it records.
  - **Switched-off features:** when the recovery fund or dispatch is off, the screen says so instead of offering buttons the server refuses, and the contract form keeps to the server's time limit and leaves out pay when paid dispatch is off.

  Results now show green or red, buttons wait for the answer to the last action, and Escape closes an open dialog first. The hub's recovery page lists the truces and protection on your own nation. Needs the updated client.
- **Warehouses on Maps**: Maps and atlases now show every Warehouse you have been near, beside nation territory. A Warehouse in range is drawn in the colour of its force field: red where stepping in calls out the guards, orange while they fight, blue when entering does nothing. Ones you found earlier are drawn as a plain outline where they stood. The server still tells each player only about Warehouses close by, so a map shows only what that player has found. Each client remembers them per server and forgets one that is no longer there when it next comes close. Needs the updated client.
- **Who Cannot Be Attacked, and for How Long**: A nation whose capital had fallen once looked like any other target. Nobody could see the settlement truce that keeps its land from being damaged until they were refused. In the hub, the relations list now marks every nation under that truce, with the time left. The same badge covers nations with outposts held by the truce, and nations whose cores your side failed a siege on and may not attack again yet. The peace and truce page lists all of them alongside the peace truces, together with your own nation's truces and recovery protection. Times are open time. Needs the updated client.

## Gameplay

- **Carried Uranium and Clean Water Actually Switch On**: The v3.4 radiation from carried uranium and washing in clean water never ran on the server. MoveEarth looked for Mekanism's entity radiation capability on Mekanism's API interface, where it does not live, so the lookup failed and both features turned themselves off with a warning in the log. It is now read from Mekanism's own capability list, where it is registered. Server-side only.
- **Structure Storage Filled by Its Template Opens Too**: v3.4 opened the loot chests of structures in the wilderness by the loot table they carry until first opened, but some structures fill their chests and barrels in their template instead, with no loot table: Create: Structures Arise towers with emeralds and diamonds, its underground base with barrels of crops, MVS campsites and pumpkin piles. Those stayed locked with the nation storage message. Storage that stands inside a generated structure is now recognised as well, under the same conditions: outside every nation's territory, recorded as no nation's, and not on a vehicle. It is remembered once opened. Server-side only.
- **`/event` and `/live` Work for Everyone**: Ordinary players could not use `/event`, so could not claim event rewards with `/event claim`, nor `/live`. The server's Bukkit layer gives every command without a stated requirement a `minecraft.command.<name>` permission, and since nobody has that permission it is left to operators. Both now state that every player may use them, as the other player commands already did. The event screen's claim button was not affected. Server-side only.
- **Tutorial: the Wiki and the Atlas**: The first-session tutorial gains two early goals. The first is to open the wiki, with the K key or the hub's Wiki tab, which also says that K over an item opens its page. The second is to keep the starter atlas in the hotbar until it has drawn a map, with a note that maps show nations' territory and Warehouses. A player who said they had not known where a nation's land was had never had a map to look at. Players who finished or skipped the tutorial do not see it again. The wiki goal needs the updated client.
- **Starter Kit Includes an Atlas**: Nation territory is drawn on maps, yet few players had one, and many did not know maps showed it: after a war, the side that started it said it had not known the land was claimed. The starter kit now includes a Map Atlases atlas with 32 blank maps, so it starts mapping from the first step while it sits in the hotbar. Server-side only.
- **Honey and Slime Without a Blaze Burner**: Making honey from sugar and water, and slime balls from dough and honey, needed a heated mixer, and with no Nether a blaze burner is out of reach for most of a season. Slime balls go into the Map Atlases atlas, so the atlas that shows nations' territory on its maps was out of reach with them. Both mixes now need no heat. The amounts are unchanged, so honey glue and super glue still cost the same. Server-side only.
- **How Thick the Capital Wall Is**: The closure check only says whether a wall is whole, so a nation with a single skin of wall around its capital learned that one breach would expose the core only when it happened. After every closure check that finds the capital sealed, the server now counts the layers of wall at the thinnest point: the fewest reinforced barriers anyone must break to get from the outside to the core. It looks out to the edge of the capital's territory, so an outer town wall counts (`capitalWallSearchRange`, 80 blocks at most by default), and 48 blocks above and below; getting past that is going over or under the wall. When that is below the target (2 by default, `capitalWallLayerTarget`, counted up to 4), three warnings follow. The hub home lists it near the top with the weak point's coordinates. Members who manage reinforcement are told once when they log in. Every member online is told at once when a siege breaks a layer. Capitals only; outposts are not counted. The hub warning needs the updated client; the messages are server-side.
- **Settlement Truce Explains Itself**: Shells, bombs, charges and core hits on land held by the settlement truce after a fall did nothing, and said nothing, so attackers took it for a bug. The attacker is now told the land is under the truce and how long is left, at most every few seconds. Server-side only.
- **Local Chat Holds on the Server Too**: On the live server some players' chat arrived from any distance as a plain `<name> message` line, without the distance, nation and role in front, while other players' lines showed them at the same moment. The server's Bukkit layer can deliver chat three ways besides the one local chat applied to: to each player directly once a plugin has looked at a message's recipients, as raw text once a plugin has changed the chat format, and as a disguised line to a player whose view of the sender is hidden. Local chat now applies on every one of these, so whichever way a message travels it is heard only within the radius and shows who sent it from where. The first time a player's chat takes one of these ways, the server log names the way, to show what sent it there. Server-side only.

## Operator Tools

- **Running World-Generation Post-Processing Ahead of Players**: Generation leaves blocks, mostly water at aquifers, carvers and river banks, marked to be updated the first time their chunk runs. Pregeneration only makes chunks, so that work waited for the first player to come near and then landed on the server tick all at once: a profile from the live server showed it taking 28% of the tick while players moved into new ground, with spikes past a second. `/moveearth postprocess start [radiusChunks] [now]` walks the area inside the world border in a spiral and does it beforehand. Each saved chunk is checked on disk first, off the server thread, and only fully generated chunks with work left are loaded; nothing is generated. A ticket brings each one in with its neighbours, the post-processing runs, the water is given three seconds to settle, and the ticket goes. How many chunks are in hand at once follows the server's tick time. Progress is saved, so a restart resumes without skipping chunks. Without `now` it only works while the server is closed. `status` shows the progress and `stop` cancels it. Server-side only.

## Stability and Security Fixes

- **Raid Airships Go When Their Raid Ends**: Raid airships were often left in the sky after their raid. A raid removed its airship once, by id, when it ended, and that missed three ways: running raids were kept only in memory, so a restart left every airship with nothing to remove it; an airship stored away because nobody was near could not be found; and pieces shot off became bodies of their own that nothing tracked. Each raid airship now carries its raid number, saved with it, and pieces that break off are given the same number as they split. Every five seconds the loaded bodies are checked and those of a raid that is not running are removed; one that is not loaded goes as soon as someone comes near. Airships already left over from earlier raids are recognised by their name and cleared the same way. A body a player has made their own vehicle with a vehicle core is kept. Server-side only.
- **One Broken Vehicle No Longer Loses Every Vehicle**: A loaded Sable vehicle lives only in memory: loading takes it out of its save file, and each world save writes it back, all of them in one loop. After the crash below, a half-assembled vehicle with no blocks was left behind, and at shutdown it could not be written. That ended the loop, so every vehicle after it was never written back and the rest of the level's save was abandoned, and on the next start the server's vehicles were gone. Each vehicle is now saved on its own: one that cannot be saved is skipped and logged with its id and name, and every other vehicle and the rest of the save go ahead. Server-side only.
- **Server Crash When a Vehicle Split Off a Single Protected Block**: MoveEarth keeps some blocks where they stand when Sable lifts a body: ore deposits, territory cores, market stations, storage wreckage and other nations' reinforcement. It applied that to every Sable assembly, including a body splitting apart or being assembled from inside another body. When the piece splitting off was a single such block, for example storage wreckage left on a destroyed vehicle, the set Sable was given was empty, and Sable crashed the server moving it. Those rules are about lifting blocks off the land, so they now apply only to assemblies from the world; splits and assemblies inside a body move every block as Sable decides. Should a lift from the world ever be left with nothing to move, every block is lifted instead and the log says so. Server-side only.


# v3.4 — Release

The network protocol stays `3.3`: v3.3 clients can still join a v3.4 server. The server-side changes apply as soon as the server updates; the interface changes marked as needing the updated client arrive with the modpack update.

## Interface

- **Scope Shadow and Lens Fringe**: TaCZ scopes now show a riflescope's shadow: a dark crescent eats the lens edge while the eyepiece is off the eye, as when the gun is still coming up, sways, bobs with walking, recoils or the view turns fast, and holding still clears it. Higher magnification is touchier. The lens edge also gets a slight colour fringe. Both work with or without Scope PIP, and with an Iris shader pack, where the shadow is drawn over the finished picture and cut to the lens so turning shaders on does not remove it. The shadow is the same for everyone and has no setting, since turning it down would only be an edge in a fight; the fringe is cosmetic and can be adjusted under Scope Optics in the MoveEarth settings. Client-side only: it arrives with the next modpack update, and players who have not updated can still join.
- **Scope PiP Lens Redraws Every Frame**: The lens update rate setting is gone and the Scope PiP lens is redrawn every frame. Its default of every second frame left the lens image a frame behind while turning, which is the moment a scope has to be right, and the setting only ever traded that against frame rate while scoped. Client-side only: it arrives with the next modpack update.
- **Hub Tabs**: The nation hub, market, wallet, jobs, stats and events were separate screens, each reached only by its own command or key, so players who did not know `/market` or `/jobs` never found them. Each of these screens now has a row of tabs across the top, like a browser's, to switch straight to any of the others: Nation, Market, Wallet, Jobs, Stats and Events. The hub returns to the page last viewed. A tab asks the server for its screen exactly as its command does, so the server needs no change, and every command and key still works as before. Screens tied to a block or a moment, such as the territory core setup or war consent, are not tabs. These six screens were drawn at a fixed size and ran off the edges at large GUI scales, such as the automatic scale on a 1080p display; when one does not fit, it is now shown at a smaller GUI scale while it is open, and the player's own scale returns when it closes. The next whole scale down is used when it is close enough, such as 3 instead of the automatic 4 at 1080p; where it would shrink far more than needed, such as 2 down to 1 in a small window, the screen is shrunk only as much as it must be. Client-side only: it arrives with the next modpack update.
- **Menu Click and Hover Sounds**: Every button click, in MoveEarth's screens, vanilla's and other mods' alike, now plays a short, solid click in place of vanilla's, and moving the cursor onto a button, slider or tab plays a soft hover sound. MoveEarth's own screens, which drew their buttons themselves and made no sound at all when clicked, now click too, as does dismissing the startup warning or skipping the logo. The hover volume, including off, is under Audio in the MoveEarth settings. Both sounds are CC0 recordings from Freesound.
- **Main Menu Follows the Cursor**: The main menu background now drifts slightly towards the cursor, as the first-start setup screen already did. Reduced motion keeps it still.
- **Temperature Panel Can Be Hidden**: The Cold Sweat temperature panel in the top-left corner had no off switch. A new Temperature panel setting in the HUD section of the MoveEarth settings chooses Always (as before), Only when cold or hot (hidden while comfortable), or Never. Client-side only: it arrives with the next modpack update.
- **Closure Check Shows Every Hole and Why**: When the closure check came out open, it showed a single way out that ran on past the hole through the terrain outside to the edge of the search, marking every dirt and stone block on the way as an unreinforced wall, so the actual hole was hard to pick out. It also could not mark holes made of reinforced stairs, slabs and other partial blocks, or of reinforcements still activating, so it could report zero unreinforced blocks and still fail. A large build often showed "inner space too large" when it simply had a hole, and each hole only showed up after the previous one was fixed. Now, when a requested check comes out open, the server finds up to 16 holes at once: it follows each way out back to the one block in the wall that lets it through, preferring the inner shell of a layered fortress, then checks whether the rest are still needed once those are filled. The overlay marks every hole and draws the way to the nearest one only as far as that hole. Chat lists the holes nearest first, each with its coordinates and the reason with what to do: empty, a block that can be walked through, unreinforced, not a full block, reinforcement still activating (with the seconds left), reinforcement broken or disabled by a Siege, or only one half of a door reinforced. When the enclosure is in fact closed but the room inside is too large, it says so instead. The hole search takes a few seconds on its own small per-tick budget. Server-side only; the overlay labels read "Hole" instead of "Unreinforced" with the next client update.

## Gameplay

- **Structure Loot Opens in the Wilderness**: Storage outside a player's own nation's land cannot be opened, which also locked the loot chests, barrels, dispensers and chest minecarts of structures in the wilderness, from vanilla, MVS and Create: Structures Arise alike. Storage the world generated with a loot table can now be opened by anyone while it stands outside every nation's territory, and it stays open after the first visitor rolls the loot, so whoever comes later can take what is left. Players cannot place storage in the wilderness, so nothing a player built is affected; structure storage inside a nation's land, recorded as a nation's, or riding a vehicle keeps the existing rules. Server-side only.
- **Carried Uranium Is Radioactive**: Mekanism never counted uranium in a player's inventory as a radiation source, so it could be carried around indefinitely without consequence. Uranium in the inventory, including inside carried shulker boxes and bundles, now irradiates its carrier at 2 µSv/h per ingot: blocks count as nine ingots and nuggets as a ninth; ore, raw uranium, dust and yellow cake count as one each. Mekanism's hazmat suit and the MekaSuit block it as they block any radiation, and uranium stored in chests or machines is safe. One stack of ingots carried for about 40 minutes brings on mild radiation sickness, two stacks within about 15 minutes, and a stack of blocks within about 3. The action bar says when the player is being irradiated. The rate is `carriedUraniumDosePerHour` in `serverconfig/moveearth/mekanism.toml`. Server-side only; clients need no update.
- **Washing Off Radiation in Clean Water**: Standing in clean water now washes off about 2% of the player's radiation dose each second, halving it in about 35 seconds, with the dose shown in the action bar. Only water placed from a bucket (by a player or a dispenser) where there was no water before counts as clean, along with water flowing from it or falling from it up to 4 blocks, so a pool or a shower works. Seas, rivers, lakes and any other water generated with the world are contaminated and have no effect; so does water poured into them, and the action bar says so. The rate is `cleanWaterKeptPerSecond` in the same file. Server-side only; clients need no update.

## Operator Tools

- **More Analytics Exports**: The analytics exports covered only per-player totals, TPS, loaded chunks, chunk CPU profiles and game events, while sessions, daily and 5-minute activity, the heatmap, detectors, nation and economy history and collector health were recorded but could not be taken out. Each of these can now be exported as CSV or JSONL with `/analytics export table <name> <format> [window]` or from the dashboard's export panel, with the player's last known name added beside every player UUID. `/analytics export all <format> [window]` and the dashboard's ZIP button bundle every export into one file with a README listing what is inside, `/analytics export events` makes game events exportable from the command as well, and `1d` is now accepted as a window. A file stops at one million rows and says so. Large exports read the database through a separate read-only connection, so they do not hold up recording. Server-side only.

## Stability and Security Fixes

- **Rooftop Check Without Neighbouring Chunks**: The v3.3 check that keeps random spawns off rooftops asked the structure manager about each candidate, which needs the start chunk of every structure referenced there. A spawn search loads only the candidate's own chunk, so a candidate near any unloaded structure start came back unknown, was skipped and dropped from the spawn pool. A spot is now judged by the block underfoot instead: it must be natural ground (dirt, sand, stone, snow, ice, terracotta and the like), which roofs and floors never are. Server-side only; clients need no update.

# v3.3 — Release

The network protocol is now `3.3`: v3.2 and earlier clients are refused at login and must update.

## Interface

- **`/live` Streaming Tag**: The streaming guidelines ask streamers to mark themselves with `/live`, which did not exist. It now toggles a red `[LIVE]` before the player's name in the tab list, above their head and on their local chat lines, so others know what they say may be streamed. It stays on through death and reconnecting, with a reminder at login, until `/live` turns it off. The tab list tag needs no client update; the tag above the head does.
- **Warehouses Show Their Edge**: Stepping into a Warehouse calls out its armed guards, and until now nothing said so: a newcomer wandering in learned it by being shot. Each Warehouse footprint is now drawn as a world-border-style force field that fades in from 32 blocks away: red where stepping in calls out the guards, orange while they fight, and blue during closed hours, loot or cooldown, when entering does nothing. It only marks the line and blocks nothing. Players within 8 blocks of an armed Warehouse see an action-bar warning, and anyone near when the guards are called out gets a title, a sound and a chat line saying what started and that defeating the captain opens the loot. Needs the updated client.
- **Nation Step No Longer Blocks the Tutorial**: The tutorial still introduces joining or founding a nation right after opening the hub, but no longer blocks on it: players in the wilderness or awaiting approval keep seeing the next steps, get one reminder per session, and the nation step comes back last.

## Gameplay

- **Nether Gates and Blaze Rods**: With no Nether, blaze rods came only from rare Warehouse bonuses. A shaft-driven **Gate Generator** (64 SU per RPM, at least 128 RPM, five minutes of charge at 256 RPM) can be placed only in its nation's own territory and stops while that nation is under Siege. Once charged, it opens when a member of the nation comes near: three waves of Nether enemies (wither skeletons, blazes and piglin brutes with double health and 1.5× melee damage) must all be killed within five minutes. Only players can hurt them, so grinders and machines cannot farm the fight, and they drop nothing and cannot set fires or break blocks. Clearing every wave in time drops four **Nether Shards** on the generator; running out of time, a Siege or lost territory closes the gate with no reward. The **Blaze Rod Refiner**, a press driven through the rod that crosses it on a horizontal axis at 64 SU per RPM, turns one stick and one shard into a blaze rod, but only while a fan blowing through lava reaches it and it turns at 48 RPM or more: three minutes at 256 RPM, sixteen at 48 RPM, the same stress × time either way, so more rods need more machines and more power. Placed on a belt or depot it works in line: it takes sticks and shards passing underneath, two of each at a time so a row of refiners over one belt shares them, and puts finished rods back on the belt. Belts running into its sides also deliver sticks and shards, and funnels and chutes work too. A generator's charge is saved as it fills, so a restart or an unloaded chunk no longer loses it, and a wave in which no enemy could be summoned calls the fight off instead of counting as cleared. All values are in `serverconfig/moveearth/nether-gate.toml`. JEI shows where shards come from and how the refiner works, with the server's own numbers and the refiner itself drawn at work in the blaze rod recipe, and three new advancements follow the Warehouse ones: witnessing a gate open, clearing one, and refining a blaze rod.
- **Hinges and Swivel Bearings No Longer Store Force When Blocked**: A driven Absolute Kinematics hinge or Create: Simulated swivel bearing kept turning its target angle while a piston or a wall held the moving part back, so its servo built up as much as 180 degrees of push and released it all at once when the obstruction cleared, flinging whatever was attached. The target now stops advancing once it leads the actual angle by 10 degrees (or two ticks of motion for a fast joint), and a sequenced turn still completes its full angle once freed. A joint holding still under load keeps its full strength. `jointWindupLimit` in `serverconfig/moveearth/aeronautics.toml` sets the margin or turns it off. Server-side only.
- **Sentry Turrets Toned Down**: Create: Sentry Mechanical Arm turrets can no longer aim more than 20 degrees below horizontal, so a turret on a wall leaves the ground at the wall's foot unguarded (about 22 blocks out for a muzzle 8 blocks up) and turns to the next target instead of locking onto one it cannot reach. They only take semi-automatic guns firing one non-explosive round of at most 10 damage, such as the Glock 17 or P320, and with no attachment that changes its hits such as an ammo mod; mounting anything else is refused with a message, and a turret already holding one does not fire. Turrets ignore players downed by PlayerRevive and cannot hurt them, so a downed player is left to be revived or finished by a person. Turrets draw 16 SU per RPM instead of 3. Both placed turrets and turrets riding a contraption follow these limits. All three values are in `serverconfig/moveearth/sentry.toml`.
- **Time Stands Still While Closed**: On the dedicated server, the day/night and weather cycles now stop at 23:00 and resume at 19:00, so in-game days pass only during opening hours. Seasons from Ecliptic Seasons, which count those days, advance six times more slowly as a result: a real day used to pass 72 in-game days, 60 of them while nobody could be online, and now passes 12. Cycle progression is paused without modifying operator gamerules, so world-save order and restarts cannot capture the temporary pause as a permanent setting. Legacy freeze records restore their saved gamerules once during migration. `freezeWorldWhileClosed` in `serverconfig/moveearth/schedule.toml` turns it off. Server-side only; clients need no update.
- **Market Open at Launch**: Market trading and Market Stations are now enabled by default; operators can pause trading with `disabled = true` in the server market config.
- **Kick Binding Kept**: A removed player still joins another nation at once, but can no longer found one for 4 open hours. The binding is kept across later memberships, so founding and instantly disbanding a nation, or being kicked again elsewhere, no longer clears it. Only members of lower authority can be kicked; the owner can kick anyone else.
- **Alliance Notice and Disbanding**: The declaring nation loses every permission the other nation had granted it as soon as it gives notice to end an alliance, and a nation cannot disband while it has an alliance (including one under notice) or a peace truce.
- **Withdrawal Triggers the Siege Lockout**: Withdrawing during a rolling Siege or after a fall now locks the attacker out of that core's territory for 1 open hour, like a Siege that ran out. Refused mining now names the actual reason.
- **Earning Input and Transfer Cap**: Taking a crafting, furnace or gun smith table result now counts as input, so long crafting sessions keep earning; breaking blocks and attacking do not. The new-account daily transfer cap now also covers market purchases and buy-order escrow.
- **Copper Welder**: The reinforcement welder now takes a copper ingot instead of redstone dust (2 iron ingots, a copper ingot, 2 sticks), so reinforcing does not wait on mining down to the redstone layer; copper is already at hand from the andesite alloy step.
- **Siege Fall Attribution**: A defender can no longer surrender to an individual (unaffiliated) attacker while a nation's Siege is active on the same core, and a finishing blow by an individual is credited to that nation Siege. Other Sieges on a fallen core are held instead of deleted and resume if that fall is withdrawn or settled by peace, so an alt can no longer reset a falling capital.
- **Offline Defense Decided per Rolling Siege**: Whether damage is reduced for absent defenders is now decided when a new rolling Siege starts on a core, not by the first attempt of the night, so an early poke while defenders are online no longer removes the reduction from a later Siege.
- **No Friendly Artillery on Own Defences**: Members of the owning nation and its allies no longer damage that nation's reinforcement with CBC shells or explosions, matching the existing mining rule.
- **Intrusion Notice Totals**: Territory intrusion notices now also send the remaining count every few minutes instead of waiting for the next break.
- **High-Explosive Blast Radius**: The protected blast radius for HE damage to reinforcement defaults to 4 blocks instead of 8, so shooting the ground in front of a wall no longer beats a direct hit. Existing configs keep their value.
- **Vehicle Identity Across Turrets**: A re-placed vehicle core rebinds every connected body, and ids of removed cores are ignored, so turreted vehicles no longer silently lose armour protection after their core is replaced.
- **Vehicle Core Dismantling**: Owners can dismantle a vehicle core only with the reinforcement permission, out of combat and at full health; while the destroying side holds salvage rights, nobody else can break the wrecked core.
- **Protected Blocks Stay in the World**: Sable assembly leaves territory cores, market stations, storage wreckage, other nations' active reinforcement and live foreign vehicle cores behind.
- **Outpost Configuration Limit**: The one open hour an outpost may stay in configuration now carries over when it is broken and re-placed on overlapping land, so outposts can no longer reserve land indefinitely.
- **Market Hardening**: Claims, wreckage recovery and event claims save the goods record before items are handed over, so a crash can no longer duplicate them. All market actions are rate-limited per player. Market default documentation now matches the code: trading is enabled unless `disabled = true` is set.
- **Event Ranking Consistency**: The event HUD, screen and `/event top` rank only players eligible for rewards, and players without a nation are told once per event. Old event rewards are pruned after 7 days.
- **Confirm Before Starting a War**: A nation member's first hit on the reinforcement or core of a nation that their own nation has not declared hostile, and is not already at war with, no longer starts a nation Siege on its own. The hit is held back and a chat line with a link asks the attacker to confirm; the screen never opens by itself, so a stray splash in the middle of a fight does not take the controls. It names the nation and says that a war is announced server-wide, that members of both nations can be taken prisoner and that a failed Siege locks the attacking nation out of that core. Confirming allows attacks on that nation for 10 minutes, until logout, or until the player changes nation. Declaring hostility first skips the prompt; the target declaring hostility on its own does not, so a nation cannot drag another into a war by declaring on it and baiting a stray hit. Players without a nation are never asked, merely looking at a core never asks, and unmanned fire (cannons, bombs) against such a nation needs declared hostility.
- **Cannon Fire Has an Owner**: Create Big Cannons never recorded who fired a shell, so cannon fire ignored peace truces, never started a Siege and could hit the firing nation's own defences. Each shot is now credited to the player controlling the cannon; otherwise to whoever placed the cannon mount, while they are still in the nation they placed it for and the gun stands on that nation's or an ally's vehicle or land, or in the wilderness (so a placer who defects does not turn the guns they set up against their old nation); otherwise to the nation owning the vehicle or land the mount stands on. Shrapnel, grapeshot, fluid and flak fragments and mortar stones inherit it, and CBC Modern Warfare cannons are covered too. Fire that cannot be credited to anyone leaves reinforcement, territory cores and vehicles untouched.
- **Vehicles Protected Like Territory**: Peace truces now cover a nation's vehicles everywhere, and a fallen nation's rebuilding truce covers them while they stand inside its own territory, so a fallen nation cannot raid in a tank nothing can damage. A vehicle parked inside its own nation's territory gets the same offline defense as the land around it, and its nation is told (in game and on Discord, at most every 5 minutes per vehicle and attacker) when it is shot at. Allies can no longer wear down a vehicle core, Warnautics bombs no longer damage their own side's or allies' reinforcement, and allies never receive salvage rights.
- **Disbanding Locks Out Only the Owner**: When an owner disbands a nation, only the owner waits 4 open hours before joining or founding again; members may join another nation or found their own at once, and members who were offline are told at their next login.
- **New-Account Limit Counts Active Play**: The daily transfer limit for new accounts now ends after 4 hours of active play (view turned or crafting within the last 5 minutes) instead of 8 hours of world play time, so on a new season's world veterans are not held back for two nights and idle accounts never qualify. Refusals show the active time still needed. The setting is `newAccountActiveHours` in `economy-guard.toml`.
- **Market Shows Your Own Orders**: The market screen sent only the 50 cheapest sell and 50 highest buy orders server-wide, so once enough cheaper listings existed a player's own orders vanished and could not be cancelled until they expired. Your own orders are now always listed first, other offers are chosen per item so one item cannot crowd out the rest, and search runs on the server (including Japanese item names).

## Stability and Security Fixes

- **Warehouse Zones Only Nearby, Terrain and Token Files Fail Safe**: Players receive only the Warehouses within 256 blocks rather than every site and its raid state. A per-world terrain folder that cannot be read now stops the server instead of quietly using the shared tiles, which would generate a different world. The `.bak` copies FML makes of the Discord config are kept owner-only like the file itself. Random spawning no longer reads chunks from disk to check for buildings, and stale Sable move records are cleared every tick.
- **Prison Intakes Cannot Be Moved Away From Their Prisoners**: Pushing a prison intake one block with a piston, carrying it on a Create contraption or Sable vehicle, or drilling it out released every prisoner held there, with no Siege and no break. Pistons, Create contraptions and Sable assembly now leave it in place, drills and saws cannot break it, and a move that somehow got through no longer releases anyone.
- **Vehicle Cores Keep Their Record When Carried**: A vehicle core carried and set down by a Create bearing, gantry or similar machine kept its record at the old spot, so it stopped taking damage as a core and one explosion could remove it as an ordinary block. A core loaded somewhere new now moves its record with it.
- **Sable Void Rescue Cannot Stop the Server**: The rescue for bodies that fall through the world runs exactly when Sable is misbehaving, and an error during it used to propagate into the server tick. A failed rescue is now logged once and skipped, and the check runs four times a second instead of every tick.
- **Lighter Downed-Weapon Check**: The every-tick check that takes a TaCZ gun out of a downed or captive player's hand now looks at the held item first and only then asks PlayerRevive and the prisoner records.
- **Cores Past Their Reservation Hour Can Still Be Sealed**: A newly placed core holds its land for one hour of open time while it is configuring. Once that hour ran out the core stayed configuring but nothing around it could be reinforced any more, so it could never be sealed and activated, and the welder only said the spot was outside the nation's territory. A lapsed reservation now still lets its nation reinforce any of its chunks no other nation has claimed since; the land stays open for others to take. It does not reach into the outer ring of the nation's own established cores, so it cannot undo upkeep shrinkage, and registering vehicles and counting recovery walls still need established land. The core screen and the welder show the minutes left on the reservation, and say when it has lapsed or when another nation has taken the spot.
- **Analytics Dashboard Escapes Player Names**: Two player tables put the last known name into the page unescaped, so a crafted name could run script in an administrator's browser and read the dashboard token. Every name is now escaped like the rest of the dashboard.
- **Discord Invite Asks for the Right Permissions**: The bot's invite link asked for webhook management and activities instead of viewing channels, embedding links, reading history and mentioning roles, so a bot added through it could not see private channels and its notices failed there. The permission set is now built from named bits and pinned by a test. The "no mention" button also requires Discord's Manage Server permission, like the other setup buttons.
- **Discord Token File Is Owner-Only**: `config/moveearth/server/discord.toml`, which holds the bot token, is set to be readable by the server's own user only each time it loads, as the operations guide states.
- **Smaller Robustness Fixes**: `/pvp admin map vote` works from the console and command blocks. A TaCZ error while checking a scope now turns Scope PiP off for the session instead of crashing the frame. An analytics batch that fails part-way is rolled back instead of half-saved. An empty per-world terrain folder no longer hides tiles in the shared one. The prisoner screen packet refuses out-of-range row counts. The everyday build now also checks the server JAR carries the terrain noise settings.
- **Over-Limit Vehicles Stop Instead of Spinning**: A vehicle with more track loops or wheels than the per-vehicle limit had only the loops past the limit switched off, which could leave one side driving and the other dead, so the tank turned on the spot without end. Now all of a vehicle's tracks stop together while it is over the limit, and the player whose wheel pushed it over is told the vehicle's count and the limit in chat (when no single placement did, such as on assembly or reload, everyone who placed its wheels is told); removing loops brings it back. The goggle readout says the whole vehicle is stopped.
- **Tracks Sync and Stacked Loops**: Loops at different mounting heights connect independently. Wheel movement packets are limited to two per second, telemetry-only changes to one per second, with staggered slots and immediate topology/status updates. Compression interpolates between updates. Small stress fluctuations are quantized and filtered; ongoing Create stress-network updates are limited to four per second while driver starts and stops remain immediate.
- **Event Reward Ranking**: HUD, event screens, commands and settlement now share the nation-membership and 100-point reward threshold. Players below the threshold see their own score and the points still required instead of a prize rank they cannot claim.
- **Machines Are Not Players**: Damage dealt through fake players, as Create deployers and turret mods such as Create: Sentry Mechanical Arm do, no longer counts as a player attack. Such machines cannot clear a Nether gate or a Warehouse raid, combat-tag anyone, keep a Siege clock running, damage cores as a player, or earn kill, Jobs or PvP credit.
- **Tutorial Steps Logged When Done**: The analytics event log recorded a tutorial step when the goal list moved past it, so the nation step, which a player in the wilderness passes over, was counted as reached before they had any nation. Each step is now logged once, when it is actually done; the nation step when the player joins or founds one.
- **Market Hand-Offs Really Saved First**: Collecting market goods, wreckage or event rewards wrote the ledger before the items were handed over, but NeoForge only queued that write, so a crash right after a collection could still restore the claim and hand the goods out twice. Orders, claims, wreckage and event rewards now live in their own small file, written to disk (temporary file, then an atomic move) before anything is handed over; if the write fails, the collection is undone, the player is told and nothing moves.
- **Deployers Cannot Siege**: Create deployers and other machines acting as fake players can no longer wear down reinforcement, register a Siege as an individual attacker, break vehicle cores or keep a Siege clock running by breaking blocks.
- **Hostile Server Packets**: PvP team, loadout, map vote, killcam and map packets now reject impossible list sizes instead of letting a modified server exhaust a client's memory.
- **Missing Labels**: The vehicle core screen names the grace and weakened upkeep states, and war history names vehicle losses, storage wrecks, prisoner transports and rescues, and wreckage recovery, instead of showing raw keys.
- **Vehicle Assembly Keeps Reinforcement**: Disassembling a vehicle with the Physics Assembler, a swivel bearing or merging glue left its reinforcement and core record at the old position, losing the armour and orphaning the core. Reinforcement, pending repairs and the core record now move with the blocks in every assembly, disassembly and merge. Assembling a reinforced hull without a core keeps the reinforcement, inactive until a core is placed. Assemblies with two cores, or that would tear the assembling nation's own protected blocks off the hull, are refused with a reason, and blocks left behind for other nations are counted in a message to nearby players.
- **No Random Spawns on Rooftops**: Random spawn landed on the highest solid block, which on a tall structure such as a ruined skyscraper is its roof, leaving the player no way down but the fall. Spots standing on or inside any generated structure, Warehouses included, are now skipped, so players arrive on open ground.
- **Random Spawn Never Times Out Next to an Enemy**: When a random-spawn search ran out of time (20 seconds searching, or 30 seconds waiting for a chunk-load slot), it settled on an already loaded spot without checking where other players were, so a player could appear in front of a hostile one. The fallback now drops the rule about staying away from the player's previous spawn and halves the player distance: every spot must still be at least 192 blocks from any player outside their nation and its allies, measured where they stand at that moment. If none qualifies, the search retries after 10 seconds (twice) before the player keeps the normal spawn point, and players waiting for a respawn location take no damage.

## Performance

- **Cheap Crash-Safe Collections**: Collecting market goods, wreckage or event rewards no longer re-saves the whole economy ledger (up to 10,000 transactions) on the server thread and waits for every other pending world write, which let one player stall the server by clicking Collect. Only the small goods file is written; the ledger keeps the normal autosave. Account and treasury history comes from a per-account index of the last 100 entries instead of scanning the whole journal, and the market screen, event HUD and reward counters no longer walk every order or player.
- **Packet Rate Limits**: Every MoveEarth client-to-server packet now passes a per-player rate limit on the network thread, so a flood never reaches the server's task queue. Screen refreshes fold into the latest request, buttons pressed too fast show "too fast", and Discord unlink attempts are limited separately so they cannot flood the shared audit log. Applying to a nation has a 15-second cooldown after applying or withdrawing. Operators may additionally set `rate-limit` in `server.properties` (300–500 recommended; below 200 risks kicking normal players).
- **Recovery Dispatch Without Coordinates**: The dispatch screen listed every territory core on the server with its exact coordinates to any player. It now shows the nation, core type and a short id only, and its snapshot is built at most four times a second per player.
- **PvP Join and Leave**: Joining a running match saved every piece of world data on the server thread. Only the PvP session file is written now, synchronously and before any inventory is replaced, and a failed write cancels the join or start instead of risking the stash. Joining and leaving need 5 seconds between them. Entry state, HUD, zone and map-vote updates are sent when they change instead of every tick or vote.
- **Reinforcement Data**: Reinforcement saves in a packed per-chunk format, several times smaller and faster to autosave; older files still load. Blocks counting down their 30-second activation are no longer re-sent and re-saved every second, scans are re-sent only when something changed, and the client rebuilds only chunks whose reinforcement changed, spread over frames instead of in one hitch. Fixed: an ally's reinforcement view lost the blocks of allied territory on every update.
- **Explosions and Shells**: Vehicle and warehouse lookups are indexed by position instead of scanning every vehicle or site per affected block, CBC impacts away from any reinforcement or core return early, and each explosion records one siege attempt per core instead of one per block. CBC impacts now pick the nearest actual projectile, so a nearby cannon mount can no longer be mistaken for the shell. The per-block "Siege attempt" log is folded into one line per attacker and core.
- **Loot Automation Checks**: Hoppers, funnels and chutes next to storage checked every fall and loot grant on every tick, copying the lists each time. Grants are indexed by chunk and the result is reused within a tick, so the cost no longer grows over the season.
- **Rest, Gas Masks, Spawning and Visibility**: The campfire search for rest healing runs at most once a second per player instead of every tick. Gas mask filters are written to the item every 5 seconds and on unequip, death or logout instead of every tick (which re-sent the equipment to everyone nearby), and the oxygen HUD updates only on change. Random spawning searches up to six locations at once in round-robin order and falls back to an already loaded location after 20 seconds of searching, or 30 seconds waiting for a chunk-load slot, so a crowd joining at opening no longer waits at world spawn. Entity occlusion is recomputed at most every 5 ticks per player with a bounded search.
- **Nameplates and Prisoner Status**: Nation nameplates are re-sent only when membership, names or relations change, and only the changes. The prisoner HUD state is sent once to players who are not involved instead of every second.
- **Client Rendering**: The reinforcement overlay culls by chunk before any other work, draws without per-face allocations and caps the pre-OpenGL 4.5 fallback at the nearest 4,096 faces; on OpenGL 4.5 a late GPU fence reuses the previous buffer instead of flickering. Scope glints skip players who are not aiming, territory map frames cache their geometry and labels, the Scope PiP lens defaults to every second frame (existing settings are kept), anti-aliasing and PiP read GL state from the cache instead of stalling on queries, and Discord Rich Presence talks to Discord off the render thread.
- **Track Physics Load**: A vehicle runs at most 4 track loops with 40 wheels in total (`maxLoopsPerVehicle`, `maxWheelsPerVehicle` in `tracks.toml`); further loops stay in place but inactive, and goggles say why. Parked, undriven vehicles reuse their last ground contacts and re-probe once a second, when they move, or when a block under them changes. Interior wheels probe the ground with a single centre line, roughly halving ray casts, with the same total support and drive force. Each loop sends one combined update from its head wheel, parked loops refresh every 30 seconds instead of every wheel every 5, placing or removing a track rebuilds only the affected row instead of the whole dimension, and the client caches each belt's outline and simplifies distant belts.
- **Nether Gate Limits**: A nation can run one gate battle at a time and the server four, and a gate will not open within 96 blocks of a running battle; a charged gate waits and tells nearby members why. A battle with nobody within 32 blocks for 30 seconds closes with no reward. The limits are in the `[limits]` section of `nether-gate.toml`.

# v3.2 — Season 2 Release Candidate

The network protocol is now `3.2`: v3.1 and earlier clients are refused at login and must update.

## Interface

- **First-Session Guidance**: The tutorial asks players to join or found a nation second, right after opening the hub, since Jobs and event rewards require one. The rest step now completes at full health. Players entering Y0 and below without a gas mask get a clear chat warning, bedless respawns explain how a bed sets the respawn point, chat that reached nobody explains the 100-block range and `/msg`, and every login states the 19:00-23:00 opening hours. The spawn message no longer says "respawned" on a first join.
- **Siege Rules Explained Where They Apply**: Defenders now get their own initial-lock warning naming the core that was hit, instead of the attacker's "enemy territory" wording, and when a core falls its defenders are told how to retake it (radius and hold time). The hub shows offline defense as reduced damage rather than "×3". The welder panel now says whether a spot is outside your territory or your role lacks the reinforcement permission, instead of one message for both. New tips explain the 45-minute siege timer hold and the counteroffensive, and the diplomacy tip no longer claims that marking a nation hostile changes attack rules: it colors nameplates and territory displays and lets Warnautics charges stick to its walls, while alliances and peace truces are what block attacks. The Siege guide's truce, grace and recovery periods now match the defaults (4, 4 and 28/56 open hours), and its combat-logout section matches the implementation: an instant death, with a custody body only for escorted players.
- **First-Session Tutorial**: New players see their current goal under the balance as a left-aligned block against the right edge, without a background: progress, the goal with its item icon, one line on how, and always `/tutorial skip`. Twelve steps run from opening the nation hub and checking the region, through the first Create machines and founding or joining a nation, to reinforcing (or, for members without the permission, crafting the welder) and the first brass ingot. Steps already done are passed over, there are no rewards, and `/tutorial restart` brings it back. The water wheel step accepts windmills and hand cranks too.
- **Industry and Wiki Tips**: Six new periodic tips cover the early industry path: water wheels (natural rivers and the shared 32-block budget), steam engines (blaze burners from Warehouse raids, load-based fuel shown on goggles), campfire brass, the CEE converter as the entry to electricity, and what the Metallurgic Infuser takes. A wiki tip opens the [MoveEarth guide](https://rusklabo.github.io/moveearth-web/guide/start/) from chat. The link is `wikiUrl` in `serverconfig/moveearth/tips.toml`; emptying it removes the wiki tip. It never appears on the loading screen, where links cannot be clicked. Reaching an industry milestone now shows the tip for the next step straight away: andesite alloy leads to water wheels, the water wheel to brass, iron sheets to steam engines, brass to electricity and the converter to the Metallurgic Infuser. A new Age of Brass advancement fills the gap before the Mekanism parts, and the industry advancement descriptions now hint at the next step.
- **Experimental Anti-Aliasing and Upscaling**: Added a default-off client option on its own Sodium video settings page: SMAA 1x at native resolution, or SMAA with AMD FidelityFX Super Resolution 1.0, which renders only the world at 77/67/59/50% resolution and upscales it with EASU and RCAS sharpening while hands and HUD stay at display resolution. Both use the official reference shaders (SMAA and FSR 1.0, MIT). The passes work on a single frame, with no history, jitter or motion vectors, so moving Sable bodies, entities and particles cannot ghost. Iris shader packs, Oculus, Distant Horizons, Accelerated Rendering, Fabulous graphics and post effects pause it. This replaces the unreleased temporal (TAA/TAAU) experiment and its motion diagnostics, which were removed.
- **Found or Join at First Start**: The first-join screen now opens on two goals instead of a nation list. Found a Nation starts in the wilderness and lists the three steps to a capital; Join a Nation shows how many nations take applications, or invites the player to be the first founder when there are none. A player waiting for approval can now start in the wilderness without withdrawing the application. Nationless players can also apply from the nation hub while playing; approval then adds them to the nation where they stand instead of teleporting them, and only a player still waiting at first join is moved to the nation.
- **Client Settings Screen**: The mod list's Config button opens a MoveEarth settings screen built with YetAnotherConfigLib, falling back to NeoForge's screen without YACL. Scope PiP gains lens resolution, smooth or sharp lens filtering, and a lens update rate (every frame, or every 2nd or 3rd frame for lighter rendering at the cost of lag while turning), alongside its existing switches. Players can also hide the balance and event HUDs, soften or turn off the heavy-hit shield flash, calm the VHS death screen, reduce motion, and set announcer and server-notice volume separately from the master slider. Every change applies without a restart.
- **Disabled Items Hidden from JEI**: Items the server disables no longer clutter JEI's ingredient list: restricted Mekanism machines, gear and modules, refined obsidian gear, paxels, the Ender Chest, and the clumps, shards, crystals and dirty dust of Mekanism's removed ore multiplication chains. Their recipes were already absent; the list now follows the same restriction policies the server enforces.
- **Legacy Technology Cleanup**: Removed the superseded technology-tree backend, guide screen, payloads, definitions, translations, gameplay hooks, and old-save migration. MoveEarth's vanilla advancements and their existing progress remain in place; founding a nation does not require completing the old guide.
- **Hub Home Reorganization**: The nation hub home now shows a one-line summary (online members, territory, cores, upkeep with its next due time, treasury) and an action list of up to three items the viewer can act on, each opening the right page: sieges in progress, incoming peace proposals, overdue upkeep, pending join applications, an unset vault, and Discord notification setup or delivery problems. The quick buttons that duplicated the Domestic tabs are gone, the hub refreshes itself every ten seconds instead of offering a Refresh button, and Leave Nation moved from the header to a small button on the home page so the most destructive action is no longer the most prominent.
- **Discord Notification Setup Rework**: Notifications are now one click from every hub page through a header button, and the hub home page flags nations whose Discord notifications are not set up or are failing for members who can fix them. Unlinked nations open on a guided three-step setup with an in-game bot invite link, `/moveearth setup`, and code entry; personal verification is marked optional because nation linking already verifies the linker. Each category now has direct in-game, Discord (immediate/digest/off), and urgent-mention choices instead of a click cycle, the coordinate option explains who can see coordinates, and the mention role is shown. The status page's problem button now opens delivery history instead of sending a test notification, failure reasons are translated instead of shown as raw codes, and setup text wraps at narrow widths. The redundant Domestic → Notifications page was removed.
- **Sabotage Crosshair Prompt**: Aiming at a territory core now shows a vanilla-styled prompt under the crosshair with the player's own sneak/use keys: plant or defuse actions, missing TNT count, distance and availability hints, planting/defusing progress bars, and the detonation countdown. Defenders are warned while an enemy plants and are told to switch to a welder when a charge is armed. Ownership and eligibility are resolved on the server, and the per-tick action-bar defuse message is replaced by the prompt.
- **Welder Panel in Foreign Territory**: The welder's reinforcement panel no longer reports enemy or unclaimed blocks as "unreinforced, can be built with offhand material"; it now shows that reinforcement is unavailable there, and it steps aside while the sabotage prompt is shown.
- **Vanilla MoveEarth Advancements**: Replaced the custom guide GUI, tracking HUD, JEI screen bridge, item tooltips, and guide network synchronization with a 46-entry vanilla advancement tree opened through the standard `L` screen. The tree covers nation entry, agriculture, Create-to-Mekanism industry, engineering, Siege roles, vehicles, prisoners, Warehouse PvE, and market trading. MoveEarth-only actions award criteria only after server-authoritative success; existing schema-3 guide accomplishments migrate once per player while the old data remains read-only for the transition release.
- **Local Nation Chat**: Replaced the Localized Chat dependency with signed, server-routed proximity chat. Messages reach players within 100 blocks in the same dimension and show the recipient's block distance, the sender's nation and role, and MoveEarth-style colors. The console records the sender and the players who heard each message; the radius is server-configurable.
- **Market, Balance, and Waypoints**: Added MoveEarth-styled `/market` and `/balance` screens for orders, claims, account history, and player payments. Trade destinations can be marked with shared world-space waypoints and distance labels; the compact balance HUD shows Trade Credits (TC). Market trading remains disabled by default pending live logistics and crash-recovery verification.
- **Regional Resource View**: The nation hub now shows the region underfoot, its resources and neighboring regions, including for players without a nation. Resource names are localized and missing materials are called out rather than hidden.
- **Warehouse Reward Preview**: JEI shows the Warehouse's guaranteed and possible rewards, including the sniper crafting component and Nether-sourced materials, with the in-game reward table as the source of truth.
- **Disconnect-Safe Loading Screens**: Custom loading presentation now ends immediately when a connection closes, preserves the vanilla disconnect reason and error screen, and includes a terrain-receive fallback for disconnects during the level hand-off. Generic screens from other mods are no longer mistaken for loading screens.
- **Season 2 Analytics**: The operators' analytics now follow Season 2. A game event log records first-join choices and join applications, nations founded, joined, left and dissolved, tutorial steps, skips and completion, siege starts, core falls, counteroffensives and settlements, prisoners taken and freed, combat-logout deaths, every Trade Credit movement with its reason, market trades, upkeep payments and failures, Warehouse captain kills and vehicle registrations. Events are kept 365 days (schema version 7) and export as CSV or JSONL. A once-a-minute snapshot of every nation (members, online, treasury, controlled chunks, cores, vehicles, upkeep state) and of the money supply feeds the dashboard, and every tenth one is stored for trend charts. The dashboard gains Nations, Wars, Economy, Onboarding and Event Log tabs, a 24-hour window, and a tab bar that scrolls instead of wrapping. Activity and heatmap cells are now grouped by the nation whose territory they fall in, with own, allied, foreign and wilderness standings, replacing the Season 1 detector-whitelist groups; the heatmap's standing filter, which listed values that were never recorded, now matches them.
- **Analytics Performance Diagnostics**: Persisted the Web API token across restarts and now distinguish missing from stale credentials. The dashboard records one-minute TPS/MSPT samples and lightweight entity/block-entity chunk load estimates, with time-series graphs, hot-chunk rankings, dimension filters, and CSV/JSONL exports. Repeated TPS/MSPT degradation now starts a bounded 10-second sampled profiler for the estimated top chunks, separating entity, block-entity, and scheduled-tick CPU time while avoiding timing and coordinate work outside sampled ticks; operators can also start, inspect, stop, and export profiles manually.
- **Nation Hub Action Layout**: Split the overview actions into two responsive rows so recovery dispatch and vault configuration no longer overlap, including at compact GUI widths.
- **Startup Safety and First-Run Setup**: Added a silent photosensitivity/audio notice, a skippable MoveEarth logo ident, and a first-run custom setup for narrator, subtitles, master/music/effect volume, and reduced UI motion. The vanilla narrator-only onboarding is replaced without skipping later startup checks, and the title menu now enters with subtle logo, panel, and button-highlight motion.
- **Expanded Guide Canvas**: Removed the chapter sidebar so the node canvas can use the full left side of the guide. Added a framed canvas, stronger node cards, wider spacing, and shorter edge-to-edge dependency lines for clearer progression at a glance.
- **Unified Loading Screens**: Server connection, world data and resource preparation, level reception, chunk generation, and world saving now use the main menu's starfield and meteor presentation. A compact translucent bottom HUD combines rotating gameplay tips, live status, a progress bar, and the connection cancel action while leaving room for a larger central logo.
- **Roomier Main Menu**: Increased outer, panel, control, and changelog spacing at normal resolutions. The navigation panel now fits its contents and floats vertically beside the changelog instead of stretching across all available height.

## Gameplay

- **Capital Regrowth Lock**: A fallen capital can shrink but not enlarge its radius while its nation is under the settlement truce or its recovery episode is active, so the radius lost in a fall cannot be restored immediately. Completing recovery lifts the lock.
- **No Insider Chipping**: Members of the owning nation and its allies can no longer damage reinforcement by mining; they are pointed to the welder's strip function instead. This closed a way to weaken a nation's defences with no Siege and no alert.
- **Kicks No Longer Lock Out**: A removed player may join or found another nation at once. For 4 open hours they still cannot attack nations their former nation has peace or an alliance with. Leaving voluntarily or through disbandment keeps the full lockout.
- **Ally Permissions**: Allies no longer build, use storage or reinforce in another nation's territory by default. The host nation grants Build, Storage and Reinforce separately, to a whole allied nation or to individual members, from the ally card on the hub's Relations page (`MANAGE_DIPLOMACY`). Allies without Build can neither place nor break blocks there. The ally still needs the matching permission in their own nation.
- **Alliance Termination Notice**: Ending an alliance now gives 2 hours of open-time notice; the alliance, its Siege protection and granted permissions stay in effect until then, and the declaring nation may withdraw it. Hostility cannot be declared against a current ally.
- **Membership Cooldown**: Players who leave, are removed from, or lose their nation to disbandment cannot join or found a nation for 4 hours of open time. During it they count as members of their former nation for peace truces and alliances, closing the leave-and-attack route around a ceasefire.
- **Failed Siege Lockout**: When a rolling Siege runs out without the core falling, the attacker cannot damage that core's territory for 1 hour of open time (`failedSiegeCooldownSeconds`).
- **Capital Fall**: A fallen capital now loses 2 radius per fall (radius 4 to 2, 81 to 25 chunks) instead of shrinking straight to its center chunk.
- **Territory Intrusion Alerts**: Foreign players breaking unreinforced blocks in controlled territory now notify the owning nation in game and through its Discord settings, at most once per breaker every 5 minutes with the count since.
- **Protected Captives**: Escorted and imprisoned players no longer take damage, except from `/kill` and the void.
- **Warehouse Fight Zone**: Warehouse raiders only take damage from attackers within 24 blocks of the building, inside their own firing range; ownerless shells, explosions and projectiles are refused. The captain can no longer be killed from beyond the leash range.
- **Harvest Festival Ties**: Equal scores now rank by who reached them first instead of by account ID.
- **Earning Requires a Nation and Input**: Jobs XP and income, Harvest Festival points and Resource Event points now require nation membership and a player who has turned their view within the last 5 minutes. Being pushed by water, pistons or contraptions does not count, so idle mob farms and autoclickers no longer earn; the reason is shown on the action bar at most every 3 minutes. Festival rewards and ranks are settled only among players who belong to a nation. Accounts with under 8 hours of play time may send at most 20 TC per day, player payments and treasury deposits combined. All three values are in `economy-guard.toml`.
- **Steam Pirate Raid Airship**: Rebuilt the enemy airship with a curved wooden hull, raised stern cabin, bowsprit, black banded balloon, skull-like pennant, copper engine pods, smokestacks and outward-facing broadside weapons. Six buoyancy cores and two reward barrels remain; assembly clearance now follows the actual blueprint bounds and respects build height and world borders.
- **Vehicle Armor Weight**: Reinforcement adds material-dependent mass to Sable bodies, including center of mass and rotational inertia. Hinged/swivel sub-levels count their own armor; damaged or constructing armor retains its weight until removed. Cached physics totals are independent of the overlay entry limit and are reconstructed on load without accumulating extra mass.
- **19:00–23:00 JST Opening Hours**: Shortened the dedicated-server play window to 19:00 through 22:59 JST. Closing notices now run at 22:30, 22:50, 22:55, and 22:59, followed by disconnect at 23:00. PvP opening-day resets, analytics day boundaries, and all server-open-time Siege, recovery, healing, and captivity clocks use the same 19:00 boundary.
- **Trade Credit Economy and Jobs**: Replaced Lightman's Currency and Jobs PT/shop with a persistent MoveEarth ledger. Verified Jobs actions earn capped TC while retaining XP, levels, and rankings; nation upkeep, treasury operations, detector fees, recovery, dispatch, and voting rewards use the same accounts. `/balance` exposes transaction history and payments, and nation dissolution handles the remaining treasury balance.
- **Local Market and Freight**: Nation Market Stations support escrow-backed sell and buy orders: buyers collect purchases at the seller's station, while sellers deliver goods to the buyer's station. Orders support partial fills, cancellation, expiry, and owner-specific claims; station destruction transfers stored goods into rights-checked wreckage and refunds unfilled buy escrow. Physical delivery makes transport useful without a separate shipping contract; the market is off by default until live verification.
- **Harvest Events**: Added timed harvest events with an event screen and HUD, connecting crop collection and agriculture advancements to the shared event schedule.
- **Regional Resource Distribution**: Precomputed terrain regions now distribute exclusive ore and oil deposits by region, with small trace amounts outside their main areas. The worldgen gate respects dimension and region size and leaves ore in place when Create contraptions assemble.
- **Curated Mekanism Progression**: Reworked Mekanism and Generators recipes into a Create steam → electrical power → Mekanism machinery → nuclear chain. Universal cables remain available, while disallowed shortcuts and laser equipment are blocked from crafting, placement, and use. The Energized Smelter and every tier of Smelting Factory are available, crafted tier by tier (tier installers stay blocked), and the Enrichment Chamber's ore tier is allowed (3 raw ore to 4 dust); purification, injection and dissolution ore chains remain removed. Fluids are moved with Create pipes and pumps: Mekanism mechanical pipes, thermodynamic conductors and the diversion and restrictive transporters are removed alongside logistical transporters, while pressurized tubes remain for chemicals such as fissile fuel, nuclear waste and reactor steam, which have no fluid form. The basic Solar Generator is available as a mid-game electric source (about 50 J/t, daylight only, fed to Create Electro Energetics through a Converter set to any voltage); advanced solar, wind, heat, bio and gas-burning generators remain blocked. For Mekanism Tools, bronze, steel and osmium gear fill the diamond-to-MekaSuit gap left by the missing netherite, while refined obsidian armor, tools and shield are blocked because they out-armor the MekaSuit. Paxels of every material are removed as well: an all-in-one tool undercuts the separate pickaxe, axe and shovel the pack expects, and at sword speed with axe damage even an iron paxel out-damaged a diamond sword.
- **Create Stand-ins for the Mekanism Crusher**: With the Crusher blocked, biofuel and fluorite dust had no source, which left HDPE, the Solar Neutron Activator and therefore polonium, the ultimate universal cable, induction cells and providers and the MekaSuit uncraftable. Create millstones now mill leaves, saplings, seeds, potatoes, carrots, fruit, baked goods, kelp, hay, rotten flesh and other plant matter into biofuel at Mekanism's rates, skipping every input Create or another pack mod already processes, and crushing wheels turn fluorite gems into fluorite dust.
- **MekaSuit**: The MekaSuit is available from launch as upper-tier gear. With no Nether there is no netherite armor, so each piece is now built on a Mechanical Crafter from Meka Armor Material, a new item made in a Pressurized Reaction Chamber from refined obsidian, polonium and water over eight hours (48 minutes with eight speed upgrades): one for the helmet and boots, two for the leggings and three for the chestplate, which also takes a netherite ingot from PvP rewards. The suit keeps netherite-level armor, but its energy absorption now covers only vanilla explosions and player melee at 50% and falls at 50% through the boots; magic and poison still need the Inhalation Purification Unit, and bullets, cannon fire, mobs, fire and every other damage type are left to the armor. Instead, a full suit carries a heavy-hit shield against snipers: a TaCZ bullet dealing 16 or more damage before armor loses 12, twice, before the shield needs 20 seconds without a stopped hit to recharge, costing suit energy each time and flashing the screen green. Gravitational modulation, elytra, hydraulic propulsion, locomotive boosting and vision enhancement modules remain blocked, as does the Meka-Tool. All values are set in the Mekanism server config.
- **Territorial Radiation Rules**: Mekanism radiation now follows territory. Sources outside every nation's territory halve in about 2.3 minutes and sources within 48 blocks of any territory core in about 69 seconds, instead of Mekanism's 23 minutes, so neither open ground nor a core can be held with lasting contamination; elsewhere in territory Mekanism's rate is kept. Exposure from a source under different control than where it is measured — another nation's territory, or wilderness against territory — is cut to a quarter, so contamination does not spill far across a border in either direction. Player doses decay as before, and all values are set in the new Mekanism server config.
- **Generated Warehouse Raids**: Added world-generated Warehouse sites with protected build areas, raiders, a boss encounter, a server-wide alert at half boss HP, cooldown-based resets, and shared claimable rewards. Clears provide precision firing assemblies for sniper crafting plus a bonus Nether resource or Blaze Burner; JEI lists the obtainable rewards.
- **Freight-Only Minecart Contraptions**: Create minecart contraptions remain usable for transport but cannot be turned into unrestricted mobile machinery or bypass protected-area rules through their actors.
- **Visible Scope Glint**: Scoped rifles reveal a glint to other players when their configured gun-pack conditions are met, with in-game feedback explaining when the glint does not appear.
- **CBC Early-Game Balance**: Eased cast-iron cannon and autocannon component recipes, adjusted cannon material limits, and set configurable autocannon rate and reinforcement-damage rules so early vehicle defense remains viable without making rapid fire erase fortifications.
- **Renewable Slime and Honey**: Added Create processing routes from sugar so these construction materials no longer depend entirely on finding natural sources.
- **Siege Clock and Drill Safeguards**: Siege timing now depends on qualifying combat or engineering activity rather than attackers merely standing inside a territory. Create drills cannot remove reinforced walls that the Siege system is protecting.
- **Combat Logout and Captivity Safety**: Tightened combat-log and prisoner transitions to prevent duplicate bodies or stuck combat timers, and clarified capture, escort, and release feedback. Prisoner actions and other client packets now have stricter server-side bounds and state checks.
- **TPA Removal**: Removed the legacy teleport-request system and its detector-based teleport permissions.
- **Reinforced Wrench Protection**: Create's wrench and other tools in the common wrench tag can no longer rotate, pick up, or reconfigure reinforced blocks. The server-side guard covers both territory reinforcement and Sable vehicle armor, including reinforcement that is curing, damaged, or temporarily disabled.
- **Owned Reinforcement Removal**: Sneak-use the welding tool to remove reinforcement from a 1x1, 3x3, or 5x5 area without mining the underlying blocks. Only authorized members can strip their own territory or vehicle armor; removal consumes tool durability, returns no material, and preserves combat repair delays.
- **Hydraulic Power Balance**: Create water wheels now provide 75% base capacity. Source quality applies at half penalty strength, leaving standalone wheels at roughly 51–75% rather than multiplying weak sources down twice. Player-made or vanilla flow has 50% quality, generated MoveEarth rivers scale from 35% to full quality, and nearby active wheels share a configurable 32-block budget after six small-wheel equivalents. Large wheels consume four equivalents, unloaded chunks are never forced, and all values are exposed through a dedicated server config.
- **Portable Engine Balance**: Create: Simulated portable engines are capped at 32 stress capacity per RPM, producing at most 1,024 SU on ordinary fuel and 2,048 SU while superheated. The cap covers every dyed variant, preserves lower operator-configured values, and can be disabled or adjusted in the existing Aeronautics server config. The original inexpensive crafting recipe is replaced with a 3x3 Mechanical Crafter assembly using precision mechanisms, a flywheel, brass casings, the engine assembly, sturdy sheets, and a blast furnace.
- **Steam Engine Fuel Balance**: Blaze burners under a Create steam boiler now burn fuel in proportion to how much of their engines' stress capacity is actually used, instead of at a constant rate. An idle boiler burns at 20% of Create's rate and a fully loaded or overstressed network at 250%, scaling linearly in between, so large steam plants pay for the power they deliver while compact diesel generators keep a place as predictable mid-sized power. The boiler's goggle readout shows its fuel use as coal per minute alongside the burn rate against Create's normal one. Burners heating basins, whistle-only boilers and creative burners are unaffected, and all values are exposed through the Create industry server config.
- **Bronze and Steel Cannons Without Boring**: Bronze and steel cannon parts now cast already bored, as cast iron parts already did, so the cannon drill is no longer needed; autocannon breeches, recoil springs and the steel screw breech still come out incomplete for their usual finishing step. Steel barrels and chambers are still assembled from their layers with the cannon builder and built-up heating, so bronze becomes the practical mid-game cannon while steel keeps its assembly step.
- **Diesel Engines Without the Nether**: The Diesel Engine and Large Diesel Engine can now also be crafted with polished deepslate slabs in place of polished blackstone slabs, which this world has no Nether to supply. Together with campfire brass and Create Diesel Generators' heat-free biodiesel chain (pressed seeds, basin fermenting and mixing), compact diesel power is reachable early; the original recipes still work.
- **Glass Insulation for Create Electro Energetics**: Connectors, insulators, variacs, potentiometers, current transformers and miniature circuit breakers can now also be made with glass wherever they used terracotta. Terracotta took clay the early game could only get by chance from washing sand or from deep dripstone, and connectors sit in almost every electrical part; the terracotta recipes still work.
- **No Electric Boilers**: CEE resistive heaters no longer heat Create steam boilers. A heater reached a full boiler level on about 7.5 kW while the engine it drove returned about 16.4 kW, so a boiler could power its own heaters indefinitely without fuel, and it sidestepped the blaze burner scarcity that keeps steam power in check. Heaters still heat basins. The excluded blocks are the `moveearth_addtional:not_boiler_heaters` block tag.
- **Campfire Brass**: A basin standing on a lit campfire now counts as heated for brass, so brass is reachable before a blaze burner or electric heater; the brass ingot's tooltip says so. Every other heated recipe, including cast iron, steel and cannon melting, as well as superheated recipes and steam boilers, still needs a real heat source. The qualifying outputs are the `moveearth_addtional:campfire_alloys` item tag.
- **Fan Ore Processing Balance**: Create fans now take eight times longer to blast or wash ores, raw ores, crushed raw ores and dusts, so a lava fan line no longer outpaces a fully upgraded electric smelting factory at no running cost. Washing is covered as well as blasting, since washed crushed ore yields nuggets without smelting, and every other fan recipe keeps Create's speed. The multiplier is set in the Create industry server config, which also holds the steam fuel settings.
- **Industrial TaCZ Workbenches**: The gun, ammunition, and attachment workbenches now require appropriate Create components as permanent factory investments. The gun table uses a precision mechanism and brass casing, the ammunition table consumes a mechanical press and copper sheets, and the attachment table uses an electron tube and precision mechanism; individual weapon and ammunition recipes remain unchanged for this first integration step.
- **Counter-Capture Eligibility**: Only able regular defenders can advance or hold counter-capture progress. Defending mercenaries alone no longer freeze the gauge; downed and captive players are excluded from both sides of presence checks.
- **Recovery Wall Quality**: New Siege records persist the opening wall-health target and block count. Recovery scores actual HP within the same block limit, preventing cheap block spam or late-war destruction from reducing the requirement. Existing recovery episodes retain their legacy count-based targets.
- **Transport Landing and Cargo Access**: Removed Bastion dismount cancellation and forced-return triggers, clearing legacy pending returns on login. Building and pearl restrictions remain. Members can access and place storage on their own connected Sable vehicle outside home territory.
- **Siege Loot Rights**: Added server-open-time loot windows: no enemy access before fall stage 2, outer-area access for the regular attacker during stages 2–3, and a configurable 30-minute post-settlement window. Core-center storage is excluded before settlement and the defender's vault is always excluded. Solo attacks remain personal; third parties and mercenaries receive no ownership rights. Peace, withdrawal and successful counteroffensives revoke the matching entitlement.
- **Storage Wreckage**: Exploded tagged containers now move their contents into restart-safe, non-automatable wreckage instead of scattering or deleting items. Recovery rechecks ownership and Siege rights on every action; repeat explosions, hoppers, Create arms, funnels and chutes cannot bypass the boundary. Unsupported mod inventories are preserved and logged instead of being destroyed unsafely.
- **Vehicle Loss and Prisoner Transport**: Vehicle HP transitions to zero now create one public war-history record and a time-limited cargo entitlement for the attributed attacker. Escorting players can load one captive into an active owned vehicle with restraints and sneak-use on its core; the existing three-open-hour deadline is unchanged, bindings survive restart, and vehicle destruction rescues the captive.

- **Vehicle Core Repairs**: Sneak-right-click your vehicle core with a welder and offhand iron to repair it. Core or reinforced-body hits impose a persistent 120-second emergency window (5 HP every five seconds, capped at 50%); otherwise repairs restore 30 HP every two seconds. Successful repairs consume one iron ingot and one tool durability. Vehicle-wide deadlines survive movement, assembly and restart, and multiple repairers share the same cooldown. Zero-HP cores can recover only after the quiet period. Values are server-configurable; heavy-cannon deployment timers are not implemented.

- **Breach and Engineering Combat**: Added an exposed-core sabotage interaction using a welder and four offhand TNT: interruptible 20-second planting, a 40-second audible fuse, nearby bossbar warnings, and a five-second friendly defuse. Successful sabotage deals 20% maximum core HP before normal defense scaling. Attempts cancel on shutdown, disconnection or invalid combat conditions; consumed materials are not refunded. Heavy CBC point hits gain a configurable territory-core multiplier without increasing entity or vehicle-core damage. Damaged reinforcement now retains a persistent repair cooldown across block replacement and Sable assembly; damage during construction stops automatic HP restoration. See `archive/plans/mobile_artillery_plan.md` for controls and remaining deployment work.

- **Connected River Geometry**: New terrain tiles preserve downstream channel connectivity and export spatially indexed river segments, avoiding narrow diagonal gaps from interpolated distance fields. River water levels are constrained downstream and channel beds use the same water datum; regenerated tiles and a new test world are required to assess in-game aquifer and terrain-noise behavior.
- **Precomputed Terrain and Larger Trees**: Server terrain can now be generated from offline plate, erosion, and climate tiles while retaining vanilla caves and surface behavior; without tile data it falls back to vanilla terrain. Forests and plains gain broad procedural trees without adding client-side blocks.
- **Prison Intake Territory Diagnostics**: Prison intakes now validate against the viewer's nation before an escort starts and switch to the recorded holding nation during an escort, preventing valid home-territory intakes from being reported as outside active territory.
- **Sable Void Recovery**: A configurable server-side guard lifts an entire connected hinge/swivel vehicle chain back above loaded terrain if a collision failure sends it below the world floor, keeping the bodies together and clearing their velocity.
- **Worldgen-Safe Random Spawning**: Wilderness and nation onboarding now prefer a persistent pool of safe positions observed in loaded chunks and asynchronously verify that any sampled fallback is already stored at full status before loading it. Login no longer generates arbitrary unknown chunks or repeatedly restarts an active search, preventing expensive Terrano-style terrain generation from stalling the server; an exhausted or timed-out search falls back cleanly to the normal spawn with a retry cooldown. Operators can pre-map cached safe positions with `/spawnpool`, with generated-chunk-only scanning by default and an explicit, player-free world-generation mode.

- **Post-War Recovery**: Capital defeat now opens a persistent recovery episode measured in server-opening time. The nation hub shows resealing, restored reinforcement, upkeep, support eligibility, rebuilding-protection waiver, optional rival designation, and bounded public or nation-only war history.
- **Recovery Fund**: Added a server-controlled recovery fund with admin allocation, treasury donations, objective-gated and cooldown-limited aid, upkeep subsidies, dispatch subsidies, global/nation/episode caps, reserved-balance accounting, and conservative review handling for interrupted external transactions. Fund and money movement remain disabled by default until configured.
- **Dispatch Contracts**: Nations can prepare offensive or defensive mercenary contracts through a custom GUI with bilateral approval, participant consent, optional subsidy review, pre-funded maximum cost, server-open-time billing, battlefield and activity checks, cancellation, expiry, and settlement. Dispatch remains disabled by default for staged rollout.
- **Scoped Combat Affiliation**: Active mercenaries receive contract-scoped combat allegiance and a dispatch nameplate marker only for the bound Siege. CBC projectiles, Warnautics bombs and C4, generic delayed explosions, prisoners, and combat-log flows preserve launch/capture-time Siege and contract attribution; unrelated targets never inherit employer rights.
- **Mercenary Siege Rules**: Attacking mercenaries can contest counteroffensives. Defending mercenaries cannot advance or preserve capture progress without an able regular defender. Contracts never grant storage, treasury, building, diplomacy, or territorial ownership rights.
- **Recovery and Dispatch Records**: Siege starts, core falls, counteroffensive victories, peace, recovery milestones, rivals, and contract lifecycle changes are retained in a privacy-filtered history and use the existing embed-first Discord notification path without publishing treasury or live-location details.

- **Dedicated-Server Vehicle Assembly**: Moved the assembly snapshot out of the reserved mixin package and use public accessors from transformed Sable code, fixing an IllegalClassLoadError when assembling swivel-bearing vehicles.

- **Mobile Welding Overlay Fix**: Nearby vehicle armor now synchronizes for players standing outside the craft. Moving armor faces and selection outlines render in local coordinates to avoid precision loss at remote Sable plots, and progress labels follow the interpolated world position.

- **Sable Vehicle Cores and Mobile Reinforcement**: Added nation-owned vehicle cores with configurable core health and recurring nation upkeep. Reinforcement metadata now follows Sable assembly into moving plots, uses Sable-aware reach and damage checks, and recognizes hinge/swivel-connected body chains as one vehicle while detached coreless fragments lose protection. A dedicated vehicle console reports HP, upkeep, connected bodies, and armor count; direct CBC and Warnautics core hits now damage vehicle-core HP without allowing blast-radius damage through intact armor.
- **Vehicle-Core Placement Coordinates**: Placing a core directly on an assembled Sable craft now validates the craft's physical world position instead of its remote plot coordinates, then immediately binds that body to the new vehicle identity.
- **Ender Chests Disabled**: Ender Chests can no longer be opened, placed, used, or crafted. Existing blocks and inventory items are preserved so administrators can remove them safely.
- **Territory-Gated Storage**: Tagged persistent storage, including vanilla containers, storage minecarts and chest boats, can only be placed or used inside the owning nation's effective territory or its initial configuring reservation. Operators retain an emergency bypass, existing contents are never deleted, and modded storage can be extended through data tags.
- **Capital-First Nation Creation**: The custom nation screen now includes an in-world capital selector with a green 3×3-chunk reservation preview. The server validates support, range, overlap, and moving sub-levels, then creates the nation, configuring capital core, and reserved territory as one rollback-safe operation.

## Stability and Security Fixes

- **Second Vehicle Core Hijacked a Craft**: Placing a vehicle core on a craft that already had one rebound the whole craft to the new core, which let a boarder take over an enemy vehicle, strip its reinforcement or restore its core to full HP. A craft whose connected bodies already carry a live core now refuses another; a core whose record is gone can still be replaced.
- **Configuring Capitals Held Land for Free**: A core left in configuring paid no upkeep and could not be besieged, yet blocked other nations' claims for as long as its owner never validated it. A configuring reservation now lapses after one hour of open time: it stops blocking others and loses its reinforcement and storage rights, and a core whose area was claimed meanwhile cannot activate on top of that claim.
- **Radius Save Dropped Protection**: Saving a territory core's radius, even unchanged, put it back into configuring, dropping reinforcement protection and taking it out of siege. The same radius now changes nothing, and a new radius keeps the core's state while the closure recheck decides whether it still seals.
- **Drills Broke Cores**: Create drills and saws could break territory and vehicle cores, bypassing core HP and the siege rules. Machines no longer break either, and contraptions cannot move territory cores.
- **Offline Defense Carried Past Closing Time**: Whether a rolling siege withholds offline defense was fixed when the siege began, so a siege started just before closing hit absent defenders at full damage the next day. It is now decided at the first attack of each open day; defenders logging off mid-fight still gain nothing that day.
- **Market Pickup Outside Territory**: Goods bought or returned at a Market Station can be collected there even after the nation loses that land to upkeep arrears; losing the land now only stops new trade.
- **Moving a Market Station**: A nation's territory managers can take down their station even while other nations' purchases await pickup, which could otherwise pin it in place for good. Its orders are cancelled and what it held becomes a local wreck that each owner collects. Any other removal, such as a command or another mod, now also leaves such a wreck instead of orphaning the goods, and Create contraptions can no longer move stations or wrecks.
- **PvP Inventory Safe Across Crashes**: A match now writes the stashed inventories to disk before replacing anyone's items, and keeps each stash until the player's own file has been saved with the restored inventory, so a crash on either side of a match can neither lose the original inventory nor restore it twice.
- **Market Refresh Spam**: Browse-only market refreshes are folded into at most one snapshot per half second per player, keeping the latest selection; trading actions are unaffected.
- **Pay Now Charged a Cycle per Press**: Paying upkeep early charged a full cycle each time and restarted the cycle from that moment, losing the time already paid for. Pay Now now charges only when upkeep is due or overdue; before that the server declines with a notice and the treasury button is shown disabled.
- **First Login in Closed Hours Skipped Onboarding**: A first join outside opening hours was disconnected before the spawn flow could save its mark, and the saved player file then made the next login look like a returning player, skipping nation selection and the random spawn. The closed-hours check now runs last, and a first join it turns away is kept pending so the next login starts the flow.
- **Create and Sable Version Caps**: The mod now requires Create 6.0.x and Sable 2.0.x, so a mid-season minor update of either cannot load against it untested.
- **Map Mods Declared Incompatible**: MoveEarth now refuses to load beside Xaero's Minimap (including the Fair-Play edition) and World Map, JourneyMap, VoxelMap, FTB Chunks, Antique Atlas, Immersive Minimaps, Oaks Minimap and Project Minimap HUD. Map Atlases, which the pack provides, stays the one map. The declaration lives in the client's copy of the jar, so it stops accidental installs rather than a determined player.
- **Rotation Advancement Fired on Any Block**: The water wheel advancement used `placed_block`'s old `block` field, which 1.21 ignores, so placing any block completed it. It now checks the placed block, and water wheels, large water wheels, windmill bearings and hand cranks all count.
- **Config Files Grouped by Owner**: MoveEarth's config files now live in three folders: `config/moveearth/client/` for each player's settings, `config/moveearth/server/` for dedicated-server operation including the Discord bot token and analytics credentials, and `serverconfig/moveearth/` in each world for rules and balance (pack defaults in `defaultconfigs/moveearth/`). A modpack can leave `config/moveearth/` out entirely. Files under the old `moveearth_addtional-*.toml` and `moveearth_analytics.properties` names are moved into place on startup, before they are read; a file already at the new path is never overwritten.
- **Chunk Loading from Packets**: The territory preview no longer looks up a client-chosen core position before checking reach, and nation founding no longer traces sight lines to out-of-reach sites. Either could make the server load or generate arbitrary chunks on its main thread from a modified client.
- **Role Permission Escalation**: Role managers can only grant, revoke, or hand out permissions they hold themselves, and can no longer reassign their own role. Previously a member with only role management could give themselves treasury access.
- **Storage of Disbanded Nations**: Disbanding clears the nation's storage ownership, and ownership left by a nation that no longer exists (including on wreckage) no longer locks storage for everyone.
- **Loot Windows and Automation**: Hoppers, funnels, chutes, and mechanical arms are held only while a loot window is actually open, instead of forever after any fall. The newest fall of an area now decides loot access, so a second siege of the same place grants its attacker their window. Inside a nation's land or a siege boundary, machines may only take items from storage owned by the nation whose land they stand on, which stops extraction from across a border and by an occupier under the defender's remaining chests.
- **Machine Breaking**: Drills and saws can no longer break Market Stations or storage wreckage, or nation storage inside a nation's land or a siege boundary. Market Stations and wreckage are also immune to the Wither.
- **Saved Data Resilience**: A single malformed record in the territory, siege, peace, Bastion, notification, or warehouse data is now skipped instead of making the whole file fail to load and be replaced with empty data.
- **Core Ownership After Unloaded Settlement**: Territory cores resynchronize their owner from saved data when their chunk loads, so a fall settled while the core was unloaded no longer leaves the old owner able to manage or break it.
- **Membership During Sieges**: Kicking a member is now subject to the same siege lock as leaving, and managers can no longer kick themselves.
- **Loot Window Integrity**: A defender can no longer move its vault chunk while an attacker's loot window is open. Enemy storage opened under loot rights is re-checked at the storage itself, so it closes when the window ends and works for nation-less individual attackers.
- **Discord Test Notifications**: Test notifications are limited to one pending test per nation and one every 30 seconds, so they cannot crowd other nations' alerts out of the shared delivery queue.
- **Request Throttling**: Client-requested reinforcement scans run at most every 10 ticks per player (later requests are deferred, not dropped), and pending core validation requests are capped per player and per core.
- **Visibility and Chunk Cache**: The entity visibility cache is refreshed after explosions, pistons, fluids, and other non-player block changes, and no longer grows with entries for unloaded chunks. The delayed chunk cache's extra distance is capped at 3, beyond which clients discarded chunks the server believed were sent. The entity visibility hook now wraps rather than redirects its vanilla call, so it cannot collide with another mod's redirect at startup.

# v3.1 — Test Play Release

This release establishes the Season 2 feature set as the v3.1 test-play baseline. Live testing will focus on gameplay balance, performance, compatibility, and operational reliability; the resulting fixes and refinements will target completion in v3.2.

## Test Play Fixes

- **Nuclear Industry Recipe Costs**: Chemical infusers, dissolution chambers and isotopic centrifuges now require 5×5 mechanical crafting with additional Create precision parts and CEE electrical components. Fission fuel and control-rod assemblies each consume two steel blocks; control rods also require three precision mechanisms. Entry-level Mekanism machines and fuel operating costs are unchanged.

- **PvP Admission Follow-up**: Already-isolated participants can change their next-respawn loadout while spectating between lives. After map voting, offline and ineligible entrants are removed, teams are rebalanced, and a match starts only with participants on both teams.

- **Scheduled Disconnect and PvP Admission Safety**: Scheduled server-close disconnects no longer trigger combat-logout death. PvP registration alone no longer exempts players from combat tags; registration, late entry and match start reject dead, downed, spectating, combat-tagged or restrained players. Queued players whose state changes during voting are removed before isolation.
- **Rewards During PvP**: Physical event rewards cannot be claimed during an isolated match. Physical vote rewards are retained in the existing pending-reward ledger for `/event claim` after the match instead of being inserted into disposable match inventory; currency rewards remain available immediately.

- **Reliable Starter Supplies**: Automatic starter supplies no longer depend on the retired CIB GunPack. Eligible players receive the kit on login, the rifle uses TaCZ's built-in Kar98 data, and armor and food are still granted if the weapon data is unavailable.
- **Configuring-Core Reinforcement**: A newly placed core's reserved area now permits its nation to create the reinforcement required for initial activation. Active-core outer reservations remain unavailable when upkeep shrinkage removes control.
- **CBC Mortar Consistency**: Source-less CBC custom explosions are now classified from their explosion type. Mortar block transformations are rolled back while reinforcement durability remains, and placing a block into a cleared position removes any stale reinforcement record.
- **Limited Rest Healing**: Beds and lit normal campfires now restore health through one persistent 20 HP allowance per 30 server-open minutes. Beds recover faster after a short settling delay, campfires provide slower stationary field recovery, and combat, movement, downed state, escort, or imprisonment interrupts recovery.

## Season 2 Nations and Unified Interface

- **Server-Authoritative Nations**: Added persistent nation creation, membership, invitations, ownership transfer, disbanding, customizable roles, and fine-grained permissions for members, territory, reinforcement, treasury, diplomacy, Siege, and notifications.
- **Nation Applications**: New players can browse nations and submit one persistent join application. Applications require approval from a member with the member-management permission; approving an online applicant begins a safe national spawn search, while offline approvals resume on the applicant's next login.
- **Diplomacy**: Added persistent inter-nation relations, alliance handling, hostile status, and relation-aware access and combat presentation.
- **Dynamic Nameplates**: Nation tags and relation-dependent name colors now update dynamically for allies, enemies, and other players.
- **Unified MoveEarth GUI**: Nation administration uses the same custom visual and interaction system as `/pvp`, including tabbed management screens, cards, confirmation states, scrollable lists, and chat-overlay suppression. Routine play no longer depends on entering Season 2-prefixed commands or vanilla container screens.
- **Rich In-Game Messages**: Standardized system feedback around the green-gradient `[MoveEarth]` prefix and muted `>>>` separator.

## First-Join Onboarding and Safe Spawning

- **First-Join Choice**: Genuinely new players choose between a wilderness random spawn and applying to an existing nation. Existing players are migrated without being teleported or forced through onboarding.
- **Approval-Only Nation Entry**: Nation applications are persistent and fully server-authoritative. Managers receive an in-game notification and, when configured, a Discord notification.
- **Protected Waiting Screen**: Applicants remain in a locked custom screen instead of a physical lobby. Movement, damage, building, item use, and item dropping are blocked while the server preserves their position, food, and protection state.
- **Waiting Minigame**: Added a reward-free, client-only Flappy-style minigame to the application waiting screen.
- **Nation Spawn Search**: Approved players are placed through the non-blocking chunk search pipeline near an active national core or eligible online member. Unsafe, besieged, or unavailable destinations fall back to wilderness search without synchronously generating chunks.
- **Persistent Recovery**: Pending onboarding, applications, and searches recover safely across reconnects and server restarts.

## Territory Cores, Upkeep, and Presence

- **Territory Core Block**: Added persistent capital and outpost cores with configurable square claim radii, placement validation, health, regeneration delays, exposed and fallen states, and a dedicated configuration GUI.
- **Ground-Level Placement**: Territory cores may be installed at ground level; their activation depends on the reinforced enclosure rather than an arbitrary air-gap requirement.
- **Reinforced Closure Validation**: Core activation uses a bounded, resumable flood-fill search distributed across multiple ticks. Reinforced doors and hatches count as sealed while open, while both halves of a two-block door must be reinforced.
- **Closure Diagnostics**: Core managers can display likely leaks, unreinforced boundary blocks, and external paths through a world overlay instead of diagnosing failures by trial and error.
- **Territory Presence Display**: Entering and leaving controlled land presents the nation name or wilderness state without relying on chat messages.
- **Treasury Upkeep**: Nations pay configurable territory and outpost upkeep from the MoveEarth ledger through the nation treasury GUI. MoveEarth no longer requires Lightman's Currency.
- **Overdue Penalties**: Progressive non-payment penalties weaken defenses. Long-term non-payment stops core regeneration and shrinks effective controlled territory to a configurable percentage while retaining the underlying reserved claim and core chunk.
- **Effective-Area Enforcement**: Protection, reinforcement management, Siege checks, Bastion behavior, presence tracking, and maps use the effective upkeep-adjusted radius. Shrunk outer territory cannot be used to install or manage reinforcement.
- **Bastion and Offline Defense**: Added relation-aware territory restrictions, safe mounted-player recovery, offline-defense scaling, and long-absence degradation for abandoned nations.

## Reinforcement and Welding

- **Welding Tool**: Added the welding tool and material-based reinforcement using cobblestone, copper, iron, gold, and diamond tiers.
- **Area Welding**: Mouse-wheel selection changes the welding brush size, allowing authorized players to reinforce or repair multiple blocks in one operation with server-side material and territory validation.
- **Construction Period**: Newly reinforced blocks require an audible activation period and gain durability progressively instead of becoming fully effective immediately.
- **Readable World State**: Reinforced, unreinforced, damaged, disabled, under-construction, and invalid blocks use distinct world overlays and visual treatment. The selected brush has a clearly defined green perimeter.
- **Jade Integration**: Jade displays reinforcement state, durability, construction progress, and Siege-disabled status without exposing the removed directional debug value.
- **Optimized Rendering**: Added an OpenGL 4.5 batched renderer with a compatible fallback, state-grouped geometry, greedy meshing, distance limits, delta synchronization, and cached scan signatures to substantially reduce overlay draw calls and network traffic.
- **Bounded Maintenance**: Construction and stale-entry cleanup operate only on indexed pending entries with per-tick or per-second budgets rather than scanning every reinforced block.

## Siege, Peace, and Territory Capture

- **Two-Stage Siege**: An initial hostile attempt starts a short preparation lock. Only real reinforcement or core damage advances it into the rolling Siege timer and refreshes the active battle.
- **Nation and Solo Attackers**: Nationless attackers can begin a personal Siege instead of being ignored. Their identity, timers, surrender behavior, and settlement outcome are persisted separately from nation attackers.
- **Core Damage Rules**: Core health is not damaged through an intact reinforced wall. Rapid autocannon impacts are rate-limited and cannot bypass reinforcement to delete the wall or core in the same damage sequence.
- **Weapon-Aware Balance**: Create Big Cannons and supported modded munitions use weapon-class damage, distance falloff, exposure multipliers, and per-impact limits, keeping heavy weapons useful without allowing machine-gun fire to erase fortifications instantly.
- **Blast Occlusion**: CBC and Warnautics explosions are now absorbed by the first active reinforced wall along the blast path. Reinforcement and territory or vehicle cores behind that wall no longer receive durability or core-HP damage from the same explosion.
- **Fallen-Core Phase**: Core depletion enters a persistent fallen phase with counteroffensive and capture progress, staged reinforcement disablement, territory loss or occupation settlement, and capital-specific recovery behavior.
- **Peace and Prisoners**: Added peace terms, compensation transfer, surrender and withdrawal operations, retry cooldowns, prisoner state, release handling, and server-authoritative validation.
- **Physical Prisoner Transport**: Downed PlayerRevive combatants now receive a short rescue window before enemies can restrain them. Captives must be physically escorted to a prison intake in valid holding-nation territory; an intake remains usable during an active Siege and can itself become a rescue target.
- **Three-Hour Captivity Limit**: Escort and imprisonment share a non-resettable three-hour maximum measured only during the 18:00–00:00 JST server opening window. Offline captives continue consuming time while the server is open, while server shutdown and closed hours pause it.
- **Combat Log Protection**: PvP combat tags are persistent and shared with TPA restrictions. Logging out leaves an attributable combat body that can be damaged, downed, restrained, rescued, and escorted, with the result restored on reconnect.
- **Captivity Equipment and HUD**: Added craftable restraints and a prison-intake block, action-bar restraint/escort/captivity progress, movement and weapon restrictions, rescues, jail-loss release, and remaining-time display in the nation Siege GUI.
- **Notifications**: Important Siege transitions, core damage thresholds, exposure changes, upkeep warnings, capture results, and conflict endings are delivered only to the appropriate participants.

## Create Warnautics Integration

- **C4 and Land Mines**: Added attributable C4 and mine handling tuned to support infantry attacks without replacing Create Big Cannons as the primary heavy breaching system.
- **Aerial Bombs**: Added size-aware aerial-bomb damage, placement attribution, safe falloff, nation and actor ownership, and Sable sub-level-aware tracking hooks.
- **Cruise Missiles Disabled**: Removed the cruise-missile recipe and block/item use, and reject cruise-missile entities at runtime because their current power and operating model are unsuitable for the Season 2 balance.
- **Optional Compatibility**: Integration resolves Warnautics registry objects only when present and does not require a hard runtime dependency.

## Territory Maps

- **Vanilla Map Overlay**: Added colored territory fills, status borders, capital and outpost markers, and relation-aware labels between vanilla map pixels and decorations.
- **Map Atlases Compatibility**: Map Atlases receives the same territory display through its reuse of the vanilla map renderer, without bundling or directly depending on its API.
- **Map Recipe Adjustment**: Replaced the vanilla map recipe so players can craft maps without a compass.
- **Efficient Synchronization**: Clients request only the dimension of the map being rendered. Core entries reference a packet-local nation index, unchanged snapshots are not resent, and request throttling remains transient instead of being written to player NBT.

## Embedded Discord Bot

- **Integrated JDA Runtime**: The Discord bot is embedded in the mod and configured from the automatically generated dedicated-server configuration. It is disabled by default until a token and settings are supplied.
- **Nation-Scoped Linking**: One-time codes pair a Discord server and Minecraft nation and separately verify Discord users against Minecraft UUIDs. Management operations revalidate both Discord and in-game permissions.
- **Embed-First Messages**: Status, linking, configuration, test, audit, success, warning, error, and nation-event responses use the shared MoveEarth embed design.
- **Persistent Delivery Outbox**: Notifications use bounded persistence, deduplication, acknowledgement, retry limits, exponential backoff, expiry, audit history, and per-nation delivery settings.
- **Safe Discord Content**: User-controlled text is length-limited and neutralizes Markdown and mentions. Allowed mentions are restricted explicitly, and notification channels must grant view, send-message, and embed-link permissions.
- **Failure Isolation**: Synchronous embed or request-construction failures are contained per delivery, in-flight IDs are released correctly, and Discord failures cannot escape into the Minecraft server tick loop.
- **Dependency Isolation**: JDA and its transitive runtime are relocated and verified during the build to prevent Java module package collisions with NeoForge or other installed mods.
- **Split Player/Server Builds**: Release builds now produce a lightweight player JAR without JDA and a dedicated-server JAR with the isolated JDA runtime. Common packet handlers communicate through a JDA-free boundary so both artifacts retain the same mod ID, version, and network protocol safely.
- **Cold Sweat Temperature HUD**: Optional Cold Sweat integration adds an adaptive top-left Celsius display. Comfortable conditions remain visible as a subdued single line, while cold, heat, and extreme conditions expand into increasingly prominent localized warnings using each player's synced temperature and personal survival thresholds.

## Player Guidance

- **Native MoveEarth Main Menu**: Replaced the vanilla title screen with a responsive MoveEarth interface using the `/pvp` visual language, a centered aspect-correct title above translucent control panels, direct server access, a scrollable bundled changelog, and a Discord invitation. A dependency-free static starfield and deterministic batched meteor shower replace video decoding while preserving the original atmosphere at minimal runtime cost.
- **Periodic Chat Tips**: Players receive one unread-first localized tip after five online minutes and then every 30 online minutes. Due tips wait until combat, downed, escort, and imprisonment states have ended.
- **Persistent Tip Controls**: Read state, recent history, opt-out preference, and the next-tip countdown persist across logins. `/tip` provides clickable history, paginated browsing, and enable/disable controls, while server owners can tune pacing in `moveearth_addtional-tips.toml`.
- **Combat Timer Boss Bar**: Replaced the repeated action-bar countdown with a per-player CombatLogX-style boss bar. The bar tracks refreshed and extended tags, turns red for the final ten seconds, disappears during captivity, and restores from persistent combat state after reconnecting.
- **Smooth Gas-Mask Lenses**: Replaced the hard rectangular mask corners with a single-pass GLSL 1.50 lens vignette featuring soft elliptical edges, low-filter condensation, low-oxygen pulsing, and frame-rate-independent equip fades. The lens renders before readable HUD elements so it no longer covers boss bars, crosshairs, temperature information, or chat; shader failures automatically fall back to the legacy overlay.
- **Chat-Front Reinforcement HUD**: The right-side welding and reinforcement panel is redrawn after the chat screen without changing its position, preventing chat rendering from covering its status and progress information.

## Performance, Reliability, and Compatibility

- **Sable Void Failsafe**: Added a configurable server-side recovery guard for Sable collision failures. If any connected body tunnels below the world floor, the whole hinge/swivel chain is lifted above loaded terrain without changing its relative poses and all linear/angular velocity is cleared.
- **Responsive Horizontal Swivels**: Up/down-facing Create: Simulated swivel bearings can now use an experimental Absolute Kinematics-style generic hinge constraint and a base-side servo refresh fallback. This prevents a temporarily unresolved moving plate from leaving the motor on a stale target and then rotating late while retaining Simulated's original joint-face alignment. Side-facing bearings retain the original rotary constraint; server configuration and tested-version guards remain available.
- **GunPack Startup Prompt Removed**: The client no longer scans for previously required TaCZ GunPacks or replaces the main menu with the missing-pack installer screen.
- **Indexed Territory Lookups**: Added indexes for reserved chunks, controlled chunks, core positions, vault chunks, and core IDs. State-only core transitions update affected index entries instead of rebuilding all territory indexes.
- **Tick-Level Upkeep Cache**: Repeated territory checks share one upkeep-penalty result per nation and server tick.
- **Resumable Heavy Work**: Closure searches, chunk generation, cleanup, map synchronization, and reinforcement updates are bounded or split across ticks to avoid large server-thread spikes.
- **Analytics Shutdown Fix**: Removed a shutdown lock inversion between `stopAndFlush`, `Thread.join`, and the storage worker's final flush. Remaining analytics events are flushed in bounded batches and the database is closed by the worker without holding the lifecycle monitor.
- **Expanded Regression Coverage**: Added policy and rendering tests for nations, roles, applications, territory, upkeep, closure searches, reinforcement, Siege, Warnautics damage, Discord text and delivery, maps, and analytics shutdown.
- **Network Compatibility**: Updated the network protocol to `3.0-detector-admin1-oxygen1-s2ui37-prisoners1-recovery1`. Servers and clients must update together because nation, onboarding, reinforcement, prisoner, territory-map, recovery, and dispatch packet schemas have changed.

# v3.0

## Server Opening Schedule

- **18:00–00:00 JST Opening Hours**: Shifted the dedicated-server login window to 18:00 through 23:59 JST. Closing notices now run at 23:30, 23:50, 23:55, and 23:59, followed by the normal-player disconnect at midnight.
- **Aligned Opening-Day Resets**: TPA usage, PvP daily tasks, and analytics opening-day boundaries now roll over at 18:00 JST.

## Voting Reward Variety

- **Create Material Rewards**: Retained all six existing voting rewards and added equally weighted Andesite Alloy, Brass Ingot, Electron Tube, Copper Sheet, Precision Mechanism, and Sturdy Sheet rewards.
- **Missing-Mod Fallback**: If a configured Create reward item is unavailable, that roll falls back to two Gold Coins instead of failing the reward command.

## TPA Travel Balance

- **Role-Based Limits and Cooldowns**: Normal TPA is limited to two successful teleports per opening-day cycle. A success applies a persistent 60-minute cooldown to the traveler and a 15-minute receiving cooldown to the destination host, preventing relay-style mass transport. Cooldowns survive relogging and server restarts.
- **Beginner Rendezvous Allowance**: Players below six hours of total play time receive three lifetime rendezvous teleports that bypass the normal daily use and traveler cooldown. The receiving host receives a shorter three-minute cooldown.
- **Safer Warmup**: Increased warmup from 5 to 20 seconds. Either player moving, changing dimension, entering a vehicle, taking/dealing damage, or entering an invalid PvP state cancels the teleport without consuming uses or cooldowns.
- **Configurable Balance**: Added `moveearth_addtional-tpa.toml` settings for both cooldowns, beginner eligibility and allowance, warmup duration, and combat lock duration.

## Player Detector Names and GUI

- **Per-Detector Names**: Owners can assign a persistent name of up to 32 characters to each player detector from a new GUI tab. Names are validated by the server and retained in block-entity NBT.
- **Delegated Base Managers**: Owners can grant up to 20 UUID-backed base managers permission to edit the shared detector whitelist. Managers cannot rename detectors, configure payment accounts, or grant further permissions, and all whitelist changes are recorded in the server log.
- **Readable Alerts Without Coordinates**: Intrusion and payment-failure messages identify the detector by its configured name without exposing block coordinates.
- **Detector-Level Analytics**: SQLite schema version 4 stores the detector name while retaining the internal position hash as its stable identity. The web dashboard can expand each base into named detector summaries, with legacy databases migrated automatically.
- **Unblurred Detector GUI**: Disabled the vanilla world-background blur for the detector screen while retaining its translucent backdrop, keeping the surrounding area visible during configuration.
- **Loaded-Detector Tick Registry**: Replaced the every-tick scan and copy of every saved detector position with a lifecycle-managed registry of loaded detector block entities. Dummy maintenance now runs once at the end of each server tick instead of once in the block-entity tick and again in the global handler.

## Compatibility

- Updated the mod version to `3.0` and the network protocol to `3.0-detector-admin1` because detector GUI packets now carry block positions, configured names, and delegated access state.
- v3.0 clients and servers must use the same network protocol; older clients are rejected cleanly instead of decoding the changed packet schema.

## Non-Blocking Random Spawn

- **Tick-Sliced Chunk Search**: Random spawn no longer calls synchronous `ServerLevel#getChunk` from login or respawn events. It requests at most two candidate chunks server-wide and polls completed chunks on later ticks, preventing chunk generation waits from blocking the server thread.
- **Bounded Load and Cleanup**: Reduced each search to 24 candidates with a 20-second deadline. Search tickets are released after every candidate and on success, timeout, logout, replacement, or server shutdown; the ticket type also has a defensive automatic expiry.
- **Safe Fallback Loading**: The best distance fallback is reloaded and revalidated asynchronously before teleporting, so fallback behavior cannot reintroduce a synchronous chunk wait.

## TaCZ Gun Disassembly

- **Working 1.21.1 Recipe Injection**: Replaced the obsolete reflective `RecipeMap` lookup with the public `RecipeManager` replacement API, fixing the misleading state where hundreds of recipes were reported as injected although none were registered.
- **Gun-Specific Crushing Inputs**: Generate recipes only for actual TaCZ gun outputs and match the partial `GunId` NBT value, allowing used or customized guns to work without treating every gun, ammunition item, and attachment as the same crushing input.
- **Datapack Reload Support**: Regenerate disassembly recipes after a full datapack reload before recipes are synchronized to clients, while keeping injection idempotent by recipe ID.

## Phantom Rest Protection

- **Immediate Rest Credit**: A successful bed entry resets the player's insomnia timer immediately, without requiring the whole server to skip the night.
- **Protected Target Cleanup**: A phantom that attempts to target a player who is not yet eligible for phantom spawning is discarded without drops or a death animation.

# v2.2

## Delayed Chunk Cache (DCC / Bandwidth Optimization)

- **Authoritative Delayed Chunk Tracking**: Reworked DCC around a `ChunkTrackingView` that is the union of the normal player view and recently departed chunks, following NotEnoughBandwidth's current design. Chunk load/unload decisions, block and light updates, entity tracking, and NeoForge watch events now share the same source of truth.
- **Redundant Resend Suppression**: When a player moves back into a recently departed chunk before cache expiry, DCC recognizes the client-side cached state and skips resending the full `ClientboundLevelChunkWithLightPacket`, drastically reducing bandwidth consumption during back-and-forth movement.
- **3-Dimensional Eviction Policy**: Enforced eviction triggers across **capacity limit** (default: 64 chunks/player, oldest first), **extra distance threshold** (default: View Distance + 2 chunks), and **timeout expiration** (default: 30 seconds, including while stationary).
- **Transport-Layer Independence**: DCC makes server-authoritative chunk delivery decisions without intercepting or rewriting packet transport, allowing packet compression and templating mods to operate at their own layer.
- **Configurable Settings**: Added `DelayedChunkCacheConfig` to customize `sizeLimit`, `extraDistance`, `timeoutSeconds`, and `checkIntervalTicks`.

## Entity Occlusion Culling (SubChunk VisGraph)

- **SubChunk VisGraph Packet Control**: Integrated a sub-chunk (16×16×16) visibility graph and view frustum culling engine into `ChunkMap$TrackedEntity` via Mixin. Dynamically pauses packet broadcasting (`ItemEntity` and `ExperienceOrb`) for occluded or out-of-view entities, eliminating ESP exploitation and drastically reducing client-server network traffic.
- **Ultra-Low Overhead & O(1) Evaluation**: Pre-calculates 6-face inter-connectivity bitmasks per section on block changes, allowing BFS exploration and entity visibility checks to execute in constant $O(1)$ set lookup time without ticking voxel raycasts.
- **Pop-in Prevention & Near-Distance Bypass**: Enforced an unconditional 3.5m near-distance bypass around players and a +30-degree FOV margin to guarantee zero pop-in latency upon turning corners and preserve full compatibility with item magnet / auto-collector mods.
- **Broad Mod Compatibility & Fail-Safe**: Leveraged vanilla `BlockState.canOcclude()` and `isSolidRender()` to automatically recognize third-party mod blocks (pipes, machines, glass, fences) while failing safe to visible upon unrendered or exceptional states.
- **Configurable Control Engine**: Added `SubChunkOcclusionConfig` with toggles for feature enablement, bypass radius, FOV margin, search depth, tick intervals, and entity type filters.

## Player Analytics & Web Dashboard

- **Interactive 2D Spatial Heatmap Canvas Viewer**: Integrated a rich HTML5 Canvas 2D grid map into the web dashboard featuring pan/drag, mouse wheel zooming, origin centering, data autofit, dynamic coordinate/axis rendering, thermographic density coloration, hover inspection tooltips, altitude (YBand) / relationship (Relation) filtering, and bidirectional focus synchronization with the top density ranking table.
- **Web Dashboard & REST API**: Provided `/api/summary`, `/api/heatmap`, `/api/top-players`, `/api/groups`, `/api/health`, and single-player inspection endpoints, with export archiving and configurable authentication (`config/moveearth_analytics.properties`).
- **High-Throughput SQLite Storage Engine**: Implemented `SqliteAnalyticsStorageEngine` operating in SQLite WAL mode (`PRAGMA journal_mode = WAL`) under `<world>/moveearth/analytics/analytics.db` with background daemon transaction batching, automated retention purges, and auto-healing schema migrations (Version 3).
- **JST 18:00 Open Day Cycle Alignment**: Aligned all retention and aggregation windows to JST 18:00 (`(bucket_at - 32400) / 86400`) and enforced per-open-day 10-minute active thresholds (`HAVING SUM(active_seconds) >= 600`) for individual `activeDays` and server-wide `activeUniquePlayers`.
- **Realtime Session & Intrusion Tracking**: Integrated non-blocking `SessionTracker` measuring active vs. AFK duration, combining online player states into realtime queries, alongside `IntrusionTracker` for detector block entry-to-exit intrusion sessions.
- **Offline Player Analytics Commands**: Replaced `EntityArgument.player()` with `GameProfileArgument.gameProfile()` in `/analytics` command to inspect historical activity for offline players and base owners.

## Jobs Compatibility

- **Farmer's Delight 1.3.3 Support**: Added optional Farmer's Delight support to the Farmer job. Mature cabbages, onions, tomatoes, rope-grown tomatoes, and rice panicles now grant Farmer XP.
- **Verified Right-Click Harvest Rewards**: XP is awarded only after the server confirms that the mature crop was successfully harvested and reset to an immature state.

# v2.3

## PvP Dynamic Loadouts, Multi-Map Support & Voting System

- **PvP HUD Upgrade (Hardpoint Zone Control)**: Added visual zone capture states ("RED 占領中", "争奪中", etc.) to the `S2C_PvpHudPacket` and `PvpClientState` rendering.
- **Cinematic Killcam Replay System (`PvpReplayTracker` & `PvpReplayManager`)**: Implemented a true Call of Duty-style death replay engine. Servers record a 60-tick (3-second) circular trajectory ring buffer for all combatants; upon elimination, the victim's POV rewinds to the killer's exact position and perspective, replaying their movement, aim, and final shots with slow-motion impact and rich killer info cards (weapon, distance, HP, streak, HS badge, and `[SPACE]` skip).
- **Multi-Map Management Engine (`PvpMapSavedData` & `PvpMapDefinition`)**: Migrated fixed single-arena coordinates into a data-driven multi-map storage system (`moveearth_pvp_maps.dat`), supporting an arbitrary number of maps with individual RED/BLUE spawns, capture hills, custom descriptions, and UI accent colors.
- **Dynamic Multi-Respawn & Smart Spawn Selector (`PvpSpawnSelector`)**: Added support for optional multiple respawn points per team (`addredspawn` / `addbluespawn`). Implemented a real-time situational scoring engine that evaluates proximity to enemies (spawn-kill prevention penalty), proximity to living allies (reinforcement bonus), distance to the hill, and recent spawn history to dynamically select the safest and most strategic respawn location.
- **Real-Time Map Voting Phase (`PvpMapVoteManager` & `PvpMapVoteScreen`)**: When 2 or more configured maps are available, match initiation enters a 15-second map voting phase with a sleek pop-up GUI, allowing all participants to cast/switch votes with live tally synchronization.
- **Administrative Map Commands (`/pvp admin map ...`)**: Added comprehensive commands for map creation (`create`), coordinate setup (`setredspawn`, `setbluespawn`, `addredspawn`, `addbluespawn`, `clearspawns`, `info`, `sethill1`, `sethill2`), descriptions (`setdesc`), preview teleportation (`tp`), list inspection (`list`), and deletion (`delete`).
- **In-Game Loadout Editor GUI (`/pvp admin loadout`)**: Added an intuitive, full-featured in-game editor screen for administrators (permission level 2+) to create, duplicate, modify, reorder, and delete PvP loadouts dynamically at runtime.
- **One-Click Inventory Gun & Attachment Capture**: Integrated an automatic hotbar analyzer button into the editor. Administrators can configure custom TaCZ weapons and attachments in their inventory and capture them into the loadout definition with a single click without manual ID entry.
- **Dynamic Loadout Storage (`PvpLoadoutSavedData`)**: Migrated fixed preset enums into a World `SavedData` persistence engine (`moveearth_pvp_loadouts.dat`), supporting arbitrary numbers of loadouts beyond the initial 4 templates.
- **Dynamic Scrollable Grid UI (`PvpScreen`)**: Redesigned the player-facing `/pvp` selection screen into a scrollable 2-column card grid, seamlessly supporting 5, 10, or more loadout presets with real-time server synchronization.
- **Administrative Command Enhancements**: Added `/pvp admin loadout`, `/pvp admin loadout editor`, `/pvp admin loadout list`, and `/pvp admin loadout reset` commands.
- **PvP Reward & Weapon Crate Air Bug Fix**:
  - Filtered out internal/dummy IDs (`tacz:dummy` and unrendered gun indices) from `WeaponCrateItem` random rewards to prevent generating invisible/air weapons.
  - Upgraded `PvpPlayerSnapshot` to safely preserve full item Data Components in memory and through `HolderLookup.Provider` serialization, preventing previous inventory corruption/air-loss upon match restoration.
  - Enforced client-side inventory synchronization (`player.inventoryMenu.broadcastChanges()`) across task claiming and crate unboxing.

## PvP Loadouts and Combat Balance

- Replaced the FMIC PvP presets with TaCZ standard modern firearms: SCAR-L, MP5A5, AA12, and the semi-auto-only SKS Tactical, with a P320 sidearm for every role.
- Retuned close-range body-shot damage for full Protection IV iron armor, 20 health, 1.5x headshots, and zero armor penetration. Target TTK is approximately 343-400 ms depending on weapon cadence.
- Kept standard magazine capacities and installed only compatible sights and lasers; AA12 and SKS Tactical use sights without lasers.

## TPA

- Explicitly declared permission level 0 on the player-facing `/tpa`, `/tpaccept`, `/tpdeny`, and `/tpcancel` command roots, matching `/stats` for hybrid server command-permission compatibility. The previous `/tpacancel` spelling remains as an alias, and `/tpa admin` remains restricted to permission level 2.
- Added the collision-resistant `/moveearthtpa` command tree with `request`, `accept`, `deny`, `cancel`, and `status` operations, and changed player-facing target arguments to online player names so they do not depend on privileged entity selectors.

## Compatibility

- Updated the mod version to `2.3` and the network protocol to `2.0-jobs1-hardpoint1` for the expanded Hardpoint HUD packet schema.
- v2.3 clients and servers must use the same network protocol; older clients are rejected cleanly instead of decoding the changed packet schema.

## Deep Underground Oxygen Depletion and Gas Mask Survival System

- Added deep underground dead zone mechanics where oxygen is completely depleted at depths below Y<=0, inflicting percentage-based suffocation damage when unprotected.
- Added `GasMaskItem` and `CarbonFilterItem` with real-time filter degradation, durability consumption, and right-click filter reload functionality.
- Added dynamic filter consumption scaling based on player physical load: sprinting (1.5x), mining (2.0x), and combat (2.5x), plus extreme depth multiplier (2.0x at Y<=-32).
- Added torch extinguishing mechanics in oxygen-depleted zones: placing torches at Y<=0 consumes them immediately with smoke and sound effects.
- Added client HUD overlays: gas mask lens frame, filter fogging effects, real-time filter/oxygen meters, load rate indicators, and low-oxygen red pulse warning.
- Added server configuration (`OxygenConfig`) to customize danger depth thresholds, base filter duration, multiplier rates, and torch extinguishing toggle.

# v2.1

## GunPack Distribution and Setup

- Stopped distributing the required TaCZ GunPacks as bundled project content. FMIC-WolfeinRace, Charge into Battle: Reboot, and TaCZ: Classics Reborn are now obtained separately from their selected official CurseForge file pages.
- Added a pre-main-menu prompt when the `fmic`, `cib`, or `ccrp` GunPack namespace is missing. It is shown before `TitleScreen` opens so menu customization mods such as FancyMenu do not render underneath it, and each missing pack has a button that opens its selected official download page.
- Added drag-and-drop installation for downloaded GunPack ZIP files. Archives are checked for a valid root `gunpack.meta.json` and an expected namespace before being copied to the client `tacz` directory without extraction or filename changes.
- Added manual GunPack-folder access, installation rechecking, copy-through-temporary-file behavior, rejection of unrelated or oversized archives, and a restart reminder.
- Documented that dedicated-server administrators must install the same three GunPacks separately because the title-screen installer is client-only.

## Compatibility

- Updated the mod version to `2.1`.
- Kept the network protocol at `2.0-jobs1` because this release does not change packets or server-authoritative gameplay. v2.1 remains network-compatible with v2.0.

# v2.0

## Jobs and Progression

- Added five server-authoritative jobs: Miner, Lumberjack, Farmer, Hunter, and Crafter. Players can keep progress in every job and have up to two active jobs at once.
- Added per-job levels from 1 to 50, quadratic XP curves, one shared Job Point per level-up, fractional XP, and persistent UUID-based progress.
- Made job definitions, XP curves, block rewards, entity rewards, crafting rewards, and activity descriptions data-pack configurable.
- Added renewable Job Point income. Every 500 effective job XP grants 1 shared point, capped at 4 renewable points per player per one-hour window; level-up points remain separate bonuses.
- Persisted partial renewable-point XP, the hourly count, and the window timer across reconnects and restarts. XP beyond the hourly cap is not banked for the next window.
- Continued accepting effective XP at level 50 for renewable points and lifetime-XP rankings.
- Removed missing job definitions from active selections without deleting their saved progress. If every definition fails to load, existing selections are preserved instead of being erased.

## Jobs and Anti-Abuse Rules

- Added individually balanced Miner rewards for stone variants, Nether geology, dripstone, and vanilla ores.
- Prevented XP from player-placed reward blocks, invalid tools, creative or spectator play, and activity inside the PvP arena.
- Added compact per-section placement tracking with migration from the previous coordinate format, piston movement tracking, and explosion cleanup.
- Added a per-job one-minute XP soft cap: the first 500 XP is awarded at full rate and overflow is reduced to 10%.
- Applied the per-minute XP soft cap only to jobs the player has actually selected, so activity before joining a job does not reduce later rewards.
- Excluded Hunter targets created by spawners, spawn eggs, dispensers, or commands, and excluded automated or unlisted reversible crafting from Crafter rewards.

## Jobs Interface and Administration

- Added the unified `/jobs` screen for job selection, levels, XP progress, shared points, renewable-point progress, and activity descriptions.
- Added a four-second vanilla boss bar after Jobs actions showing the job level, name, current XP, next-level XP, and latest XP gain. Repeated actions update the bar and extend its display time.
- Added `/jobs status`, `/jobs list`, `/jobs join`, `/jobs leave`, `/jobs info`, and `/jobs top` as permission-level-0 commands.
- Added a permission-level-2 management panel for inspecting online players, granting XP, changing points, and resetting job data with confirmation and audit logging.
- Cleared destructive reset confirmation whenever an administrator changes the target player, preventing accidental one-click resets of the new target.

## Rankings

- Added per-job leaderboards to the Jobs screen and `/jobs top <job>`.
- Included offline players using their persisted last-known name and ranked entries by level, current XP, lifetime XP, name, and UUID.

## Job Point Shop

- Added a persistent Job Point shop to the Jobs screen with exact ItemStack templates, including stack count, enchantments, durability, and modded gun customization.
- Added permission-level-2 product management. Administrators can register their current main-hand stack, set its price and per-player purchase limit, suspend or resume sales, update products, and remove products.
- Added server-side permission, product, price, purchase-limit, point-balance, and inventory-capacity validation. Failed capacity checks do not consume points.
- Blocked purchasing and product management during active PvP sessions, persisted purchase counts, and added audit logs for product changes and purchases.
- Preserved the selected product by UUID when switching between purchase and management views, preventing updates, toggles, or deletion from targeting a different product.

## Compatibility

- Updated the mod version to `2.0` and the network protocol to `2.0-jobs1`.
- v2.0 clients and servers must use the same updated JAR; v1.9 clients are not network-compatible.

# v1.9

## Beginner Protection

- Added a one-time beginner kit for players with less than eight hours of play time. It is granted automatically on the first login and can also be claimed through `/starterkit`.
- The kit contains a loaded CIBR Type 38 rifle, eight reserve 6.5x50 rounds, sixteen cooked beef, and a full set of enchanted iron armor.
- Kit armor has Protection II and Unbreaking I; the boots also have Feather Falling II.
- Persisted claim status prevents repeated claims. Administrators can inspect players, grant a kit regardless of play time or prior claims, and reset claim status through permission-level-2 command subcommands.
- Explicitly assigned permission level 0 to player kit claims and permission level 2 to administrative kit operations.

## PvP Loadouts and Combat Balance

- Replaced hotbar-based weapon selection with a server-authoritative loadout selector available through `/pvp`.
- Added four FMIC loadouts: Assault with RA39, Rusher with EF_SMG, Breacher with EF_SG, and Marksman with NSR20. Every loadout also includes a customized G45 sidearm.
- Added loadout cards showing each role, primary and secondary weapon, attachments, intended range, and estimated body-shot TTK.
- Players can change loadouts while queued. Loadouts are locked after the match starts, and forged or unknown preset IDs are rejected by the server.
- Players may join an active match from the loadout screen. Late entrants are assigned to the smaller team and receive the same protected inventory snapshot, fixed loadout, combat health, HUD, and teammate markers as starting participants.
- The loadout screen now shows the live number of registered or active participants and updates while the screen remains open.
- Fixed sights and lasers are installed on issued guns and locked against removal. Magazine extensions are not used, preserving each weapon's standard magazine capacity.
- Match equipment is now limited to the selected primary and G45 sidearm instead of issuing every FMIC preset weapon.
- Added PvP-only FMIC damage scaling for Protection IV iron armor, a fixed 1.5x headshot multiplier, and no armor bypass. Target body-shot TTK is approximately 200-300 ms, with NSR20 at approximately 333 ms due to its native 360 RPM cadence.
- PvP now temporarily uses 20 maximum health so the configured weapon multipliers match their TTK target. The player's original maximum-health base value is restored after the match and retained by crash recovery.
- Preserved native distance falloff while applying the PvP damage scaling.
- Reduced passive regeneration by maintaining hunger at 18 with zero saturation instead of continuously restoring a full hunger and saturation bar.
- PvP loadouts contain no launcher-class weapons. Active PvP players are also protected from the vanilla floating-too-long kick.

## Team Identification

- Added a green `ALLY` name marker and glowing outline to teammates during active PvP matches.
- Enemy name tags remain hidden, making ally and enemy identification explicit without revealing enemy positions through markers.

## Announcer and Match Presentation

- Added WARLORD announcer cues for match start, first blood, multikills, kill streaks, revenge kills, objective control, final stand, victory, defeat, and match end.
- Added three-second full-screen result effects for `VICTORY`, `DEFEAT`, and `DRAW`, including the final RED and BLUE scores.
- If every member of one team leaves, the remaining team now receives the victory result instead of deriving the outcome from the unfinished objective score.
- Match-result effects replace a remaining final-kill killcam and are cleared immediately if the player exits the match.
- WARLORD audio is provided by VoiceBosch under CC BY-SA 4.0. Full attribution is included in `META-INF/NOTICE-WARLORD-AUDIO.txt`.

## Match Statistics

- Added a chat result table at the end of every PvP match showing team, kill rank, kills, deaths, and damage dealt for each remaining participant.
- Rankings are sorted by kills, then damage dealt, then fewer deaths, and finally player name.
- Damage statistics use damage after armor, enchantment, and other reductions. Friendly damage, environmental damage, and overkill beyond the target's remaining health are excluded from damage dealt.

## Server Administration and Compatibility

- Added `/notice <message>` for permission-level-2 command sources. It displays a custom message and notification sound to every online player and accepts up to 256 characters.
- Relicensed the current source tree and future distributions of the original code and assets from LGPL-3.0-only to GPL-3.0-only. Previously received LGPL-3.0-only copies retain their existing rights.
- Preserved the separate CC BY-SA 4.0 license and VoiceBosch attribution for WARLORD audio, and the MIT terms for the stonecutter compatibility implementation and bundled FirstDark Discord RPC classes. All applicable license texts and notices are bundled in the JAR.
- Updated the PvP network protocol to `1.9-pvp2`. v1.9 servers and clients must use the same v1.9 JAR; older clients are not network-compatible.

# v1.8

## Player Detector

- Fixed bank account names displaying an account-retrieval error on dedicated multiplayer servers. Account names are now resolved on the server and synchronized with their bank references.
- Continued to validate bank-account access and payment configuration on the server. Invalid or stale account references are excluded from the selection list.
- Prevented the detector's invisible dummy shulker from being moved by transport, pushing, mounting, gravity, or other mod mechanics.
- The dummy is now returned to the detector position at the end of every server tick, and common entity-interaction attempts are cancelled.
- Added ownership position and dimension data to detector dummies. Captured, duplicated, displaced, or cross-dimensional stale dummies are discarded when loaded.
- Fixed cleanup potentially removing a dummy belonging to another nearby detector.

## Voting Rewards

- Added the server-side `/moveearthvotereward <player>` command for permission-level-2 command sources.
- Added six equally likely rewards: 2 Gold Coins, 3 Gold Coins, 8 End Stone, 8 Gunpowder, an Efficiency V Diamond Pickaxe, or a Mending Diamond Pickaxe.
- Rewards that do not fit in the target player's inventory are dropped at their position.
- Added a server-wide broadcast announcing the voting player and the reward received.
- Added server logging for successful vote-reward grants.

## Compatibility and Fixes

- Fixed existing players being mistaken for first-time players and receiving an unintended first-login random teleport after random-spawn tracking was introduced.
- Added integration with LocalizedChat NeoForge 5.2.1 to record the list of players who received each localized chat message in the server log.
- Integrated the stonecutter crash fix from `moveearth_patch_unti-1.0-SNAPSHOT`. Stale stonecutter recipes are cleared when the input is removed, preventing the server-environment crash.
- Preserved attribution to iesuok, the original stonecutter patch author, and the implementation provenance in `META-INF/NOTICE-moveearth_patch_unti.txt`.
- Updated the network protocol to `1.8-pvp3`. The server and clients must use the same v1.8 JAR.

# v1.7

## KOTH PvP Event

- Added a custom interface available through `/pvp` and a queue system that does not require a physical lobby.
- Players can continue playing normally while queued. Inventories are stored, match equipment is issued, and players are transferred to the dedicated dimension only when an administrator starts the match.
- Added a dedicated PvP dimension, RED and BLUE spawn points, and configurable KOTH capture-zone boundaries.
- Added event hosting and match controls through `/pvp admin open`, `close`, `start`, and `stop`.
- Added a custom HUD displaying team scores, the score target, remaining time, and capture status.
- Player name tags are hidden during PvP matches, while allies are highlighted using their team color.
- Defeated players enter Spectator mode and receive a four-second killcam that highlights their killer.
- Added kill notifications and a respawn delay. PvP deaths now use the dedicated respawn flow without entering PlayerRevive's downed state.
- Match results remain visible for five seconds before players are restored to their pre-match state.

## Equipment and Match Rules

- Fixed iron armor being removed and re-equipped every tick, which repeatedly played armor equip sounds during PvP matches.
- PvP guns now have an automatically replenished dummy-ammo reserve, providing unlimited ammunition while preserving magazine reloads.
- Limited brought-in equipment to one TaCZ gun selected from the player's hotbar through the participation interface.
- Players receive a full set of iron armor with Protection IV, a filled magazine, and supplied dummy ammunition.
- Health, hunger, air supply, and fire state are reset when the match starts and after each respawn.
- Hunger is kept full throughout the match.
- Disabled friendly fire.
- Disabled block breaking and placement, container access, item dropping and pickup, and offhand swapping during matches.
- Prevented explosions and TaCZ projectiles from damaging arena terrain.
- TaCZ block-hit events are no longer cancelled. Damaged blocks are restored instead, preserving normal projectile disposal and explosion behavior.
- Blocked combat between PvP participants and outsiders. Non-participants entering the arena are returned to the Overworld.
- Disabled natural mob spawning in the arena and periodically remove mobs already present there.

## Inventory Protection and Recovery

- Stored each player's inventory, position, dimension, game mode, health, hunger, experience, potion effects, selected slot, and scoreboard team before entering a match.
- Persisted PvP session snapshots in world SavedData.
- If a match is interrupted by a server crash or restart, the player's pre-match state is restored automatically on their next login.
- Prevented item duplication through dropping, moving, or extracting temporary match equipment.
- Fixed PvP HUD, ally lists, killcam data, and glowing states remaining on the client after disconnecting.

## Tasks and Rewards

- Added a dedicated task screen available through `/pvp tasks` or the Tasks button in the participation interface.
- Added Daily and Event tabs, progress bars, pagination, reward icons, and manual claim buttons.
- Added the following tasks:
  - 5 kills: 25 Weapon Points and 16 Iron Ingots
  - 3 kills within 8 blocks: 35 Weapon Points and 16 Gunpowder
  - Control the zone for a total of 120 seconds: 30 Weapon Points and 24 Nether Quartz
  - Complete 3 reward-eligible matches: 50 Weapon Points and 8 Gold Ingots
  - Win 2 reward-eligible matches: 100 Weapon Points and 1 Netherite Ingot
  - Win 5 reward-eligible matches: 250 Weapon Points and 1 Nether Star
- Daily tasks reset every day at 19:00 JST. Event tasks reset when a new PvP hosting period begins.
- Existing Weapon Points and unfinished kill, close-range kill, and zone-control progress are migrated from the previous fixed task format.
- Task completion and claim status are validated server-side to prevent duplicate claims and forged packet requests.
- If the complete material reward cannot fit in the player's inventory, neither the materials nor the Weapon Points are awarded.
- Task rewards, weapon-crate exchanges, and weapon-crate opening are disabled during matches.
- Reward-eligible matches require at least two active players on each team. Repeated kills against the same opponent have a 60-second reward cooldown.

## Weapon Crates

- Added weapon crates that can be exchanged for 100 Weapon Points.
- Each crate awards one TaCZ gun and attempts to install up to two compatible attachments.
- Rewards are selected from the guns and attachments actually loaded by TaCZ instead of a hard-coded list.
- Prevented invalid rewards caused by missing gun-pack IDs or incompatible attachments.
- Initial ammunition now uses the selected gun's actual magazine capacity.

## Standard Random Respawning

- Redesigned random respawning after ordinary deaths when the player has no bed or respawn anchor set.
- Removed the behavior that selected another online player as the spawn center. Players are now distributed within a 750-to-4,000-block annulus around the world's shared spawn.
- Spawn candidates at least 384 blocks from other players and 768 blocks from the player's previous random spawn are preferred.
- Up to 96 locations are checked. If no candidate meets the strict distance requirements, the safest and most distant valid candidate is selected.
- Candidate validation checks the floor, headroom, fluids, powder snow, cacti, campfires, other hazardous blocks, and the world border.
- Players receive ten seconds of Damage Resistance and Fire Resistance after a random respawn.
- The same safety and distribution rules are applied to first-login random spawning.

## Fixes and Compatibility

- Explicitly assigned permission level 0 to player-facing `/pvp` commands and permission level 2 to `/pvp admin` hosting and arena-management commands.
- Fixed random respawn surface detection for unloaded chunks; heightmaps are now queried after explicitly loading the target chunk.
- Random-spawn searching now stops at the first fully valid candidate to avoid generating dozens of chunks during one respawn.
- Fixed random respawn teleports being rejected while the respawn event still referenced a removed player entity.
- Random respawn teleports are now deferred until respawn finalization, resolve the current player by UUID, and only record success after verifying the destination.
- Fixed PvP fatal-hit detection to use damage after armor, enchantment, and other reductions.
- Fixed match results disappearing immediately after the match ended.
- Added validation for the RED spawn, BLUE spawn, and capture-zone settings before a match can start.
- Fixed the weapon-crate item model.
- Updated the PvP network protocol to `1.7-pvp3`. Both the server and clients must use the same v1.7 JAR.

# v1.4

## Changes

- Fixed PlayerRevive downed-state detection.
- Disabled TACZ shooting, melee attacks, and gun item interaction while downed.
- Replaced the standard death screen with a VHS-style visual effect.
- Added several randomized messages shown on death.
- Added automatic respawn after approximately five seconds.
- Press `Esc` to skip the waiting time and respawn immediately.
- Added calm menu music that plays only while the death screen is shown.
- Added server-side bank account access validation when configuring payments.
- Fixed dummy shulker cleanup so normal shulkers are not removed.
- Added whitelist name validation, entry limits, and online-player verification.

## v1.5

- Set the maximum health of all players to 40.
- Enhanced the death screen with stronger VHS tracking distortion and glitch effects.
- Added typewriter-style text reveal and message fade-in animation.

## v1.6

### Player statistics

- Added the `/stats` command and a custom statistics screen.
- Added a 3D player preview and card-based statistics for play time, player kills, deaths, damage, and movement.
- Removed the vanilla screen blur that was incorrectly drawn over the statistics interface.
- Explicitly set `/stats` to permission level 0 so non-operator players can use it on server software that requires a declared level.

### Airship raids

- Added Sable-powered hostile airship raids with manual start, stop, status, and automatic-raid controls.
- Automatic raids are disabled by default and can be enabled with `/airshipraid auto on`.
- Automatic raids check every 30 minutes with a 10% chance and apply a 12-hour cooldown per targeted player.
- Added normal, elite, and large raid difficulties.
- Added raid announcements, warning sounds, a ten-minute combat limit, and chunk-unload-safe raid tracking.
- Added armed NPC raiders using customized TaCZ firearms, enchanted iron or diamond armor, and guaranteed equipment drops.
- Added rifleman, flanker, and heavy roles with squad memory, cover selection, leading shots, reloading, retreat behavior, strafing, and separation.
- Improved NPC gun accuracy, descent speed, persistence, and raid completion tracking.

### Airship destruction and salvage

- Enlarged the raid airship to approximately 29 x 13 x 16 blocks.
- Added Create Aeronautics envelopes, levitite cores, propellers, a gyroscopic bearing, a burner, and mounted weapon blocks to the airship.
- Added TaCZ projectile damage for the airship hull and levitite cores before troop deployment.
- Destroying four levitite cores or depleting the hull integrity now cancels deployment and sends the airship into a Sable physics crash.
- Added crash survivors that guard the wreck based on raid difficulty.
- Added a fifteen-minute salvage phase, a two-minute cleanup warning, and delayed cleanup while players remain near the wreck.
- Added salvage barrels containing materials and Create Aeronautics components.
- Added levitite recovery: guaranteed with Silk Touch or a 25% chance without it; explosion destruction does not drop it.

### Compatibility and fixes

- Added required compatibility metadata for Sable 2.0.3+, Create Aeronautics 1.3.0+, and TaCZ 1.1.8+.
- Fixed cargo generation writing into non-barrel machine inventories.
- Fixed raid NPCs naturally despawning and leaving raids permanently incomplete.
- Preserved raid NPC tracking across chunk unloads while correctly removing killed or discarded NPCs.
- Changed raider guns and armor from guaranteed drops to fixed difficulty-based drop chances.
- Added a 60-80% chance for raiders to drop TaCZ 5.56x45 ammunition, with larger stacks on higher difficulties.
