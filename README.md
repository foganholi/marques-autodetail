# Elite AutoDetail

Aplicativo acadêmico que conecta clientes e empresas de estética automotiva para consultar serviços, reservar horários e acompanhar atendimentos.

**Equipe H:** Letícia Brandão Torchia e Matheus Foganholi Bispo Dantas.

## Organização dos fontes

| Pasta/arquivo | Responsabilidade |
|---|---|
| `android/app` | Aplicativo Kotlin e telas XML; jornadas Espresso em `src/androidTest` |
| `backend` | API Java 17 com Spring Boot, regras, persistência JPA e testes JUnit |
| `android/unidade-jvm` | Testes unitários dos componentes Kotlin reais, sem emulador |
| `integracao-http/integracao-jvm` | Retrofit, OkHttp e Gson reais com MockWebServer |
| `projeto.py`, `executar.cmd` | Comandos para preparar o ambiente e executar a demonstração |
| `ambiente_e2e.py`, `Executar_E2E.py` | API, proxy de falhas, fixtures e execução das jornadas no emulador |
| `gerar_cobertura_e2e.py`, `CoberturaE2E.java` | Coleta e análise de cobertura da API e do APK |
| `docs` | Guias de instalação, execução dos testes e leitura do código |

Os pacotes Java/Kotlin mantêm `marquesautodetail`, nome original do projeto, para preservar os identificadores e os contratos existentes. O nome exibido do produto é Elite AutoDetail. A interface atual é Android; uma migração multiplataforma ainda é um plano futuro.

## Antes da apresentação

Nesta máquina, os caminhos das ferramentas ficam em `.local/ferramentas.json`, ignorado pelo Git. Na raiz do projeto, abra um PowerShell e execute:

```powershell
.\executar.cmd verificar
.\executar.cmd banco
.\executar.cmd preparar
```

Para configurar outra máquina, instale Python 3, Java 17, Maven 3.9+, PostgreSQL e Android Studio/SDK. O projeto Android usa Gradle 9.5.0 e o JDK compatível com esse Gradle; a configuração validada nesta máquina utiliza JDK 25 para o Android e Java 17 para a API. Configure os caminhos, adaptando o exemplo:

```powershell
python projeto.py configurar --java17 "C:\Ferramentas\jdk17" --java-gradle "C:\Ferramentas\jdk25" --maven "C:\Ferramentas\maven\bin\mvn.cmd" --postgres-bin "C:\Ferramentas\postgresql\bin" --sdk "C:\Android\Sdk"
.\executar.cmd verificar
```

Não é necessário copiar JDK, SDK, Maven ou banco para a pasta dos fontes. `configurar` grava apenas os caminhos locais, sem alterar as variáveis globais do Windows.

## Abrir o aplicativo no emulador

**Terminal 1 — API local:**

```powershell
.\executar.cmd api
```

Mantenha esse terminal aberto. O comando prepara o banco `elite_apresentacao` e inicia a API em `http://localhost:18090/api` com o perfil `local`.

**Terminal 2 — compilar, instalar e abrir o Android:**

```powershell
.\executar.cmd instalar --modo demo
```

O comando inicia o AVD disponível, gera o APK e o instala com `adb install -r`. A variante `demo` usa `http://10.0.2.2:18090/api/`, endereço pelo qual o emulador acessa a API deste computador.

O APK fica em `android/app/build/outputs/apk/demo/app-demo.apk`. É possível copiar esse arquivo e arrastá-lo para a janela do emulador. A API local também precisa estar em execução para usar os recursos online.

Conta de empresa criada **somente no perfil de demonstração local**:

- E-mail: `empresa@marques.com`
- Senha: `123456`

Para demonstrar o cliente, cadastre uma conta pela tela do aplicativo. São contas de demonstração; não use dados pessoais reais.

Veja [o passo a passo no Android Studio e no emulador](docs/EMULADOR.md).

## Executar os testes ao vivo

Execute na raiz, em outro terminal. Cada comando cria um ciclo novo e não substitui os resultados anteriores.

