# SS2 Build Studio

Android Gradle project with a GitHub Actions workflow that builds a debug APK.

## Build APK with GitHub Actions
1. Create a GitHub repository.
2. Upload the contents of this ZIP to the repository root.
3. Open **Actions** → **Build SS2 Build Studio APK**.
4. Run **Build workflow** (or push a commit to `main`).
5. Open the successful run and download the `SS2-Build-Studio-APK` artifact.

## Current implementation
- Android ZIP picker and safe ZIP extraction.
- Basic Gradle project root detection.
- UI fields for app label, output filename, version and application ID.
- Dark charcoal / gold Compose interface.

## Important limitation
This starter version does **not yet execute Gradle builds for imported projects on the phone**, and the customization fields are not yet wired to rewrite the imported project. The GitHub Actions workflow builds this Studio app itself. The local Gradle runtime, project rewriting, icon generation, and APK signing workflow are subsequent engineering milestones.
