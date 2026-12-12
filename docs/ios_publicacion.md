# iOS sin Mac: cómo subir Kinety a TestFlight

Compilación en la nube con Codemagic, firma automática con la API de App Store Connect y pruebas en el iPhone con TestFlight (solo pruebas internas). Mismo método que con IPER.

## Valores de Kinety

| Qué | Valor |
|---|---|
| Bundle ID | `com.seally.kinety`, el mismo que Android (App ID «Kinety iOS») |
| App en App Store Connect | «Kinety» («Kinety App» si está tomado), SKU `kinety-ios`, idioma español |
| Repositorio | `ByChriis15/kinety-mobile` (cuenta personal), rama `feat/ios-kmp` |
| Workflow de Codemagic | `ios-testflight` («iOS → TestFlight») en `codemagic.yaml` |
| Integración en Codemagic | `IPER Codemagic` (la que ya existe) |
| Variables en Codemagic | grupo `ios_signing`: `CERTIFICATE_PRIVATE_KEY`; grupo `kinety_env`: `KINETY_API_URL` y `CLERK_PUBLISHABLE_KEY` |
| Clave privada del certificado | `C:\Macally\iper_ios_signing\` (la misma de IPER; nunca se sube ni se comparte) |
| Grupo de pruebas internas | «Equipo» |

## Pasos

### A. Proyecto (hecho en la rama `feat/ios-kmp`)
1. **Código compartido** en el módulo `shared` (Kotlin Multiplatform + Compose Multiplatform 1.10):
   - `commonMain`: todas las pantallas, ViewModels, modelos, repositorio y clientes de la API, iguales para Android e iOS.
   - `androidMain` / `iosMain`: solo lo que depende del sistema (red, archivos, inicio de sesión, selector de archivos, barra de estado).
   - La red usa Ktor, el JSON una capa compatible con `org.json` y la base local `androidx.sqlite`. En Android se conservan el mismo archivo de base de datos y las mismas preferencias, así que nadie pierde la sesión al actualizar.
2. **App Android** (`app`): igual que antes, ahora usa `shared`. Sigue publicándose en Google Play con GitHub Actions desde `main`.
3. **App iOS** (`iosApp`):
   - `project.yml`: el proyecto de Xcode descrito para XcodeGen. Codemagic genera el `.xcodeproj` en cada build; no se guarda en el repo.
   - Bundle ID `com.seally.kinety`, nombre «Kinety», solo iPhone y en vertical, iOS 16 o superior.
   - Ícono de 1024 px sacado del ícono de Android.
   - `Info.plist` con el esquema `kinety://` para la vuelta del inicio de sesión, y `ITSAppUsesNonExemptEncryption = NO`, así Apple no pregunta por el cifrado en cada compilación.
   - `PrivacyInfo.xcprivacy`: manifiesto de privacidad obligatorio.
4. **`codemagic.yaml`**, workflow `ios-testflight`:
   - Escribe `KINETY_API_URL` y `CLERK_PUBLISHABLE_KEY` en el `Info.plist`.
   - Toma la versión de `version.properties` (la misma de Android) y usa el número de build de Codemagic.
   - Genera el proyecto, compila el código Kotlin, firma y sube a App Store Connect.
   - Se dispara con cada push a `feat/ios-kmp`.
5. **Qué cambia en iOS frente a Android (por ahora):**
   - **Revisión en vivo:** muestra un aviso y pide usar Android o la web. El video en vivo (WebRTC) falta en iOS.
   - **Inicio con Google o GitHub:** se abre en una hoja de Safari dentro de la app (`ASWebAuthenticationSession`) y vuelve sola.

### B. Apple
1. **Identificador de la app:** developer.apple.com → Certificates, Identifiers & Profiles → Identifiers → «+» → App IDs → App.
   - Descripción `Kinety iOS`.
   - Bundle ID **explícito** `com.seally.kinety`.
   - Sin capacidades por ahora (Sign in with Apple se agrega después, para publicar).
2. **App en App Store Connect:** Apps → «+» → Nueva app.
   - Plataforma iOS, nombre «Kinety», idioma español, Bundle ID `com.seally.kinety`, SKU `kinety-ios`, acceso ilimitado.
   - El nombre debe ser único en toda la App Store. Si «Kinety» está tomado, usar «Kinety App».
3. **Grupo interno:** dentro de la app → TestFlight → Pruebas internas → «+» → grupo «Equipo», con tu usuario dentro.

