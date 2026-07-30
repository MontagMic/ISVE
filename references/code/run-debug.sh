#!/bin/bash
export __NV_PRIME_RENDER_OFFLOAD=1
export __GLX_VENDOR_LIBRARY_NAME=nvidia
export LD_PRELOAD=/usr/lib/librenderdoc.so
cd /home/MontagMic/all/code/java/minecraft
exec java \
  --enable-native-access=ALL-UNNAMED \
  -cp "app/build/classes/java/main:app/src/main/resources:$(find ~/.gradle/caches/modules-2/files-2.1 -name '*.jar' -not -name '*sources*' -not -name '*javadoc*' 2>/dev/null | tr '\n' ':')" \
  com.voxel.App "$@"
