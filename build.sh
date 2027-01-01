#!/bin/sh
# Builds out/Mars.jar. With "app", also builds out/MARS.app, which carries its own Java.
set -eu
cd "$(dirname "$0")"

rm -rf out/classes out/jar
mkdir -p out/classes out/jar
find Mars.java mars -name '*.java' > out/sources.txt
javac --release 27 -encoding UTF-8 -Xlint:all -Werror -d out/classes @out/sources.txt
rm out/sources.txt

jar --create --file out/Mars.jar --manifest mainclass.txt \
   PseudoOps.txt Config.properties Syscall.properties Settings.properties MARSlicense.txt \
   MipsXRayOpcode.xml registerDatapath.xml controlDatapath.xml ALUcontrolDatapath.xml \
   docs help images -C out/classes .
echo "Built out/Mars.jar"

if [ "${1:-}" = app ]; then
   rm -rf out/MARS.app out/MARS.iconset
   java -Djava.awt.headless=true -cp out/classes:. mars.venus.ui.MarsIcon out/MARS.iconset
   iconutil --convert icns --output out/MARS.icns out/MARS.iconset
   cp out/Mars.jar out/jar/
   jpackage --type app-image --name MARS --dest out --input out/jar --main-jar Mars.jar \
      --icon out/MARS.icns --app-version "$(sed -n 's/.*String version = "\([0-9.]*\)".*/\1/p' mars/Globals.java)" \
      --mac-package-identifier mars.simulator --add-modules java.desktop,java.prefs
   rm -rf out/MARS.iconset out/jar
   echo "Built out/MARS.app"
fi
