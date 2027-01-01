@echo off
cd /d "%~dp0"
echo 1/3 Signing in to Cloudflare (a web page opens)...
call npx --yes wrangler@4 login
echo 2/3 Uploading the relay...
call npx --yes wrangler@4 deploy
echo 3/3 Type a long password. Only people with it can use your relay.
call npx --yes wrangler@4 secret put KEY
echo.
echo Your invite link is:  the https://...workers.dev address above, then ?key=YOURPASSWORD
pause
