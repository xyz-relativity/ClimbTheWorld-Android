=2026.12-2=
========
- Show the start of a route mapped as a way whose bottom node has no details of its own, as the OpenStreetMap wiki maps it, with a route pin holding the way's name, grade and length, and the route's top pin.
- Show the routes starting at the same point on one pin, with an arrow on each side of its head to step to the next route, easiest first, and round again after the last. A band of their grade colours turns around the head, with the route shown under its pointer; a tap on the band lists them all. The lines of the routes not shown fade, so the one shown stands out.
- Draw the outline of a crag or area around the tops and the lines of its routes too, not only where they start.
- Add a Satellite map, the Sentinel-2 imagery of EOX under the roads, paths and names of the default map.
- Add a tilt button between the zoom buttons, to tilt the map all the way or lay it flat again. The A.R. minimap keeps its tilt.
- Show the bookmarks first, in "My Bookmarks & Log Book".
- Show the compass's calibration and magnetic interference messages as short toasts.

=2026.12-1=
========
- Show areas, crags and routes on the map by how far apart they stand: an area gives way to its crags, and a crag to its routes, at the zoom where their pins stop overlapping, all the crags of one area at once, so that the map no longer goes blank between them. The crags in no area show from as far out as the areas.
- Show every pin of its zoom on the map, however many. The most routes visible, in the settings, is now for the A.R. view only.
- Centre the map on an area or crag at a zoom where its pin shows, and open the editors where what is edited shows. The editors' maps show the pins of the map, faded, with what is edited drawn over them at every zoom.
- Give the top of a route a pin of its own, the shape of a route pin with the anchor's bolts and ring on its head, and a cell in the colour of its grade for each route ending there. A tap opens the route, or the list of those ending there.
- Show the anchors between the pitches of a multi-pitch route mapped as a relation of pitch ways, with a cell for each pitch starting there. A tap opens the pitch, called by its route and number when it has no name.
- Replace OpenTopoMap with two shaded looks of the default map: Colour relief, tinted by height, and Slopes, tinted by steepness.
- Choose how much space the map keeps for the tiles and terrain already seen, to show them again without internet, from 100 MB to 10 GB, in the settings. It is now 1 GB at first, up from 300 MB.
- Glide the A.R. view from one position to the next while moving, as when driving, where it hopped to each, and keep the virtual terrain from jumping when it loads around you again.
- Open a log book group down to where it has a choice, through the groups holding a single one. Show a bookmark on the map with its own button, at a zoom where its pin shows.
- Fix a country's download that Overpass answered with an error, which emptied the country's data, and report the error instead.
- Fix a crash when tapping the version on the main screen, which now opens the Patreon page.

=2026.11-5=
========
- Bookmark areas, crags and routes with the star by their name in their info. The log book, now "My Log Book & Bookmarks" in the tools, lists them on a tab of their own, and the new "Bookmarked only" display filter shows only them, with all the routes of a bookmarked crag or area. Saving the log book to a file keeps the bookmarks.
- Redraw the crag and area pins: their name and route count in the big circle, the climbing styles of the crag and all its routes in the small one, and around them a halo of their routes' grades, a slice per grade, easiest on the left, filled by how many routes it has. The halo can be turned off in the settings, under Grading.
- Show a "?" in place of the climbing styles of what is tagged with none, on the pins, in the info and in the lists, and outline the styles in black. List the styles everywhere in the order of their pictogram, where multi-pitch and top rope swapped places.
- Fade out the crags and areas with no route matching the display filters on the map, outline included, and hide them in the A.R. view. A tap on them opens nothing.
- Fade out what the display filters leave out in the info and in every list, and in the crag and area info the styles and grades with no matching route.
- Show the crags in an area's info as cards, collapsed to their name and climbing styles with the grades of each, to expand one by one or all at once. The lists of the crags of an area and of the routes of a crag give their count, and the title of a crag's or area's info the count of all its routes.
- Count the routes tagged with no climbing style in the crag and area info, on a row of their own with their grades.
- Shade the relief on the default map, at every zoom.
- Stop downloading map tiles over mobile data while the settings say not to, and draw the ones already stored instead.
- Show the elevation in the info again, estimated from the terrain, marked "≈", when none is mapped. Show the coordinates with 6 decimals, on one line.
- Group the settings by the part of the app they change, with the heading of each group kept at the top while scrolling.
- Follow a sunrise or sunset after tomorrow, as near the poles, with how many days away it is ("+24d") rather than its date on the Environment screen. Tomorrow's goes without saying.
- Fix the counts of 10,000 and more on the map's cluster bubbles, which were written with six decimals.

