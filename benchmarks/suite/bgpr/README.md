# BGP GR TLA+ Specifications.

This is not an officially supported Google product. This project is not
eligible for the [Google Open Source Software Vulnerability Rewards
Program](https://bughunters.google.com/open-source-security).

This project is intended for demonstration purposes only. It is not
intended for use in a production environment.

Instructions for generic Linux setup/usage (e.g. Linux VM).

## Setup

Before using TLC, download required Apalache-specific modules e.g. `Option.tla`, etc:
```shell
./apalache-files.sh
```

`tla2tools.jar` is available here: https://github.com/tlaplus/tlaplus/releases

## Recommended Settings

```shell
# Possibly not needed
#export JAVA_TOOL_OPTIONS="-XX:+UseParallelGC"
export JVM_ARGS="-Xmx4G"
```

## Preprocessing

```shell
python3 BgpGrProcess.py BgpGr.tla > BgpGr_processed.tla
mv BgpGr_processed.tla BgpGr.tla
```

## Using Apalache Model Checker

For basic model checking:
```shell
apalache-mc check --debug --write-intermediate --cinit=ConstInit --inv=SpeakerInvariants --temporal=RoutingSync BgpGrRouteAdvertisements.tla
apalache-mc check --debug --write-intermediate --cinit=ConstInit --inv=MainInvariant BgpGrRestart.tla
```

With additional JVM configuration:
```shell
apalache-mc check --debug --write-intermediate --cinit=ConstInit --inv=SpeakerInvariants --temporal=RoutingInvariant BgpGrRouteAdvertisements.tla
```

## Using TLC Model Checker

For comprehensive model checking with TLC:
```shell
java -jar tla2tools.jar -config BgpGr.cfg -workers 6 BgpGrRouteAdvertisements.tla [-dump dot,actionlabels out.dot]

java -jar tla2tools.jar -config BgpGrRestart.cfg -workers 6 BgpGrRestart.tla [-dump dot,actionlabels out.dot]

dot -Tsvg out.dot -o out.svg
```

## Simulation Mode

For probabilistic exploration:
```shell
java -jar tla2tools.jar -seed 42 -simulate num=50000000,trace -config BgpGr.cfg -workers 8 BgpGrRouteAdvertisements.tla
```

## NOTES
* Does not yet model non-GR peers
* Does not yet model total TCP connection drop between peers
