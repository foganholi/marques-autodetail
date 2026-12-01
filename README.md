# Elite AutoDetail

**Equipe H — Matheus Foganholi Bispo Dantas e Letícia Brandão Torchia.**

## Como abrir o projeto na apresentação

Este passo a passo usa **o seu computador já configurado**, na pasta abaixo. Baixar o GitHub em outro computador exige instalar e configurar as ferramentas antes.

### 1. Antes de ir à faculdade, prepare com internet

Abra o **PowerShell**, cole e execute uma linha por vez:

```powershell
cd "C:\Users\mathe\Documents\Codex\EliteAutoDetail\Codigo"
.\executar.cmd verificar
.\executar.cmd preparar
```

Aguarde terminar sem erros. Isso confere as ferramentas e baixa as dependências antes da apresentação.

### 2. Na faculdade, inicie o banco e a API

Abra o **primeiro PowerShell**:

```powershell
cd "C:\Users\mathe\Documents\Codex\EliteAutoDetail\Codigo"
.\executar.cmd api
```

Esse comando inicia o **PostgreSQL e a API**. Espere aparecer **`API PRONTA: http://localhost:18090/api`**. **Deixe esse terminal aberto.**

### 3. Abra o aplicativo no emulador

Abra um **segundo PowerShell**:

```powershell
cd "C:\Users\mathe\Documents\Codex\EliteAutoDetail\Codigo"
.\executar.cmd instalar --modo demo
```

Aguarde: o comando inicia o emulador, compila, instala e abre o aplicativo.

### 4. Entre no aplicativo

- **E-mail:** `empresa@marques.com`
- **Senha:** `123456`

Para mostrar o cliente, cadastre uma conta pela tela do aplicativo. Mantenha o primeiro PowerShell aberto enquanto usar o app.

## Como fazer os testes

Use o **segundo PowerShell**, na mesma pasta. Execute um tipo por vez e espere terminar. Os comandos abaixo usam os mesmos testes do documento entregue.

### 1. Testes unitários — 97 testes

```powershell
.\executar.cmd testes --tipo unitarios --offline
.\executar.cmd relatorios --tipo unitarios --abrir
```

### 2. Testes de integração — 88 testes

```powershell
.\executar.cmd testes --tipo integracao --offline
.\executar.cmd relatorios --tipo integracao --abrir
```

### 3. Testes ponta a ponta — 42 cenários no emulador

```powershell
.\executar.cmd testes --tipo e2e --offline
.\executar.cmd relatorios --tipo e2e --abrir
```

A execução completa de ponta a ponta levou cerca de **18 minutos** neste computador. Inicie com tempo para acompanhar todos os cenários.

### 4. Mostre os resultados ao professor

Os comandos `relatorios` abrem o **JUnit** (aprovações, falhas e tempos) e o **JaCoCo** (cobertura) do ciclo correspondente. Se algum teste falhar, mostre a falha registrada; os tempos e resultados são os da execução realizada ao vivo.
