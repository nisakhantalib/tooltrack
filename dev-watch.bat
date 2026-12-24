@echo off
rem Starts the local build/run helper. Leave this window open; close it (or create .requests\quit) to stop.
title ToolTrack dev helper
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0scripts\dev-watch.ps1"
pause
