#!/usr/bin/env bash
# Usage: ./run.sh                 -> demo with ./samples
#        ./run.sh file.edi dir/   -> monitor your own files
[ -d out ] || ./build.sh
java -cp out com.edimonitor.Main "$@"
