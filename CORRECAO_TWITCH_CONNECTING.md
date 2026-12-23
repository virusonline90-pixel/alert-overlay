# Correção — transmissão Twitch presa em “Conectando”

## Alterações

- Atualizado o ingest primário para o endpoint RTMPS global publicado pela Twitch: `ingest.global-contribute.live-video.net`.
- Atualizado o fallback para o ingest RTMP de São Paulo: `sae10.contribute.live-video.net`.
- Adicionado timeout de 30 segundos por tentativa. Se o RootEncoder não concluir a conexão nem informar falha, o app avança para o ingest alternativo e, se necessário, mostra erro em vez de permanecer indefinidamente em “Conectando”.
- O timeout é cancelado ao conectar, falhar ou encerrar o serviço.
- A tela de status passa a indicar se está tentando RTMPS ou RTMP.

## Importante

A Twitch documenta os templates de ingest e fornece endpoints seguros e regionais em `https://ingest.twitch.tv/ingests`. A documentação lista `ingest.global-contribute.live-video.net` como padrão e `sae10.contribute.live-video.net` como ingest de São Paulo.

A correção foi integrada e compilada no Termux como versão 2.6.5 (versionCode 25), com as mensagens novas traduzidas em PT/EN/ES. A transmissão real ainda depende de teste no aparelho.

## 2.6.9 — live que não inicia no Android 14+ (sonda de ingest)

- **Causa provável:** no Android 14+ (targetSdk 34) o `MediaProjection` só aceita **uma** chamada a `createVirtualDisplay()`; a segunda lança `SecurityException`. A troca automática de ingest recriava a captura com o mesmo token, então a live nunca chegava a tentar o segundo servidor e o erro real da primeira tentativa ficava escondido.
- **Correção:** `TwitchIngestProbe` testa DNS, TCP e TLS de cada ingest **antes** de iniciar a captura e escolhe o primeiro que responde. Se nenhum responder, o motivo aparece na tela (DNS, porta bloqueada ou TLS) em vez de ficar em "Conectando". No Android 14+ o app não tenta mais recriar a captura para outro ingest; abaixo disso o fallback continua.
- **Diagnóstico:** logs no Logcat com a tag `TwitchStreamService` e `TwitchIngestProbe` (a stream key é mascarada). Exceções do `prepareVideo/prepareAudio` agora são registradas.
- **ProGuard:** regras do RootEncoder para o build release.
- Não compilado nem testado em aparelho neste ambiente.

## 2.7.0 — sistema de transmissão refeito

- **Túnel TLS próprio (`RtmpsTunnel`)**: o RootEncoder agora fala RTMP simples com `127.0.0.1:<porta>` (só dentro do aparelho) e o app repassa tudo por uma conexão TLS até a Twitch, validando certificado e hostname com o TrustManager do sistema. O RTMPS continua criptografado na internet e o app deixa de depender do TrustManager interno do RootEncoder (origem do erro "Domain specific configurations require that hostname aware checkServerTrusted…").
- **Teste de rede antes de capturar (`TwitchIngestProbe`)**: DNS, TCP e TLS no ingest global da Twitch. Só se o RTMPS estiver bloqueado na rede usa RTMP simples (porta 1935). Se nada responder, o motivo aparece na tela.
- **Sem troca de servidor após iniciar a captura**: no Android 14+ o `MediaProjection` só aceita uma `VirtualDisplay`.
- **Erros claros**: falha do túnel, queda no meio da live e timeout de 30 s têm mensagem própria; tudo vai para o Logcat (tags `TwitchStreamService`, `RtmpsTunnel`) com a stream key mascarada.
- **60 fps**: bitrate sobe 50% (máximo 6 Mbps).
- Aba Sistema mostra `NSC ok` ou `NSC ANTIGO` ao lado da versão (diagnóstico da config de rede).
- Teste unitário `RtmpsTunnelTest`. Não compilado nem testado em aparelho neste ambiente.

## 2.7.1 — cronômetro da live e orientação da captura

