# mpvP7 revision 12 • Stremio API test build

Based on mpvEx 1.3.1 (2afbe2fd039bd68eb2001849bc09247dedb05893), application ID app.marlboroadvance.pad7x, build 1422. Android ARM64 only. Retains the upstream license. Personal build with an independent signing key. The upstream version name still reads 1.3.1.

## Copy video link

Revision 11 replaces the settings-only component that crashed the player menu in r10 with a Material text button. For that crash, restart the app and install this update. Keep the database intact.

Open **⋮ → Copy video link** during playback. A tap requests a one-byte range from the current HTTPS URL, following up to five HTTPS redirects. It checks for a successful video, audio or binary response on a different host. The destination can be on any CDN. The app preserves its signed query parameters, checks for common credential markers and rejects reflected Torrentio and Comet keys. Keep signed file links private. They may expire, depend on the originating IP or count against your quota.

The player leaves the clipboard unchanged on failure, local streams, proxy-only responses, unredirected or same-host downloads and playlist changes. Earlier builds copied the original add-on address. If you shared it, rotate the Premiumize key and reconfigure your add-ons.

## Setup

Install over r11. Open **Preferences → Advanced → Stremio sync** or hold the launcher icon and choose Stremio sync. Use the same account as in Stremio. Enter your email and password or leave email empty to use a session key. Opening settings checks the saved session with Stremio and shows your email or account ID. An unsuccessful check leaves the saved session intact.

**Switch account** verifies the new session and library access before replacing the current session. Signing in turns on API sync. **Pause sync** keeps your login and stops direct API sync. **Sign out** removes the local session only. These controls cannot cancel a request already sent. Close playback before changing accounts and reopen from Stremio afterwards. Changing the account in Stremio does not automatically change it in mpvP7.

Only the session key is saved, encrypted using Android Keystore AES-GCM in the private no-backup directory. Do not send credentials, full playback URLs or exported logs to others. For troubleshooting filter the log to Pad7Sync. Use only trusted scripts and configurations. The standard APK can request shared storage access and retains upstream update UI. Avoid replacing it with upstream updates.

Choose mpvP7 as the external player in Stremio Android Mobile. Launches from com.stremio.one with API mode enabled prefer a valid API offset for the same movie or episode, including zero. For missing, completed (95 percent or more), mismatched or unavailable cloud progress use the incoming position (including zero), then startfrom if position is absent, otherwise zero. mpvEx local history can still be saved. It does not supply the initial seek. R3 checkpoint logic has been removed. Old r3 local checkpoints are ignored. The API session returns a canceled result without timing extras even when matching or network access fails. Other callers and disabled mode use upstream result and resume handling. The singleTop launch setting remains to support activity results. ShaderSync still imports the selected shaders folder. The optional profile lives in pad7/Pad7Sync.

## Revision 8
Remember the cloud offset at launch separately from later checkpoints. After a verified exit save, a delayed check can recover an exact rollback to the positive launch offset on the same episode with an unchanged watch count and a change greater than three seconds. The usual one-retry limit applies. A deliberate return by a different viewer to that exact point is indistinguishable and may be overwritten. Immediate relaunch or process termination can interrupt the check.

A local replay with simulated playback, timers and server responses reproduced the 100017 to 20020 to 24983 to 100017 ms sequence. The retry restored 24983 ms on reopen. A one-millisecond difference from launch, another episode, a changed watch count and a second change during recovery all prevented that retry. No live Android validation of r8.

## Revision 7
A jump over four seconds triggers a checkpoint after about one second of settled playback. On normal exit with eligible progress the player pauses and waits for an independent cloud read before returning, for up to four seconds. The API must acknowledge the write. The guarded retry can run before exit and remains limited to one per submitted position. The delayed check still runs when the process survives. A verified foreground read followed by a different offset indicates that the stored position changed again. Failure logs include the exception class or numeric server error. Filter logs by Pad7Sync to avoid sharing private streaming links.

Local tests passed for simulated rollbacks from 320987 and 283033 ms to 95012 ms, a failed read, duplicate Back, timeout and a conflicting position. Android UI and server behavior remain unverified for this revision.

