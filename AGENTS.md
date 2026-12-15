# Repository workflow

By default, commit and push completed changes to the current branch’s upstream after verification, unless the user asks otherwise. Include only changes made for the task.

For completed RPE 11 app changes, also publish a new GitHub release with the signed release APK and SHA-256 checksum by default, unless the user asks otherwise. Increment the Android version code and version name, run the unit tests and release build, verify the original signing certificate and package ID, and check the published asset digest. Never publish the keystore or substitute another signing key. Documentation-only and workflow-only changes do not need an app release.
