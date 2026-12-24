sudo apt-get install -y dbus-x11 > /dev/null
eval "$(dbus-launch --sh-syntax)"; export DBUS_SESSION_BUS_ADDRESS
chmod +x out/Sahur-linux-x86_64
P=$PWD/$(ls out/*.pack)
out/Sahur-linux-x86_64 --file=$P > run.log 2>&1 &
sleep 8; import -window root 1launcher.png; identify -format '%f %k\n' 1launcher.png
pkill -x window; sleep 1
out/Sahur-linux-x86_64 --file=$P --silent --launch; sleep 15; import -window root 2app.png; identify -format '%f %k\n' 2app.png
