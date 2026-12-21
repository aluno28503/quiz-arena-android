# Plano de testes de aceitação

Registar os resultados reais de cada teste com a data, modelo do dispositivo, versão Android e commit testado. Estes casos estão por executar.

## Preparação

- [ ] Instalar a mesma versão do APK em dois dispositivos.
- [ ] Confirmar ligação ao servidor e disponibilidade de acelerómetro.
- [ ] Executar `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.

## Casos a executar

| Caso | Passos | Resultado esperado |
| --- | --- | --- |
| A1 | Criar sala e entrar com segundo jogador. | Ambos no lobby; só o criador pode iniciar. |
| A2 | Completar uma ronda de escolha múltipla. | Submissão bloqueada após resposta e classificação coerente com o servidor. |
| A3 | Completar circuito com inclinação física. | Nós ativados em ordem e meta submetida uma vez. |
| A4 | Deixar terminar o tempo com circuito incompleto. | Pontuação parcial validada pelo servidor. |
| A5 | Interromper a ligação perto do final e tentar recuperar. | Última classificação disponível ou mensagem apropriada. |
| A6 | Sair e entrar noutra sala. | Sessão anterior encerrada corretamente. |

## Registo

Preencher após executar cada caso; não incluir credenciais ou códigos privados.

| Caso | Data | Dispositivo e Android | Commit | Resultado | Observações |
| --- | --- | --- | --- | --- | --- |
| A1–A6 | — | — | — | Por executar | — |
