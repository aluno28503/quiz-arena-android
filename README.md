# Quiz Arena · Cliente Android

Cliente nativo em Kotlin e Jetpack Compose para participar em partidas do Quiz Arena do Instituto Politécnico de Tomar.

## Equipa

| Conta GitHub | Nome completo | Número de estudante |
| --- | --- | --- |
| [aluno28503](https://github.com/aluno28503) | Rodrigo Andrade | 28503 |
| [ericcardoso938](https://github.com/ericcardoso938) | Eric Cardoso | 28518 |

## Executar

1. Abrir a pasta do projeto no Android Studio com suporte a AGP 8.9.
2. Selecionar um JDK 17 ou 21 nas definições de Gradle. Instalar o Android SDK 35 e os Build Tools 35.0.0 no SDK Manager.
3. Sincronizar o Gradle e executar o módulo `app`. Usar um equipamento com acelerómetro para experimentar o circuito.
4. Introduzir um nome e o código de uma sala existente. Para abrir uma sala temporária, selecionar um nível público em **Criar sala de teste**. Introduzir o código de criação indicado pelo docente no anexo do enunciado, caso seja exigido. O código é introduzido durante a utilização e fica fora dos ficheiros de configuração.

O Gradle Wrapper inclui a versão 8.11.1. Na linha de comandos, executar `./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. Em Windows, usar `.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`.

## Funcionalidades

- Ecrã de entrada com escolha entre adesão por código de cinco carateres e criação de sala de teste a partir de níveis públicos.
- Lobby com lista atualizada de participantes e arranque da partida reservado a quem criou a sala de teste naquele cliente.
- Rondas de escolha múltipla por identificador de opção, com bloqueio imediato da submissão e correção após o fecho da ronda. A variante verdadeiro/falso do nível público Fundamentos usa o mesmo fluxo.
- Circuito por inclinação com coordenadas normalizadas, ativação ordenada de nós e permanência contínua na área de cada nó e na meta. O progresso é enviado cerca de 12 vezes por segundo. O resultado é submetido uma vez após a meta. Ao acabar o tempo, a app aguarda o servidor, que contabiliza o progresso parcial validado.
- Contador de respostas, classificação intercalar, pódio final e saída com fecho WebSocket 1000.
- Recuperação manual após falha. A app consulta a rota HTTP de resultados de uma sala terminada e mantém visível a última classificação recebida se essa rota falhar. Numa partida ativa, a app volta a ligar e aguarda um novo evento de início de ronda. O protocolo documentado fornece um nome para a adesão e um estado de sala, sem credenciais de retoma ou dados completos da ronda em curso.
- Interface vertical em português de Portugal. Os textos recebidos da API são apresentados como texto simples.

## Arquitetura

| Componente | Responsabilidade |
| --- | --- |
| `ArenaApi` e `Protocol` | OkHttp para HTTP e WebSocket, envelope `t` / `d` e modelos Kotlin. Os pedidos bloqueantes usam `Dispatchers.IO`. A receção WebSocket usa `callbackFlow` e a desserialização aceita campos adicionais. |
| `ArenaViewModel` | Estado da sessão e fases de jogo em `StateFlow`, relógio monotónico a partir da receção de `round_start`, filtragem de eventos de rondas anteriores e contadores e pontuações recebidos do servidor. |
| `CircuitRun` e `CircuitBoard` | Modelo de movimento, permanência e sequência, aquisição do acelerómetro enquanto o ecrã está ativo e desenho em Canvas. A rede recebe a posição normalizada e o progresso, mantendo as leituras do sensor no dispositivo. |
| `MainActivity` e `Screens` | Navegação por estado e composição da interface. |

## Compatibilidade e permissões

- **minSdk 24 (Android 7.0)**. É a primeira versão que aplica a configuração de segurança de rede por domínio usada pela app. O circuito requer um acelerómetro. Num dispositivo sem sensor, é apresentada uma mensagem e os outros modos continuam disponíveis.
- **compileSdk e targetSdk 35 (Android 15)**.
- **`android.permission.INTERNET`**. Permissão normal declarada pela app, necessária para listar níveis, gerir salas e trocar eventos de jogo. O acelerómetro usa a taxa normal de eventos, sem permissão adicional.
- **`pt.ipt.quizarena.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`**. Permissão de assinatura adicionada pelo AndroidX ao Manifest combinado para proteger recetores internos. O mesmo Manifest exige `android.permission.DUMP` a quem tenta aceder ao recetor do ProfileInstaller. A app não pede a permissão `DUMP`.
- A configuração de rede permite HTTP/WS em claro para `quiz-arena.pmonteiro.ovh`, conforme o enunciado. Usar uma alcunha de jogo e o código de criação fornecido para esse fim.

## Validação e pendências da entrega

Os nove testes unitários abrangem a sequência do circuito, a permanência interrompida, os limites da arena e os formatos JSON do servidor. O APK foi compilado e verificado, e o Android Lint ficou sem erros.

No emulador Android 15, uma partida de Fundamentos percorreu a criação de sala, o lobby, três respostas e a classificação final de 30 pontos. Foram validados o tratamento de uma sala inexistente, o regresso ao ecrã inicial e a conclusão de um circuito com inclinação virtual, com 200 pontos confirmados e apresentados na app. Em testes separados do protocolo no servidor oficial, foram confirmados o crédito parcial por tempo esgotado e a transição para escolha múltipla. A rota HTTP de resultados devolveu HTTP 500 nas salas verificadas. A aplicação apresenta a última classificação que recebeu quando a recuperação por HTTP falha.

O teste de inclinação em equipamento físico está por realizar. Para o teste de aceitação, iniciar uma sala com um nível misto e entrar com um segundo jogador. Completar uma ronda de cada tipo, confirmar o fecho de um circuito incompleto por tempo e comparar as classificações com as do servidor. Repetir com uma quebra de ligação perto do final e usar **Tentar recuperar a sessão**.

A equipa precisa de juntar ao registo de IA as restantes interações de ambos os membros, caso existam, publicar os ficheiros no repositório partilhado e submeter o respetivo link.

## Compilação automática e instalação para testes

1. Abrir [GitHub Actions — Android CI](https://github.com/aluno28503/quiz-arena-android/actions/workflows/android.yml). O workflow executa a compilação, os testes unitários e o lint em cada alteração da branch main.
2. Escolher uma execução concluída com sucesso e o artefacto `quiz-arena-debug`. Se o teste estiver em curso ou tiver falhado, consultar primeiro os logs.
3. Descompactar o artefacto e instalar o APK de debug num dispositivo Android de teste. Os relatórios estão no artefacto `android-validation-reports`, quando disponíveis. Os artefactos têm retenção de sete dias.
4. Executar os casos do [plano de aceitação](docs/aceitacao.md) e registar os resultados reais. Consultar o [plano de colaboração](docs/colaboracao.md) para dividir a validação e o [registo de IA](historico-ia/README.md) para a entrega.

Uma execução automatizada com sucesso não substitui a validação de dois jogadores, do acelerómetro físico nem da ligação ao servidor.
