#!/bin/sh
set -eu

ROOT="${CI_PRIMARY_REPOSITORY_PATH:?Falta la ruta del repositorio}"
: "${KINETY_API_URL:?Configura KINETY_API_URL en Xcode Cloud}"
: "${CLERK_PUBLISHABLE_KEY:?Configura CLERK_PUBLISHABLE_KEY en Xcode Cloud}"
PLIST="$ROOT/iosApp/iosApp/Info.plist"
/usr/libexec/PlistBuddy -c "Set :KinetyApiUrl ${KINETY_API_URL%/}" "$PLIST"
/usr/libexec/PlistBuddy -c "Set :ClerkPublishableKey ${CLERK_PUBLISHABLE_KEY}" "$PLIST"

if [ -n "${CI_TAG:-}" ]; then
  VERSION_NAME="${CI_TAG#v}"
else
  VERSION_NAME=$(grep '^VERSION_NAME=' "$ROOT/version.properties" | cut -d= -f2 | tr -d '[:space:]')
fi
BUILD_NUM="${CI_BUILD_NUMBER:-1}"
PBXPROJ="$ROOT/iosApp/iosApp.xcodeproj/project.pbxproj"
sed -i '' "s/MARKETING_VERSION = .*;/MARKETING_VERSION = ${VERSION_NAME};/g" "$PBXPROJ"
sed -i '' "s/CURRENT_PROJECT_VERSION = .*;/CURRENT_PROJECT_VERSION = ${BUILD_NUM};/g" "$PBXPROJ"

chmod +x "$ROOT/gradlew"
HOMEBREW_NO_AUTO_UPDATE=1 brew install openjdk@21

