@REM Maven Wrapper Script for Windows
@REM Downloads Maven if not already cached and runs it

@echo off
setlocal enabledelayedexpansion

if "%JAVA_HOME%"=="" (
    echo JAVA_HOME not set. Set it before running Maven.
    exit /b 1
)

set MAVEN_HOME=%USERPROFILE%\.maven
set MAVEN_VERSION=3.9.6

if not exist "%MAVEN_HOME%" mkdir "%MAVEN_HOME%"

if not exist "%MAVEN_HOME%\apache-maven-%MAVEN_VERSION%" (
    echo Downloading Maven %MAVEN_VERSION%...
    powershell -Command "Invoke-WebRequest -Uri 'https://archive.apache.org/dist/maven/maven-3/%MAVEN_VERSION%/binaries/apache-maven-%MAVEN_VERSION%-bin.zip' -OutFile '%MAVEN_HOME%\maven.zip'; Expand-Archive -Path '%MAVEN_HOME%\maven.zip' -DestinationPath '%MAVEN_HOME%'"
)

set MVN=%MAVEN_HOME%\apache-maven-%MAVEN_VERSION%\bin\mvn.cmd

%MVN% %*
