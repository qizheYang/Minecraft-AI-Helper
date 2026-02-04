# AI Command Helper - Complete Installation & Usage Guide

A Minecraft Fabric mod that uses AI (OpenAI, Claude, Gemini, or OpenRouter) to generate and execute Minecraft commands from natural language. Works on any server including Minecraft Realms!

## Table of Contents
1. [Requirements](#requirements)
2. [Installation](#installation)
3. [Getting an API Key](#getting-an-api-key)
4. [First-Time Setup](#first-time-setup)
5. [Usage Guide](#usage-guide)
6. [Advanced Features](#advanced-features)
7. [Troubleshooting](#troubleshooting)
8. [For Developers](#for-developers)

---

## Requirements

### System Requirements
- **Java**: Version 21 or higher
- **Minecraft**: Java Edition 1.21.11 (Mounts of Mayhem update)
- **Mod Loader**: Fabric Loader 0.16.0+
- **API**: Fabric API 0.141.1+1.21.11

### API Key (choose one)
- OpenAI API key (recommended) - https://platform.openai.com/api-keys
- Anthropic API key (Claude) - https://console.anthropic.com/
- Google AI API key (Gemini) - https://makersuite.google.com/app/apikey
- OpenRouter API key (access to many models) - https://openrouter.ai/keys

---

## Installation

### Step 1: Install Fabric Loader

1. Go to https://fabricmc.net/use/installer
2. Download the installer for your operating system
3. Run the installer:
   - Select "Client"
   - Select Minecraft version: **1.21.11**
   - Click "Install"
4. Close the installer

### Step 2: Install the Mods

**Locate your mods folder:**
- **Windows**: `%appdata%\.minecraft\mods\`
  - Press `Win+R`, type `%appdata%\.minecraft\mods`, press Enter
- **macOS**: `~/Library/Application Support/minecraft/mods/`
  - In Finder, press `Cmd+Shift+G`, paste the path
- **Linux**: `~/.minecraft/mods/`

**Copy these files to the mods folder:**
1. `ai-command-helper-1.0.0.jar` (this mod)
2. `fabric-api-0.141.1+1.21.11.jar` (download from https://modrinth.com/mod/fabric-api)

### Step 3: Launch Minecraft

1. Open Minecraft Launcher
2. Click the profile dropdown (near Play button)
3. Select **"fabric-loader-1.21.11"**
4. Click **Play**

---

## Getting an API Key

### Option 1: OpenAI (Recommended)
**Cost**: ~$0.01-0.03 per request with GPT-4o-mini

1. Go to https://platform.openai.com/signup
2. Create an account or sign in
3. Go to https://platform.openai.com/api-keys
4. Click "Create new secret key"
5. Copy the key (starts with `sk-`)
6. Add payment method at https://platform.openai.com/account/billing

### Option 2: Anthropic (Claude)
**Cost**: ~$0.01-0.05 per request

1. Go to https://console.anthropic.com/
2. Create an account
3. Go to API Keys section
4. Create a new key
5. Copy the key (starts with `sk-ant-`)

### Option 3: Google (Gemini)
**Cost**: Free tier available!

1. Go to https://makersuite.google.com/app/apikey
2. Sign in with Google account
3. Click "Create API Key"
4. Copy the key

### Option 4: OpenRouter (Many Models)
**Cost**: Varies by model, some free options

1. Go to https://openrouter.ai/
2. Create an account
3. Go to https://openrouter.ai/keys
4. Create a new key
5. Copy the key (starts with `sk-or-`)

---

## First-Time Setup

1. **Join a world** (singleplayer or multiplayer)
2. The **Setup Screen** will appear automatically
3. **Select your AI provider** from the dropdown
4. **Enter your API key** in the text field
5. Click **"Fetch Models"** to see available models
6. **Select a model** from the list (click to select)
   - Recommended: `gpt-4o-mini` (fast & cheap) or `gpt-4o` (best quality)
7. Click **"Save & Continue"**

---

## Usage Guide

### Basic Controls
| Key | Action |
|-----|--------|
| **G** | Open AI Command Helper |
| **H** | Open Settings |
| **Enter** | Send prompt / Execute selected command |
| **↑/↓** | Navigate commands |
| **Scroll** | Scroll through command list |
| **Esc** | Close screen |

### Example Prompts

**Giving Items:**
- "Give me 64 diamonds"
- "Give me full netherite armor"
- "Give me a stack of golden apples"

**Teleportation:**
- "Teleport me up 100 blocks"
- "Tp me to 0 64 0"
- "Teleport me to the nearest stronghold" (uses /locate then /tp)

**Building:**
- "Build a 10x10 glass floor under me"
- "Create a small stone house"
- "Make a 5 block tall cobblestone wall in front of me"

**World Control:**
- "Make it night time"
- "Start a thunderstorm"
- "Set my gamemode to creative"

**Spawning:**
- "Spawn 10 pigs around me"
- "Summon a charged creeper"
- "Spawn a villager that trades diamonds"

### Understanding the Output

After generating commands, you'll see:
- **Green text**: Commands ready to execute
- **Yellow text**: Instructions/comments from AI
- **Orange text**: Commands with placeholders (need coordinates)

### Executing Commands

1. **Execute Selected**: Runs only the highlighted command
2. **Execute All**: Runs all commands sequentially
   - For `/locate` commands, coordinates are captured automatically
   - Subsequent `/tp` commands use the captured coordinates

---

## Advanced Features

### Sequential Command Execution
When you ask for something like "tp me to nearest stronghold", the mod will:
1. Generate `/locate structure stronghold`
2. Generate `/tp @s <X> <Y> <Z>`
3. Execute `/locate` first
4. Capture the coordinates from chat output
5. Automatically fill in and execute the `/tp` command

### Multi-Step Building
The AI can generate multiple `/fill` commands for complex structures:
- "Build a medieval tower" → Multiple fill commands for base, walls, roof

### Smart Context
The mod sends your current position, facing direction, and dimension to the AI, so it can generate position-relative commands.

---

## Troubleshooting

### "No API key configured"
- Press H to open settings
- Enter your API key
- Click Save & Continue

### "API error: 401"
- Your API key is invalid
- Check you copied the entire key
- Make sure there are no extra spaces

### "API error: 429"
- Rate limit exceeded
- Wait a moment and try again
- Consider upgrading your API plan

### "API error: 402" or "insufficient_quota"
- No credits remaining
- Add payment method to your API account
- Or use a free provider like Google Gemini

### Commands not executing
- Make sure you have operator permissions
- In singleplayer, open to LAN with cheats enabled
- On servers, you need /op or equivalent permissions

### Mod not loading
- Verify you have Fabric Loader (not Forge)
- Check Minecraft version is exactly 1.21.11
- Ensure Fabric API is in the mods folder
- Check for error messages in the launcher

### Game crashes on startup
- Remove other mods to test compatibility
- Check the crash report in `.minecraft/crash-reports/`
- Ensure Java 21+ is installed

---

## For Developers

### Building from Source

```bash
# Clone the repository
git clone <repository-url>
cd minecraft_ai

# Build the mod
./gradlew build

# Find the output
ls build/libs/
# → ai-command-helper-1.0.0.jar
```

### Project Structure

```
minecraft_ai/
├── src/main/java/com/aicommandhelper/
│   ├── AICommandHelperClient.java  # Main entry point
│   ├── ConfigManager.java          # Config handling
│   ├── OpenAIClient.java           # AI API client
│   ├── AIPromptScreen.java         # Main UI
│   ├── SetupScreen.java            # Settings UI
│   ├── CommandExecutor.java        # Sequential execution
│   └── mixin/
│       └── ChatMessageMixin.java   # Chat capture
├── src/main/resources/
│   ├── fabric.mod.json             # Mod metadata
│   ├── aicommandhelper.mixins.json # Mixin config
│   └── assets/aicommandhelper/
│       └── lang/en_us.json         # Translations
├── build.gradle                    # Build config
└── gradle.properties               # Version config
```

### Adding a New AI Provider

1. Add provider enum to `ConfigManager.java`
2. Implement API call in `OpenAIClient.java`
3. Add provider selection UI in `SetupScreen.java`
4. Update model fetching for the new provider

### Configuration File

Location: `.minecraft/config/aicommandhelper.json`

```json
{
  "provider": "openai",
  "openaiApiKey": "sk-...",
  "anthropicApiKey": "",
  "googleApiKey": "",
  "openrouterApiKey": "",
  "model": "gpt-4o-mini",
  "autoExecute": false,
  "maxCommandsPerRequest": 10
}
```

---

## License

MIT License - Free to use, modify, and share!

## Credits

- Built with [Fabric](https://fabricmc.net/)
- AI powered by OpenAI, Anthropic, Google, and OpenRouter
