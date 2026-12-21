# Registo de utilização de inteligência artificial

Projeto desenvolvido no âmbito da equipa Rodrigo Andrade e Eric Cardoso. A interação inicial está registada em [sessao-codex.md](sessao-codex.md).

## Desenvolvimento do projeto com apoio de IA

- Leitura do enunciado v1.1 e levantamento do contrato HTTP, dos eventos WebSocket e das regras de ambas as rondas.
- Geração do projeto Android, da configuração do Gradle e das interfaces Compose.
- Implementação do ciclo de vida da sala, do circuito com acelerómetro e da recuperação de resultados.
- Preparação de testes unitários de regressão para a lógica do circuito e a descodificação JSON.
- Verificação do protocolo no servidor oficial. O nível Fundamentos inclui verdadeiro/falso e o estado de uma partida em curso pode surgir como `running`. A consulta HTTP final devolveu 500 nas salas verificadas. A app mantém a última classificação recebida durante essa falha.
- Testes adicionais no emulador Android 15 e no Android Lint. Foram corrigidos o formato decimal de `time_s`, a mensagem de sala inexistente quando o WebSocket recebe HTTP 403 e a declaração do domínio de rede. Foram confirmados os resultados de uma partida de Fundamentos e a conclusão de um circuito com inclinação virtual.

## Organização e validação final — 21 de dezembro de 2026

Nesta fase, recorremos ao ChatGPT para apoiar a organização do repositório, preparar a documentação de testes e configurar a compilação automática.

- Organizámos o [plano de testes](../docs/aceitacao.md) e o [plano de colaboração](../docs/colaboracao.md) da equipa.
- A validação automática através do [GitHub Actions](https://github.com/aluno28503/quiz-arena-android/actions/runs/50827637304) terminou com sucesso: compilação do APK, testes unitários e Android Lint.
- O Rodrigo confirmou os testes no telemóvel, incluindo a entrada e participação numa partida, o circuito com acelerómetro, o jogo com dois jogadores e a recuperação de ligação.
- O Eric disponibilizou o APK no repositório.

O código da aplicação foi mantido nesta fase; as alterações concentraram-se na documentação e na automatização da validação.
