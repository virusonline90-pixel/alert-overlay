# Limitações conhecidas — Alert Overlay

Este documento lista, sem rodeios, o que o aplicativo **não** consegue garantir ou
fazer. Vários itens são limites da plataforma Android, do widget do LivePix ou do
app da Twitch, e não bugs que possam ser corrigidos dentro deste projeto.

## 1. URL configurável e conteúdo de terceiros (inclui o widget padrão do LivePix)

- Cada janela carrega a URL configurada na aba **Janelas**. Não há URL padrão
  embutida: o usuário informa qualquer endereço `http://` ou `https://`. O app
  não oferece catálogo de sites ou temas. A interface do app oferece Português
  (Brasil), English e Español (ou seguir o idioma do sistema); o conteúdo
  carregado de cada site/URL não é traduzido pelo app.
- **A compatibilidade com URLs de outros serviços não é garantida.** Muitas
  páginas de alertas não são feitas para ficar transparentes, ocupar só uma
  janela pequena ou rodar dentro de uma WebView sem login/cookies de terceiros.
  O app tenta deixar o fundo transparente e detectar alertas via DOM
  (best-effort); se a página tiver fundo opaco, barra de rolagem, login ou
  estrutura diferente, o resultado visual pode não ser adequado. Para URLs
  `http://`, o tráfego em texto claro está habilitado; prefira `https://`.
- **A aparência e o comportamento dos alertas reais são definidos pelo site
  carregado.**
  O app não tem API oficial do LivePix; não é possível reestilizar com segurança o
  conteúdo interno do widget (fontes, cores, animações, duração, som). As opções da
  aba **Alertas** valem para:
  - o cartão nativo de **teste/pré-visualização** exibido pelo próprio app;
  - o contêiner do overlay (fundo, borda, opacidade, cantos).
- O controle **Tamanho do alerta** (10%–200%) afeta o cartão inteiro. No
  cartão nativo (teste/prévia) a escala é aplicada de verdade (fontes,
  espaçamentos, cantos e largura). Nos alertas reais, o WebView é medido com
  largura mínima igual à do cartão do widget (600 CSS px), centralizado no
  contêiner e escala o View por cima; assim o cartão não é cortado nas
  laterais em janelas estreitas e o zoom pega inclusive conteúdo em iframe.
  Abaixo de 100% o alerta fica menor e centralizado (margens transparentes);
  acima de 100% pode ficar maior que a janela e ser cortado, pois a janela não
  muda. O texto ampliado é rasterizado pela escala do View (pode ficar
  levemente suave em 200%).
- O controle **Tamanho da mensagem** (10%–200%) afeta o cartão nativo de teste e, nos
  alertas reais, o texto via CSS injetado no template atual do widget
  (`#app p`). Se o LivePix mudar a estrutura do template, essa alteração pode
  deixar de pegar o elemento certo; o cartão nativo continua funcionando.
- O app depende de o LivePix continuar servindo o widget publicamente e sem
  exigir login/cookies de terceiros. Se o LivePix mudar o embed (ex.: exigir
  `Referer`, token ou `X-Frame-Options`), a WebView pode deixar de exibir o widget.
  O app detecta erro de carregamento e tenta reconectar, mas não pode contornar
  bloqueios do servidor.
- Se o widget exigir login ou usar um `Client-ID`/token embutido no seu próprio
  front-end, a WebView pode não receber os alertas. Não foi possível validar isso
  em aparelho neste ambiente.

## 2. Detecção de alertas via DOM (best-effort)

- A fila, o histórico e o botão "Mostrar overlay somente durante alertas" do
  Modo Jogo dependem de um observador de DOM
  (`assets/dom_observer.js`) que procura novos elementos inseridos pelo widget.
  Isso é **best-effort**: se o LivePix mudar o HTML/CSS do widget ou renderizar
  os alertas dentro de um canvas/iframe/shadow DOM, a detecção pode falhar.
- Quando a detecção falha, o widget continua sendo exibido normalmente (o objetivo
  principal), mas a fila/histórico podem não registrar os alertas e a revelação
  automática no Modo Jogo pode não ocorrer. Como mitigação, existe a opção de
  manter a janela visível e o botão manual **Testar alerta**.
- O app **nunca** inventa alertas: o cartão de teste é explicitamente rotulado
  "ALERTA DE TESTE" e só é exibido por ação do usuário.

## 3. Janela flutuante e interação

- No **Modo Jogo**, o modo passivo (`FLAG_NOT_TOUCHABLE`) é tudo-ou-nada no
  Android: quando ativo, a janela inteira ignora toques, inclusive os controles
  de arrastar, redimensionar, recarregar e fechar. Nesse estado os controles são
  ocultados; use o app ou a notificação do serviço para controlar. Fora do Modo
  Jogo a janela é interativa e não usa modo passivo.
- `FLAG_NOT_FOCUSABLE` impede que o overlay roube o foco do jogo, mas também
  significa que campos de texto dentro do widget do LivePix (se existirem) não
  receberão teclado.
