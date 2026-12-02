# Testes e demonstração ao vivo

## Correspondência com o documento entregue

A execução padrão usa a suíte `entrega`, com os mesmos IDs, cenários e verificações dos scripts que acompanharam `Equipe_H_Relatorio.pdf`. O arquivo [CASOS_ENTREGA.json](CASOS_ENTREGA.json) identifica cada classe e método do pacote entregue. Ao final de cada módulo, o executor confere os nomes dos métodos nos XMLs JUnit contra essa lista; casos ausentes, extras ou repetidos interrompem a conferência.

| Tipo/módulo | Métodos distintos da entrega |
|---|---:|
| Unitário da API | 70 |
| Unitário Kotlin JVM | 27 |
| Integração da API | 69 |
| Integração HTTP Android JVM | 19 |
| E2E | 42 |
| Total | 227 |

O relatório entregue registra **227 aprovações em 228 execuções**: são 227 métodos distintos, com uma falha E2E e seu reteste. Uma nova execução gera seus próprios resultados, tempos e cobertura; não precisa reproduzir a falha antiga e não deve reutilizar seus números. O documento e seus resultados históricos permanecem preservados.

Na revisão de 30/11, foram acrescentados seis testes: EX039–EX042 e EXI047–EXI048. Eles ficam fora da suíte padrão da apresentação. Para executá-los junto dos demais, use explicitamente `--suite revisao`, inclusive ao abrir seus relatórios. A revisão também passou a autenticar o proprietário na preparação de CT019, EX008 e EX012; as ações testadas e as asserções originais foram mantidas. Os demais ajustes nos testes originais foram comentários, formatação e imports necessários.

```powershell
# Mesmos testes do documento (também é o comportamento padrão)
.\executar.cmd testes --tipo unitarios --suite entrega --offline
.\executar.cmd testes --tipo integracao --suite entrega --offline
.\executar.cmd testes --tipo e2e --suite entrega --offline

# Opcional: incluir as seis regressões posteriores, em ciclo separado
.\executar.cmd testes --tipo todos --suite revisao --offline
.\executar.cmd relatorios --suite revisao --abrir
```

## Preparação

No ajuste de 02/12, as massas de cadastro empresarial receberam o novo campo obrigatório CNPJ e o helper de login E2E passou a selecionar explicitamente Cliente ou Empresa. Os IDs e as verificações dos casos foram preservados. A conferência funcional desse ajuste não substitui nem atualiza os resultados históricos da entrega.

Antes do dia da apresentação, execute `executar.cmd verificar` e `executar.cmd preparar`, instale o APK `demo` e rode as suítes com a internet disponível. Assim o Maven, o Gradle e o SDK já estarão preparados. Mantenha os comandos visíveis no terminal para o professor acompanhar a execução real.

## O que cada tipo verifica

Cada ciclo E2E cria um banco exclusivo `elite_e2e_ciclo_*`, sem apagar os anteriores. Isso reproduz a inicialização dos dados incluída na medição da Etapa 4. A cobertura da API considera inicialização, fixtures e jornadas Android; o banco de demonstração permanece separado.

O helper de cliques aguarda a janela ativa, o controle habilitado, a posição estável e o teclado fechado. Essa sincronização não altera os casos nem suas asserções de resultado. Quando houver falha, preserve o ciclo inicial e identifique separadamente o reteste.

| Tipo | Execução | Dependências reais | Dependências controladas |
|---|---|---|---|
| Unitário da API | JUnit 5 | Serviços, regras e conversores | Repositórios/autenticação via Mockito |
| Unitário Kotlin | JUnit 4 na JVM | Modelos, JSON, sessão e regras locais | Context e SharedPreferences |
| Integração da API | Spring Boot e JUnit 5 | HTTP, segurança, JPA e PostgreSQL | Somente os dados iniciais da fixture |
| Integração HTTP Android | JUnit 4 e MockWebServer | Retrofit, OkHttp e Gson | Servidor HTTP e contexto Android |
| Ponta a ponta | Espresso no emulador | APK, API e PostgreSQL | Fixtures e falhas de rede injetadas pelo proxy |

## Sequência sugerida para apresentar

1. Mostre o fluxo de um agendamento e diga quais camadas participam: tela, Retrofit, controlador, serviço e repositório.
2. Abra `AgendamentoService.java` e explique a transação, a checagem do proprietário e o bloqueio da empresa ao criar uma reserva.
3. Execute os unitários e abra um caso da matriz em `PlanoEquipeHTest`. Mostre a preparação dos objetos, a ação e a asserção.
4. Execute a integração e mostre que a requisição chega ao Spring Boot e altera ou preserva os registros no PostgreSQL.
5. Execute três jornadas de amostra no emulador: reserva, conclusão e avaliação. Diga claramente que é uma amostra da suíte completa.
6. Abra JUnit e JaCoCo do mesmo ciclo. Mostre aprovações, falhas, tempo individual e o denominador da cobertura.

## Comandos

```powershell
.\executar.cmd testes --tipo unitarios
.\executar.cmd testes --tipo integracao
.\executar.cmd testes --tipo e2e --amostra
.\executar.cmd relatorios
.\executar.cmd relatorios --tipo unitarios --abrir
.\executar.cmd relatorios --tipo integracao --abrir
```