=2026.11-4=
========
- Ask your walkie-talkie buddies to update too: a change of callsign only reaches the phones on this version.
- Fix the walkie-talkie cutting the whole app off the internet while a buddy was connected, which stopped the map tiles, downloads and uploads.
- Smooth the A.R. view: it follows the phone without lagging behind, builds the terrain without holding up the view, and keeps north from the map instead of settling again.
- Fix tapping the top of a route drawn as a line in the A.R. view, which did not open it.
- Search names much faster.
- Open a result of the map's quick search in its info, with the results kept under it, instead of moving the map there. Centring the map on a crag or area fits its outline in view.
- Show the new climbing data on the map and in the A.R. view as soon as a download finishes.
- Open the crag and area info faster, and count the routes of the downloaded countries much faster.
- Keep the list of downloaded countries where it was when it refreshes. The download notification opens the downloads.
- Hold off editing, uploading and reverting while a download runs, so that a download no longer overwrites a change, and saving an element the download removed no longer crashes.
- Ask before dropping unsaved changes in the editors, on Cancel, Back, or opening iD or Vespucci, which lost them before. A second quick tap on Save is ignored.
- Put the name right after the type in the editors, then the position, the type's details and the crags, with the description and website last. The crags and areas of the element show their pin and route count.
- Keep a crag or area just picked in the editor, and a member just tapped on the map in the relation editor, when saving straight away.
- Select the element when opening it in Vespucci, and read elevations such as "-28" or "1234;1250" right.
- Fix numbers with a decimal comma: the unit converter converts them, tapping the azimuth on the Environment screen no longer crashes, and the links to navigate, share, iD and Vespucci get their coordinates right.
- Fix the walkie-talkie sending each voice several times over with three phones or more on a channel, and phones set to Turkish or Azerbaijani not finding the others.
- Keep your walkie-talkie callsign from one start to the next, and refuse a blank one, which hid the phone from buddies. A callsign with ":" is kept whole.
- Show an error rather than crash when the walkie-talkie cannot start on a channel, and tell once, not every few seconds, when Wi-Fi Aware is off. Its notification opens it. It measures the distance to buddies only while its screen shows, to save battery.
- Mark tomorrow's sunrise and sunset as such on the Environment screen, and no longer take a location over two minutes old for where you are when the app starts.
- Label the grade table button in the unit converter.
- In the non-FOSS build, point out the suggested routes out of sight in the align list with a button at each end, name the route to aim at in the align help, and leave the A.R. view without freezing. ARCore measures depth only while the aiming tools show, to save battery.

=2026.11-3=
========
- List the crags of the routes to align on as their area lists them, starting with the area of the closest route, so they come in guidebook order.
- Drop the phone state permission, which the app never used.

=2026.11-2=
========
- Load wide map views faster, with the climbing data indexed for them. The map and the A.R. view read the climbing data of a view in fewer goes.
- Keep the map smooth while panning, zooming and following you: load the climbing data again only once the view leaves what was loaded, draw the pins without holding up the map, even at a crag of many routes, and redraw your position only once it moves or turns.
- Mark the filter button with a green check while a filter is on, in place of showing it in colour. The filter badge on crag, area and cluster pins shows the funnel in the button's colours.
- Blur only the compass button's needle while the heading is uncertain, keeping its dial sharp, and blur it more.
- Fix a crash when zooming the map far out, away from the equator.

=2026.11-1=
========
- Group the log book by country, then area, then crag, with the entries of countries not downloaded under their own heading. Collapse and expand each group, or all of them at once. The log book filter looks up the place names too.
- Add a quick filter to the downloaded countries and to the changes to upload, as the countries to download have.
- In the non-FOSS build, tell about ARCore in the setup wizard on the phones it runs on, with buttons to install it from Google Play or as the APK from GitHub, for phones without Google Play. The A.R. view and placing in A.R. offer the same buttons when ARCore is missing or too old.
- Keep each crag's name in sight while scrolling the list of routes to align on.
- Move Align to the bottom right of the A.R. views, just above the button hiding the aiming tools.
- Title the node type list that opens for a new node.

