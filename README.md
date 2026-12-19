NothingAction — Essential & AI Key Remapper

A lightweight, Nothing OS-inspired utility app built by Kashiv Pandit that turns the dedicated hardware button on Nothing Phone (3a) Lite (Essential Key) and Motorola devices (Moto AI Key) into a customizable multi-action trigger with glowing Edge Pill animations and crisp mechanical haptics.

✨ Features

• 3-Way Button Triggers: Assign independent actions to Short Press, Double Press, and Long Press.
• Everyday Quick Actions: Toggle Flashlight, launch Selfie Camera, open UPI QR Scanner, start Voice Memo, Play/Pause Music, cycle Sound Profiles (Ring / Vibrate / Mute), toggle Auto-Rotate, Split Screen, or launch any installed app.
• Nothing-Style Visuals & Haptics: Smooth Edge Pill and Minimal Dot animations with customizable accent colors, vertical height alignment, Left/Right edge positioning (Nothing & Motorola), and custom vibration patterns.
• Google Pay & UPI Auto-Pause: Automatically pauses the Accessibility Service the instant Google Pay, PhonePe, Paytm, CRED, or Indian banking apps open so UPI payments work without security blocks—with a 1-tap notification to re-enable afterward.
• Built-in Setup & Shizuku Guide: Includes an interactive walkthrough and step-by-step instructions to unlock the Essential Key once (Shizuku can be uninstalled right after).

📥 1. How to Download & Install

1. Go to the Releases section on the right side of this GitHub page.
2. Download the latest NothingAction-v1.0.apk file to your phone.
3. Open the downloaded .apk file and tap Settings → Allow from this source if prompted.
4. (Optional) If Google Play Protect shows an unrecognized developer prompt on first install, tap More details → Install anyway.

🔓 2. One-Time Setup: Unlock Your Hardware Key (Using Shizuku)

By default, Nothing OS and Motorola lock the physical button to their built-in AI/Essential apps. Do this one-time setup to free the button—you can completely uninstall Shizuku right after:
1. Install & Start Shizuku:
	• Download Shizuku from the Google Play Store.
	• Enable Developer Options on your phone (Settings → About phone → tap Build number 7 times).
	• Turn ON Wireless Debugging, open Shizuku, pair it, and tap Start.
2. Disable the Default System Lock (1-Time):
	• Open a Shizuku terminal app (like aShell) and run the commands for your phone:
	• For Nothing Phone:bash
pm disable-user --user 0 com.nothing.ntessentialspace
pm disable-user --user 0 com.nothing.ntessentialrecorder
Use code with caution.
	• For Motorola Phones:bash
pm disable-user --user 0 com.motorola.motoai
Use code with caution.
3. Uninstall Shizuku (Safe & Permanent):
	• Once the commands succeed, your button stays unlocked permanently—even after restarting your phone. You can safely uninstall Shizuku and turn OFF Developer Options.

⚙️ 3. How to Enable Controls & Shortcuts

1. Enable Accessibility Service (Full Controls):
	• Open NothingAction, tap the Accessibility prompt (or go to Phone Settings → Accessibility → Downloaded apps → NothingAction), and turn ON the service.
	• Grant Display over other apps if prompted so the glowing Edge Pill animation appears smoothly on any screen.
	• Motorola users: Open the Settings tab inside NothingAction and switch Button Position to Left (Motorola).
2. Optional Zero-Permission Shortcut (No Accessibility Needed):
	• Want Single Press without keeping Accessibility turned on? Long-press the NothingAction icon on your Home Screen and drag "Essential Quick Action" onto your Home Screen or Lock Screen corner shortcuts.

💳 4. Google Pay, UPI & Banking Apps Compatibility

• Why UPI Apps Pause Accessibility: Google Pay, PhonePe, Paytm, CRED, and Indian banking apps block UPI payments whenever any third-party Accessibility Service is active on Android.
• How NothingAction Handles It Automatically: The split-second you open Google Pay (including via this app's QR Scanner action) or any major Indian banking/UPI app, NothingAction automatically turns off its Accessibility Service (disableSelf()) so your payment goes through with zero security blocks.
• How to Resume After Paying: Pull down your notification shade and tap "Paused for payment — Tap to re-enable" to switch your button controls back on in one tap. (Make sure Notifications permission is allowed for NothingAction.)
