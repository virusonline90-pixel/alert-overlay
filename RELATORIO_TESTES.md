# Relatório de testes — Alert Overlay

Data do ciclo de build: 2026-12-19
Ambiente: Infinix X6531 (Android 14, arm64) com Termux; sem root, sem adb, sem
Android SDK x86_64. Ferramentas: OpenJDK 17/21, kotlinc 2.5.0, aapt2 16.0.0.4,
d8 37.0.0, apksigner 0.9, zip/unzip, Gradle 9.9.4 (apenas para baixar
dependências).

## 1. O que FOI testado e passou

| Etapa | Comando / verificação | Resultado |
|---|---|---|
| Resolução de dependências | `gradle -p tools/deps copyDeps --no-daemon -q` (baixa AARs/JARs do Google Maven e Maven Central) | OK — 70+ artefatos em `tools/deps/out` |
| Compilação de recursos das AARs | `aapt2 compile` de todos os `res/` das AARs | OK |
| Compilação de recursos do app | `aapt2 compile` de `app/src/main/res` | OK |
| Vinculação de recursos | `aapt2 link` com `android.jar` (API 35), gerando `resources.arsc` + `R.java` | OK |
| Compilação de `R.java` | `javac` | OK (só aviso de módulos) |
| Compilação Kotlin | `kotlinc` de todas as fontes `app/src/main/java` contra `android.jar` + AARs/JARs | OK, 0 erros (restam avisos de `runCatching` não usado e imports não usados) |
| Conversão para DEX | `d8 --release --min-api 26` | OK — `classes.dex` gerado (avisos de metadados Kotlin 2.5 do stdlib local, ver LIMITACOES.md) |
| Empacotamento | `zip` de `classes.dex` no APK vinculado | OK |
| Assinatura | `apksigner sign` com keystore de debug gerada localmente | OK |
| Verificação da assinatura | `apksigner verify --print-certs` | OK — `Verifies`; APK Signature Scheme v2 = true, v3 = true (v1 = false, desnecessário para minSdk 26) |
| Inspeção do manifesto | `aapt2 dump badging`, `aapt2 dump permissions` e `aapt2 dump xmltree` | OK — pacote `gg.alertoverlay.app`, versionCode 3 / 2.1.0, minSdk 26, targetSdk 34, permissões esperadas, label \"Alert Overlay\", `usesCleartextTraffic=true` |
| Inspeção do conteúdo | `unzip -l` | OK — `AndroidManifest.xml`, `resources.arsc`, `classes.dex`, `assets/dom_observer.js`, `res/raw/alert_preview.wav`, layouts/drawables presentes |
| Verificação de recursos referenciados | build falha se algum `@layout/@id/@string/@drawable` não existir | OK (link concluído) |

APK final (build 28, versão 2.6.1): `AlertOverlay-debug.apk`, 9014572 bytes,
SHA-256
`ed7922b29deff638a5f292c59ae59c89c66ed7d80af3cd13b6c6e87c1c7393e2`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (pacote `gg.alertoverlay.app`, versionCode 21, versionName
2.6.1, permissões `INTERNET`, `REQUEST_INSTALL_PACKAGES`, `RECORD_AUDIO`,
`FOREGROUND_SERVICE_MICROPHONE`, `FOREGROUND_SERVICE_MEDIA_PROJECTION`;
launchable-activity `gg.alertoverlay.app.auth.TwitchLoginActivity`),
`apksigner verify` (v2 e v3 = true), `allowBackup=false` e
`SUPABASE_URL`/`publishable`/`TWITCH_CLIENT_ID` em
`classes9.dex` (sem segredos administrativos), `system_app_version` = Alert Overlay
2.6.1 nos 3 idiomas, 430 chaves de string por idioma sem divergências.

APK final (build 29, versão 2.6.2): `AlertOverlay-debug.apk`, 9014572 bytes,
SHA-256
`5734e4184176c929ed3cafe9db9240aea4b6c3283effc58c949e82be3995a37a`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (pacote `gg.alertoverlay.app`, versionCode 22, versionName
2.6.2, launchable-activity `gg.alertoverlay.app.auth.TwitchLoginActivity`),
`apksigner verify` (v2 e v3 = true), ingest
`rtmps://live-api-s.twitch.tv:443/app/` presente e URL antiga ausente no DEX,
`system_app_version` = Alert Overlay 2.6.2 nos 3 idiomas.

APK final (build 30, versão 2.6.3): `AlertOverlay-debug.apk`, 9018668 bytes,
SHA-256
`272f2e0421c667faaf9d51684262cb7fc561da6285f0d89757d462e8d5ab195c`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (pacote `gg.alertoverlay.app`, versionCode 23, versionName
2.6.3, launchable-activity `gg.alertoverlay.app.auth.TwitchLoginActivity`),
`apksigner verify` (v2 e v3 = true), URLs RTMPS e RTMP alternativo no DEX,
string `twitch_err_all_endpoints` nos 3 idiomas, `system_app_version` = Alert
Overlay 2.6.3 nos 3 idiomas.

APK final (build 31, versão 2.6.4): `AlertOverlay-debug.apk`, 9018668 bytes,
SHA-256
`2d78fbd3c3aa2f4ecb944f03677210c79fb1f6337ad292cc5a6a5dc20b1d15bf`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 24, versionName 2.6.4),
`apksigner verify` (v2 e v3 = true), `system_app_version` = Alert Overlay 2.6.4
nos 3 idiomas.

APK final (build 45, versão 2.7.8): `AlertOverlay-debug.apk`, 9068398 bytes,
SHA-256
`fec1b526f9c32fc7e028d36f78cf1f1525f739a423915631f15f28a5329e472a`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 38, versionName 2.7.8),
`apksigner verify` (v2 e v3 = true), 466 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.8 nos 3 idiomas.

**Build 45 (2.7.8 — Ocean Gaming):**
- Zip `AlertOverlay-Gaming-Redesign.zip`: paleta azul profundo/ciano `#18C8FF`/
  violeta `#9B5CFF`; `bg_hud_banner`, `bg_preview` e `bg_toolbar` com gradiente;
  cards 22dp com borda `lp_outline` e elevação 1dp; botões sem caixa alta.
- Home nova: painel hero com título/subtítulo/status, rótulo "Controles
  rápidos", grade 2×2 (minHeight 76/76/64/64) e atalhos.
- Textos fixos do layout (`STREAM CONTROL CENTER / 01`, `ALERT OVERLAY`,
  subtítulo e `CONTROLES RÁPIDOS`) migrados para strings nos 3 idiomas
  (`home_stream_label`, `home_hero_title`, `home_hero_subtitle`,
  `home_quick_controls`); `ellipsize=end` no `statusOverlay`.
- `lp_outline` ajustado de `#31517D` para `#3B6599` (contraste ~3:1 sobre
  `lp_surface`); halo do slider `#3318C8FF`.
- Ícone do app em `#FF18C8FF`/`#FF9B5CFF` com fundo `#070B16`.
- Contrastes da paleta conferidos: botão ~9,5:1, tonal ~10,9:1, textos ~7:1.
- Teste visual no aparelho pendente.
- Release `v2.7.8` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9068398 bytes, digest `sha256:fec1b526f9c32fc7e028d36f78cf1f1525f739a423915631f15f28a5329e472a`).

APK final (build 44, versão 2.7.7): `AlertOverlay-debug.apk`, 9064229 bytes,
SHA-256
`a4c18fb32218f2503409592223bb9a94957a828c49601d913cc3ab5412651bf8`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 37, versionName 2.7.7),
`apksigner verify` (v2 e v3 = true), 462 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.7 nos 3 idiomas.

**Build 44 (2.7.7 — Gaming HUD):**
- Paleta HUD: ciano `#00F0FF`, verde `#39FF14`, base `#05070D`; `lp_on_primary`
  `#001018`; contrastes de botão/tonal/banner conferidos.
- Tema com cards 20dp de borda ciano 1dp (`Widget.LivePix.Card` parent
  `Widget.Material3.CardView.Outlined`), botões em pílula em caixa alta,
  títulos 20sp em caixa alta.