- O overlay não consegue detectar o que está por baixo dele: ele não sabe se está
  cobrindo um botão do jogo ou de outro app. O posicionamento seguro do Modo Jogo
  usa regiões genéricas de layout de controles (minimapa/canto superior esquerdo,
  botões de ação/inferior direito, joystick/inferior esquerdo e faixa superior),
  aproximadas e ajustáveis na aba **Jogo**. Elas podem não corresponder ao layout
  do jogo em uso; ative apenas as regiões necessárias e ajuste canto/tamanho
  manualmente.
- Os idiomas cobrem os textos do próprio app. Mensagens geradas pelo site
  carregado na WebView (incluindo o conteúdo do widget) e nomes de janelas
  personalizados não são traduzidos; nomes padrão ("Janela 1"/"Window 1"/"Ventana 1")
  são exibidos no idioma escolhido.
- A detecção de "outros apps em primeiro plano" para ativar/desativar o overlay
  automaticamente **não** foi implementada (evita permissão de acessibilidade/uso
  de apps, conforme o requisito de permissões mínimas). O Modo Jogo é
  ativado/desativado manualmente pelo usuário e não é exclusivo de nenhum jogo.
- Em Android 12+ (incluindo 14), restrições de segundo plano do fabricante
  (Infinix/XOS, Xiaomi/MIUI, Samsung One UI etc.) podem encerrar o serviço ou
  impedir o início no boot mesmo com FGS e isenção de bateria. O app oferece
  atalhos para as telas de bateria e oferece início manual pelo app.

## 4. Captura de tela e Twitch

- **O app transmite para a Twitch por RTMP** (`TwitchStreamService`, RootEncoder).
  A captura é feita pelo próprio Alert Overlay com `MediaProjection`, então o
  overlay entra na transmissão da mesma forma que entra em uma captura de tela.
- **Áudio interno** (`MixAudioSource`/`InternalAudioSource`) exige Android 10+ e
  pode falhar em alguns fabricantes; nesse caso o app usa o microfone e avisa.
- **Stream key:** fica apenas nas preferências privadas do app, não entra no
  backup/exportação e não é enviada para nenhum servidor além da Twitch. Com a
  conta conectada, o app a obtém da API Helix (`/helix/streams/key`) usando o
  `provider_token` da Twitch guardado pelo Supabase Auth e o cabeçalho
  `Client-Id` (`TWITCH_CLIENT_ID` do build); a chave manual continua disponível.
- **Login obrigatório com Supabase Auth (Twitch):** requer internet e o projeto
  Supabase ativo. O plano Free do Supabase pode pausar projetos sem atividade e
  tem cotas; não há garantia de disponibilidade do provedor. O app é cliente
  público e contém apenas URL do projeto, chave `publishable`/`anon` e o Client ID
  da Twitch (públicos); o Client Secret fica somente no painel Supabase e nunca no
  APK/repositório. O app Twitch precisa ser criado pelo desenvolvedor (tipo
  Confidential, 2FA na conta Twitch) com a Callback URL do Supabase; o retorno ao
  app usa o deep link `gg.alertoverlay.app://auth/callback` cadastrado no Supabase.
- **Perfis:** a tabela `profiles` (RLS por `auth.uid()`) guarda a identidade e é
  criada por trigger; as configurações do overlay continuam locais neste estágio,
  sem sincronização entre aparelhos.
- **Token da Twitch (~4 h) e renovação:** o app tenta renovar a sessão no Supabase
  e usa o `provider_token` retornado; porém o Supabase não renova automaticamente o
  token do provedor Twitch no refresh (o refresh token da Twitch não é trocado
  pelo GoTrue). Quando o token da Twitch expira (cerca de 4 h) ou a Helix retorna
  401, a busca automática pede para sair e entrar novamente; a stream key já salva
  continua valendo. O escopo `channel:read:stream_key` precisa ser autorizado no
  login (o app o solicita via `scopes`); se a Twitch negar ou o app for alterado,
  a busca falha e resta a chave manual.
- **Logout:** chama o logout do Supabase (revogação da sessão) e apaga localmente
  sessão, tokens do provedor e a sessão cifrada; a stream key salva nas
  preferências do cartão de transmissão não é apagada pelo logout (pode ser
  removida manualmente do campo).
- **Proteção de tokens no aparelho:** a chave do Keystore v2 exige aparelho
  desbloqueado no Android 9+; se o aparelho estiver bloqueado ou a chave for
  invalidada (troca de PIN/biometria/restauração), a sessão é descartada e é
  preciso entrar novamente. Isso é intencional.
- **Texto claro:** a configuração de rede do Android 9+ bloqueia HTTP para
  Supabase/Twitch; URLs `http://` escolhidas pelo usuário continuam permitidas
  (e continuam sendo um risco se o site de destino não usar HTTPS).
