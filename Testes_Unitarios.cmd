@echo off
setlocal
title Elite AutoDetail - Testes unitarios
pushd "%~dp0" || exit /b 1
echo TESTES UNITARIOS - API E KOTLIN
echo Aguarde terminar. Os relatorios serao abertos depois da execucao.
echo.
call "%~dp0executar.cmd" testes --tipo unitarios
if errorlevel 1 goto falha
call "%~dp0executar.cmd" relatorios --tipo unitarios --abrir
if errorlevel 1 goto falha
echo.
echo EXECUCAO CONCLUIDA. Mostre os resultados JUnit e a cobertura JaCoCo.
echo Os testes da API e do Kotlin aparecem em relatorios separados.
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
