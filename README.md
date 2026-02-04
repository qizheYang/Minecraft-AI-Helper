# AI Command Helper - Minecraft Mod

A Fabric mod that uses OpenAI to generate Minecraft commands from natural language descriptions. Works on any server including Minecraft Realms since it's client-side only!

## Features

- **Natural Language Commands**: Describe what you want in plain English, get Minecraft commands
- **Building Assistant**: Say "build me a small stone house" and get the /fill commands
- **Works on Realms**: Client-side only mod, sends regular commands that any server accepts
- **Preview Commands**: See generated commands before executing them
- **Auto-Execute Option**: Optionally auto-run commands without preview

## Requirements

- Minecraft Java Edition 1.21.1
- Fabric Loader 0.16.0+
- Fabric API
- OpenAI API Key

## Installation

### Building from Source

1. Make sure you have Java 21+ installed
2. Clone/download this repository
3. Run the build:
   ```bash
   ./gradlew build
   ```
4. Find the mod jar in `build/libs/ai-command-helper-1.0.0.jar`
5. Copy the jar to your `.minecraft/mods/` folder

### First-Time Setup

1. Launch Minecraft with Fabric and the mod installed
2. The mod will create a config file at `.minecraft/config/aicommandhelper.json`
3. Edit this file and add your OpenAI API key:
   ```json
   {
     "openaiApiKey": "sk-your-api-key-here",
     "model": "gpt-4o",
     "autoExecute": false,
     "maxCommandsPerRequest": 10
   }
   ```
4. Restart Minecraft or reload the world

## Usage

1. **Press G** (default keybind) to open the AI Command Helper screen
2. Type what you want to do, for example:
   - "Give me 64 diamonds"
   - "Teleport me up 50 blocks"
   - "Build a small stone house with a wooden roof"
   - "Spawn 5 pigs around me"
   - "Make it night time and start raining"
   - "Create a 10x10 platform of glass beneath me"
3. Click "Generate Commands" or press Enter
4. Review the generated commands
5. Click on a command to select it, then:
   - "Execute Selected" - runs just that command
   - "Execute All" - runs all commands in order

## Example Prompts

| Prompt | Generated Commands |
|--------|-------------------|
| "Give me full diamond armor" | `/give @s diamond_helmet`, `/give @s diamond_chestplate`, etc. |
| "Build a 5x5 cobblestone floor" | `/fill ~-2 ~-1 ~-2 ~2 ~-1 ~2 cobblestone` |
| "Make a glass dome" | Series of `/fill` commands creating a dome shape |
| "Light up the area" | `/fill ~-5 ~ ~-5 ~5 ~ ~5 torch` or similar |

## Configuration Options

Edit `.minecraft/config/aicommandhelper.json`:

- **openaiApiKey**: Your OpenAI API key (required)
- **model**: OpenAI model to use (default: "gpt-4o", can use "gpt-3.5-turbo" for cheaper)
- **autoExecute**: If true, commands run automatically without preview (default: false)
- **maxCommandsPerRequest**: Maximum commands to generate per request (default: 10)
- **systemPrompt**: The instructions given to the AI (advanced users can customize)

## Keybinds

- **G**: Open AI Command Helper (can be changed in Minecraft Controls settings)

## Permissions

Since this mod sends regular chat commands, you need:
- **Singleplayer**: Works automatically (you have all permissions)
- **Realms**: You need to be the realm owner or have operator permissions
- **Servers**: You need operator permissions for most commands

## Troubleshooting

### "No API key configured"
Edit the config file and add your OpenAI API key.

### Commands not executing
Make sure you have the necessary permissions on the server. Most commands require operator status.

### "API error: 401"
Your API key is invalid. Check that you copied it correctly.

### "API error: 429"
You've hit OpenAI's rate limit. Wait a moment and try again.

## Building Structures

The AI is trained to use efficient commands for building. For complex structures:

1. Be specific about dimensions ("10 blocks wide, 5 blocks tall")
2. Specify materials ("stone walls, oak wood roof")
3. Mention features ("with windows and a door")

Example: "Build a medieval watchtower, 4x4 base, 15 blocks tall, stone brick walls, battlements on top"

## License

MIT License - Feel free to modify and share!

## Credits

- Built with [Fabric](https://fabricmc.net/)
- AI powered by [OpenAI](https://openai.com/)
