# Configuração do login Twitch (Alert Overlay)

A autenticação usa Supabase Auth com o provedor Twitch. O APK é um cliente público: contém apenas a URL do projeto e a chave `anon`/publishable do Supabase. **Nunca coloque o Twitch Client Secret ou a chave `service_role` no APK, no Git ou em `gradle.properties` versionado.**

## 1. Criar o projeto Supabase

1. Crie um projeto em https://supabase.com/dashboard (o plano Free é suficiente para começar).
2. Copie a Project URL e a chave `anon`/publishable em Project Settings → API.
3. Em Authentication → URL Configuration, adicione `gg.alertoverlay.app://auth/callback` à lista de Redirect URLs.
4. Em Authentication → Sign In / Providers → Twitch, habilite o provedor e copie a Callback URL mostrada pelo Supabase. Ela será semelhante a `https://<project-ref>.supabase.co/auth/v1/callback`.

## 2. Registrar o aplicativo na Twitch

1. Abra https://dev.twitch.tv/console/apps e registre o Alert Overlay.
2. Em OAuth Redirect URLs, cadastre **a Callback URL do Supabase**, não o deep link Android.
3. Copie o Client ID e gere um Client Secret.
4. Cole Client ID e Client Secret somente nos campos do provedor Twitch dentro do painel Supabase e salve.
5. O provedor precisa do escopo `channel:read:stream_key` para o app obter a stream key automaticamente pela API Helix. No campo de escopos do provedor Twitch (quando disponível no painel), inclua `channel:read:stream_key` além do escopo básico de e-mail. O app também envia `scopes=channel:read:stream_key` na URL de autorização. Sem esse escopo o login funciona, mas a busca automática da chave falha e a chave manual continua disponível.
6. Use um app Twitch do tipo **Confidential** (o Supabase é o cliente confidencial e guarda o Client Secret no servidor).

## 3. Configurar o build Android

Adicione as propriedades ao arquivo `~/.gradle/gradle.properties` do computador de build (ou use variáveis de ambiente no CI):

```properties
SUPABASE_URL=https://SEU-PROJETO.supabase.co
SUPABASE_ANON_KEY=SUA_CHAVE_ANON_OU_PUBLISHABLE
TWITCH_CLIENT_ID=CLIENT_ID_DO_APP_TWITCH
```

Também é possível fornecer `SUPABASE_URL`, `SUPABASE_ANON_KEY` e `TWITCH_CLIENT_ID` como variáveis de ambiente. Não comite credenciais locais. O `TWITCH_CLIENT_ID` é público (vai embutido no APK como `BuildConfig.TWITCH_CLIENT_ID`) e é exigido pelo cabeçalho `Client-Id` da API Helix; o Client Secret fica somente no painel Supabase. No Termux, o `scripts/build-apk.sh` lê as três propriedades de `~/.gradle/gradle.properties` ou do ambiente ao gerar o `BuildConfig.java`.

Compile normalmente (Android Studio/Gradle):

```bash
./gradlew :app:assembleDebug
```

No Termux (build manual):

```bash
./scripts/build-apk.sh
```

Sem essas duas propriedades, o APK abre uma tela informando que falta configurar o backend, em vez de permitir uma autenticação falsa.

## 4. Criar a tabela de perfis

No Supabase SQL Editor, execute o conteúdo de `supabase/migrations/001_profiles.sql`. O trigger cria/atualiza o perfil quando Supabase Auth cria ou atualiza o usuário. As políticas RLS restringem cada perfil ao próprio `auth.uid()`.

## 5. Fluxo de autenticação

- O APK gera um PKCE verifier e envia somente o challenge ao endpoint de autorização Supabase.
- O usuário autentica e autoriza na página oficial da Twitch.
- A Twitch retorna ao callback do Supabase; o Supabase redireciona para `gg.alertoverlay.app://auth/callback` com um código de uso único.
- O APK troca o código pelo token Supabase usando o verifier PKCE.
- O APK valida a sessão no endpoint `/auth/v1/user` e guarda access/refresh tokens e os tokens do provedor Twitch (`provider_token`/`provider_refresh_token`) cifrados com AES-GCM e chave Android Keystore, fora do backup/exportação.
- Na próxima abertura, tenta restaurar/renovar a sessão. A tela principal só é aberta após validação.
- **Stream key automática:** o app usa o `provider_token` da Twitch para chamar `GET https://api.twitch.tv/helix/users` e `GET https://api.twitch.tv/helix/streams/key?broadcaster_id=...` com `Client-Id: TWITCH_CLIENT_ID`. A chave é preenchida no cartão de transmissão (e buscada antes de iniciar a transmissão se o campo estiver vazio). Quando o token da Twitch expira (~4 h) ou a Helix retorna 401, o app renova a sessão no Supabase para obter novos tokens do provedor; se não for possível, pede para sair e entrar novamente. O botão **Obter stream key da conta** repete a busca manualmente.
- A stream key obtida continua sendo salva apenas nas preferências locais (e pode ser apagada no desvincular/logout). A entrada manual da chave permanece como alternativa.

