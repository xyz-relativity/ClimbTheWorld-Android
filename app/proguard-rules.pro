# What R8 has to leave alone in the release builds, on top of Android's own rules and those the
# libraries bring along. It finds by itself the classes named in the manifest and the layouts, and
# the onClick methods of the layouts.

# Classes keep their names. The log tags are class names, and the stack traces users send can be
# read as they are, with no mapping file to keep for each release.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# Named only in a drawable, bg_edit_mode.xml, where R8 does not look: without this the screens
# editing OpenStreetMap data crash as they open.
-keep class com.climbtheworld.app.utils.views.TiledDrawable { <init>(); }

# Annotations the sun position library (commons-suncalc) was compiled with and does not bring. They
# only inform code checkers, and nothing reads them in the app.
-dontwarn edu.umd.cs.findbugs.annotations.**

# R8 would write out the list of these services in an order that can change from one build to the
# next, and F-Droid's build has to match ours byte for byte. See "R8 Optimizer" in
# https://f-droid.org/docs/Reproducible_Builds/
-keep class kotlinx.coroutines.CoroutineExceptionHandler
-keep class kotlinx.coroutines.internal.MainDispatcherFactory
