# Yappin' Heads

[![Modrinth](https://img.shields.io/badge/Modrinth-Available-00AF5C?logo=modrinth&logoColor=white)](https://modrinth.com/mod/yappin-heads)
[![CurseForge](https://img.shields.io/badge/CurseForge-Available-F16436?logo=curseforge&logoColor=white)](https://www.curseforge.com/minecraft/mc-mods/yappin-heads)
[![License: GPL v3](https://img.shields.io/badge/License-GPLv3-blue.svg)](LICENSE)

A [Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat) addon that adds a mouth on your face when you yap.

## Requirements

* **[Simple Voice Chat](https://modrinth.com/plugin/simple-voice-chat)**
* **[Architectury API](https://modrinth.com/mod/architectury-api)**
* **[Fabric API](https://modrinth.com/mod/fabric-api)** *(Fabric only)*

## Features

- A mouth on your skin's face that stretches with how loud you're talking.
- Pick your mouth, its position and how far it stretches in the menu (**Y** by default).
- Add your own mouths by dropping PNGs into `config/yappinheads/mouths/textures/`.
- With the mod on the server, players see each other's mouths and can save ones they like. Per player, you can show their mouth, a random one of yours, or none.

## Config

Each mouth in `textures/` has a matching file in `config/yappinheads/mouths/settings/`, created automatically. Mouths can be up to 8×12 pixels.

- `fixed_top_rows` / `fixed_bottom_rows` - rows that keep their size while the rest of the mouth stretches (e.g. teeth, tongue).
- `offset` - moves the mouth sideways in half-pixel steps, positive is right.

## License

This project is licensed under the [GNU General Public License v3.0](LICENSE).

## Contact

I'm open to modding commissions. Contact me on Discord at **strikey5852** or join my [server](https://discord.com/invite/JWjzKcjCnS).