### C. Codemagic
1. Add application → GitHub → repositorio `ByChriis15/kinety-mobile`, como proyecto **Kotlin Multiplatform / otro** (no Flutter).
   - Si el repo no aparece: dar acceso a la GitHub App de Codemagic a ese repo (GitHub → Settings → Applications → Installed GitHub Apps → Codemagic → Configure → Repository access).
2. Integración: no se crea; se usa la existente `IPER Codemagic`.
3. En la app → Environment variables, todas marcadas como **Secret**:

   | Variable | Grupo | De dónde sale |
   |---|---|---|
   | `CERTIFICATE_PRIVATE_KEY` | `ios_signing` | Todo el archivo `C:\Macally\iper_ios_signing\ios_distribution_private_key`, incluidas las líneas BEGIN/END |
   | `KINETY_API_URL` | `kinety_env` | URL pública del backend, la misma que usa Android, sin barra final |
   | `CLERK_PUBLISHABLE_KEY` | `kinety_env` | Panel de Clerk → la app de Kinety → Configure → API keys → Publishable key, de la misma instancia que usa Android |

   Los secretos de GitHub Actions no se pueden volver a leer después de guardados, y en esta PC no hay `.env` (solo `.env.example`).
4. **Clerk:** comprobar en el panel que `kinety://oauth-callback` está permitido como redirect de app nativa (Configure → Native applications). Android ya lo usa.
5. **Primer build** (cuando la sesión principal avise que el código y `codemagic.yaml` están en `feat/ios-kmp`): Start new build → rama `feat/ios-kmp` → `iOS → TestFlight`.
   - Los siguientes se disparan con cada push a `feat/ios-kmp`. No con `main`: `main` publica en Google Play con GitHub Actions.
   - Si el push no dispara el build («No deliveries yet»), pulsar **Update webhook** en la pestaña Webhooks de la app.

### D. iPhone
1. TestFlight ya está instalado con tu Apple ID.
2. Cuando la compilación sale de «Procesando» (5–15 min), asignarla al grupo «Equipo» si no se asignó sola.
3. El cumplimiento de exportación ya va respondido en el `Info.plist`. Si Apple lo pregunta igual: solo cifrado estándar (HTTPS).
4. Instalar desde TestFlight.

## Qué no se repite

**Ya existe de IPER y se reutiliza:**
- El Apple Developer Program.
- La clave de la API (el `.p8`).
- La integración `IPER Codemagic` en Codemagic.
- La clave privada del certificado: el mismo certificado de distribución sirve para todas las apps de la cuenta.
- Tu usuario de pruebas aceptado en App Store Connect.
- TestFlight en el iPhone.

**En cada versión nueva de Kinety solo hace falta:**
1. Push a `feat/ios-kmp` (o **Start new build**). Codemagic compila y sube solo.
2. Esperar el procesado de Apple, asignar la compilación al grupo si hace falta y actualizar en TestFlight.

## Límites y cuidados
- **Codemagic gratis:** 500 minutos de macOS al mes, compartidos con IPER. Si se acaban, no cobra: espera al mes siguiente. No activar «Enable subscription».
  - Los builds de Kotlin Multiplatform suelen tardar bastante más que los de IPER; revisar la duración del primero.
- **Las compilaciones de TestFlight caducan a los 90 días.**
- **Testers externos** (personas fuera del equipo):
  1. Quitar `testFlightInternalTestingOnly` del `codemagic.yaml`.
  2. Crear un grupo en External Testing y llenar Test Information, con un usuario de prueba si la app pide login.
  3. Pasar la revisión Beta de Apple, que la primera vez tarda alrededor de un día.
  4. Invitar por correo o por enlace público.

  No agregarlos en «Usuarios y acceso».
- **Si un build falla en Codemagic:** descargar el log del paso que falló (o copiar el final) y pasárselo a la sesión de código. Lo más probable en el primero es el paso «Compilar IPA», porque es la primera vez que se enlaza en una Mac.
- **Publicación en la App Store**, pendiente:
  - Sign in with Apple (la app ofrece Google y GitHub, regla 4.8).
  - Revisión en vivo con video en iOS.
  - Guardar los tokens de sesión en el Llavero de iOS (hoy van en un archivo de preferencias, igual que en Android).
  - Ficha completa: textos, capturas, ícono de 1024 px y URL de soporte.
  - Política de privacidad y cuestionario de privacidad.
  - Cuenta demo para el revisor.
  - Eliminar cuenta dentro de la app (regla 5.1.1 v de Apple).
  - Revisión de 1 a 3 días.
- **Una Mac no es obligatoria.** Sirve para depurar en el simulador y ver logs; Codemagic puede seguir publicando.
- **Nunca** pegar en un chat el `.p8`, la clave privada, contraseñas ni valores de secretos.