## 6. Limites e próximos passos

- O login autentica qualquer conta Twitch; não é um sistema de assinatura/licença.
- A tabela `profiles` guarda identidade e perfil. As configurações atuais do overlay continuam locais neste estágio; sincronização entre aparelhos exige migrar essas configurações para tabelas próprias com RLS.
- A tela de logout chama o endpoint `POST /auth/v1/logout` do Supabase (revogação da sessão) e limpa a sessão local (incluindo tokens do provedor).
- O plano gratuito do Supabase pode pausar projetos sem atividade e tem limites de uso; monitore o painel antes de divulgar o APK amplamente.
- A configuração no painel Twitch/Supabase é obrigatória. Este repositório não contém credenciais nem um projeto Supabase criado em nome do desenvolvedor.

## 7. Segurança e gestão de chaves

### Onde cada chave deve ficar
- **No APK/repositório (público, pode ser embutido):** `SUPABASE_URL`, chave
  `publishable`/`anon` e `TWITCH_CLIENT_ID`. Esses valores não dão privilégios
  administrativos; a segurança real vem das políticas RLS e dos escopos.
- **Somente no painel Supabase:** Twitch **Client Secret** e chaves `service_role`/
  `secret` (se usadas em backend/Edge Functions). Nunca coloque esses valores no
  APK, em `BuildConfig`, no Git ou em `gradle.properties` versionado.
- **Somente em cofre/gerenciador de segredos do responsável:** Personal Access
  Token (PAT) do Supabase, senha do banco e tokens do GitHub. O PAT e a senha do
  banco não são usados pelo app em tempo de execução.
- **No aparelho:** sessão e tokens ficam cifrados com AES-GCM usando uma chave do
  Android Keystore (alias `alert_overlay_auth_v2`, não exportável; no Android 9+
  exige aparelho desbloqueado) e fora do backup/exportação (`allowBackup=false`).
  A stream key fica nas preferências privadas do cartão de transmissão e também
  não entra no backup/exportação. O app não registra tokens em log.

### Rotação em caso de vazamento
- **PAT do Supabase vazou:** revogue imediatamente em Supabase Dashboard → Account
  → Access Tokens (ou na API de tokens) e crie outro se necessário. Depois audite
  logs de Auth/API e a lista de projetos.
- **Client Secret da Twitch vazou:** gere um novo segredo no Twitch Developer
  Console e atualize o campo do provedor Twitch no painel Supabase; o Client ID
  continua o mesmo.
- **`service_role`/`secret` do Supabase vazou:** rotacione as chaves de API do
  projeto e revise logs; nunca as exponha no cliente.
- **Senha do banco vazou:** altere em Project Settings → Database → Reset database
  password. O app não usa conexão direta ao Postgres.
- **Chave `publishable`/`anon`:** é pública por design; se quiser, rotacione-a em
  Project Settings → API Keys. Rotacionar não substitui RLS/allowlist corretas.

### Endurecimento já aplicado neste projeto
- **Auth:** somente provedor Twitch habilitado (e-mail/senha, telefone e anônimo
  desativados); JWT com validade de 1800 s; rotação de refresh token ativada
  (intervalo de reuso 10 s); vínculo manual de identidades e troca de senha sem
  reautenticação desativados; URL de redirect exata
  `gg.alertoverlay.app://auth/callback`; escopo mínimo necessário
  (`user:read:email` padrão + `channel:read:stream_key`).
- **Proteção HIBP e limites de sessão (timebox/inatividade):** recursos do plano
  Pro do Supabase; não foram ativados no Free. Com o provedor de e-mail/senha
  desativado não há senha local para vazar. Se fizer upgrade, ative
  `password_hibp_enabled` e `sessions_timebox`/`sessions_inactivity_timeout`.
- **Banco:** SSL obrigatório (`ssl_enforcement` ativo); restrições de rede sem
  CIDRs públicos (apenas HTTPS REST/Auth, sem porta 5432 exposta); tabela
  `public.profiles` com RLS habilitada e políticas apenas para o próprio
  `auth.uid()`; `anon` sem grants; `authenticated` só com SELECT/INSERT/UPDATE;
  função do trigger `security definer` com `search_path = ''` e EXECUTE revogado
  de `public`/`anon`/`authenticated`.
- **Contas dos administradores:** ative 2FA (app autenticador) na conta Supabase
  e na conta Twitch; guarde códigos de recuperação fora do aparelho de build.
- **App:** `network_security_config.xml` bloqueia texto claro para
  `*.supabase.co` e `*.twitch.tv`; Keystore v2 com desbloqueio exigido no Android
  9+; logout chama `/auth/v1/logout` e apaga sessão/tokens locais.
