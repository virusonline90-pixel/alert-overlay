# Alert Overlay (Android)

**Idiomas:** **Português (Brasil)** · [English](README.en.md) · [Español](README.es.md)

Aplicativo Android nativo (Kotlin, Views + Material 3, MVVM, DataStore, Coroutines)
**universal**: exibe até **3 janelas flutuantes simultâneas**
(`SYSTEM_ALERT_WINDOW`) sobre outros aplicativos, cada uma com **URL própria**
(http/https) e estilo de alerta próprio, definida pelo usuário. Não há URL
padrão embutida. Inclui
**Modo Jogo** genérico (compatível com qualquer jogo, sem exclusividade de
título) e **diagnóstico de captura** via `MediaProjection`.

### Novidades da versão 2.7.8
- **2.7.8 (Ocean Gaming):** nova paleta em azul profundo com ciano `#18C8FF` e violeta `#9B5CFF`; cards de 22dp com borda azul, botões em pílula sem caixa alta, barras e painéis com gradiente. A Home ganhou um painel principal com título, subtítulo e o cartão de status dentro dele, além da seção "Controles rápidos" com a grade de ações e atalhos. Textos novos nos 3 idiomas. Sem mudanças funcionais.

### Novidades da versão 2.7.7
- **2.7.7 (Gaming HUD):** novo visual em todo o app — fundo quase preto `#05070D`, ciano neon `#00F0FF` como cor principal, verde `#39FF14` como destaque, cards arredondados (20dp) com borda ciano de 1dp, botões em pílula com texto em caixa alta e espaçamento de letra. A Home ganhou um cabeçalho estilo HUD (`// ALERT OVERLAY`) e o banner de status virou um painel HUD arredondado; o texto do banner muda de cor conforme o estado (verde ao vivo, âmbar oculto, azul-acinzentado inativo). A aba Jogo ganhou o cabeçalho `// MODO JOGO / CONTROLE DE OVERLAY`. O ícone do app passou para ciano/verde e a tela de login usa o ícone da Twitch no botão de entrar. Sem mudanças funcionais.

### Novidades da versão 2.7.6
- **2.7.6 (Retro Arcade):** nova identidade visual em todo o app — base escura neutra com coral `#FF6B6B`, amarelo `#FFD23F` e azul `#38BDF8`, cantos retos e bordas de 2dp nos cards e botões. A Home foi reorganizada: **banner de status** grande no topo (muda de cor conforme o estado: azul ao vivo, laranja oculto, cinza inativo), **grade 2×2 de ações** (ativar overlay, testar alerta, ocultar, recarregar), card de último alerta e atalhos para Jogo e Diagnóstico. O menu lateral foi mantido com o item selecionado em destaque legível e o ícone do app passou para a nova paleta. Sem mudanças funcionais.

### Novidades da versão 2.7.5
- **2.7.5 (menu lateral + vidro):** a navegação passou para um **menu lateral** aberto pelo ícone no topo, com cabeçalho, ícones e o item da aba atual marcado; voltar fecha o menu. Os cards das cinco abas ganharam superfície de **vidro** (fundo translúcido sobre base opaca, contorno ciano e cantos de 24dp), mantendo a paleta neon e a tipografia de 22/14/16sp. O título duplicado da Home saiu (a toolbar já mostra o nome) e o espaçamento interno segue 24dp. As cinco abas continuam iguais em conteúdo.

### Novidades da versão 2.7.4
- **2.7.4 (redesign Neon):** nova identidade visual em todo o app — paleta neon (ciano `#22D3EE` como primária e magenta `#E879F9` como destaque), cards com cantos de 28dp, botões em pílula, tipografia maior (títulos 22sp, textos 16sp, rótulos 14sp) e espaçamento interno uniforme de 24dp nas cinco abas. A Home ganhou o status em destaque no topo, o ícone do app foi atualizado para a nova paleta e os contrastes de `colorOnSecondary` e do botão tonal foram corrigidos. Nenhuma mudança funcional.

### Novidades da versão 2.7.3
- **2.7.3 (tema Ocean Redesign):** nova paleta azul-oceano aplicada a todo o app e ao ícone (fundo `#061321`, superfícies `#0B2035`/`#123451`, primária `#087CCB`, destaque `#20D7E8`); barras de status/navegação com ícones claros e `bg_list_item`/`bg_preview` usando os tokens de cor compartilhados. Nenhuma mudança funcional.

### Novidades da versão 2.7.2
- **2.7.2 (diagnóstico da live na Twitch):** enquanto a transmissão está ativa, a linha de status passa a mostrar também o que a API da Twitch enxerga: `Twitch: ao vivo · N espectadores` ou `Twitch ainda não detectou a live` (atualizado a cada 15 s, consulta à `/helix/streams`). O `RtmpsTunnel` registra no Logcat (tag `RtmpsTunnel`) quantos bytes foram encaminhados a cada 5 s, para confirmar que os dados estão saindo do túnel.

