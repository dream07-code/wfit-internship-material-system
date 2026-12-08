@echo off
setlocal
set "BASE=%~dp0"
set "PROPS=%BASE%.mvn\wrapper\maven-wrapper.properties"
for /f "usebackq tokens=1,* delims==" %%A in ("%PROPS%") do (
  if "%%A"=="distributionUrl" set "DISTRIBUTION_URL=%%B"
)
set "MAVEN_HOME=%BASE%.mvn\wrapper\apache-maven-3.9.9"
set "ZIP=%BASE%.mvn\wrapper\apache-maven-3.9.9-bin.zip"
if not exist "%MAVEN_HOME%\lib\plexus-interpolation-*.jar" (
  if exist "%ZIP%" del "%ZIP%"
  curl.exe --retry 5 --retry-all-errors -fL "%DISTRIBUTION_URL%" -o "%ZIP%" || exit /b 1
  tar -xf "%ZIP%" -C "%BASE%.mvn\wrapper" || exit /b 1
  del "%ZIP%"
)
call "%MAVEN_HOME%\bin\mvn.cmd" %*
