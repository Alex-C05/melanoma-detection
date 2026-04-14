@echo off
echo === Debugging JAVA_HOME ===
echo.
echo 1. Checking registry (Machine):
reg query "HKLM\SYSTEM\CurrentControlSet\Control\Session Manager\Environment" /v JAVA_HOME
echo.
echo 2. Checking registry (User):
reg query "HKCU\Environment" /v JAVA_HOME 2>nul
echo.
echo 3. Current session JAVA_HOME:
if defined JAVA_HOME (
    echo JAVA_HOME = "%JAVA_HOME%"
) else (
    echo JAVA_HOME is not set in current session
)
echo.
echo 4. Detected java location:
for /f "tokens=2 delims==" %%H in ('java -XshowSettings:properties -version 2^>^&1 ^| findstr /i /c:"java.home"') do (
    echo java.home = %%H
)
echo.
echo 5. Does JAVA_HOME\bin\java.exe exist?
if defined JAVA_HOME (
    if exist "%JAVA_HOME%\bin\java.exe" (
        echo YES - "%JAVA_HOME%\bin\java.exe" exists
    ) else (
        echo NO - "%JAVA_HOME%\bin\java.exe" NOT found
    )
)
pause
