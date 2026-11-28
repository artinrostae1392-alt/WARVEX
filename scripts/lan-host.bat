@echo off
setlocal
cd /d "%~dp0.."

where node >nul 2>nul || (
  echo Node.js 24.15.x is required.
  pause
  exit /b 1
)
where npm >nul 2>nul || (
  echo npm 12.1.x is required.
  pause
  exit /b 1
)

node -e "const [a,b]=process.versions.node.split('.').map(Number); if(a!==24||b<15) process.exit(1)" || (
  echo WARVEX requires Node.js ^>=24.15.0 ^<25.0.0
  pause
  exit /b 1
)
if not exist node_modules (
  echo Dependencies are missing. Run: npm ci --ignore-scripts
  pause
  exit /b 1
)

echo Starting WARVEX LAN development host...
echo Clients on the same Wi-Fi can open http://HOST-LAN-IP:9000
echo Keep this window open. Do not expose this development server to the public internet.
call npm run dev:host
pause
