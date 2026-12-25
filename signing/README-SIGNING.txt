QuitSmoke release signing
=========================

Keystore: signing/quitsmoke.canghai.space.jks
Alias:    quitsmoke.canghai.space
Password: see ../keystore.properties (same password for store and key)

Build a signed release APK:
  gradle assembleRelease
  (build.gradle.kts reads ../keystore.properties)

WARNING
- Back up the .jks and its passwords somewhere safe and offline.
- Every future update that should replace this installation must be signed
  with this same key. Losing it means users must uninstall/reinstall and
  will lose access to the app's private data unless they export a backup.
- This key was generated for the QuitSmoke delivery. It is not a Play/App
  Store upload credential. For public distribution, use your own guarded
  release keystore or this one with appropriate secret management.
