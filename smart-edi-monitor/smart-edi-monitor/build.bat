@echo off
if exist out rmdir /s /q out
if exist out-test rmdir /s /q out-test
mkdir out out-test
dir /s /b src\main\*.java > main-sources.txt
dir /s /b src\test\*.java > test-sources.txt
javac -d out @main-sources.txt || exit /b 1
javac -cp out -d out-test @test-sources.txt || exit /b 1
java -cp out;out-test com.edimonitor.SmokeTests
del main-sources.txt test-sources.txt
