#!/bin/sh
set -eu

ROOT="${CI_PRIMARY_REPOSITORY_PATH:?Falta la ruta del repositorio}"
: "${KINETY_API_URL:?Configura KINETY_API_URL en Xcode Cloud}"
: "${CLERK_PUBLISHABLE_KEY:?Configura CLERK_PUBLISHABLE_KEY en Xcode Cloud}"
PLIST="$ROOT/iosApp/iosApp/Info.plist"
/usr/libexec/PlistBuddy -c "Set :KinetyApiUrl ${KINETY_API_URL}" "$PLIST"
/usr/libexec/PlistBuddy -c "Set :ClerkPublishableKey ${CLERK_PUBLISHABLE_KEY}" "$PLIST"
chmod +x "$ROOT/gradlew"
HOMEBREW_NO_AUTO_UPDATE=1 brew install openjdk@21

