@echo off
rem Starts JPostman with the JDKs AOT cache for faster startup (needs JDK 25+).
rem The first start after a build runs a short training run (a window opens and closes by itself)
rem that writes target\jpostman.aot; later starts load classes from it.
rem -XX:+UseCompactObjectHeaders (JEP 519) shrinks object headers; the cache needs the same flag.
setlocal
cd /d "%~dp0"
set "JAR="
for %%f in (target\jpostman-*-all.jar) do set "JAR=%%f"
set "AOT=target\jpostman.aot"
if not defined JAR (
  echo Build first: mvn package
  exit /b 1
)
set "TRAIN="
if not exist "%AOT%" set "TRAIN=1"
rem xcopy /D /L reports "1 File(s)" when the jar is newer than the cache.
if not defined TRAIN xcopy /D /L /Y "%JAR%" "%AOT%" | findstr /B /C:"1 " >nul && set "TRAIN=1"
if defined TRAIN (
  echo Creating the startup cache ^(one time after each build^)...
  java -XX:AOTCacheOutput="%AOT%" -XX:+UseCompactObjectHeaders -Xlog:aot=error -Xlog:cds=error -Djpostman.aotTraining=true -jar "%JAR%" || del /q "%AOT%" 2>nul
)
java -XX:AOTCache="%AOT%" -XX:+UseCompactObjectHeaders -Xlog:aot=error -Xlog:cds=error -jar "%JAR%" %*
