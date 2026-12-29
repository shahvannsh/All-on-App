# First build: step by step (Windows)

**Easiest way:** double-click `build_debug.bat` in this folder. It uses Android Studio's Java, creates `local.properties` if it is missing, builds, and tells you the result. If it fails, send me the file **build_errors.txt** (or **build_log.txt** if that one is empty).

Note: the script was written on another system and could not be run on Windows here. If it misbehaves, use the manual way below.

## Manual way in Android Studio
1. File > Settings > Build, Execution, Deployment > Build Tools > Gradle: set **Gradle JDK** to **jbr-21** (not Java 25).
2. Terminal tab at the bottom, in the project folder: `.\gradlew assembleDebug` (PowerShell needs the `.\`).
3. Wait for **BUILD SUCCESSFUL** (first time: 3 to 10 minutes). The app is `app\build\outputs\apk\debug\app-debug.apk`.
4. To run on your phone: turn on USB debugging, plug it in, press the green Run button.

## Errors seen so far and what they mean
| You see | Meaning | Fix |
|---|---|---|
| `IllegalArgumentException: 25.0.3` or "Incompatible Gradle JVM version" | Gradle is running on Java 25, which this Gradle cannot read | Gradle JDK = jbr-21 (see above), or use build_debug.bat |
| "SDK location not found" | No `local.properties` | build_debug.bat creates it, or open the project once in Android Studio |
| `Task 'j' is ambiguous` | Something sent the letter j to Gradle (a stray run setting) | Use Build > Make Project, or the Terminal command; clear Settings > Build > Compiler > Command-line options |
| `gradlew : The term 'gradlew' is not recognized` | PowerShell needs `.\` | `.\gradlew assembleDebug` |
| Lines starting with `e: file:///...` | Real code errors | Send them to Claude |

## Optional keys (the app builds without them)
Put these in `local.properties` (never share that file): `GOOGLE_WEB_CLIENT_ID=...` (Google sign-in, see GOOGLE_SIGNIN_SETUP.md) and `GOOGLE_WEATHER_KEY=...` (Google weather, see GOOGLE_WEATHER_SETUP.md).
