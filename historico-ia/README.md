# Registo de utilização de inteligência artificial

A interação que iniciou este projeto está em [sessao-codex.md](sessao-codex.md). Este registo abrange apenas a conversa disponível nesta sessão. Cada membro deve acrescentar a exportação integral das suas outras conversas de trabalho, caso existam, antes da entrega.

## Trabalho assistido nesta sessão

- Leitura do enunciado v1.1 e levantamento do contrato HTTP, dos eventos WebSocket e das regras de ambas as rondas.
- Geração do projeto Android, da configuração do Gradle e das interfaces Compose.
- Implementação do ciclo de vida da sala, do circuito com acelerómetro e da recuperação de resultados.
- Preparação de testes unitários de regressão para a lógica do circuito e a descodificação JSON.
- Verificação do protocolo no servidor oficial. O nível Fundamentos inclui verdadeiro/falso e o estado de uma partida em curso pode surgir como `running`. A consulta HTTP final devolveu 500 nas salas verificadas. A app mantém a última classificação recebida durante essa falha.
- Testes adicionais no emulador Android 15 e no Android Lint. Foram corrigidos o formato decimal de `time_s`, a mensagem de sala inexistente quando o WebSocket recebe HTTP 403 e a declaração do domínio de rede. Foram confirmados os resultados de uma partida de Fundamentos e a conclusão de um circuito com inclinação virtual.
