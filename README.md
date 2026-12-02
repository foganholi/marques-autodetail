# Elite AutoDetail

**Equipe H — Matheus Foganholi Bispo Dantas e Letícia Brandão Torchia.**

## Instalar no celular Android

1. No celular, abra **https://elite-9a6d47.89-117-144-81.sslip.io/**.
2. Toque em **Baixar aplicativo Android**, abra o APK e autorize a instalação por esse navegador quando o Android solicitar.
3. Entre com uma das contas de apresentação fornecidas pela equipe. As quatro empresas e seus dados são fictícios.

No login, selecione **Cliente** ou **Empresa**, conforme o perfil da conta. No cadastro de empresa, informe o nome do estabelecimento e o **CNPJ com 14 números**; o cadastro de cliente não exige CNPJ. Os CNPJs da demonstração são fictícios e não representam verificação cadastral na Receita Federal.

A API e o PostgreSQL estão na VPS. O computador pode ficar desligado; o celular precisa de internet. As instruções abaixo servem para executar a cópia local e os testes no laboratório.

## Abrir no computador da faculdade

### 1. Baixe o projeto

No GitHub, clique em **Code > Download ZIP** e extraia o ZIP em uma pasta onde você possa gravar arquivos. Entre na pasta que contém **`README.md` e `executar.cmd`**.

Na barra de endereço do Explorador de Arquivos, digite **`powershell`** e pressione **Enter**. O terminal abrirá dentro da pasta baixada.

### 2. Configure as ferramentas daquele computador

O computador precisa ter **Python 3, JDK 17, JDK do Android Studio, Maven, PostgreSQL e Android SDK com emulador**. No Android Studio, confira a plataforma **Android 36.1** no **SDK Manager** e um aparelho virtual com a imagem instalada no **Device Manager**. Se não houver um, use **Create Device** e baixe a imagem antes de continuar.

Execute uma linha por vez:

```powershell
Get-ChildItem -Recurse -File | Unblock-File
.\executar.cmd configurar
.\executar.cmd verificar
.\executar.cmd preparar
```

`configurar` procura as ferramentas **nesse computador**. Se não encontrar alguma, pede o caminho onde ela está instalada; cole o caminho informado pelo laboratório. A configuração fica salva nesse computador.

**Aguarde os comandos terminarem sem erros. Precisa de internet para baixar as dependências do projeto na primeira preparação, mesmo que os programas já estejam instalados. Faça essa preparação antes do horário da apresentação.**

### 3. Inicie o banco e a API

Nesse mesmo PowerShell:

```powershell
.\executar.cmd api
```

O comando prepara o banco e inicia a API **no computador da faculdade**. Espere aparecer **`API PRONTA: http://localhost:18090/api`**. **Mantenha esse primeiro terminal aberto.**

### 4. Abra o aplicativo no emulador

Volte à pasta do projeto no Explorador e abra **outro PowerShell** pela barra de endereço, como no passo 1. Execute:

```powershell
.\executar.cmd instalar --modo demo
```

O comando inicia o emulador, compila, instala e abre o aplicativo. Entre com **`empresa@marques.com`**, senha **`123456`**. Para mostrar o cliente, cadastre uma conta no próprio aplicativo.

## Executar e mostrar os testes ao professor

Para conferir os unitários e a integração em sequência, execute `python verificar_apresentacao.py --tipo testes`. O script usa os mesmos casos da entrega e salva um resumo dos XMLs JUnit e JaCoCo em `.local`. Para apresentar cada tipo separadamente, siga os comandos abaixo.

Para repetir a regressão da lista de empresas, execute `python testar_catalogo.py`. Esse teste adicional usa quatro empresas e duas reservas em um banco local exclusivo, verifica a rolagem após voltar do perfil e do histórico e salva o resultado JUnit em `evidencias/`.

No primeiro PowerShell, pressione **Ctrl+C** para encerrar a API de demonstração. Deixe o emulador aberto; os testes iniciam seus próprios ambientes.

Use o **segundo PowerShell**, na pasta do projeto. Execute um comando por vez e espere terminar. São os mesmos casos do documento entregue.

### 1. Unitários — 97 testes

```powershell
.\executar.cmd testes --tipo unitarios
.\executar.cmd relatorios --tipo unitarios --abrir
```

**O que mostrar:** no terminal, os testes executam as regras sem clicar nas telas. Depois, os relatórios abrem no navegador: no **JUnit**, mostre os aprovados, falhas e tempos; no **JaCoCo**, mostre a cobertura. São **70 testes da API e 27 de Kotlin**.

### 2. Integração — 88 testes

```powershell
.\executar.cmd testes --tipo integracao
.\executar.cmd relatorios --tipo integracao --abrir
```

**O que mostrar:** acompanhe no terminal os testes da API com o PostgreSQL e do cliente HTTP. Nos relatórios, mostre resultados, tempos e cobertura de cada módulo: **69 testes da API e 19 do cliente HTTP**.

### 3. Ponta a ponta — 42 cenários

```powershell
.\executar.cmd testes --tipo e2e
.\executar.cmd relatorios --tipo e2e --abrir
```

**O que mostrar:** deixe o emulador visível. Os testes operam o aplicativo automaticamente, percorrendo telas, reservas e avaliações. **Não clique no emulador durante a execução.** Depois, abra os relatórios pelo segundo comando e mostre resultados, tempos e cobertura.

A suíte E2E completa levou aproximadamente **18 minutos no computador usado na revisão**; o tempo na faculdade pode ser diferente. Reserve tempo para ela terminar.

### 4. Se o professor pedir o código de um teste

Abra `backend/src/test/java/br/com/marquesautodetail/api/PlanoEquipeHTest.java`, procure um ID do documento, como **CT001**, e mostre a preparação dos dados, a ação e a verificação (`assert`/`verify`). Execute os testes e use os relatórios do ciclo que acabou de rodar. Se houver uma falha, mostre a falha registrada.
