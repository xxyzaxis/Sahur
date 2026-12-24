chmod +x out/Sahur-linux-x86_64
P=$PWD/$(ls out/*.pack)
xclock & sleep 2; import -window root 0clock.png; identify -format '%f %k\n' 0clock.png
out/Sahur-linux-x86_64 --file=$P > run.log 2>&1 &
sleep 9
sudo gdb -p $(pgrep -x window) -batch -ex "bt 40" 2>/dev/null | grep '^#' | cut -c1-170
ps -ef | grep -i webkit | head -5
sleep 25; import -window root 1late.png; identify -format '%f %k\n' 1late.png
pkill -x window; sleep 1
out/Sahur-linux-x86_64 --file=$P --silent --launch; sleep 20; import -window root 2app.png; identify -format '%f %k\n' 2app.png
xwininfo -root -tree | grep -i sahur