- **Cronômetro:** o horário de início da live passou a ficar em `TwitchStreamController` (`liveStartedAtElapsed`), não mais só no fragmento. Se a tela do app for recriada (sair e voltar, "não manter atividades", rotação etc.) o tempo continua de onde estava enquanto o serviço segue transmitindo.
- **Bitrate na tela:** `onNewBitrate` atualiza o controlador e a linha de status mostra `… · N kbps`; o Logcat registra bitrate e quadros de vídeo enviados/descartados (`getSentVideoFrames`/`getDroppedVideoFrames`).
- **Orientação no modo paisagem:** depois do `prepareVideo`, `setAutoHandleOrientation(false)` e `setCameraOrientation(0)`, conforme o exemplo oficial do RootEncoder para `ScreenSource`, evitando imagem girada/esticada quando a live começa em paisagem.
- Versão 2.7.1 / versionCode 31.

## 2.7.2 — diagnóstico da live na Twitch

- **Status com o que a Twitch enxerga:** durante a live, a linha de status consulta `/helix/streams` (via `SupabaseAuth.fetchLiveInfo`) a cada 15 s e mostra `Twitch: ao vivo · N espectadores`, `Twitch ainda não detectou a live` ou `Não foi possível consultar a Twitch`. Ajuda a separar "app transmitindo" de "Twitch reconhecendo a live".
- **Túnel:** `RtmpsTunnel` registra no Logcat (tag `RtmpsTunnel`) os bytes encaminhados a cada 5 s e o total ao encerrar.
- Versão 2.7.2 / versionCode 32.

## 2.7.3 — tema Ocean Redesign

- Paleta Ocean (`colors.xml`): `lp_bg #061321`, `lp_surface #0B2035`, `lp_surface_high #123451`, `lp_primary #087CCB`, `lp_accent #20D7E8` e demais tokens ajustados.
- `themes.xml`: `colorSecondaryContainer` usa `lp_primary_container`, `haloColor` `#3320D7E8` e ícones claros nas barras de status/navegação.
- `ic_launcher_foreground.xml`/`ic_launcher_background.xml`: ícone na paleta Ocean.
- `bg_list_item.xml` e `bg_preview.xml` passam a usar os tokens de cor.
- Nenhuma mudança funcional. Versão 2.7.3 / versionCode 33.

## 2.7.4 — redesign Neon (aplicado do clone ~/alert-overlay, com correções)

- **Paleta unificada em `colors.xml`** (sem tokens duplicados): `lp_primary #22D3EE`, `lp_on_primary #0A0F2D`, `lp_accent #E879F9`, `lp_on_accent #0A0F2D` (contraste corrigido; antes `#8B5CF6` dava 1,72:1 sobre o magenta), `lp_primary_container #123E62`, `lp_on_primary_container #F2FAFF`; demais tokens mantidos.
- **`themes.xml`**: tema usa os tokens existentes; cards com 28dp de raio, fundo `lp_surface_high` e contorno `lp_outline` sem elevação; botões em pílula (Filled/Outlined/Tonal) com contrastes corrigidos (tonal com texto `lp_on_surface`); tipografia 22/14/16sp; slider ciano/magenta.
- **Home (`fragment_home.xml`)**: status em destaque no topo, padding 24dp; título duplicado removido (a toolbar já mostra "Alert Overlay"); `statusOverlay` com `layout_weight`, `maxLines=1` e `ellipsize=end`.
- **Outras abas**: paddings 16/18dp uniformizados para 24dp em `fragment_alerts`, `fragment_gaming`, `fragment_system` e `fragment_window`.
- **Ícone**: `ic_launcher_foreground.xml` atualizado para `#FF22D3EE`/`#FFE879F9` (fundo `#061321` já era o mesmo).
- Versão 2.7.4 / versionCode 34.

## 2.7.5 — menu lateral + superficies de vidro (clone ~/alert-overlay, com correções)

