<p align="center">
  <img src="modded-votifier-logo.png" alt="Votifier Streaks" width="150">
</p>

<h1 align="center">Votifier Streaks</h1>

<p align="center">
  A server-side NeoForge 1.21.1 mod that receives votes from server list websites, runs commands for them,
  and gives players a <b>vote streak</b> with daily and special rewards in a chest menu.<br>
  Fork of <a href="https://github.com/uberswe/votifier">Modded Votifier</a> by uberswe (MIT).
</p>

---

## Contents

1. [What it does](#what-it-does)
2. [Installation](#installation)
3. [Connecting your voting sites](#connecting-your-voting-sites)
4. [Configuration (`config.json`)](#configuration-configjson)
5. [Vote commands: `instant` vs `when_player_online`](#vote-commands-instant-vs-when_player_online)
6. [Streaks and rewards](#streaks-and-rewards)
7. [The streak menu](#the-streak-menu)
8. [Commands and permissions](#commands-and-permissions)
9. [Files and data](#files-and-data)
10. [Migrating from Modded Votifier](#migrating-from-modded-votifier)
11. [Troubleshooting](#troubleshooting)
12. [Building from source](#building-from-source)
13. [License](#license)

## What it does

When a player votes for your server on a server list website, the website sends a signed vote to a port on your
server (the "Votifier" protocol, v1 and NuVotifier v2 are supported). This mod:

1. **Saves the vote and the player's streak immediately** to a local file, whether the player is online or not.
2. Runs your **`instant` commands** right away (for example a server-wide announcement).
3. Runs your **`when_player_online` commands** as soon as the player is online (at once if they already are,
   otherwise on their next login).
4. Counts **one streak day per calendar day** and lets the player collect the reward for each streak day
   through a **chest menu** (`/votestreak`).

The mod runs on the **dedicated server only**. Players do not install anything: the menu is a normal vanilla chest.

| | |
|---|---|
| Minecraft | 1.21.1 |
| Loader | NeoForge 21.1.x |
| Java | 21 |
| Side | Dedicated server only |

## Installation

1. Put `modded-votifierstreaks-neoforge-<version>.jar` into your server's `mods/` folder.
   Download it from the [Releases](../../releases) page.
2. If you used the original Modded Votifier before, **remove its jar** (see [Migrating](#migrating-from-modded-votifier)).
3. Start the server once. The mod creates `config/votifier/` with the config, an RSA key pair and a v2 token,
   and prints the **public key** and the **token** to the server log:

   ```
   [Votifier Streaks] Votifier public key (paste this into your server list website):
   [Votifier Streaks] MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8A...
   [Votifier Streaks] Votifier v2 token: 7ad34912-900d-4eea-bb04-5774d5dc5d12
   [Votifier Streaks] Votifier server started on 0.0.0.0:8192
   ```
4. Stop the server, edit `config/votifier/config.json` (see below), start it again.

> **Always stop the server before editing `config.json`.** The mod rewrites the file every time a vote arrives,
> so edits made while the server runs can be overwritten. There is no reload command; restart to apply changes.

## Connecting your voting sites

Every voting site that supports Votifier asks for the same few values. Enter them in the site's server settings
(usually a "Votifier" section):

| Field on the website | What to enter |
|---|---|
| Votifier host / IP / address | The public IP address or domain of your Minecraft server |
| Votifier port | `8192` (or your `port` from `config.json`). This is **not** the Minecraft port. |
| Public key | The base64 text from the server log, or the contents of `config/votifier/public.pem` (paste only the key, the `-----BEGIN/END-----` lines are not needed) |
| Token (v2 only) | The token from the server log or `token` in `config.json` |

Which version to choose:

- If the site offers **NuVotifier / Votifier v2**, use it: it needs the **token**.
- Otherwise use **Votifier v1**: it needs the **public key**.
- You can give the same key and token to every site.

Network checklist:

- **Open the port.** Allow **TCP 8192** (or your custom port) through the server's firewall and forward it on your router or
  hosting panel to the machine running the server.
- `host` in `config.json` is the address the listener binds to. The default `0.0.0.0` accepts connections from
  everywhere, which is what you want for real voting sites. Use `127.0.0.1` for local testing only.
- The voting site must send the **Minecraft username** of the voter. The mod matches players by username
  (case-insensitive).

How to check it works: after saving the site settings, use the site's "test" button or vote once yourself.
The server log shows:

```
[Votifier Streaks] Received v2 vote from <site name> for player <name>
```

If nothing arrives, the port is not reachable (firewall/port forwarding) or the key/token is wrong.
Wrong signatures are logged as `Invalid v2 vote signature`.

## Configuration (`config.json`)

Location: `config/votifier/config.json`. Missing options are filled with defaults the next time the server starts.

```json
{
  "host": "0.0.0.0",
  "port": 8192,
  "token": "your-generated-token",
  "vote_commands": {
    "instant": [
      "say {player} just voted! Streak: {streak}"
    ],
    "when_player_online": [
      "give {player} minecraft:diamond 1"
    ]
  },
  "streak": {
    "enabled": true,
    "timezone": "Europe/Berlin",
    "notify": true,
    "daily": {
      "name": "Daily reward",
      "icon": "minecraft:bread",
      "commands": ["give {player} minecraft:bread 8"]
    },
    "special": [
      {
        "name": "Streak bonus",
        "icon": "minecraft:diamond",
        "every": 5,
        "commands": ["give {player} minecraft:diamond 3"]
      },
      {
        "name": "One month!",
        "icon": "minecraft:nether_star",
        "day": 30,
        "commands": ["give {player} minecraft:nether_star 1", "say {player} reached a 30 day vote streak!"]
      }
    ]
  }
}
```

| Option | Default | Description |
|---|---|---|
| `host` | `0.0.0.0` | Address the vote listener binds to. |
| `port` | `8192` | TCP port the voting sites connect to. |
| `token` | generated | NuVotifier v2 token. |
| `vote_commands.instant` | `[]` | Commands run the moment a vote arrives. |
| `vote_commands.when_player_online` | one `say` line | Commands that wait for the player to be online. |
| `streak.enabled` | `true` | Turns the streak commands and menu on or off (votes are still recorded). |
| `streak.timezone` | `Europe/Berlin` | Time zone that decides when a voting day starts and ends (any [IANA name](https://en.wikipedia.org/wiki/List_of_tz_database_time_zones), for example `UTC` or `America/New_York`). An invalid name falls back to the server's own time zone. |
| `streak.notify` | `true` | Chat messages when a player votes or joins (see [Streaks](#streaks-and-rewards)). |
| `streak.daily` | bread | The reward every streak day gives. |
| `streak.special` | diamonds every 5th day | Extra rewards for certain streak days. |

All commands run as the **server console** with full permissions. A leading `/` is optional.

## Vote commands: `instant` vs `when_player_online`

Both lists run **once per received vote** (a player who votes on three sites triggers them three times).

| | `instant` | `when_player_online` |
|---|---|---|
| Runs | immediately when the vote arrives | when the player is online: immediately if they are, else at their next login |
| Player offline | **still runs** | waits and is stored until login |
| Good for | announcements, counters, anything that does not need the player in the world | `give`, `tp`, `effect`, anything that targets the player entity |

Because `instant` commands also run while the player is offline, a command like `give {player} ...` does **not** work
there (there is no such player online, the command fails). Use `when_player_online` for items and effects.

Placeholders in both lists:

| Placeholder | Replaced with |
|---|---|
| `{player}` | the voter's username |
| `{streak}` | the player's current streak in days |

Waiting votes are stored in `config.json` under `pendingVotes` and survive restarts.

## Streaks and rewards

**How the streak counts**

- A voting day is a calendar day in `streak.timezone`.
- The **first vote of a day** advances the streak by one. More votes on the same day (for example on other sites)
  still run the vote commands but do not advance the streak.
- Voting on consecutive days builds the streak. **Skipping a whole day** resets it to 1 on the next vote.
  A streak is still alive during the day after the last vote, so a player who voted yesterday can still keep it today.
- Votes are saved when they arrive, so a player never loses a streak because they were offline.

**Rewards**

Reaching a streak day *earns* that day's rewards. They stay in the player's "unclaimed" list until the player claims them
in the menu (or with `/votestreak claim`). Unclaimed rewards are **kept even if the streak breaks later**.

Each earned day grants:

1. the **`daily`** reward, and
2. every **`special`** reward that matches that day.

A `special` reward matches a day when `day` equals the streak day, **or** `every` divides the streak day.
You can use either or both. Examples:

```json
{ "name": "Weekly",  "icon": "minecraft:gold_ingot",  "every": 7,  "commands": ["give {player} minecraft:gold_ingot 5"] }
{ "name": "Day 100", "icon": "minecraft:beacon",      "day": 100,  "commands": ["give {player} minecraft:beacon 1"] }
```

When several specials match one day, all of them are granted. The icon of the last matching one is shown in the menu.

Reward fields:

| Field | Description |
|---|---|
| `name` | Title shown in the menu. |
| `icon` | Item id for the menu icon, for example `minecraft:diamond`. An unknown id falls back to a default icon. |
| `commands` | Console commands run when the reward is claimed. |
| `day` | (special only) exact streak day. |
| `every` | (special only) every n-th streak day. |

Placeholders in reward commands: `{player}`, and `{streak}` / `{day}` (both are the streak day being claimed).
When a player claims several unclaimed days at once, the commands run once for each day.

**Chat notifications** (`streak.notify`): the player gets a message when a vote arrives while they are online,
a reminder on login if they have unclaimed rewards, and a warning on login if they voted yesterday but not yet today.

## The streak menu

`/votestreak` (alias `/streak`) opens a 6 row chest. It is a vanilla container, so no client mod is needed,
and nothing in it can be taken out.

- **Top middle (nether star):** current streak, best streak, total votes and whether the player already voted today.
- **Middle rows:** 27 streak days per page. The item stack size shows the day number (up to 64).
  - green glass pane: claimed
  - glowing reward icon: earned and ready to claim
  - reward icon "Next": the next day to unlock
  - grey item: locked (special days keep their icon and are marked as special)
- **Bottom middle (chest):** claims every earned reward. A barrier means there is nothing to claim.
- **Bottom corners (arrows):** previous / next page of days.

## Commands and permissions

| Command | Who | Description |
|---|---|---|
| `/votestreak`, `/streak` | everyone | Open the streak menu. |
| `/votestreak claim` | everyone | Claim all earned rewards without opening the menu. |
| `/votestreak admin info <player>` | permission level 2 | Show stored streak, best streak, votes and unclaimed days. |
| `/votestreak admin set <player> <days>` | permission level 2 | Set a player's streak (counts as voted today). Does not grant rewards. |
| `/votestreak admin reset <player>` | permission level 2 | Delete all stored streak data of a player. |

The player commands only work for players, not from the console. `admin` works from the console too.

## Files and data

All files are in `config/votifier/`:

| File | Description | Edit it? |
|---|---|---|
| `config.json` | Settings, commands, rewards and waiting votes | yes, with the server stopped |
| `streaks.json` | Streak database: one entry per player (current, best, total votes, last vote day, unclaimed days) | rarely; use the admin commands instead |
| `public.pem` | RSA public key for the voting sites | no |
| `private.pem` | RSA private key. **Keep it secret.** | no |

Back up `streaks.json` if streaks matter to you.
Players are keyed by **lower-case username**, like the waiting votes. If a player changes their Minecraft name,
their streak starts fresh under the new name (an admin can copy the entry in `streaks.json`).

For safety, commands are not run for names that contain characters other than letters, digits, `_`, `.` and `-`.
This stops a forged username from injecting extra command arguments.

## Migrating from Modded Votifier

1. Stop the server and **delete the original Modded Votifier jar** (it uses the same classes and must not run next to this mod).
2. Add this mod's jar.
3. Start the server. The config folder is the same (`config/votifier/`), so your **keys, token and port stay the same**
   and you do not have to change anything on your voting sites.
4. An old flat `"commands": [...]` list is moved to `vote_commands.when_player_online` automatically.
   Add the new `instant` and `streak` sections as you like.

## Troubleshooting

| Problem | Check |
|---|---|
| No `Received ... vote` line in the log | Firewall/port forwarding for the vote port, correct host and port on the website, correct key or token. |
| `Invalid v2 vote signature` | Wrong token on the website. |
| Votes arrive but nothing happens | Are the command lists empty? Do the commands work when typed into the console? |
| `give` in `instant` does nothing | The player was offline. Move player-targeted commands to `when_player_online`. |
| Config edits disappear | The server was running while you edited. Stop the server first. |
| Streak resets unexpectedly | `streak.timezone` decides when the day changes. A whole calendar day without a vote resets it. |
| Menu says streaks are disabled | `streak.enabled` is `false`. |
| `Not running commands for suspicious player name` | The voting site sent a name with unusual characters. |

## Building from source

Requires JDK 21.

```bash
git clone https://github.com/deannator/votifier-streaks.git
cd votifier-streaks
./gradlew build
```

The mod jar is created at `neoforge/build/libs/modded-votifierstreaks-neoforge-<version>.jar`.
`./gradlew test` runs the unit tests of the vote, config and streak logic.

Project layout:

```
common/    pure Java logic: vote server, config, streak database, rewards (unit tested)
neoforge/  NeoForge entry point, chest menu, commands
testtool/  small helper to send test votes
```

## License

MIT, see [LICENSE.txt](LICENSE.txt). Based on [Modded Votifier](https://github.com/uberswe/votifier) by uberswe.
