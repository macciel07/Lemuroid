#!/bin/bash
# Runs on a PC the two native parts that are easy to break: effects built in the background and direct reading.
# Needs g++, git and Mesa: apt install libegl-dev libgles-dev libegl-mesa0 libgl1-mesa-dri
set -e
HERE=$(cd "$(dirname "$0")" && pwd); N=$(cd "$HERE/../../../libretrodroid/src/main/cpp" && pwd); W=${WORK:-/tmp/indigo-tests}/native; mkdir -p "$W"; cd "$W"
if [ ! -d lc ]; then git clone -q https://github.com/libretro/libretro-common lc; git -C lc checkout -q b0c348ea5543c4d7fb0bc479258aa6988b20c0c9; fi
gcc -c -D_GNU_SOURCE -Ilc/include lc/vfs/vfs_implementation.c lc/string/stdstring.c lc/encodings/encoding_utf.c lc/file/file_path.c lc/time/rtime.c lc/compat/compat_strl.c
F="-std=c++17 -w -D_GNU_SOURCE -DVFS_FRONTEND -fsanitize=address -Ilc/include -I$HERE/stub -I$N -include cstdio -include memory -include algorithm -include cstring"
g++ $F -include "$N/vfs/vfs.h" "$HERE/vfs.cpp" "$N/vfs/vfs.cpp" "$N/vfs/vfsfile.cpp" "$N/vfs/fdwrapper.cpp" "$N/utils/utils.cpp" ./*.o -lEGL -lGLESv2 -o vfs-test
./vfs-test
rm -rf cache; g++ $F "$HERE/shaders.cpp" "$N/backgroundshaders.cpp" -lEGL -lGLESv2 -lpthread -o shaders-test
ASAN_OPTIONS=detect_leaks=0 EGL_PLATFORM=surfaceless ./shaders-test