- **Navegação:** `activity_main.xml` virou `DrawerLayout` com `MaterialToolbar` + `NavigationView` (284dp) e `drawer_menu.xml`; a `BottomNavigationView` foi removida. `MainActivity` usa `setNavigationItemSelectedListener`, `toolbar.setNavigationOnClickListener`, `navigateTo()` reescrito (troca de fragmento + `closeDrawers()`) e um `OnBackPressedCallback` que fecha o menu antes de sair.
- **Ícone do menu:** `ic_menu.xml` (hambúrguer) em `app:navigationIcon` com `navigationIconTint` ciano — o clone usava `ic_home` como ícone de menu.
- **Tema:** `Theme.GlassOverlay` **sem janela translúcida** (o clone usava `windowIsTranslucent=true`, `windowBackground=transparent` e `colorBackground=#00000033`, o que deixava o app vazando o papel de parede). Fundo opaco `lp_bg`, `windowContentOverlay` removido.
- **Vidro contido nos cards:** `GlassCardView` com `glass_bg_light` `#14FFFFFF`, contorno `glass_border` `#4022D3EE` e raio 24dp; a paleta continua a unificada da 2.7.4 (ciano `#22D3EE` / magenta `#E879F9`), sem os tokens `*Neon` duplicados. `colorOnSecondary` fica `#0A0F2D` (o clone voltou para `#8B5CF6`, 1,72:1) e o botão tonal usa `lp_on_surface`.
- **Home:** mesmo layout da 2.7.4 (status no topo, sem título duplicado, `maxLines`/`ellipsize`), cards agora em `GlassCardView`.
- **Textos:** `nav_header` sem strings fixas — usa `@string/app_name` e a nova chave `nav_header_subtitle`; nova chave `nav_open_menu`. 459 chaves em `values`, `values-en` e `values-es`.
- As 21 `MaterialCardView` das abas Alertas, Jogo, Sistema e Janelas usam `GlassCardView`; paddings externos seguem 24dp.
- Versão 2.7.5 / versionCode 35.

## 2.7.6 — Retro Arcade (clone ~/alert-overlay, com correções)

- **Paleta (`colors.xml`):** base `#0D0D0D`/`#1A1A1A`/`#2A2A2A`, primária coral `#FF6B6B`, container amarelo `#FFD23F`, acento azul `#38BDF8`. `lp_on_primary` corrigido para `#0D0D0D` (o clone usava branco sobre coral = 2,78:1; agora 6,9:1); `lp_on_surface_variant` subiu para `#9E9E9E` (5,4:1 sobre `lp_surface_high`).
- **Tema (`Theme.LivePixOverlay`):** cards/botões com cantos 0dp e bordas 2dp, tema opaco, sem tokens `glass_*`.
- **Banner de status (`fragment_home.xml` + `HomeFragment.kt`):** o clone pintava o banner de coral mas o código forçava texto azul/laranja/cinza sobre ele. Agora o fundo e o texto mudam juntos por estado: ativo → `lp_success` com texto `lp_on_accent`; oculto → `lp_warning` com texto `lp_on_accent`; inativo → `lp_surface_high` com texto `lp_on_surface`. `maxLines=2`/`ellipsize=end` no banner.
- **Home:** banner + grade 2×2 de ações (120dp de altura mínima, `wrap_content` para não cortar com fonte grande), card de último alerta e atalhos Jogo/Diagnóstico; padding externo e dos cards em 24dp.
- **Menu lateral:** mantido o drawer da 2.7.5 (hambúrguer `ic_menu`, strings localizadas, voltar fecha). Item selecionado usa `res/color/nav_item_text.xml` e `nav_item_icon.xml`: texto/ícone escuros sobre a pílula amarela (antes texto claro sobre amarelo).
- **Ícone:** `ic_launcher_foreground.xml` em `#FFFF6B6B`/`#FFFFD23F`, fundo `#0D0D0D`.
- Dependência `androidx.drawerlayout:drawerlayout:1.2.0` declarada explicitamente. 459 chaves de string nos 3 idiomas.
- Versão 2.7.6 / versionCode 36.

## 2.7.7 — Gaming HUD (clone ~/alert-overlay, com correções)

