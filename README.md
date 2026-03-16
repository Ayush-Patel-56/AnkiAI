# AnkiAI 🧠⚡

AnkiAI is a modern Android bridge between **Gemini AI** and **AnkiDroid**. It empowers users to generate high-quality, smart flashcards from simple text or URLs and audit their existing decks using AI-powered improvement suggestions.

## ✨ Features

- **AI Flashcard Generation**: Convert any study material (text, lists, or even URLs) into structured Anki flashcards instantly using Gemini 2.5 Flash.
- **Smart Material Design**: A beautiful, premium UI following Material 3 guidelines with smooth animations and dark mode support.
- **Deck Auditing**: Analyse your existing AnkiDroid decks for quality, duplicates, and missing concepts.
- **Direct AnkiDroid Integration**: One-tap saving to your AnkiDroid app via the official ContentProvider API.
- **Secure Key Management**: Keep your API keys safe with local property injection.

## 🚀 Getting Started

### Prerequisites

1.  **AnkiDroid**: You must have the [AnkiDroid app](https://play.google.com/store/apps/details?id=com.ichi2.anki) installed on your device.
2.  **API Key**: Obtain a free Gemini API key from the [Google AI Studio](https://aistudio.google.com/app/apikey).

### Configuration

To protect your API key, AnkiAI uses a `local.properties` setup:

1.  Clone the repository.
2.  Open the project in Android Studio.
3.  Add your API key to your `local.properties` file in the root directory:
    ```properties
    gemini.api.key=YOUR_API_KEY_HERE
    ```
4.  Build and Run!

### Enabling AnkiDroid Integration

For the "Save All" feature to function, you must enable API access in AnkiDroid:
1.  Open **AnkiDroid**.
2.  Go to **Settings** > **Advanced**.
3.  Enable **"Allow third-party API access"**.

## 🛠️ Built With

- **Kotlin** - Primary programming language.
- **Gemini 2.5 Flash** - State-of-the-art AI for language processing.
- **Coroutines & LifecycleScope** - For smooth, non-blocking background operations.
- **OkHttp & Gson** - For robust networking and JSON handling.
- **ViewBinding** - For type-safe UI interactions.

## 📜 License

This project is for educational and personal productivity use. Handle your API usage responsibly according to Google's terms of service.
