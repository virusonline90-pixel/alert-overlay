# Contribuindo com o Alert Overlay

Obrigado pelo interesse! Este projeto é aberto a correções, melhorias de
compatibilidade com serviços de alertas, tradução, documentação e refatorações.

## Como contribuir

1. Abra uma **issue** descrevendo o bug, a melhoria ou a URL/serviço que deseja
   suportar (sem incluir dados pessoais, tokens ou URLs privadas com chaves).
2. Faça um **fork** e crie uma branch a partir de `main`:
   ```bash
   git checkout -b feat/minha-melhoria
   ```
3. Mantenha o escopo pequeno e um assunto por PR.
4. Compile e teste antes de abrir o PR:
   - Android Studio: `./gradlew assembleDebug` (ou `gradlew.bat assembleDebug`)
   - Termux/sem SDK x86_64: `./scripts/build-apk.sh` (veja o README)
5. Abra o **pull request** explicando o que mudou, como testou e em qual
   aparelho/Android. Anexe capturas ou logs se ajudar (sem dados pessoais).

## Diretrizes de código

- Kotlin + Views + Material 3, MVVM (`MainViewModel`), DataStore e Coroutines.
- Não introduza root, ADB, acessibilidade, coleta de dados, analytics ou
  rastreamento.
- Nunca forje alertas: alertas de teste devem continuar claramente marcados.
- Respeite a privacidade: não commite chaves, keystores, APKs, capturas de tela
  pessoais ou URLs privadas de terceiros.
- Siga o estilo do código existente e mantenha as limitações documentadas em
  `LIMITACOES.md` atualizadas quando necessário.
- Ao alterar a UI, prefira textos em português do Brasil e mantenha o tema
  escuro roxo/azul.

## Reportando bugs

Inclua:
- versão do app (visível em **Sistema**);
- modelo do aparelho, versão do Android e fabricante;
- URL/serviço usado (se for público) e passos para reproduzir;
- comportamento esperado × observado;
- se possível, o relatório de **Sistema → Testar captura** (sem dados pessoais).

## Licença

Ao contribuir, você concorda que sua contribuição será licenciada sob a
licença MIT deste repositório.
