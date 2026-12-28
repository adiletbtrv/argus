# Argus Smart Cane

Argus is a smart cane prototype built by a student team in Bishkek. The cane detects obstacles and can signal with vibration. Its Android companion gives spoken walking directions and describes the camera view on request.

[Try the Digital Twin](https://argus-smart-cane.vercel.app/) · [Android setup](android/README.md) · [Engineering docs](docs/README.md) · [Contributing](CONTRIBUTING.md)

The browser demo runs without hardware. Use the distance slider to compare the cane's vibration with the phone's warning. The site and the simulator support English, Kyrgyz and Russian. The site has a recorded guide in each language, and the simulator has a text view for keyboard and screen-reader users.

## How it works

| Part | What it does |
| --- | --- |
| [Arduino firmware](firmware/argus_cane/argus_cane.ino) | Reads the MPU6050 and ultrasonic sensor, drives two turn LEDs and pulses the vibration motor at 1-50 cm. |
| [Android app](android/) | Receives Bluetooth telemetry. A distance of 1-59 cm takes priority over spoken directions and on-demand camera descriptions. The indoor demo and virtual cane work without Bluetooth hardware. |
| [Digital Twin](3d-visualization/) | Shows the built prototype and a production concept. Simulates obstacle detection, tilt and signals independently of the physical cane. |
| [Hardware experiments](hardware/) | Retains Tinkercad and Wokwi iterations for individual circuits and earlier integrated designs. |

Telemetry is one way, from cane to phone, over Bluetooth Classic SPP. A packet looks like `DIST:45,DIR:CENTER\n`. A distance of `-1` means the sonar received no usable echo. See the [pin map](docs/pinout.md), [behavior table](docs/truth_table.md) and [architecture decisions](docs/adr.md) for the complete contract.

## Run it locally

**Web** requires Node.js 22. Run the following from the repository root.

```sh
cd 3d-visualization
npm ci
npm run dev
```

**Android** requires JDK 17 and the Android SDK. Open `android/` in Android Studio and run the debug app. Start with the virtual cane and indoor route. Live Bluetooth and location checks need a compatible device. [Android build and test guide](android/README.md)

**Firmware** lives in `firmware/argus_cane/`. The [wiring reference](docs/pinout.md) describes the design. Keep the assembled prototype unpowered until the power circuit has been inspected following a bench smoke incident. The [bench checklist](docs/test-checklist.md) records what still needs to be verified.

## Project status

The team brought an assembled cane to AIU Innovation Week. The hardware is still a prototype and supervised field validation is pending.

- 3rd at the Inclusive Hackathon, with 70+ participants.
- Final 15 at the Physical AI Hackathon, from 159 applications.
- 1st at AIU Innovation Week, among about 20 student projects.

## Checks and team

GitHub Actions builds the debug APK, runs Android JVM and C++ tests, and checks repository standards and telemetry. The web workflow runs type checks and tests, then builds the site and offline demo. The [verification index](docs/README.md#verification) keeps historical evidence and explains what each check covers.

Argus is built by Adilet Batyrov, Zhanel Usonkulova, Iskak Arabaev, Alibek Bolotbekov and Aziret Mondoshev. Follow the work on the [project board](https://github.com/users/adiletbtrv/projects/1) or see the [repository contributors](https://github.com/adiletbtrv/argus/graphs/contributors).

The source code is available under the [MIT license](LICENSE).
