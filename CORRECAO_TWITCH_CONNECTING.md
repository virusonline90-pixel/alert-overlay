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
