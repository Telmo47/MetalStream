# 🎸 MetalStream

**MetalStream** é uma aplicação Android nativa em **Kotlin + Jetpack Compose** ligada a um backend minimalista em **.NET**, construída **100% via linha de comandos (sem depender do Android Studio)** para ouvires a tua própria biblioteca de música sem anúncios.

---

## ✨ Funcionalidades Implementadas

- **Backend C# (.NET Minimal API):**
  - Leitura automática de ficheiros de áudio (`.mp3`, `.wav`, `.flac`, `.m4a`) a partir da pasta local `Music/`.
  - Extração de metadados ID3 (título, artista, álbum e duração) com `TagLibSharp`.
  - Streaming de áudio com suporte a **HTTP `206 Partial Content` (Range Requests)** para *buffering* progressivo e *seek* instantâneo.
- **App Android Nativa (Kotlin + Jetpack Compose):**
  - Interface **Dark Theme** por defeito construída com Material 3.
  - Consumo da API REST local com **Retrofit 2 + Gson**.
  - Motor de áudio **AndroidX Media3 (`ExoPlayer`)** a correr num **`MediaSessionService` (`PlaybackService`)** para reprodução contínua em segundo plano, com controlo na barra de notificações e ecrã de bloqueio.
  - Barra de progresso interativa em tempo real, *seek* e avanço automático de faixa.

---

## 🗂️ Estrutura do Projeto

```text
MetalStream/
├── backend/
│   └── MetalStream.Api/        # Web API minimalista em .NET 10
│       ├── Music/              # Pasta local onde colocar os ficheiros MP3 (ignorada pelo Git)
│       └── Program.cs          # Endpoints /api/songs e /api/songs/{id}/stream
└── android/
    ├── app/
    │   └── src/main/java/com/metalstream/app/
    │       ├── MainActivity.kt      # Ponto de entrada da app
    │       ├── PlayerScreen.kt      # UI Jetpack Compose + gestão de estado
    │       ├── MetalPlayer.kt       # MediaController ligado ao serviço de áudio
    │       ├── PlaybackService.kt   # MediaSessionService em segundo plano
    │       ├── MetalStreamApi.kt    # Cliente Retrofit
    │       └── Song.kt              # Modelo de dados da faixa
    ├── gradle/libs.versions.toml    # Catálogo de dependências
    ├── gradlew / gradlew.bat        # Gradle Wrapper (compilação CLI)
    └── build.gradle.kts
```

---

## 📋 Pré-requisitos

- **.NET SDK** (10.0+)
- **JDK 21** (configurado em `android/gradle.properties` via `org.gradle.java.home`)
- **Android SDK** (configurado em `android/local.properties` com `sdk.dir=...`, ficheiro local não versionado)
- **ADB** (`platform-tools`) para instalar e depurar num telemóvel via USB ou emulador

---

## 🚀 1. Como correr o Servidor C# (Backend)

1. Coloca os teus ficheiros de música (`.mp3`, `.wav`, `.flac`, `.m4a`) dentro de:
   ```text
   backend/MetalStream.Api/Music/
   ```
2. Inicia a API na raiz do repositório:
   - **Para testar apenas no PC ou Emulador Android:**
     ```powershell
     dotnet run --project backend/MetalStream.Api
     ```
   - **Para testar num telemóvel físico na mesma rede Wi-Fi:**
     ```powershell
     dotnet run --project backend/MetalStream.Api --urls "http://0.0.0.0:5002"
     ```
     *(Aceita o pedido da Firewall do Windows para redes privadas, se aparecer).*

3. **Endpoints disponíveis:**
   - `GET /api/songs` — Devolve a lista em JSON com metadados e `streamUrl` de cada música.
   - `GET /api/songs/{id}/stream` — Serve o áudio em streaming binário com suporte a `Accept-Ranges: bytes`.

---

## 📱 2. Como compilar e instalar a App Android (via CLI)

1. **Configura o endereço do servidor** em `android/app/src/main/java/com/metalstream/app/MetalStreamApi.kt` (`BASE_URL`):
   - **Emulador Android:** `http://10.0.2.2:5002/`
   - **Telemóvel físico (Wi-Fi):** `http://<IP_LOCAL_DO_TEU_PC>:5002/` (ex.: `http://192.168.1.70:5002/`)

2. **Compila o APK de Debug sem abrir o Android Studio:**
   ```powershell
   cd android
   .\gradlew assembleDebug
   ```
   O APK é gerado em: `android/app/build/outputs/apk/debug/app-debug.apk`.

3. **Instala diretamente no telemóvel ligado por USB** (com Depuração USB ativa):
   - Compilar e instalar num só comando:
     ```powershell
     .\gradlew installDebug
     ```
   - Ou instalar um APK já compilado com `adb`:
     ```powershell
     adb devices
     adb install -r app\build\outputs\apk\debug\app-debug.apk
     ```

---

## 🛠️ Stack Tecnológica

| Camada | Tecnologia |
| :--- | :--- |
| **Backend** | C# / ASP.NET Core Minimal API (.NET 10), `TagLibSharp` |
| **Mobile UI** | Kotlin, Jetpack Compose, Material 3 |
| **Rede** | Retrofit 2, Gson |
| **Áudio & Background** | AndroidX Media3 (`media3-exoplayer`, `media3-session`) |
| **Build** | Gradle Wrapper (CLI), Version Catalog (`libs.versions.toml`) |
