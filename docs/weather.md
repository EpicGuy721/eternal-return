# Local weather

In the overworld, weather is local: rain and thunder come as storms that form, drift with the wind and break up, instead of the same weather everywhere at once. Other dimensions keep vanilla's. Code: `com.eternalreturn.weather` (server and shared), `com.eternalreturn.client.weather` (what players see). Settings: the `weather` section of `config/eternalreturn.json`.

## Storms

- A storm is a patch of rain (snow where the biome is cold) about 220 to 740 blocks across, round but with a ragged edge. It rains hardest in its middle six tenths and thins out gradually from there to nothing 40 blocks past its edge, so walking out of one the rain eases off over a hundred blocks or more. It builds up over its first minute, holds, and dies away over its last; it lasts 5 to 15 minutes.
- Storms form upwind of players, 500 to 1,400 blocks off, so they come over. Each player has about `stormsNearPlayers` (3) storms within 1,600 blocks over the wettest country (jungles, swamps, the sea, rivers, taigas), fewer over ordinary country, and very few over deserts, savannas and badlands, where storms also weaken and wear out twice as fast. Storms far from every player (4,000 blocks) go.
- A storm drifting into wetter or drier country strengthens or weakens over several seconds.
- About a quarter are thunderstorms (`thunderstormChance` 0.25), more over wet country. Lightning strikes only inside thunderstorms, two and a half times as often there as vanilla's thunder does everywhere.
- A thunderstorm over snow is a blizzard (`blizzards`): no lightning, snow piling up four times as fast, and thick snow driven sideways with fog closing in to about 24 blocks.

## Wind

The wind blows from one direction across the world, turning slowly and changing strength every couple of minutes, between 1 and 3 blocks a second. Storms move with it, and so do the clouds; it slants the rain a little and the snow a lot, a blizzard's most (at most 45 degrees), each sheet leaning upwind from where it lands, and stopping where the ground upwind is in the way, so none slants through blocks into a hole (`windyRain`).