- Home: rótulo HUD localizado (`home_hud_label`), banner `bg_hud_banner` com
  `maxLines=2`/`ellipsize=end`; no `HomeFragment` o fundo HUD é mantido e só a
  cor do texto muda por estado (verde/âmbar/azul-acinzentado).
- Aba Jogo: cabeçalho HUD `// MODO JOGO / CONTROLE DE OVERLAY` localizado
  (`gaming_hud_label`, `gaming_hud_title`), padding 24dp mantido.
- Login: botão de entrar com ícone da Twitch **e** texto (o clone tinha
  deixado só o ícone).
- Menu lateral: cabeçalho HUD com `@string/app_name` e `nav_header_subtitle`
  `// GAMING HUD` nos 3 idiomas; item selecionado mantém seletor de cor.
- Ícone do app em `#FF00F0FF`/`#FF39FF14` com fundo `#05070D`.
- Teste visual no aparelho pendente.
- Release `v2.7.7` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9064229 bytes, digest `sha256:a4c18fb32218f2503409592223bb9a94957a828c49601d913cc3ab5412651bf8`).

APK final (build 43, versão 2.7.6): `AlertOverlay-debug.apk`, 9059985 bytes,
SHA-256
`7b678cbefc5df72dcf464ac24c7b8ecec1860b5ae7558a32aa944df5c00ff328`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 36, versionName 2.7.6),
`apksigner verify` (v2 e v3 = true), 459 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.6 nos 3 idiomas.

**Build 43 (2.7.6 — Retro Arcade):**
- Paleta Retro Arcade em todos os tokens `lp_*`; `lp_on_primary` `#0D0D0D`
  (6,9:1 sobre o coral), `lp_on_surface_variant` `#9E9E9E`; tokens `glass_*`
  removidos.
- Tema `Theme.LivePixOverlay`: cards e botões com cantos 0dp e borda 2dp;
  `Widget.LivePix.Card` com parent `Widget.Material3.CardView.Outlined`
  (o parent do clone, `Widget.Material3.CardView`, não existe no Material 1.12
  e quebrava o build).
- Home: banner de status + grade 2×2 de ações (`minHeight` 120dp,
  `wrap_content`) + último alerta + atalhos; padding 24dp; banner com
  `maxLines=2`/`ellipsize=end`.
- `HomeFragment`: banner colorido por estado (azul ativo / laranja oculto /
  cinza inativo) com texto de contraste (antes o texto era azul/laranja/cinza
  sobre o coral fixo).
- Drawer mantido da 2.7.5; item selecionado com seletor
  `res/color/nav_item_text.xml` e `nav_item_icon.xml` (escuro sobre a pílula
  amarela).
- Ícone do app em `#FF6B6B`/`#FFD23F` com fundo `#0D0D0D`.
- Teste visual no aparelho pendente.
- Release `v2.7.6` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9059985 bytes, digest `sha256:7b678cbefc5df72dcf464ac24c7b8ecec1860b5ae7558a32aa944df5c00ff328`).

APK final (build 42, versão 2.7.5): `AlertOverlay-debug.apk`, 9055743 bytes,
SHA-256
`17774465c864d5ebbbd9ee73e69e0dd8f705836f8cfd88af394d937bbe2a82f5`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 35, versionName 2.7.5),
`apksigner verify` (v2 e v3 = true), 459 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.5 nos 3 idiomas.

**Build 42 (2.7.5 — menu lateral + vidro):**
- Navegação por `DrawerLayout` + `NavigationView` (menu lateral com cabeçalho,
  ícones e item atual marcado); `BottomNavigationView` removida.
- `MainActivity`: listener do menu, `navigateTo()` reescrito, botão do menu
  abre a gaveta e o voltar fecha antes de sair.
- `Theme.GlassOverlay` com fundo opaco (sem `windowIsTranslucent`, sem
  `windowContentOverlay`) e `GlassCardView` translúcido nos 21 cards.
- `ic_menu.xml` como ícone do menu (o clone usava `ic_home`); textos do
  cabeçalho vindos de strings localizadas (`nav_header_subtitle`).
- Paleta unificada da 2.7.4 mantida; `colorOnSecondary` `#0A0F2D` e botão tonal
  com `lp_on_surface`.
- Teste visual no aparelho (drawer, 5 abas, PT/EN/ES, fonte grande) pendente.
- Release `v2.7.5` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9055743 bytes, digest `sha256:17774465c864d5ebbbd9ee73e69e0dd8f705836f8cfd88af394d937bbe2a82f5`).

APK final (build 41, versão 2.7.4): `AlertOverlay-debug.apk`, 9051436 bytes,
SHA-256
`b038bf41c03e1b60bbc69c7cb99f2dfd35860c88c68d2511101c098dd400209c`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 34, versionName 2.7.4),
`apksigner verify` (v2 e v3 = true), 457 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.4 nos 3 idiomas.

**Build 41 (2.7.4 — redesign Neon):**
- Aplicado o redesign do clone `~/alert-overlay` com correções: paleta neon
  unificada nos tokens `lp_*` (sem duplicatas `*Neon`), `lp_on_accent`
  `#0A0F2D` (contraste do botão/`colorOnSecondary` corrigido), botão tonal com
  texto `lp_on_surface`, card outlined sem elevação e contorno `lp_outline`.
- `fragment_home.xml`: título duplicado removido, status no topo com
  `weight`/`maxLines`/`ellipsize`, padding 24dp.
- Paddings 16/18dp → 24dp em `fragment_alerts`, `fragment_gaming`,
  `fragment_system` e `fragment_window`.
- Ícone (`ic_launcher_foreground.xml`) em `#FF22D3EE`/`#FFE879F9`.
- Teste visual no aparelho (5 abas, PT/EN/ES, fonte grande) pendente.
- Release `v2.7.4` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9051436 bytes, digest `sha256:b038bf41c03e1b60bbc69c7cb99f2dfd35860c88c68d2511101c098dd400209c`),
  usada pela atualização obrigatória via `/releases/latest`.

APK final (build 40, versão 2.7.3): `AlertOverlay-debug.apk`, 9051436 bytes,
SHA-256
`bfe0e83b0631509b5c07dcfa1ebca9aa66ac9120893e45cb60ffc484122df6cd`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 33, versionName 2.7.3),
`apksigner verify` (v2 e v3 = true), 457 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.3 nos 3 idiomas.

**Build 40 (2.7.3 — tema Ocean Redesign):**
- Pacote `AlertOverlay-Ocean-Redesign.zip` aplicado sobre a 2.7.2: somente
  recursos visuais (sem mudanças de código).
- `colors.xml`: paleta Ocean (`lp_bg #061321`, `lp_surface #0B2035`,
  `lp_surface_high #123451`, `lp_primary #087CCB`, `lp_accent #20D7E8`,
  `lp_primary_container #123E62`, `lp_outline #205477` etc.).
- `themes.xml`: `colorSecondaryContainer` = `lp_primary_container`,
  `haloColor` `#3320D7E8`, `windowLightStatusBar`/`windowLightNavigationBar`
  falsos.
- Ícone (`ic_launcher_foreground.xml` `#FF20D7E8`/`#FF087CCB`,
  `ic_launcher_background.xml` `#061321`); `bg_list_item.xml` e
  `bg_preview.xml` agora usam os tokens de cor.
- Teste real no aparelho pendente.
- Release `v2.7.3` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9051436 bytes, digest `sha256:bfe0e83b0631509b5c07dcfa1ebca9aa66ac9120893e45cb60ffc484122df6cd`),
  usada pela atualização obrigatória via `/releases/latest`.

APK final (build 39, versão 2.7.2): `AlertOverlay-debug.apk`, 9051436 bytes,
SHA-256
`1073f662ed6c40abe3535a1f7c8cb5b10482fd47195873b95686968e08b4dc88`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 32, versionName 2.7.2),
`apksigner verify` (v2 e v3 = true), 457 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.2 nos 3 idiomas,
novas strings `twitch_status_twitch_live_fmt`, `twitch_status_twitch_offline`
e `twitch_status_twitch_unknown` em PT/EN/ES.