### Novidades da versão 2.7.1
- **2.7.1 (cronômetro e vídeo):** o cronômetro da live agora guarda o horário de início no controlador da transmissão, então continua de onde parou se a tela do app for recriada/fechada e reaberta durante a live. Enquanto a live está ativa a linha de status mostra também o bitrate recebido do encoder (ex.: `2.500 kbps`), útil para saber se o vídeo está sendo enviado; o Logcat (tag `TwitchStreamService`) registra bitrate e quadros de vídeo enviados/descartados. No modo paisagem a captura não é mais girada/esticada (orientação da câmera fixada em 0, como recomenda o RootEncoder para `ScreenSource`).

### Novidades da versão 2.7.0
- **2.7.0 (transmissão RTMPS refeita):** novo `RtmpsTunnel` faz o RootEncoder falar RTMP apenas com `127.0.0.1` e repassa os bytes por uma conexão TLS até a Twitch, resolvendo o erro de `checkServerTrusted` causado pela configuração de rede por domínio. A sonda de ingest testa RTMPS e RTMP antes da captura, com mensagens específicas para DNS, porta bloqueada, TLS e queda no meio da live. 60 fps agora usa bitrate 50% maior (até 6 Mbps), e a aba Sistema mostra `NSC ok` ao lado da versão. Guia completo em [`PASSO_A_PASSO_TWITCH.md`](PASSO_A_PASSO_TWITCH.md).

### Novidades da versão 2.6.9
- **2.6.9 (sonda de ingest):** antes de iniciar a captura de tela, o app testa DNS, TCP e TLS dos servidores de ingest da Twitch e escolhe o primeiro que responde; se nenhum responder, a tela mostra o motivo (DNS, porta bloqueada ou TLS) em vez de ficar em “Conectando”. No Android 14+ o app não recria mais a captura para tentar outro ingest; abaixo disso o fallback continua. Arquivo `TwitchIngestProbe.kt` adicionado e mensagens novas em PT/EN/ES.

### Novidades da versão 2.6.8
- **2.6.8 (diagnóstico da transmissão):** a transmissão para a Twitch agora registra etapas de diagnóstico no Logcat (preparação do encoder, início da conexão, falha/fallback de ingest, desconexão e erro de autenticação) para facilitar a identificação de problemas no aparelho. As regras do ProGuard também foram atualizadas para preservar o RootEncoder em builds release.

### Novidades da versão 2.6.7
- **2.6.7 (mais opções de live):** o cartão **Transmissão para a Twitch** ganhou novas configurações: taxa de quadros **30/60 fps** (60 fps disponível em 720p/1080p; 480p permanece em 30 fps), qualidade do áudio (**96/128/160 kbps**), contagem regressiva antes de iniciar (**desligada, 3 s, 5 s ou 10 s**), opção **manter a tela ligada durante a transmissão** e contador de tempo da live no status. As preferências ficam salvas no aparelho.

### Novidades da versão 2.6.6
- **2.6.6 (estabilidade da transmissão):** `WakeLock` parcial e `WifiLock` (modo alto desempenho) mantidos enquanto a live está ativa, liberados ao parar/falhar, para o Android não suspender o processador ou a rede com a tela apagada/em segundo plano. Codecs definidos explicitamente como **H.264 + AAC** antes do `prepare`, mantendo keyframe a cada **2 s**, 30 fps, áudio 44,1 kHz/128 kbps e os bitrates 480p/720p/1080p já existentes.

### Novidades da versão 2.6.5
- **2.6.5 (ingest oficial + timeout de conexão):** endpoints trocados para os publicados pela Twitch: RTMPS global `rtmps://ingest.global-contribute.live-video.net:443/app/` e fallback RTMP de São Paulo `rtmp://sae10.contribute.live-video.net:1935/app/`. Cada tentativa tem timeout de **30 s** (cancelado ao conectar, falhar ou encerrar); se o RootEncoder ficar preso em “Conectando”, o app avança para o fallback e, se necessário, mostra erro. O status indica o protocolo em uso (`Conectando à Twitch (RTMPS/RTMP)…`). Correção recebida no pacote `alert-overlay-twitch-fix.zip`, com as mensagens novas traduzidas nos 3 idiomas.

### Novidades da versão 2.6.4
- **2.6.4 (estado “Parado” após iniciar):** o `onDisconnect` do RootEncoder podia chegar durante a conexão/retentativa e zerar o status para `IDLE` (“Parado.”), escondendo o erro e encerrando o serviço antes do fallback. Agora `onDisconnect` é ignorado enquanto a conexão está em `PREPARING` ou há falha/retentativa em andamento (`failureInProgress`/`retryingEndpoint`), então o erro ou a troca de ingest aparecem corretamente.

