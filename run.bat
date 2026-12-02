@echo off
if not exist out mkdir out
javac -cp lib\h2.jar -d out src\*.java
java -cp "out;lib\h2.jar" Main