## Revision 6
The immediate save remains. If the read-back differs after 1.8 seconds, wait another 1.1 seconds and fetch the item again. If it has caught up, confirm without a write. Allow one retry for an unchanged previous version or up to 250 ms of drift from the previous positive offset for the same video when the intended change exceeds 3 seconds and the watch count is unchanged. Rebuild the update from the newly fetched row. This heuristic may override another client near that exact point. A different episode, changed position outside the tolerance, or completion does not qualify. Verify the retry once more. A new launch or update cancels superseded checks. Allow about 8 seconds after exit to observe the results. No guarantee if the process is killed or a different device writes later.

## Revision 5
Cloud lookup starts before file load. If it is still pending at file load, wait up to three more seconds, pausing if playback was running. If a differing valid position arrives after this deadline, keep playing from the fallback but suspend writes for this session. A deliberate restart from the Stremio UI can be overridden by saved API progress. Seek to the desired position in mpvP7.

A read-back is scheduled 1.8 seconds after a successful update. It can be superseded by another update or launch, or lost on process termination. The check compares episode and position, not the cause of any mismatch. An actualMs value of -1 indicates unavailable or mismatched state. Further writes stop on a confirmed mismatch. This cannot prevent another client overwriting progress later. The lookup and verification each fetch the library.

Title matching keeps IMDb priority, adds accent, ampersand, apostrophe, parenthesized-year and release tag normalization, and requires a unique normalized title for ID-less matching. No fuzzy writes.

## Account writes

The Java port draws on StremioVideoSync's stremio_api.py, watched_bitfield.py and stremio_vlc_sync.py. It uses api.strem.io login, datastoreGet and datastorePut with libraryItem. It may query v3-cinemeta.strem.io with the media type and IMDb ID for metadata and episode order. It sends no account credential to Cinemeta. It reads the full library at setup, at session start and before updates, which can use significant data on large accounts.

For a matching session the worker sends progress approximately every 15 seconds while playing and on pause and normal exit. Startup needs two valid samples with at least 300 ms of movement. An immediate exit before playback starts does not write. The app marks completion at 95 percent and counts it once per session. A missing or unreadable episode index leaves the existing watched bitfield alone. A rewind moves the offset back without erasing watch history. Queued work is serialized and superseded updates are skipped. A changed remote progress signature stops writes for that session. This is a read-before-write guard, not an atomic server transaction. Other clients can still write concurrently, including Stremio itself. There is no durable offline queue. Failed connections and Android killing the process can lose a final update.

The target is one externally launched video at a time. Supports IMDb media IDs and SxxExx episode names or explicit IMDb episode IDs. A unique normalized library title can be used without an ID. Unresolved or ambiguous matches are skipped. New temporary rows require an IMDb ID and known media type. Fuzzy search, redirect scraping, profile selection, playlists and multiple simultaneous windows are outside this build.

## Verify

Use a test title. Start at zero with an existing local history entry. Verify the start, advance, play 20 seconds, pause, exit and check the same account on a second device. Repeat after a rewind. Check Pad7Sync for r9 source, observedMs, matched, submitted or complete, and verify. A saved log means the API returned success. The second device verifies the resulting library state. Check that a local file keeps upstream resume behavior.

Offline fixture and handoff tests use JDK 21, Python 3 and org.json 20250517 (SHA-256 3ea61b2a06e31edf1c91134fe9106b0ebb16628be169f3db75bc7a2b06b45796).

    python3 pad7/tests/test.py /path/to/json-20250517.jar

## Build

Use JDK 21, Android SDK 37 with build-tools 37.0.0, Bash, Python 3, curl, unzip and sha256sum. Set ANDROID_HOME and put Java on PATH. The packaging script fetches and checks the specific upstream APK, mpv library and Apktool. Keep the existing keystore for upgrades. Neither signing material nor Stremio credentials are included.

    export P7_KEYSTORE=/absolute/path/to/mpvP7-signing.p12
    read -rs P7_PASSWORD
    export P7_PASSWORD
    bash pad7/tools/build.sh mpvP7-r12-arm64.apk
    unset P7_PASSWORD

The delivered build used this release overlay with Android 35 compile stubs and javac source/target 8, D8 and build tools 37. It preserves the upstream native libraries. The Gradle source has corresponding hooks for development but the full Gradle build was not tested. Compiled APK hooks, version, alignment and signing verified. No physical tablet or live account test.

APK SHA-256 11e0d4b238abc40f4e08a466cecef6a54fc0f781796c6c4ae5c22cda72c8d780
