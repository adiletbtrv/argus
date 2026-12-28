# Contributing to Argus

Use [Issues](https://github.com/adiletbtrv/argus/issues) to report a problem or propose a change. Include the affected part of the project, what you expected, and how to reproduce it. For device reports, specify the Android version, board or module revision, and whether the app used real Bluetooth or simulation. Remove device identifiers and personal information from logs.

## Open a pull request

1. Start from `main` and keep the pull request focused on one change.
2. Use English Conventional Commits, for example `fix(web): preserve the selected language`.
3. Describe what changed, link the issue and list the checks you ran. Add before-and-after screenshots for a visual change.
4. Request a review from the team responsible for that area. The [project board](https://github.com/users/adiletbtrv/projects/1) tracks ownership and status.

## Verify your change

- **Web.** From `3d-visualization/`, run `npm ci`, `npm run typecheck`, `npm test`, `npm run build` and `npm run build:offline`. For copy changes, check English, Кыргызча and Русский on the landing page and both simulator views. Verify that narration and its transcript still match.
- **Android.** From `android/`, run `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleDebug` (use `gradlew.bat` on Windows). Use a device for Bluetooth or instrumentation checks.
- **Firmware.** Run the [C++ direction tests](.github/workflows/android-ci.yml) and update the [pin map](docs/pinout.md) and [behavior table](docs/truth_table.md) when the contract changes.
- **Repository.** From the root, run `python -m unittest discover -s scripts -p "test_*.py" -v` and `python scripts/check_repo_standards.py`.

Share measured pass or fail results separately from planned work. For hardware changes, include the test setup and link the bench notes.
