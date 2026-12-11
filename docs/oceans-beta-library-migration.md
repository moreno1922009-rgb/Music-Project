# Preserving the Oceans 0.5.0 beta library

The distributed `app-universal-foss-debug.apk` inspected for this migration has these package identifiers:

- Application ID: `app.oceans.music.next.debug`
- Version code: `77`
- Version name: `0.4.0-beta.2` (the internal name of the distributed beta)
- APK SHA-256: `c3e67da9c7363626d26f2d6f18e9e3ee4289cc0394fb025eb43e59899373a4b4`
- APK Signature Scheme v2 certificate SHA-256: `f4893c3867bc475f8d8da6e5b4f8e9cd66c9ea964cdd818332d70b0713eea701`

## Upgrade test before distribution

1. On a test device, install the distributed APK and populate the library with songs, favorites, and multiple playlists. Record playlist order and include a local track to check handling of device-specific files.
2. Build a candidate with the same application ID, a version code greater than 77, and a signing certificate compatible with the installed APK. Compare certificates with Android SDK `apksigner verify --print-certs` on both APKs.
3. Install the candidate over the beta. Confirm songs, favorites, playlists and ordering are intact before sign-in. Sign in, then verify that the same collection is restored on a second device without duplicates. Repeat with a pre-existing remote library and a disconnected device.
4. Test the backup and restore paths separately. If the signing key is unavailable, validate backup from the installed beta and restore into the new build before distributing migration instructions. Keep the old installation and the backup until the restored library is verified.

The current debug workflow creates a new keystore per job. A new debug key cannot sign a compatible update just because it uses the same debug certificate name. Keep stable distribution signing separate from throwaway CI builds.

The beta branch points to `5f45cff08408c9b54a458dba22d98988de0f3af6`. Its [Actions run](https://github.com/moreno1922009-rgb/Music-Project/actions/runs/48689908597) lists the universal debug artifact `16476172542`. Compare the APK inside that artifact with the SHA-256 above before treating it as the exact distributed binary. A code match or an artifact name alone does not establish its signing identity.

The required-update UI should only be activated after the upgrade or recovery path is verified. The initial beta requires an existing distribution route to obtain a build containing the updater.

## Recovery options found in the beta

The Oceans settings page opens **Importar y sincronizar**. That screen exposes a Mochy CSV export, and its import providers screen accepts the corresponding file. The exporter includes liked songs and playlists with tracks in playlist order, including empty playlists. Its schema omits saved songs that are neither liked nor in a playlist, playlist descriptions and covers, and audio files. Local tracks can be matched by metadata rather than restored as the original file. Therefore CSV is a fallback for playlists and likes, not proof of a complete migration.

The separate full-backup code archives the SQLite database and settings after requesting a checkpoint. Its restore routine replaces the destination database and settings. Validate the backup and restore on an isolated device or emulator with the distributed APK and a candidate build, and keep the original installation plus the backup until verification passes. Confirm whether the exact distributed build exposes the full-backup screen to Oceans users before choosing this route. Test a library-only track, a liked track, an empty playlist, a playlist with ordered tracks, and a local file.

No matching-keystore candidate was found among the available workspace, library search, or GitHub Actions artifact names. This does not cover personal machines or private secret storage.

## Release assets for the in-app updater

Once the upgrade or recovery test passes, use a stable release tag such as `v0.6.0`. Attach only the APKs built from that tag. For the beta-compatible package, the updater selects `Oceans-v0.6.0-arm64-debug.apk` or `Oceans-v0.6.0-universal-debug.apk`. For an official package without the `.debug` suffix, use the same filenames without `-debug`. Keep the package ID and signing certificate stable within each distribution. Oceans Prueba uses its own `.fast` package and does not receive these notices.

The download is verified before Oceans opens Android's package installer. The update remains optional until the library migration is verified on Android.
