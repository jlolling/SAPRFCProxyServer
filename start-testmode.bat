@echo off
REM Startet den SAPRFCProxyServer im Testmode (Windows).
REM
REM Im Testmode wird statt der echten sapjco3.jar die Mock-Bibliothek aus dem
REM Projekt sapjco3-mock verwendet, zusammen mit den Testdaten dort
REM (example\sapjco-mock.properties und example\tables\*.csv).
REM
REM Aufruf:   start-testmode.bat [weitere Optionen des Servers, z.B. -p 9999]
REM Beenden:  Strg+C oder  curl -X OPTIONS http://localhost:9999/shutdown
REM
REM Optionale Umgebungsvariable:
REM   SAPJCO_MOCK_DIR  Pfad des Projekts sapjco3-mock (Standard: ..\sapjco3-mock)

setlocal

set "SCRIPT_DIR=%~dp0"
if defined SAPJCO_MOCK_DIR (
    set "MOCK_DIR=%SAPJCO_MOCK_DIR%"
) else (
    set "MOCK_DIR=%SCRIPT_DIR%..\sapjco3-mock"
)
for %%D in ("%MOCK_DIR%") do set "MOCK_DIR=%%~fD"
set "MOCK_JAR=%MOCK_DIR%\sapjco3.jar"
set "MOCK_CONFIG=%MOCK_DIR%\example\sapjco-mock.properties"
set "LOG4J_CONFIG=%SCRIPT_DIR%log4j2.xml"
set "MAIN_CLASS=de.jlo.talendcomp.sap.proxyservice.Main"

if not exist "%MOCK_JAR%" (
    echo Mock-Bibliothek nicht gefunden: %MOCK_JAR%
    echo Bitte zuerst das Projekt sapjco3-mock bauen ^(mvn package^) oder SAPJCO_MOCK_DIR setzen.
    exit /b 1
)
if not exist "%MOCK_CONFIG%" (
    echo Testkonfiguration nicht gefunden: %MOCK_CONFIG%
    exit /b 1
)

cd /d "%SCRIPT_DIR%"

REM Das Proxy-Jar muss zur Version in der pom.xml passen (in target\ kann noch das
REM Jar einer aelteren Version liegen), falls nicht vorhanden: bauen
set "VERSION="
for /f "tokens=3 delims=<>" %%V in ('findstr /c:"<version>" pom.xml') do (
    if not defined VERSION set "VERSION=%%V"
)
set "PROXY_JAR=%SCRIPT_DIR%target\saprfcproxyserver-%VERSION%.jar"
if not exist "%PROXY_JAR%" (
    echo Proxy-Jar der Version %VERSION% nicht in target\ gefunden, baue das Projekt ...
    call mvn -q clean package -DskipTests
    if errorlevel 1 exit /b 1
)
if not exist "%PROXY_JAR%" (
    echo Proxy-Jar konnte nicht erstellt werden: %PROXY_JAR%
    exit /b 1
)

echo Testmode: Mock-Bibliothek %MOCK_JAR%
echo Testmode: Testdaten       %MOCK_CONFIG%
echo Proxy-Jar:                %PROXY_JAR%

REM Die Mock-Jar steht vor dem Proxy-Jar im Classpath, damit deren com.sap-Klassen
REM verwendet werden (und nicht die evtl. in target\ liegende sapjco3.jar).
java ^
    -Dsapjco.mock.config="%MOCK_CONFIG%" ^
    -Dlog4j2.configurationFile="%LOG4J_CONFIG%" ^
    -cp "%MOCK_JAR%;%PROXY_JAR%" ^
    %MAIN_CLASS% -v %*

endlocal
