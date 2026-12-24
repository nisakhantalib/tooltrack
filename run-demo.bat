@echo off
rem Builds ToolTrack (with all tests) and starts it in demo mode with sample data:
rem   Java app   http://127.0.0.1:8081/tooltrack/
rem   PHP module http://127.0.0.1:8092/
rem Needs the tools folder next to SLB (Maven, Tomcat 10.1, PHP) and JDK 17 or newer.
title ToolTrack demo
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\dev-watch.ps1" build-deploy
start "" http://127.0.0.1:8081/tooltrack/
echo.
echo ToolTrack is running. Logs: build_log.txt, run_log.txt. Close the minimised Tomcat and PHP windows to stop.
pause
