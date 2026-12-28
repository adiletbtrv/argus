# Engineering documentation

Start with the area you need.

| Area | Reference |
| --- | --- |
| Circuit design and pin assignments | [Pin map and parts](pinout.md) |
| Sensor thresholds, firmware outputs and telemetry | [Behavior table](truth_table.md) |
| Why the system is designed this way | [Architecture decisions](adr.md) |
| Physical verification and demo setup | [Bench and demo checklist](test-checklist.md) |
| Android setup and device checks | [Android guide](../android/README.md) |
| Web simulator, accessibility and offline build | [Digital Twin guide](../3d-visualization/README.md) |
| Earlier hardware revisions | [Tinkercad](../hardware/tinkercad/) and [Wokwi](../hardware/wokwi/) |

Active work lives in [GitHub Issues](https://github.com/adiletbtrv/argus/issues) and on the [team board](https://github.com/users/adiletbtrv/projects/1). The [Innovation Week demo notes](demo-15-dec.md) and the [pre-midterm engineering record](upgrade-plan-pre-midterm.md) are historical.

## Verification

The December 14 prototype snapshot recorded 203 passing Android JVM tests across 30 suites, 15 Android instrumentation tests compiled, 5 passing C++ direction tests and 16 passing Python repository checks. [Android test details](../android/README.md) · [GitHub Actions runs](https://github.com/adiletbtrv/argus/actions)

Compilation of the instrumentation tests confirms they build. Record the phone, operating system and test result when running them on a device. Record powered hardware and field results separately in the relevant issue using the [bench checklist](test-checklist.md).
