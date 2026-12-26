# NetSpeed 3.0

## Release korar age (obosshoi)
1. `./gradlew testDebugUnitTest assembleDebug` run korun. Ei environment-e Android SDK chhilo na, tai app build ba device-e run kora hoyni.
2. `keystore.properties.example` copy kore `keystore.properties` banan, **Play-er purono upload key** din. Athoba Android Studio > Generate Signed Bundle use korun.
3. `versionCode = 3`. Play Console-e er cheye boro code thakle barate hobe.
4. AdMob > Privacy & messaging-e consent message publish korun (EEA/UK/Switzerland).
5. Play Console: Data safety (ads, public IP lookup third-party service-e jay) ar foreground service `specialUse` declaration check korun.

## Phone-e test korun
Light/dark, gesture ar 3-button navigation, landscape, speed test (Wi-Fi + mobile), cancel/retest, share,
CSV export, daily limit, data cycle, widget, quick tile, purono version theke update.

## Bug fix
- Release build debug key diye sign hochhilo.
- Scroll korle banner bar bar destroy/reload hochhilo.
- Debug build live ad unit use korchhilo; ekhon Google test ad.
- Test shurur muhurte interstitial ashto (AdMob policy risk); ekhon result-er "Done"-e.
- Consent (UMP) chhilo na.
- Share card-er niche lekha kete jeto; main thread-e image banano hoto.
- App usage "This month" asole 30 din dekhato; resume-e selected range haraye jeto.
- Usage access deyar por history sync hoto na.
- 62 diner beshi data pack-e cycle total kom ashto.
- Cancel-er por druto retest korle progress reset hote parto; upload cancel gile felto.
- Meter bondho korleo widget-e purono speed theke jeto.
- Data-cap test-er "Used" 50 MiB-er beshi dekhate parto.
- Public IP (IPv6) UI-te bhenge jeto; "Link Speed: -1 Mbps" asto.
- Bideshi server list theke ekta sanctioned-region server bad.

## Notun
Claude-style warm theme (purono user-rao ekbar pabe), Inter + Source Serif 4 font, notun gauge,
bottom bar, edge-to-edge insets, notun icon, Daily limit, Data cycle, Hide IP, CSV export, Rate button.
