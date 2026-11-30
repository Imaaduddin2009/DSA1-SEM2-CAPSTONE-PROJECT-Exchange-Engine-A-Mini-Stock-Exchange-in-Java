@echo off
setlocal
if not exist out mkdir out
javac --release 11 -d out src\*.java
if errorlevel 1 exit /b 1
java -cp out SelfCheck
if errorlevel 1 exit /b 1
java -cp out Main
