@echo off
setlocal EnableDelayedExpansion
REM Auto-set JAVA_HOME when missing, using the same JVM as `java` on PATH.
REM Trim trailing spaces on JAVA_HOME (否则 mvnw 会报 JAVA_HOME 无效，例如 "D:\ ").
:trimjava
if not defined JAVA_HOME goto detect
if "!JAVA_HOME:~-1!"==" " set "JAVA_HOME=!JAVA_HOME:~0,-1!" & goto trimjava

if not "%JAVA_HOME%"=="" goto run

:detect
for /f "tokens=2 delims==" %%H in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /i /c:"java.home"') do (
  set "JAVA_HOME=%%H"
)
if defined JAVA_HOME set "JAVA_HOME=%JAVA_HOME:~1%"
:trimjava2
if not defined JAVA_HOME goto needhome
if "!JAVA_HOME:~-1!"==" " set "JAVA_HOME=!JAVA_HOME:~0,-1!" & goto trimjava2

if not "%JAVA_HOME%"=="" goto run

:needhome

echo JAVA_HOME is not set and could not be detected from `java -XshowSettings`.
echo Set JAVA_HOME to your JDK root ^(folder that contains bin\java.exe^), e.g.:
echo   setx JAVA_HOME "D:\"
exit /b 1

:run
call "%~dp0mvnw.cmd" %*
