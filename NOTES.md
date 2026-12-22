# HomePlay Cinema — Legacy 1.2

## Português

Última versão anterior ao DLNA: Android TV 1.2-visual-pipoca (12) e servidor Python HomePlay 1.5.0. O cliente transmite uma busca UDP 8098 assinada na resposta, recorre ao host salvo ou configurado e abre uma sessão HTTP na TCP 8097. O problema intermitente após reinício está documentado em [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md). Esta cópia preserva a lógica de reconexão, não tenta corrigi-la.

Em `config.local.json`, troque `server_ip` pelo IPv4 do PC (`192.0.2.10` é ilustrativo) e `media_dir` pela pasta de teste, com barras `/`. O padrão `bind` é `127.0.0.1`, só local. Para reproduzir na TV em LAN privada isolada, restrinja previamente o firewall ao executável em uso, ao IP da TV, TCP 8097 e UDP 8098. Só então configure `bind` como `0.0.0.0` e reinicie o servidor. Não redirecione portas para a internet. O HTTP não usa TLS; as URLs de mídia e miniaturas não exigem sessão. Use apenas arquivos de teste.

Gere o pareamento uma vez na mesma pasta usada pelo servidor e pelo build. Ele não é a chave de assinatura Android. O APK contém a chave de pareamento: nunca o publique. Não reutilize segredos de outra instalação. Mudanças no IPv4 padrão ou no pareamento exigem recompilar. O servidor histórico inclui rotas de jogos, não usadas pelo Cinema; não configure `private/games.json`. Não há jogos nem catálogo incluídos.

### Preparação no Windows

Windows 11, Python 3.10+ (biblioteca padrão), JDK 17, Android SDK Platform 35, Build-Tools 35.0.0 e Platform-Tools (ADB), Android TV API 26+ com depuração autorizada. Não requer Gradle.

Opcional: `media-runtime/ffmpeg.exe` para miniaturas e `ffprobe.exe` para a rotina de compatibilidade. A listagem usa reprodução direta.

PowerShell na raiz extraída. Ajuste os dois caminhos do SDK/JDK e mantenha as três variáveis a cada nova sessão. Execute a criação da chave apenas na primeira vez. Digite a senha local nos prompts do keytool e do build; não a salve no código.

```powershell
$env:JAVA_HOME = 'C:\Tools\jdk-17'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
python --version
javac -version
New-Item -ItemType Directory -Force private\HomePlay | Out-Null
if (!(Test-Path config.local.json)) { Copy-Item config.example.json config.local.json }
notepad config.local.json
keytool -genkeypair -keystore private/dev.p12 -storetype PKCS12 -alias cinema -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=HomePlay Dev"
python settings.py --init
```

### Testar, compilar e executar

Use uma única TV de teste já autorizada em `adb devices`. O pacote público `org.example.homeplay.cinema.legacy` é separado da instalação original. Execute os comandos ADB apenas se quiser instalar na TV de teste.

```powershell
python test_controls.py
python test_library.py
python build.py
python homeplay_server.py
```

Mantenha o servidor aberto. Em outro PowerShell na raiz, repita as três linhas de ambiente e execute:

```powershell
Invoke-RestMethod http://127.0.0.1:8097/api/health
adb devices
adb install -r private/Cinema-legacy.apk
adb shell am start -n org.example.homeplay.cinema.legacy/.MainActivity
```

Ctrl+C encerra o servidor em primeiro plano. `HomePlay-Media.cmd` é uma alternativa manual com `pythonw.exe` no PATH; não instale uma tarefa para o teste. Não inicie dois servidores.

### Estrutura

- Raiz: `MainActivity.java`, controles, tema, dimensionamento e testes Java; `AndroidManifest.xml`, `settings.py`, `config.example.json` e `build.py` (javac, D8, AAPT2, zipalign e apksigner).
- `homeplay_server.py`: servidor. `test_library.py`: sessão, catálogo e legendas em loopback. `test_controls.py`: testes Java.
- `res/`: temas, diálogo, ícone e banner (drawables vetoriais XML nesta exportação pública; a arte PNG original não foi incluída).
- `private/` e `config.local.json`: gerados localmente, ignorados pelo Git. Nunca publique essa pasta, a configuração local, mídias, artefatos ou credenciais.

