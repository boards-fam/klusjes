# Klusjesbord

Een klusjesbord voor twee kinderen: klusjes, beloningen, huisregels, schermtijd, centjes en bedtijden.

Alles staat op het apparaat zelf. Wie wil, kan apparaten koppelen via een eigen Firebase Realtime Database; dan worden klusjes, schermtijd en centjes gedeeld. Namen, pincode en resetcode worden nooit gedeeld. Er staan geen gegevens in deze map.

De lettertypen Baloo 2 en Nunito vallen onder de SIL Open Font License (zie `fonts`).

## Vakantieplanner

In de map `vakantie` staat een losse vakantieplanner (`/klusjes/vakantie/`): per vakantie een dagplanning, belangrijke informatie, restaurants, uitjes, documenten en een inpaklijst. Alles, ook de documenten, blijft op het apparaat zelf (IndexedDB) en gaat mee in een reservekopie. Het lettertype Figtree valt onder de SIL Open Font License.

### Android-app

Elke nieuwe versie krijgt een hoger nummer: `VERSION` in `vakantie/index.html` en `NAME` in `vakantie/sw.js` zijn altijd gelijk. Het nummer staat onderaan bij Instellingen. De planner vergelijkt zijn nummer met dat in `sw.js` online en toont dan de knop "Nu updaten".

De planner praat alleen met andere diensten als je daar zelf om vraagt: OpenStreetMap voor de kaart (adressen van plekken), frankfurter.dev voor wisselkoersen (alleen de valutacode) en Google Maps voor routes. De kaart wordt getekend met Leaflet (BSD), zie `vakantie/kaart`.

Delen vanuit Google Maps, meldingen, een ander appicoon en direct in de agenda zetten werken via de Android-app, vanaf versie 2 (`versionCode` in `android/AndroidManifest.xml`).

De pdf-export gebruikt jsPDF (MIT) en Noto Sans (SIL Open Font License), zie `vakantie/pdf`. Een deel van de iconen komt uit Lucide (ISC).

De map `android` bevat een kleine app om de online vakantieplanner heen. `android/build.sh` bouwt de apk. De ondertekensleutel staat niet in deze repository; zonder die sleutel kan een nieuwe apk niet over een oude heen worden gezet.
