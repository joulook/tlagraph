#!/usr/bin/env bash
# Installs into the local Maven repository the two artifacts the build takes from local builds:
# TLC (tla2tools.jar) and JMC's core jar, each under a version that names its commit.
#
#   scripts/install-deps.sh <tla2tools.jar> <tlc-version> <jmc-core.jar> <jmc-version>
#
# The versions must be those of pom.xml (tlc.version, jmc.version). log4j-api, log4j-core 2.25.5 and gson 2.10.1
# come from Maven Central (or from a local cache, with install:install-file in the same way).
set -euo pipefail
if [ $# -ne 4 ]; then
  sed -n '2,8p' "$0"; exit 64
fi
mvn -o -q install:install-file -Dfile="$1" -DgroupId=org.lamport -DartifactId=tla2tools -Dversion="$2" \
  -Dpackaging=jar -DgeneratePom=true
mvn -o -q install:install-file -Dfile="$3" -DgroupId=org.mpi_sws.jmc -DartifactId=jmc-core -Dversion="$4" \
  -Dpackaging=jar -DgeneratePom=true
echo "installed org.lamport:tla2tools:$2 and org.mpi_sws.jmc:jmc-core:$4"