## English

Last pre-DLNA release: Android TV 1.2-visual-pipoca (12) and HomePlay Python server 1.5.0. The client broadcasts on UDP 8098, checks the signed reply, falls back to the saved or configured host and creates an HTTP session over TCP 8097. See [CONNECTION_ISSUES.md](CONNECTION_ISSUES.md) for the intermittent restart failure. This export preserves the reconnection logic rather than attempting a fix.

Set `server_ip` in `config.local.json` to the PC IPv4 (`192.0.2.10` is illustrative) and `media_dir` to a test directory with `/` separators. The default `bind` is loopback only (`127.0.0.1`). For TV testing on an isolated private LAN, first restrict firewall access to the actual executable, TV IP, TCP 8097 and UDP 8098. Only then set `bind` to `0.0.0.0` and restart the server. Never forward these ports to the internet. HTTP has no TLS and media/thumbnail URLs do not require sessions. Use test files only.

Generate pairing once in the same working copy used for the server and build. This is separate from Android signing. The APK embeds the pairing key: do not publish it. Never reuse credentials from other installations. Rebuild on fallback IP or pairing changes. Historical game routes are unused by Cinema; do not configure `private/games.json`. No games or catalog are included.

### Windows setup

Windows 11, Python 3.10+ (standard library), JDK 17, Android SDK Platform 35, Build-Tools 35.0.0, Platform-Tools (ADB), Android TV API 26+ with authorized debugging. No Gradle required.

Optional: `media-runtime/ffmpeg.exe` for thumbnails and `ffprobe.exe` for the compatibility routine. The library uses direct playback.

Run PowerShell at the extracted root. Adjust the two SDK/JDK paths and set the three environment variables in each new shell. Create the key only once. Supply your own local password at the keytool and build prompts, never in source.

```powershell
$env:JAVA_HOME = 'C:\Tools\jdk-17'
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:Path = "$env:JAVA_HOME\bin;$env:ANDROID_HOME\platform-tools;$env:Path"
python --version
javac -version
New-Item -ItemType Directory -Force private\HomePlay | Out-Null
if (!(Test-Path config.local.json)) { Copy-Item config.example.json config.local.json }
notepad config.local.json
keytool -genkeypair -keystore private/dev.p12 -storetype PKCS12 -alias cinema -keyalg RSA -keysize 2048 -validity 3650 -dname "CN=HomePlay Dev"
python settings.py --init
```

### Test, build and run

Use a single authorized test TV shown by `adb devices`. The public package `org.example.homeplay.cinema.legacy` is separate from the original installation. Run ADB commands only when installing on that test TV.

```powershell
python test_controls.py
python test_library.py
python build.py
python homeplay_server.py
```

Leave the server running. In another PowerShell at the root, repeat the three environment lines and run:

```powershell
Invoke-RestMethod http://127.0.0.1:8097/api/health
adb devices
adb install -r private/Cinema-legacy.apk
adb shell am start -n org.example.homeplay.cinema.legacy/.MainActivity
```

Ctrl+C stops the foreground server. `HomePlay-Media.cmd` is a manual alternative requiring `pythonw.exe` on PATH; do not register a task for this test. Do not run two servers.

### Layout

- Root: `MainActivity.java`, controls, theme, video sizing and Java tests; `AndroidManifest.xml`, `settings.py`, `config.example.json` and `build.py` (javac, D8, AAPT2, zipalign and apksigner).
- `homeplay_server.py`: host. `test_library.py`: loopback session, catalog and subtitle tests. `test_controls.py`: Java tests.
- `res/`: styles, dialog, icon and banner (XML vector drawables in this public export; the original PNG artwork is not included).
- `private/` and `config.local.json`: created locally, Git-ignored. Never publish this directory, local settings, media, build products or credentials.