- **Paleta (`colors.xml`):** fundo `#05070D`, superfícies `#0A0F18`/`#101A28`, primária ciano `#00F0FF` com `lp_on_primary` `#001018`, destaque verde `#39FF14`, contorno `#1F6F7A`, erro `#FF3B5C`, aviso `#FFB000`. Contrastes verificados: botão preenchido ~14:1, tonal ~10,7:1, banner verde/âmbar/cinza sobre `#0A2A33` ~10,7:1 / ~8:1 / ~5,8:1.
- **Tema (`Theme.LivePixOverlay`):** cards 20dp com borda ciano de 1dp (`Widget.LivePix.Card` com parent `Widget.Material3.CardView.Outlined` — o clone voltou a usar `Widget.Material3.CardView`, que não existe no Material 1.12), botões em pílula em caixa alta com `letterSpacing`, títulos 20sp em caixa alta.
- **Home:** cabeçalho `// ALERT OVERLAY` vindo de string localizada (`home_hud_label`), banner com `bg_hud_banner` (painel arredondado de 20dp com borda ciano), `maxLines=2`/`ellipsize=end`, grade 2×2 com `minHeight` 120dp/`wrap_content`, padding 24dp.
- **`HomeFragment`:** o fundo HUD é mantido e só a **cor do texto** muda por estado (verde ativo, âmbar oculto, azul-acinzentado inativo); removido o `setBackgroundColor` que apagava o painel.
- **Aba Jogo (`fragment_gaming.xml`):** cabeçalho HUD `// MODO JOGO / CONTROLE DE OVERLAY` com strings localizadas (`gaming_hud_label`, `gaming_hud_title`), primeiro card com margem de 16dp, padding 24dp mantido; newline no fim do arquivo.
- **Login (`TwitchLoginActivity`):** botão de entrar com ícone `ic_twitch` + texto `auth_login_button` + `iconPadding`; o clone tinha deixado só o ícone, sem rótulo visível.
- **Menu lateral:** cabeçalho HUD com `@string/app_name` em caixa alta e `nav_header_subtitle` agora `// GAMING HUD` nos 3 idiomas (sem strings fixas no layout); item selecionado continua com seletor de cor (ciano escuro/`lp_on_primary_container` sobre `lp_primary_container`).
- **Ícone:** `ic_launcher_foreground.xml` em `#FF00F0FF`/`#FF39FF14` com fundo `#05070D`. 462 chaves de string nos 3 idiomas.
- Versão 2.7.7 / versionCode 37.

## 2.7.8 — Ocean Gaming (zip AlertOverlay-Gaming-Redesign.zip, com correções)

- **Paleta (`colors.xml`):** fundo `#070B16`, superfícies `#0D1426`/`#141F38`, primária `#18C8FF` (texto `#001321`), container `#102D50` (texto `#B9EDFF`), destaque violeta `#9B5CFF` (texto `#17052F`), sucesso `#35E58A`, erro `#FF5578`, aviso `#FFC45C`. `lp_outline` passou de `#31517D` para `#3B6599` (contraste ~3:1 sobre `lp_surface`).
- **Tema:** `Widget.LivePix.Card` 22dp, borda `lp_outline` de 1dp e elevação 1dp; botões em pílula sem caixa alta (`letterSpacing` 0.02); títulos 20sp em ciano; slider com halo `#3318C8FF`.
- **Gradientes:** `bg_hud_banner` (painel do hero), `bg_preview` (cartão de status) e `bg_toolbar` (barra superior) novos.
- **Home (`fragment_home.xml`):** rótulo `home_stream_label`, painel hero com `home_hero_title`/`home_hero_subtitle` e o `statusOverlay` dentro dele, seção `home_quick_controls`, grade 2×2 (minHeight 76/76/64/64) e atalhos; `ellipsize=end` no `statusOverlay`. Os 4 textos que estavam fixos no layout foram para os 3 idiomas.
- **`HomeFragment`:** sem mudança de lógica — o `statusOverlay` continua com fundo `bg_preview` e texto verde/âmbar/azul-acinzentado por estado (contrastes ~9:1 / ~9:1 / ~7:1).
- **Ícone:** `ic_launcher_foreground.xml` em `#FF18C8FF`/`#FF9B5CFF` com fundo `#070B16`. 466 chaves de string nos 3 idiomas.
- Versão 2.7.8 / versionCode 38.

