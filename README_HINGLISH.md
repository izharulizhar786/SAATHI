# SAATHI — Hackathon-ready starter project

**Track positioning:** Everyday Access for All  
**Core idea:** A voice-first AI digital companion that helps elderly people and first-time smartphone users understand everyday digital tasks in simple Hindi/Hinglish/English.

## What is included
- Android app (Kotlin + Jetpack Compose)
- Voice input using Android Speech Recognizer
- Spoken replies using Android Text-to-Speech
- Text chat with short conversation history
- FastAPI backend calling Gemini through the official REST `generateContent` endpoint
- Dockerfile and Docker Compose
- Windows backend launcher
- API key kept on the backend, not inside the Android APK

## Important: API key safety
The API key shown in earlier screenshots must be revoked in Google AI Studio. Create a new key and keep it private. Do not put it in Kotlin code, GitHub, screenshots, or the Android APK.

## Run the backend on Windows
1. Install **Python 3.12 (64-bit)**.
2. Open `backend` folder.
3. Double-click `start_backend_windows.bat`.
4. On first run, the script creates `.env` and opens it in Notepad.
5. Put your new key after `GEMINI_API_KEY=`. Save and close Notepad.
6. Double-click `start_backend_windows.bat` again.
7. Keep the PowerShell window open. Backend listens on port 8000.

Test backend on laptop:
- Open `http://127.0.0.1:8000/health`
- Open `http://127.0.0.1:8000/docs`
- In Swagger, POST `/chat` with:
```json
{
  "message": "Photosynthesis ko simple Hindi mein samjhao",
  "history": [],
  "language": "hi-IN"
}
```

## Connect Android app to backend
### If using Android Emulator
Default URL is `http://10.0.2.2:8000`.

### If using a real Android phone
1. Laptop and phone must be on the same Wi-Fi/hotspot.
2. On Windows PowerShell, run `ipconfig`.
3. Under **Wireless LAN adapter Wi-Fi**, find **IPv4 Address** (example `192.168.31.72`).
4. In SAATHI app, tap Settings and enter `http://YOUR-LAPTOP-IP:8000` (example `http://192.168.31.72:8000`).
5. If Windows Firewall asks, allow Python on Private networks.
6. Keep backend PowerShell running.

## Build Android APK
1. Open this folder in Android Studio (select the folder containing `settings.gradle.kts`).
2. Wait for Gradle Sync.
3. If prompted, install Android SDK Platform 35 and use JDK 17.
4. Select Build > Build Bundle(s) / APK(s) > Build APK(s).
5. APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Troubleshooting
- **Connection refused:** backend is not running, URL/IP is wrong, or Windows Firewall blocked port 8000.
- **504 timeout:** backend reached Gemini but Gemini did not answer in time. Check internet, key/project access, model availability and quota. The backend returns a more specific error for HTTP errors.
- **401/403 from Gemini:** key/project permission issue. Create/check key in Google AI Studio.
- **429:** quota/rate limit. Wait or check current project limits.
- **Physical phone can't connect:** use laptop Wi-Fi IPv4 address, not `127.0.0.1` or `10.0.2.2`.

## Hackathon demo: one reliable core flow
1. Start backend and connect phone.
2. Select Hindi/Hinglish.
3. Tap mic and ask: "Mujhe WhatsApp par apne bete ko message bhejna hai, simple steps batao."
4. Show SAATHI giving clear, safe, step-by-step guidance.
5. Ask a second general question such as "OTP kisi ko dena safe hai?" and show safety-first response.

**Honest demo note:** SAATHI explains and guides. This starter app does not automatically send WhatsApp messages, place calls, access banking, or control the phone.

## Before submitting
- Test on the actual phone with the final backend URL.
- Replace screenshots in the pitch deck with genuine app screenshots.
- Publish source to a public GitHub repository only after removing `.env`, keys, local machine files and personal data.
- Record a YouTube demo within the event's time limit.
- Create the required PDF pitch deck with problem, target users, dependencies and launch plan.
- Do not claim unimplemented features.

## Model note
The default backend model is configurable with `GEMINI_MODEL` in `.env`. Model access, free-tier quotas and pricing can change; check Google AI Studio and official Gemini API documentation for the project before demo day.

## Run the SAATHI web demo with Docker Compose (from repository root)

1. Install Docker Desktop and start it.
2. Open a terminal in the cloned SAATHI repository root (the folder containing `docker-compose.yml`).
3. Start the app:

```bash
docker compose up --build
```

4. Open `http://localhost:8000` for the SAATHI web interface.
5. Open `http://localhost:8000/health` for the backend health check.
6. To enable live AI replies, set `GEMINI_API_KEY` in your terminal environment before starting Compose. Keep the key private; never commit it to GitHub. Without a key, the web interface still loads and clearly explains that AI chat is not configured.

The web demo supports typed Hindi/Hinglish/English questions, optional browser speech input where supported, and spoken replies where browser text-to-speech is available. It provides guidance only; it does not automatically send messages, place calls, make payments or control the phone.

Stop with `Ctrl+C`; optionally run `docker compose down`.
