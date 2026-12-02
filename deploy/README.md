# Hospedagem de apresentação

O PostgreSQL e a API Java ficam na mesma VPS, em serviços separados. O banco não publica uma porta na internet. O Caddy recebe as conexões HTTPS e encaminha `/api/` para a API. O front-end continua sendo o aplicativo Kotlin instalado no Android; ele não precisa de um servidor de páginas para funcionar.

O pequeno site deste diretório serve somente para baixar o APK de apresentação. O aplicativo e a API usam o mesmo endereço HTTPS público. Os dados da demonstração são fictícios e as credenciais ficam fora do Git.

1. Execute `python deploy/preparar_publicacao.py` para gerar o pacote privado em `.local/publicacao_20261202/`.
2. Transfira o pacote para a VPS, em `/opt/elite-autodetail`, por SSH.
3. Execute `bash bootstrap.sh`. Aguarde a resposta HTTPS da API.
4. Execute `python3 seed_demo.py --base-url https://SEU_HOST/api/ --credentials contas_demo.json --output importacao.json`.
5. Faça o backup com `bash backup.sh` antes de testar ou substituir a base.
6. Dentro da pasta `android`, compile o aplicativo: `.\gradlew.bat -PeliteApiUrl=https://SEU_HOST/api/ :app:assembleOnline`.
7. Copie o APK de `app/build/outputs/apk/online/app-online.apk` para `downloads/EliteAutoDetail-Apresentacao.apk` na VPS.
8. Abra o endereço público no Android, instale e teste o acesso por Wi-Fi e pela rede móvel.

Os serviços reiniciam automaticamente junto com o Docker. Os volumes preservam o banco e os certificados. A rede `apps_web` pode ser compartilhada depois com o Mercadinho; seus serviços e seu banco devem permanecer separados dos dados do Elite.

`contas_demo.json`, `.env`, backups e chaves SSH são arquivos privados. As contas e senhas de apresentação são entregues separadamente à equipe. Os resultados dos testes da disciplina não são substituídos pelos dados fictícios da apresentação.