=2026.10-7=
========
- Count only the routes matching the display filters on crag and area pins and on the map's cluster bubbles while a filter is on, and mark those pins with a filter badge. The filter button shows in colour while a filter is on.
- Blur the compass button while the heading is uncertain, on the map and on the A.R. minimap.
- Add a new node button to the A.R. view. In the non-FOSS build, it opens the node editor's A.R. placement, keeping the routes already aligned on. Give the new node button a new icon, on the map too.
- Add a button at the bottom right of the map and of the A.R. view to switch from one to the other, as the node editor has.
- Give the name the whole width of the row in the search results, the map's cluster list and the editors' crag and area picker, with the distance and direction on a line under it.
- In the non-FOSS A.R. views, once aligned on two routes far enough apart, take the heading from them rather than from the compass, which rock often throws off. Align waits until the compass has given a first heading.
- While aligning, show where the A.R. has the route now with a faint pin and a dashed line to the cursor.
- List the routes to align on side by side, under the name of their crag, each with its number in the crag. Outline the routes already aligned on, and those best to align on next, with marks above the scroll bar showing where they are: tap one to go to it.
- Close the alignment help with a tap anywhere on it.
- Keep ARCore from slowing down over a long walk around a crag.
- Drape the crag and area outlines over the terrain in the A.R. view, and make them more see-through, there and on the map.
- Start the next node of Save & new in no crag, to pick its crags as for any new node.

=2026.10-6=
========
- Upload your pending changes before updating: this update clears the downloaded countries again, along with any change not uploaded yet. Download the countries again afterwards.
- Publish two builds: ClimbTheWorld-Release.apk, now with Google's ARCore for the A.R. features below, and ClimbTheWorld-foss-Release.apk, all free software as before. Either installs over the other. To keep to free software, switch to ClimbTheWorld-foss-Release.apk: with Obtainium or ObtainX, pick the build with a filter, as the README describes.
- In the non-FOSS build, run the A.R. view on Google Play Services for AR (ARCore) on the phones it supports, for a steadier view than with the sensors. Use ARCore, in the settings, turns it off. Until ARCore has found its place on the map, and while it has lost track, the pins are placed with GPS and the sensors as before.
- Align the non-FOSS A.R. view on the mapped routes once near them: tap Align, pick a route you can see, aim the crosshair at where it starts and drop it there. A second route, away from the first, sets the heading too, and the app suggests which. The info icon on Align shows how, step by step.
- Open the list of routes to align on at the closest one, list them by crag in their order, filter them by name, and delete a single alignment from it.
- Show ARCore's aiming tools, a crosshair, a cursor with its distance and a wireframe of the rock, within about 30 m of a mapped route, with a button to hide them.
- Tell what ARCore needs to keep track: moving more slowly, more light, or aiming at the rock.
- Take the A.R. view's eye height from the routes aligned on when there are any, and from the barometer rather than GPS when the terrain model cannot tell it.
- Place a node in A.R. from the node editor, in the non-FOSS build, on the phones where ARCore measures depth: tap where it goes, or place it at the cursor. Align on mapped routes as in the A.R. view, and triangulate a spot beyond the depth's reach from two places a few metres apart.
- Add Save & new to the node editor: it saves the node and starts the next one in the same place, of the same type and in the same crags, keeping the map and the A.R. as they are.
- Ask for a name before saving anything new, or anything that had a name.
- Add a crag to an area also from the crag editor opened from a route's editor.
- Give the map three quarters of the screen in the editors.
- List climbing pins the same way in the search results, the map's cluster list, the editors' crag and area picker and the A.R. align list: the pin, the name with what it is part of under it, the distance and direction from you, each after its icon, and a button to centre the map on it. The info views' location line gets the same icons.
- Show a route's length along the right of its slim pin, as a dimension in an engineering drawing.
- Tap the compass calibration badge to see how to calibrate it: draw an infinity sign in the air with the phone. The dialog closes once the compass is calibrated.
- Drop the experimental notice from the A.R. view. Its safety warning shows once more.
- Fix the crags and areas across the Greenwich meridian, which were taken to go round the world, and show the climbing data on both sides of the antimeridian.
- Say a country was updated yesterday once midnight has passed, instead of a whole day after its download.

