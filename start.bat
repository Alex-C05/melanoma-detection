@echo off
REM 设置 JAVA_HOME 到正确的 JDK 路径（如果尚未设置或设置错误）
if "%JAVA_HOME%"=="" goto detect
echo %JAVA_HOME% | findstr /i "jdk" >nul
if %ERRORLEVEL% neq 0 goto detect
goto run

:detect
echo JAVA_HOME 未设置或无效，自动设置为: C:\Program Files\Java\jdk1.8.0_481
set "JAVA_HOME=C:\Program Files\Java\jdk1.8.0_481"

:run
echo 使用 JAVA_HOME: %JAVA_HOME%
call "%~dp0mvnw.cmd" spring-boot:run