**Build 39 (2.7.2 — diagnóstico da live na Twitch):**
- `SupabaseAuth.fetchLiveInfo`: consulta `/helix/streams?user_id=...` e devolve
  `live`/`viewers` do canal da conta logada (renova o token do provedor se
  expirado).
- `SystemFragment`: durante a live, um job consulta o estado a cada 15 s (a
  primeira após 8 s) e anexa à linha de status `Twitch: ao vivo · N espectadores`
  ou `Twitch ainda não detectou a live`; falha de consulta mostra `Não foi
  possível consultar a Twitch`. Job cancelado ao sair de LIVE e em
  `onDestroyView`.
- `RtmpsTunnel`: registra no Logcat (tag `RtmpsTunnel`) os bytes encaminhados a
  cada 5 s e o total ao encerrar (sem expor a stream key).
- Teste real no aparelho pendente.
- Release `v2.7.2` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9051436 bytes, digest `sha256:1073f662ed6c40abe3535a1f7c8cb5b10482fd47195873b95686968e08b4dc88`),
  usada pela atualização obrigatória via `/releases/latest`.

APK final (build 38, versão 2.7.1): `AlertOverlay-debug.apk`, 9047340 bytes,
SHA-256
`7cebd527ae96f91184571300ea03757f06e1d632c73106dfe2ccc1d769cfce24`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 31, versionName 2.7.1),
`apksigner verify` (v2 e v3 = true), 454 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.7.1 nos 3 idiomas,
`twitch_status_live_bitrate_fmt` presente em PT/EN/ES.

**Build 38 (2.7.1 — cronômetro da live e orientação da captura):**
- `TwitchStreamController`: estado ganhou `liveStartedAtElapsed` (gravado uma
  vez ao entrar em LIVE e mantido enquanto LIVE) e `bitrateKbps` com
  `updateBitrate`; `update()` limpa ambos ao sair de LIVE.
- `SystemFragment`: o cronômetro da live usa `st.liveStartedAtElapsed`, então
  continua de onde estava se a tela/atividade for recriada (sair e voltar,
  "não manter atividades" etc.) enquanto o serviço segue transmitindo; a linha
  de status mostra `… · N kbps` quando o encoder informa bitrate. Nova string
  `twitch_status_live_bitrate_fmt` nos 3 idiomas (454 chaves por idioma).
- `TwitchStreamService`: após `prepareVideo`, fixa `autoHandleOrientation=false`
  e `setCameraOrientation(0)` no `GlStreamInterface`, como no exemplo oficial do
  RootEncoder para `ScreenSource`, evitando vídeo girado/esticado quando a live
  começa em paisagem. `onNewBitrate` registra no Logcat bitrate e quadros de
  vídeo enviados/descartados (`getSentVideoFrames`/`getDroppedVideoFrames`).
- Versão 2.7.1 / versionCode 31. Teste real no aparelho pendente.
- Release `v2.7.1` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9047340 bytes, digest `sha256:7cebd527ae96f91184571300ea03757f06e1d632c73106dfe2ccc1d769cfce24`),
  usada pela atualização obrigatória via `/releases/latest`.

APK final (build 37, versão 2.7.0): `AlertOverlay-debug.apk`, 9043244 bytes,
SHA-256
`a246459a7ba4d1663e48b14303562672c2966effd91ee9e9db28d2e86d7ed9e4`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 30, versionName 2.7.0),
`apksigner verify` (v2 e v3 = true), `RtmpsTunnel` e `SecureSocketConnector`
presentes no DEX, `network_security_config.xml` só com `base-config`,
453 chaves de string por idioma sem divergências, `system_app_version` = Alert
Overlay 2.7.0 nos 3 idiomas.

**Build 37 (2.7.0 — túnel RTMPS e sonda de ingest atualizada):**
- Aplicadas as mudanças do pacote `/storage/emulated/0/alert-overlay-main.zip`
  sobre a 2.6.9: novo `stream/RtmpsTunnel.kt` (`SecureSocketConnector` com TLS e
  validação de hostname; servidor local em `127.0.0.1` que repassa os bytes por
  TLS até a Twitch; `RtmpsTunnel` aceita uma conexão e fecha nos dois sentidos),
  novo `stream/RtmpsTunnelTest.kt`.
- `TwitchStreamService` refeito nesse fluxo: sonda DNS/TCP/TLS em
  `ingest.global-contribute.live-video.net` (RTMPS 443 e, se bloqueado, RTMP
  1935), escolha do ingest antes da captura, URL local
  `rtmp://127.0.0.1:<porta>/app/<stream key>` no RTMPS, timeout de 30 s, erros
  de túnel/quebra/timeout com mensagens próprias, bitrate 50% maior em 60 fps
  (máx. 6 Mbps) e logs no Logcat com a stream key mascarada.
- `network_security_config.xml` sem `<domain-config>` (apenas `base-config`),
  corrigindo a exigência de `checkServerTrusted` com hostname no RootEncoder.
- `SystemFragment` mostra `NSC ok`/`NSC ANTIGO` ao lado da versão; strings
  novas `twitch_err_dropped` e `twitch_err_tunnel_fmt` nos 3 idiomas (PT/EN/ES);
  novo guia `PASSO_A_PASSO_TWITCH.md`; `CORRECAO_TWITCH_CONNECTING.md` e READMEs
  PT/EN/ES atualizados. Versão 2.7.0 / versionCode 30.
- Transmissão real segue dependendo de teste no aparelho.
- Release `v2.7.0` publicada no GitHub com o `AlertOverlay-debug.apk`
  (9043244 bytes, digest `sha256:a246459a7ba4d1663e48b14303562672c2966effd91ee9e9db28d2e86d7ed9e4`),
  usada pela atualização obrigatória via `/releases/latest`.

APK final (build 36, versão 2.6.9): `AlertOverlay-debug.apk`, 9039148 bytes,
SHA-256
`2cac0d95ade377292ea283e4a090ef9283ed3a2a7334d597a58530bd93f091f6`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 29, versionName 2.6.9),
`apksigner verify` (v2 e v3 = true), `TwitchIngestProbe` e
`twitch_err_probe_fmt` presentes no DEX, 451 chaves de string por idioma sem
divergências, `system_app_version` = Alert Overlay 2.6.9 nos 3 idiomas.

**Build 36 (2.6.9 — sonda de ingest e Android 14+):**
- Aplicadas as mudanças do pacote
  `/storage/emulated/0/Download/alert-overlay-main (4).zip` sobre a 2.6.8:
  novo `stream/TwitchIngestProbe.kt` (teste de DNS, TCP e TLS de cada ingest,
  timeout de 6 s, fora da main thread, sem receber a stream key);
  `TwitchStreamService` testa os endpoints com `probeAndStart` antes de criar a
  captura, escolhe o primeiro alcançável e mostra `twitch_err_probe_fmt` se
  nenhum responder; no Android 14+ não recria a `MediaProjection` para trocar de
  ingest (`canRetryEndpoint`), mantendo o fallback abaixo disso.
- Strings novas `twitch_probing` e `twitch_err_probe_fmt` nos 3 idiomas (PT/EN/ES);
  `CORRECAO_TWITCH_CONNECTING.md` atualizado com a seção 2.6.9. Versão 2.6.9 /
  versionCode 29; READMEs PT/EN/ES atualizados.
- Transmissão real segue dependendo de teste no aparelho.

APK final (build 35, versão 2.6.8): `AlertOverlay-debug.apk`, 9035052 bytes,
SHA-256
`dc2b059069e5ac2277c78ce36d750113ea8b3b3907265706255d6ef6e21ab137`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 28, versionName 2.6.8),
`apksigner verify` (v2 e v3 = true), mensagens de diagnóstico da transmissão
presentes no DEX, `system_app_version` = Alert Overlay 2.6.8 nos 3 idiomas.

