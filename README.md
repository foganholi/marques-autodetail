# Elite AutoDetail

**Equipe H — Matheus Foganholi Bispo Dantas e Letícia Brandão Torchia.**

## Quero executar os testes unitários e de integração

Depois de baixar e extrair o ZIP, abra estes arquivos com **dois cliques**, um de cada vez:

1. **Preparar_Testes.cmd** — configura as ferramentas deste computador e baixa dependências. Aguarde **PREPARACAO CONCLUIDA**. Faça isso uma vez antes da apresentação.
2. **Testes_Unitarios.cmd** — executa os unitários e abre os relatórios. Aguarde **EXECUCAO CONCLUIDA**.
3. **Testes_Integracao.cmd** — executa a integração e abre os relatórios. Aguarde **EXECUCAO CONCLUIDA**.

**[Abrir o passo a passo bem explicado: onde clicar, o que vai aparecer e o que mostrar ao professor](docs/TESTES_PASSO_A_PASSO.md).** Esses arquivos precisam dos programas instalados no computador e não iniciam testes no banco da VPS. Para unitários e integração, o emulador pode ficar fechado.

**Para mostrar o aplicativo na faculdade, use a versão online do passo 3. A API e o banco já funcionam na VPS; não é necessário iniciá-los no computador do laboratório.** Os passos 4 e 5 são para executar os testes automáticos em um ambiente separado.

## 1. Baixar e abrir no computador da faculdade