### Novidades da versão 2.6.3
- **2.6.3 (conexão RTMPS):** se o ingest RTMPS (`rtmps://live-api-s.twitch.tv:443/app/`) falhar ao conectar, o app tenta automaticamente o ingest legado (`rtmp://live.twitch.tv/app/`) na mesma sessão de captura; se ambos falharem, a tela de status mostra os dois motivos. Botão **Parar transmissão** e cancelamentos continuam funcionando durante a tentativa.

### Novidades da versão 2.6.2
- **2.6.2 (correção da transmissão):** as fontes de captura (`ScreenSource` e áudio) agora são criadas já no construtor do `GenericStream`, antes de `prepareVideo`/`prepareAudio`. Antes, a troca de fonte depois do `prepare` deixava a captura de tela e o áudio sem inicialização (largura/altura 0), então a live nunca subia. O envio passou a usar o ingest oficial RTMPS (`rtmps://live-api-s.twitch.tv:443/app/`), com a stream key cifrada em trânsito.

### Novidades da versão 2.6.1
- **2.6.1:** ajustes na segurança.
- **2.6.0:** login obrigatório com a conta Twitch via **Supabase Auth** (OAuth 2.0 + PKCE) e perfis de usuário no Supabase. A sessão e os tokens ficam fora do backup/exportação. Com a conta conectada, o app obtém a **stream key automaticamente** pela API Helix da Twitch (escopo `channel:read:stream_key`) — sem colar a chave; a chave manual continua disponível. Configuração do backend em [`AUTH_SETUP.md`](AUTH_SETUP.md).
- **2.4.0:** transmissão própria para a Twitch por RTMP na aba Sistema (captura da tela com `MediaProjection` + encoder RootEncoder), com qualidade 480p/720p/1080p e áudio (microfone, interno ou ambos). A stream key fica só neste aparelho e não entra no backup/exportação.
- **2.3.0:** o Modo Jogo deixou de ter um interruptor mestre. Posicionamento seguro, mostrar somente durante alertas, modo passivo, redução de animações, ocultar controles e duração mínima agora são opções independentes; ative só as que quiser.
- **Correção 2.2.5:** o widget agora usa a largura e a altura úteis da janela (com zoom proporcional), a faixa de 34 px dos controles é removida no Modo Jogo e a escala do alerta de 10% a 200% é aplicada ao conteúdo sem recorte no tamanho normal.
- **Correção 2.2.4:** alertas e imagens agora ocupam a janela inteira (largura e altura) em vez de ficarem recortados; páginas de imagem/QR se ajustam à janela mantendo a proporção.
- **Correção 2.2.3:** URLs de imagem (ex.: QR code) agora aparecem no Modo Jogo: URLs de imagem/QR ficam visíveis automaticamente, redirecionamentos para outro host (CDN) são seguidos dentro da janela em vez de abrir o navegador, e a imagem recarrega quando a janela volta a ficar visível.
- **Correção 2.2.2:** janelas de conteúdo estático (ex.: QR code de doação) podem ser mantidas visíveis no Modo Jogo, mesmo com “Mostrar overlay somente durante alertas” ligado. Ative “Manter visível no Modo Jogo” na aba Janelas.
- **Correção 2.2.1:** no Modo Jogo o alerta não é mais encurtado; a duração configurada prevalece e a duração do jogo serve como piso.
- **Cartão nativo para doações reais** (opcional, por janela): usa o mesmo cartão de teste no lugar do visual do widget; a WebView continua carregada para detectar doações.
- **Leitura em voz (TTS)** da mensagem, com volume, limite de caracteres e lista de palavras bloqueadas.
- **Faixas por valor** (pequena/média/grande) com duração, tamanho do alerta e som próprios; valor ilegível usa a faixa pequena.
- **Importar/exportar configurações** em JSON, com validação antes de aplicar e sem senhas/tokens.
- **Atualização obrigatória** com aviso de 2 dias antes do bloqueio, notas da release no diálogo e verificação SHA-256 obrigatória.
- **Login com a Twitch (Supabase Auth)**: tela inicial obrigatória com **Entrar com Twitch** (OAuth oficial + PKCE); perfis no Supabase; sessão e tokens protegidos; botão **Sair da conta** no cartão da conta.
- **Stream key automática**: com a conta conectada, o app busca a chave pela API Helix (`GET /helix/streams/key`) e preenche o campo; botão **Obter stream key da conta** e busca antes de iniciar a transmissão. O escopo `channel:read:stream_key` é solicitado no login.
- **Transmissão própria para a Twitch (RTMP)**: aba Sistema → cartão **Transmissão para a Twitch**. Captura a tela do aparelho (incluindo o overlay) com `MediaProjection` e envia para `rtmps://ingest.global-contribute.live-video.net:443/app/<stream key> (RTMPS/TLS; fallback `rtmp://sae10.contribute.live-video.net:1935/app/`)`, sem precisar do app da Twitch. Qualidade 480p/720p/1080p e áudio (microfone, interno ou ambos; interno exige Android 10+). A stream key fica em preferências privadas e **não** entra no backup/exportação.
- **Wrapper do Gradle 8.9** incluído no projeto para compilar com `./gradlew assembleDebug`.