**Build 35 (2.6.8 — diagnóstico da transmissão e ProGuard):**
- Aplicadas as duas mudanças extras do pacote
  `/storage/emulated/0/Download/alert-overlay-main (3).zip`:
  `TwitchStreamService` com registros de diagnóstico no Logcat (prepare,
  conexão, fallback, disconnect e auth, mascarando a stream key nos textos) e
  `app/proguard-rules.pro` com `-keep class com.pedro.** { *; }` e
  `-dontwarn com.pedro.**` para o RootEncoder em builds release.
- Versão 2.6.8 / versionCode 28; READMEs PT/EN/ES atualizados.

APK final (build 34, versão 2.6.7): `AlertOverlay-debug.apk`, 9039148 bytes,
SHA-256
`34a8e05e89a3d4b99cb3132bf915c41d65f181f438850f1151e2cfeb279c0665`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 27, versionName 2.6.7),
`apksigner verify` (v2 e v3 = true), recursos `twitch_fps_label`,
`twitch_countdown_label`, `twitch_keep_screen_on` e
`twitch_status_live_elapsed_fmt` presentes, `system_app_version` = Alert Overlay
2.6.7 nos 3 idiomas (449 chaves por idioma, sem divergências).

**Build 34 (2.6.7 — mais opções de live):**
- `TwitchStreamSettings`/`TwitchStreamStore`: novas preferências salvas no
  aparelho: `TwitchFps` (30/60), `TwitchAudioRate` (96/128/160 kbps),
  `TwitchCountdown` (desligada/3/5/10 s) e `keepScreenOn`.
- `TwitchStreamService`: recebe os extras de fps e taxa do áudio e os aplica em
  `prepareVideo`/`prepareAudio`; 480p permanece em 30 fps.
- `SystemFragment` + `fragment_system.xml`: spinners de taxa de quadros,
  qualidade do áudio e contagem regressiva; switch de manter a tela ligada;
  60 fps desabilitado em 480p; contagem regressiva antes de abrir a projeção;
  cronômetro da live no status.
- `MainActivity`: mantém a tela ligada (`FLAG_KEEP_SCREEN_ON`) enquanto o status
  é LIVE e a opção está ativa.
- Versão 2.6.7 / versionCode 27; READMEs PT/EN/ES atualizados.
- Transmissão real segue dependendo de teste no aparelho.

**Build 33 (2.6.6 — estabilidade da transmissão):**
- `TwitchStreamService`: `WakeLock` parcial e `WifiLock` de alto desempenho
  durante a live, liberados ao parar/falhar; codecs H.264/AAC explícitos antes
  do prepare; keyframe 2 s, 30 fps e áudio 44,1 kHz/128 kbps mantidos.
- APK gerado com 9018668 bytes, SHA-256
  `ccc37da2102ddfd3410f78fbfad55dbe241c9624015e4b8fcb6decbea29823c9`.
  Versão 2.6.6 / versionCode 26; READMEs PT/EN/ES atualizados.

APK final (build 32, versão 2.6.5): `AlertOverlay-debug.apk`, 9018668 bytes,
SHA-256
`68a20d6c81b76c05eb4a357ca256f4c42c8ad4296b21f892fe064e852b5398de`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (`gg.alertoverlay.app`, versionCode 25, versionName 2.6.5),
`apksigner verify` (v2 e v3 = true), endpoints
`ingest.global-contribute.live-video.net` e
`sae10.contribute.live-video.net` no DEX, `twitch_connecting_fmt` presente em
PT/EN/ES (sem string PT hardcoded no código), `system_app_version` = Alert
Overlay 2.6.5 nos 3 idiomas.

**Build 32 (2.6.5 — ingest oficial da Twitch e timeout de conexão):**
- Aplicado o pacote `/storage/emulated/0/Download/alert-overlay-twitch-fix.zip`
  (baseado na 2.6.4): `TwitchStreamService` com endpoints publicados pela Twitch:
  RTMPS global `rtmps://ingest.global-contribute.live-video.net:443/app/` e
  fallback RTMP de São Paulo `rtmp://sae10.contribute.live-video.net:1935/app/`.
- Adicionado timeout de 30 s por tentativa (`connectionTimeout` via
  `mainHandler.postDelayed`): se o RootEncoder não concluir nem falhar, chama
  `handleConnectionFailure`, avança para o fallback e, se necessário, mostra
  erro em vez de ficar preso em “Conectando”. O timeout é removido em
  `startAttempt`, `handleConnectionFailure`, `onConnectionSuccess`, `failStream`
  e `cleanup`.
- `onConnectionFailed` agora delega para `handleConnectionFailure`; mensagens do
  pacote (que vinham em PT hardcoded) foram trocadas por recursos
  `twitch_connecting_fmt` e `twitch_err_connect_timeout` nos 3 idiomas
  (PT/EN/ES). Versão 2.6.5 / versionCode 25; READMEs PT/EN/ES e
  `CORRECAO_TWITCH_CONNECTING.md` incluídos/atualizados.
- Transmissão real segue dependendo de teste no aparelho.

**Build 31 (2.6.4 — corrige status “Parado.” após iniciar):**
- Reporte do usuário na 2.6.3: ao iniciar a transmissão a tela mostrava
  “Parado.” (IDLE). Causa: o callback `onDisconnect()` do RootEncoder chegava
  na thread do cliente durante a conexão/retentativa e zerava o estado para
  `IDLE`, encerrando o serviço antes de `onConnectionFailed` tratar o erro ou o
  fallback.
- `TwitchStreamService`: flags `@Volatile failureInProgress` e
  `retryingEndpoint`; `onConnectionFailed` marca `failureInProgress=true` antes
  de postar no handler principal; `onDisconnect` retorna sem encerrar quando
  `retryingEndpoint`/`failureInProgress` estão ativos ou o status é
  `PREPARING`. Assim o erro (ou a troca RTMPS→RTMP) permanece visível em vez de
  virar “Parado.”. Versão 2.6.4 / versionCode 24; READMEs PT/EN/ES atualizados.
- Transmissão real segue dependendo de teste no aparelho.

**Build 30 (2.6.3 — fallback de ingest quando o RTMPS falha):**
- Reporte do usuário: ao iniciar a 2.6.2 a tela mostrou `Error configure stream,
  ...` (mensagem do `RtmpClient.connect` do RootEncoder, na etapa de conexão
  RTMPS). O restante da mensagem não foi informado.
- `TwitchStreamService`: lista de endpoints `rtmps://live-api-s.twitch.tv:443/app/`
  (primário) e `rtmp://live.twitch.tv/app/` (alternativo). Em
  `onConnectionFailed`, se houver próximo endpoint e o MediaProjection ainda
  estiver ativo, o serviço reutiliza a mesma captura: para/releaseia o stream,
  recria `GenericStream` com `ScreenSource` + áudio, prepara e conecta ao
  endpoint alternativo (flag `retryingEndpoint` evita que `onDisconnect` encerre
  o serviço durante a troca). Se ambos falharem, mostra
  `twitch_err_all_endpoints` com os dois motivos; `twitch_fallback_ingest`
  indica a tentativa em andamento.
- Novas strings `twitch_fallback_ingest` e `twitch_err_all_endpoints` nos 3
  idiomas; versão 2.6.3 / versionCode 23; READMEs PT/EN/ES atualizados.
- Transmissão real e motivo exato do erro no aparelho seguem pendentes de teste
  manual (sem adb neste ambiente).

**Build 29 (2.6.2 — correção da transmissão que não iniciava):**
- Causa raiz investigada no bytecode do RootEncoder 2.5.4: `StreamBase.prepareVideo`
  / `prepareAudio` chamam `source.init(...)` na fonte atual; o código antigo
  preparava com `NoVideoSource`/`NoAudioSource` e só depois usava
  `changeVideoSource`/`changeAudioSource`, que quando a fonte anterior não está
  rodando apenas atribui a nova sem chamar `init`. Resultado: `ScreenSource` sem
  `init` (width/height 0) e fonte de áudio sem sample rate/stereo; a VirtualDisplay
  falhava e a live nunca subia.
