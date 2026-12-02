# Instalar e abrir o Elite AutoDetail

## Baixar o código pelo GitHub

1. Abra o repositório `foganholi/marques-autodetail`.
2. Selecione **Code > Download ZIP** e extraia em uma pasta curta, como `C:\Projetos\EliteAutoDetail`.
3. Alternativamente: `git clone https://github.com/foganholi/marques-autodetail.git`.
4. Os fontes Android estão em `android`. Não abra apenas `android/app` no Android Studio.

## Configurar o emulador

1. Instale o [Android Studio](https://developer.android.com/studio/install) e conclua a instalação do Android SDK.
2. No SDK Manager, instale a plataforma **API 36.1**, **Build-Tools 36.0.0**, **Platform-Tools**, **Command-line Tools** e **Android Emulator**.
3. No Device Manager, use **+ > Create Virtual Device**, escolha **Pixel 6** e baixe a imagem **Google APIs, API 36.1, x86_64** para um PC Intel/AMD. Nomeie o AVD como `EliteAutoDetail_API_36_1`, finalize e clique em **Play**.
4. Configure o JDK do Gradle. O wrapper do projeto utiliza Gradle 9.5.0; nesta máquina foi validado com JDK 25.
5. Abra a pasta `android` e aguarde a sincronização. Confirme que o SDK Location aponta para o SDK instalado.

No SDK Manager, copie o campo **Android SDK Location** se o projeto pedir o caminho. Use o SDK daquele computador. O [README](../README.md) apresenta a sequência completa para preparar um computador novo.

## Usar a versão online sem iniciar banco local

1. Inicie o emulador pelo **Device Manager**.
2. No navegador do computador, abra https://elite-9a6d47.89-117-144-81.sslip.io/ e baixe o APK.
3. Arraste o APK para a tela do emulador e aguarde a instalação, conforme o [guia oficial](https://developer.android.com/studio/run/emulator-install-add-files).
4. Abra o aplicativo, selecione **Cliente** ou **Empresa** e entre com a conta correspondente. O cadastro empresarial exige CNPJ; o de cliente não.

Essa variante usa a API e o PostgreSQL da VPS. A internet é necessária; as instruções seguintes servem para compilar e executar a cópia local.

## Instalar pelo comando do projeto

No primeiro terminal, na raiz:

```powershell
.\executar.cmd api
```

No segundo terminal:

```powershell
.\executar.cmd instalar --modo demo
```

O comando compila, instala e abre o app no emulador. Mantenha a API do primeiro terminal aberta.

## Instalar pelo Android Studio

1. Abra **Build Variants** e escolha `demo` para o módulo `app`.
2. Selecione o aparelho virtual na barra superior.
3. Clique em **Run app**.
4. A API local continua sendo necessária; inicie-a pelo comando anterior.

## Instalar um APK já compilado

Após o build, copie `android/app/build/outputs/apk/demo/app-demo.apk` e arraste-o para o emulador. Outra opção é usar o Platform Tools:

```powershell
& "C:\Android\Sdk\platform-tools\adb.exe" -s emulator-5554 install -r "android\app\build\outputs\apk\demo\app-demo.apk"
```

Adapte o caminho do SDK ao computador. A instalação com `-r` atualiza o aplicativo existente sem pedir a remoção dos dados. Se aparecer incompatibilidade de assinatura, confirme qual versão está instalada antes de desinstalá-la, pois a desinstalação remove os dados locais.

## Diferença entre as variantes

| Variante | Identificador | API | Uso |
|---|---|---|---|
| `demo` | termina em `.demo` | porta `18090` | Apresentação manual |
| `debug` | termina em `.e2e` | proxy na porta `18081` | Testes Espresso |
| `online` | termina em `.online` | endereço HTTPS informado ao compilar | Uso conectado à VPS |

O proxy E2E permite injetar falhas de rede identificadas. Ele é iniciado pelo executor de testes e não é necessário para usar a variante `demo`.

## Se o app abrir, mas não carregar o catálogo

- Confirme que o terminal da API continua aberto e terminou de iniciar.
- No navegador do computador, abra `http://localhost:18090/api/empresas`.
- Confirme a variante instalada: `demo` usa a API local; `.e2e` precisa do ambiente de testes.
- Se aparecer HTTP 401 ou sessão expirada, use **Sair** e entre novamente. O JWT tem prazo de validade; faça um novo login antes da apresentação.
- `10.0.2.2` é o acesso ao computador a partir do emulador. `localhost` no Android apontaria para o próprio aparelho virtual.

O app contém um catálogo local de demonstração para falhas de conexão; visualizar esse catálogo não comprova que a API ou uma reserva remota estão funcionando.