A suíte padrão é `entrega`: **97 unitários, 88 de integração e 42 cenários E2E**, conforme os scripts e o relatório entregues na Etapa 4. A lista de classes e métodos fica em [docs/CASOS_ENTREGA.json](docs/CASOS_ENTREGA.json). O executor confere essa correspondência nos XMLs JUnit. As seis regressões acrescentadas em 30/11 são executadas somente ao selecionar `--suite revisao`. Tempos, taxas de sucesso e cobertura de uma nova execução pertencem ao novo ciclo; o histórico do documento não é substituído. Veja [a explicação da correspondência com a entrega](docs/TESTES.md#correspondência-com-o-documento-entregue).

```powershell
# Regras isoladas da API e componentes Kotlin na JVM
.\executar.cmd testes --tipo unitarios

# API com HTTP/PostgreSQL e cliente Retrofit com MockWebServer
.\executar.cmd testes --tipo integracao

# Três jornadas representativas no emulador: CT045, CT054 e CT062
.\executar.cmd testes --tipo e2e --amostra

# Todas as jornadas E2E
.\executar.cmd testes --tipo e2e

# Todas as suítes, em sequência
.\executar.cmd testes --tipo todos
```

O modo `--amostra` executa somente três casos; não substitui a suíte E2E completa. O modo de testes instala a variante `.e2e`, separada do aplicativo `.demo`. As jornadas preparam e alteram apenas os dados do banco E2E.

Na primeira preparação, mantenha a internet disponível para resolver dependências do Maven e do Gradle. Depois de preparar e conferir o cache, a opção `--offline` permite executar com as dependências já baixadas:

```powershell
.\executar.cmd testes --tipo unitarios --offline
.\executar.cmd testes --tipo integracao --offline
.\executar.cmd testes --tipo e2e --offline
```

Não feche os testes quando aparecer um erro: a saída informa o caso que falhou. Os executores devolvem um código de falha; não transformam uma reprovação em aprovação nem repetem automaticamente um cenário até ele passar.

## Abrir JUnit, JaCoCo e os tempos

```powershell
.\executar.cmd relatorios
.\executar.cmd relatorios --tipo unitarios --abrir
```

Resultados JVM ficam em `.local/resultados/<ciclo>/<modulo>/`:

- `surefire-reports/TEST-*.xml`: resultados nativos JUnit, com o tempo de cada caso;
- `site/surefire-report.html`: relatório HTML dos testes;
- `site/jacoco/index.html`: cobertura JaCoCo;
- `site/jacoco/jacoco.xml`: contadores de cobertura;
- `resultado.json`, na pasta do ciclo: resumo lido dos XMLs, separado por módulo;
- arquivos `.log`, na pasta do ciclo: saída real dos comandos executados.

Os resultados E2E ficam em `evidencias/<ciclo>/`, com `junit`, `site`, `imagens`, `code_coverage` e `jacoco`. São gerados localmente e ficam fora do Git. Não confunda taxa de sucesso dos testes com cobertura: a primeira conta aprovações; a segunda conta trechos do código executados. A cobertura de API, cliente HTTP e APK possui denominadores diferentes.

Veja [o guia dos testes e da apresentação](docs/TESTES.md) e [o mapa comentado dos fontes](docs/GUIA_CODIGO.md).

## Ambiente local e publicação

Os testes utilizam PostgreSQL em `127.0.0.1:55434`, com bancos separados:

- `elite_apresentacao`: uso manual do aplicativo;
- `elite_integracao_apresentacao`: integração da API; recriado pelo perfil de teste;
- `elite_e2e_apresentacao`: jornadas automatizadas e suas fixtures.

O comando `banco` inicia um servidor local, se necessário, e cria os bancos ausentes. Não apaga os bancos existentes. As fixtures de integração e E2E removem registros **dos respectivos bancos de teste**.

As credenciais publicadas nos perfis locais são exclusivas da demonstração. A configuração normal da API continua exigindo `DATABASE_URL`, `DATABASE_USERNAME`, `DATABASE_PASSWORD` e `JWT_SECRET`. A criação da empresa de demonstração precisa de `app.seed-demo=true` e não ocorre por padrão.

O repositório contém fontes, testes, configuração de compilação e os guias de execução. Runtimes, APKs compilados, resultados, vídeos, formulários e configurações da máquina não são versionados.

`render.yaml` mantém a configuração de publicação manual da API e aponta para `backend`. O deploy automático permanece desabilitado. O roteiro da apresentação usa a API local e não depende do serviço online.

## Referências técnicas

- [Android: iniciar o emulador pela linha de comando](https://developer.android.com/studio/run/emulator-commandline)
- [Android Debug Bridge e instalação de APK](https://developer.android.com/tools/adb)
- [Plugin JaCoCo para Maven](https://www.jacoco.org/jacoco/trunk/doc/maven.html)
