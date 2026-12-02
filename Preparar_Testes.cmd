@echo off
setlocal
title Elite AutoDetail - Preparar os testes
pushd "%~dp0" || exit /b 1
set "ELITE_PROJECT_ROOT=%~dp0"
echo PRIMEIRA PREPARACAO DESTE COMPUTADOR
echo Precisa de internet e das ferramentas indicadas no README.
echo Se pedir um caminho, informe onde o programa esta instalado neste PC.
echo.
powershell.exe -NoProfile -Command "Get-ChildItem -LiteralPath $env:ELITE_PROJECT_ROOT -Recurse -File | Unblock-File"
if errorlevel 1 goto falha
call "%~dp0executar.cmd" configurar
if errorlevel 1 goto falha
call "%~dp0executar.cmd" verificar
if errorlevel 1 goto falha
call "%~dp0executar.cmd" preparar
if errorlevel 1 goto falha
echo.
echo PREPARACAO CONCLUIDA. Agora abra Testes_Unitarios.cmd.
popd
pause
exit /b 0
:falha
echo.
echo A PREPARACAO NAO TERMINOU. Leia o erro acima antes de continuar.
echo Este arquivo nao instala programas ausentes no computador.
popd
pause
exit /b 1
