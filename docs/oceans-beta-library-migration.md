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

The required-update UI should only be activated after the upgrade or recovery path is verified. The initial beta requires an existing distribution route to obtain a build containing the updater.
