# Transmitir a tela para a Twitch — passo a passo (versão 2.7.0)

## 1. Instalar a versão nova
1. No Termux, na pasta do projeto: `bash scripts/build-apk.sh`
2. Instale o `AlertOverlay-debug.apk` gerado (por cima da versão antiga).
3. Abra o app → aba **Sistema** → role até o fim e confira: **Alert Overlay 2.7.0** e **NSC ok**.

## 2. Pegar a stream key
1. No navegador, abra `dashboard.twitch.tv/settings/stream`.
2. Copie a **Chave de transmissão principal**. Trate como senha: não mostre em live nem em print.
   (Se o app estiver logado na Twitch, o botão **Obter stream key da conta** faz isso por você.)

## 3. Configurar no app (aba Sistema → Transmissão para a Twitch)
| Campo | Valor recomendado para começar |
|---|---|
| Stream key | cole a chave |
| Qualidade | **720p** |
| Taxa de quadros | **30 fps** (60 fps só se o aparelho aguentar) |
| Áudio | **Áudio interno** (som do jogo) ou **Misto** (jogo + microfone) |
| Qualidade do áudio | **128 kbps** |
| Contagem regressiva | 3 s |
| Manter a tela ligada | ligado |

## 4. Teste privado (recomendado na primeira vez)
Ao final da chave, acrescente `?bandwidthtest=true` (exemplo: `live_123_abc?bandwidthtest=true`).
Segundo a documentação da Twitch, isso envia o vídeo sem exibi-lo aos espectadores. Quando
estiver tudo certo, **apague** o sufixo para entrar ao vivo de verdade.

## 5. Iniciar
1. Toque em **Iniciar transmissão**.
2. Aceite as permissões: microfone, notificações e **"Iniciar agora"** na captura de tela.
3. O status passa por: *Testando conexão com a Twitch…* → *Conectando à Twitch (RTMPS)…* → **Ao vivo**.
4. Confira em `dashboard.twitch.tv` → **Stream Manager** (a prévia deve aparecer em poucos segundos).

## 6. Parar
Botão **Parar** do app ou da notificação "Transmissão para a Twitch".

## 7. Dicas para não cair
- Use Wi-Fi (de preferência 5 GHz) e deixe o carregador ligado.
- Configurações do Android → Apps → Alert Overlay → Bateria → **Sem restrições**.
- Desative VPN e DNS privado se aparecer erro de conexão.
- Data e hora do aparelho em **automático** (certificado TLS depende disso).

## 8. Se der erro
| Mensagem | O que fazer |
|---|---|
| *Sem conexão com os servidores da Twitch: … DNS failed* | Rede sem internet/DNS. Troque de Wi-Fi/dados, desligue VPN e DNS privado. |
| *… port blocked/timeout* | A rede bloqueia 443/1935 (rede de escola/empresa). Use dados móveis. |
| *… TLS failed* | Data/hora errada ou rede interceptando HTTPS. Corrija a hora e troque de rede. |
| *Falha na conexão segura (RTMPS) com a Twitch: …* | Rede instável no meio do handshake. Tente de novo; se repetir, mande o texto completo. |
| *Chave da Twitch inválida ou não autorizada* | Chave errada/antiga. Copie de novo (sem espaços) ou gere outra no painel. |
| *Tempo esgotado ao conectar à Twitch (30 s)* | Internet lenta ou instável. Teste com 480p e 30 fps. |
| *Não foi possível preparar o encoder* | O aparelho não aguenta a qualidade. Use 720p/30 fps ou 480p. |
| *A conexão com a Twitch caiu durante a transmissão* | Internet oscilou. Inicie de novo (o Android exige nova autorização de captura). |

Para investigar a fundo, use o Logcat filtrando por `TwitchStreamService` e `RtmpsTunnel`
(a stream key nunca aparece nos logs).