=2026.10-5=
========
- Upload your pending changes before updating: this update clears the downloaded countries, along with any change not uploaded yet. Download the countries again afterwards.
- Download and show only the climbing data mapped as the OpenStreetMap wiki's Climbing page describes it: routes, crags, areas, graded boulders, and climbing gyms, walls and towers. Cliffs and peaks tagged with sport=climbing, and crags mapped as a way, are no longer shown, on the map or in the search.
- Show the routes and crags tagged climbing=* without sport=climbing, as the wiki asks apps to.
- Download every level of nested climbing areas.
- Show the climbing gyms, walls and towers mapped as an outline by their pin alone, without the outline.
- Show the multi-pitch routes mapped as a relation of their pitches, on the map and in the A.R. view: a route pin at their start, a pin at their top, and each pitch in the colour of its own grade. Their crag counts them once, and a tap on either pin opens the route.
- Draw the routes mapped as a way on the map as in the A.R. view: a line in the colour of their grade, up to a pin at their top that opens the route.
- Outline crags and areas around the starts of their routes only, leaving out route tops, belays and any rock mapped with them. A crag or area without any route start has no outline.
- Give climbing gyms, bouldering gyms, walls, towers and bouldering blocks a drawing of their own, on a magenta pin indoors and a violet one outdoors.
- Give crags a drawing of their own, a rock face with routes, to tell them from areas.
- Fill the crag and area outlines the same on the map and in the A.R. view, colour their pins like their outlines, and let the map show through the cluster pins a little.
- Colour the compass accuracy arc from green to red as the heading gets less certain, with ticks to read it by, and show it on the environment compass too.
- Turn the map and the compass needle smoothly while following the compass.
- Stop warning that something disturbs the compass while the phone tilts quickly, or when the compass only needs calibrating.
- Keep the location, and most visibly the altitude, from jumping between location sources that disagree.
- Publish a single APK for every phone again.

=2026.10-4=
========
- Fix uploading to OpenStreetMap: log in with OAuth 2, as OpenStreetMap no longer accepts the old login. Upload with a few words on what changed, and for anything that also changed on OpenStreetMap since the download, choose between your version and theirs.
- Rework the editor: add, move, edit and delete routes, route tops, climbing gyms, walls and towers, with their tags written as the OpenStreetMap wiki describes them. The editors have a striped border, to tell them from the info views.
- Edit crags and areas: create one, add routes to a crag or crags to an area from the map, drag them into their order, take them out, or delete the crag or area. When adding a route to a crag, the crags in view are offered, and any crag can be searched for.
- Pick the grading system of a route's grade in the editor, as OpenStreetMap now keeps grades in their local system. It starts on the system the route is graded in, and the grade is saved in the system picked.
- Base the grade tables on Wikipedia's comparison tables, add the Polish (Kurtyka) and Fontainebleau systems, and remove the French British, WI and mixed ones. A removed system picked in the settings becomes UIAA.
- Show grades the same way everywhere, the grade pickers included, and use bigger entry titles in the info views and editors.
- Leave the grade range of crags and areas out of the editor: their grades are those of their routes.
- Translate the app to French.
- Bring back the OpenTopoMap map style.
- Show the line of the routes mapped as a way in the A.R. view, from their bottom to a pin at their top.
- Show a crag's routes in the A.R. view once it is close enough to make them out, and its pin from farther away.
- Shrink far pins less in the A.R. view, so distant crags stay visible, and smooth its movement.
- Keep the A.R. virtual terrain in place while moving.
- Warn on the map, A.R., editor and environment compasses when the compass needs calibrating, or when something nearby disturbs it.
- Follow the camera instead of the top of the screen once the phone is held up, without flipping back and forth in between.
- Tell when the device has no compass, which the map needs to turn with you and the A.R. view to place the routes around you.
- Use slim route pins on the map and in the info views too, and always outline crags and areas by the shape around their routes.
- Update the download reminder when a country download ends or the last country is deleted.
- Offer one APK per CPU type next to the universal one, and compress the native libraries, for a smaller download. Leave out the encrypted dependency list that F-Droid and IzzyOnDroid flag.

