# Como apresentar os testes unitários e de integração

**Você vai abrir três arquivos com dois cliques. Não precisa clicar nas telas do aplicativo para estes testes rodarem.** O computador pessoal pode ficar desligado. Os testes rodam no computador da faculdade. Para executar esses dois tipos, o Android Studio e o emulador podem ficar fechados; as ferramentas precisam estar instaladas.

## 1. Baixe a versão atual do projeto

1. Abra https://github.com/foganholi/marques-autodetail.
2. Clique em **Code > Download ZIP**.
3. Clique com o botão direito no ZIP e escolha **Extrair Tudo**.
4. Entre na pasta extraída até encontrar estes arquivos:

```text
Preparar_Testes.cmd
Testes_Unitarios.cmd
Testes_Integracao.cmd
executar.cmd
README.md
```

**Execute os arquivos da pasta extraída. Não execute de dentro do ZIP.** Se o Windows esconder as extensões, eles podem aparecer apenas como Preparar_Testes, Testes_Unitarios e Testes_Integracao.

## 2. Prepare uma vez no computador da faculdade

Esse computador precisa ter **Python 3, Java/JDK 17, Maven, PostgreSQL e Android Studio com SDK configurado**, como explicado no [README](../README.md). Os arquivos abaixo configuram o projeto; não instalam esses programas. Se algum estiver faltando, peça ao suporte do laboratório antes de apresentar.

1. Dê dois cliques em **Preparar_Testes.cmd**.
2. Vai abrir uma janela de terminal. Deixe-a aberta e aguarde.
3. Se pedir o caminho de uma ferramenta, informe onde ela está instalada **nesse computador**. Para o Android SDK, copie **Android SDK Location** no SDK Manager do Android Studio. Para as outras ferramentas, use a pasta instalada no laboratório; se não souber, peça ao suporte. Não use caminhos do seu PC.
4. A preparação baixa e compila dependências. Ela precisa de internet e pode demorar na primeira vez. **Ainda não está executando os testes.**
5. Só avance quando aparecer **PREPARACAO CONCLUIDA**. Pressione uma tecla para fechar essa janela.

Faça esta preparação antes de começar a falar com o professor. Ao repetir a apresentação no mesmo computador e na mesma pasta já preparada, pode começar pelo passo 3.

## 3. Rode os testes unitários

1. Dê dois cliques em **Testes_Unitarios.cmd**.
2. Acompanhe a janela do terminal. **A partir daqui os testes estão sendo executados.**
3. Espere terminar. Aparecerão mensagens do Maven, como `Tests run` e `BUILD SUCCESS`, quando a execução do módulo terminar com sucesso. A janela só anuncia **EXECUCAO CONCLUIDA** depois de finalizar os dois módulos.
4. Os relatórios vão abrir no navegador. Mantenha a janela do terminal aberta para mostrar o que acabou de rodar.

**O que falar enquanto roda:**

> Aqui estamos executando os testes unitários. Eles verificam uma regra por vez, com as dependências controladas. Por exemplo, um cadastro com e-mail já existente deve ser recusado.

**O que mostrar quando terminar:**

| Relatório | Onde olhar | O que significa |
|---|---|---|
| JUnit, apresentado pelo Surefire | Tests, Errors, Failures e Time | Quantos testes rodaram, se houve erros ou falhas e quanto demoraram |
| JaCoCo | Total e colunas de cobertura | Quanto do código daquele módulo foi executado |

São **70 testes unitários da API e 27 de Kotlin: 97 no total da suíte da entrega**. Os relatórios são separados: se uma página mostrar 70 e outra 27, isso é esperado. Cobertura não é a mesma coisa que porcentagem de testes aprovados.

## 4. Rode os testes de integração

1. Espere os unitários terminarem.
2. Volte à pasta extraída e dê dois cliques em **Testes_Integracao.cmd**.
3. Acompanhe a janela do terminal e aguarde **EXECUCAO CONCLUIDA**.
4. Os relatórios vão abrir no navegador. Mostre novamente resultados, tempos e cobertura.

**O que falar enquanto roda:**

> Aqui verificamos partes trabalhando juntas. Os testes da API fazem requisições HTTP e conferem os dados no PostgreSQL de testes. Os testes do cliente HTTP verificam as requisições e respostas usando um servidor controlado.

São **69 testes da API com PostgreSQL e 19 do cliente HTTP: 88 no total da suíte da entrega**. Também aparecem em relatórios separados.

**Você não precisa iniciar banco ou API manualmente.** O executor prepara o ambiente local dos testes de integração. Esse banco é separado do banco online da Contabo; suas contas e reservas da apresentação não são a massa desses testes. O emulador não precisa estar aberto para executar unitários e integração.

## 5. Se o professor pedir o código de um teste

1. Abra a pasta `backend/src/test/java/br/com/marquesautodetail/api` no editor de código.
2. Abra **PlanoEquipeHTest.java** e procure **CT001**.
3. Explique: o teste prepara um e-mail que já existe, tenta cadastrar e verifica que o cadastro foi recusado e que nenhum usuário foi salvo.
4. Para integração, abra **IntegracaoEquipeHTest.java** e procure **CT005**: cadastro por HTTP, verificação no banco e login.

Não altere o código durante a apresentação só para fazer o teste passar. Mostre o resultado real da execução, inclusive se houver falha.

## Se algo não funcionar

- **A janela anunciou erro:** mantenha-a aberta e leia a última mensagem. Ferramenta ausente, caminho errado ou falha ao baixar dependências exigem corrigir o ambiente antes de repetir.
- **Não abriu nenhum relatório:** primeiro confira se os testes terminaram com sucesso. Na janela do Explorador, digite `powershell` na barra de endereço e pressione Enter. Nessa mesma pasta, execute apenas o comando correspondente abaixo.
- **Não abriu a janela do terminal:** confirme que extraiu o ZIP e que os arquivos `.cmd` estão na mesma pasta de `executar.cmd`.

Para abrir os resultados dos unitários:

```powershell
.\executar.cmd relatorios --tipo unitarios --abrir
```

Para abrir os resultados da integração:

```powershell
.\executar.cmd relatorios --tipo integracao --abrir
```

Cada página pertence a um módulo e a um ciclo. Use os resultados da execução que acabou de realizar. Os tempos e a cobertura dos slides antigos pertencem aos ciclos registrados na entrega.
