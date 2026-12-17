# Relatório de testes — Alert Overlay

Data do ciclo de build: 2026-12-16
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
| Inspeção do manifesto | `aapt2 dump badging`, `aapt2 dump permissions` e `aapt2 dump xmltree` | OK — pacote `gg.alertoverlay.app`, versionCode 2 / 2.0.0, minSdk 26, targetSdk 34, permissões esperadas, label \"Alert Overlay\", `usesCleartextTraffic=true` |
| Inspeção do conteúdo | `unzip -l` | OK — `AndroidManifest.xml`, `resources.arsc`, `classes.dex`, `assets/dom_observer.js`, `res/raw/alert_preview.wav`, layouts/drawables presentes |
| Verificação de recursos referenciados | build falha se algum `@layout/@id/@string/@drawable` não existir | OK (link concluído) |

APK final (build 9, após limpeza/renomeação interna): `AlertOverlay-debug.apk`,
7.031.162 bytes (6,7 MiB), 7 arquivos `classes*.dex`, SHA-256
`7e357a78c72a83253222557d913d9188eb246f516613dfbfd334dde8aebdc9ce`
(cópia em `/storage/emulated/0/Download/AlertOverlay-debug.apk`). Verificado:
`aapt2 dump badging` (pacote `gg.alertoverlay.app`, versionCode 2, versionName
2.0.0), `aapt2 dump xmltree` (`usesCleartextTraffic=true`, application
`.AlertOverlayApp`, texts atualizados de Gaming), `apksigner verify` (v2 e v3 =
true), asset `dom_observer.js` atualizado com a checagem de host `livepix.gg` e
moedas adicionais. Classes internas renomeadas para AlertOverlayApp /
WidgetWebView / WidgetWebClient; código morto e recursos não usados removidos.
(Build 8: `LivePixOverlay-debug.apk`, 7.014.780 bytes, SHA-256
`5520bc4d4f873fcc3c6db092f41da79be0b5e37a68b7efb3cfc0fe58a27266c4`;
Build 7: SHA-256
`08d133e3d6f3c14953782dc7631a4abe3273164b5e00a2968c26fe54cc4774de`.)

**Build 9 (universal, múltiplas janelas, URL própria):** o app passou a se
chamar **Alert Overlay**, com pacote novo `gg.alertoverlay.app` (versão 2.0.0,
versionCode 2), APK `AlertOverlay-debug.apk`. Até 3 janelas simultâneas, cada uma
com URL (http/https), configuração de janela e estilo de alerta próprios; aba
Janelas ganhou chips de seleção, adicionar/remover janela e campo de URL com
“Aplicar URL e recarregar”; aba Alertas edita a janela selecionada; teste de
alerta vai para a janela selecionada; notificação e Início mostram estado
consolidado. `usesCleartextTraffic=true` para permitir URLs http:// escolhidas
pelo usuário; `dom_observer.js` foi adaptado para outras moedas e só aplica o
padding específico do `#app` no host `livepix.gg`. Validação em aparelho
(pendente pelo usuário): adicionar 2–3 janelas, trocar URL, testar alerta em
cada janela, fechar janela individualmente, conferir notificação e Gaming Mode.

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
- se toques atravessam o overlay passivo para o MLBB (`FLAG_NOT_TOUCHABLE`);
- arrastar/redimensionar/minimizar/restaurar a janela na tela do aparelho;
- posicionamento seguro do Gaming Mode sobre o HUD real do MLBB;
- fluxo de consentimento do `MediaProjection` e resultado do diagnóstico de
  captura;
- se o overlay aparece na transmissão do app oficial da Twitch;
- início automático no boot, notificação e comportamento do FGS sob as
  restrições de bateria da Infinix/XOS;
- compilação via Gradle/AGP (`./gradlew assembleDebug`) e wrapper do Gradle, que
  não pôde ser gerado neste ambiente.

## 3. Roteiro de validação manual (recomendado ao instalar)

1. Instalar o APK, abrir o app, conceder sobreposição e notificações em
   **Sistema**.
2. **Início → Ativar overlay**: a notificação persistente deve aparecer e a janela
   deve carregar o widget do LivePix (ou exibir mensagem de erro + contagem para
   reconexão).
3. **Início → Testar alerta**: deve surgir o cartão \"ALERTA DE TESTE\" com o estilo
   configurado e som curto; confirmar que o widget real continua aparecendo.
4. **Janelas**: alterar tamanho, escala, opacidade, cantos, borda; arrastar,
   redimensionar, bloquear posição, minimizar/restaurar, ocultar/mostrar, fechar;
   fechar e reabrir o app para conferir que posição/tamanho foram persistidos.
5. **Alertas**: ativar modo passivo e confirmar que toques em cima do overlay vão
   para o app de baixo; testar fila/histórico/limpar.
6. **Gaming**: ativar Gaming Mode, escolher canto/áreas proibidas, confirmar que a
   janela só aparece com alerta (ou fica visível conforme opção) e que o perfil
   Gaming é salvo separado do Normal.
7. **Sistema → Testar captura do sistema**: aceitar o diálogo do Android; conferir
   o veredito e o relatório em `filesDir/captures/`.
8. **Twitch**: transmissão de teste privada pelo app oficial com o overlay sobre o
   MLBB; verificar em outro dispositivo se o widget/cartão de teste aparece. Se
   não aparecer, seguir as alternativas descritas no README (OBS etc.).

## 4. Riscos conhecidos que só o teste em aparelho pode confirmar

- O widget do LivePix pode não renderizar dentro de WebView ou pode não emitir os
  alertas detectáveis pelo observador de DOM.
- A Twitch pode não incluir a janela de sobreposição na captura.
- Restrições do fabricante podem encerrar o serviço em segundo plano.
- O `d8` local avisou sobre metadados Kotlin 2.5 no `kotlin-stdlib`; não houve
  crash observável (não houve execução), mas recomenda-se compilar pelo Android
  Studio com Kotlin 2.0.21 para eliminar o aviso.
