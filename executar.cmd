@echo off
rem Executa somente o comando solicitado, sem alterar a politica global do Windows.
powershell.exe -NoProfile -ExecutionPolicy RemoteSigned -File "%~dp0executar.ps1" %*
exit /b %errorlevel%
