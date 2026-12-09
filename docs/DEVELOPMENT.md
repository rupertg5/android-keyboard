# Development workflow

Windows checkout: `C:\Dev\AndroidKeyboard`.

Use Android Studio JBR, Android SDK 35 and NDK 28.2.13676358. In PowerShell, if Java is not configured:

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

```powershell
git -c http.proxy= -c https.proxy= pull --ff-only
git -c http.proxy= -c https.proxy= submodule update --init --recursive
.\gradlew.bat assembleUnstableDebug -PdevArm64Only=true --console=plain
.\gradlew.bat installUnstableDebug -PdevArm64Only=true --console=plain
```

Test normal typing, swipe and predictions after each change. Keep logs and local caches out of commits. Do not uninstall the original FUTO keyboard. Use feature branches for substantial experiments; record implemented, compiled, tested and validated states separately.
