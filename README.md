# T420 Print 2

[Download the Android 9+ APK](https://github.com/yousaf465/T420-Print/releases/download/v2.0.0/T420-Print-2.0.0.apk)

Independent app for the Brother DCP-T420W. Version 2 installs alongside v1 with a separate application ID and signing key. Choose either route below. The APK does not redistribute proprietary drivers.

## Brother Print Service Plugin on Android

1. Install [Brother Print Service Plugin](https://play.google.com/store/apps/details?id=com.brother.printservice). Enable it in Android printing settings. The app detects installation only.
2. Join the printer's Wi-Fi network. Open an unlocked PDF or photo up to 100 MB, share a file to T420 Print 2, or prepare a colour test page.
3. Tap **Print with Brother plugin** and select the Brother service's DCP-T420W in the system dialog. Android controls printer selection. Temporarily disable competing services if needed. Check pages and copies before confirming.

## Brother Linux driver on CUPS

Use a trusted, isolated LAN for non-sensitive files only. This route sends unencrypted IPP to TCP 631 on a private IPv4 address. No authentication, TLS, discovery or automatic retries. A reported model cannot authenticate the server or prove the installed driver.

1. On an x86 Linux print server (for example a dedicated Debian guest on Proxmox), install CUPS and the [official DCP-T420W Linux printer driver](https://support.brother.com/g/b/downloadlist.aspx?c=us_ot&lang=en&os=128&prod=dcpt420w_all) following Brother's instructions. Use a persistent installation if containerized.
2. In CUPS add the network printer with the installed Brother DCP-T420W PPD. Use a queue name such as DCP_T420W. Avoid raw, generic and driverless queues. Test locally first. Share just this queue with trusted clients and restrict TCP 631 to the trusted LAN. Do not expose it to the internet.
3. Check the active driver on the server and list its options with `lpoptions -p DCP_T420W -l`. Set plain paper and your desired quality there. Enable bidirectional printing only if offered. Print speed and direction depend on the driver.
4. In the app enter the **server** IPv4 address and queue name. Check the queue. The app requires a matching reported model, rejects known driverless labels and checks job acceptance. A differently named PPD may need configuration.
5. Select a file and tap **Print all pages via CUPS**. Confirm the destination and settings. This sends one copy of the entire PDF or a converted JPEG (up to 3200 pixels on its longest edge). A4, colour mode and draft/normal are requests that the driver may override. Check CUPS for completion before retrying.

Both routes use private temporary storage. The app saves the checked server address and queue locally. For comparisons, use the same plain A4 document and time the first sheet from paper pickup to ejection, separately from the delay before pickup.

## Build and tests

JDK 17, Gradle 8.9, Android SDK 35, Build Tools 35.0.0. Run `gradle assembleDebug` from the root. Gradle stages the source and icon automatically. Release APKs require private signing.

    javac -d build/check BrotherQueue.java QueueTest.java
    java -cp build/check app.t420.print.QueueTest

Tests cover IPP encoding, response parsing and destination validation. Real printer, Android runtime and network queue tests are pending. Unaffiliated with Brother.