- **Hardening do Supabase no Free:** SSL obrigatório, rede sem CIDRs públicos,
  login apenas Twitch, JWT de 30 min, rotação de refresh e RLS/grants mínimos
  estão ativos. HIBP (senhas vazadas) e limites de sessão por tempo exigem plano
  Pro; por isso não foram ativados. O projeto Free pode pausar por inatividade.
- **Segredos administrativos:** PAT do Supabase, Client Secret da Twitch e
  eventual `service_role` não ficam no APK; devem ser guardados apenas em cofre
  do responsável e rotacionados se vazarem (procedimento em `AUTH_SETUP.md`).
- Apps/jogos com `FLAG_SECURE` ou DRM (ex.: alguns players de vídeo) aparecem
  **pretos** na transmissão; não há como contornar isso por API.
- O diagnóstico (`MediaProjection`) verifica se a janela de sobreposição entra na
  captura de tela **feita pelo próprio Alert Overlay**. Ele **não** mede o que o
  app oficial da Twitch captura. Os dois usam a mesma API do Android em teoria,
  mas o app da Twitch pode:
  - capturar apenas a superfície do jogo/da própria atividade, ignorando overlays;
  - desenhar o overlay fora da região capturada;
  - bloquear captura de overlays por política ou versão.
- O diagnóstico local e a transmissão usam a mesma API (`MediaProjection`), então
  o resultado do diagnóstico é um bom indicativo de que o overlay aparece na live;
  ainda assim, recomenda-se uma transmissão privada de teste (roteiro no README).
- Em Android 14, o `MediaProjection` exige consentimento do usuário a cada sessão
  e um foreground service do tipo `mediaProjection` já iniciado; o app segue esse
  fluxo. Não é possível automatizar o consentimento nem capturar em segundo plano
  sem a notificação visível.
- Alguns fabricantes restringem ou desabilitam `MediaProjection` (política
  corporativa, modo jogo agressivo), fazendo o diagnóstico falhar mesmo com o
  overlay funcionando na tela.
- Conteúdo protegido (`FLAG_SECURE`/DRM) não é capturado; o overlay em si não usa
  `FLAG_SECURE`, mas o jogo poderia usar.

## 4.1. Limitações das funções de doação

- **Cartão nativo para doações reais:** a WebView do widget fica visualmente
  oculta, mas continua carregada e sujeita às mesmas limitações de detecção por
  DOM. O áudio do próprio widget pode continuar tocando; o app não consegue
  silenciar o player interno do site. A opção é por janela e vem desligada.
- **TTS:** depende de um mecanismo de voz instalado no Android e do idioma
  configurado; a leitura usa a mensagem já sanitizada e limitada. O filtro de
  palavras é uma comparação simples de texto (sem inteligência semântica) e a
  mensagem bloqueada aparece como texto fixo no cartão, sem ser lida.
- **Faixas por valor:** o valor chega como texto do widget; a conversão aceita os
  formatos mais comuns (`R$ 10,00`, `US$ 1,234.56`), mas formatos ambíguos podem
  cair na faixa pequena. O tamanho e o som próprios são aplicados ao cartão
  nativo; se o modo nativo estiver desligado, o visual/áudio continuam sendo os
  do widget.
- **Backup:** a importação valida a estrutura e a lista de janelas, mas não é um
  validador semântico completo; URLs inválidas são descartadas. Nenhuma senha ou
  token é exportado (o JSON contém apenas as configurações conhecidas).
- **Atualização obrigatória:** o prazo de aviso usa o relógio do aparelho. Se a
  release não informar SHA-256, o download é recusado por segurança. Depois do
  prazo, o diálogo bloqueante continua obrigatório.

## 5. Compilação e ambiente

- O APK entregue foi compilado com o pipeline manual (`scripts/build-apk.sh`) em
  Termux, pois o ambiente não tinha Android SDK x86_64/Gradle funcional. O wrapper
  do Gradle 8.9 já está incluído no repositório (`gradlew`, `gradlew.bat` e
  `gradle/wrapper/`), mas o caminho `./gradlew assembleDebug` **não** foi
  executado aqui por falta do Android SDK/AGP no Termux. O projeto Gradle está
  configurado (AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, target 34).
- O `d8` do Termux emitiu avisos sobre metadados Kotlin 2.5 do `kotlin-stdlib`
  empacotado (versão do compilador local maior que a suportada pelo d8); são
  avisos de reescrita de metadados, sem impacto no bytecode executável, mas não
  foram validados em aparelho.
- Nenhum teste instrumental, de UI ou em aparelho real foi executado neste
  ambiente (sem adb/root). Veja `RELATORIO_TESTES.md`. Em particular, a troca de
  idioma, as novas funções de doação (cartão nativo, TTS, faixas e backup), a
  atualização com prazo de aviso e a notificação do serviço dependem de validação
  manual. Os testes unitários foram adicionados, mas não executados no Termux por
  falta do Android SDK/AGP; rode `./gradlew test` no Android Studio.
