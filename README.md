# Mekanism Orbital

An independent space-exploration and orbital-industry add-on for Minecraft Java 1.20.1 and Mekanism. Current development version: **0.1.4** (pre-release).

NOT AN OFFICIAL MINECRAFT PRODUCT. NOT APPROVED BY OR ASSOCIATED WITH MOJANG OR MICROSOFT.

## What it does

- Build factories and power networks for assembling spacecraft.
- Launch orbital missions, build an expandable station, and explore its interiors.
- Carry out lunar missions, establish a base, and use ground vehicles and resource logistics.
- Play with progression, recipes, machine controls, and multiplayer-oriented mission workflows.

All vehicle, energy, timing, and flight behavior is a fictional gameplay abstraction, not an engineering simulator. No official affiliation with Mekanism or real-world aerospace companies is implied.

## Requirements and builds

- Minecraft Java Edition 1.20.1 (purchased separately).
- Forge 47.4.28; Java Development Kit 17.
- Mekanism and its Generators, Additions, and Tools modules, 10.4.16.80.
- Mekanism: More Machine 1.2.1 for 1.20.1.
- JEI is optional at runtime.

The tracked dependency versions and their hashes are listed in [nube/dependencias.sha256](nube/dependencias.sha256). Third-party credits and license notices: [Entrega/Creditos.md](Entrega/Creditos.md).

From the repository root, on Linux with JDK 17:

```bash
bash nube/verificar.sh
```

The script checks the bundled dependencies, builds the Forge JAR, and runs the server GameTests. The initial build requires network access. The build output is in `forge/build/libs/`. You can also compile on Windows from `forge` with `gradlew.bat --console plain clean build runGameTestServer`.

## Status and testing

The development baseline passed a GitHub Actions build and server GameTest run before this clean public snapshot. The public snapshot has the same gameplay code; it removes private documentation and updates licensing and public-facing text. This is an early development version; visual client performance, every multiplayer configuration, and saved-world compatibility are not exhaustively tested. Back up your world first.

- [Gameplay and installation guide (Spanish)](Entrega/LEEME.md)
- [Machines and recipes](Entrega/Maquinas.md)
- [Verification notes](Entrega/Verificacion.md)
- [Contribution guide](CONTRIBUTING.md)

## Licensing

The original addon code and original project-authored resources are available under the [MIT License](LICENSE). Third-party components remain under their own licenses; see [NOTICE.md](NOTICE.md) and [third-party credits](Entrega/Creditos.md). Minecraft itself is not included.

## Español

Mekanism Orbital es un complemento independiente de industria espacial, logística y exploración lunar para Minecraft Java. Está en desarrollo. La versión 0.1.4 incluye misiones orbitales, una estación ampliable y exploración lunar. Las proporciones, recursos y maniobras son reglas de juego. Consultá la guía, compilación y pruebas enlazadas arriba.