- **Pacote:** `gg.alertoverlay.app` (versão 2.7.8 / versionCode 38; pacote novo, instale
  como app novo — não atualiza por cima do antigo `gg.livepix.overlay`)
- **minSdk:** 26 (Android 8) · **targetSdk / compileSdk:** 34 / 35
- **URL:** definida pelo usuário em cada janela (aba **Janelas**); o app não traz URL padrão embutida
- **Baixar o APK pronto (não precisa compilar):**
  [GitHub Releases — AlertOverlay-debug.apk](https://github.com/virusonline90-pixel/alert-overlay/releases/latest)
  (build local: `AlertOverlay-debug.apk`; SHA-256 `fec1b526f9c32fc7e028d36f78cf1f1525f739a423915631f15f28a5329e472a`)

> Leia também [`LIMITACOES.md`](LIMITACOES.md) e [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md).
> Em resumo: o APK foi compilado e verificado estruturalmente neste ambiente, mas
> **não foi possível executá-lo em um aparelho** durante o desenvolvimento. A
> compatibilidade com o app oficial da Twitch **não foi comprovada** e depende de
> um teste de transmissão feito por você (roteiro abaixo).

---

## 1. Funcionalidades implementadas

### Múltiplas janelas e URL própria
- Até **3 janelas simultâneas** (cada uma é uma WebView própria), com **URL,
  nome, tamanho, posição, opacidade, borda e estilo de alerta
  independentes** (salvos no DataStore por janela).
- Na aba **Janelas**: chips para selecionar a janela ativa, botões **Adicionar
  janela** / **Remover janela** e campo **URL da janela (http/https)** com
  **Aplicar URL e recarregar**. A URL é validada (`http://` ou `https://` com
  host); ao mudar, a janela recarrega a nova página.
- Cada janela tem sua própria barra de controles enxuta (arrastar, recarregar,
  fechar) e pode ser fechada individualmente; fechar a última encerra o serviço.
  A notificação e a tela Início mostram o estado consolidado.
- O teste de alerta nativo é exibido na **janela selecionada** na aba Janelas.
- HTTP em texto claro está habilitado (`usesCleartextTraffic=true`) para aceitar
  URLs http:// escolhidas pelo usuário; HTTPS continua recomendado.

### Widget (WebView transparente)
- **Importante:** o template oficial do widget LivePix (tipo `notification`) só
  desenha o cartão quando chega um alerta. Entre alertas a janela fica
  transparente/vazia; isso é o comportamento normal do widget, não uma falha. Use
  **Testar alerta** para confirmar que a janela está funcionando.
- O cartão do widget LivePix tem **600×130 CSS px**. Por isso a janela nasce em
  **600×172 dp** (cabe o cartão inteiro em paisagem). `dom_observer.js` só aplica
  ajustes específicos do LivePix (`#app` e `fit` do contêiner `.livepix--widget--animation-container`)
  quando o host é `livepix.gg`; nas demais URLs o script apenas tenta deixar o
  fundo transparente e observar alertas.
- Ao conectar, aparece por 8 s o aviso "Conectado — aguardando alertas".
- Sem barra de endereço, abas, zoom ou controles de navegador; fundo transparente;
  JavaScript/DOM storage habilitados; áudio liberado sem gesto do usuário
  (`mediaPlaybackRequiresUserGesture = false`); `allowFileAccess = false`.
- Navegação restrita ao host da URL configurada e seus subdomínios (ignorando
  `www.`); qualquer outro link é bloqueado dentro do overlay e aberto no
  navegador externo. O bridge JS só recebe eventos de páginas dentro do domínio
  configurado.
- Erros de SSL **não** são ignorados (o handler cancela a conexão).
- Tratamento de erro de carregamento (erro de rede/HTTP/SSL/renderizador) com
  mensagem na janela e **reconexão automática com backoff** (2 s, 4 s, 8 s, 16 s,
  32 s, 60 s) e contagem regressiva na notificação e na tela inicial.
- Injeção de script (best-effort) em `assets/dom_observer.js`:
  1. tenta deixar o fundo do documento transparente;
  2. observa inserções no DOM para **detectar** alertas exibidos pelo widget e
     alimentar fila/histórico do app. Não forja nem substitui alertas reais.
- Nenhum dado pessoal é coletado; histórico de alertas e capturas ficam apenas no
  armazenamento privado do app (`filesDir`).

### Janela flutuante (`WindowManager`)
- `TYPE_APPLICATION_OVERLAY` com:
  - `FLAG_NOT_FOCUSABLE` — nunca rouba foco/teclado do jogo;
  - `FLAG_NOT_TOUCH_MODAL` — toques fora da janela seguem para a camada de baixo;
  - `FLAG_HARDWARE_ACCELERATED`.
- Personalização: largura, altura, opacidade, cantos arredondados, borda,
  margem, bloqueio de posição, mostrar/ocultar controles, mostrar/ocultar janela
  e fechar overlay.
- A janela é **interativa por padrão** (arrastar, botões e alça de redimensionar
  funcionam). Arrastar pela barra superior; redimensionar pela alça no canto
  inferior direito (respeita tamanho mínimo/máximo e margens). Posição e tamanho
  são salvos automaticamente (DataStore) e restaurados ao reabrir.
- Posicionamento por coordenadas (X/Y em pixels) e restauração da posição padrão.

### Alertas
- Fila FIFO com limite configurável, botão **limpar fila**, histórico persistido
  (máx. 100 por padrão) com botão **limpar histórico**.
- Botão **Testar alerta**: exibe um cartão nativo de teste dentro do overlay
  (marcado como "ALERTA DE TESTE"; **não** é um alerta real do LivePix).
- Estilo configurável **por janela** (fonte, **tamanho próprio da mensagem**,
  cores, fundo, opacidade, preenchimento, espaçamento, cantos, exibir
  nome/valor/mensagem, tempo de exibição, animação de entrada/saída, som e
  volume) aplicado aos **alertas nativos de teste/pré-visualização** e à escala
  do alerta real daquela janela. A aba Alertas sempre edita a janela selecionada
  na aba Janelas.
- O controle **“Tamanho do alerta”** (aba Alertas, **10%–200%**) escala o
  cartão inteiro (textos, espaçamentos, preenchimento, cantos) sem mudar o
  tamanho da janela nem a barra de controles. No cartão nativo de
  teste/pré-visualização a escala é exata; nos alertas reais o app mede o
  WebView com largura mínima de 600 CSS px (o cartão nativo do widget),
  centraliza e escala o próprio WebView (zoom visual estilo navegador), que
  pega tudo o que o widget desenha — inclusive conteúdo em iframe. Em 100% o
  alerta ocupa a largura da janela sem cortar nas laterais, mesmo em janelas
  menores que 600 dp; abaixo de 100% sobram margens transparentes dos lados.
  Acima de 100% o alerta pode ultrapassar os limites da janela e ser cortado;
  redimensione a janela se quiser vê-lo maior.
- O controle **“Tamanho da mensagem”** (aba Alertas, **10%–200%**) altera somente o texto da
  mensagem, sem mudar o tamanho da janela nem o nome/valor. Em alertas de teste
  ele atua no cartão nativo; nos alertas reais ele injeta CSS no widget
  (best-effort) para reduzir/ampliar o texto da mensagem. A aparência e o áudio dos
  alertas **reais** são definidos pelo próprio widget do LivePix — o app não
  consegue reestilizar o conteúdo interno dele (ver `LIMITACOES.md`).

### Modo Jogo (genérico, para qualquer jogo)
- O Modo Jogo é uma configuração global (não altera tamanhos/posições/estilos
  individuais das janelas): quando ativado, todas as janelas usam posicionamento
  por canto seguro, modo passivo, redução de animações e duração de alerta do
  jogo. A aba **Janelas** continua editando a janela selecionada.
- Funciona com qualquer jogo: não há detecção de pacote, presets ou referências
  exclusivas de um título específico. O usuário configura o canto preferido e
  quais regiões genéricas de controles (minimapa/canto superior esquerdo,
  botões de ação/inferior direito, joystick/inferior esquerdo, faixa superior)
  devem ser evitadas.
- "Mostrar somente durante alertas": a janela fica colapsada (1×1 px, invisível,
  não tocável, WebView continua carregada) e aparece só quando há alerta.
- Modo passivo (`FLAG_NOT_TOUCHABLE`) no jogo: toques atravessam a janela e vão
  para o jogo; nesse estado os controles ficam ocultos e o controle é feito pelo
  app ou pela notificação.
- Posicionamento seguro: o app tenta o canto preferido e, se colidir com uma
  região proibida ativa, escolhe o próximo canto livre (`SafeAreaManager`).
- Duração própria dos alertas no jogo e opção de reduzir animações para economizar
  CPU/GPU.

### Atualização obrigatória interna
- Ao abrir (ou voltar ao app após 1 h), o app consulta a última release pública no GitHub (`releases/latest`) por HTTPS. Se houver uma versão mais nova que a instalada, mostra um diálogo **não cancelável** de atualização obrigatória, bloqueando o uso do app.
- O APK é **baixado dentro do próprio app** (com barra de progresso e verificação SHA-256 quando a release informa o digest) e gravado no cache privado. O app nunca abre o GitHub nem o navegador para atualizar.
- Se o Android ainda não permitir "instalar apps desconhecidos" para o Alert Overlay, o diálogo explica e oferece o atalho de permissão; ao voltar, o instalador do sistema abre automaticamente. A confirmação final é feita na tela padrão do Android (ação do usuário exigida pelo sistema).
- Sem internet ou se a API falhar, o app abre normalmente e tenta de novo depois; a checagem não atrapalha o uso offline.

### Diagnóstico de captura e Twitch
- `CaptureDiagnosticService` (FGS `mediaProjection`, consentimento explícito via
  `createScreenCaptureIntent` a cada teste):
  1. esconde o overlay e captura o quadro A;
  2. mostra o overlay e captura o quadro B;
  3. compara os pixels dentro da área do overlay × fora dela.
- Resultado salvo em `filesDir/captures/` (PNGs + relatório `.txt`) e exibido na
  tela **Sistema**, com botão de copiar relatório.
- O teste responde **somente** se a projeção de tela do próprio Android inclui a
  janela `SYSTEM_ALERT_WINDOW`. Ele **não** acessa nem avalia o app da Twitch.
- **Transmissão RTMP (`TwitchStreamService`)**: FGS `mediaProjection|microphone`,
  encoder `GenericStream` (RootEncoder) + `ScreenSource` + `MixAudioSource`.
  Usa a stream key informada pelo usuário e mostra o estado (preparando, ao vivo,
  erro) na tela Sistema e na notificação. A captura exige consentimento do Android
  por sessão; apps com `FLAG_SECURE`/DRM aparecem pretos.

### Idiomas da interface
- Interface disponível em **Português (Brasil)** (padrão), **English** e **Español**,
  com opção **Seguir o sistema** em **Sistema → Idioma do app**. A escolha é
  persistida e aplicada na hora (a Activity é recriada), sem reiniciar o app.
- Todos os textos visíveis do app saem de recursos Android (`res/values`,
  `res/values-en`, `res/values-es`): abas, telas, botões, dicas, toasts, diálogos,
  estados da notificação, erros de carregamento/SSL/rede do widget, relatório e
  vereditos do diagnóstico de captura e o diálogo de atualização obrigatória.
- O rodapé de navegação, os nomes padrão das janelas ("Janela 1"/"Window 1"/
  "Ventana 1") e os rótulos das áreas do Modo Jogo também são traduzidos; nomes
  personalizados de janelas são preservados. A tradução vale para a interface do
  app, não para o conteúdo carregado de cada site/URL. `locales_config.xml`
  declara pt-BR, en e es para o seletor de idioma por app do Android 13+.

### Interface
- Tema escuro com detalhes roxo/azul, Material 3, cantos arredondados, navegação
  inferior com 5 telas: **Início**, **Janelas**, **Alertas**, **Jogo**, **Sistema**.
- Barra da janela: arrastar `⠿`, **modo mover `✥`** (botão pequeno que ativa uma
  camada de arraste em toda a janela, para reposicionar de qualquer ponto), recarregar `⟳` e fechar `✕`.
- Tela Início: status do overlay, estado do widget/conexão, modo ativo
  (Normal/Jogo) e passivo, ativar/desativar, mostrar/ocultar, recarregar, testar
  alerta e atalho para o Modo Jogo.
- Tela Sistema: permissões (sobreposição, notificações, otimização de bateria),
  início automático no boot, diagnóstico de captura, status Twitch instalado,
  informações do app e dicas de economia de recursos.

---

## 2. Arquitetura

```
app/src/main/java/gg/alertoverlay/app/
  AlertOverlayApp.kt            Application (inicializa DataStore/AlertCenter)
  MainActivity.kt               Activity única + BottomNavigationView
  BootReceiver.kt               Início automático opcional (BOOT_COMPLETED)
  storage/
    AppSettings.kt              Modelos + JSON manual (org.json); janelas, URL e estilos por janela
    SettingsRepository.kt       DataStore Preferences (documento JSON versionado)
  overlay/
    OverlayController.kt        StateFlow de estado + OverlayCommands (Intents)
    OverlayService.kt           FGS specialUse; orquestra até 3 janelas, URLs, fila, notificação
    OverlayWindowManager.kt     WindowManager por janela, flags, layout, arrastar/redimensionar
  web/
    WidgetWebView.kt            WebView transparente por janela, URL configurável + backoff de reconexão
    WidgetWebClient.kt          Restrição ao host configurado, erros, injeção de script
    AlertJsBridge.kt            @JavascriptInterface -> AlertEvent (sanitizado)
  alerts/
    AlertEvent.kt / AlertCenter.kt  Modelo, histórico persistido, fila, presenter
    AlertPresenter.kt           Exibição sequencial, animações, revelar/ocultar no Modo Jogo
    AlertCardFactory.kt         Cartão nativo (teste/pré-visualização)
    AlertSound.kt               Som curto de teste (SoundPool + res/raw/alert_preview.wav)
  gaming/
    SafeAreaManager.kt          Canto seguro / regiões proibidas genéricas
  capture/
    CaptureDiagnosticService.kt FGS mediaProjection + ImageReader + VirtualDisplay
    CaptureAnalyzer.kt          Diff de quadros por região
    CaptureReport.kt            Relatório/veredito
  ui/
    MainViewModel.kt            MVVM (StateFlows derivados do DataStore/Controlador)
    HomeFragment.kt / WindowSettingsFragment.kt / AlertSettingsFragment.kt
    GamingModeFragment.kt / SystemFragment.kt / AlertHistoryAdapter.kt
  util/
    Ui.kt (dp/px, tamanho de tela) / Permissions.kt / WindowGeometry.kt (clamp na tela)
    Localization.kt             idioma salvo (AppCompat), contexto localizado e nomes padrão de janela
app/src/main/assets/dom_observer.js
app/src/main/res/              layouts, tema Material 3, ícones vetoriais, menu
app/src/main/res/values*/       strings.xml em pt (padrão), en e es; locales_config.xml (pt-BR, en, es)
```

- Kotlin + AndroidX + Material 3 + ConstraintLayout + RecyclerView + Lifecycle/ViewModel
  + DataStore Preferences + Coroutines. Sem bibliotecas desnecessárias.
- Permissões: `INTERNET`, `ACCESS_NETWORK_STATE`, `SYSTEM_ALERT_WINDOW`,
  `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_SPECIAL_USE`,
  `FOREGROUND_SERVICE_MEDIA_PROJECTION`, `POST_NOTIFICATIONS`,
  `RECEIVE_BOOT_COMPLETED`. Não usa root, ADB, acessibilidade, localização,
  câmera, microfone ou contatos.

---

## 3. Como compilar

> O wrapper do Gradle 8.9 já está incluído (`gradlew`, `gradlew.bat` e `gradle/wrapper/`).

### Opção A — Android Studio (recomendado)
1. Abra a pasta `LivePixOverlay` no Android Studio (Ladybug/2024.2+; AGP 8.7.3,
   Kotlin 2.0.21, Gradle 8.9 via wrapper).
2. Aceite o download do Android SDK 35 / build-tools.
3. `Build > Build Bundle(s)/APK(s) > Build APK(s)` ou `./gradlew assembleDebug`
   (no Windows `gradlew.bat assembleDebug`).
4. APK gerado em `app/build/outputs/apk/debug/app-debug.apk`.

### Opção B — Script manual no Termux (foi como o APK entregue foi gerado)
O ambiente de desenvolvimento era um Infinix X6531 (Android 14, arm64) com Termux,
sem Android SDK x86_64. O script usa as ferramentas nativas do Termux:

```bash
pkg install openjdk-17 gradle kotlin aapt2 d8 apksigner zip unzip python
mkdir -p ~/sdk && cd ~/sdk
curl -L -o platform-35.zip https://dl.google.com/android/repository/platform-35_r02.zip
unzip -q platform-35.zip -d .
cd ~/LivePixOverlay
./scripts/build-apk.sh            # gera AlertOverlay-debug.apk
# Variáveis opcionais: ANDROID_JAR=... KOTLIN_LIB=...
```
O script: resolve as dependências Android via Gradle (`tools/deps`, projeto auxiliar
que baixa AARs/JARs do Google Maven/Maven Central), compila recursos com `aapt2`
(incluindo recursos das AARs), compila `R.java` e o código Kotlin, gera o DEX com
`d8`, empacota e assina com `apksigner` usando uma keystore de debug própria
(`debug.keystore`, senha `android`, alias `androiddebugkey`).

Para o login e a stream key automática funcionarem, configure o backend Supabase e
o app Twitch Developer conforme [`AUTH_SETUP.md`](AUTH_SETUP.md) e defina
`SUPABASE_URL`, `SUPABASE_ANON_KEY` e `TWITCH_CLIENT_ID` antes de compilar (o script
gera `BuildConfig.java` com esses valores). Sem essas propriedades o APK ainda
compila, mas abre a tela de "servidor não configurado" e não busca a stream key.

---

## 4. Instalação e primeiro uso

1. Copie o APK para o aparelho e instale (permita "instalar apps desconhecidos"
   para o gerenciador de arquivos). Requer Android 8.0+.
2. Abra **Alert Overlay** (instale como app novo; o pacote mudou para
   `gg.alertoverlay.app`). Na tela inicial, toque em **Entrar com Twitch** e
   autorize na página oficial da Twitch; o app só abre depois de validar a sessão
   (veja [`AUTH_SETUP.md`](AUTH_SETUP.md)).
3. Aba **Sistema** → **Conceder sobreposição** (o Android abre "Exibir sobre outros
   apps" → permita). Conceda também notificações (Android 13+). Opcional: desative
   a otimização de bateria para o app e ative "Iniciar overlay ao ligar o aparelho".
4. Aba **Início** → **Ativar overlay**. A notificação persistente "Alert Overlay —
   Ativo" aparece; a janela flutuante carrega a URL que você definiu na aba
   **Janelas**. Sem URL definida, ela mostra o aviso para configurar o endereço.
5. Aba **Janelas**: escolha a janela nos chips, edite a **URL** (qualquer
   http/https), adicione até 3 janelas e ajuste tamanho/posição/aparência de cada
   uma. Toque em **Testar alerta** na aba **Início** ou **Alertas** para confirmar
   que a janela selecionada e o cartão de teste aparecem.
6. Para jogar: aba **Jogo** → ativar **Modo Jogo**, escolher canto preferido e
   regiões de controles a evitar. Funciona com qualquer jogo. Inicie o jogo e,
   se for transmitir, use o cartão **Transmissão para a Twitch** na aba Sistema.

---

## 5. Transmissão para a Twitch

O Alert Overlay transmite **ele mesmo** a tela para a Twitch por RTMP, sem depender
do app oficial da Twitch.

1. Entre na sua conta Twitch na tela inicial do app (login obrigatório).
2. Abra **Sistema** → cartão **Transmissão para a Twitch**.
3. A **stream key** é obtida automaticamente pela conta conectada (API Helix da
   Twitch, escopo `channel:read:stream_key`) e preenchida no campo; o botão
   **Obter stream key da conta** repete a busca quando quiser. Se o campo estiver
   vazio ao tocar em **Iniciar transmissão**, o app busca a chave antes de conectar.
   * Alternativa manual: cole a stream key (Twitch → Painel do criador →
     Configurações → Transmissão). Em ambos os casos ela fica salva apenas neste
     aparelho (preferências privadas) e não entra no backup/exportação.
4. Escolha a **qualidade** (480p/720p/1080p) e o **áudio** (microfone, interno ou
   ambos). Áudio interno/mix exige Android 10+; em versões anteriores o app avisa e
   usa o microfone.
5. Toque em **Iniciar transmissão**, aceite a captura de tela do Android e a
   permissão de microfone. O botão vira **Parar transmissão** e a notificação mostra
   o estado.
6. Abra a live em outro aparelho para conferir.

Limitações: o token da Twitch dura cerca de 4 h; se ele expirar, saia da conta e
entre novamente para buscar uma nova stream key (a chave já salva continua
funcionando). O escopo `channel:read:stream_key` precisa ser autorizado no login.
Apps/jogos com `FLAG_SECURE` ou DRM aparecem pretos na transmissão; o Android pede
consentimento de captura a cada sessão; o microfone é obrigatório quando o áudio
está ligado. O diagnóstico de captura continua disponível para verificar se o
overlay entra na projeção do sistema.

## 6. Testes realizados

Ver [`RELATORIO_TESTES.md`](RELATORIO_TESTES.md). Em resumo:
- Compilação completa validada (aapt2 compile/link, javac, kotlinc, d8, apksigner).
- `aapt2 dump badging` e `apksigner verify` executados no APK final.
- Testes em aparelho (abertura, widget, Modo Jogo, transmissão Twitch) **não
  puderam ser executados** neste ambiente e estão descritos como roteiro de
  validação manual no relatório.

## 7. Código aberto e contribuição
- Licença **MIT** (veja [`LICENSE`](LICENSE)) — use, modifique, distribua e
  contribua livremente, mantendo o aviso de copyright.
- Guia de contribuição em [`CONTRIBUTING.md`](CONTRIBUTING.md).
- O workflow `.github/workflows/android.yml` compila o APK de debug no GitHub
  Actions a cada push/PR em `main`.
- Para publicar no GitHub:
  ```bash
  git init -b main
  git add .
  git commit -m "Initial commit: Alert Overlay"
  git remote add origin https://github.com/SEU_USUARIO/alert-overlay.git
  git push -u origin main
  ```
- **Nunca** envie `debug.keystore`, `*.jks`, `*.apk`, `local.properties`,
  `build/` ou `tools/deps/out/` — o `.gitignore` já os exclui. Para releases,
  gere uma keystore própria e guarde-a fora do repositório.

## 8. Privacidade e segurança

- Ajustes na segurança foram aplicados ao app e ao backend; detalhes não são divulgados.
- Sem coleta de dados, sem analytics, sem root/ADB/acessibilidade.
- O histórico de alertas e as capturas de diagnóstico ficam em `filesDir` do app.
- **Conta:** o login usa Supabase Auth com o provedor Twitch; a senha nunca passa pelo app. Sessão e tokens ficam fora do backup/exportação e são apagados no logout.
- **Stream key:** não entra no backup/exportação nem em logs.
- **Importar/exportar:** o JSON de configurações não inclui senhas, sessão, tokens nem stream key.