On top of that steady wind (code: `Wind`, the same on the server and in every player's game, without being sent):

- It blows in gusts, up to twice as strong, every so often, with windier and calmer spells a few minutes long and a little flutter.
- It picks up as a storm comes near (from 160 blocks beyond its edge) and blows harder inside one: up to 2.2 times in a thunderstorm, more in a blizzard.
- It is stronger up high (0.7 times well below sea level, up to 1.8 times high in the mountains), a little stronger by day than by night, stronger over the sea, beaches, mountains and open country (plains, savannas, deserts, badlands, snowy land) and weaker in forests, jungles, taigas and swamps.
- The Nether and the End have a lighter wind of their own that wanders with the time (`netherWind`, `endWind`), as does the overworld with vanilla's weather.
- Shelter is how much sky a spot sees and how far the air upwind is clear of solid blocks: indoors, underground, in woods or behind a wall the wind is quieter and windmills turn slower.

What follows the wind:

- **Sounds** (`windSounds`): kept quiet and occasional. No wind is heard in calm weather; once the wind is properly up, a soft breeze rises and falls with its gusts (silent in the lulls), a low howl joins it only when the wind is strong (storms, high places, blizzards), and now and then a strong gust is heard coming from upwind. All quieter where the camera is sheltered (indoors, in woods, behind a wall, underground) and under water, at the Weather volume. The clips are made by `tools/wind/build_wind.py`.
- **Drifting** (`windDrift`): falling maple leaves and cherry petals drift with it, and Particle Rain's rain, snow and dust blow its way (with Particle Rain installed).
- **WindLink** (an optional client mod, in the owner's pack): its wind is held to blow the same way, so Euphoria Patches' swaying grass and leaves, Particle Rain and WindLink's own leaves, dust and smoke all go with the storms and clouds (README, compatibility notes).
- **Wind vane** (crafted from four iron ingots over a smooth stone slab: ` I `, `III`, ` S `): its arrow turns into the wind, swinging a little, more in a strong wind. It gives a redstone signal of 15 when the wind blows the way its base's tongue points (the way its placer faced), less as the wind turns away (about 11 an eighth of a turn off), and 0 from the side, from behind or with no wind.
- **Windmill** (four wool, four sticks and planks: `WSW`, `SPS`, `WSW`): its sails face its placer and spin faster the harder the wind blows there. Its redstone signal is the wind's strength there, 0 to 15, less where it is sheltered: a breeze low on the plains gives a few, more in a storm, high up or on the coast, and a blizzard on a mountain up to 15.
- Both update their signal once a second, like a daylight detector, and give no signal while the weather stands still (`doWeatherCycle` off).

## What rain does

Everything that asks whether it rains at a spot asks the storms there: undead and vampires burning by day, fire going out and spreading, crops growing faster in the rain, farmland, cauldrons filling, snow piling up, fishing (fish that bite in the rain or in thunder), bees staying in the hive, endermen, tridents with Riptide, slimes turning up in the rain at night, Channeling. Nothing rains above the clouds.

## What players see

Each player's game is told of the storms near them every second, and eases each storm's strength and the wind toward what it is told, so neither jumps; a storm it is no longer told of fades out over a few seconds. The sky and clouds darken as a storm comes near (from 160 blocks beyond its edge), rain falls on them only inside one, and the rain of a storm a short way off can be seen falling, out to 32 blocks (16 on fast graphics).

Rain is fainter where a storm is weaker. Snow is not: a weaker or fading snowstorm has fewer flakes, spread evenly and each as bright (copies of the snow texture with a share of its flakes taken out, made from whatever snow texture the resource packs give), and a blizzard has up to three sheets of flakes in each column. Each sheet of snow falls at its own pace, slants a little more or less, has bigger or smaller flakes and flutters sideways (less in a blizzard). The flakes are fixed to the world's heights and each sheet turns smoothly to face the camera, so walking and jumping don't jolt them, and sheets fade out at their ends rather than stopping at a line.

## Commands

- `/weather rain` and `/weather thunder` make a storm where the command is run (at the world spawn from the console or another dimension), raining within seconds, for the time given.
- `/weather clear` clears every storm and keeps new ones from forming for the time given.
- `/eternalreturn weather` lists the storms within 3,200 blocks: how big, how strong, and where, and the wind.
- With the `doWeatherCycle` game rule off, storms and the wind stand still.

## Settings (`weather` in the config)

| Setting | Default | |
|---|---|---|
| `localWeather` | true | Off: vanilla's weather. |
| `stormsNearPlayers` | 3.0 | Storms within 1,600 blocks of each player over the wettest country. |
| `thunderstormChance` | 0.25 | The share of storms that thunder. |
| `blizzards` | true | Thunderstorms over snow become blizzards. |
| `windyRain` | true | The wind slants the rain and snow and drifts the clouds. |
| `overworldWind` | 1.0 | How strong the wind is in the overworld (and other dimensions), times its usual. 0: none. |
| `netherWind` | 0.4 | The Nether's wind, times the overworld's usual. |
| `endWind` | 0.6 | The End's wind, times the overworld's usual. |
| `windSounds` | true | The wind can be heard (each player's own setting). |
| `windDrift` | true | Falling leaves and petals and Particle Rain's particles drift with the wind (each player's own setting). |

## Tests

`WeatherTests` (batches `weather` and `weather_command`): rain and thunder only under a storm, the sky darkening beyond it; drifting and ageing; how rainy each kind of country is; blizzards over snow; the weather check fishing and Channeling use; saving storms and sending them to players; `/weather` and other code setting the weather. Tests that need rain put a storm over themselves (`Weathers`). `WindTests` (batches `wind` and `wind_blocks`): gusts, storms, height, dimensions, shelter, and the vane's and windmill's signals.