1. Neste [repositório](https://github.com/foganholi/marques-autodetail), clique em **Code > Download ZIP**.
2. Extraia o ZIP em uma pasta onde você possa gravar arquivos. Abra a pasta que contém **README.md** e **executar.cmd**.
3. No Android Studio, clique em **Open** e escolha a subpasta **android**. Aguarde a sincronização. Não escolha apenas `android/app`.
4. Para consultar o código Java da API e seus testes, abra a pasta **backend** em um editor, como o VS Code. Os arquivos estão em `src/main/java` e `src/test/java`.

## 2. Instalar e configurar o emulador

Se o Android Studio e o aparelho virtual já estiverem instalados, confira os itens abaixo e avance.

1. Instale o [Android Studio](https://developer.android.com/studio/install). No instalador e no assistente inicial, inclua o **Android SDK** e o **Android Virtual Device**.
2. Na tela inicial, entre em **More Actions > SDK Manager**. Com um projeto aberto, use **Tools > SDK Manager**.
3. Em **SDK Platforms**, marque **Show Package Details** e instale a plataforma **API 36.1**, usada na compilação deste projeto.
4. Em **SDK Tools**, instale **Android SDK Platform-Tools**, **Android Emulator**, **Android SDK Command-line Tools** e **Android SDK Build-Tools 36.0.0**. Clique em **Apply** e aguarde.
5. Abra **More Actions > Virtual Device Manager**. Com o projeto aberto, use **View > Tool Windows > Device Manager**.
6. Clique em **+ > Create Virtual Device**, escolha **Pixel 6** e baixe a imagem **Google APIs, API 36.1, x86_64** para um PC Intel/AMD. Dê o nome **EliteAutoDetail_API_36_1**, finalize e clique em **Play**. Aguarde aparecer a tela inicial do Android.

Se pedir a pasta do SDK, copie o campo **Android SDK Location** do SDK Manager daquele computador. A pasta do Android Studio e a pasta do SDK são diferentes. Se o emulador informar falta de virtualização ou hipervisor, peça ao suporte do laboratório para habilitar a virtualização e a **Plataforma do Hipervisor do Windows**, conforme o [guia oficial](https://developer.android.com/studio/run/emulator-acceleration).

## 3. Mostrar o aplicativo online no emulador

1. No navegador do computador, abra **https://elite-9a6d47.89-117-144-81.sslip.io/** e baixe o APK.
2. Com o emulador aberto, **arraste o arquivo APK para a tela do Android** e aguarde a instalação.
3. Abra o Elite AutoDetail. No login, selecione **Cliente** ou **Empresa**, conforme sua conta, e informe e-mail e senha. Também é possível criar uma conta nova.
4. Para empresa, o cadastro pede **CNPJ com 14 números**; para cliente, não. As empresas de demonstração têm CNPJs fictícios, sem consulta cadastral à Receita Federal.

Esta versão usa a API e o PostgreSQL da VPS por HTTPS. Precisa de internet; o seu computador pessoal pode ficar desligado. As senhas das contas de apresentação são fornecidas separadamente e não ficam no GitHub.

## 4. Preparar o computador para os testes automáticos

O computador precisa de **Python 3, JDK 17, Maven, PostgreSQL e do SDK/emulador do passo 2**. Para o Gradle, use o JDK do Android Studio; a compilação deste projeto foi conferida com JDK 25. Se faltar algum programa, instale-o com o suporte do laboratório antes da apresentação.

Na pasta que contém `executar.cmd`, digite **powershell** na barra de endereço do Explorador de Arquivos e pressione **Enter**. Execute uma linha por vez:

```powershell
Get-ChildItem -Recurse -File | Unblock-File
.\executar.cmd configurar
.\executar.cmd verificar
.\executar.cmd preparar
```

`configurar` localiza as ferramentas **daquele computador**. Se pedir algum caminho, informe onde o programa está instalado no laboratório. Não copie caminhos do seu PC. `preparar` baixa e compila dependências; precisa de internet na primeira vez e não executa os testes.

O PostgreSQL local é usado pelos testes de integração, em uma base exclusiva. Ele não substitui o banco online. Os comandos de teste iniciam seus próprios ambientes; não inicie uma API manualmente para executá-los.

Se quiser desenvolver uma cópia totalmente local, sem utilizar a VPS, siga a seção **Instalar pelo comando do projeto** em [docs/EMULADOR.md](docs/EMULADOR.md). Esse fluxo é opcional e não é necessário para apresentar o aplicativo online.

## 5. Executar os testes e mostrar ao professor

Os testes usam seus próprios ambientes e um banco local separado do banco da VPS. Unitários e integração podem rodar sem o emulador. As contas e reservas online não são usadas como massa desses testes.

No PowerShell da pasta do projeto, execute um comando por vez:

### Unitários — 97 testes da suíte da entrega

```powershell
.\executar.cmd testes --tipo unitarios
.\executar.cmd relatorios --tipo unitarios --abrir
```

São **70 testes da API e 27 do código Kotlin**. Mostre a saída no terminal e os relatórios abertos: **JUnit** apresenta aprovações, falhas e tempos; **JaCoCo** apresenta a cobertura do código de cada módulo.

### Integração — 88 testes da suíte da entrega

```powershell
.\executar.cmd testes --tipo integracao
.\executar.cmd relatorios --tipo integracao --abrir
```

São **69 testes da API com PostgreSQL e 19 do cliente HTTP**. Mostre a execução e os relatórios do ciclo que acabou de rodar. Os resultados e tempos de uma execução nova podem diferir dos registros históricos da entrega.

Se o professor pedir um exemplo no código, abra **backend/src/test/java/br/com/marquesautodetail/api/PlanoEquipeHTest.java** e procure **CT001**. Mostre a preparação, a ação e a verificação (`assert`/`verify`).

As instruções dos **42 cenários E2E**, que precisam do emulador, estão em [docs/TESTES.md](docs/TESTES.md). A execução completa levou aproximadamente 18 minutos na máquina da revisão; reserve tempo se for demonstrá-la.

## Onde está cada parte

| Pasta | Conteúdo |
|---|---|
| `android/app/src/main` | Telas, comunicação com a API e recursos do aplicativo |
| `backend/src/main` | API Java, regras de negócio e acesso ao PostgreSQL |
| `backend/src/test` | Testes unitários e de integração da API |
| `android/unidade-jvm` e `integracao-http` | Testes Kotlin e do cliente HTTP |
| `android/app/src/androidTest` | Testes que operam o aplicativo no emulador |
| `deploy` | Configurações e scripts de hospedagem |

Os arquivos Java/Kotlin têm comentários sobre suas responsabilidades. Consulte o [guia do código](docs/GUIA_CODIGO.md) para localizar classes e o [guia do emulador](docs/EMULADOR.md) para detalhes de instalação e variantes. A criação do aparelho virtual e a instalação por arrastar o APK seguem os guias oficiais de [AVDs](https://developer.android.com/studio/run/managing-avds) e [instalação de APKs](https://developer.android.com/studio/run/emulator-install-add-files).