- `TwitchStreamService`: `GenericStream` agora é construído com `ScreenSource` e a
  fonte de áudio real (`NoAudioSource`/`MicrophoneSource`/`InternalAudioSource`/
  `MixAudioSource`) antes de `prepareVideo`/`prepareAudio`; fallback para
  microfone se o áudio interno/mix falhar no prepare ou em Android < 10.
  `changeVideoSource`/`changeAudioSource` não são mais usados antes do start.
- Endpoint trocado para o ingest oficial RTMPS
  `rtmps://live-api-s.twitch.tv:443/app/<stream key>` (stream key cifrada em
  trânsito; suporte a RTMPS confirmado no `RtmpClient` empacotado).
- Versão 2.6.2 / versionCode 22; READMEs PT/EN/ES e strings de versão atualizados.
- Transmissão real ainda depende de teste no aparelho (sem adb aqui).

**Build 28 (2.6.1 — ajustes na segurança):**
- Ajustes na segurança aplicados ao app e ao backend; detalhes não são divulgados.
- Documentação revisada (`AUTH_SETUP.md`, `LIMITACOES.md`, READMEs PT/EN/ES).

**Build 27 (2.6.0 — login Twitch via Supabase Auth e stream key automática):**
- Novo pacote `gg.alertoverlay.app.auth`: `AuthConfig` (URL, chave publicável e
  `TWITCH_CLIENT_ID` via `BuildConfig`), `SecureAuthStorage` (armazenamento
  protegido), `SupabaseAuth` (OAuth Twitch via Supabase com PKCE,
  `scopes=channel:read:stream_key`, troca de código, validação `/auth/v1/user`,
  refresh de sessão, logout, e busca da stream key em `/helix/users` +
  `/helix/streams/key`), `TwitchLoginActivity` (launcher obrigatório, deep link
  `gg.alertoverlay.app://auth/callback`).
- Cartão de conta Twitch (Sair da conta) na aba Sistema e **login obrigatório**
  na abertura; migration `supabase/migrations/001_profiles.sql` (`profiles` + trigger); `AUTH_SETUP.md` com o passo a passo.
- Build manual (`scripts/build-apk.sh`) passou a gerar `BuildConfig.java` com
  `SUPABASE_URL`, `SUPABASE_ANON_KEY` e `TWITCH_CLIENT_ID` (ambiente ou
  `~/.gradle/gradle.properties`); Gradle atualizado com os mesmos campos.
- Busca automática da stream key ao abrir o cartão (campo vazio), botão **Obter
  stream key da conta** e busca antes de iniciar a transmissão; falhas mostram
  mensagens traduzidas.
- 36 strings novas (`auth_*`, `twitch_fetch_key`, `twitch_key_fetch_*`) nos 3
  idiomas (PT/EN/ES), 430 chaves por idioma sem divergências.
- Backend criado e configurado em 2026-12-19/20 via API Supabase (organização
  Alert Overlay, projeto `alert-overlay` em `sa-east-1`, `profiles` aplicada,
  provedor Twitch ativo, redirect `gg.alertoverlay.app://auth/callback`
  permitido); redirecionamento OAuth verificado com `HTTP 302` para
  `id.twitch.tv` com escopos `user:read:email channel:read:stream_key` e
  credenciais Twitch validadas via `client_credentials` (`HTTP 200`).
- Login real no aparelho, leitura da stream key e transmissão não foram testados
  neste ambiente (sem adb/root).

**Build 25 (2.4.0 — transmissão própria para a Twitch via RTMP):**
- Dependência RootEncoder `2.5.4-1.8.22` (JitPack) resolvida em `tools/deps/out`
  (95 artefatos). Removida a duplicata `annotation-jvm-1.8.1.jar` (D8 falhava
  com `AnimRes` definido duas vezes contra `annotation-jvm-1.9.0.jar`).
- Novo `stream/TwitchStreamSettings.kt` (qualidades 480p/720p/1080p, modos de
  áudio mix/mic/interno/sem áudio e `TwitchStreamStore` em SharedPreferences
  privadas), `TwitchStreamController.kt` (estado) e `TwitchStreamService.kt`
  (FGS `mediaProjection|microphone`, `GenericStream` + `ScreenSource` +
  `MixAudioSource`/`InternalAudioSource`/`MicrophoneSource`, fallback para
  microfone em API < 29 ou falha, endpoint `rtmp://live.twitch.tv/app/<key>`,
  notificação com botão Parar).
- Carta "Transmissão para a Twitch" na aba Sistema (campo da stream key,
  spinners de qualidade/áudio, switch lembrar chave, status, iniciar/parar,
  abrir painel da Twitch) com pedido de consentimento de captura e permissão de
  microfone.
- A stream key não entra no `SettingsJson`/backup (`allowBackup=false`).
- 32 strings `twitch_*` + título/descrição nos 3 idiomas (PT/EN/ES), totais
  iguais (394 chaves por idioma).
- Compilação estrutural; teste real de transmissão depende da stream key e do
  aparelho do usuário (sem adb/root neste ambiente).

**Build 24 (2.3.0 — opções independentes no Modo Jogo):**
- Removido o interruptor mestre "Ativar Modo Jogo". Agora cada recurso tem seu
  próprio switch: posicionamento seguro, mostrar somente durante alertas, modo
  passivo, reduzir animações, ocultar controles e duração mínima.
- Posicionamento seguro usa canto/áreas proibidas e bloqueia arrastar/redimensionar.
- Ocultar controles é independente e também remove a faixa de 34 px do widget.
- Duração mínima só vale quando o switch correspondente está ligado.
- Migração de configurações (schema 7): quem tinha o antigo modo mestre ligado
  mantém o comportamento; quem tinha desligado não ativa nada sozinho.
- Testes JUnit adicionados para migração e round-trip das novas opções.
- Compilação estrutural; validação em aparelho depende de teste manual.

**Build 23 (2.2.5 — widget usando o espaço da janela):**
- O observador do widget calcula o zoom pelo menor fator entre largura e altura
  úteis, então o cartão usa o máximo de espaço disponível sem recorte no
  tamanho normal.
- A faixa de 34 px reservada para a barra de controles só é aplicada quando a
  barra está visível; no Modo Jogo ela é removida e o cartão sobe.
- A escala do alerta (10% a 200%) passou a ser aplicada no conteúdo pelo
  observador, permitindo 10% e 200% reais mesmo com o limite de textura da
  WebView.
- Teste matemático do cálculo em janelas de 200x60 a 900x200: o cartão cabe
  inteiro no tamanho normal; 200% amplia e recorta de propósito.
- Compilação estrutural; validação em aparelho (widget preenchendo a janela no
  Modo Jogo) depende de teste manual.

**Build 22 (2.2.4 — imagens/QR code no Modo Jogo):**
- URLs de imagem/QR são reconhecidas em tempo de execução e a janela não é
  ocultada pelo “Mostrar overlay somente durante alertas”.
- Redirecionamentos da página principal para outro host (CDN) são seguidos
  dentro da janela em vez de abrir o navegador e deixar a janela vazia.
- Páginas que são só imagem/QR preenchem a janela mantendo a proporção; a
  imagem é recarregada quando a janela volta a ficar visível.
- Alertas e imagens passam a usar a largura e a altura da janela no tamanho
  normal, sem a sobra vertical que existia antes.
- Escalas de 10% a 99% continuam encolhendo o alerta como configurado (o
  limite de textura não arredonda mais 10% para ~40%).
- O `scripts/build-apk.sh` foi corrigido para `versionCode 15 / 2.2.4`
  (estava em 13 / 2.2.2, o que geraria um APK com versão errada).
- Compilação estrutural; validação em aparelho (QR code visível e preenchendo
  a janela no Modo Jogo) depende de teste manual.

**Build 20 (2.2.2 — janela estática no Modo Jogo):**
- Janelas com conteúdo estático (ex.: QR code de doação) não recebem alertas;
  com “Mostrar overlay somente durante alertas” ligado elas eram ocultadas
  para sempre. Agora cada janela tem a opção **“Manter visível no Modo Jogo”**
  (aba Janelas), que a mantém na tela mesmo sem alertas.
