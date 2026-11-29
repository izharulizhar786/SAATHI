# SAATHI — Pitch deck outline (turn into PDF)

## 1. Problem
Many elderly people and first-time smartphone users struggle with digital tasks because instructions are complex, text-heavy, and often not available in the language they are comfortable speaking.

## 2. Target users
- Elderly smartphone users
- First-time smartphone users
- People who prefer Hindi/Hinglish voice guidance

## 3. Solution
SAATHI is a voice-first digital companion. Users can ask in Hindi/Hinglish/English, receive simple step-by-step explanations, and listen to the answer.

## 4. Core demo flow
A user asks how to send a WhatsApp message. SAATHI explains the steps in simple language. The user then asks about OTP safety and receives a clear warning not to share OTPs, UPI PINs, or passwords.

## 5. Dependencies
- Android phone and Android Speech Recognition / Text-to-Speech
- Internet connection
- SAATHI FastAPI backend
- Gemini API key and an accessible Gemini model
- Python 3.12 or Docker for backend deployment

## 6. Launch plan
- Pilot with a small group of elderly and first-time smartphone users
- Observe where they get stuck and simplify prompts
- Add local-language support based on user testing
- Add verified task guides and accessibility improvements
- Deploy backend with monitoring and secure secret management

## 7. Limitations and trust
The current prototype guides users; it does not execute financial transactions, send messages, or control phone settings. Users should verify critical information with official sources.
