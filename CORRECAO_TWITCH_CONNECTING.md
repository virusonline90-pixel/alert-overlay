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
