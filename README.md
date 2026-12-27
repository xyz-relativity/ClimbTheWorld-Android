# ClimbTheWorld-Android

[![Latest release](https://img.shields.io/github/v/release/xyz-relativity/ClimbTheWorld-Android)](https://github.com/xyz-relativity/ClimbTheWorld-Android/releases/latest)

Rock climbing frontend for OpenStreetMap.

* Install it with [Obtainium or ObtainX](#with-obtainium-or-obtainx) to get updates automatically,
  or download the APK from the [latest release](https://github.com/xyz-relativity/ClimbTheWorld-Android/releases/latest).
* See the [climbing data](https://xyz-relativity.github.io/ClimbTheWorld-Android/) mapped in OpenStreetMap, with
  statistics by country, or download it for the whole world. It is updated every week.
* Support us on Patreon: https://www.patreon.com/climb_the_world?fan_landing=true

## Install

ClimbTheWorld is published as an APK on its
[GitHub releases](https://github.com/xyz-relativity/ClimbTheWorld-Android/releases), in two
builds:

* `ClimbTheWorld-Release.apk`, the default build, with what needs libraries that are not free
  software. So far, that is Google's
  [ARCore](https://play.google.com/store/apps/details?id=com.google.ar.core), on the phones that
  support it: the A.R. view tracks the camera with it, steadier than with the sensors, and can be
  aligned on mapped routes once close to them, and the node editor can place nodes in A.R. **Use ARCore** in the
  settings turns it off in the A.R. view.
* `ClimbTheWorld-foss-Release.apk`, the same without them, all free software.

Either installs over the other, keeping your downloads and changes.

### With Obtainium or ObtainX

[Obtainium](https://github.com/ImranR98/Obtainium) and its fork
[ObtainX](https://github.com/bikram-agarwal/ObtainX) install apps straight from their GitHub
releases, and let you know when a new version is out. The steps are the same in both.

1. Install Obtainium (from [GitHub](https://github.com/ImranR98/Obtainium/releases),
   [IzzyOnDroid](https://apt.izzysoft.de/fdroid/index/apk/dev.imranr.obtainium) or
   [F-Droid](https://f-droid.org/packages/dev.imranr.obtainium.fdroid/)) or ObtainX (from
   [GitHub](https://github.com/bikram-agarwal/ObtainX/releases/latest) or
   [F-Droid](https://f-droid.org/packages/dev.bikram.obtainx/)).
2. On the phone, open the link of the build you want:
   [default build](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.climbtheworld.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fxyz-relativity%2FClimbTheWorld-Android%22%2C%22author%22%3A%22xyz-relativity%22%2C%22name%22%3A%22ClimbTheWorld%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22ClimbTheWorld-Release%5C%22%7D%22%7D)
   or
   [free software build](https://apps.obtainium.imranr.dev/redirect?r=obtainium://app/%7B%22id%22%3A%22com.climbtheworld.app%22%2C%22url%22%3A%22https%3A%2F%2Fgithub.com%2Fxyz-relativity%2FClimbTheWorld-Android%22%2C%22author%22%3A%22xyz-relativity%22%2C%22name%22%3A%22ClimbTheWorld%22%2C%22preferredApkIndex%22%3A0%2C%22additionalSettings%22%3A%22%7B%5C%22apkFilterRegEx%5C%22%3A%5C%22foss%5C%22%7D%22%7D).
   It opens Obtainium or ObtainX with ClimbTheWorld ready to import, its updates kept to that
   build. Confirm the import.

   Or add it yourself: open **Add app**, enter
   `https://github.com/xyz-relativity/ClimbTheWorld-Android` as the **App source URL**, and pick
   the build in **Filter links by regular expression** (**Filter APKs by regular expression** in
   older versions): `ClimbTheWorld-Release` for the default one, or `foss` for the free software
   one. Keep the other options as they are, and tap **Add**.
3. Tap **Install** on the app's page, and allow Obtainium or ObtainX to install apps when Android
   asks.

From then on, Obtainium or ObtainX checks for new releases in the background and notifies you of
them, to install with **Update**.

If you added ClimbTheWorld before there were two builds, set the same filter in its options on
its page, so that updates keep to the build you want: `foss` keeps the free software one you had.

### By hand

Download `ClimbTheWorld-Release.apk`, or `ClimbTheWorld-foss-Release.apk`, from the
[latest release](https://github.com/xyz-relativity/ClimbTheWorld-Android/releases/latest), open it
on the phone, and allow the browser or file manager to install apps when Android asks.

New versions then have to be downloaded and installed the same way.

## Videos

* [The area and crag views](https://www.youtube.com/watch?v=W6oIBC1cdrQ)
* [The A.R. topo view](https://www.youtube.com/shorts/Dsw125FAci8)

## Screenshots

### Augmented reality

Point the camera at the rock to see the crags and routes from OpenStreetMap where they are.

| <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/01-ar-cliff-from-approach.png" width="120" alt="A.R. view of a cliff from the approach"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/02-ar-cliff-from-road.png" width="120" alt="A.R. view of the same cliff from the road"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/03-ar-crag-routes.png" width="120" alt="A.R. view close to a crag, with its routes' pins"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/04-ar-forest-terrain.png" width="120" alt="A.R. view in the forest with the virtual terrain"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/05-ar-forest-no-horizon.png" width="120" alt="A.R. view in the forest with the horizon off"> |
|:---:|:---:|:---:|:---:|:---:|
| From the approach | From the road | Close to a crag | Virtual terrain | No horizon |

### Map

Browse the crags and routes mapped in OpenStreetMap, from the whole world down to a single wall, on a street, relief, slope or satellite map.

| <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/06-map-world.png" width="120" alt="Colour relief map of western North America with the counts of climbing places"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/07-map-satellite.png" width="120" alt="Satellite map of North America with the counts of climbing places"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/08-map-crags-areas.png" width="120" alt="Map of a region with its climbing areas, crags and gyms"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/09-map-crag-outlines.png" width="120" alt="Map of a climbing area with the outlines of its crags"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/10-map-routes.png" width="120" alt="Map of a crag with its routes, their lines and tops"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/11-map-tilted.png" width="120" alt="Tilted map of a city with its climbing gyms"> |
|:---:|:---:|:---:|:---:|:---:|:---:|
| Around the world | Satellite | Areas and crags | Crag outlines | Routes | Tilted |

### Crags and routes

See what a crag or an area holds, and find the climbs you want.

| <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/12-area-crags.png" width="120" alt="An area with the grades of its crags"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/13-crag-routes.png" width="120" alt="A crag with its routes, their length and bolts"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/14-climbing-info.png" width="120" alt="The grades of an area by climbing style"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/15-search.png" width="120" alt="Search results"> | <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/16-filter.png" width="120" alt="The display filters"> |
|:---:|:---:|:---:|:---:|:---:|
| An area's crags | A crag's routes | Grades by style | Search | Filters |

### Log book and bookmarks

Keep track of the routes you climbed, and bookmark the crags and routes you want to climb.

| <img src="app/src/main/play/listings/en-US/graphics/phone-screenshots/17-bookmarks.png" width="120" alt="The bookmarked areas, crags and routes, by country, area and crag"> |
|:---:|
| Bookmarks |