=2026.10-3=
========
- Download climbing data in the background, with a notification. Several countries can be queued, and each download, or all of them, can be cancelled.
- Show when each downloaded country was last updated and how many routes it has, and mark the downloads that failed.
- Add a Near you list to the country downloads, and show the country names in the device language.
- Add the missing countries to the download list.
- Ask before downloading climbing data over mobile data, which is now off by default.
- Stop retrying country downloads that would only fail again.
- Tap a map cluster to list the areas, crags and routes it holds, with a button to zoom into it.
- Show what a route, crag or area is part of in its info view, with its pin to open it. At the top level, show the country instead.
- Add a quick filter to the crag and area views, to find a route or crag by name, and a clear button to the filter and search fields.
- Number the routes on their map and A.R. pins, by their order in the crag.
- Count a route mapped with several elements, such as its bottom and top, only once.
- Prefer the UIAA grade when a route has grades in several systems, and recognise Hueco grades.
- Use slim route pins in the A.R. view, so that the routes along a cliff overlap less, with their own pin for route tops.
- Outline crags and areas on the ground in the A.R. view, as on the map.
- Add a settings button to the A.R. view.
- Split the A.R. horizon setting in two: the horizon style (none, horizon or virtual terrain), and whether routes follow the elevation. The horizon button cycles through every combination.
- Build the A.R. virtual terrain closer, and fix its flickering and gaps.
- Fix the map staying zoomed out after first finding the location on a fresh install.
- Edit the walkie-talkie channel and callsign straight from the walkie-talkie view.
- Reconnect to walkie-talkie buddies more reliably.
- Remove the unused Wi-Fi, Wi-Fi Direct and Bluetooth walkie-talkie settings, and the permissions they needed.

=2026.10-2=
========
- Add a My Log Book tool to browse, search and filter the personal log book, and to edit, locate or delete its entries.
- Add log book backup: save it to a file and restore it from one. The log book is also included in the Android device backup.
- Add an onsight climbed status to the log book.
- Tap a grade to see it converted to the other grade systems.
- Rework the crag route list: routes are shown as icons with their name, numbered by their order.
- Place A.R. routes at their elevation, using the Mapterhorn terrain model.
- Add an A.R. horizon toggle: off, horizon, horizon with elevation, or a wireframe of the surrounding terrain.
- Warn when the compass needs calibrating.
- Fix A.R. field of view and route position calculations.
- Reduce the default A.R. view distance to 2.5 km.
- Use WebRTC voice detection for the hands-free walkie-talkie, with a noise filter setting instead of the trigger sensitivity.
- Default the walkie-talkie to push to talk.
- Target Android 17.

=2026.10-1=
========
- Allow each different map view to have its own orientation style saved. 
- Port the map to MapLibre.
- Extend the info views to climbing areas and crags.
- Add Wi-Fi Aware support to the walkie-talkie.
- Add a personal log book: private notes on areas, crags and routes, and a climbed status for routes (flashed, sent, completed or not completed). Stored on the device only and kept when OSM data is updated or removed.

=2022.05-1=
========
- Add sunrise sunset calculator to the environment view.
- Add rotatable bazel to the compass view.
- Add temperature scales to the unit converter.
- lots of bugfixes

=2020.09=
========
- New icon rendering engine. Allows for a lot faster and more efficient rendering. This allows for individually customizable icons.
- Icons now display grade info, route name, and a pictographic representation of the climbing style.
- Text on icons now has an outline. Makes it easier to read in bad contrast conditions.
- Add Z-Indexing for map POIs. This will give a nice clean display while the map it being rotated.
- Implement frame limiting for map rendering. Should help a lot with preserving battery life.
- Add download button to the map view.
- Add support for manual map rotation.
- Fix bounding box not wrapping around ante-meridian.
- Implement routes searching.
- Add go-to location button on POI info dialogue box.

=2019.03=
========
- Add centre map on point functionality.
- Make upload data list elements clickable.
- Change country list lazy load.
- Add info dialog for cluster markers.
- change route icons so that now they can also display the route grade.
- Show climbing gyms.
- Show climbing crags even if they don't have any routes.
- Finish implementing walkie-talkie.
- New edit activity to allow for the new climbing tags.
- Open current edited node in external editors (web Id editor, Vespucci editor).
- Implement a JOSM tags editor.