Para executar todos os cenários E2E, retire `--amostra`. Para executar tudo em sequência, use `--tipo todos`. A suíte completa demora mais do que a amostra porque reinicia os dados e percorre diversas telas em cada cenário.

O comando `relatorios` mostra o ciclo mais recente pela data de execução, do tipo e da suíte escolhidos; a suíte padrão é `entrega`. Ciclos anteriores sem classificação são identificados como `revisao`. Os dois ciclos E2E já conferidos contra a lista da entrega foram classificados como `entrega`, preservando resultados e datas; essa classificação não representa uma nova execução. Se o ciclo for uma amostra, seus números e sua cobertura se referem somente à amostra. Para abrir o último ciclo completo, use `executar.cmd relatorios --tipo e2e --completo --abrir` e identifique a data desse ciclo ao apresentar. Não apresente a cobertura do ciclo completo como se tivesse sido obtida pela amostra acabada de executar.

Na máquina desta revisão, o comando completo de E2E levou aproximadamente 18 minutos; a amostra de três casos levou aproximadamente 2 minutos e 17 segundos, incluindo preparação e coleta dos relatórios. São tempos observados nesta execução, não uma previsão para qualquer computador. Se o professor solicitar a suíte completa, inicie-a com antecedência e acompanhe a saída ao vivo.

## Onde encontrar os casos

- `backend/src/test/java/.../PlanoEquipeHTest.java`: casos unitários CT da matriz original.
- `backend/src/test/java/.../RegressoesEtapa3Test.java`: regressões adicionais da API.
- `backend/src/test/java/.../HorarioLimitesTest.java`: limites de horário próximos à meia-noite e duração excessiva.
- `backend/src/test/java/.../AutorizacaoCriacaoTest.java`: criação de serviço e expediente por usuários que não são proprietários.
- `backend/src/test/java/.../IntegracaoEquipeHTest.java` e `RegressoesIntegracaoEquipeHTest.java`: requisições reais e efeitos no banco.
- `android/unidade-jvm/src/test/kotlin`: contratos e regressões Kotlin sem emulador.
- `integracao-http/integracao-jvm/src/test/kotlin/.../ClienteHttpIntegracaoTest.kt`: contratos do cliente HTTP real com MockWebServer.
- `android/app/src/androidTest/java/.../EliteE2ETest.kt`: jornadas na interface, com captura e confirmação no banco.

## Exemplos para explicar ao professor

### Concorrência de reservas

`EmpresaRepository.bloquearParaAgendamento` usa `PESSIMISTIC_WRITE`. Dentro da transação de criação, as reservas para a mesma empresa são serializadas antes de consultar a disponibilidade. Os testes de integração verificam os efeitos das requisições concorrentes.

### Sessão encerrada

`SessionManager.limpar()` remove os dados da sessão. O cliente HTTP consulta o token atual antes de cada requisição. O perfil também precisa conferir se a sessão continua sendo a mesma ao receber uma resposta atrasada.

### Reserva apenas local

`RegraEnvioAgendamento` distingue `ENVIADO_API`, `ERRO_REDE` e `SOMENTE_LOCAL`. Um registro local não pode ser apresentado como confirmação remota ou comercial da empresa.

### Autorização de criação

Na revisão, os testes EX041 e EX042 registraram falha antes da correção: criar serviço e expediente não exigia ser o dono. Os dois métodos passaram a chamar `AcessoEmpresa.exigirProprietario`. Os testes de integração EXI047 e EXI048 conferem HTTP 403 e a ausência de novos registros.

O diagnóstico anterior fica em `.local/diagnostico-autorizacao-antes/surefire-reports`, nesta máquina. A suíte final deve ser executada novamente para mostrar o resultado após a correção.

### Limite do expediente

Somar minutos a `LocalTime` pode voltar a zero ao passar da meia-noite. O cálculo do expediente passou a usar minutos inteiros e um limite de término. EX039 e EX040 verificam uma faixa que termina às 23:59 e uma duração maior do que o expediente.

## Interpretar resultados sem misturar métricas

- Taxa de sucesso: aprovados divididos pelos casos executados, identificando falhas e ignorados.
- Tempo do caso: atributo `time` do `testcase` no XML JUnit; não equivale ao tempo total de build.
- Tempo da suíte: pode incluir preparação e encerramento; não substitui a soma dos tempos dos casos.
- JaCoCo: linhas, instruções e ramificações medem aspectos diferentes. Sempre identifique o módulo e o tipo de teste.
- XMLs e HTMLs precisam corresponder ao ciclo que acabou de executar. Não apresente um relatório antigo como resultado do comando mostrado ao vivo.

Erros HTTP injetados pelo proxy E2E são condições de teste controladas. Uma falha inesperada deve permanecer identificada, mesmo que um reteste posterior seja aprovado.

## Análise estática Android

`executar.cmd lint` executa o lint da variante de demonstração. Na revisão de 30/11/2026, a análise terminou sem erros e registrou 271 avisos, principalmente textos fixos na interface, composição de textos sem recursos de tradução, autofill e recursos não usados. Esses avisos continuam visíveis; a próxima melhoria pode tratar internacionalização e acabamento das telas. O relatório HTML é gerado em `android/app/build/reports/lint-results-demo.html`.
