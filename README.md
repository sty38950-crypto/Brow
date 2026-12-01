# LightBrowser

Navegador ligero para Android y Fire TV con bloqueo de anuncios integrado. Basado en **WebView del sistema** (~8-12 MB APK).

## Características

- **Bloqueo de anuncios**: EasyList embebida + actualización automática (WorkManager 24h)
- **Bloqueo cosmético**: Filtros EasyPrivacy inyectados vía JavaScript
- **Fire TV optimizado**: Leanback `BrowseSupportFragment`, navegación D-pad, banner 320x180
- **Mobile UI**: BottomNavigationView, barra de URLs con búsqueda, FAB recargar
- **Privacidad**: DoH (Cloudflare/Google/Quad9/NextDNS), cookies 3rd-party off, modo escritorio
- **Descargas**: Integración con `DownloadManager` del sistema
- **Sin dependencias pesadas**: Solo AndroidX + WebView del sistema

## Compilar

```bash
# Requisitos: JDK 17, Android SDK 34
./gradlew assembleRelease
# APK en: app/build/outputs/apk/release/app-release-unsigned.apk
# AAB en: app/build/outputs/bundle/release/app-release.aab
```

## GitHub Actions

- **Push a main**: Build debug/release APK + AAB (artifacts 30 días)
- **Tag `v*`**: Crea Release en GitHub con APK/AAB firmados (si hay keystore en secrets)

### Secrets necesarios para firmar

| Secret | Descripción |
|--------|-------------|
| `KEYSTORE_BASE64` | `base64 -w0 keystore.jks` |
| `KEYSTORE_PASSWORD` | Password del keystore |
| `KEY_ALIAS` | Alias de la key |
| `KEY_PASSWORD` | Password de la key |

## Instalar en Fire TV

```bash
adb connect <ip-fire-tv>
adb install app-release.apk
# Aparece en "Tus apps y canales" con banner Leanback
```

## Estructura

```
app/
├── blocklist/BlocklistManager.kt    # EasyList/EasyPrivacy + WorkManager
├── prefs/Prefs.kt                   # DataStore/SharedPreferences
├── webview/AdBlockWebViewClient.kt  # Intercept requests + cosmetic JS
├── ui/
│   ├── MainActivity.kt              # Mobile
│   ├── TvMainActivity.kt            # Fire TV (Leanback)
│   ├── SettingsActivity.kt
│   └── DownloadsActivity.kt
└── res/                             # Layouts, menus, drawables, XML
```

## Listas de bloqueo

- **Dominios**: ~100 entradas (EasyList básico embebida)
- **Cosméticos**: ~20 selectores CSS (EasyPrivacy básico)
- **Actualización**: WorkManager cada 24h + BOOT_COMPLETED

---

**Licencia**: MIT