@echo off
setlocal
title Elite AutoDetail - Testes de integracao
pushd "%~dp0" || exit /b 1
echo TESTES DE INTEGRACAO - API, BANCO LOCAL E CLIENTE HTTP
echo Os comandos iniciam o ambiente de testes separado da VPS.
echo Aguarde terminar. Os relatorios serao abertos depois da execucao.
echo.
call "%~dp0executar.cmd" testes --tipo integracao
if errorlevel 1 goto falha
call "%~dp0executar.cmd" relatorios --tipo integracao --abrir
if errorlevel 1 goto falha
echo.
echo EXECUCAO CONCLUIDA. Mostre os resultados JUnit e a cobertura JaCoCo.
echo A API e o cliente HTTP aparecem em relatorios separados.
popd
pause
exit /b 0
:falha
echo.
echo A EXECUCAO NAO TERMINOU COM SUCESSO. Leia o erro acima.
echo Um erro de ferramenta ou ambiente nao comprova uma falha de regra do aplicativo.
popd
pause
exit /b 1
