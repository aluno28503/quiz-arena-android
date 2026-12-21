# Registo de utilização de inteligência artificial

A interação que iniciou este projeto está em [sessao-codex.md](sessao-codex.md). Este registo abrange apenas a conversa disponível nesta sessão. Cada membro deve acrescentar a exportação integral das suas outras conversas de trabalho, caso existam, antes da entrega.

## Trabalho assistido nesta sessão

- Leitura do enunciado v1.1 e levantamento do contrato HTTP, dos eventos WebSocket e das regras de ambas as rondas.
- Geração do projeto Android, da configuração do Gradle e das interfaces Compose.
- Implementação do ciclo de vida da sala, do circuito com acelerómetro e da recuperação de resultados.
- Preparação de testes unitários de regressão para a lógica do circuito e a descodificação JSON.
- Verificação do protocolo no servidor oficial. O nível Fundamentos inclui verdadeiro/falso e o estado de uma partida em curso pode surgir como `running`. A consulta HTTP final devolveu 500 nas salas verificadas. A app mantém a última classificação recebida durante essa falha.
- Testes adicionais no emulador Android 15 e no Android Lint. Foram corrigidos o formato decimal de `time_s`, a mensagem de sala inexistente quando o WebSocket recebe HTTP 403 e a declaração do domínio de rede. Foram confirmados os resultados de uma partida de Fundamentos e a conclusão de um circuito com inclinação virtual.

## Sessão ChatGPT de 21 de dezembro de 2026

- A pedido do Rodrigo, foram verificadas as permissões GitHub, a presença do Eric como colaborador e a visibilidade do repositório, que foi tornado público mediante confirmação.
- O ChatGPT preparou e publicou um [plano de aceitação](../docs/aceitacao.md) e um [plano de tarefas da equipa](../docs/colaboracao.md). Os dois documentos descrevem trabalho futuro, não resultados obtidos nem autoria histórica.
- Foi revisto o código Kotlin e a configuração de compilação. O ambiente local não dispunha do Android SDK; foi criado o workflow [Android CI](../.github/workflows/android.yml) para compilar o APK, executar testes unitários e lint e guardar artefactos. A primeira execução falhou por falta de sdkmanager; foi adicionada uma etapa de configuração do SDK e lançada nova execução. Os resultados podem ser acompanhados em [Actions](https://github.com/aluno28503/quiz-arena-android/actions).
- Os testes de aceitação em dispositivos físicos e a validação de dois jogadores na mesma sala continuam por realizar. Não foram efetuados commits usando a identidade do Eric.

Esta secção é um resumo factual da assistência prestada, não uma exportação integral da conversa. As restantes interações de cada membro devem ser acrescentadas pelos próprios.
