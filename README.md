# T420 Print

Independent Android 9+ app for printing PDFs and photos on the Brother DCP-T420W. Uses Android printing and a compatible print service. No account, storage permission or direct network permission required.

[Download the signed APK](https://github.com/yousaf465/T420-Print/releases/latest/download/T420-Print-1.0.0.apk)

## First print

1. Connect the phone and printer to the same Wi-Fi network.
2. Install [Mopria Print Service](https://play.google.com/store/apps/details?id=org.mopria.printplugin) and enable it in Android printing settings.
3. Choose **Prepare a colour test page** or open a PDF or photo. You can also share one file from another app.
4. Tap **Print with Android** and select DCP-T420W. Check paper size, orientation, page range, colour and copies in the system preview before confirming.

PDF browsing does not restrict the print range. Original PDF data goes to Android for page selection and rendering. Photos are fitted inside the printable area. The app accepts unlocked PDFs and supported images up to 100 MB. Temporary files use private cache. Android and the selected print service handle the spool and transmission.

## Build

Use JDK 17, Gradle 8.9, Android SDK 35 and Build Tools 35.0.0. Run `gradle assembleDebug` from the repository root. The APK is under `build/outputs/apk/debug/`. Edit the root source files. Gradle stages Java and drawable resources automatically. For a release use `gradle assembleRelease` and sign the unsigned APK privately with apksigner.

[Brother's Mopria guide](https://support.brother.com/g/s/id/htmldoc/mfc/cv_dcp220/chne/html/GUID-17C1F550-B5AC-4DA6-ABC9-EC46615D58CD_121.html). This project is unaffiliated with Brother. Physical printer testing is pending.