- Nesse modo o aviso “Conectado — aguardando alertas” não aparece sobre o
  conteúdo estático.
- Compilação estrutural; validação em aparelho (QR code visível com Modo Jogo
  ativo) depende de teste manual.

**Build 19 (2.2.1 — correção da duração no Modo Jogo):**
- O Modo Jogo não substitui mais a duração configurada do alerta por
  `alertDurationMs`. Agora a duração configurada em Alertas (ou na faixa por
  valor) prevalece, e a duração do Modo Jogo funciona apenas como piso. Isso
  evita o alerta sumir antes do tempo configurado.
- O rótulo do controle passou a ser “Duração mínima do alerta no jogo” nos três
  idiomas, refletindo o comportamento.
- Compilação estrutural; validação em aparelho (alerta no jogo durando o tempo
  configurado) depende de teste manual.

**Build 18 (2.2.0 — doações reais, TTS, faixas, backup e atualização):**
- **Cartão nativo para doações reais:** nova opção por janela em Alertas
  (`nativeForReal`, padrão desligado). Quando ligada, alertas reais usam o
  `AlertCardFactory` (mesmo cartão do teste) e a WebView do widget fica
  invisível, mas continua carregada para detectar eventos. Campos vazios são
  omitidos.
- **TTS:** nova classe `AlertSpeaker` com `TextToSpeech`; opção liga/desliga,
  volume (0–100%), limite de caracteres (padrão 120, faixa 40–300) e lista de
  palavras bloqueadas editável. Mensagem bloqueada aparece como
  `[mensagem bloqueada]` e não é lida. Leitura sequencial, um alerta por vez.
- **Faixas por valor:** pequena até R$ 5, média até R$ 20 e grande acima disso
  (configuráveis), cada uma com duração, escala do cartão e som próprio. Valor
  ilegível cai na faixa pequena. O som/ tamanho próprios são aplicados ao cartão
  nativo; o parser aceita formatos comuns de moeda.
- **Backup:** botões Exportar/Importar em Sistema usando o seletor de arquivos
  do Android (`ACTION_CREATE_DOCUMENT`/`ACTION_OPEN_DOCUMENT`), sem permissão
  extra. Importação usa validação estrita da lista de janelas; JSON inválido não
  altera nada. Nenhuma senha/token é incluído.
- **Atualização obrigatória:** mantém o bloqueio. Antes do prazo, mostra aviso
  cancelável de 2 dias (constante `GRACE_DAYS`); depois, volta ao diálogo
  bloqueante. O diálogo mostra as notas da release e o download agora exige
  SHA-256 (release sem digest é recusada e o arquivo parcial é apagado).
- **Gradle/testes:** wrapper do Gradle 8.9 incluído (`gradlew`, `gradlew.bat`,
  `gradle/wrapper/`) e testes unitários para `SafeAreaManager`, leitura/validação
  do JSON e faixas por valor. Os testes não foram executados no Termux por falta
  de Android SDK/AGP; rodar `./gradlew test` no Android Studio.
- O medidor de estresse (tema “stressdl”) foi removido a pedido do usuário; não
  faz parte da 2.2.0.
- Compilação e verificação estrutural neste ciclo; testes em aparelho das novas
  funções (TTS, faixas, backup, cartão nativo e prazo da atualização) dependem de
  validação manual.

**Build 17 (2.1.7 — suporte a idiomas: Português, English, Español):**
- Textos visíveis migrados de layouts XML e do código Kotlin para recursos
  Android: `res/values/strings.xml` (Português do Brasil, padrão),
  `res/values-en/strings.xml` (English) e `res/values-es/strings.xml`
  (Español), com 316 strings por idioma (incluindo `app_name`). Foram migrados
  abas do rodapé, telas Início/Janelas/Alertas/Jogo/Sistema, dicas/placeholders,
  toasts, rótulos dinâmicos de sliders e coordenadas, nomes padrão de janelas,
  áreas do Modo Jogo, estados e ações da notificação do overlay, mensagens de
  erro de carregamento/HTTP/SSL/rede do widget, relatório/vereditos do teste de
  captura, notificação do teste de captura e diálogo de atualização obrigatória.
- Nova opção **Sistema → Idioma do app** com diálogo de escolha única:
  Seguir o sistema, Português, English, Español. Usa
  `AppCompatDelegate.setApplicationLocales` (persistência automática via
  `AppLocalesMetadataHolderService` no manifesto); `res/xml/locales_config.xml`
  declara `pt-BR`, `en`, `es` para o seletor por app do Android 13+. O botão
  mostra o idioma atual ("Idioma: ...").
- `util/Localization.kt`: `localizedContext()`/`locString()` para serviços e
  contextos fora de Activities usarem sempre o idioma escolhido (notificação do
  overlay, erros do widget, relatório de captura), e `displayName()` para exibir
  nomes padrão de janela no idioma atual preservando nomes personalizados.
- Conferências estruturais: compilação completa sem erros, mesmas chaves e
  mesmos placeholders (`%1$s`, `%2$d`, etc.) nos três idiomas, `aapt2` gerou os
  três arquivos de recursos no APK. A validação visual/em aparelho (troca de
  idioma, recriação da Activity, persistência ao reabrir, notificação e overlay
  no idioma escolhido) depende de teste manual do usuário.

**Build 16 (2.1.6 — atualização obrigatória interna):**
- Nova checagem no início do app (e ao voltar ao primeiro plano após 1 h):
  consulta `releases/latest` do repositório via HTTPS com `User-Agent`; compara
  a versão da tag com o `versionName` instalado. Falhas de rede são ignoradas
  sem bloquear o uso.
- Se houver versão mais nova, exibe diálogo **não cancelável** (sem botão de
  fechar, back e toque fora bloqueados) que baixa o APK diretamente dentro do
  app com barra de progresso, verifica o SHA-256 quando a API da release o
  informa e abre o instalador do Android via `FileProvider`
  (`gg.alertoverlay.app.updates`, cache privado `cache/updates/`), sem abrir o
  GitHub nem o navegador.
- Adicionada a permissão `REQUEST_INSTALL_PACKAGES`; se "instalar apps
  desconhecidos" ainda não estiver liberado para o app, o diálogo explica e
  abre o atalho `ACTION_MANAGE_UNKNOWN_APP_SOURCES`; ao voltar com a permissão
  concedida, o instalador abre automaticamente. O download é feito mesmo antes
  dessa permissão, permanecendo o diálogo bloqueando o app até a instalação.
- Em erro de download, o diálogo permanece e oferece "Tentar novamente".
- Compilação e verificação estrutural neste ciclo; o fluxo real de atualização
  (publicar 2.1.7, abrir a 2.1.6, baixar e instalar) depende de teste manual no
  aparelho.

**Build 15 (2.1.5 — remoção do link pessoal padrão):**
- Removido o link pessoal do LivePix que era usado como URL padrão embutida no
  código, na tela Sistema e na documentação. O app não traz mais nenhuma URL
  padrão: cada janela nasce com o campo de URL vazio e o usuário define um
  endereço `http://`/`https://` na aba **Janelas**.
- Sem URL configurada, a janela não carrega página externa e exibe o aviso
  "Defina a URL desta janela na aba Janelas."; a tela Início mostra o erro
  correspondente. O botão recarregar repete o aviso até a URL ser definida.
- Migração do JSON para a versão 5: configurações antigas (até v4) que ainda
  guardavam a URL de widget do LivePix como padrão têm esse campo limpo ao
  carregar, sem manter o link pessoal salvo no aparelho. Demais URLs
  configuradas pelo usuário permanecem.
- Compilação e verificação estrutural neste ciclo; teste em aparelho (janela
  sem URL, definir URL e recarregar) depende do teste manual.

**Build 14 (2.1.4 — botão de modo mover na janela):**
- Adicionado um botão pequeno `✥` na barra de ferramentas da janela. Ao tocar,
  entra no **modo mover**: uma camada transparente cobre toda a janela e o
  arraste passa a funcionar de qualquer ponto dela, não só pela barra. O botão
  fica azul enquanto o modo está ativo e um novo toque desativa.
