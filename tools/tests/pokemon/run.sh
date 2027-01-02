#!/bin/bash
# Makes saves of every Pokémon game with PKHeX, reads and trades them with the code of the app, and has PKHeX check
# the results. Needs dotnet 10 (apt install dotnet-sdk-10.0), java, curl and git.
#   run.sh [number of rounds]     test
#   run.sh data                   rebuild assets/pokemon/data.txt
# X and Y always show 4 differences: we also count the Pokémon that came from older games.
set -e
HERE=$(cd "$(dirname "$0")" && pwd); REPO=$(cd "$HERE/../../.." && pwd); W=${WORK:-/tmp/indigo-tests}; mkdir -p "$W/oracle" "$W/kt"
DATA=$REPO/lemuroid-app/src/main/assets/pokemon/data.txt; unset _JAVA_OPTIONS
if [ ! -f "$W/PKHeX/PKHeX.Core/bin/Release/net10.0/PKHeX.Core.dll" ]; then
  [ -d "$W/PKHeX" ] || git clone -q https://github.com/kwsch/PKHeX "$W/PKHeX"
  git -C "$W/PKHeX" checkout -q 1ebc61220682f422ddb9721efef1c8098b065778
  dotnet build "$W/PKHeX/PKHeX.Core" -c Release -v q | tail -3
fi
cp "$HERE/Program.cs" "$HERE/oracle.csproj" "$W/oracle/"; (cd "$W/oracle" && dotnet build -v q | grep -E ' error ' || true)
O="dotnet $W/oracle/bin/Debug/net10.0/oracle.dll"
if [ "$1" = data ]; then $O data "$DATA"; exit; fi
cd "$W/kt"; M=https://repo1.maven.org/maven2; V=2.1.0
get() { [ -s "$1" ] || curl -sf --retry 6 --retry-delay 15 --retry-all-errors -m 400 -o "$1" "$M/$2"; }
for a in compiler-embeddable stdlib script-runtime reflect daemon-embeddable; do get kotlin-$a.jar org/jetbrains/kotlin/kotlin-$a/$V/kotlin-$a-$V.jar; done
get trove.jar org/jetbrains/intellij/deps/trove4j/1.0.20200330/trove4j-1.0.20200330.jar
get coroutines.jar org/jetbrains/kotlinx/kotlinx-coroutines-core-jvm/1.8.0/kotlinx-coroutines-core-jvm-1.8.0.jar
get annotations.jar org/jetbrains/annotations/13.0/annotations-13.0.jar
# PokemonSaves.kt is the only file there that needs Android.
SRC=$(ls "$REPO"/lemuroid-app/src/main/java/com/swordfish/lemuroid/app/shared/pokemon/*.kt | grep -v PokemonSaves.kt)
mkdir -p ../out-jar; java -cp "$W/kt/*" org.jetbrains.kotlin.cli.jvm.K2JVMCompiler -no-stdlib -no-reflect -nowarn -cp kotlin-stdlib.jar -d ../out-jar/tests.jar "$HERE"/*.kt $SRC
CP=../out-jar/tests.jar:kotlin-stdlib.jar
for seed in $(seq 1 "${1:-3}"); do
  rm -rf "$W/saves"; $O make "$W/saves" "$seed"
  java -cp $CP TradesKt "$W/saves" "$W/traded" "$DATA"; $O check "$W/traded" | cut -c1-220 | tail -8
done
java -cp $CP GarbageKt "$W/saves" "$DATA"
