# Shima Sanpo for iPhone and iPad

The app bundles the website and dictionary packs. The built-in lessons and dictionary can open with no network connection. Progress and personal islands are kept on the device. Use the built-in backup and import controls to move them between installations. Exports appear under **On My iPhone/iPad → Shima Sanpo → Exports** in Files and can also be shared when the export completes.

## Run in Xcode

On a Mac, install Xcode 26 or later (with the iOS simulator) and Node 24. Run these commands from the repository root.

```sh
cd ios
npm ci
npm run prepare:ios
npm run open
```

In Xcode, select the `App` scheme and an iPhone or iPad simulator, then click Run. The deployment target is iOS 16.4. Re-run `npm run prepare:ios` after website changes to rebuild the bundled files.

The iOS GitHub Actions workflow publishes a zipped simulator build. Unzip it on a Mac, boot an iOS simulator, and install it with `xcrun simctl install booted App.app`.

## Run on a device or distribute with TestFlight

Select your development team under the App target’s **Signing & Capabilities** in Xcode. To run on your phone, pick the connected device and click Run. For TestFlight, use your Apple Developer team and the matching App Store Connect app entry for `com.elgansayer.shimasanpo`, then create an archive with **Product → Archive** and upload it through Xcode Organizer.