- O modo mover é encerrado automaticamente se a janela for bloqueada ou o Modo
  Jogo for ativado; a barra continua por cima da camada, então recarregar,
  fechar e desativar o modo seguem clicáveis.
- Compilação e verificação estrutural neste ciclo; validação em aparelho
  (arrastar pelo modo mover, botão com toque confortável) depende do teste
  manual.

**Build 13 (2.1.3 — novas janelas e desempenho ao mover/redimensionar):**
- **Novas janelas não apareciam:** `OverlayService.onSettings` só chamava
  `attach()` na primeira carga; janelas adicionadas depois criavam o
  `OverlayWindowManager` mas nunca eram anexadas ao `WindowManager`. Agora
  qualquer gerenciador ainda não anexado é anexado durante o ciclo de
  configurações. Novas janelas também nascem em posição cascateada (28 dp de
  deslocamento por janela) para não ficarem exatamente sobre as existentes.
- **Arrastar/redimensionar lento:** eliminadas consultas repetidas de tamanho de
  tela/densidade/margem a cada evento de toque (agora cacheadas no ACTION_DOWN),
  movimentos limitados a ~60 atualizações por segundo (16 ms), eventos sem
  mudança de posição/tamanho ignorados e `updateViewLayout` com try/catch direto
  em vez de `runCatching` por evento. A posição/tamanho final pendente é aplicada
  no ACTION_UP antes de salvar e chamar `render()` uma única vez.
- Compilação e verificação estrutural neste ciclo; validação em aparelho
  (arrastar, redimensionar e adicionar 2–3 janelas) depende do teste manual.

**Build 12 (2.1.2 — correção do Modo Jogo que não persistia):**
- Bug encontrado em teste no aparelho: `SettingsJson.encode` não gravava
  `gamingSettings` no JSON. Assim, qualquer alteração de configuração descartava
  o Modo Jogo e voltava aos padrões (desativado), fazendo os controles da aba
  Jogo não terem efeito no serviço/janela. Corrigido com
  `put("gamingSettings", gamingModeToJson(s.gamingSettings))` no encode.
- Conferido no aparelho que a aba Jogo abre, os switches alternam e a UI reflete
  o estado, além de o widget carregar normalmente no modo normal. A persistência
  do Modo Jogo e o efeito no overlay precisam ser reconfirmados após instalar
  esta build.

**Build 11 (2.1.1 — Modo Jogo genérico restaurado):**
- O Modo Jogo foi mantido/restaurado como recurso global, porém **sem
  exclusividade do MLBB**: removidas referências ao pacote `com.mobile.legends`
  e ao nome do jogo no manifesto, código e textos. O modo funciona com qualquer
  jogo; as regiões proibidas são apresentadas como áreas genéricas de layout de
  controles (minimapa/canto superior esquerdo, botões de ação/inferior direito,
  joystick/inferior esquerdo e faixa superior), configuráveis na aba **Jogo**.
- Restaurados: aba **Jogo** (`GamingModeFragment`, layout `fragment_gaming`),
  `SafeAreaManager`, `GamingSettings`/`GamingCorner`/`ForbiddenArea`,
  `updateGamingMode`, canto preferido, posicionamento seguro, modo passivo no
  jogo, "mostrar somente durante alertas", redução de animações, duração de
  alerta no jogo, status de modo na tela Início e notificação, e atalho na tela
  Início. Incluído no JSON (v4, com compatibilidade de leitura de dados antigos).
- Mantidas as simplificações da 2.1.0: sliders de fonte/volume/opacidade em
  percentuais inteiros, barra da janela apenas com arrastar/recarregar/fechar,
  sem botões de bloquear/minimizar/ocultar nem bolha, sem modo compacto/passivo
  por janela e sem presets de tamanho.
- Compilação e validação estrutural executadas neste ciclo. Teste em aparelho
  (crash da fonte, Modo Jogo sobre um jogo qualquer) permanece manual/pendente.

**Histórico — Build 10 (versão 2.1.0):** `AlertOverlay-debug.apk`, 7.006.440
bytes, SHA-256
`b13f51ae88fdcaf6b9cd799c8d44cf4c7a137bee3cd37e4f88cb7f5e984d5d94`.

**Build 10 (2.1.0 — simplificação e correção do crash da fonte):**
- **Crash do tamanho da fonte corrigido:** o `logcat`/dropbox do aparelho
  registrou `IllegalStateException: Value(1.0666666) must be equal to
  valueFrom(0.7) plus a multiple of stepSize(0.05)`. O Material Slider 1.12.0
  exige que o valor seja exatamente `valueFrom + n*stepSize`; com passos
  decimais em float isso falhava ao desenhar. Os sliders de fonte e volume
  passaram a usar percentuais inteiros (fonte 70–180 passo 5; volume 0–100 passo
  5) e o de opacidade da janela 10–100 passo 5. O helper `setSlider` agora
  calcula o índice inteiro do passo e só atribui o valor quando ele difere o
  suficiente, evitando reentrância/loop de arredondamento.
- (Na 2.1.0 a aba Gaming/MLBB foi removida por engano; a 2.1.1 restaurou o Modo
  Jogo genérico. Permanecem removidos: `isMlbbInstalled()`, o
  `<package com.mobile.legends>` do manifesto, as referências ao MLBB e os
  presets de tamanho da aba Janelas. Campos antigos `scale`, `passive` e
  `compact` do perfil de janela são ignorados com segurança ao ler dados já
  salvos.)
- **Janela enxuta:** a barra de controles agora tem apenas arrastar (⠿),
  recarregar (⟳) e fechar (✕). Foram removidos os botões de bloquear, minimizar,
  ocultar e a bolha "A", a alça de redimensionar continua, e os switches de modo
  compacto e modo passivo (`FLAG_NOT_TOUCHABLE`) e a escala da janela foram
  removidos. A notificação não tem mais "Restaurar" nem alterna modo passivo.
- O redimensionamento usa diretamente a largura/altura em dp e o clamp de
  posição foi movido para `util/WindowGeometry.kt`.
- Compilação validada (0 erros; avisos apenas de imports/`runCatching` não
  usados). **Não executado em aparelho pelo agente** — a validação do crash da
  fonte, das janelas e da remoção dos presets depende do teste manual do usuário.

**Histórico — Build 9 (universal, múltiplas janelas, URL própria, versão 2.0.0):**
`AlertOverlay-debug.apk`, 7.031.162 bytes, SHA-256
`7e357a78c72a83253222557d913d9188eb246f516613dfbfd334dde8aebdc9ce`.
**Build 9 (universal, múltiplas janelas, URL própria):** o app passou a se
chamar **Alert Overlay**, com pacote novo `gg.alertoverlay.app` (versão 2.0.0,
versionCode 2), APK `AlertOverlay-debug.apk`. Até 3 janelas simultâneas, cada uma
com URL (http/https), configuração de janela e estilo de alerta próprios; aba
Janelas ganhou chips de seleção, adicionar/remover janela e campo de URL com
“Aplicar URL e recarregar”; aba Alertas edita a janela selecionada; teste de
alerta vai para a janela selecionada; notificação e Início mostram estado
consolidado. `usesCleartextTraffic=true` para permitir URLs http:// escolhidas
pelo usuário; `dom_observer.js` foi adaptado para outras moedas e só aplica o
padding específico do `#app` no host `livepix.gg`.

**Build 8:** corrige o corte nas laterais e o “espaço vazio” do alerta real.
O `LivePixWebView` passou a medir-se com largura virtual mínima de 600 CSS px
(largura do cartão do widget), centralizado no contêiner, e só então aplicar a
escala `alertScale * ajusteDaJanela`; em 100% o alerta ocupa a largura toda da
janela e não é cortado, mesmo com janela abaixo de 600 dp. Abaixo de 100% o
cartão encolhe centralizado (margens transparentes). O ajuste CSS do
`dom_observer.js` não encolhe mais quando o viewport já tem 600 px.

