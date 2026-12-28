# DeepDive

<div align="center">
  <img src="https://github.com/user-attachments/assets/1f67b4c2-0a48-4126-b398-72745bf981b4" alt="DeepDive logo" width="280">
</div>

DeepDive is an Android voice-assistant prototype that turns spoken natural-language requests into supported device actions. It combines AI-provider integrations with Android Accessibility Services; actions depend on the app's current supported-action implementation and the permissions granted by the user.

![DeepDive app preview](https://github.com/user-attachments/assets/1f67b4c2-0a48-4126-b398-72745bf981b4)

## Features

- Voice input for natural-language commands.
- Groq and Google Gemini provider integrations, configured with your own API key.
- Command planning and validation before supported actions are executed.
- Android Accessibility Service and floating assistant interface for device interaction.
- Local command history and app preferences.

## Technology

- Kotlin and Android SDK
- Jetpack Compose and Material 3
- Android Speech Recognizer and Accessibility Services
- Groq and Google Gemini APIs
- Room, DataStore, and Kotlin Coroutines

## Requirements

- Android Studio with JDK 17 and Android SDK 35 configured.
- Android 8.0 (API 26) or newer for a device or emulator.
- An internet connection and a personal API key for the selected AI provider.
- User-granted permissions for speech input, accessibility actions, and overlay features as requested by the app.

The project uses Android Gradle Plugin 8.6.1 and does not currently include a Gradle Wrapper. Configure a compatible Gradle 8.7 installation in Android Studio before syncing.

## Build and run

1. Clone this repository and open its root directory in Android Studio.
2. Configure Gradle 8.7 and JDK 17, then sync the project.
3. Connect an Android 8.0+ device or start an emulator and run the `app` configuration.
4. In the app, configure your own provider key and grant only the permissions needed for the features you use.

## Privacy and permissions

DeepDive requests accessibility and overlay capabilities to carry out supported device actions. AI requests are sent to the provider you configure. Avoid using the agent with sensitive content unless you are comfortable sharing the relevant request with that provider, and review the provider's terms and privacy policy.

## Project status

The app version is **1.0.3** and the project is under development. The repository includes unit tests for command parsing and validation, agent-session behavior, greeting logic, and Groq response parsing.

## Potential next steps

- Add the Gradle Wrapper to make local builds more reproducible.
- Document supported actions and add a short, current demo for the end-to-end flow.
- Expand automated coverage for provider errors and device-permission edge cases.

## Feedback

Please report bugs or suggestions through [GitHub Issues](https://github.com/girigabrelu/DeepDive/issues).
