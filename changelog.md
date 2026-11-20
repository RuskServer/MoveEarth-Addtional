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
- Verified one quoted treasury payment and one owned/core-bound Sable body, including repeated confirmation and restart.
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