**Build 7:** “Tamanho do alerta” nos alertas reais passou a escalar o próprio
WebView (zoom visual estilo navegador, pega todo o conteúdo inclusive iframe),
em vez de CSS no DOM. Remove o zoom CSS por alerta do `dom_observer.js` e do
`LivePixWebClient`; o cartão nativo continua escalando por layout.

**Build 6:** incorpora a correção enviada no zip (`LivePixOverlay.zip`):
“Tamanho da mensagem” agora vai de 10% a 200% (passos de 5%), com os limites
0,1–2,0 no app e no JavaScript; a escala é reaplicada ao widget real do LivePix
por CSS, não só ao cartão de teste.

**Build 5:** novo controle “Tamanho do alerta” (10%–200%) na aba Alertas.
Escala o cartão inteiro (textos, espaçamentos, preenchimento, cantos e largura
no cartão nativo; zoom CSS no cartão real do widget) sem alterar a janela.
Também remove o piso de 9sp do texto para permitir redução até 10%.

**Build 4:** novo controle “Tamanho da mensagem” (50%–200%) na aba Alertas.
Afeta somente o texto da mensagem: no cartão nativo de teste e, nos alertas
reais, via CSS `#app p` injetado no widget (best-effort). Nome, valor e tamanho
da janela não mudam.

**Correções da build 3 (após revisão do widget oficial e do comportamento em
aparelho):**
- janela padrão 600×172 dp (o cartão do widget tem 600×130 px e era cortado em
  320×200 dp) + zoom automático quando a janela é menor;
- perfil Normal interativo por padrão (o modo passivo ligado por padrão tornava
  botões/arraste inúteis por causa de `FLAG_NOT_TOUCHABLE`); controles ocultos
  quando a janela é passiva;
- alertas reais não são mais duplicados por um cartão nativo sobre o widget;
- aviso “conectado, aguardando alertas” por 8 s (o widget fica vazio entre
  alertas por design);
- botão Mostrar/Restaurar corrigido para o estado minimizado;
- permissões de notificação e sobreposição pedidas em sequência;
- presets de tamanho atualizados para o cartão real.

**Correção pós-teste no aparelho:** ao instalar a build 1 no aparelho, o app
fechava imediatamente ao abrir. O `logcat` do aparelho mostrou
`NoClassDefFoundError: Failed resolution of: Landroidx/appcompat/R$drawable;`.
Causa: o build manual gerava apenas a classe `R` do app; as classes `R` das
bibliotecas (AppCompat, Material etc.) não existiam no DEX. Correção:
`aapt2 link --extra-packages` com os pacotes de todas as AARs, compilando todos
os `R.java` gerados. A build 2 compila, assina e verifica sem erros. (A
compatibilidade da build 1 no aparelho foi o único teste em dispositivo
realizado; a build 2 precisa ser validada pelo usuário.)

Observação: o APK foi reconstruído após os últimos ajustes de código
(`AppSettings.kt`, `OverlayWindowManager.kt`, `OverlayService.kt`); os resultados
de compilação/assinatura acima referem-se a essa build final.

## 2. O que NÃO foi testado (e por quê)

Nenhum teste em aparelho foi possível: o Termux não tem `adb` nem root, e o app
não pode ser instalado a partir do próprio shell usado no desenvolvimento.
Portanto **não** foram validados em execução real:

- instalação e abertura do app no Android 14;
- carregamento real do widget do LivePix dentro da WebView (rede, cookies,
  `X-Frame-Options`, CSP, áudio, transparência do fundo);
- detecção de alertas via `dom_observer.js` (depende do HTML real do widget);
- arrastar/redimensionar a janela na tela do aparelho;
- ausência do crash ao arrastar o slider de fonte/volume/opacidade (corrigido
  na 2.1.0, pendente de confirmação em aparelho);
- posicionamento seguro do Modo Jogo sobre o layout real de controles de um jogo
  (o modo é genérico e as regiões são configuráveis);
- modo passivo do Modo Jogo (`FLAG_NOT_TOUCHABLE`) e revelação automática durante
  alertas reais;
- fluxo de consentimento do `MediaProjection` e resultado do diagnóstico de
  captura;
- se o overlay aparece na transmissão do app oficial da Twitch;
- início automático no boot, notificação e comportamento do FGS sob as
  restrições de bateria da Infinix/XOS;
- compilação via Gradle/AGP (`./gradlew assembleDebug`) e wrapper do Gradle, que
  não pôde ser gerado neste ambiente;
- troca de idioma pelo diálogo **Sistema → Idioma do app** (Português/English/
  Español/Seguir o sistema), recriação da tela, persistência após fechar e
  reabrir o app, e tradução da notificação/overlay/relatório de captura.
- cartão nativo para doações reais, incluindo ocultação do widget e campos
  ausentes;
- TTS (voz instalada, volume, corte em 120 caracteres e filtro de palavras);
- faixas por valor, incluindo leitura de `R$ 5,00`, `R$ 20,00` e valor ilegível;
- backup JSON (exportar, importar, arquivo inválido e ausência de senha/token);
- aviso de 2 dias, bloqueio após o prazo, notas da release e SHA-256 obrigatório;
- testes unitários via `./gradlew test` (não executados no Termux).

## 3. Roteiro de validação manual (recomendado ao instalar)

1. Instalar o APK, abrir o app, conceder sobreposição e notificações em
   **Sistema**.
2. **Início → Ativar overlay**: a notificação persistente deve aparecer e a janela
   deve carregar o widget do LivePix (ou exibir mensagem de erro + contagem para
   reconexão).
3. **Início → Testar alerta**: deve surgir o cartão \"ALERTA DE TESTE\" com o estilo
   configurado e som curto; confirmar que o widget real continua aparecendo.
4. **Janelas**: alterar tamanho, opacidade, cantos, borda; arrastar pela barra,
   redimensionar pela alça, usar os botões recarregar e fechar, bloquear posição,
   ocultar/mostrar controles; fechar e reabrir o app para conferir que
   posição/tamanho foram persistidos. Conferir que não há presets de tamanho.
5. **Alertas**: arrastar os sliders de fonte, volume, tamanho do alerta,
   tamanho da mensagem e tempo de exibição sem crash; testar fila/histórico/limpar.
6. **Jogo**: ativar **Modo Jogo**, testar canto preferido e regiões proibidas
   (genéricas, sem exclusividade de MLBB); confirmar que a janela fica oculta até
   um alerta (se "somente durante alertas") e que o modo passivo não intercepta
   toques do jogo. Confirmar que as configurações são salvas separadamente do
   modo normal.
7. **Início/Notificação**: mostrar/ocultar overlay pela tela inicial e pela
   notificação; conferir o status do modo (Normal/Jogo).
8. **Sistema → Testar captura do sistema**: aceitar o diálogo do Android; conferir
   o veredito e o relatório em `filesDir/captures/`.
9. **Twitch**: transmissão de teste privada pelo app oficial com o overlay
   visível; verificar em outro dispositivo se o widget/cartão de teste aparece.
   Se não aparecer, seguir as alternativas descritas no README (OBS etc.).
10. **Idiomas**: em **Sistema → Idioma do app**, alternar entre Português,
    English, Español e Seguir o sistema; conferir abas, telas, toasts, nomes
    padrão de janelas, notificação do overlay e relatório de captura. Fechar e
    reabrir o app para confirmar que o idioma foi salvo.

### Resultado do teste real na Twitch (preencher após o teste)

- **Data:**
- **Aparelho / versão do app:**
- **Resultado:** ( ) apareceu  ( ) não apareceu
- **Observações:**

## 4. Riscos conhecidos que só o teste em aparelho pode confirmar

- O widget do LivePix pode não renderizar dentro de WebView ou pode não emitir os
  alertas detectáveis pelo observador de DOM.
- A Twitch pode não incluir a janela de sobreposição na captura.
- Restrições do fabricante podem encerrar o serviço em segundo plano.
- O `d8` local avisou sobre metadados Kotlin 2.5 no `kotlin-stdlib`; não houve
  crash observável (não houve execução), mas recomenda-se compilar pelo Android
  Studio com Kotlin 2.0.21 para eliminar o aviso.
